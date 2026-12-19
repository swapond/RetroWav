import React from 'react';
import {
  Play,
  Pause,
  Square,
  SkipBack,
  SkipForward,
  Rewind,
  FastForward,
  Repeat,
  Repeat1,
  Shuffle,
  Volume2,
  VolumeX,
  Heart,
  SlidersHorizontal,
} from 'lucide-react';
import { usePlayer } from '../context/PlayerContext';
import { CassetteDeck } from './CassetteDeck';
import { LcdDisplay } from './LcdDisplay';
import { VuMeter } from './VuMeter';
import { RotaryKnob } from './RotaryKnob';
import { RetroEngineStrip } from './RetroEngineStrip';
import { formatTime } from '../utils/format';

export function PlayerView() {
  const {
    tracks,
    queue,
    currentTrack,
    currentTrackIndex,
    status,
    currentTime,
    duration,
    isEjecting,
    lastError,
    preferences,
    dsp,
    activePreset,
    sleepRemainingSec,
    isImporting,
    importProgress,
    togglePlayPause,
    stopPlayback,
    nextTrack,
    prevTrack,
    seekTo,
    startScrubHold,
    stopScrubHold,
    ejectTape,
    setVolume,
    toggleMute,
    cycleRepeat,
    toggleShuffle,
    toggleFavorite,
    playTrack,
    setSection,
    triggerImportDialog,
  } = usePlayer();

  const progress = duration > 0 ? Math.min(1, Math.max(0, currentTime / duration)) : 0;
  const isPlaying = status === 'playing';
  const volumePercent = preferences.muted ? 0 : Math.round(preferences.volume * 100);

  const upNextTracks = queue
    .map((id) => tracks.find((t) => t.id === id))
    .filter((t): t is NonNullable<typeof t> => Boolean(t))
    .slice(0, 6);

  return (
    <div className="max-w-6xl mx-auto px-4 sm:px-6 py-5 sm:py-8 space-y-6">
      {/* Main Vintage Hardware Deck */}
      <section
        aria-label="Cassette player deck"
        className="rw-chassis rounded-[8px] p-4 sm:p-6 lg:p-8"
      >
        {/* Top Deck Faceplate Bar */}
        <div className="flex items-center justify-between gap-4 pb-4 mb-5 border-b border-[var(--rw-border)]">
          <div className="flex items-baseline gap-3 min-w-0">
            <span className="font-display text-lg sm:text-xl font-bold tracking-[0.16em] uppercase text-[var(--rw-ink)] whitespace-nowrap">
              Stereo Cassette Deck
            </span>
            <span className="hidden sm:inline font-mono text-[11px] tracking-[0.08em] text-[var(--rw-ink-dim)] whitespace-nowrap">
              Direct Analog Path
            </span>
          </div>

          <button
            type="button"
            onClick={() => setSection('effects')}
            className="inline-flex items-center gap-1.5 font-mono text-[11px] tracking-[0.08em] uppercase text-[var(--rw-ink-muted)] hover:text-[var(--rw-accent)] transition-colors cursor-pointer whitespace-nowrap"
          >
            <SlidersHorizontal className="w-3.5 h-3.5" />
            {dsp.abMode === 'A'
              ? 'A · Original'
              : dsp.masterEnabled && dsp.retroIntensity > 0
                ? `B · ${activePreset.shortName} ${dsp.retroIntensity}%`
                : 'FX Bypassed'}
          </button>
        </div>

        {/* Inline import / error notices inside deck */}
        {isImporting && (
          <div className="mb-4 px-3.5 py-2 rounded-[3px] border border-[var(--rw-accent)]/40 bg-[var(--rw-well)] font-mono text-xs text-[var(--rw-accent)]">
            {importProgress || 'Decoding local audio files...'}
          </div>
        )}
        {lastError && (
          <div className="mb-4 px-3.5 py-2 rounded-[3px] border border-[var(--rw-danger)]/60 bg-[var(--rw-well)] font-mono text-xs text-[var(--rw-danger)]">
            {lastError}
          </div>
        )}

        {/* Asymmetric 2-column Console Stage on Desktop */}
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 lg:gap-7 items-stretch">
          {/* Dominant Cassette Compartment */}
          <div className="lg:col-span-7 flex flex-col justify-between gap-4">
            <CassetteDeck
              track={currentTrack}
              status={status}
              progress={progress}
              duration={duration}
              isEjecting={isEjecting}
              onEject={ejectTape}
              onTogglePlay={() => void togglePlayPause()}
            />

            {/* Seekable Magnetic Tape Scrubber */}
            <div className="space-y-1.5 px-1">
              <div className="flex items-center justify-between font-mono text-[11px] rw-tabular text-[var(--rw-ink-muted)]">
                <span>{formatTime(currentTime)}</span>
                <span className="tracking-[0.1em] uppercase text-[10px] text-[var(--rw-ink-dim)]">
                  Tape Position
                </span>
                <span>{formatTime(duration)}</span>
              </div>
              <input
                type="range"
                aria-label="Seek track position"
                min={0}
                max={duration > 0 ? duration : 1}
                step={0.1}
                value={Math.min(currentTime, duration > 0 ? duration : 1)}
                disabled={!currentTrack || duration <= 0}
                onChange={(e) => seekTo(Number(e.target.value))}
                className="rw-slider w-full"
                style={{
                  background: `linear-gradient(90deg, var(--rw-accent) 0%, var(--rw-accent) ${progress * 100}%, var(--rw-well) ${progress * 100}%)`,
                }}
              />
            </div>
          </div>

          {/* Right Column: Backlit LCD + Dual Analog VU + Large Rotary Volume Knob */}
          <div className="lg:col-span-5 flex flex-col justify-between gap-4">
            <LcdDisplay
              track={currentTrack}
              trackIndex={currentTrackIndex}
              totalTracks={queue.length}
              status={status}
              currentTime={currentTime}
              duration={duration}
              playbackSpeed={preferences.playbackSpeed}
              dspActive={dsp.masterEnabled && dsp.abMode === 'B' && dsp.retroIntensity > 0}
              sleepRemainingSec={sleepRemainingSec}
            />

            <div className="rw-panel rounded-[5px] p-3">
              <VuMeter compact isPlaying={isPlaying} />
            </div>

            {/* Volume Control Well */}
            <div className="rw-panel rounded-[5px] px-5 py-3.5 flex items-center justify-between gap-4">
              <div className="space-y-2">
                <div className="font-display text-xs tracking-[0.18em] uppercase text-[var(--rw-ink-muted)]">
                  Output Level
                </div>
                <div className="font-mono text-2xl font-semibold rw-tabular text-[var(--rw-ink)] leading-none">
                  {volumePercent}%
                </div>
                <div className="flex items-center gap-2 pt-1">
                  <button
                    type="button"
                    onClick={toggleMute}
                    aria-label={preferences.muted ? 'Unmute audio' : 'Mute audio'}
                    className={`rw-key inline-flex items-center gap-1.5 px-3 py-1.5 rounded-[3px] text-[11px] font-mono uppercase tracking-[0.06em] cursor-pointer ${
                      preferences.muted ? 'rw-key-active text-[var(--rw-danger)]' : ''
                    }`}
                  >
                    {preferences.muted ? (
                      <VolumeX className="w-3.5 h-3.5" />
                    ) : (
                      <Volume2 className="w-3.5 h-3.5" />
                    )}
                    {preferences.muted ? 'Muted' : 'Mute'}
                  </button>
                  {currentTrack && (
                    <button
                      type="button"
                      onClick={() => void toggleFavorite(currentTrack.id)}
                      aria-label={currentTrack.isFavorite ? 'Remove from favorites' : 'Add to favorites'}
                      className={`rw-key inline-flex items-center justify-center w-8 h-8 rounded-[3px] cursor-pointer ${
                        currentTrack.isFavorite ? 'rw-key-active text-[var(--rw-accent)]' : 'text-[var(--rw-ink-muted)]'
                      }`}
                    >
                      <Heart
                        className="w-3.5 h-3.5"
                        fill={currentTrack.isFavorite ? 'currentColor' : 'none'}
                      />
                    </button>
                  )}
                </div>
              </div>

              <RotaryKnob
                label="Volume"
                value={Math.round(preferences.volume * 100)}
                min={0}
                max={100}
                step={1}
                defaultValue={78}
                size="lg"
                unit="%"
                onChange={(val) => setVolume(val / 100)}
              />
            </div>
          </div>
        </div>

        {/* Tactile Piano-Key Transport Deck */}
        <div className="mt-6 pt-5 border-t border-[var(--rw-border)]">
          <div className="flex flex-wrap items-center justify-center gap-2 sm:gap-2.5">
            <button
              type="button"
              onClick={toggleShuffle}
              aria-label={preferences.shuffle ? 'Disable shuffle' : 'Enable shuffle'}
              aria-pressed={preferences.shuffle}
              className={`rw-key min-h-[44px] px-3 rounded-[3px] inline-flex flex-col items-center justify-center gap-1 cursor-pointer ${
                preferences.shuffle ? 'rw-key-active text-[var(--rw-accent)]' : 'text-[var(--rw-ink-muted)]'
              }`}
              title="Shuffle"
            >
              <Shuffle className="w-4 h-4" />
              <span className="font-mono text-[9px] tracking-[0.08em] uppercase leading-none">
                Shuf
              </span>
            </button>

            <button
              type="button"
              onClick={() => void prevTrack()}
              aria-label="Previous track"
              className="rw-key min-h-[44px] w-12 sm:w-14 rounded-[3px] inline-flex flex-col items-center justify-center gap-1 cursor-pointer"
              title="Previous (P)"
            >
              <SkipBack className="w-4 h-4" />
              <span className="font-mono text-[9px] tracking-[0.08em] uppercase leading-none text-[var(--rw-ink-muted)]">
                Prev
              </span>
            </button>

            <button
              type="button"
              onPointerDown={() => startScrubHold('rw')}
              onPointerUp={stopScrubHold}
              onPointerLeave={stopScrubHold}
              onPointerCancel={stopScrubHold}
              aria-label="Rewind"
              className={`rw-key min-h-[44px] w-12 sm:w-14 rounded-[3px] inline-flex flex-col items-center justify-center gap-1 cursor-pointer select-none ${
                status === 'rewinding' ? 'rw-key-active text-[var(--rw-accent)]' : ''
              }`}
              title="Rewind (hold to scrub)"
            >
              <Rewind className="w-4 h-4" />
              <span className="font-mono text-[9px] tracking-[0.08em] uppercase leading-none text-[var(--rw-ink-muted)]">
                Rew
              </span>
            </button>

            <button
              type="button"
              onClick={() => void togglePlayPause()}
              aria-label={isPlaying ? 'Pause playback' : 'Start playback'}
              className={`rw-key rw-key-accent min-h-[50px] px-7 sm:px-9 rounded-[4px] inline-flex items-center justify-center gap-2 cursor-pointer ${
                isPlaying ? 'rw-key-active' : ''
              }`}
              title="Play / Pause (Space)"
            >
              {isPlaying ? (
                <Pause className="w-5 h-5" fill="currentColor" />
              ) : (
                <Play className="w-5 h-5" fill="currentColor" />
              )}
              <span className="font-display text-base font-bold tracking-[0.14em] uppercase">
                {isPlaying ? 'Pause' : 'Play'}
              </span>
            </button>

            <button
              type="button"
              onClick={stopPlayback}
              aria-label="Stop playback"
              className="rw-key min-h-[44px] w-12 sm:w-14 rounded-[3px] inline-flex flex-col items-center justify-center gap-1 cursor-pointer"
              title="Stop"
            >
              <Square className="w-4 h-4" fill="currentColor" />
              <span className="font-mono text-[9px] tracking-[0.08em] uppercase leading-none text-[var(--rw-ink-muted)]">
                Stop
              </span>
            </button>

            <button
              type="button"
              onPointerDown={() => startScrubHold('ff')}
              onPointerUp={stopScrubHold}
              onPointerLeave={stopScrubHold}
              onPointerCancel={stopScrubHold}
              aria-label="Fast forward"
              className={`rw-key min-h-[44px] w-12 sm:w-14 rounded-[3px] inline-flex flex-col items-center justify-center gap-1 cursor-pointer select-none ${
                status === 'fastforwarding' ? 'rw-key-active text-[var(--rw-accent)]' : ''
              }`}
              title="Fast forward (hold to scrub)"
            >
              <FastForward className="w-4 h-4" />
              <span className="font-mono text-[9px] tracking-[0.08em] uppercase leading-none text-[var(--rw-ink-muted)]">
                FF
              </span>
            </button>

            <button
              type="button"
              onClick={() => void nextTrack(false)}
              aria-label="Next track"
              className="rw-key min-h-[44px] w-12 sm:w-14 rounded-[3px] inline-flex flex-col items-center justify-center gap-1 cursor-pointer"
              title="Next (N)"
            >
              <SkipForward className="w-4 h-4" />
              <span className="font-mono text-[9px] tracking-[0.08em] uppercase leading-none text-[var(--rw-ink-muted)]">
                Next
              </span>
            </button>

            <button
              type="button"
              onClick={cycleRepeat}
              aria-label={`Repeat mode: ${preferences.repeat}`}
              className={`rw-key min-h-[44px] px-3 rounded-[3px] inline-flex flex-col items-center justify-center gap-1 cursor-pointer ${
                preferences.repeat !== 'off'
                  ? 'rw-key-active text-[var(--rw-accent)]'
                  : 'text-[var(--rw-ink-muted)]'
              }`}
              title={`Repeat: ${preferences.repeat}`}
            >
              {preferences.repeat === 'one' ? (
                <Repeat1 className="w-4 h-4" />
              ) : (
                <Repeat className="w-4 h-4" />
              )}
              <span className="font-mono text-[9px] tracking-[0.08em] uppercase leading-none">
                {preferences.repeat === 'one' ? 'Rep 1' : preferences.repeat === 'all' ? 'Rep All' : 'Rep'}
              </span>
            </button>
          </div>
        </div>

        {/* Dedicated Retro Transformation Engine Strip (Presets + Intensity + A/B) */}
        <div className="mt-6">
          <RetroEngineStrip compact onOpenStudio={() => setSection('effects')} />
        </div>
      </section>

      {/* Active Queue Strip */}
      <section aria-label="Playback queue" className="space-y-3">
        <div className="flex items-center justify-between gap-4 px-1">
          <h2 className="font-display text-lg font-semibold tracking-[0.12em] uppercase text-[var(--rw-ink)]">
            Loaded Tape Queue
          </h2>
          <div className="flex items-center gap-4 text-xs text-[var(--rw-ink-muted)]">
            <span className="font-mono rw-tabular">{queue.length} tracks</span>
            <button
              type="button"
              onClick={() => setSection('library')}
              className="hover:text-[var(--rw-accent)] transition-colors cursor-pointer whitespace-nowrap"
            >
              Open Library
            </button>
          </div>
        </div>

        {upNextTracks.length === 0 ? (
          <div className="rw-panel rounded-[5px] p-8 text-center">
            <p className="text-sm text-[var(--rw-ink-muted)]">
              No tracks in your cassette queue yet.
            </p>
            <button
              type="button"
              onClick={triggerImportDialog}
              className="rw-key rw-key-accent mt-4 px-4 py-2 rounded-[3px] text-xs font-semibold uppercase tracking-[0.08em] cursor-pointer"
            >
              Import Audio Files
            </button>
          </div>
        ) : (
          <div className="border-t border-[var(--rw-border)] divide-y divide-[var(--rw-border)]">
            {upNextTracks.map((track, idx) => {
              const active = currentTrack?.id === track.id;
              return (
                <button
                  key={track.id}
                  type="button"
                  onClick={() => void playTrack(track.id)}
                  className={`w-full flex items-center justify-between gap-4 px-3 py-3 text-left transition-colors cursor-pointer hover:bg-[var(--rw-chassis-elevated)]/60 ${
                    active ? 'bg-[var(--rw-chassis-elevated)]/85' : ''
                  }`}
                >
                  <div className="flex items-center gap-3.5 min-w-0">
                    <span
                      className={`font-mono text-xs rw-tabular w-6 shrink-0 ${
                        active ? 'text-[var(--rw-accent)] font-semibold' : 'text-[var(--rw-ink-dim)]'
                      }`}
                    >
                      {String(idx + 1).padStart(2, '0')}
                    </span>
                    <div className="min-w-0">
                      <p
                        className={`text-sm font-medium truncate ${
                          active ? 'text-[var(--rw-accent)]' : 'text-[var(--rw-ink)]'
                        }`}
                      >
                        {track.title}
                      </p>
                      <p className="text-xs text-[var(--rw-ink-muted)] truncate">
                        {track.artist}
                        <span aria-hidden="true"> · </span>
                        {track.format}
                        {track.isDemo ? ' · Built-in Demo' : ''}
                      </p>
                    </div>
                  </div>
                  <span className="font-mono text-xs rw-tabular text-[var(--rw-ink-muted)] shrink-0">
                    {formatTime(track.duration)}
                  </span>
                </button>
              );
            })}
          </div>
        )}
      </section>
    </div>
  );
}
