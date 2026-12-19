import React from 'react';
import { PlaybackStatus, TrackRecord } from '../types/audio';
import { formatTime } from '../utils/format';

interface LcdDisplayProps {
  track: TrackRecord | null;
  trackIndex: number;
  totalTracks: number;
  status: PlaybackStatus;
  currentTime: number;
  duration: number;
  playbackSpeed: number;
  dspActive: boolean;
  sleepRemainingSec: number | null;
}

const STATUS_LABELS: Record<PlaybackStatus, string> = {
  playing: 'PLAYING',
  paused: 'PAUSED',
  stopped: 'STOPPED',
  loading: 'LOADING',
  rewinding: 'REWIND',
  fastforwarding: 'FAST FWD',
  error: 'READ ERR',
};

export function LcdDisplay({
  track,
  trackIndex,
  totalTracks,
  status,
  currentTime,
  duration,
  playbackSpeed,
  dspActive,
  sleepRemainingSec,
}: LcdDisplayProps) {
  const remaining = Math.max(0, duration - currentTime);
  const trkLabel =
    trackIndex >= 0 && totalTracks > 0
      ? `${String(trackIndex + 1).padStart(2, '0')}/${String(totalTracks).padStart(2, '0')}`
      : '--/--';

  const qualityParts: string[] = [];
  if (track) {
    qualityParts.push(track.format);
    if (track.sampleRate) {
      qualityParts.push(`${(track.sampleRate / 1000).toFixed(1)} kHz`);
    }
    if (track.bitrateKbps) {
      qualityParts.push(`${track.bitrateKbps} kbps`);
    }
  }

  return (
    <div className="rw-lcd rounded-[4px] p-4 sm:p-5 overflow-hidden">
      {/* Top readout line */}
      <div className="flex items-center justify-between gap-2 text-[11px] font-medium tracking-[0.08em] text-[var(--rw-lcd-muted)]">
        <div className="flex items-center gap-2 min-w-0">
          <span className="font-semibold text-[var(--rw-lcd-ink)] whitespace-nowrap">
            {STATUS_LABELS[status]}
          </span>
          <span aria-hidden="true">·</span>
          <span className="rw-tabular whitespace-nowrap">TRK {trkLabel}</span>
          {playbackSpeed !== 1 && (
            <>
              <span aria-hidden="true">·</span>
              <span className="rw-tabular whitespace-nowrap">{playbackSpeed.toFixed(2)}×</span>
            </>
          )}
        </div>
        <div className="flex items-center gap-2 shrink-0 whitespace-nowrap">
          {sleepRemainingSec !== null && (
            <span className="rw-tabular text-[var(--rw-lcd-ink)]">
              SLP {formatTime(sleepRemainingSec)}
            </span>
          )}
          <span>{dspActive ? 'FX ON' : 'BYPASS'}</span>
        </div>
      </div>

      {/* Main track metadata */}
      <div className="mt-3 min-w-0">
        <h1 className="text-lg sm:text-xl font-semibold tracking-tight leading-snug text-[var(--rw-lcd-ink)] truncate">
          {track ? track.title : 'Insert Tape or Import Audio'}
        </h1>
        <p className="mt-0.5 text-xs sm:text-sm text-[var(--rw-lcd-muted)] truncate">
          {track ? `${track.artist}${track.album ? ` · ${track.album}` : ''}` : 'Drag & drop MP3, WAV, FLAC, M4A, OGG'}
        </p>
      </div>

      {/* Time counter row */}
      <div className="mt-4 pt-3 border-t border-[var(--rw-lcd-ink)]/18 flex flex-wrap items-end justify-between gap-x-4 gap-y-2">
        <div className="flex items-baseline gap-4">
          <div>
            <div className="text-[10px] tracking-[0.12em] uppercase text-[var(--rw-lcd-muted)]">
              Elapsed
            </div>
            <div className="text-2xl sm:text-[26px] font-semibold leading-none rw-tabular text-[var(--rw-lcd-ink)]">
              {formatTime(currentTime)}
            </div>
          </div>
          <div>
            <div className="text-[10px] tracking-[0.12em] uppercase text-[var(--rw-lcd-muted)]">
              Remain
            </div>
            <div className="text-sm sm:text-base font-medium leading-none rw-tabular text-[var(--rw-lcd-muted)]">
              -{formatTime(remaining)}
            </div>
          </div>
          <div>
            <div className="text-[10px] tracking-[0.12em] uppercase text-[var(--rw-lcd-muted)]">
              Total
            </div>
            <div className="text-sm sm:text-base font-medium leading-none rw-tabular text-[var(--rw-lcd-muted)]">
              {formatTime(duration)}
            </div>
          </div>
        </div>

        <div className="text-[10px] sm:text-[11px] font-medium tracking-[0.06em] text-[var(--rw-lcd-muted)] rw-tabular">
          {qualityParts.length > 0 ? qualityParts.join(' · ') : 'STEREO · ANALOG BUS'}
        </div>
      </div>
    </div>
  );
}
