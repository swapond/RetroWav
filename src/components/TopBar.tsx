import React from 'react';
import { Disc3, SlidersHorizontal, Library, Activity, Settings, Upload } from 'lucide-react';
import { usePlayer } from '../context/PlayerContext';
import { AppSection } from '../types/audio';

const NAV_ITEMS: Array<{ id: AppSection; label: string; icon: React.ComponentType<{ className?: string }> }> = [
  { id: 'player', label: 'Player', icon: Disc3 },
  { id: 'library', label: 'Library', icon: Library },
  { id: 'effects', label: 'Effects', icon: SlidersHorizontal },
  { id: 'visualizer', label: 'Visualizer', icon: Activity },
  { id: 'settings', label: 'Settings', icon: Settings },
];

export function TopBar() {
  const { section, setSection, triggerImportDialog } = usePlayer();

  return (
    <>
      <header className="sticky top-0 z-40 h-14 px-4 sm:px-6 border-b border-[var(--rw-border-strong)] bg-[var(--rw-chassis)]/95 backdrop-blur-sm">
        <div className="max-w-6xl mx-auto h-full flex items-center justify-between gap-8">
          {/* Zone 1: Engraved wordmark */}
          <button
            type="button"
            onClick={() => setSection('player')}
            className="font-display text-2xl font-bold tracking-[0.14em] text-[var(--rw-ink)] whitespace-nowrap shrink-0 cursor-pointer hover:text-[var(--rw-accent)] transition-colors"
          >
            RETRO.WAVE
          </button>

          {/* Zone 2: 5 concise single-line section links */}
          <nav aria-label="Primary sections" className="hidden md:flex items-center gap-6">
            {NAV_ITEMS.map((item) => {
              const active = section === item.id;
              return (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => setSection(item.id)}
                  className={`relative py-1.5 text-sm font-medium whitespace-nowrap shrink-0 cursor-pointer transition-colors ${
                    active
                      ? 'text-[var(--rw-accent)]'
                      : 'text-[var(--rw-ink-muted)] hover:text-[var(--rw-ink)]'
                  }`}
                >
                  {item.label}
                  {active && (
                    <span
                      className="absolute left-0 right-0 -bottom-[15px] h-[2px] bg-[var(--rw-accent)]"
                      aria-hidden="true"
                    />
                  )}
                </button>
              );
            })}
          </nav>

          {/* Zone 3: 1 primary action */}
          <button
            type="button"
            onClick={triggerImportDialog}
            className="rw-key rw-key-accent inline-flex items-center gap-2 px-3.5 py-1.5 rounded-[3px] text-xs font-semibold tracking-[0.06em] uppercase whitespace-nowrap shrink-0 cursor-pointer"
          >
            <Upload className="w-3.5 h-3.5" />
            Import
          </button>
        </div>
      </header>

      {/* Mobile bottom hardware selector bar (<= 15% viewport height) */}
      <nav
        aria-label="Mobile navigation"
        className="md:hidden fixed bottom-0 left-0 right-0 z-40 border-t border-[var(--rw-border-strong)] bg-[var(--rw-chassis)]/95 backdrop-blur-sm pb-safe"
      >
        <div className="grid grid-cols-5 h-14">
          {NAV_ITEMS.map((item) => {
            const Icon = item.icon;
            const active = section === item.id;
            return (
              <button
                key={item.id}
                type="button"
                onClick={() => setSection(item.id)}
                className={`flex flex-col items-center justify-center gap-0.5 min-h-[44px] cursor-pointer transition-colors ${
                  active ? 'text-[var(--rw-accent)]' : 'text-[var(--rw-ink-muted)]'
                }`}
              >
                <Icon className="w-[18px] h-[18px]" />
                <span className="text-[10px] font-medium leading-none tracking-tight whitespace-nowrap">
                  {item.label}
                </span>
              </button>
            );
          })}
        </div>
      </nav>
    </>
  );
}
