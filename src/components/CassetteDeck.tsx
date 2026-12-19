import React from 'react';
import { EjectIcon } from './icons/EjectIcon';
import { PlaybackStatus, TrackRecord } from '../types/audio';
import { clamp, formatTime } from '../utils/format';

interface CassetteDeckProps {
  track: TrackRecord | null;
  status: PlaybackStatus;
  progress: number; // 0..1
  duration: number;
  isEjecting: boolean;
  onEject: () => void;
  onTogglePlay: () => void;
}

export function CassetteDeck({
  track,
  status,
  progress,
  duration,
  isEjecting,
  onEject,
  onTogglePlay,
}: CassetteDeckProps) {
  const isPlaying = status === 'playing';
  const isRW = status === 'rewinding';
  const isFF = status === 'fastforwarding';
  const isSpinning = isPlaying || isRW || isFF;

  // Supply reel shrinks as tape progresses; take-up reel grows
  const p = clamp(progress, 0, 1);
  const leftPackRadius = 31 + (1 - p) * 26;
  const rightPackRadius = 31 + p * 26;

  const spinClass = isRW
    ? 'rw-reel-spin-reverse'
    : isFF
      ? 'rw-reel-spin-fast'
      : 'rw-reel-spin';

  const sideLabel = track?.album.toLowerCase().includes('side b') ? 'B' : 'A';
  const tapeLengthLabel = duration > 0 ? `C-${Math.max(10, Math.round((duration / 60) * 2))}` : 'C-60';

  return (
    <div className="relative rw-panel rounded-[5px] p-4 sm:p-5 select-none">
      {/* Corner machined screws */}
      <span className="rw-screw absolute top-2.5 left-2.5" aria-hidden="true" />
      <span className="rw-screw absolute top-2.5 right-2.5" aria-hidden="true" />
      <span className="rw-screw absolute bottom-2.5 left-2.5" aria-hidden="true" />
      <span className="rw-screw absolute bottom-2.5 right-2.5" aria-hidden="true" />

      {/* Header legend */}
      <div className="flex items-center justify-between px-4 mb-3">
        <span className="font-display text-xs tracking-[0.2em] uppercase text-[var(--rw-ink-muted)]">
          Auto-Reverse Cassette Deck
        </span>
        <button
          type="button"
          onClick={onEject}
          aria-label="Eject cassette and open library"
          className="rw-key inline-flex items-center gap-1.5 px-2.5 py-1 rounded-[2px] text-[10px] font-mono uppercase tracking-[0.1em] cursor-pointer"
        >
          <EjectIcon className="w-3 h-3" />
          Eject
        </button>
      </div>

      {/* Recessed Cassette Well */}
      <div
        className="relative overflow-hidden rounded-[4px] border border-black/70 px-3 py-4 sm:px-5 sm:py-5"
        style={{
          background: 'linear-gradient(180deg, #0b0c0a 0%, #161714 52%, #0e0f0d 100%)',
          boxShadow: 'inset 0 6px 18px rgba(0,0,0,0.78), inset 0 -2px 6px rgba(0,0,0,0.6)',
        }}
      >
        {/* Inner mechanical bay spindles visible behind cassette */}
        <div
          className="pointer-events-none absolute inset-x-0 bottom-0 h-10 opacity-35"
          style={{
            background: 'linear-gradient(180deg, transparent 0%, rgba(169,167,158,0.16) 100%)',
          }}
        />

        {/* Cassette Body (slides slightly out on eject) */}
        <div
          onClick={track ? onTogglePlay : onEject}
          role="button"
          tabIndex={0}
          onKeyDown={(e) => {
            if (e.key === 'Enter' || e.key === ' ') {
              e.preventDefault();
              if (track) onTogglePlay();
              else onEject();
            }
          }}
          aria-label={track ? (isPlaying ? 'Pause cassette' : 'Play cassette') : 'Open library to load cassette'}
          className="relative mx-auto max-w-[540px] w-full aspect-[1.58/1] rounded-[8px] cursor-pointer transition-transform duration-300 ease-[cubic-bezier(0.16,1,0.3,1)]"
          style={{
            transform: isEjecting
              ? 'translateY(-18px) scale(0.96)'
              : 'translateY(0) scale(1)',
            opacity: isEjecting ? 0.55 : 1,
            backgroundColor: 'var(--rw-cassette-shell)',
            border: '1px solid rgba(255,255,255,0.12)',
            boxShadow:
              '0 14px 28px rgba(0,0,0,0.62), inset 0 1px 0 rgba(255,255,255,0.14), inset 0 -4px 8px rgba(0,0,0,0.45)',
          }}
        >
          {/* Molded corner micro-screws */}
          <span className="absolute top-2 left-2 w-2 h-2 rounded-full bg-black/55 border border-white/15" />
          <span className="absolute top-2 right-2 w-2 h-2 rounded-full bg-black/55 border border-white/15" />
          <span className="absolute bottom-2 left-2 w-2 h-2 rounded-full bg-black/55 border border-white/15" />
          <span className="absolute bottom-2 right-2 w-2 h-2 rounded-full bg-black/55 border border-white/15" />

          {/* Printed Paper J-Card Label */}
          <div
            className="absolute inset-x-[6.5%] top-[7.5%] bottom-[24%] rounded-[3px] overflow-hidden flex flex-col"
            style={{
              backgroundColor: 'var(--rw-cassette-label)',
              color: 'var(--rw-cassette-ink)',
              boxShadow: 'inset 0 0 0 1px rgba(0,0,0,0.16)',
            }}
          >
            {/* Top label band */}
            <div className="flex items-center justify-between gap-3 px-3 sm:px-4 pt-2 sm:pt-2.5 pb-1">
              <div className="flex items-center gap-2 min-w-0">
                <span className="font-display font-bold text-sm sm:text-base tracking-[0.06em] leading-none shrink-0">
                  {sideLabel}
                </span>
                <span className="h-3 w-[1px] bg-black/25 shrink-0" />
                <div className="min-w-0">
                  <p className="font-sans text-[11px] sm:text-sm font-semibold leading-tight truncate">
                    {track ? track.title : 'No Cassette Loaded'}
                  </p>
                  <p className="font-mono text-[9px] sm:text-[10px] opacity-70 truncate">
                    {track ? track.artist : 'Insert local MP3, WAV, FLAC, M4A, or OGG'}
                  </p>
                </div>
              </div>

              {/* Optional embedded album art thumb or tape spec */}
              <div className="flex items-center gap-2 shrink-0">
                {track?.coverArt ? (
                  <img
                    src={track.coverArt}
                    alt={`${track.title} cover art`}
                    referrerPolicy="no-referrer"
                    className="w-7 h-7 sm:w-9 sm:h-9 rounded-[2px] object-cover border border-black/25"
                  />
                ) : (
                  <div className="text-right font-mono text-[9px] leading-tight opacity-75 hidden sm:block">
                    <div>{track ? track.format : 'TYPE II'}</div>
                    <div className="rw-tabular">{duration > 0 ? formatTime(duration) : tapeLengthLabel}</div>
                  </div>
                )}
              </div>
            </div>

            {/* Signature stripe separating metadata and tape window */}
            <div
              className="h-2 sm:h-2.5 w-full shrink-0"
              style={{
                background: `linear-gradient(90deg, var(--rw-cassette-stripe) 0%, var(--rw-cassette-stripe) 72%, color-mix(in srgb, var(--rw-cassette-stripe) 55%, black) 72%)`,
              }}
            />

            {/* Lower label region framing the transparent tape window */}
            <div className="relative flex-1 flex items-center justify-center px-3 py-1.5">
              {/* Transparent smoked acrylic tape window */}
              <div
                className="relative w-[78%] h-[82%] rounded-[4px] overflow-hidden border border-black/60"
                style={{
                  background: 'linear-gradient(180deg, #161714 0%, #0b0c0a 60%, #171815 100%)',
                  boxShadow: 'inset 0 3px 10px rgba(0,0,0,0.85)',
                }}
              >
                <svg viewBox="0 0 360 110" className="w-full h-full">
                  <defs>
                    <clipPath id="rw-tape-window-clip">
                      <rect x="0" y="0" width="360" height="110" rx="4" />
                    </clipPath>
                  </defs>

                  <g clipPath="url(#rw-tape-window-clip)">
                    {/* Left Supply Magnetic Tape Pack */}
                    <circle
                      cx="88"
                      cy="55"
                      r={leftPackRadius}
                      fill="#1b1410"
                      stroke="#2f231b"
                      strokeWidth="1.2"
                    />
                    <circle
                      cx="88"
                      cy="55"
                      r={Math.max(24, leftPackRadius - 4)}
                      fill="none"
                      stroke="rgba(255,215,170,0.08)"
                      strokeWidth="1"
                      strokeDasharray="6 4"
                    />

                    {/* Right Take-up Magnetic Tape Pack */}
                    <circle
                      cx="272"
                      cy="55"
                      r={rightPackRadius}
                      fill="#1b1410"
                      stroke="#2f231b"
                      strokeWidth="1.2"
                    />
                    <circle
                      cx="272"
                      cy="55"
                      r={Math.max(24, rightPackRadius - 4)}
                      fill="none"
                      stroke="rgba(255,215,170,0.08)"
                      strokeWidth="1"
                      strokeDasharray="6 4"
                    />

                    {/* Left & Right Guide Rollers + Moving Ribbon */}
                    <line
                      x1="88"
                      y1="55"
                      x2="180"
                      y2="104"
                      stroke="#3c2d23"
                      strokeWidth="3"
                    />
                    <line
                      x1="272"
                      y1="55"
                      x2="180"
                      y2="104"
                      stroke="#3c2d23"
                      strokeWidth="3"
                    />
                    {/* Animated faint sheen ticking along tape center */}
                    <line
                      x1="125"
                      y1="76"
                      x2="235"
                      y2="76"
                      stroke="rgba(232,221,195,0.18)"
                      strokeWidth="1"
                      strokeDasharray="4 6"
                      style={{
                        strokeDashoffset: isPlaying ? -(progress * 320) : 0,
                      }}
                    />

                    {/* Center ruled meter scale behind glass */}
                    <g opacity="0.7">
                      <line x1="148" y1="55" x2="212" y2="55" stroke="rgba(232,221,195,0.3)" strokeWidth="1" />
                      {[148, 160, 172, 180, 188, 200, 212].map((x, idx) => (
                        <line
                          key={x}
                          x1={x}
                          y1={idx === 3 ? 47 : 51}
                          x2={x}
                          y2={idx === 3 ? 63 : 59}
                          stroke="rgba(232,221,195,0.38)"
                          strokeWidth={idx === 3 ? 1.4 : 0.9}
                        />
                      ))}
                      <text
                        x="180"
                        y="36"
                        textAnchor="middle"
                        fill="rgba(232,221,195,0.52)"
                        fontSize="8.5"
                        fontFamily="IBM Plex Mono, monospace"
                        letterSpacing="1.2"
                      >
                        {isPlaying ? 'PLAY' : isRW ? 'REW' : isFF ? 'FF' : 'NORM'}
                      </text>
                      <text
                        x="180"
                        y="78"
                        textAnchor="middle"
                        fill="rgba(232,221,195,0.45)"
                        fontSize="8"
                        fontFamily="IBM Plex Mono, monospace"
                      >
                        {Math.round(p * 100)}%
                      </text>
                    </g>

                    {/* Left Toothed Spool */}
                    <g
                      style={{ transformOrigin: '88px 55px' }}
                      className={`${spinClass} ${isSpinning ? '' : 'rw-reel-paused'}`}
                    >
                      <circle cx="88" cy="55" r="21" fill="#e8ddc3" stroke="#1b1b18" strokeWidth="1.5" />
                      <circle cx="88" cy="55" r="13" fill="#171815" />
                      {[0, 60, 120, 180, 240, 300].map((deg) => (
                        <rect
                          key={deg}
                          x="85.8"
                          y="40.5"
                          width="4.4"
                          height="7"
                          rx="1"
                          fill="#e8ddc3"
                          transform={`rotate(${deg} 88 55)`}
                        />
                      ))}
                      <circle cx="88" cy="55" r="3.5" fill="rgba(255,255,255,0.18)" />
                    </g>

                    {/* Right Toothed Spool */}
                    <g
                      style={{ transformOrigin: '272px 55px' }}
                      className={`${spinClass} ${isSpinning ? '' : 'rw-reel-paused'}`}
                    >
                      <circle cx="272" cy="55" r="21" fill="#e8ddc3" stroke="#1b1b18" strokeWidth="1.5" />
                      <circle cx="272" cy="55" r="13" fill="#171815" />
                      {[0, 60, 120, 180, 240, 300].map((deg) => (
                        <rect
                          key={deg}
                          x="269.8"
                          y="40.5"
                          width="4.4"
                          height="7"
                          rx="1"
                          fill="#e8ddc3"
                          transform={`rotate(${deg} 272 55)`}
                        />
                      ))}
                      <circle cx="272" cy="55" r="3.5" fill="rgba(255,255,255,0.18)" />
                    </g>
                  </g>
                </svg>

                {/* Diagonal smoked glass reflection */}
                <div
                  className="pointer-events-none absolute inset-0"
                  style={{
                    background:
                      'linear-gradient(125deg, rgba(255,255,255,0.12) 0%, rgba(255,255,255,0.03) 28%, transparent 32%, transparent 66%, rgba(255,255,255,0.06) 100%)',
                  }}
                />
              </div>

              {/* Quiet side labels inside paper card */}
              <span className="hidden sm:inline font-mono text-[8px] opacity-55 absolute left-3 bottom-1.5 tracking-[0.12em]">
                CrO₂
              </span>
              <span className="hidden sm:inline font-mono text-[8px] opacity-55 absolute right-3 bottom-1.5 tracking-[0.12em]">
                {tapeLengthLabel}
              </span>
            </div>
          </div>

          {/* Bottom Trapezoidal Tape Head Bridge */}
          <div
            className="absolute bottom-0 inset-x-[17%] h-[19%] rounded-t-[6px] flex items-center justify-around px-6"
            style={{
              background: 'linear-gradient(180deg, rgba(255,255,255,0.08) 0%, rgba(0,0,0,0.45) 100%)',
              borderTop: '1px solid rgba(255,255,255,0.12)',
              borderLeft: '1px solid rgba(255,255,255,0.06)',
              borderRight: '1px solid rgba(255,255,255,0.06)',
            }}
          >
            <span className="w-2.5 h-2.5 rounded-full bg-black/75 border border-white/15" />
            <span className="w-3 h-2.5 rounded-[2px] bg-black/80 border border-white/15" />
            <span className="w-4 h-3 rounded-[1px] bg-black/85 border border-white/20" />
            <span className="w-3 h-2.5 rounded-[2px] bg-black/80 border border-white/15" />
            <span className="w-2.5 h-2.5 rounded-full bg-black/75 border border-white/15" />
          </div>
        </div>
      </div>
    </div>
  );
}
