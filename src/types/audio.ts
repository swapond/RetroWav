export type HardwareTheme = 'walkman' | 'silver' | 'neon' | 'cream';

export type AppSection = 'player' | 'library' | 'effects' | 'visualizer' | 'settings';

export type RepeatMode = 'off' | 'all' | 'one';

export type VisualizerMode = 'vu' | 'spectrum' | 'waveform' | 'led';

export type LibrarySort = 'recent' | 'title' | 'artist';

export type AbMode = 'A' | 'B'; // A = Original Clean, B = Retro Processed

export type PlaybackStatus =
  | 'stopped'
  | 'playing'
  | 'paused'
  | 'loading'
  | 'rewinding'
  | 'fastforwarding'
  | 'error';

export interface TrackRecord {
  id: string;
  title: string;
  artist: string;
  album: string;
  format: string;
  duration: number;
  size: number;
  sampleRate?: number;
  bitrateKbps?: number;
  coverArt?: string;
  addedAt: number;
  lastPlayedAt?: number;
  isFavorite: boolean;
  isDemo?: boolean;
  mimeType: string;
}

export interface PlaylistRecord {
  id: string;
  name: string;
  trackIds: string[];
  createdAt: number;
}

/**
 * Full real-time multi-stage Retro Audio parameter vector.
 */
export interface RetroParams {
  // Tone & Bandwidth
  highPassHz: number; // 20..800 Hz
  lowPassHz: number; // 1800..20000 Hz
  warmth: number; // 0..100 (low-mid 250 Hz analog fullness)
  bassReduction: number; // 0..100 (cuts sub/low shelf at 95 Hz)
  trebleReduction: number; // 0..100 (cuts high shelf at 4.6 kHz)
  speakerPeakFreq: number; // 600..3200 Hz (vintage cone/horn resonance)
  speakerPeakDb: number; // 0..10 dB
  speakerPeakQ: number; // 0.5..3.2

  // Coloration & Dynamics
  tapeSaturation: number; // 0..100 (harmonic soft-clipping drive)
  compression: number; // 0..100 (analog tape/optical compression)
  bitDepth: number; // 4..16 bits (16 = clean)
  sampleRateCrush: number; // 1..12 downsample factor (1 = clean)
  digitalColor: number; // 0..100 (subtle early DAC HF ring/edge)

  // Motion & Space
  wow: number; // 0..100 (slow capstan drift)
  flutter: number; // 0..100 (fast pinch-roller warble)
  monoMode: boolean; // force strict mono
  stereoWidth: number; // 0..200 (%) 0 = mono, 100 = natural, 200 = wide
  ambience: number; // 0..100 (dreamy stereo room/plate tail)

  // Noise layers
  vinylCrackle: number; // 0..100
  tapeHiss: number; // 0..100
  noiseIntensity: number; // 0..100 master noise multiplier
}

export interface RetroPreset {
  id: string;
  code: string;
  name: string;
  shortName: string;
  era: string;
  description: string;
  /** Loudness compensation gain multiplier at 100% intensity for fair A/B matching */
  makeupDb: number;
  params: RetroParams;
  isCustom?: boolean;
}

export interface DspSettings {
  masterEnabled: boolean; // Effect bypass toggle
  abMode: AbMode; // A = Original, B = Retro
  activePresetId: string;
  retroIntensity: number; // 0..100
  params: RetroParams; // Editable Custom Sound Studio target params
  autoLevelMatch: boolean;
}

export interface PlayerPreferences {
  theme: HardwareTheme;
  volume: number; // 0..1
  muted: boolean;
  repeat: RepeatMode;
  shuffle: boolean;
  playbackSpeed: number; // 0.5..2.0
  crossfadeSeconds: number; // 0..8
  gapless: boolean;
  mechanicalSfx: boolean;
  visualizerMode: VisualizerMode;
  lastTrackId: string | null;
  lastPosition: number;
}

export interface ToastNotice {
  id: string;
  tone: 'info' | 'success' | 'error';
  message: string;
}

export const CLEAN_RETRO_PARAMS: RetroParams = {
  highPassHz: 20,
  lowPassHz: 20000,
  warmth: 0,
  bassReduction: 0,
  trebleReduction: 0,
  speakerPeakFreq: 1400,
  speakerPeakDb: 0,
  speakerPeakQ: 1.2,
  tapeSaturation: 0,
  compression: 0,
  bitDepth: 16,
  sampleRateCrush: 1,
  digitalColor: 0,
  wow: 0,
  flutter: 0,
  monoMode: false,
  stereoWidth: 100,
  ambience: 0,
  vinylCrackle: 0,
  tapeHiss: 0,
  noiseIntensity: 100,
};

export const RETRO_PRESETS: RetroPreset[] = [
  {
    id: 'radio_1950',
    code: 'A',
    name: '1950s Old Radio',
    shortName: '50s Radio',
    era: '1950s',
    description: 'Mono AM bandwidth, vintage paper-cone resonance, gentle tube warmth, and soft analog static.',
    makeupDb: 3.8,
    params: {
      highPassHz: 340,
      lowPassHz: 3400,
      warmth: 24,
      bassReduction: 75,
      trebleReduction: 68,
      speakerPeakFreq: 1450,
      speakerPeakDb: 7.2,
      speakerPeakQ: 1.45,
      tapeSaturation: 42,
      compression: 58,
      bitDepth: 16,
      sampleRateCrush: 1,
      digitalColor: 0,
      wow: 8,
      flutter: 10,
      monoMode: true,
      stereoWidth: 0,
      ambience: 6,
      vinylCrackle: 18,
      tapeHiss: 34,
      noiseIntensity: 68,
    },
  },
  {
    id: 'vinyl_1960',
    code: 'B',
    name: '1960s Vinyl Record',
    shortName: '60s Vinyl',
    era: '1960s',
    description: 'Warm analog balance, soft harmonic glow, authentic surface crackle, gentle roll-off, slight stereo narrowing.',
    makeupDb: 1.6,
    params: {
      highPassHz: 38,
      lowPassHz: 11800,
      warmth: 58,
      bassReduction: 8,
      trebleReduction: 26,
      speakerPeakFreq: 950,
      speakerPeakDb: 1.8,
      speakerPeakQ: 0.9,
      tapeSaturation: 30,
      compression: 42,
      bitDepth: 16,
      sampleRateCrush: 1,
      digitalColor: 0,
      wow: 10,
      flutter: 6,
      monoMode: false,
      stereoWidth: 80,
      ambience: 10,
      vinylCrackle: 58,
      tapeHiss: 14,
      noiseIntensity: 74,
    },
  },
  {
    id: 'tape_1970',
    code: 'C',
    name: '1970s Analog Tape',
    shortName: '70s Tape',
    era: '1970s',
    description: 'Rich reel-to-reel saturation, smooth tape glue compression, warm low-mids, subtle wow and flutter.',
    makeupDb: 2.0,
    params: {
      highPassHz: 46,
      lowPassHz: 10400,
      warmth: 72,
      bassReduction: 4,
      trebleReduction: 32,
      speakerPeakFreq: 1150,
      speakerPeakDb: 1.5,
      speakerPeakQ: 0.75,
      tapeSaturation: 56,
      compression: 54,
      bitDepth: 16,
      sampleRateCrush: 1,
      digitalColor: 0,
      wow: 28,
      flutter: 22,
      monoMode: false,
      stereoWidth: 94,
      ambience: 8,
      vinylCrackle: 0,
      tapeHiss: 38,
      noiseIntensity: 66,
    },
  },
  {
    id: 'cassette_1980',
    code: 'D',
    name: '1980s Cassette',
    shortName: '80s Cassette',
    era: '1980s',
    description: 'Consumer deck contour, softened transients, audible cassette hiss, mild saturation, subtle pitch drift.',
    makeupDb: 2.2,
    params: {
      highPassHz: 68,
      lowPassHz: 12400,
      warmth: 48,
      bassReduction: 18,
      trebleReduction: 34,
      speakerPeakFreq: 1850,
      speakerPeakDb: 2.6,
      speakerPeakQ: 1.0,
      tapeSaturation: 44,
      compression: 48,
      bitDepth: 16,
      sampleRateCrush: 1,
      digitalColor: 0,
      wow: 34,
      flutter: 30,
      monoMode: false,
      stereoWidth: 108,
      ambience: 10,
      vinylCrackle: 0,
      tapeHiss: 48,
      noiseIntensity: 68,
    },
  },
  {
    id: 'cd_1990',
    code: 'E',
    name: '1990s Vintage CD',
    shortName: '90s CD',
    era: '1990s',
    description: 'Early digital quantization, subtle bit-depth reduction, crisp vintage DAC edge, tight dynamics.',
    makeupDb: 0.8,
    params: {
      highPassHz: 28,
      lowPassHz: 16200,
      warmth: 10,
      bassReduction: 10,
      trebleReduction: 8,
      speakerPeakFreq: 2800,
      speakerPeakDb: 2.2,
      speakerPeakQ: 1.25,
      tapeSaturation: 14,
      compression: 34,
      bitDepth: 9,
      sampleRateCrush: 2,
      digitalColor: 48,
      wow: 0,
      flutter: 0,
      monoMode: false,
      stereoWidth: 112,
      ambience: 4,
      vinylCrackle: 0,
      tapeHiss: 6,
      noiseIntensity: 32,
    },
  },
  {
    id: 'ancient_mono',
    code: 'F',
    name: 'Ancient Mono Recording',
    shortName: 'Ancient Mono',
    era: '1920s–40s',
    description: 'Phonograph-inspired narrow bandwidth, strict mono horn resonance, strong saturation and surface crackle.',
    makeupDb: 4.8,
    params: {
      highPassHz: 460,
      lowPassHz: 2550,
      warmth: 18,
      bassReduction: 92,
      trebleReduction: 82,
      speakerPeakFreq: 1120,
      speakerPeakDb: 8.6,
      speakerPeakQ: 1.9,
      tapeSaturation: 66,
      compression: 74,
      bitDepth: 16,
      sampleRateCrush: 1,
      digitalColor: 0,
      wow: 48,
      flutter: 36,
      monoMode: true,
      stereoWidth: 0,
      ambience: 14,
      vinylCrackle: 72,
      tapeHiss: 44,
      noiseIntensity: 78,
    },
  },
  {
    id: 'dreamy_vintage',
    code: 'G',
    name: 'Dreamy Vintage',
    shortName: 'Dreamy',
    era: 'Mellow',
    description: 'Velvety rolled-off highs, warm saturated low-mids, slow hypnotic drift, and subtle stereo ambience.',
    makeupDb: 2.5,
    params: {
      highPassHz: 52,
      lowPassHz: 6800,
      warmth: 78,
      bassReduction: 6,
      trebleReduction: 56,
      speakerPeakFreq: 780,
      speakerPeakDb: 2.0,
      speakerPeakQ: 0.7,
      tapeSaturation: 36,
      compression: 46,
      bitDepth: 16,
      sampleRateCrush: 1,
      digitalColor: 0,
      wow: 38,
      flutter: 14,
      monoMode: false,
      stereoWidth: 132,
      ambience: 56,
      vinylCrackle: 18,
      tapeHiss: 22,
      noiseIntensity: 52,
    },
  },
];

export const DEFAULT_PRESET_ID = 'cassette_1980';
const DEFAULT_PRESET =
  RETRO_PRESETS.find((p) => p.id === DEFAULT_PRESET_ID) || RETRO_PRESETS[0];

export const DEFAULT_DSP_SETTINGS: DspSettings = {
  masterEnabled: true,
  abMode: 'B',
  activePresetId: DEFAULT_PRESET.id,
  retroIntensity: 50,
  params: structuredClone(DEFAULT_PRESET.params),
  autoLevelMatch: true,
};

export const DEFAULT_PREFERENCES: PlayerPreferences = {
  theme: 'walkman',
  volume: 0.78,
  muted: false,
  repeat: 'all',
  shuffle: false,
  playbackSpeed: 1,
  crossfadeSeconds: 0,
  gapless: true,
  mechanicalSfx: true,
  visualizerMode: 'vu',
  lastTrackId: null,
  lastPosition: 0,
};

export interface ThemeMeta {
  id: HardwareTheme;
  name: string;
  subtitle: string;
  swatches: [string, string, string, string];
}

export const HARDWARE_THEMES: ThemeMeta[] = [
  {
    id: 'walkman',
    name: 'Walkman Classic',
    subtitle: 'Charcoal body, amber keys, matte green LCD',
    swatches: ['#171817', '#292a27', '#ff9d38', '#8f9e78'],
  },
  {
    id: 'silver',
    name: 'Silver Hi-Fi',
    subtitle: 'Brushed aluminum faceplate, emerald LCD',
    swatches: ['#dad9d2', '#72746e', '#c9621a', '#a5b98d'],
  },
  {
    id: 'neon',
    name: '80s Neon',
    subtitle: 'Obsidian deck, amber & phosphor cyan meters',
    swatches: ['#0f1014', '#181a20', '#ff8e3c', '#64e8dc'],
  },
  {
    id: 'cream',
    name: 'Vintage Cream',
    subtitle: 'Warm parchment casing, walnut legends',
    swatches: ['#e8ddc3', '#d7c9ab', '#b85322', '#b8c296'],
  },
];

function lerp(a: number, b: number, t: number): number {
  return a + (b - a) * t;
}

function logLerp(a: number, b: number, t: number): number {
  const safeA = Math.max(10, a);
  const safeB = Math.max(10, b);
  return safeA * Math.pow(safeB / safeA, t);
}

/**
 * Scales target RetroParams smoothly between clean original audio (0%)
 * and full vintage transformation (100%) using logarithmic frequency curves.
 */
export function resolveEffectiveRetroParams(
  target: RetroParams,
  intensityPercent: number,
  makeupDbAtFull = 0,
): { params: RetroParams; makeupGain: number } {
  const t = Math.max(0, Math.min(1, intensityPercent / 100));

  const params: RetroParams = {
    highPassHz: logLerp(CLEAN_RETRO_PARAMS.highPassHz, target.highPassHz, t),
    lowPassHz: logLerp(CLEAN_RETRO_PARAMS.lowPassHz, target.lowPassHz, t),
    warmth: lerp(0, target.warmth, t),
    bassReduction: lerp(0, target.bassReduction, t),
    trebleReduction: lerp(0, target.trebleReduction, t),
    speakerPeakFreq: target.speakerPeakFreq,
    speakerPeakDb: lerp(0, target.speakerPeakDb, t),
    speakerPeakQ: target.speakerPeakQ,
    tapeSaturation: lerp(0, target.tapeSaturation, t),
    compression: lerp(0, target.compression, t),
    bitDepth: Math.round(lerp(16, target.bitDepth, t)),
    sampleRateCrush: Math.max(1, Math.round(lerp(1, target.sampleRateCrush, t))),
    digitalColor: lerp(0, target.digitalColor, t),
    wow: lerp(0, target.wow, t),
    flutter: lerp(0, target.flutter, t),
    // At high intensity or explicit mono preset, pull stereo smoothly toward mono
    monoMode: target.monoMode && t >= 0.72,
    stereoWidth: target.monoMode
      ? lerp(100, 0, t)
      : lerp(100, target.stereoWidth, t),
    ambience: lerp(0, target.ambience, t),
    vinylCrackle: lerp(0, target.vinylCrackle, t),
    tapeHiss: lerp(0, target.tapeHiss, t),
    noiseIntensity: target.noiseIntensity,
  };

  // Smooth perceived-loudness makeup compensation based on actual bandwidth & compression
  const dynamicMakeup =
    makeupDbAtFull > 0
      ? makeupDbAtFull * t
      : ((target.bassReduction * 0.015 + target.trebleReduction * 0.01 + target.compression * 0.012) * t);
  const makeupGain = Math.pow(10, Math.min(6, Math.max(-3, dynamicMakeup)) / 20);

  return { params, makeupGain };
}
