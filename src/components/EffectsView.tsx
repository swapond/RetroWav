import React, { useState } from 'react';
import { RotateCcw, Save, Trash2 } from 'lucide-react';
import { usePlayer } from '../context/PlayerContext';
import { HardwareToggle } from './HardwareToggle';
import { RotaryKnob } from './RotaryKnob';
import { RetroEngineStrip } from './RetroEngineStrip';
import { audioEngine } from '../audio/audioEngine';

function formatHz(hz: number): string {
  if (hz >= 1000) return `${(hz / 1000).toFixed(1)} kHz`;
  return `${Math.round(hz)} Hz`;
}

export function EffectsView() {
  const {
    dsp,
    customPresets,
    activePreset,
    effectiveParams,
    updateDsp,
    updateRetroParam,
    resetActivePreset,
    saveCustomPreset,
    deleteCustomPreset,
  } = usePlayer();

  const [presetName, setPresetName] = useState('');
  const [showSaveForm, setShowSaveForm] = useState(false);

  const disabledAll = !dsp.masterEnabled || dsp.abMode === 'A';
  const workletLive = audioEngine.getIsWorkletActive();

  const handleSavePreset = (e: React.FormEvent) => {
    e.preventDefault();
    if (!presetName.trim()) return;
    saveCustomPreset(presetName);
    setPresetName('');
    setShowSaveForm(false);
  };

  return (
    <div className="max-w-6xl mx-auto px-4 sm:px-6 py-5 sm:py-8">
      <div className="rw-chassis rounded-[8px] p-4 sm:p-6 lg:p-8 space-y-6">
        {/* Studio Header */}
        <div className="flex flex-wrap items-center justify-between gap-4 pb-5 border-b border-[var(--rw-border)]">
          <div>
            <h1 className="font-display text-2xl sm:text-3xl font-bold tracking-[0.1em] uppercase text-[var(--rw-ink)] leading-none">
              Retro Sound Studio
            </h1>
            <p className="mt-1.5 text-xs text-[var(--rw-ink-muted)]">
              Multi-stage real-time audio transformation pipeline with instant A/B loudness-matched comparison.
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-3">
            <div className="flex items-center gap-2.5 px-3 py-1.5 rounded-[3px] bg-[var(--rw-panel)] border border-[var(--rw-border)]">
              <span className="font-display text-[11px] tracking-[0.14em] uppercase text-[var(--rw-ink-muted)]">
                Effects
              </span>
              <HardwareToggle
                compact
                label="Master effects enable"
                checked={dsp.masterEnabled}
                onChange={(next) =>
                  updateDsp((prev) => ({ ...prev, masterEnabled: next }))
                }
              />
            </div>

            <div className="flex items-center gap-2.5 px-3 py-1.5 rounded-[3px] bg-[var(--rw-panel)] border border-[var(--rw-border)]">
              <span className="font-display text-[11px] tracking-[0.14em] uppercase text-[var(--rw-ink-muted)]">
                A/B Match
              </span>
              <HardwareToggle
                compact
                label="Auto loudness match between A and B"
                checked={dsp.autoLevelMatch}
                onChange={(autoLevelMatch) =>
                  updateDsp((prev) => ({ ...prev, autoLevelMatch }))
                }
              />
            </div>

            <button
              type="button"
              onClick={() => setShowSaveForm((v) => !v)}
              className="rw-key rw-key-accent inline-flex items-center gap-1.5 px-3.5 py-2 rounded-[3px] text-xs font-semibold uppercase tracking-[0.06em] cursor-pointer whitespace-nowrap"
            >
              <Save className="w-3.5 h-3.5" />
              Save Preset
            </button>

            <button
              type="button"
              onClick={resetActivePreset}
              className="rw-key inline-flex items-center gap-1.5 px-3.5 py-2 rounded-[3px] text-xs font-medium cursor-pointer whitespace-nowrap"
            >
              <RotateCcw className="w-3.5 h-3.5" />
              Reset Preset
            </button>
          </div>
        </div>

        {/* Inline Save Custom Preset Drawer */}
        {showSaveForm && (
          <form
            onSubmit={handleSavePreset}
            className="rw-panel rounded-[4px] p-3.5 flex flex-wrap items-center gap-2.5"
          >
            <input
              type="text"
              value={presetName}
              onChange={(e) => setPresetName(e.target.value)}
              placeholder="Custom preset name (e.g., Late Night Boombox)"
              maxLength={36}
              autoFocus
              className="flex-1 min-w-[210px] px-3 py-2 rounded-[3px] bg-[var(--rw-well)] border border-[var(--rw-border-strong)] text-sm text-[var(--rw-ink)] placeholder:text-[var(--rw-ink-dim)]"
            />
            <button
              type="submit"
              disabled={!presetName.trim()}
              className="rw-key rw-key-accent px-4 py-2 rounded-[3px] text-xs font-semibold uppercase tracking-[0.06em] cursor-pointer disabled:opacity-45"
            >
              Save
            </button>
            <button
              type="button"
              onClick={() => setShowSaveForm(false)}
              className="rw-key px-3 py-2 rounded-[3px] text-xs cursor-pointer"
            >
              Cancel
            </button>
          </form>
        )}

        {/* Preset Strip + Intensity Knob + A/B Switch */}
        <RetroEngineStrip compact={false} />

        {/* Manage Saved Custom Presets (if any) */}
        {customPresets.length > 0 && (
          <div className="flex flex-wrap items-center gap-2 px-1">
            <span className="font-display text-[11px] tracking-[0.16em] uppercase text-[var(--rw-ink-dim)] mr-1">
              Manage Saved:
            </span>
            {customPresets.map((p) => (
              <span
                key={p.id}
                className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-[3px] bg-[var(--rw-panel)] border border-[var(--rw-border)] text-xs text-[var(--rw-ink)]"
              >
                {p.name}
                <button
                  type="button"
                  onClick={() => deleteCustomPreset(p.id)}
                  aria-label={`Delete ${p.name}`}
                  className="text-[var(--rw-ink-dim)] hover:text-[var(--rw-danger)] cursor-pointer"
                >
                  <Trash2 className="w-3 h-3" />
                </button>
              </span>
            ))}
          </div>
        )}

        {/* Section 1: Core Custom Sound Studio (All 12 Required Controls) */}
        <div className="space-y-3">
          <div className="flex items-center justify-between px-1">
            <h2 className="font-display text-sm font-semibold tracking-[0.18em] uppercase text-[var(--rw-ink-muted)]">
              Custom Sound Studio
            </h2>
            <span className="font-mono text-[11px] text-[var(--rw-ink-dim)]">
              Active target: {activePreset.name} · Scaled by {dsp.retroIntensity}% Intensity
            </span>
          </div>

          <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-4 gap-3.5">
            {/* 1. Warmth */}
            <div className="rw-panel rounded-[5px] p-4 flex flex-col items-center justify-between gap-2">
              <RotaryKnob
                label="Warmth"
                value={dsp.params.warmth}
                min={0}
                max={100}
                step={1}
                defaultValue={activePreset.params.warmth}
                unit="%"
                disabled={disabledAll}
                onChange={(v) => updateRetroParam('warmth', v)}
              />
              <span className="text-[11px] text-center text-[var(--rw-ink-dim)]">
                Low-mid analog fullness
              </span>
            </div>

            {/* 2. Tape Saturation */}
            <div className="rw-panel rounded-[5px] p-4 flex flex-col items-center justify-between gap-2">
              <RotaryKnob
                label="Tape Saturation"
                value={dsp.params.tapeSaturation}
                min={0}
                max={100}
                step={1}
                defaultValue={activePreset.params.tapeSaturation}
                unit="%"
                disabled={disabledAll}
                onChange={(v) => updateRetroParam('tapeSaturation', v)}
              />
              <span className="text-[11px] text-center text-[var(--rw-ink-dim)]">
                Harmonic soft clipping
              </span>
            </div>

            {/* 3. Vinyl Crackle */}
            <div className="rw-panel rounded-[5px] p-4 flex flex-col items-center justify-between gap-2">
              <RotaryKnob
                label="Vinyl Crackle"
                value={dsp.params.vinylCrackle}
                min={0}
                max={100}
                step={1}
                defaultValue={activePreset.params.vinylCrackle}
                unit="%"
                disabled={disabledAll}
                onChange={(v) => updateRetroParam('vinylCrackle', v)}
              />
              <span className="text-[11px] text-center text-[var(--rw-ink-dim)]">
                Dust pops & surface bed
              </span>
            </div>

            {/* 4. Tape Hiss */}
            <div className="rw-panel rounded-[5px] p-4 flex flex-col items-center justify-between gap-2">
              <RotaryKnob
                label="Tape Hiss"
                value={dsp.params.tapeHiss}
                min={0}
                max={100}
                step={1}
                defaultValue={activePreset.params.tapeHiss}
                unit="%"
                disabled={disabledAll}
                onChange={(v) => updateRetroParam('tapeHiss', v)}
              />
              <span className="text-[11px] text-center text-[var(--rw-ink-dim)]">
                Magnetic noise floor
              </span>
            </div>

            {/* 5. Wow */}
            <div className="rw-panel rounded-[5px] p-4 flex flex-col items-center justify-between gap-2">
              <RotaryKnob
                label="Wow"
                value={dsp.params.wow}
                min={0}
                max={100}
                step={1}
                defaultValue={activePreset.params.wow}
                unit="%"
                disabled={disabledAll}
                onChange={(v) => updateRetroParam('wow', v)}
              />
              <span className="text-[11px] text-center text-[var(--rw-ink-dim)]">
                Slow capstan pitch drift
              </span>
            </div>

            {/* 6. Flutter */}
            <div className="rw-panel rounded-[5px] p-4 flex flex-col items-center justify-between gap-2">
              <RotaryKnob
                label="Flutter"
                value={dsp.params.flutter}
                min={0}
                max={100}
                step={1}
                defaultValue={activePreset.params.flutter}
                unit="%"
                disabled={disabledAll}
                onChange={(v) => updateRetroParam('flutter', v)}
              />
              <span className="text-[11px] text-center text-[var(--rw-ink-dim)]">
                Fast pinch-roller wobble
              </span>
            </div>

            {/* 7. Bass Reduction */}
            <div className="rw-panel rounded-[5px] p-4 flex flex-col items-center justify-between gap-2">
              <RotaryKnob
                label="Bass Reduction"
                value={dsp.params.bassReduction}
                min={0}
                max={100}
                step={1}
                defaultValue={activePreset.params.bassReduction}
                unit="%"
                disabled={disabledAll}
                onChange={(v) => updateRetroParam('bassReduction', v)}
              />
              <span className="text-[11px] text-center text-[var(--rw-ink-dim)]">
                Cuts deep sub-bass energy
              </span>
            </div>

            {/* 8. Treble Reduction */}
            <div className="rw-panel rounded-[5px] p-4 flex flex-col items-center justify-between gap-2">
              <RotaryKnob
                label="Treble Reduction"
                value={dsp.params.trebleReduction}
                min={0}
                max={100}
                step={1}
                defaultValue={activePreset.params.trebleReduction}
                unit="%"
                disabled={disabledAll}
                onChange={(v) => updateRetroParam('trebleReduction', v)}
              />
              <span className="text-[11px] text-center text-[var(--rw-ink-dim)]">
                Softens harsh modern highs
              </span>
            </div>

            {/* 9. Mono / Stereo Field */}
            <div className="rw-panel rounded-[5px] p-4 flex flex-col items-center justify-between gap-2">
              <RotaryKnob
                label="Mono / Stereo"
                value={dsp.params.monoMode ? 0 : dsp.params.stereoWidth}
                min={0}
                max={200}
                step={5}
                defaultValue={activePreset.params.stereoWidth}
                formatValue={(v) => (v === 0 ? 'Mono' : `${v}%`)}
                disabled={disabledAll}
                onChange={(v) => {
                  updateDsp((prev) => ({
                    ...prev,
                    abMode: 'B',
                    masterEnabled: true,
                    params: {
                      ...prev.params,
                      monoMode: v === 0,
                      stereoWidth: v,
                    },
                  }));
                }}
              />
              <span className="text-[11px] text-center text-[var(--rw-ink-dim)]">
                0% Mono · 100% Natural · 200% Wide
              </span>
            </div>

            {/* 10. Compression */}
            <div className="rw-panel rounded-[5px] p-4 flex flex-col items-center justify-between gap-2">
              <RotaryKnob
                label="Compression"
                value={dsp.params.compression}
                min={0}
                max={100}
                step={1}
                defaultValue={activePreset.params.compression}
                unit="%"
                disabled={disabledAll}
                onChange={(v) => updateRetroParam('compression', v)}
              />
              <span className="text-[11px] text-center text-[var(--rw-ink-dim)]">
                Tape glue & soft transients
              </span>
            </div>

            {/* 11. Noise Intensity */}
            <div className="rw-panel rounded-[5px] p-4 flex flex-col items-center justify-between gap-2">
              <RotaryKnob
                label="Noise Intensity"
                value={dsp.params.noiseIntensity}
                min={0}
                max={100}
                step={1}
                defaultValue={activePreset.params.noiseIntensity}
                unit="%"
                disabled={disabledAll}
                onChange={(v) => updateRetroParam('noiseIntensity', v)}
              />
              <span className="text-[11px] text-center text-[var(--rw-ink-dim)]">
                Master crackle & hiss level
              </span>
            </div>

            {/* 12. Stereo Ambience */}
            <div className="rw-panel rounded-[5px] p-4 flex flex-col items-center justify-between gap-2">
              <RotaryKnob
                label="Ambience"
                value={dsp.params.ambience}
                min={0}
                max={100}
                step={1}
                defaultValue={activePreset.params.ambience}
                unit="%"
                disabled={disabledAll}
                onChange={(v) => updateRetroParam('ambience', v)}
              />
              <span className="text-[11px] text-center text-[var(--rw-ink-dim)]">
                Dreamy vintage room tail
              </span>
            </div>
          </div>
        </div>

        {/* Section 2: Frequency Bandwidth, Speaker Coloration & 90s Digital Crusher */}
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-4 pt-2">
          {/* Bandwidth Shaping */}
          <div className="rw-panel rounded-[5px] p-5 space-y-4">
            <div className="flex items-center justify-between">
              <h3 className="font-display text-sm font-semibold tracking-[0.16em] uppercase text-[var(--rw-ink)]">
                Frequency Bandwidth
              </h3>
              <span className="font-mono text-xs rw-tabular text-[var(--rw-accent)]">
                {formatHz(effectiveParams.highPassHz)} – {formatHz(effectiveParams.lowPassHz)}
              </span>
            </div>

            <div className="space-y-3">
              <div className="space-y-1.5">
                <div className="flex justify-between font-mono text-[11px] text-[var(--rw-ink-muted)]">
                  <span>High-Pass Cut (Low Limit)</span>
                  <span className="rw-tabular">{formatHz(dsp.params.highPassHz)}</span>
                </div>
                <input
                  type="range"
                  aria-label="High-pass cutoff frequency"
                  min={20}
                  max={800}
                  step={5}
                  disabled={disabledAll}
                  value={dsp.params.highPassHz}
                  onChange={(e) => updateRetroParam('highPassHz', Number(e.target.value))}
                  className="rw-slider w-full"
                />
              </div>

              <div className="space-y-1.5">
                <div className="flex justify-between font-mono text-[11px] text-[var(--rw-ink-muted)]">
                  <span>Low-Pass Roll-Off (High Limit)</span>
                  <span className="rw-tabular">{formatHz(dsp.params.lowPassHz)}</span>
                </div>
                <input
                  type="range"
                  aria-label="Low-pass cutoff frequency"
                  min={1800}
                  max={20000}
                  step={100}
                  disabled={disabledAll}
                  value={dsp.params.lowPassHz}
                  onChange={(e) => updateRetroParam('lowPassHz', Number(e.target.value))}
                  className="rw-slider w-full"
                />
              </div>

              <div className="space-y-1.5 pt-2 border-t border-[var(--rw-border)]">
                <div className="flex justify-between font-mono text-[11px] text-[var(--rw-ink-muted)]">
                  <span>Vintage Speaker Resonance ({formatHz(dsp.params.speakerPeakFreq)})</span>
                  <span className="rw-tabular">+{dsp.params.speakerPeakDb.toFixed(1)} dB</span>
                </div>
                <input
                  type="range"
                  aria-label="Speaker resonance boost"
                  min={0}
                  max={10}
                  step={0.2}
                  disabled={disabledAll}
                  value={dsp.params.speakerPeakDb}
                  onChange={(e) => updateRetroParam('speakerPeakDb', Number(e.target.value))}
                  className="rw-slider w-full"
                />
              </div>
            </div>
          </div>

          {/* 1990s Early Digital Stage (AudioWorklet) */}
          <div className="rw-panel rounded-[5px] p-5 space-y-4">
            <div className="flex items-center justify-between">
              <h3 className="font-display text-sm font-semibold tracking-[0.16em] uppercase text-[var(--rw-ink)]">
                Early Digital Stage
              </h3>
              <span className="font-mono text-[11px] text-[var(--rw-ink-muted)]">
                {workletLive ? 'AudioWorklet Active' : 'Loads on Play'}
              </span>
            </div>

            <div className="space-y-3">
              <div className="space-y-1.5">
                <div className="flex justify-between font-mono text-[11px] text-[var(--rw-ink-muted)]">
                  <span>Bit Depth Resolution</span>
                  <span className="rw-tabular">
                    {dsp.params.bitDepth === 16 ? '16-bit (Clean)' : `${dsp.params.bitDepth}-bit`}
                  </span>
                </div>
                <input
                  type="range"
                  aria-label="Bit depth resolution"
                  min={4}
                  max={16}
                  step={1}
                  disabled={disabledAll}
                  value={dsp.params.bitDepth}
                  onChange={(e) => updateRetroParam('bitDepth', Number(e.target.value))}
                  className="rw-slider w-full"
                />
              </div>

              <div className="space-y-1.5">
                <div className="flex justify-between font-mono text-[11px] text-[var(--rw-ink-muted)]">
                  <span>Sample-Rate Hold Factor</span>
                  <span className="rw-tabular">
                    {dsp.params.sampleRateCrush === 1 ? '1× (Full)' : `${dsp.params.sampleRateCrush}× Hold`}
                  </span>
                </div>
                <input
                  type="range"
                  aria-label="Sample rate decimation factor"
                  min={1}
                  max={12}
                  step={1}
                  disabled={disabledAll}
                  value={dsp.params.sampleRateCrush}
                  onChange={(e) => updateRetroParam('sampleRateCrush', Number(e.target.value))}
                  className="rw-slider w-full"
                />
              </div>

              <div className="space-y-1.5 pt-2 border-t border-[var(--rw-border)]">
                <div className="flex justify-between font-mono text-[11px] text-[var(--rw-ink-muted)]">
                  <span>Early DAC Coloration</span>
                  <span className="rw-tabular">{dsp.params.digitalColor}%</span>
                </div>
                <input
                  type="range"
                  aria-label="Early DAC coloration"
                  min={0}
                  max={100}
                  step={1}
                  disabled={disabledAll}
                  value={dsp.params.digitalColor}
                  onChange={(e) => updateRetroParam('digitalColor', Number(e.target.value))}
                  className="rw-slider w-full"
                />
              </div>
            </div>
          </div>
        </div>

        {/* Clean Signal Flow Chain Summary */}
        <div className="pt-4 border-t border-[var(--rw-border)] flex flex-wrap items-center justify-between gap-2 font-mono text-[10px] sm:text-[11px] text-[var(--rw-ink-dim)]">
          <span>
            Source → Trim → HP/LP → EQ & Horn → Saturation → Bit/Rate Worklet → Tape Comp → M/S & Ambience → Noise → Limiter
          </span>
          <span className={dsp.abMode === 'B' && dsp.masterEnabled ? 'text-[var(--rw-accent)]' : 'text-[var(--rw-ink-muted)]'}>
            {dsp.abMode === 'A'
              ? 'Path A: Original Dry'
              : dsp.masterEnabled
                ? `Path B: ${activePreset.shortName} (${dsp.retroIntensity}%)`
                : 'Bypassed'}
          </span>
        </div>
      </div>
    </div>
  );
}
