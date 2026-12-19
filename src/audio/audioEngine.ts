import {
  DEFAULT_DSP_SETTINGS,
  DspSettings,
  RETRO_PRESETS,
  RetroParams,
  TrackRecord,
  resolveEffectiveRetroParams,
} from '../types/audio';
import { clamp } from '../utils/format';
import { createRetroBitCrusherNode } from './retroWorklet';

export interface EngineCallbacks {
  onTimeUpdate: (currentTime: number, duration: number) => void;
  onEnded: () => void;
  onPlayStateChange: (isPlaying: boolean) => void;
  onError: (message: string) => void;
  onCrossfadeStart?: () => void;
  onSeeked?: (currentTime: number) => void;
}

export interface AnalyserFrame {
  leftLevel: number;
  rightLevel: number;
  leftPeak: number;
  rightPeak: number;
  frequencyData: Uint8Array;
  timeData: Uint8Array;
}

/**
 * Generates asymmetric soft-clipping analog tape/tube saturation curve.
 */
function makeSaturationCurve(intensityPercent: number): Float32Array<ArrayBuffer> {
  const n = 2048;
  const buffer = new ArrayBuffer(n * 4);
  const curve = new Float32Array(buffer);
  const drive = 1 + (clamp(intensityPercent, 0, 100) / 100) * 6.5;
  const norm = Math.tanh(drive);
  for (let i = 0; i < n; i++) {
    const x = (i * 2) / (n - 1) - 1;
    // Slight even-harmonic asymmetry characteristic of analog tape / triode tubes
    const biased = x + 0.055 * (intensityPercent / 100) * x * x;
    curve[i] = Math.tanh(drive * biased) / Math.max(0.0001, norm);
  }
  return curve;
}

/**
 * Generates smooth looping pink-ish analog cassette tape hiss noise buffer.
 */
function createTapeHissBuffer(ctx: AudioContext): AudioBuffer {
  const len = ctx.sampleRate * 4;
  const buffer = ctx.createBuffer(2, len, ctx.sampleRate);
  for (let ch = 0; ch < 2; ch++) {
    const data = buffer.getChannelData(ch);
    let b0 = 0, b1 = 0, b2 = 0, b3 = 0, b4 = 0, b5 = 0, b6 = 0;
    for (let i = 0; i < len; i++) {
      const white = Math.random() * 2 - 1;
      b0 = 0.99886 * b0 + white * 0.0555179;
      b1 = 0.99332 * b1 + white * 0.0750759;
      b2 = 0.96900 * b2 + white * 0.1538520;
      b3 = 0.86650 * b3 + white * 0.3104856;
      b4 = 0.55000 * b4 + white * 0.5329522;
      b5 = -0.7616 * b5 - white * 0.0168980;
      const pink = (b0 + b1 + b2 + b3 + b4 + b5 + b6 + white * 0.5362) * 0.08;
      b6 = white * 0.115926;
      data[i] = pink * 0.65 + white * 0.09;
    }
  }
  return buffer;
}

/**
 * Generates smooth looping vinyl surface crackle buffer with warm pops & faint platter rumble.
 */
function createVinylCrackleBuffer(ctx: AudioContext): AudioBuffer {
  const len = ctx.sampleRate * 6;
  const buffer = ctx.createBuffer(2, len, ctx.sampleRate);
  for (let ch = 0; ch < 2; ch++) {
    const data = buffer.getChannelData(ch);
    let rumble = 0;
    let lastSample = 0;
    for (let i = 0; i < len; i++) {
      const w = Math.random() * 2 - 1;
      rumble = rumble * 0.994 + w * 0.012;
      let dust = w * 0.012;
      const r = Math.random();
      if (r > 0.99945) {
        dust += (Math.random() * 2 - 1) * (0.45 + Math.random() * 0.5);
      } else if (r > 0.9983) {
        dust += (Math.random() * 2 - 1) * 0.18;
      }
      const out = dust * 0.72 + lastSample * 0.28 + rumble;
      lastSample = dust;
      data[i] = clamp(out, -0.9, 0.9);
    }
  }
  return buffer;
}

/**
 * Generates a warm, mellow vintage stereo room/plate impulse response for Dreamy Vintage ambience.
 */
function createVintageAmbienceImpulse(ctx: AudioContext): AudioBuffer {
  const durationSec = 1.6;
  const len = Math.floor(ctx.sampleRate * durationSec);
  const impulse = ctx.createBuffer(2, len, ctx.sampleRate);

  for (let ch = 0; ch < 2; ch++) {
    const data = impulse.getChannelData(ch);
    let lp = 0;
    for (let i = 0; i < len; i++) {
      const t = i / len;
      const env = Math.pow(1 - t, 2.7);
      const raw = (Math.random() * 2 - 1) * env;
      // Warm analog plate damping so tail never sounds metallic or harsh
      lp = lp * 0.74 + raw * 0.26;
      data[i] = lp * (i < 160 ? i / 160 : 1);
    }
  }
  return impulse;
}

function setPreservesPitch(audio: HTMLAudioElement, preserve: boolean) {
  const el = audio as HTMLAudioElement & {
    mozPreservesPitch?: boolean;
    webkitPreservesPitch?: boolean;
  };
  if ('preservesPitch' in el) el.preservesPitch = preserve;
  if ('mozPreservesPitch' in el) el.mozPreservesPitch = preserve;
  if ('webkitPreservesPitch' in el) el.webkitPreservesPitch = preserve;
}

export class RetroAudioEngine {
  private ctx: AudioContext | null = null;
  private decks: [HTMLAudioElement, HTMLAudioElement];
  private deckUrls: [string | null, string | null] = [null, null];
  private deckTrackIds: [string | null, string | null] = [null, null];
  private deckSources: [MediaElementAudioSourceNode | null, MediaElementAudioSourceNode | null] = [null, null];
  private deckGains: [GainNode | null, GainNode | null] = [null, null];
  private activeDeck: 0 | 1 = 0;

  // Dual A (Original) / B (Retro) buses
  private sumBus: GainNode | null = null;
  private originalGain: GainNode | null = null; // Path A
  private retroInput: GainNode | null = null; // Path B input trim
  private retroWetGain: GainNode | null = null; // Path B crossfade gain
  private retroMakeupGain: GainNode | null = null; // Loudness matching gain

  // Bandwidth Filters (cascaded 12dB/oct feel)
  private highPassA: BiquadFilterNode | null = null;
  private highPassB: BiquadFilterNode | null = null;
  private lowPassA: BiquadFilterNode | null = null;
  private lowPassB: BiquadFilterNode | null = null;

  // Parametric EQ
  private bassShelf: BiquadFilterNode | null = null;
  private warmthShelf: BiquadFilterNode | null = null;
  private speakerPeak: BiquadFilterNode | null = null;
  private trebleShelf: BiquadFilterNode | null = null;

  // Harmonic Saturation
  private shaper: WaveShaperNode | null = null;
  private shaperMakeup: GainNode | null = null;
  private lastShaperStep = -1;

  // Optional AudioWorklet Bit/Sample-Rate Crusher
  private workletNode: AudioWorkletNode | null = null;
  private workletInitStarted = false;
  private workletReady = false;

  // Tape Compression
  private compressor: DynamicsCompressorNode | null = null;

  // M/S Stereo / Mono Matrix
  private midGain: GainNode | null = null;
  private sideGain: GainNode | null = null;

  // Parallel Stereo Ambience
  private ambienceGain: GainNode | null = null;

  // Noise Layers
  private hissSource: AudioBufferSourceNode | null = null;
  private hissGain: GainNode | null = null;
  private crackleSource: AudioBufferSourceNode | null = null;
  private crackleGain: GainNode | null = null;

  // Output stages
  private limiter: DynamicsCompressorNode | null = null;
  private sleepFadeGain: GainNode | null = null;
  private masterGain: GainNode | null = null;
  private analyserMain: AnalyserNode | null = null;
  private analyserLeft: AnalyserNode | null = null;
  private analyserRight: AnalyserNode | null = null;

  // Reusable analyser buffers
  private freqBuf: Uint8Array<ArrayBuffer> = new Uint8Array(new ArrayBuffer(256));
  private timeBuf: Uint8Array<ArrayBuffer> = new Uint8Array(new ArrayBuffer(512));
  private leftTimeBuf: Uint8Array<ArrayBuffer> = new Uint8Array(new ArrayBuffer(256));
  private rightTimeBuf: Uint8Array<ArrayBuffer> = new Uint8Array(new ArrayBuffer(256));

  // State
  private dsp: DspSettings = structuredClone(DEFAULT_DSP_SETTINGS);
  private effectiveParams: RetroParams = structuredClone(DEFAULT_DSP_SETTINGS.params);
  private makeupDbLookup = new Map<string, number>();
  private volume = 0.78;
  private muted = false;
  private baseSpeed = 1;
  private crossfadeSeconds = 0;
  private isPlaying = false;
  private crossfading = false;
  private flutterRaf: number | null = null;
  private flutterStart = 0;
  private callbacks: EngineCallbacks | null = null;
  private currentTrackMeta: TrackRecord | null = null;
  private boundHandlers: Array<() => void> = [];

  constructor() {
    RETRO_PRESETS.forEach((p) => this.makeupDbLookup.set(p.id, p.makeupDb));
    this.decks = [new Audio(), new Audio()];
    this.decks.forEach((audio, idx) => {
      audio.preload = 'auto';
      audio.crossOrigin = 'anonymous';
      setPreservesPitch(audio, true);
      this.attachDeckListeners(audio, idx as 0 | 1);
    });
  }

  setCallbacks(callbacks: EngineCallbacks) {
    this.callbacks = callbacks;
  }

  private attachDeckListeners(audio: HTMLAudioElement, idx: 0 | 1) {
    const onTime = () => {
      if (this.activeDeck !== idx) return;
      const dur = Number.isFinite(audio.duration) ? audio.duration : 0;
      this.callbacks?.onTimeUpdate(audio.currentTime, dur);
      if (dur > 0 && this.callbacks?.onCrossfadeStart && this.crossfadeSeconds > 0 && !this.crossfading) {
        const remaining = dur - audio.currentTime;
        if (remaining <= this.crossfadeSeconds && remaining > 0.25) {
          this.crossfading = true;
          this.callbacks.onCrossfadeStart();
        }
      }
    };

    const onEnded = () => {
      if (this.activeDeck !== idx) return;
      if (this.crossfading) return;
      this.callbacks?.onEnded();
    };

    const onPlay = () => {
      if (this.activeDeck !== idx) return;
      this.isPlaying = true;
      this.callbacks?.onPlayStateChange(true);
      this.updateNoisePlayback();
      this.updateWowFlutterLoop();
    };

    const onPause = () => {
      if (this.activeDeck !== idx) return;
      if (audio.ended) return;
      this.isPlaying = false;
      this.callbacks?.onPlayStateChange(false);
      this.updateNoisePlayback();
      this.updateWowFlutterLoop();
    };

    const onError = () => {
      if (this.activeDeck !== idx) return;
      if (!audio.src) return;
      this.isPlaying = false;
      this.callbacks?.onError('Unable to play this audio file in your browser.');
      this.updateNoisePlayback();
      this.updateWowFlutterLoop();
    };

    const onSeeked = () => {
      if (this.activeDeck !== idx) return;
      this.callbacks?.onSeeked?.(audio.currentTime);
    };

    audio.addEventListener('timeupdate', onTime);
    audio.addEventListener('ended', onEnded);
    audio.addEventListener('play', onPlay);
    audio.addEventListener('pause', onPause);
    audio.addEventListener('error', onError);
    audio.addEventListener('seeked', onSeeked);

    this.boundHandlers.push(() => {
      audio.removeEventListener('timeupdate', onTime);
      audio.removeEventListener('ended', onEnded);
      audio.removeEventListener('play', onPlay);
      audio.removeEventListener('pause', onPause);
      audio.removeEventListener('error', onError);
      audio.removeEventListener('seeked', onSeeked);
    });
  }

  private ensureAudioGraph(): AudioContext | null {
    if (typeof window === 'undefined') return null;
    if (this.ctx) return this.ctx;

    const AudioCtx =
      window.AudioContext ||
      (window as unknown as { webkitAudioContext: typeof AudioContext }).webkitAudioContext;
    if (!AudioCtx) return null;

    const ctx = new AudioCtx();
    this.ctx = ctx;

    this.sumBus = ctx.createGain();
    this.sumBus.gain.value = 1;

    // Connect Deck A & B
    for (let i = 0; i < 2; i++) {
      const src = ctx.createMediaElementSource(this.decks[i]);
      const g = ctx.createGain();
      g.gain.value = i === this.activeDeck ? 1 : 0;
      src.connect(g);
      g.connect(this.sumBus);
      this.deckSources[i] = src;
      this.deckGains[i] = g;
    }

    // ---- Path A: Original Clean Signal ----
    this.originalGain = ctx.createGain();
    this.originalGain.gain.value = 0;
    this.sumBus.connect(this.originalGain);

    // ---- Path B: Authentic Retro DSP Pipeline ----
    this.retroInput = ctx.createGain();
    this.retroInput.gain.value = 0.88; // Slight headroom trim before filters & saturation

    // High-Pass / Low-Pass Bandwidth Filters (2 cascaded stages for convincing steep roll-off)
    this.highPassA = ctx.createBiquadFilter();
    this.highPassA.type = 'highpass';
    this.highPassA.frequency.value = 20;
    this.highPassA.Q.value = 0.707;

    this.highPassB = ctx.createBiquadFilter();
    this.highPassB.type = 'highpass';
    this.highPassB.frequency.value = 20;
    this.highPassB.Q.value = 0.707;

    this.lowPassA = ctx.createBiquadFilter();
    this.lowPassA.type = 'lowpass';
    this.lowPassA.frequency.value = 20000;
    this.lowPassA.Q.value = 0.707;

    this.lowPassB = ctx.createBiquadFilter();
    this.lowPassB.type = 'lowpass';
    this.lowPassB.frequency.value = 20000;
    this.lowPassB.Q.value = 0.707;

    // Parametric EQ
    this.bassShelf = ctx.createBiquadFilter();
    this.bassShelf.type = 'lowshelf';
    this.bassShelf.frequency.value = 95;
    this.bassShelf.gain.value = 0;

    this.warmthShelf = ctx.createBiquadFilter();
    this.warmthShelf.type = 'peaking';
    this.warmthShelf.frequency.value = 250;
    this.warmthShelf.Q.value = 0.85;
    this.warmthShelf.gain.value = 0;

    this.speakerPeak = ctx.createBiquadFilter();
    this.speakerPeak.type = 'peaking';
    this.speakerPeak.frequency.value = 1400;
    this.speakerPeak.Q.value = 1.2;
    this.speakerPeak.gain.value = 0;

    this.trebleShelf = ctx.createBiquadFilter();
    this.trebleShelf.type = 'highshelf';
    this.trebleShelf.frequency.value = 4600;
    this.trebleShelf.gain.value = 0;

    // Harmonic Saturation
    this.shaper = ctx.createWaveShaper();
    this.shaper.oversample = '2x';
    this.shaper.curve = null;

    this.shaperMakeup = ctx.createGain();
    this.shaperMakeup.gain.value = 1;

    // Analog Tape Compressor
    this.compressor = ctx.createDynamicsCompressor();
    this.compressor.threshold.value = 0;
    this.compressor.knee.value = 16;
    this.compressor.ratio.value = 1;
    this.compressor.attack.value = 0.012;
    this.compressor.release.value = 0.16;

    // Stereo / Mono M/S Width Matrix
    const splitter = ctx.createChannelSplitter(2);
    const merger = ctx.createChannelMerger(2);
    const inL = ctx.createGain();
    const inR = ctx.createGain();
    const invR = ctx.createGain();
    invR.gain.value = -1;
    const midSum = ctx.createGain();
    midSum.gain.value = 0.5;
    const sideSum = ctx.createGain();
    sideSum.gain.value = 0.5;
    this.midGain = ctx.createGain();
    this.midGain.gain.value = 1;
    this.sideGain = ctx.createGain();
    this.sideGain.gain.value = 1;
    const invSide = ctx.createGain();
    invSide.gain.value = -1;

    // Parallel Dreamy Stereo Ambience Convolver
    const convolver = ctx.createConvolver();
    convolver.buffer = createVintageAmbienceImpulse(ctx);
    this.ambienceGain = ctx.createGain();
    this.ambienceGain.gain.value = 0;

    this.retroMakeupGain = ctx.createGain();
    this.retroMakeupGain.gain.value = 1;

    this.retroWetGain = ctx.createGain();
    this.retroWetGain.gain.value = 1;

    // Connect Path B chain
    this.sumBus.connect(this.retroInput);
    this.retroInput.connect(this.highPassA);
    this.highPassA.connect(this.highPassB);
    this.highPassB.connect(this.lowPassA);
    this.lowPassA.connect(this.lowPassB);
    this.lowPassB.connect(this.bassShelf);
    this.bassShelf.connect(this.warmthShelf);
    this.warmthShelf.connect(this.speakerPeak);
    this.speakerPeak.connect(this.trebleShelf);
    this.trebleShelf.connect(this.shaper);
    this.shaper.connect(this.shaperMakeup);
    // Direct connection initially; AudioWorklet splices smoothly here once ready
    this.shaperMakeup.connect(this.compressor);
    this.compressor.connect(splitter);

    splitter.connect(inL, 0);
    splitter.connect(inR, 1);

    inL.connect(midSum);
    inR.connect(midSum);
    midSum.connect(this.midGain);

    inL.connect(sideSum);
    inR.connect(invR);
    invR.connect(sideSum);
    sideSum.connect(this.sideGain);

    this.midGain.connect(merger, 0, 0);
    this.sideGain.connect(merger, 0, 0);
    this.midGain.connect(merger, 0, 1);
    this.sideGain.connect(invSide);
    invSide.connect(merger, 0, 1);

    merger.connect(this.retroMakeupGain);
    merger.connect(convolver);
    convolver.connect(this.ambienceGain);
    this.ambienceGain.connect(this.retroMakeupGain);

    // Parallel Noise Bus (Vinyl Crackle + Tape Hiss summed BEFORE wet A/B gate so A = truly clean!)
    this.hissGain = ctx.createGain();
    this.hissGain.gain.value = 0;
    const hissFilter = ctx.createBiquadFilter();
    hissFilter.type = 'bandpass';
    hissFilter.frequency.value = 4600;
    hissFilter.Q.value = 0.55;
    this.hissGain.connect(hissFilter);
    hissFilter.connect(this.retroWetGain);

    this.crackleGain = ctx.createGain();
    this.crackleGain.gain.value = 0;
    const crackleFilter = ctx.createBiquadFilter();
    crackleFilter.type = 'highpass';
    crackleFilter.frequency.value = 175;
    this.crackleGain.connect(crackleFilter);
    crackleFilter.connect(this.retroWetGain);

    this.retroMakeupGain.connect(this.retroWetGain);

    // Output Safety Ceiling Limiter
    this.limiter = ctx.createDynamicsCompressor();
    this.limiter.threshold.value = -1.2;
    this.limiter.knee.value = 6;
    this.limiter.ratio.value = 14;
    this.limiter.attack.value = 0.002;
    this.limiter.release.value = 0.12;

    this.originalGain.connect(this.limiter);
    this.retroWetGain.connect(this.limiter);

    this.sleepFadeGain = ctx.createGain();
    this.sleepFadeGain.gain.value = 1;

    this.masterGain = ctx.createGain();
    this.masterGain.gain.value = this.muted ? 0 : this.volume;

    this.limiter.connect(this.sleepFadeGain);
    this.sleepFadeGain.connect(this.masterGain);

    // Stereo + Main Analysers
    this.analyserMain = ctx.createAnalyser();
    this.analyserMain.fftSize = 512;
    this.analyserMain.smoothingTimeConstant = 0.78;
    this.freqBuf = new Uint8Array(new ArrayBuffer(this.analyserMain.frequencyBinCount));
    this.timeBuf = new Uint8Array(new ArrayBuffer(this.analyserMain.fftSize));

    const outSplitter = ctx.createChannelSplitter(2);
    this.analyserLeft = ctx.createAnalyser();
    this.analyserLeft.fftSize = 256;
    this.analyserLeft.smoothingTimeConstant = 0.72;
    this.analyserRight = ctx.createAnalyser();
    this.analyserRight.fftSize = 256;
    this.analyserRight.smoothingTimeConstant = 0.72;
    this.leftTimeBuf = new Uint8Array(new ArrayBuffer(this.analyserLeft.fftSize));
    this.rightTimeBuf = new Uint8Array(new ArrayBuffer(this.analyserRight.fftSize));

    this.masterGain.connect(this.analyserMain);
    this.masterGain.connect(outSplitter);
    outSplitter.connect(this.analyserLeft, 0);
    outSplitter.connect(this.analyserRight, 1);
    this.masterGain.connect(ctx.destination);

    // Start ambient noise loops once
    this.hissSource = ctx.createBufferSource();
    this.hissSource.buffer = createTapeHissBuffer(ctx);
    this.hissSource.loop = true;
    this.hissSource.connect(this.hissGain);
    this.hissSource.start();

    this.crackleSource = ctx.createBufferSource();
    this.crackleSource.buffer = createVinylCrackleBuffer(ctx);
    this.crackleSource.loop = true;
    this.crackleSource.connect(this.crackleGain);
    this.crackleSource.start();

    // Load optional AudioWorklet asynchronously and splice cleanly in-place
    if (!this.workletInitStarted) {
      this.workletInitStarted = true;
      void createRetroBitCrusherNode(ctx).then((node) => {
        if (!node || !this.shaperMakeup || !this.compressor) return;
        this.workletNode = node;
        this.workletReady = true;
        try {
          this.shaperMakeup.disconnect(this.compressor);
          this.shaperMakeup.connect(node);
          node.connect(this.compressor);
          this.applyDsp();
        } catch {
          // Keep direct bypass intact if splice fails
        }
      });
    }

    this.applyDsp();
    return ctx;
  }

  async resumeContext() {
    const ctx = this.ensureAudioGraph();
    if (ctx && ctx.state === 'suspended') {
      await ctx.resume().catch(() => {});
    }
  }

  setDsp(settings: DspSettings) {
    this.dsp = settings;
    this.applyDsp();
    this.updateWowFlutterLoop();
    this.updateNoisePlayback();
  }

  getIsWorkletActive(): boolean {
    return this.workletReady;
  }

  private applyDsp() {
    if (!this.ctx || !this.originalGain || !this.retroWetGain) return;
    const now = this.ctx.currentTime;
    const presetMakeupDb = this.makeupDbLookup.get(this.dsp.activePresetId) ?? 0;

    const { params, makeupGain } = resolveEffectiveRetroParams(
      this.dsp.params,
      this.dsp.retroIntensity,
      presetMakeupDb,
    );
    this.effectiveParams = params;

    const retroEngaged =
      this.dsp.masterEnabled &&
      this.dsp.abMode === 'B' &&
      this.dsp.retroIntensity > 0;

    // Click-free 25ms smooth A/B crossfade
    this.originalGain.gain.setTargetAtTime(retroEngaged ? 0 : 1, now, 0.018);
    this.retroWetGain.gain.setTargetAtTime(retroEngaged ? 1 : 0, now, 0.018);

    // High-Pass & Low-Pass bandwidth filters (2 cascaded stages each for real vintage roll-off)
    const hpf = clamp(params.highPassHz, 20, 1200);
    const lpf = clamp(params.lowPassHz, 1200, 20000);
    this.highPassA?.frequency.setTargetAtTime(hpf, now, 0.025);
    this.highPassB?.frequency.setTargetAtTime(hpf, now, 0.025);
    this.lowPassA?.frequency.setTargetAtTime(lpf, now, 0.025);
    this.lowPassB?.frequency.setTargetAtTime(lpf, now, 0.025);

    // 3-Band Parametric EQ
    const bassCutDb = -(clamp(params.bassReduction, 0, 100) / 100) * 14;
    const warmthBoostDb = (clamp(params.warmth, 0, 100) / 100) * 7.5;
    const trebleCutDb = -(clamp(params.trebleReduction, 0, 100) / 100) * 13;

    this.bassShelf?.gain.setTargetAtTime(bassCutDb, now, 0.025);
    this.warmthShelf?.gain.setTargetAtTime(warmthBoostDb, now, 0.025);
    this.speakerPeak?.frequency.setTargetAtTime(clamp(params.speakerPeakFreq, 500, 3800), now, 0.025);
    this.speakerPeak?.Q.setTargetAtTime(clamp(params.speakerPeakQ, 0.5, 3.5), now, 0.025);
    this.speakerPeak?.gain.setTargetAtTime(clamp(params.speakerPeakDb, 0, 11), now, 0.025);
    this.trebleShelf?.gain.setTargetAtTime(trebleCutDb, now, 0.025);

    // Harmonic Saturation WaveShaper (quantize curve updates to 2% steps to save CPU)
    if (this.shaper && this.shaperMakeup) {
      const step = Math.round(params.tapeSaturation / 2) * 2;
      if (step !== this.lastShaperStep) {
        this.lastShaperStep = step;
        if (step > 1) {
          this.shaper.curve = makeSaturationCurve(step);
        } else {
          this.shaper.curve = null;
        }
      }
      const satComp = 1 - (step / 100) * 0.16;
      this.shaperMakeup.gain.setTargetAtTime(satComp, now, 0.025);
    }

    // AudioWorklet Bit-Depth & Sample-Rate Reduction
    if (this.workletNode) {
      const pBits = this.workletNode.parameters.get('bits');
      const pDown = this.workletNode.parameters.get('downsample');
      const pColor = this.workletNode.parameters.get('color');
      pBits?.setValueAtTime(clamp(params.bitDepth, 4, 16), now);
      pDown?.setValueAtTime(clamp(params.sampleRateCrush, 1, 12), now);
      pColor?.setValueAtTime(clamp(params.digitalColor / 100, 0, 1), now);
    }

    // Analog Tape Compressor (transient softening & glue)
    if (this.compressor) {
      const compNorm = clamp(params.compression, 0, 100) / 100;
      const threshold = compNorm > 0.02 ? -2 - compNorm * 24 : 0;
      const ratio = 1 + compNorm * 5.2;
      this.compressor.threshold.setTargetAtTime(threshold, now, 0.03);
      this.compressor.ratio.setTargetAtTime(ratio, now, 0.03);
    }

    // Stereo / Mono M/S Width Matrix
    if (this.sideGain && this.midGain) {
      const widthRatio = params.monoMode ? 0 : clamp(params.stereoWidth, 0, 200) / 100;
      this.sideGain.gain.setTargetAtTime(widthRatio, now, 0.025);
      this.midGain.gain.setTargetAtTime(widthRatio > 1.25 ? 0.92 : widthRatio === 0 ? 1.04 : 1, now, 0.025);
    }

    // Parallel Dreamy Stereo Ambience
    if (this.ambienceGain) {
      const ambLevel = (clamp(params.ambience, 0, 100) / 100) * 0.42;
      this.ambienceGain.gain.setTargetAtTime(ambLevel, now, 0.03);
    }

    // Fair Perceived-Loudness Auto Level Matching
    if (this.retroMakeupGain) {
      const compGain = this.dsp.autoLevelMatch ? makeupGain : 1;
      this.retroMakeupGain.gain.setTargetAtTime(compGain, now, 0.03);
    }

    this.updateNoisePlayback();
  }

  private updateNoisePlayback() {
    if (!this.ctx || !this.hissGain || !this.crackleGain) return;
    const now = this.ctx.currentTime;
    const active =
      this.isPlaying &&
      this.dsp.masterEnabled &&
      this.dsp.abMode === 'B' &&
      this.dsp.retroIntensity > 0;

    const noiseScale = clamp(this.effectiveParams.noiseIntensity, 0, 100) / 100;
    const targetHiss = active
      ? (clamp(this.effectiveParams.tapeHiss, 0, 100) / 100) * noiseScale * 0.14
      : 0;
    const targetCrackle = active
      ? (clamp(this.effectiveParams.vinylCrackle, 0, 100) / 100) * noiseScale * 0.25
      : 0;

    this.hissGain.gain.setTargetAtTime(targetHiss, now, 0.05);
    this.crackleGain.gain.setTargetAtTime(targetCrackle, now, 0.05);
  }

  private updateWowFlutterLoop() {
    const retroActive =
      this.isPlaying &&
      this.dsp.masterEnabled &&
      this.dsp.abMode === 'B' &&
      this.dsp.retroIntensity > 0;
    const hasMod =
      retroActive &&
      (this.effectiveParams.wow > 1 || this.effectiveParams.flutter > 1);

    const activeAudio = this.decks[this.activeDeck];
    setPreservesPitch(activeAudio, !hasMod);

    if (!hasMod) {
      if (this.flutterRaf !== null) {
        cancelAnimationFrame(this.flutterRaf);
        this.flutterRaf = null;
      }
      activeAudio.playbackRate = this.baseSpeed;
      return;
    }

    if (this.flutterRaf !== null) return;
    this.flutterStart = performance.now();

    const tick = (now: number) => {
      const stillOn =
        this.isPlaying &&
        this.dsp.masterEnabled &&
        this.dsp.abMode === 'B' &&
        this.dsp.retroIntensity > 0 &&
        (this.effectiveParams.wow > 1 || this.effectiveParams.flutter > 1);

      if (!stillOn) {
        this.flutterRaf = null;
        this.decks[this.activeDeck].playbackRate = this.baseSpeed;
        setPreservesPitch(this.decks[this.activeDeck], true);
        return;
      }

      const t = (now - this.flutterStart) / 1000;
      const wowDepth = (clamp(this.effectiveParams.wow, 0, 100) / 100) * 0.018;
      const flutterDepth = (clamp(this.effectiveParams.flutter, 0, 100) / 100) * 0.008;

      // Separate slow capstan drift (0.38 Hz) and fast pinch-roller warble (5.6 Hz)
      const wowWave = Math.sin(2 * Math.PI * 0.38 * t) * wowDepth;
      const flutterWave =
        (Math.sin(2 * Math.PI * 5.6 * t) * 0.7 + Math.sin(2 * Math.PI * 8.1 * t) * 0.3) *
        flutterDepth;

      this.decks[this.activeDeck].playbackRate = clamp(
        this.baseSpeed * (1 + wowWave + flutterWave),
        0.4,
        2.5,
      );
      this.flutterRaf = requestAnimationFrame(tick);
    };

    this.flutterRaf = requestAnimationFrame(tick);
  }

  setVolume(volume: number) {
    this.volume = clamp(volume, 0, 1);
    if (this.ctx && this.masterGain) {
      this.masterGain.gain.setTargetAtTime(this.muted ? 0 : this.volume, this.ctx.currentTime, 0.015);
    } else {
      this.decks.forEach((a) => (a.volume = this.muted ? 0 : this.volume));
    }
  }

  setMuted(muted: boolean) {
    this.muted = muted;
    if (this.ctx && this.masterGain) {
      this.masterGain.gain.setTargetAtTime(this.muted ? 0 : this.volume, this.ctx.currentTime, 0.015);
    } else {
      this.decks.forEach((a) => (a.volume = this.muted ? 0 : this.volume));
    }
  }

  setSleepFade(factor: number) {
    if (this.ctx && this.sleepFadeGain) {
      this.sleepFadeGain.gain.setTargetAtTime(clamp(factor, 0, 1), this.ctx.currentTime, 0.08);
    }
  }

  setPlaybackSpeed(speed: number) {
    this.baseSpeed = clamp(speed, 0.5, 2.0);
    if (!this.flutterRaf) {
      this.decks[this.activeDeck].playbackRate = this.baseSpeed;
    }
  }

  setCrossfadeSeconds(seconds: number) {
    this.crossfadeSeconds = clamp(seconds, 0, 8);
  }

  private setDeckUrl(deckIdx: 0 | 1, trackId: string, blob: Blob) {
    const old = this.deckUrls[deckIdx];
    if (old) URL.revokeObjectURL(old);
    const nextUrl = URL.createObjectURL(blob);
    this.deckUrls[deckIdx] = nextUrl;
    this.deckTrackIds[deckIdx] = trackId;
    this.decks[deckIdx].src = nextUrl;
    this.decks[deckIdx].load();
  }

  async loadTrack(track: TrackRecord, blob: Blob, startPosition = 0, autoPlay = false) {
    this.crossfading = false;
    this.currentTrackMeta = track;
    this.ensureAudioGraph();

    const deckIdx = this.activeDeck;
    const otherIdx: 0 | 1 = deckIdx === 0 ? 1 : 0;

    this.decks[otherIdx].pause();
    if (this.deckGains[otherIdx] && this.ctx) {
      this.deckGains[otherIdx]!.gain.setTargetAtTime(0, this.ctx.currentTime, 0.02);
    }
    if (this.deckGains[deckIdx] && this.ctx) {
      this.deckGains[deckIdx]!.gain.setTargetAtTime(1, this.ctx.currentTime, 0.02);
    }

    const audio = this.decks[deckIdx];
    if (this.deckTrackIds[deckIdx] !== track.id) {
      this.setDeckUrl(deckIdx, track.id, blob);
    }

    audio.playbackRate = this.baseSpeed;

    if (startPosition > 0) {
      const applySeek = () => {
        if (Number.isFinite(audio.duration) && startPosition < audio.duration) {
          audio.currentTime = startPosition;
        }
      };
      if (audio.readyState >= 1) applySeek();
      else audio.addEventListener('loadedmetadata', applySeek, { once: true });
    }

    this.updateMediaSession(track);
    if (autoPlay) await this.play();
  }

  async crossfadeToTrack(track: TrackRecord, blob: Blob, durationSec: number) {
    this.ensureAudioGraph();
    if (!this.ctx) {
      await this.loadTrack(track, blob, 0, true);
      return;
    }

    const fade = clamp(durationSec, 0.25, 8);
    const outIdx = this.activeDeck;
    const inIdx: 0 | 1 = outIdx === 0 ? 1 : 0;
    const outAudio = this.decks[outIdx];
    const inAudio = this.decks[inIdx];
    const outGain = this.deckGains[outIdx];
    const inGain = this.deckGains[inIdx];

    this.setDeckUrl(inIdx, track.id, blob);
    inAudio.currentTime = 0;
    inAudio.playbackRate = this.baseSpeed;
    this.currentTrackMeta = track;
    this.activeDeck = inIdx;
    this.crossfading = true;

    const now = this.ctx.currentTime;
    if (outGain && inGain) {
      outGain.gain.cancelScheduledValues(now);
      outGain.gain.setValueAtTime(outGain.gain.value, now);
      outGain.gain.linearRampToValueAtTime(0, now + fade);

      inGain.gain.cancelScheduledValues(now);
      inGain.gain.setValueAtTime(0, now);
      inGain.gain.linearRampToValueAtTime(1, now + fade);
    }

    await this.resumeContext();
    try {
      await inAudio.play();
      this.updateMediaSession(track);
    } catch {
      this.callbacks?.onError('Playback blocked by browser autoplay policy. Press Play to start.');
    }

    window.setTimeout(() => {
      outAudio.pause();
      outAudio.currentTime = 0;
      this.crossfading = false;
    }, fade * 1000 + 80);
  }

  preloadStandby(trackId: string, blob: Blob) {
    const standby: 0 | 1 = this.activeDeck === 0 ? 1 : 0;
    if (this.deckTrackIds[standby] === trackId) return;
    if (!this.decks[standby].paused) return;
    this.setDeckUrl(standby, trackId, blob);
  }

  async play(): Promise<void> {
    await this.resumeContext();
    const audio = this.decks[this.activeDeck];
    if (!audio.src) return;
    try {
      await audio.play();
    } catch {
      this.callbacks?.onError('Press Play again to unlock audio playback in your browser.');
    }
  }

  pause(): void {
    this.decks[this.activeDeck].pause();
  }

  stop(): void {
    this.crossfading = false;
    this.decks.forEach((audio) => {
      audio.pause();
      audio.currentTime = 0;
    });
    this.isPlaying = false;
    this.callbacks?.onPlayStateChange(false);
    this.callbacks?.onTimeUpdate(0, this.getDuration());
    this.updateNoisePlayback();
    this.updateWowFlutterLoop();
  }

  seek(seconds: number): void {
    const audio = this.decks[this.activeDeck];
    const dur = this.getDuration();
    if (dur <= 0) return;
    audio.currentTime = clamp(seconds, 0, Math.max(0, dur - 0.05));
    this.callbacks?.onTimeUpdate(audio.currentTime, dur);
  }

  seekBy(deltaSeconds: number): void {
    this.seek(this.getCurrentTime() + deltaSeconds);
  }

  getCurrentTime(): number {
    return this.decks[this.activeDeck].currentTime || 0;
  }

  getDuration(): number {
    const d = this.decks[this.activeDeck].duration;
    return Number.isFinite(d) ? d : 0;
  }

  getIsPlaying(): boolean {
    return this.isPlaying;
  }

  unloadTrackIfActive(trackId: string) {
    this.decks.forEach((audio, idx) => {
      if (this.deckTrackIds[idx] === trackId) {
        audio.pause();
        audio.src = '';
        audio.load();
        if (this.deckUrls[idx]) {
          URL.revokeObjectURL(this.deckUrls[idx]!);
          this.deckUrls[idx] = null;
        }
        this.deckTrackIds[idx] = null;
      }
    });
  }

  readAnalyserFrame(): AnalyserFrame | null {
    if (!this.analyserMain || !this.analyserLeft || !this.analyserRight) return null;

    this.analyserMain.getByteFrequencyData(this.freqBuf);
    this.analyserMain.getByteTimeDomainData(this.timeBuf);
    this.analyserLeft.getByteTimeDomainData(this.leftTimeBuf);
    this.analyserRight.getByteTimeDomainData(this.rightTimeBuf);

    let sumL = 0;
    let peakL = 0;
    for (let i = 0; i < this.leftTimeBuf.length; i++) {
      const s = (this.leftTimeBuf[i] - 128) / 128;
      sumL += s * s;
      if (Math.abs(s) > peakL) peakL = Math.abs(s);
    }

    let sumR = 0;
    let peakR = 0;
    for (let i = 0; i < this.rightTimeBuf.length; i++) {
      const s = (this.rightTimeBuf[i] - 128) / 128;
      sumR += s * s;
      if (Math.abs(s) > peakR) peakR = Math.abs(s);
    }

    return {
      leftLevel: Math.sqrt(sumL / this.leftTimeBuf.length),
      rightLevel: Math.sqrt(sumR / this.rightTimeBuf.length),
      leftPeak: peakL,
      rightPeak: peakR,
      frequencyData: this.freqBuf,
      timeData: this.timeBuf,
    };
  }

  private updateMediaSession(track: TrackRecord) {
    if (typeof navigator === 'undefined' || !('mediaSession' in navigator)) return;
    try {
      navigator.mediaSession.metadata = new MediaMetadata({
        title: track.title,
        artist: track.artist,
        album: track.album,
        artwork: track.coverArt
          ? [{ src: track.coverArt, sizes: '512x512', type: 'image/jpeg' }]
          : [],
      });
    } catch {
      // Ignore
    }
  }

  bindMediaSessionHandlers(handlers: {
    onPlay: () => void;
    onPause: () => void;
    onNext: () => void;
    onPrev: () => void;
    onSeekTo: (time: number) => void;
  }) {
    if (typeof navigator === 'undefined' || !('mediaSession' in navigator)) return;
    try {
      navigator.mediaSession.setActionHandler('play', handlers.onPlay);
      navigator.mediaSession.setActionHandler('pause', handlers.onPause);
      navigator.mediaSession.setActionHandler('nexttrack', handlers.onNext);
      navigator.mediaSession.setActionHandler('previoustrack', handlers.onPrev);
      navigator.mediaSession.setActionHandler('seekto', (details) => {
        if (typeof details.seekTime === 'number') handlers.onSeekTo(details.seekTime);
      });
    } catch {
      // Ignore
    }
  }

  getActiveTrackMeta(): TrackRecord | null {
    return this.currentTrackMeta;
  }

  dispose() {
    if (this.flutterRaf !== null) {
      cancelAnimationFrame(this.flutterRaf);
      this.flutterRaf = null;
    }
    this.boundHandlers.forEach((fn) => fn());
    this.boundHandlers = [];
    this.decks.forEach((audio, idx) => {
      audio.pause();
      audio.src = '';
      if (this.deckUrls[idx]) {
        URL.revokeObjectURL(this.deckUrls[idx]!);
        this.deckUrls[idx] = null;
      }
    });
    try {
      this.hissSource?.stop();
      this.crackleSource?.stop();
      void this.ctx?.close();
    } catch {
      // Ignore
    }
    this.ctx = null;
  }
}

export const audioEngine = new RetroAudioEngine();
