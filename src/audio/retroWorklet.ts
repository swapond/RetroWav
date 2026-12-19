/**
 * Self-contained AudioWorkletProcessor loaded from a Blob URL so
 * 1990s Vintage CD bit-depth reduction & sample-rate decimation run
 * cleanly off the main thread without external asset paths.
 */
const WORKLET_CODE = `
class RetroBitCrusherProcessor extends AudioWorkletProcessor {
  static get parameterDescriptors() {
    return [
      { name: 'bits', defaultValue: 16, minValue: 4, maxValue: 16, automationRate: 'k-rate' },
      { name: 'downsample', defaultValue: 1, minValue: 1, maxValue: 12, automationRate: 'k-rate' },
      { name: 'color', defaultValue: 0, minValue: 0, maxValue: 1, automationRate: 'k-rate' }
    ];
  }

  constructor() {
    super();
    this.phase = 0;
    this.holdL = 0;
    this.holdR = 0;
  }

  process(inputs, outputs, parameters) {
    const input = inputs[0];
    const output = outputs[0];
    if (!input || input.length === 0 || !output || output.length === 0) {
      return true;
    }

    const bits = parameters.bits[0];
    const downsample = Math.max(1, Math.round(parameters.downsample[0]));
    const color = parameters.color[0];

    const bypass = bits >= 15.9 && downsample <= 1 && color <= 0.001;
    const inL = input[0];
    const inR = input[1] || inL;
    const outL = output[0];
    const outR = output[1];

    if (bypass) {
      outL.set(inL);
      if (outR) outR.set(inR);
      return true;
    }

    const levels = Math.pow(2, bits - 1);
    const invLevels = 1 / levels;
    const mix = Math.min(1, Math.max(0.25, color > 0 ? 0.5 + color * 0.5 : 1));

    for (let i = 0; i < inL.length; i++) {
      this.phase++;
      if (this.phase >= downsample) {
        this.phase = 0;
        let sL = inL[i];
        let sR = inR[i];
        if (bits < 15.9) {
          // Mild early-DAC rounding quantization
          sL = Math.round(sL * levels) * invLevels;
          sR = Math.round(sR * levels) * invLevels;
        }
        // Subtle crossover nonlinearity typical of early 16-bit R-2R DACs
        if (color > 0.01) {
          const edge = color * 0.012;
          if (Math.abs(sL) < edge) sL *= 0.6;
          if (Math.abs(sR) < edge) sR *= 0.6;
        }
        this.holdL = sL;
        this.holdR = sR;
      }

      outL[i] = inL[i] * (1 - mix) + this.holdL * mix;
      if (outR) {
        outR[i] = inR[i] * (1 - mix) + this.holdR * mix;
      }
    }

    return true;
  }
}

registerProcessor('retro-bitcrusher', RetroBitCrusherProcessor);
`;

export async function createRetroBitCrusherNode(
  ctx: AudioContext,
): Promise<AudioWorkletNode | null> {
  if (!ctx.audioWorklet || typeof AudioWorkletNode === 'undefined') {
    return null;
  }
  try {
    const blob = new Blob([WORKLET_CODE], { type: 'application/javascript' });
    const url = URL.createObjectURL(blob);
    try {
      await ctx.audioWorklet.addModule(url);
    } finally {
      URL.revokeObjectURL(url);
    }
    return new AudioWorkletNode(ctx, 'retro-bitcrusher', {
      numberOfInputs: 1,
      numberOfOutputs: 1,
      outputChannelCount: [2],
    });
  } catch {
    return null;
  }
}
