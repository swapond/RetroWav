import React from 'react';
import { RotateCcw, Disc3 } from 'lucide-react';
import { usePlayer } from '../context/PlayerContext';
import { HARDWARE_THEMES } from '../types/audio';
import { HardwareToggle } from './HardwareToggle';
import { PWAInstallButton } from './PWAInstallButton';
import { formatTime } from '../utils/format';

const SLEEP_OPTIONS = [
  { label: 'Off', minutes: null },
  { label: '10m', minutes: 10 },
  { label: '15m', minutes: 15 },
  { label: '30m', minutes: 30 },
  { label: '45m', minutes: 45 },
  { label: '60m', minutes: 60 },
];

const SHORTCUTS = [
  { key: 'Space', desc: 'Play / Pause' },
  { key: 'Arrow Left', desc: 'Seek backward 5s' },
  { key: 'Arrow Right', desc: 'Seek forward 5s' },
  { key: 'Arrow Up', desc: 'Volume up 5%' },
  { key: 'Arrow Down', desc: 'Volume down 5%' },
  { key: 'N', desc: 'Next track' },
  { key: 'P', desc: 'Previous track' },
  { key: 'M', desc: 'Mute / Unmute' },
];

export function SettingsView() {
  const {
    preferences,
    sleepRemainingSec,
    setTheme,
    updatePreferences,
    setSleepTimer,
    reloadDemoTape,
    restoreDefaultSettings,
  } = usePlayer();

  return (
    <div className="max-w-6xl mx-auto px-4 sm:px-6 py-5 sm:py-8">
      <div className="rw-chassis rounded-[8px] p-4 sm:p-6 lg:p-8 space-y-8">
        {/* Header */}
        <div className="flex flex-wrap items-end justify-between gap-4 pb-4 border-b border-[var(--rw-border)]">
          <div>
            <h1 className="font-display text-2xl sm:text-3xl font-bold tracking-[0.1em] uppercase text-[var(--rw-ink)] leading-none">
              Deck Settings
            </h1>
            <p className="mt-1.5 text-xs text-[var(--rw-ink-muted)]">
              Hardware finishes, transport calibration, sleep timer, and keyboard shortcuts.
            </p>
          </div>

          <button
            type="button"
            onClick={restoreDefaultSettings}
            className="rw-key inline-flex items-center gap-1.5 px-3.5 py-2 rounded-[3px] text-xs font-medium cursor-pointer whitespace-nowrap"
          >
            <RotateCcw className="w-3.5 h-3.5" />
            Restore Defaults
          </button>
        </div>

        {/* 1. Hardware Themes */}
        <section className="space-y-3">
          <h2 className="font-display text-sm font-semibold tracking-[0.18em] uppercase text-[var(--rw-ink-muted)]">
            Hardware Finish
          </h2>
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3.5">
            {HARDWARE_THEMES.map((theme) => {
              const active = preferences.theme === theme.id;
              return (
                <button
                  key={theme.id}
                  type="button"
                  onClick={() => setTheme(theme.id)}
                  className={`rw-panel rounded-[5px] p-4 text-left cursor-pointer transition-colors ${
                    active ? 'border-[var(--rw-accent)] ring-1 ring-[var(--rw-accent)]' : 'hover:border-[var(--rw-border-strong)]'
                  }`}
                >
                  <div className="flex items-center gap-1.5 mb-3">
                    {theme.swatches.map((hex) => (
                      <span
                        key={hex}
                        className="w-5 h-5 rounded-[2px] border border-black/30"
                        style={{ backgroundColor: hex }}
                        aria-hidden="true"
                      />
                    ))}
                  </div>
                  <div className="font-display text-base font-semibold tracking-[0.06em] uppercase text-[var(--rw-ink)]">
                    {theme.name}
                  </div>
                  <p className="mt-1 text-xs text-[var(--rw-ink-muted)] leading-snug">
                    {theme.subtitle}
                  </p>
                </button>
              );
            })}
          </div>
        </section>

        {/* 2. Playback & Tactile Preferences */}
        <section className="grid grid-cols-1 lg:grid-cols-2 gap-6 pt-2 border-t border-[var(--rw-border)]">
          <div className="space-y-5">
            <h2 className="font-display text-sm font-semibold tracking-[0.18em] uppercase text-[var(--rw-ink-muted)]">
              Transport & Audio
            </h2>

            {/* Playback Speed */}
            <div className="space-y-2">
              <div className="flex items-center justify-between text-xs">
                <span className="font-medium text-[var(--rw-ink)]">Playback Speed</span>
                <span className="font-mono rw-tabular text-[var(--rw-accent)]">
                  {preferences.playbackSpeed.toFixed(2)}×
                </span>
              </div>
              <input
                type="range"
                aria-label="Playback speed"
                min={0.5}
                max={2.0}
                step={0.05}
                value={preferences.playbackSpeed}
                onChange={(e) =>
                  updatePreferences({ playbackSpeed: Number(e.target.value) })
                }
                className="rw-slider w-full"
              />
              <div className="flex items-center justify-between font-mono text-[10px] text-[var(--rw-ink-dim)]">
                <span>0.5×</span>
                <button
                  type="button"
                  onClick={() => updatePreferences({ playbackSpeed: 1 })}
                  className="hover:text-[var(--rw-accent)] cursor-pointer"
                >
                  Normal (1.0×)
                </button>
                <span>2.0×</span>
              </div>
            </div>

            {/* Crossfade */}
            <div className="space-y-2">
              <div className="flex items-center justify-between text-xs">
                <span className="font-medium text-[var(--rw-ink)]">Crossfade Between Tracks</span>
                <span className="font-mono rw-tabular text-[var(--rw-accent)]">
                  {preferences.crossfadeSeconds === 0 ? 'Off' : `${preferences.crossfadeSeconds}s`}
                </span>
              </div>
              <input
                type="range"
                aria-label="Crossfade seconds"
                min={0}
                max={8}
                step={1}
                value={preferences.crossfadeSeconds}
                onChange={(e) =>
                  updatePreferences({ crossfadeSeconds: Number(e.target.value) })
                }
                className="rw-slider w-full"
              />
            </div>

            {/* Gapless Toggle */}
            <div className="flex items-center justify-between gap-4 py-2 border-t border-[var(--rw-border)]">
              <div>
                <div className="text-sm font-medium text-[var(--rw-ink)]">Gapless Pre-Buffering</div>
                <p className="text-xs text-[var(--rw-ink-muted)]">
                  Pre-loads the next track on the standby deck for tighter transitions.
                </p>
              </div>
              <HardwareToggle
                compact
                label="Gapless pre-buffering"
                checked={preferences.gapless}
                onChange={(gapless) => updatePreferences({ gapless })}
              />
            </div>

            {/* Mechanical Click SFX */}
            <div className="flex items-center justify-between gap-4 py-2 border-t border-[var(--rw-border)]">
              <div>
                <div className="text-sm font-medium text-[var(--rw-ink)]">Mechanical Key Sounds</div>
                <p className="text-xs text-[var(--rw-ink-muted)]">
                  Synthesized tape-deck clicks, eject clunks, and rotary detents.
                </p>
              </div>
              <HardwareToggle
                compact
                label="Mechanical key sounds"
                checked={preferences.mechanicalSfx}
                onChange={(mechanicalSfx) => updatePreferences({ mechanicalSfx })}
              />
            </div>
          </div>

          {/* Right Column: Sleep Timer, Demo Tape, Shortcuts */}
          <div className="space-y-6">
            <div className="space-y-3">
              <div className="flex items-center justify-between">
                <h2 className="font-display text-sm font-semibold tracking-[0.18em] uppercase text-[var(--rw-ink-muted)]">
                  Sleep Timer
                </h2>
                {sleepRemainingSec !== null && (
                  <span className="font-mono text-xs rw-tabular text-[var(--rw-accent)]">
                    Pausing in {formatTime(sleepRemainingSec)}
                  </span>
                )}
              </div>
              <div className="flex flex-wrap gap-2">
                {SLEEP_OPTIONS.map((opt) => (
                  <button
                    key={opt.label}
                    type="button"
                    onClick={() => setSleepTimer(opt.minutes)}
                    className={`rw-key px-3.5 py-2 rounded-[3px] font-mono text-xs cursor-pointer ${
                      opt.minutes === null && sleepRemainingSec === null ? 'rw-key-active text-[var(--rw-accent)]' : ''
                    }`}
                  >
                    {opt.label}
                  </button>
                ))}
              </div>
            </div>

            <div className="space-y-2.5 pt-4 border-t border-[var(--rw-border)]">
              <h2 className="font-display text-sm font-semibold tracking-[0.18em] uppercase text-[var(--rw-ink-muted)]">
                Built-In Demo Tape
              </h2>
              <p className="text-xs text-[var(--rw-ink-muted)]">
                Re-add the three locally synthesized analog demo tracks if you removed them from your library.
              </p>
              <button
                type="button"
                onClick={() => void reloadDemoTape()}
                className="rw-key inline-flex items-center gap-2 px-3.5 py-2 rounded-[3px] text-xs font-medium cursor-pointer"
              >
                <Disc3 className="w-3.5 h-3.5" />
                Restore Demo Tape
              </button>
            </div>

            <div className="space-y-2.5 pt-4 border-t border-[var(--rw-border)]">
              <h2 className="font-display text-sm font-semibold tracking-[0.18em] uppercase text-[var(--rw-ink-muted)]">
                Android App & Offline Install
              </h2>
              <p className="text-xs text-[var(--rw-ink-muted)]">
                Install RETRO.WAVE as a standalone full-screen Android app with offline support and home-screen shortcuts. Ready for Google Play packaging via Capacitor or Bubblewrap (see <code className="font-mono text-[11px]">ANDROID_PUBLISH.md</code>).
              </p>
              <div className="pt-1">
                <PWAInstallButton />
              </div>
            </div>

            <div className="space-y-2.5 pt-4 border-t border-[var(--rw-border)]">
              <h2 className="font-display text-sm font-semibold tracking-[0.18em] uppercase text-[var(--rw-ink-muted)]">
                Keyboard Shortcuts
              </h2>
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-x-6 gap-y-1.5 text-xs">
                {SHORTCUTS.map((s) => (
                  <div
                    key={s.key}
                    className="flex items-center justify-between gap-2 py-1 border-b border-[var(--rw-border)]/60"
                  >
                    <span className="text-[var(--rw-ink-muted)]">{s.desc}</span>
                    <kbd className="font-mono text-[11px] px-1.5 py-0.5 rounded-[2px] bg-[var(--rw-well)] border border-[var(--rw-border-strong)] text-[var(--rw-ink)] whitespace-nowrap">
                      {s.key}
                    </kbd>
                  </div>
                ))}
              </div>
            </div>
          </div>
        </section>
      </div>
    </div>
  );
}
