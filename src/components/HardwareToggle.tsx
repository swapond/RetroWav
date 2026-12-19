import React from 'react';
import { mechanicalSfx } from '../audio/mechanicalSfx';

interface HardwareToggleProps {
  checked: boolean;
  onChange: (next: boolean) => void;
  label: string;
  compact?: boolean;
  disabled?: boolean;
}

export function HardwareToggle({
  checked,
  onChange,
  label,
  compact = false,
  disabled = false,
}: HardwareToggleProps) {
  return (
    <button
      type="button"
      role="switch"
      aria-checked={checked}
      aria-label={label}
      disabled={disabled}
      onClick={() => {
        mechanicalSfx.play('toggle');
        onChange(!checked);
      }}
      className={`group inline-flex items-center gap-2.5 cursor-pointer disabled:opacity-45 disabled:cursor-not-allowed whitespace-nowrap shrink-0`}
    >
      <span
        className={`relative inline-flex items-center rounded-[3px] border border-[var(--rw-border-strong)] bg-[var(--rw-well)] shadow-[inset_0_2px_4px_rgba(0,0,0,0.55)] transition-colors ${
          compact ? 'w-10 h-5' : 'w-12 h-6'
        }`}
      >
        <span
          className={`absolute rounded-[2px] border border-black/60 shadow-[0_2px_3px_rgba(0,0,0,0.5),inset_0_1px_0_rgba(255,255,255,0.4)] transition-transform duration-150 ${
            compact ? 'w-4 h-3.5' : 'w-5 h-4'
          }`}
          style={{
            background: 'linear-gradient(180deg, var(--rw-metal) 0%, var(--rw-metal-dark) 100%)',
            transform: checked
              ? compact
                ? 'translateX(20px)'
                : 'translateX(24px)'
              : 'translateX(2px)',
          }}
        />
      </span>
      <span className="font-mono text-[11px] tracking-[0.08em] uppercase text-[var(--rw-ink-muted)] group-hover:text-[var(--rw-ink)] transition-colors">
        {checked ? 'ON' : 'OFF'}
      </span>
    </button>
  );
}
