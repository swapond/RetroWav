import React, { useRef, useState } from 'react';
import { mechanicalSfx } from '../audio/mechanicalSfx';
import { clamp } from '../utils/format';

interface RotaryKnobProps {
  label: string;
  value: number;
  min: number;
  max: number;
  step?: number;
  defaultValue?: number;
  size?: 'sm' | 'md' | 'lg';
  unit?: string;
  formatValue?: (val: number) => string;
  onChange: (value: number) => void;
  disabled?: boolean;
}

const SIZE_MAP = {
  sm: 52,
  md: 68,
  lg: 98,
};

export function RotaryKnob({
  label,
  value,
  min,
  max,
  step = 1,
  defaultValue,
  size = 'md',
  unit = '',
  formatValue,
  onChange,
  disabled = false,
}: RotaryKnobProps) {
  const [dragging, setDragging] = useState(false);
  const startYRef = useRef(0);
  const startValRef = useRef(value);
  const px = SIZE_MAP[size];

  const normalized = clamp((value - min) / (max - min), 0, 1);
  // -135deg to +135deg sweep
  const angle = -135 + normalized * 270;

  const commit = (raw: number) => {
    const stepped = Math.round(raw / step) * step;
    const next = clamp(Number(stepped.toFixed(4)), min, max);
    if (next !== value) {
      mechanicalSfx.play('detent');
      onChange(next);
    }
  };

  const handlePointerDown = (e: React.PointerEvent<HTMLDivElement>) => {
    if (disabled) return;
    e.preventDefault();
    e.currentTarget.setPointerCapture(e.pointerId);
    startYRef.current = e.clientY;
    startValRef.current = value;
    setDragging(true);
  };

  const handlePointerMove = (e: React.PointerEvent<HTMLDivElement>) => {
    if (!dragging || disabled) return;
    const dy = startYRef.current - e.clientY;
    const sensitivity = (max - min) / 150;
    commit(startValRef.current + dy * sensitivity);
  };

  const handlePointerUp = (e: React.PointerEvent<HTMLDivElement>) => {
    if (dragging) {
      try {
        e.currentTarget.releasePointerCapture(e.pointerId);
      } catch {
        // Ignore
      }
      setDragging(false);
    }
  };

  const handleWheel = (e: React.WheelEvent<HTMLDivElement>) => {
    if (disabled) return;
    e.preventDefault();
    const dir = e.deltaY < 0 ? 1 : -1;
    commit(value + dir * step * (e.shiftKey ? 5 : 1));
  };

  const handleKeyDown = (e: React.KeyboardEvent<HTMLDivElement>) => {
    if (disabled) return;
    if (e.key === 'ArrowUp' || e.key === 'ArrowRight') {
      e.preventDefault();
      commit(value + step);
    } else if (e.key === 'ArrowDown' || e.key === 'ArrowLeft') {
      e.preventDefault();
      commit(value - step);
    } else if (e.key === 'Home') {
      e.preventDefault();
      commit(min);
    } else if (e.key === 'End') {
      e.preventDefault();
      commit(max);
    }
  };

  const handleDoubleClick = () => {
    if (disabled || defaultValue === undefined) return;
    mechanicalSfx.play('toggle');
    onChange(defaultValue);
  };

  const display = formatValue ? formatValue(value) : `${Math.round(value * 10) / 10}${unit}`;

  // Radial calibration ticks
  const ticks = [];
  const totalTicks = 11;
  for (let i = 0; i < totalTicks; i++) {
    const tAngle = -135 + (i / (totalTicks - 1)) * 270;
    const active = i / (totalTicks - 1) <= normalized + 0.01;
    ticks.push(
      <line
        key={i}
        x1={50}
        y1={4}
        x2={50}
        y2={i % 5 === 0 ? 11 : 8.5}
        stroke={active && !disabled ? 'var(--rw-accent)' : 'var(--rw-ink-dim)'}
        strokeWidth={i % 5 === 0 ? 2 : 1.4}
        strokeLinecap="round"
        transform={`rotate(${tAngle} 50 50)`}
      />,
    );
  }

  return (
    <div className={`flex flex-col items-center select-none ${disabled ? 'opacity-45' : ''}`}>
      <div
        role="slider"
        tabIndex={disabled ? -1 : 0}
        aria-label={label}
        aria-valuemin={min}
        aria-valuemax={max}
        aria-valuenow={value}
        aria-valuetext={display}
        onPointerDown={handlePointerDown}
        onPointerMove={handlePointerMove}
        onPointerUp={handlePointerUp}
        onPointerCancel={handlePointerUp}
        onWheel={handleWheel}
        onKeyDown={handleKeyDown}
        onDoubleClick={handleDoubleClick}
        title={`${label}: ${display} (drag up/down or scroll; double-click to reset)`}
        style={{ width: px, height: px }}
        className="relative flex items-center justify-center rounded-full touch-none cursor-ns-resize focus-visible:outline-2 focus-visible:outline-offset-2"
      >
        <svg viewBox="0 0 100 100" className="w-full h-full pointer-events-none">
          {ticks}
        </svg>

        {/* Knurled metallic outer skirt */}
        <div
          className="absolute rounded-full pointer-events-none"
          style={{
            width: '74%',
            height: '74%',
            background: `radial-gradient(circle at 32% 28%, var(--rw-knob-ring) 0%, var(--rw-metal-dark) 75%, #161715 100%)`,
            boxShadow: dragging
              ? '0 4px 10px rgba(0,0,0,0.6), inset 0 1px 1px rgba(255,255,255,0.28)'
              : '0 7px 14px rgba(0,0,0,0.48), 0 2px 3px rgba(0,0,0,0.55), inset 0 1px 1px rgba(255,255,255,0.32)',
            border: '1px solid rgba(0,0,0,0.55)',
          }}
        />

        {/* Rotating machined cap */}
        <div
          className="absolute rounded-full flex items-start justify-center pointer-events-none"
          style={{
            width: '58%',
            height: '58%',
            transform: `rotate(${angle}deg)`,
            transition: dragging ? 'none' : 'transform 120ms cubic-bezier(0.16, 1, 0.3, 1)',
            background: `radial-gradient(circle at 34% 30%, color-mix(in srgb, var(--rw-knob-top) 128%, white) 0%, var(--rw-knob-top) 68%, rgba(0,0,0,0.65) 100%)`,
            border: '1px solid rgba(255,255,255,0.1)',
            boxShadow: 'inset 0 1px 2px rgba(255,255,255,0.18)',
          }}
        >
          <span
            className="block rounded-full mt-[10%]"
            style={{
              width: size === 'lg' ? 4 : 3,
              height: size === 'lg' ? 14 : 9,
              backgroundColor: disabled ? 'var(--rw-ink-dim)' : 'var(--rw-accent)',
              boxShadow: disabled ? 'none' : '0 0 6px var(--rw-accent-glow)',
            }}
          />
        </div>
      </div>

      <span className="mt-1.5 font-display text-[11px] tracking-[0.14em] uppercase text-[var(--rw-ink-muted)] leading-none whitespace-nowrap">
        {label}
      </span>
      <span className="mt-1 font-mono text-[11px] rw-tabular text-[var(--rw-ink)] leading-none whitespace-nowrap">
        {display}
      </span>
    </div>
  );
}
