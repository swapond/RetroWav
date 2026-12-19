import React from 'react';
import { Upload } from 'lucide-react';

interface DropOverlayProps {
  visible: boolean;
}

export function DropOverlay({ visible }: DropOverlayProps) {
  if (!visible) return null;

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/75 backdrop-blur-sm p-6 pointer-events-none"
      aria-live="polite"
    >
      <div className="rw-chassis max-w-md w-full rounded-[6px] p-10 text-center border-2 border-dashed border-[var(--rw-accent)]">
        <div className="w-14 h-14 mx-auto mb-4 rounded-[4px] bg-[var(--rw-well)] border border-[var(--rw-border-strong)] flex items-center justify-center text-[var(--rw-accent)]">
          <Upload className="w-7 h-7" />
        </div>
        <h2 className="font-display text-3xl font-bold tracking-[0.08em] uppercase text-[var(--rw-ink)]">
          Insert Audio Files
        </h2>
        <p className="mt-2 text-sm text-[var(--rw-ink-muted)]">
          Drop MP3, WAV, FLAC, M4A, or OGG files to load them into your local cassette library.
        </p>
      </div>
    </div>
  );
}
