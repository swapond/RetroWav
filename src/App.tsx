import React, { useEffect, useRef, useState } from 'react';
import { X } from 'lucide-react';
import { PlayerProvider, usePlayer } from './context/PlayerContext';
import { TopBar } from './components/TopBar';
import { PlayerView } from './components/PlayerView';
import { LibraryView } from './components/LibraryView';
import { EffectsView } from './components/EffectsView';
import { VisualizerView } from './components/VisualizerView';
import { SettingsView } from './components/SettingsView';
import { DropOverlay } from './components/DropOverlay';
import { OfflineIndicator } from './components/OfflineIndicator';

function RetroWaveShell() {
  const { section, isLibraryLoading, importFiles, notices, dismissNotice } = usePlayer();
  const [dragging, setDragging] = useState(false);
  const dragDepthRef = useRef(0);

  // Global drag-and-drop import handler
  useEffect(() => {
    const hasFiles = (e: DragEvent) =>
      Boolean(e.dataTransfer && Array.from(e.dataTransfer.types).includes('Files'));

    const onDragEnter = (e: DragEvent) => {
      if (!hasFiles(e)) return;
      e.preventDefault();
      dragDepthRef.current++;
      setDragging(true);
    };

    const onDragOver = (e: DragEvent) => {
      if (!hasFiles(e)) return;
      e.preventDefault();
    };

    const onDragLeave = (e: DragEvent) => {
      if (!hasFiles(e)) return;
      dragDepthRef.current = Math.max(0, dragDepthRef.current - 1);
      if (dragDepthRef.current === 0) setDragging(false);
    };

    const onDrop = (e: DragEvent) => {
      if (!hasFiles(e)) return;
      e.preventDefault();
      dragDepthRef.current = 0;
      setDragging(false);
      if (e.dataTransfer?.files && e.dataTransfer.files.length > 0) {
        void importFiles(e.dataTransfer.files);
      }
    };

    window.addEventListener('dragenter', onDragEnter);
    window.addEventListener('dragover', onDragOver);
    window.addEventListener('dragleave', onDragLeave);
    window.addEventListener('drop', onDrop);

    return () => {
      window.removeEventListener('dragenter', onDragEnter);
      window.removeEventListener('dragover', onDragOver);
      window.removeEventListener('dragleave', onDragLeave);
      window.removeEventListener('drop', onDrop);
    };
  }, [importFiles]);

  return (
    <div className="min-h-screen flex flex-col pb-16 md:pb-8">
      <TopBar />

      <main className="flex-1">
        {isLibraryLoading ? (
          <div className="max-w-6xl mx-auto px-6 py-24 text-center">
            <div className="font-display text-xl tracking-[0.18em] uppercase text-[var(--rw-ink-muted)]">
              Warming Up Cassette Deck...
            </div>
          </div>
        ) : section === 'player' ? (
          <PlayerView />
        ) : section === 'library' ? (
          <LibraryView />
        ) : section === 'effects' ? (
          <EffectsView />
        ) : section === 'visualizer' ? (
          <VisualizerView />
        ) : (
          <SettingsView />
        )}
      </main>

      <DropOverlay visible={dragging} />
      <OfflineIndicator />

      {/* Subtle transient notifications */}
      {notices.length > 0 && (
        <div
          className="fixed bottom-18 md:bottom-5 right-4 z-50 flex flex-col gap-2 max-w-sm w-[calc(100%-2rem)] pointer-events-none"
          aria-live="polite"
        >
          {notices.map((n) => (
            <div
              key={n.id}
              className={`pointer-events-auto rw-chassis rounded-[4px] px-3.5 py-2.5 flex items-center justify-between gap-3 text-xs border ${
                n.tone === 'error'
                  ? 'border-[var(--rw-danger)]/70 text-[var(--rw-danger)]'
                  : n.tone === 'success'
                    ? 'border-[var(--rw-accent)]/70 text-[var(--rw-ink)]'
                    : 'border-[var(--rw-border-strong)] text-[var(--rw-ink)]'
              }`}
            >
              <span>{n.message}</span>
              <button
                type="button"
                onClick={() => dismissNotice(n.id)}
                aria-label="Dismiss message"
                className="text-[var(--rw-ink-dim)] hover:text-[var(--rw-ink)] cursor-pointer shrink-0"
              >
                <X className="w-3.5 h-3.5" />
              </button>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}

export default function App() {
  return (
    <PlayerProvider>
      <RetroWaveShell />
    </PlayerProvider>
  );
}
