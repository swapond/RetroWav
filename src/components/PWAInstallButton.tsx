import React, { useState } from 'react';
import { Download, Smartphone, X } from 'lucide-react';
import { usePWAInstall } from '../hooks/usePWAInstall';

interface PWAInstallButtonProps {
  compact?: boolean;
}

export function PWAInstallButton({ compact = false }: PWAInstallButtonProps) {
  const { isInstallable, isInstalled, isIOS, install } = usePWAInstall();
  const [showGuide, setShowGuide] = useState(false);

  if (isInstalled) {
    return compact ? null : (
      <p className="font-mono text-xs text-[var(--rw-ink-muted)]">
        Installed as standalone app.
      </p>
    );
  }

  if (isInstallable) {
    return (
      <button
        type="button"
        onClick={() => void install()}
        className="rw-key rw-key-accent inline-flex items-center gap-2 px-4 py-2 rounded-[3px] text-xs font-semibold uppercase tracking-[0.08em] cursor-pointer whitespace-nowrap"
      >
        <Download className="w-3.5 h-3.5" />
        Install Android App
      </button>
    );
  }

  if (isIOS) {
    return (
      <>
        <button
          type="button"
          onClick={() => setShowGuide(true)}
          className="rw-key inline-flex items-center gap-2 px-3.5 py-2 rounded-[3px] text-xs font-medium cursor-pointer whitespace-nowrap"
        >
          <Smartphone className="w-3.5 h-3.5" />
          Install on iOS
        </button>

        {showGuide && (
          <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/70 p-4">
            <div className="rw-chassis max-w-sm w-full rounded-[6px] p-6 space-y-4">
              <div className="flex items-center justify-between">
                <h3 className="font-display text-lg font-bold tracking-[0.08em] uppercase text-[var(--rw-ink)]">
                  Add to Home Screen
                </h3>
                <button
                  type="button"
                  onClick={() => setShowGuide(false)}
                  aria-label="Close instructions"
                  className="text-[var(--rw-ink-muted)] hover:text-[var(--rw-ink)] cursor-pointer"
                >
                  <X className="w-4 h-4" />
                </button>
              </div>
              <p className="text-sm text-[var(--rw-ink-muted)] leading-relaxed">
                1. Tap the <strong>Share</strong> button in Safari.<br />
                2. Scroll down and select <strong>Add to Home Screen</strong>.
              </p>
              <button
                type="button"
                onClick={() => setShowGuide(false)}
                className="rw-key w-full py-2 rounded-[3px] text-xs font-medium cursor-pointer"
              >
                Close
              </button>
            </div>
          </div>
        )}
      </>
    );
  }

  if (compact) return null;

  return (
    <p className="text-xs text-[var(--rw-ink-muted)] leading-relaxed">
      Open this app in Chrome on Android and tap the browser menu → <strong>Install app</strong> (or <strong>Add to Home screen</strong>) to launch it full-screen offline.
    </p>
  );
}
