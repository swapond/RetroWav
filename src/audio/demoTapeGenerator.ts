import { TrackRecord } from '../types/audio';

export interface GeneratedDemoTrack {
  track: TrackRecord;
  blob: Blob;
}

const SAMPLE_RATE = 22050;

function midiToFreq(midi: number): number {
  return 440 * Math.pow(2, (midi - 69) / 12);
}

function encodeWavStereo(left: Float32Array, right: Float32Array, sampleRate: number): Blob {
  const numFrames = left.length;
  const bytesPerSample = 2;
  const numChannels = 2;
  const dataSize = numFrames * numChannels * bytesPerSample;
  const buffer = new ArrayBuffer(44 + dataSize);
  const view = new DataView(buffer);

  const writeString = (offset: number, str: string) => {
    for (let i = 0; i < str.length; i++) {
      view.setUint8(offset + i, str.charCodeAt(i));
    }
  };

  writeString(0, 'RIFF');
  view.setUint32(4, 36 + dataSize, true);
  writeString(8, 'WAVE');
  writeString(12, 'fmt ');
  view.setUint32(16, 16, true); // PCM chunk
  view.setUint16(20, 1, true); // linear PCM
  view.setUint16(22, numChannels, true);
  view.setUint32(24, sampleRate, true);
  view.setUint32(28, sampleRate * numChannels * bytesPerSample, true);
  view.setUint16(32, numChannels * bytesPerSample, true);
  view.setUint16(34, 16, true); // 16-bit
  writeString(36, 'data');
  view.setUint32(40, dataSize, true);

  let offset = 44;
  for (let i = 0; i < numFrames; i++) {
    const l = Math.max(-1, Math.min(1, left[i]));
    const r = Math.max(-1, Math.min(1, right[i]));
    view.setInt16(offset, l < 0 ? l * 0x8000 : l * 0x7fff, true);
    view.setInt16(offset + 2, r < 0 ? r * 0x8000 : r * 0x7fff, true);
    offset += 4;
  }

  return new Blob([buffer], { type: 'audio/wav' });
}

/**
 * Simple one-pole lowpass helper to soften digital oscillators into warm analog pads.
 */
function applyWarmLowpass(buf: Float32Array, alpha: number) {
  let y = 0;
  for (let i = 0; i < buf.length; i++) {
    y += alpha * (buf[i] - y);
    buf[i] = y;
  }
}

function normalizeAndFade(left: Float32Array, right: Float32Array, targetPeak = 0.78) {
  let peak = 0;
  for (let i = 0; i < left.length; i++) {
    peak = Math.max(peak, Math.abs(left[i]), Math.abs(right[i]));
  }
  const scale = peak > 0 ? targetPeak / peak : 1;
  const fadeIn = Math.floor(SAMPLE_RATE * 0.4);
  const fadeOut = Math.floor(SAMPLE_RATE * 1.4);

  for (let i = 0; i < left.length; i++) {
    let env = 1;
    if (i < fadeIn) env = i / fadeIn;
    if (i > left.length - fadeOut) env = Math.max(0, (left.length - i) / fadeOut);
    left[i] *= scale * env;
    right[i] *= scale * env;
  }
}

function renderTrack(config: {
  durationSec: number;
  bpm: number;
  chords: number[][];
  bassNotes: number[];
  arpPattern: number[];
  cutoffAlpha: number;
  hasKick: boolean;
  hasLead: boolean;
  leadNotes?: number[];
}): Blob {
  const numFrames = Math.floor(config.durationSec * SAMPLE_RATE);
  const left = new Float32Array(numFrames);
  const right = new Float32Array(numFrames);
  const beatDur = 60 / config.bpm;
  const barDur = beatDur * 4;

  // Deterministic phases for warm analog detuned ensemble
  for (let i = 0; i < numFrames; i++) {
    const t = i / SAMPLE_RATE;
    const barIdx = Math.floor(t / barDur) % config.chords.length;
    const barTime = t % barDur;
    const beatTime = t % beatDur;
    const chord = config.chords[barIdx];

    // Smooth bar envelope
    const padAttack = Math.min(1, barTime / 0.25);
    const padRelease = Math.min(1, Math.max(0, (barDur - barTime) / 0.35));
    const padEnv = padAttack * padRelease;

    // 1. Warm detuned Juno-style pad chords with stereo spread
    let padL = 0;
    let padR = 0;
    for (let c = 0; c < chord.length; c++) {
      const f = midiToFreq(chord[c]);
      const chorus = 0.0028 * Math.sin(2 * Math.PI * (0.45 + c * 0.13) * t);
      const wL = Math.sin(2 * Math.PI * f * (1 - 0.003 + chorus) * t) + 0.35 * Math.sin(2 * Math.PI * f * 2 * t);
      const wR = Math.sin(2 * Math.PI * f * (1 + 0.003 - chorus) * t) + 0.35 * Math.sin(2 * Math.PI * f * 2 * (1 + 0.002) * t);
      const pan = c % 2 === 0 ? 0.65 : 0.35;
      padL += wL * pan;
      padR += wR * (1 - pan);
    }
    const padScale = 0.12 * padEnv;
    let sL = padL * padScale;
    let sR = padR * padScale;

    // 2. Warm analog bass pulse (eighth notes)
    const bassMidi = config.bassNotes[barIdx];
    const bassFreq = midiToFreq(bassMidi);
    const eighthDur = beatDur * 0.5;
    const eighthTime = t % eighthDur;
    const bassEnv = Math.exp(-eighthTime * (config.hasKick ? 5.2 : 2.8));
    const bassWave =
      Math.sin(2 * Math.PI * bassFreq * t) * 0.75 +
      Math.sin(2 * Math.PI * bassFreq * 2 * t) * 0.25;
    const bassSample = bassWave * bassEnv * 0.26;
    sL += bassSample;
    sR += bassSample;

    // 3. Stereo ping-pong arpeggio
    const stepDur = beatDur * 0.5;
    const stepIdx = Math.floor(t / stepDur);
    const stepTime = t % stepDur;
    const noteOffset = config.arpPattern[stepIdx % config.arpPattern.length];
    if (noteOffset >= 0) {
      const arpMidi = chord[noteOffset % chord.length] + 12;
      const arpFreq = midiToFreq(arpMidi);
      const arpEnv = Math.exp(-stepTime * 7.5);
      const arpWave = Math.sin(2 * Math.PI * arpFreq * t) + 0.28 * Math.sin(2 * Math.PI * arpFreq * 3 * t);
      const arpPan = stepIdx % 2 === 0 ? 0.76 : 0.24;
      sL += arpWave * arpEnv * 0.12 * arpPan;
      sR += arpWave * arpEnv * 0.12 * (1 - arpPan);
    }

    // 4. Optional soft nostalgic lead line
    if (config.hasLead && config.leadNotes && config.leadNotes.length > 0) {
      const leadStepDur = beatDur;
      const leadIdx = Math.floor(t / leadStepDur) % config.leadNotes.length;
      const leadMidi = config.leadNotes[leadIdx];
      if (leadMidi > 0) {
        const lt = t % leadStepDur;
        const vib = 1 + 0.004 * Math.sin(2 * Math.PI * 5.2 * t);
        const lf = midiToFreq(leadMidi) * vib;
        const lEnv = Math.min(1, lt / 0.04) * Math.exp(-lt * 2.1);
        const lWave = Math.sin(2 * Math.PI * lf * t) * 0.72 + Math.sin(2 * Math.PI * lf * 2 * t) * 0.22;
        sL += lWave * lEnv * 0.11;
        sR += lWave * lEnv * 0.13;
      }
    }

    // 5. Optional soft analog kick drum on beats
    if (config.hasKick) {
      const kickEnv = Math.exp(-beatTime * 16);
      const kickFreq = 50 + 95 * Math.exp(-beatTime * 34);
      const kick = Math.sin(2 * Math.PI * kickFreq * beatTime) * kickEnv * 0.34;
      sL += kick;
      sR += kick;

      // Subtle off-beat brush hi-hat
      const hatTime = (t + beatDur * 0.5) % beatDur;
      if (hatTime < 0.06) {
        const hatEnv = Math.exp(-hatTime * 75);
        const pseudo = Math.sin(i * 12.9898) * 43758.5453;
        const noise = (pseudo - Math.floor(pseudo)) * 2 - 1;
        const hat = noise * hatEnv * 0.06;
        sL += hat * 0.85;
        sR += hat * 1.15;
      }
    }

    left[i] = sL;
    right[i] = sR;
  }

  // Soft analog low-pass warmth
  applyWarmLowpass(left, config.cutoffAlpha);
  applyWarmLowpass(right, config.cutoffAlpha);

  // Add subtle stereo ping-pong tape echo (375ms)
  const delaySamples = Math.floor(SAMPLE_RATE * (beatDur * 0.75));
  for (let i = delaySamples; i < numFrames; i++) {
    left[i] += right[i - delaySamples] * 0.24;
    right[i] += left[i - delaySamples] * 0.2;
  }

  normalizeAndFade(left, right, 0.78);
  return encodeWavStereo(left, right, SAMPLE_RATE);
}

export function generateDemoTape(): GeneratedDemoTrack[] {
  const now = Date.now();

  const definitions = [
    {
      id: 'demo_midnight_highway',
      title: 'Midnight Highway',
      artist: 'RETRO.WAVE Studio',
      album: 'Demo Mix · Side A',
      durationSec: 26,
      bpm: 94,
      chords: [
        [57, 60, 64, 67], // Am7
        [53, 57, 60, 64], // Fmaj7
        [60, 64, 67, 71], // Cmaj7
        [55, 59, 62, 67], // G6
      ],
      bassNotes: [33, 29, 36, 31],
      arpPattern: [0, 2, 1, 3, 2, 1, 3, 0],
      cutoffAlpha: 0.32,
      hasKick: true,
      hasLead: true,
      leadNotes: [76, 0, 74, 72, 71, 0, 72, 69, 72, 0, 76, 79, 74, 0, 71, 0],
    },
    {
      id: 'demo_rain_on_acrylic',
      title: 'Rain on Acrylic',
      artist: 'Cassette Collective',
      album: 'Demo Mix · Side A',
      durationSec: 24,
      bpm: 78,
      chords: [
        [62, 65, 69, 72], // Dm9
        [55, 59, 62, 65], // G7
        [60, 64, 67, 71], // Cmaj7
        [57, 60, 64, 67], // Am7
      ],
      bassNotes: [38, 31, 36, 33],
      arpPattern: [0, 1, 2, 3, -1, 2, 1, 0],
      cutoffAlpha: 0.22,
      hasKick: false,
      hasLead: true,
      leadNotes: [72, 74, 0, 76, 71, 0, 69, 67, 72, 0, 74, 0, 69, 0, 0, 0],
    },
    {
      id: 'demo_amber_dusk',
      title: 'Amber Dusk (Side B)',
      artist: 'Koji Takahashi',
      album: 'Demo Mix · Side B',
      durationSec: 26,
      bpm: 86,
      chords: [
        [53, 57, 60, 64], // Fmaj7
        [52, 55, 59, 62], // Em7
        [50, 53, 57, 60], // Dm7
        [60, 64, 67, 71], // Cmaj7
      ],
      bassNotes: [41, 40, 38, 36],
      arpPattern: [0, 3, 2, 1, 3, 2, 0, 1],
      cutoffAlpha: 0.27,
      hasKick: true,
      hasLead: false,
    },
  ];

  return definitions.map((def, idx) => {
    const blob = renderTrack(def);
    const track: TrackRecord = {
      id: def.id,
      title: def.title,
      artist: def.artist,
      album: def.album,
      format: 'WAV',
      duration: def.durationSec,
      size: blob.size,
      sampleRate: SAMPLE_RATE,
      bitrateKbps: Math.round((blob.size * 8) / def.durationSec / 1000),
      addedAt: now - (definitions.length - idx) * 1000,
      isFavorite: idx === 0,
      isDemo: true,
      mimeType: 'audio/wav',
    };
    return { track, blob };
  });
}
