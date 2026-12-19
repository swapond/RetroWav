import React, { useEffect, useRef } from 'react';
import { audioEngine } from '../audio/audioEngine';
import { clamp } from '../utils/format';

interface VuMeterProps {
  compact?: boolean;
  isPlaying: boolean;
}

/**
 * Maps linear RMS (0..1) to VU meter needle angle (-42deg to +42deg)
 */
function rmsToAngle(rms: number): number {
  const db = rms > 0.0001 ? 20 * Math.log10(rms * 2.2) : -40;
  const clampedDb = clamp(db, -20, 3);
  const ratio = (clampedDb + 20) / 23;
  return -42 + ratio * 84;
}

export function VuMeter({ compact = false, isPlaying }: VuMeterProps) {
  const leftNeedleRef = useRef<SVGGElement | null>(null);
  const rightNeedleRef = useRef<SVGGElement | null>(null);
  const leftPeakRef = useRef<HTMLSpanElement | null>(null);
  const rightPeakRef = useRef<HTMLSpanElement | null>(null);

  useEffect(() => {
    let rafId = 0;
    let smoothL = 0;
    let smoothR = 0;
    let peakHoldL = 0;
    let peakHoldR = 0;

    const tick = () => {
      if (document.hidden) {
        rafId = requestAnimationFrame(tick);
        return;
      }

      const frame = audioEngine.readAnalyserFrame();
      const targetL = frame && isPlaying ? frame.leftLevel : 0;
      const targetR = frame && isPlaying ? frame.rightLevel : 0;
      const peakL = frame && isPlaying ? frame.leftPeak : 0;
      const peakR = frame && isPlaying ? frame.rightPeak : 0;

      // Natural analog ballistic response (fast attack, smooth damped return)
      smoothL += (targetL - smoothL) * (targetL > smoothL ? 0.34 : 0.14);
      smoothR += (targetR - smoothR) * (targetR > smoothR ? 0.34 : 0.14);

      if (peakL > 0.78) peakHoldL = 10;
      else if (peakHoldL > 0) peakHoldL--;

      if (peakR > 0.78) peakHoldR = 10;
      else if (peakHoldR > 0) peakHoldR--;

      const angleL = rmsToAngle(smoothL);
      const angleR = rmsToAngle(smoothR);

      if (leftNeedleRef.current) {
        leftNeedleRef.current.style.transform = `rotate(${angleL}deg)`;
      }
      if (rightNeedleRef.current) {
        rightNeedleRef.current.style.transform = `rotate(${angleR}deg)`;
      }
      if (leftPeakRef.current) {
        leftPeakRef.current.style.opacity = peakHoldL > 0 ? '1' : '0.18';
      }
      if (rightPeakRef.current) {
        rightPeakRef.current.style.opacity = peakHoldR > 0 ? '1' : '0.18';
      }

      rafId = requestAnimationFrame(tick);
    };

    rafId = requestAnimationFrame(tick);
    return () => cancelAnimationFrame(rafId);
  }, [isPlaying]);

  const renderDial = (channel: 'L' | 'R') => (
    <div
      className={`relative rounded-[3px] overflow-hidden border border-black/65 ${
        compact ? 'px-2 pt-2 pb-1' : 'px-4 pt-3.5 pb-2'
      }`}
      style={{
        background: `radial-gradient(ellipse at 50% 88%, color-mix(in srgb, var(--rw-vu-bg) 94%, white) 0%, var(--rw-vu-bg) 72%, color-mix(in srgb, var(--rw-vu-bg) 78%, black) 100%)`,
        boxShadow: 'inset 0 4px 12px rgba(0,0,0,0.34)',
      }}
    >
      {/* Peak LED Lamp */}
      <div className="flex items-center justify-between mb-1">
        <span
          className="font-display font-bold tracking-[0.16em] uppercase"
          style={{
            color: 'var(--rw-vu-ink)',
            fontSize: compact ? 10 : 12,
          }}
        >
          CH {channel}
        </span>
        <div className="flex items-center gap-1.5">
          <span
            className="font-mono uppercase"
            style={{ color: 'var(--rw-vu-ink)', opacity: 0.65, fontSize: compact ? 8 : 10 }}
          >
            PEAK
          </span>
          <span
            ref={channel === 'L' ? leftPeakRef : rightPeakRef}
            className="w-2 h-2 rounded-full transition-opacity duration-75"
            style={{
              backgroundColor: 'var(--rw-vu-red)',
              boxShadow: '0 0 6px var(--rw-vu-red)',
              opacity: 0.18,
            }}
          />
        </div>
      </div>

      <svg viewBox="0 0 180 96" className="w-full h-auto block">
        {/* Safe arc (-20 to 0 dB) */}
        <path
          d="M 24 68 A 76 76 0 0 1 124 25"
          fill="none"
          stroke="var(--rw-vu-ink)"
          strokeWidth="2.2"
          opacity="0.78"
        />
        {/* Red overload arc (0 to +3 dB) */}
        <path
          d="M 124 25 A 76 76 0 0 1 156 68"
          fill="none"
          stroke="var(--rw-vu-red)"
          strokeWidth="3.8"
        />

        {/* Tick labels */}
        {[
          { label: '-20', angle: -42, red: false },
          { label: '-10', angle: -24, red: false },
          { label: '-5', angle: -10, red: false },
          { label: '-3', angle: 2, red: false },
          { label: '0', angle: 18, red: false },
          { label: '+3', angle: 40, red: true },
        ].map((tick) => {
          const rad = ((tick.angle - 90) * Math.PI) / 180;
          const x1 = 90 + Math.cos(rad) * 66;
          const y1 = 92 + Math.sin(rad) * 66;
          const x2 = 90 + Math.cos(rad) * 76;
          const y2 = 92 + Math.sin(rad) * 76;
          const tx = 90 + Math.cos(rad) * 55;
          const ty = 92 + Math.sin(rad) * 55;
          return (
            <g key={tick.label}>
              <line
                x1={x1}
                y1={y1}
                x2={x2}
                y2={y2}
                stroke={tick.red ? 'var(--rw-vu-red)' : 'var(--rw-vu-ink)'}
                strokeWidth={tick.red ? 2 : 1.3}
              />
              <text
                x={tx}
                y={ty}
                textAnchor="middle"
                dominantBaseline="middle"
                fontSize={compact ? 8 : 8.5}
                fontFamily="IBM Plex Mono, monospace"
                fontWeight="600"
                fill={tick.red ? 'var(--rw-vu-red)' : 'var(--rw-vu-ink)'}
              >
                {tick.label}
              </text>
            </g>
          );
        })}

        {/* Center VU legend */}
        <text
          x="90"
          y="71"
          textAnchor="middle"
          fontSize={compact ? 11 : 12}
          fontFamily="Barlow Condensed, sans-serif"
          fontWeight="700"
          letterSpacing="2"
          fill="var(--rw-vu-ink)"
          opacity="0.72"
        >
          VU
        </text>

        {/* Moving Needle */}
        <g
          ref={channel === 'L' ? leftNeedleRef : rightNeedleRef}
          style={{
            transformOrigin: '90px 96px',
            transform: 'rotate(-42deg)',
            willChange: 'transform',
          }}
        >
          <line
            x1="90"
            y1="96"
            x2="90"
            y2="20"
            stroke="var(--rw-vu-needle)"
            strokeWidth="2"
            strokeLinecap="round"
          />
          <circle cx="90" cy="96" r="6" fill="#222" stroke="rgba(255,255,255,0.22)" strokeWidth="1" />
        </g>
      </svg>

      {/* Subtle glass reflection */}
      <div
        className="pointer-events-none absolute inset-0"
        style={{
          background:
            'linear-gradient(145deg, rgba(255,255,255,0.16) 0%, transparent 42%, rgba(0,0,0,0.08) 100%)',
        }}
      />
    </div>
  );

  return (
    <div className={`grid grid-cols-2 ${compact ? 'gap-2.5' : 'gap-4 sm:gap-6'}`}>
      {renderDial('L')}
      {renderDial('R')}
    </div>
  );
}
