import React, { useEffect, useRef, useState } from 'react';
import { Maximize2, Minimize2, Play, Pause } from 'lucide-react';
import { audioEngine } from '../audio/audioEngine';
import { usePlayer } from '../context/PlayerContext';
import { VisualizerMode } from '../types/audio';
import { VuMeter } from './VuMeter';
import { formatTime } from '../utils/format';

const MODES: Array<{ id: VisualizerMode; label: string }> = [
  { id: 'vu', label: 'Analog VU' },
  { id: 'spectrum', label: 'Spectrum' },
  { id: 'waveform', label: 'Waveform' },
  { id: 'led', label: 'Retro LED' },
];

export function VisualizerView() {
  const {
    currentTrack,
    status,
    currentTime,
    duration,
    preferences,
    setVisualizerMode,
    togglePlayPause,
  } = usePlayer();

  const containerRef = useRef<HTMLDivElement | null>(null);
  const canvasRef = useRef<HTMLCanvasElement | null>(null);
  const [isFullscreen, setIsFullscreen] = useState(false);

  const isPlaying = status === 'playing';
  const mode = preferences.visualizerMode;

  useEffect(() => {
    const onFsChange = () => {
      setIsFullscreen(Boolean(document.fullscreenElement));
    };
    document.addEventListener('fullscreenchange', onFsChange);
    return () => document.removeEventListener('fullscreenchange', onFsChange);
  }, []);

  const toggleFullscreen = async () => {
    const el = containerRef.current;
    if (!el) return;
    try {
      if (!document.fullscreenElement) {
        if (el.requestFullscreen) {
          await el.requestFullscreen();
        } else {
          setIsFullscreen(true);
        }
      } else {
        await document.exitFullscreen();
      }
    } catch {
      setIsFullscreen((prev) => !prev);
    }
  };

  // High-DPI live canvas renderer for Spectrum, Waveform, and Retro LED modes
  useEffect(() => {
    if (mode === 'vu') return;
    const canvas = canvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;

    let rafId = 0;
    const barCount = mode === 'led' ? 24 : 48;
    const peaks = new Float32Array(barCount);
    const smoothed = new Float32Array(barCount);

    const resize = () => {
      const rect = canvas.getBoundingClientRect();
      const dpr = Math.min(window.devicePixelRatio || 1, 2);
      canvas.width = Math.max(1, Math.floor(rect.width * dpr));
      canvas.height = Math.max(1, Math.floor(rect.height * dpr));
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    };

    resize();
    const ro = new ResizeObserver(resize);
    ro.observe(canvas);

    const draw = () => {
      if (document.hidden) {
        rafId = requestAnimationFrame(draw);
        return;
      }

      const styles = getComputedStyle(document.documentElement);
      const accent = styles.getPropertyValue('--rw-accent').trim() || '#ff9d38';
      const lcdInk = styles.getPropertyValue('--rw-lcd-ink').trim() || '#a5b98d';
      const ledLow = styles.getPropertyValue('--rw-led-low').trim() || '#6ea85d';
      const ledMid = styles.getPropertyValue('--rw-led-mid').trim() || '#e6a937';
      const ledHigh = styles.getPropertyValue('--rw-led-high').trim() || '#e2533d';
      const ledOff = styles.getPropertyValue('--rw-led-off').trim() || '#2a2b27';

      const width = canvas.clientWidth;
      const height = canvas.clientHeight;
      ctx.clearRect(0, 0, width, height);

      // Subtle CRT grid lines
      ctx.strokeStyle = 'rgba(255,255,255,0.05)';
      ctx.lineWidth = 1;
      for (let i = 1; i < 4; i++) {
        const y = (height / 4) * i;
        ctx.beginPath();
        ctx.moveTo(0, y);
        ctx.lineTo(width, y);
        ctx.stroke();
      }

      const frame = audioEngine.readAnalyserFrame();

      if (mode === 'waveform') {
        const data = frame?.timeData;
        const midY = height / 2;
        ctx.strokeStyle = 'rgba(255,255,255,0.12)';
        ctx.beginPath();
        ctx.moveTo(0, midY);
        ctx.lineTo(width, midY);
        ctx.stroke();

        ctx.strokeStyle = accent;
        ctx.lineWidth = 2.4;
        ctx.lineJoin = 'round';
        ctx.beginPath();

        if (data && isPlaying) {
          const slice = width / (data.length - 1);
          for (let i = 0; i < data.length; i++) {
            const v = (data[i] - 128) / 128;
            const y = midY + v * (height * 0.44);
            if (i === 0) ctx.moveTo(0, y);
            else ctx.lineTo(i * slice, y);
          }
        } else {
          ctx.moveTo(0, midY);
          ctx.lineTo(width, midY);
        }
        ctx.stroke();

        // Faint phosphor halo
        ctx.strokeStyle = accent;
        ctx.globalAlpha = 0.2;
        ctx.lineWidth = 7;
        ctx.stroke();
        ctx.globalAlpha = 1;
      } else if (mode === 'spectrum') {
        const freq = frame?.frequencyData;
        const padX = 10;
        const padY = 16;
        const usableW = width - padX * 2;
        const usableH = height - padY * 2;
        const gap = 4;
        const barW = Math.max(2, (usableW - gap * (barCount - 1)) / barCount);

        for (let i = 0; i < barCount; i++) {
          let target = 0;
          if (freq && isPlaying) {
            // Logarithmic-ish grouping so bass/mid/treble balance looks musical
            const start = Math.floor(Math.pow(i / barCount, 1.55) * (freq.length * 0.85));
            const end = Math.max(start + 1, Math.floor(Math.pow((i + 1) / barCount, 1.55) * (freq.length * 0.85)));
            let sum = 0;
            for (let k = start; k < end; k++) sum += freq[k];
            target = sum / (end - start) / 255;
          }

          smoothed[i] += (target - smoothed[i]) * (target > smoothed[i] ? 0.45 : 0.16);
          if (smoothed[i] >= peaks[i]) peaks[i] = smoothed[i];
          else peaks[i] = Math.max(0, peaks[i] - 0.012);

          const h = Math.max(2, smoothed[i] * usableH);
          const x = padX + i * (barW + gap);
          const y = height - padY - h;

          const grad = ctx.createLinearGradient(0, height - padY, 0, padY);
          grad.addColorStop(0, ledLow);
          grad.addColorStop(0.62, accent);
          grad.addColorStop(1, ledHigh);
          ctx.fillStyle = grad;
          ctx.fillRect(x, y, barW, h);

          // Peak hold cap
          const py = height - padY - Math.max(3, peaks[i] * usableH);
          ctx.fillStyle = '#f5eedd';
          ctx.fillRect(x, py - 2, barW, 2.5);
        }
      } else if (mode === 'led') {
        const freq = frame?.frequencyData;
        const rows = 14;
        const padX = 12;
        const padY = 14;
        const gapX = 6;
        const gapY = 4;
        const colW = Math.max(4, (width - padX * 2 - gapX * (barCount - 1)) / barCount);
        const segH = Math.max(4, (height - padY * 2 - gapY * (rows - 1)) / rows);

        for (let i = 0; i < barCount; i++) {
          let target = 0;
          if (freq && isPlaying) {
            const start = Math.floor(Math.pow(i / barCount, 1.45) * (freq.length * 0.85));
            const end = Math.max(start + 1, Math.floor(Math.pow((i + 1) / barCount, 1.45) * (freq.length * 0.85)));
            let sum = 0;
            for (let k = start; k < end; k++) sum += freq[k];
            target = sum / (end - start) / 255;
          }

          smoothed[i] += (target - smoothed[i]) * (target > smoothed[i] ? 0.5 : 0.18);
          if (smoothed[i] >= peaks[i]) peaks[i] = smoothed[i];
          else peaks[i] = Math.max(0, peaks[i] - 0.014);

          const litRows = Math.round(smoothed[i] * rows);
          const peakRow = Math.min(rows - 1, Math.floor(peaks[i] * rows));
          const x = padX + i * (colW + gapX);

          for (let r = 0; r < rows; r++) {
            const y = height - padY - (r + 1) * segH - r * gapY;
            const lit = r < litRows || (r === peakRow && peaks[i] > 0.05);
            if (!lit) {
              ctx.fillStyle = ledOff;
            } else if (r >= rows - 2) {
              ctx.fillStyle = ledHigh;
            } else if (r >= rows - 5) {
              ctx.fillStyle = ledMid;
            } else {
              ctx.fillStyle = ledLow;
            }
            ctx.fillRect(x, y, colW, segH);
          }
        }
      }

      // Silence unused variable warning nicely via subtle baseline marker
      void lcdInk;

      rafId = requestAnimationFrame(draw);
    };

    rafId = requestAnimationFrame(draw);
    return () => {
      cancelAnimationFrame(rafId);
      ro.disconnect();
    };
  }, [mode, isPlaying]);

  return (
    <div className="max-w-6xl mx-auto px-4 sm:px-6 py-5 sm:py-8">
      <div
        ref={containerRef}
        className={`rw-chassis flex flex-col justify-between gap-6 ${
          isFullscreen
            ? 'fixed inset-0 z-50 rounded-none p-6 sm:p-10'
            : 'rounded-[8px] p-4 sm:p-6 lg:p-8 min-h-[520px]'
        }`}
      >
        {/* Top Controls Row */}
        <div className="flex flex-wrap items-center justify-between gap-4 pb-4 border-b border-[var(--rw-border)]">
          <div className="min-w-0">
            <h1 className="font-display text-2xl sm:text-3xl font-bold tracking-[0.1em] uppercase text-[var(--rw-ink)] leading-none">
              Audio Visualizer
            </h1>
            <p className="mt-1 text-xs text-[var(--rw-ink-muted)] truncate">
              {currentTrack
                ? `${currentTrack.title} · ${currentTrack.artist}`
                : 'Load a track to watch real-time frequency response'}
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            {/* Mode Segmented Selector */}
            <div className="inline-flex items-center p-1 rounded-[4px] bg-[var(--rw-well)] border border-[var(--rw-border)]">
              {MODES.map((m) => (
                <button
                  key={m.id}
                  type="button"
                  onClick={() => setVisualizerMode(m.id)}
                  className={`px-3 py-1.5 rounded-[2px] text-xs font-medium whitespace-nowrap cursor-pointer transition-colors ${
                    mode === m.id
                      ? 'bg-[var(--rw-accent)] text-[var(--rw-accent-ink)]'
                      : 'text-[var(--rw-ink-muted)] hover:text-[var(--rw-ink)]'
                  }`}
                >
                  {m.label}
                </button>
              ))}
            </div>

            <button
              type="button"
              onClick={() => void toggleFullscreen()}
              aria-label={isFullscreen ? 'Exit fullscreen' : 'Enter fullscreen'}
              className="rw-key inline-flex items-center gap-1.5 px-3 py-2 rounded-[3px] text-xs cursor-pointer whitespace-nowrap"
            >
              {isFullscreen ? (
                <Minimize2 className="w-3.5 h-3.5" />
              ) : (
                <Maximize2 className="w-3.5 h-3.5" />
              )}
              {isFullscreen ? 'Exit' : 'Fullscreen'}
            </button>
          </div>
        </div>

        {/* Main Display Stage */}
        <div
          className="flex-1 flex flex-col justify-center rounded-[5px] border border-black/65 p-4 sm:p-6 overflow-hidden min-h-[320px]"
          style={{
            background: 'linear-gradient(180deg, #0d0e0c 0%, #151713 100%)',
            boxShadow: 'inset 0 6px 20px rgba(0,0,0,0.68)',
          }}
        >
          {mode === 'vu' ? (
            <div className="max-w-4xl mx-auto w-full">
              <VuMeter isPlaying={isPlaying} />
            </div>
          ) : (
            <canvas
              ref={canvasRef}
              className="w-full h-[280px] sm:h-[360px] block"
              aria-label={`${mode} live audio visualization`}
            />
          )}
        </div>

        {/* Bottom Transport Bar */}
        <div className="flex flex-wrap items-center justify-between gap-4 pt-2 border-t border-[var(--rw-border)]">
          <button
            type="button"
            onClick={() => void togglePlayPause()}
            className="rw-key rw-key-accent inline-flex items-center gap-2 px-5 py-2 rounded-[3px] text-xs font-semibold uppercase tracking-[0.1em] cursor-pointer"
          >
            {isPlaying ? (
              <Pause className="w-4 h-4" fill="currentColor" />
            ) : (
              <Play className="w-4 h-4" fill="currentColor" />
            )}
            {isPlaying ? 'Pause' : 'Play'}
          </button>

          <div className="font-mono text-xs rw-tabular text-[var(--rw-ink-muted)]">
            {formatTime(currentTime)} / {formatTime(duration)}
          </div>
        </div>
      </div>
    </div>
  );
}
