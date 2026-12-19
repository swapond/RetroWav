import React from 'react';
import { SlidersHorizontal } from 'lucide-react';
import { usePlayer } from '../context/PlayerContext';
import { RotaryKnob } from './RotaryKnob';

interface RetroEngineStripProps {
  compact?: boolean;
  onOpenStudio?: () => void;
}

function formatHz(hz: number): string {
  if (hz >= 1000) return `${(hz / 1000).toFixed(1)} kHz`;
  return `${Math.round(hz)} Hz`;
}

export function RetroEngineStrip({ compact = true, onOpenStudio }: RetroEngineStripProps) {
  const {
    dsp,
    allPresets,
    activePreset,
    effectiveParams,
    selectRetroPreset,
    setRetroIntensity,
    setAbMode,
  } = usePlayer();

  const isRetroLive = dsp.masterEnabled && dsp.abMode === 'B' && dsp.retroIntensity > 0;

  return (
    <div className="rw-panel rounded-[5px] p-4 sm:p-5 space-y-4">
      {/* Top Bar: Label, LCD summary, and A/B Original vs Retro Switch */}
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="min-w-0">
          <div className="flex items-baseline gap-2.5">
            <h2 className="font-display text-base sm:text-lg font-bold tracking-[0.14em] uppercase text-[var(--rw-ink)] whitespace-nowrap">
              Retro Audio Engine
            </h2>
            {compact && onOpenStudio && (
              <button
                type="button"
                onClick={onOpenStudio}
                className="inline-flex items-center gap-1 font-mono text-[10px] uppercase tracking-[0.08em] text-[var(--rw-ink-muted)] hover:text-[var(--rw-accent)] transition-colors cursor-pointer whitespace-nowrap"
              >
                <SlidersHorizontal className="w-3 h-3" />
                Sound Studio
              </button>
            )}
          </div>
          <p className="mt-0.5 font-mono text-[11px] rw-tabular text-[var(--rw-ink-muted)] truncate">
            {isRetroLive
              ? `${activePreset.name} · ${formatHz(effectiveParams.highPassHz)} – ${formatHz(effectiveParams.lowPassHz)} · ${effectiveParams.monoMode || effectiveParams.stereoWidth < 5 ? 'MONO' : `${Math.round(effectiveParams.stereoWidth)}% ST`}${effectiveParams.bitDepth < 16 ? ` · ${effectiveParams.bitDepth}-bit` : ''}`
              : 'Original Digital Recording (Flat Bypass)'}
          </p>
        </div>

        {/* Dedicated Instant A/B Comparison Switch */}
        <div
          role="group"
          aria-label="Original versus Retro comparison"
          className="inline-flex items-center p-1 rounded-[4px] bg-[var(--rw-well)] border border-[var(--rw-border-strong)] shrink-0"
        >
          <button
            type="button"
            onClick={() => setAbMode('A')}
            aria-pressed={dsp.abMode === 'A'}
            className={`px-3.5 py-1.5 rounded-[2px] font-mono text-xs font-semibold tracking-[0.06em] uppercase whitespace-nowrap cursor-pointer transition-colors ${
              dsp.abMode === 'A'
                ? 'bg-[var(--rw-ink)] text-[var(--rw-canvas)]'
                : 'text-[var(--rw-ink-muted)] hover:text-[var(--rw-ink)]'
            }`}
            title="A: Listen to clean unmodified original audio"
          >
            A · Original
          </button>
          <button
            type="button"
            onClick={() => setAbMode('B')}
            aria-pressed={dsp.abMode === 'B'}
            className={`px-3.5 py-1.5 rounded-[2px] font-mono text-xs font-semibold tracking-[0.06em] uppercase whitespace-nowrap cursor-pointer transition-colors ${
              dsp.abMode === 'B'
                ? 'bg-[var(--rw-accent)] text-[var(--rw-accent-ink)]'
                : 'text-[var(--rw-ink-muted)] hover:text-[var(--rw-ink)]'
            }`}
            title="B: Listen to real-time transformed retro audio"
          >
            B · Retro
          </button>
        </div>
      </div>

      {/* Main Row: Era Preset Selector + Large Retro Intensity Dial */}
      <div className="flex flex-col sm:flex-row items-stretch sm:items-center justify-between gap-5 pt-2 border-t border-[var(--rw-border)]">
        {/* Preset Hardware Keys */}
        <div className="flex-1 min-w-0 space-y-2.5">
          <div className="grid grid-cols-2 sm:grid-cols-4 xl:grid-cols-7 gap-2">
            {allPresets.slice(0, 7).map((preset) => {
              const active = dsp.activePresetId === preset.id;
              return (
                <button
                  key={preset.id}
                  type="button"
                  onClick={() => selectRetroPreset(preset.id)}
                  title={preset.description}
                  className={`rw-key px-2.5 py-2.5 rounded-[3px] flex flex-col items-start justify-center gap-0.5 text-left cursor-pointer min-w-0 ${
                    active && dsp.abMode === 'B'
                      ? 'rw-key-active border-[var(--rw-accent)] text-[var(--rw-accent)]'
                      : ''
                  }`}
                >
                  <span className="font-mono text-[9px] uppercase tracking-[0.1em] opacity-65 leading-none">
                    {preset.era}
                  </span>
                  <span className="font-display text-[13px] font-semibold tracking-[0.04em] leading-tight truncate w-full">
                    {preset.shortName}
                  </span>
                </button>
              );
            })}
          </div>

          {allPresets.length > 7 && (
            <div className="flex flex-wrap items-center gap-1.5">
              <span className="font-mono text-[10px] uppercase tracking-[0.08em] text-[var(--rw-ink-dim)] mr-1">
                Saved:
              </span>
              {allPresets.slice(7).map((preset) => {
                const active = dsp.activePresetId === preset.id;
                return (
                  <button
                    key={preset.id}
                    type="button"
                    onClick={() => selectRetroPreset(preset.id)}
                    className={`rw-key px-2.5 py-1 rounded-[2px] text-[11px] cursor-pointer whitespace-nowrap ${
                      active && dsp.abMode === 'B'
                        ? 'rw-key-active border-[var(--rw-accent)] text-[var(--rw-accent)]'
                        : ''
                    }`}
                  >
                    {preset.name}
                  </button>
                );
              })}
            </div>
          )}

          {/* Quick Intensity Step Keys (0 / 25 / 50 / 75 / 100) */}
          <div className="flex flex-wrap items-center justify-between gap-2 pt-0.5">
            <span className="text-[11px] text-[var(--rw-ink-dim)] truncate max-w-md">
              {activePreset.description}
            </span>
            <div className="inline-flex items-center gap-1 shrink-0">
              {[0, 25, 50, 75, 100].map((pct) => (
                <button
                  key={pct}
                  type="button"
                  onClick={() => setRetroIntensity(pct)}
                  className={`px-2 py-0.5 rounded-[2px] font-mono text-[10px] rw-tabular cursor-pointer transition-colors border ${
                    dsp.retroIntensity === pct
                      ? 'bg-[var(--rw-well)] border-[var(--rw-accent)] text-[var(--rw-accent)]'
                      : 'border-[var(--rw-border)] text-[var(--rw-ink-dim)] hover:text-[var(--rw-ink)]'
                  }`}
                >
                  {pct}%
                </button>
              ))}
            </div>
          </div>
        </div>

        {/* Large Retro Intensity Rotary Dial */}
        <div className="flex sm:flex-col items-center justify-between sm:justify-center gap-2 sm:pl-5 sm:border-l border-[var(--rw-border)] shrink-0">
          <RotaryKnob
            label="Retro Intensity"
            value={dsp.retroIntensity}
            min={0}
            max={100}
            step={1}
            defaultValue={50}
            size="lg"
            unit="%"
            onChange={setRetroIntensity}
          />
        </div>
      </div>
    </div>
  );
}
