export type MechanicalSound = 'play' | 'stop' | 'eject' | 'key' | 'toggle' | 'detent';

class MechanicalSfxPlayer {
  private ctx: AudioContext | null = null;
  private enabled = true;
  private lastDetent = 0;

  setEnabled(enabled: boolean) {
    this.enabled = enabled;
  }

  private ensureContext(): AudioContext | null {
    if (!this.enabled || typeof window === 'undefined') return null;
    try {
      if (!this.ctx) {
        const AudioCtx = window.AudioContext || (window as unknown as { webkitAudioContext: typeof AudioContext }).webkitAudioContext;
        if (!AudioCtx) return null;
        this.ctx = new AudioCtx();
      }
      if (this.ctx.state === 'suspended') {
        void this.ctx.resume().catch(() => {});
      }
      return this.ctx;
    } catch {
      return null;
    }
  }

  play(sound: MechanicalSound) {
    const ctx = this.ensureContext();
    if (!ctx) return;
    const now = ctx.currentTime;

    if (sound === 'detent') {
      // Rate-limit knob ticks so dragging sounds refined, not buzzy
      if (now - this.lastDetent < 0.045) return;
      this.lastDetent = now;
    }

    switch (sound) {
      case 'play':
        this.noiseBurst(ctx, now, 0.032, 1600, 1.4, 0.14);
        this.bodyThump(ctx, now, 130, 58, 0.065, 0.18);
        this.noiseBurst(ctx, now + 0.035, 0.02, 2400, 2.0, 0.08);
        break;
      case 'stop':
        this.noiseBurst(ctx, now, 0.026, 2100, 1.6, 0.15);
        this.bodyThump(ctx, now, 175, 72, 0.05, 0.16);
        break;
      case 'eject':
        this.noiseBurst(ctx, now, 0.04, 1300, 1.2, 0.14);
        this.bodyThump(ctx, now, 160, 50, 0.09, 0.2);
        this.noiseBurst(ctx, now + 0.065, 0.035, 1900, 1.5, 0.1);
        this.bodyThump(ctx, now + 0.075, 110, 44, 0.08, 0.12);
        break;
      case 'key':
        this.noiseBurst(ctx, now, 0.018, 2200, 2.0, 0.09);
        this.bodyThump(ctx, now, 220, 95, 0.032, 0.09);
        break;
      case 'toggle':
        this.noiseBurst(ctx, now, 0.016, 2900, 2.8, 0.11);
        this.bodyThump(ctx, now, 280, 110, 0.025, 0.08);
        break;
      case 'detent':
        this.noiseBurst(ctx, now, 0.008, 3200, 3.0, 0.045);
        break;
    }
  }

  private bodyThump(
    ctx: AudioContext,
    startTime: number,
    startFreq: number,
    endFreq: number,
    duration: number,
    volume: number,
  ) {
    const osc = ctx.createOscillator();
    const gain = ctx.createGain();
    osc.type = 'triangle';
    osc.frequency.setValueAtTime(startFreq, startTime);
    osc.frequency.exponentialRampToValueAtTime(Math.max(20, endFreq), startTime + duration);

    gain.gain.setValueAtTime(volume, startTime);
    gain.gain.exponentialRampToValueAtTime(0.0001, startTime + duration);

    osc.connect(gain);
    gain.connect(ctx.destination);
    osc.start(startTime);
    osc.stop(startTime + duration + 0.01);
  }

  private noiseBurst(
    ctx: AudioContext,
    startTime: number,
    duration: number,
    centerFreq: number,
    q: number,
    volume: number,
  ) {
    const sampleCount = Math.max(1, Math.floor(ctx.sampleRate * duration));
    const buffer = ctx.createBuffer(1, sampleCount, ctx.sampleRate);
    const data = buffer.getChannelData(0);
    for (let i = 0; i < sampleCount; i++) {
      const env = Math.pow(1 - i / sampleCount, 2.2);
      data[i] = (Math.random() * 2 - 1) * env;
    }
    const source = ctx.createBufferSource();
    source.buffer = buffer;

    const filter = ctx.createBiquadFilter();
    filter.type = 'bandpass';
    filter.frequency.value = centerFreq;
    filter.Q.value = q;

    const gain = ctx.createGain();
    gain.gain.value = volume;

    source.connect(filter);
    filter.connect(gain);
    gain.connect(ctx.destination);
    source.start(startTime);
  }
}

export const mechanicalSfx = new MechanicalSfxPlayer();
