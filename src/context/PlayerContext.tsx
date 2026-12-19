import React, { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react';
import { audioEngine } from '../audio/audioEngine';
import { generateDemoTape } from '../audio/demoTapeGenerator';
import { mechanicalSfx } from '../audio/mechanicalSfx';
import { extractAudioMetadata } from '../audio/metadataParser';
import {
  deletePlaylist as idbDeletePlaylist,
  deleteTrackWithBlob,
  getAllPlaylists,
  getAllTracks,
  getStorageEstimate,
  getTrackBlob,
  loadCustomPresets,
  loadDspSettings,
  loadPreferences,
  markDemoSeeded,
  saveCustomPresets,
  saveDspSettings,
  savePlaylist as idbSavePlaylist,
  savePreferences,
  saveTrackWithBlob,
  StorageQuotaError,
  updateTrackRecord,
  wasDemoSeeded,
} from '../audio/storage';
import {
  AbMode,
  AppSection,
  DEFAULT_DSP_SETTINGS,
  DEFAULT_PREFERENCES,
  DspSettings,
  HardwareTheme,
  PlaybackStatus,
  PlayerPreferences,
  PlaylistRecord,
  RETRO_PRESETS,
  RepeatMode,
  RetroParams,
  RetroPreset,
  ToastNotice,
  TrackRecord,
  VisualizerMode,
  resolveEffectiveRetroParams,
} from '../types/audio';
import { clamp, generateId, isSupportedAudioFile } from '../utils/format';

interface PlayerContextValue {
  // Navigation
  section: AppSection;
  setSection: (section: AppSection) => void;

  // Library
  tracks: TrackRecord[];
  playlists: PlaylistRecord[];
  isLibraryLoading: boolean;
  isImporting: boolean;
  importProgress: string;
  storageInfo: { usage: number; quota: number } | null;

  // Playback state
  queue: string[];
  currentTrack: TrackRecord | null;
  currentTrackIndex: number;
  status: PlaybackStatus;
  currentTime: number;
  duration: number;
  isEjecting: boolean;
  lastError: string | null;

  // Settings & Retro DSP
  preferences: PlayerPreferences;
  dsp: DspSettings;
  allPresets: RetroPreset[];
  customPresets: RetroPreset[];
  activePreset: RetroPreset;
  effectiveParams: RetroParams;
  sleepRemainingSec: number | null;

  // Notices
  notices: ToastNotice[];
  dismissNotice: (id: string) => void;

  // File import
  triggerImportDialog: () => void;
  importFiles: (files: FileList | File[]) => Promise<void>;

  // Transport actions
  playTrack: (trackId: string, customQueue?: string[], startPos?: number) => Promise<void>;
  togglePlayPause: () => Promise<void>;
  stopPlayback: () => void;
  nextTrack: (fromAuto?: boolean) => Promise<void>;
  prevTrack: () => Promise<void>;
  seekTo: (seconds: number) => void;
  seekBy: (deltaSeconds: number) => void;
  startScrubHold: (direction: 'rw' | 'ff') => void;
  stopScrubHold: () => void;
  ejectTape: () => void;

  // Volume & modes
  setVolume: (volume: number) => void;
  toggleMute: () => void;
  cycleRepeat: () => void;
  toggleShuffle: () => void;

  // Library & playlist mutations
  toggleFavorite: (trackId: string) => Promise<void>;
  removeTrack: (trackId: string) => Promise<void>;
  createPlaylist: (name: string) => Promise<PlaylistRecord | null>;
  renamePlaylist: (playlistId: string, name: string) => Promise<void>;
  deletePlaylist: (playlistId: string) => Promise<void>;
  addTrackToPlaylist: (playlistId: string, trackId: string) => Promise<void>;
  removeTrackFromPlaylist: (playlistId: string, trackId: string) => Promise<void>;
  playQueueFromList: (trackIds: string[], startTrackId: string) => Promise<void>;

  // Retro Transformation DSP actions
  updateDsp: (updater: (prev: DspSettings) => DspSettings) => void;
  updateRetroParam: <K extends keyof RetroParams>(key: K, value: RetroParams[K]) => void;
  selectRetroPreset: (presetId: string) => void;
  setRetroIntensity: (intensity: number) => void;
  setAbMode: (mode: AbMode) => void;
  toggleAbMode: () => void;
  resetActivePreset: () => void;
  saveCustomPreset: (name: string) => void;
  deleteCustomPreset: (presetId: string) => void;

  // Preferences & utilities
  setTheme: (theme: HardwareTheme) => void;
  updatePreferences: (patch: Partial<PlayerPreferences>) => void;
  setSleepTimer: (minutes: number | null) => void;
  setVisualizerMode: (mode: VisualizerMode) => void;
  reloadDemoTape: () => Promise<void>;
  restoreDefaultSettings: () => void;
}

const PlayerContext = createContext<PlayerContextValue | null>(null);

export function PlayerProvider({ children }: { children: React.ReactNode }) {
  const [section, setSection] = useState<AppSection>(() => {
    if (typeof window === 'undefined') return 'player';
    const param = new URLSearchParams(window.location.search).get('view');
    const valid: AppSection[] = ['player', 'library', 'effects', 'visualizer', 'settings'];
    return param && valid.includes(param as AppSection) ? (param as AppSection) : 'player';
  });
  const [tracks, setTracks] = useState<TrackRecord[]>([]);
  const [playlists, setPlaylists] = useState<PlaylistRecord[]>([]);
  const [isLibraryLoading, setIsLibraryLoading] = useState(true);
  const [isImporting, setIsImporting] = useState(false);
  const [importProgress, setImportProgress] = useState('');
  const [storageInfo, setStorageInfo] = useState<{ usage: number; quota: number } | null>(null);

  const [queue, setQueue] = useState<string[]>([]);
  const [currentTrackId, setCurrentTrackId] = useState<string | null>(null);
  const [status, setStatus] = useState<PlaybackStatus>('stopped');
  const [currentTime, setCurrentTime] = useState(0);
  const [duration, setDuration] = useState(0);
  const [isEjecting, setIsEjecting] = useState(false);
  const [lastError, setLastError] = useState<string | null>(null);

  const [preferences, setPreferences] = useState<PlayerPreferences>(() => loadPreferences());
  const [dsp, setDsp] = useState<DspSettings>(() => loadDspSettings());
  const [customPresets, setCustomPresets] = useState<RetroPreset[]>(() => loadCustomPresets());
  const [sleepTarget, setSleepTarget] = useState<number | null>(null);
  const [sleepRemainingSec, setSleepRemainingSec] = useState<number | null>(null);
  const [notices, setNotices] = useState<ToastNotice[]>([]);

  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const scrubTimerRef = useRef<number | null>(null);
  const lastSavedPosRef = useRef(0);
  const preloadedNextIdRef = useRef<string | null>(null);

  const tracksRef = useRef(tracks);
  const queueRef = useRef(queue);
  const currentTrackIdRef = useRef(currentTrackId);
  const prefsRef = useRef(preferences);
  const statusRef = useRef(status);

  tracksRef.current = tracks;
  queueRef.current = queue;
  currentTrackIdRef.current = currentTrackId;
  prefsRef.current = preferences;
  statusRef.current = status;

  const allPresets = useMemo(
    () => [...RETRO_PRESETS, ...customPresets],
    [customPresets],
  );

  const activePreset = useMemo(
    () =>
      allPresets.find((p) => p.id === dsp.activePresetId) ||
      RETRO_PRESETS.find((p) => p.id === 'cassette_1980') ||
      RETRO_PRESETS[0],
    [allPresets, dsp.activePresetId],
  );

  const effectiveParams = useMemo(
    () =>
      resolveEffectiveRetroParams(
        dsp.params,
        dsp.retroIntensity,
        activePreset.makeupDb,
      ).params,
    [dsp.params, dsp.retroIntensity, activePreset.makeupDb],
  );

  const pushNotice = useCallback((tone: ToastNotice['tone'], message: string) => {
    const id = generateId('notice');
    setNotices((prev) => [...prev.slice(-3), { id, tone, message }]);
    window.setTimeout(() => {
      setNotices((prev) => prev.filter((n) => n.id !== id));
    }, 4500);
  }, []);

  const dismissNotice = useCallback((id: string) => {
    setNotices((prev) => prev.filter((n) => n.id !== id));
  }, []);

  const refreshStorageEstimate = useCallback(async () => {
    const est = await getStorageEstimate();
    if (est) setStorageInfo(est);
  }, []);

  useEffect(() => {
    document.documentElement.setAttribute('data-theme', preferences.theme);
    savePreferences(preferences);
  }, [preferences]);

  useEffect(() => {
    mechanicalSfx.setEnabled(preferences.mechanicalSfx);
  }, [preferences.mechanicalSfx]);

  useEffect(() => {
    audioEngine.setVolume(preferences.volume);
    audioEngine.setMuted(preferences.muted);
    audioEngine.setPlaybackSpeed(preferences.playbackSpeed);
    audioEngine.setCrossfadeSeconds(preferences.crossfadeSeconds);
  }, [preferences.volume, preferences.muted, preferences.playbackSpeed, preferences.crossfadeSeconds]);

  useEffect(() => {
    audioEngine.setDsp(dsp);
    saveDspSettings(dsp);
  }, [dsp]);

  useEffect(() => {
    saveCustomPresets(customPresets);
  }, [customPresets]);

  const currentTrack = useMemo(
    () => tracks.find((t) => t.id === currentTrackId) || null,
    [tracks, currentTrackId],
  );

  const currentTrackIndex = useMemo(
    () => (currentTrackId ? queue.indexOf(currentTrackId) : -1),
    [queue, currentTrackId],
  );

  const pickNextTrackId = useCallback((fromAuto: boolean): string | null => {
    const q = queueRef.current;
    const cur = currentTrackIdRef.current;
    const prefs = prefsRef.current;
    if (q.length === 0) return null;
    if (fromAuto && prefs.repeat === 'one' && cur) return cur;
    if (prefs.shuffle && q.length > 1) {
      const candidates = q.filter((id) => id !== cur);
      return candidates[Math.floor(Math.random() * candidates.length)] || q[0];
    }
    const idx = cur ? q.indexOf(cur) : -1;
    if (idx >= 0 && idx < q.length - 1) return q[idx + 1];
    if (prefs.repeat === 'all' || !fromAuto) return q[0];
    return null;
  }, []);

  const pickPrevTrackId = useCallback((): string | null => {
    const q = queueRef.current;
    const cur = currentTrackIdRef.current;
    if (q.length === 0) return null;
    if (prefsRef.current.shuffle && q.length > 1) {
      const candidates = q.filter((id) => id !== cur);
      return candidates[Math.floor(Math.random() * candidates.length)] || q[0];
    }
    const idx = cur ? q.indexOf(cur) : -1;
    if (idx > 0) return q[idx - 1];
    return q[q.length - 1];
  }, []);

  const loadAndOptionallyPlay = useCallback(
    async (trackId: string, options?: { autoPlay?: boolean; startPos?: number; crossfade?: boolean }) => {
      const track = tracksRef.current.find((t) => t.id === trackId);
      if (!track) return;
      setLastError(null);
      setStatus('loading');

      try {
        const blob = await getTrackBlob(track.id);
        if (!blob) throw new Error('Audio file is missing from local storage.');

        if (currentTrackIdRef.current && currentTrackIdRef.current !== track.id && !options?.crossfade) {
          setIsEjecting(true);
          window.setTimeout(() => setIsEjecting(false), 320);
        }

        setCurrentTrackId(track.id);
        setDuration(track.duration);
        setCurrentTime(options?.startPos || 0);
        preloadedNextIdRef.current = null;

        if (options?.crossfade && prefsRef.current.crossfadeSeconds > 0) {
          await audioEngine.crossfadeToTrack(track, blob, prefsRef.current.crossfadeSeconds);
        } else {
          await audioEngine.loadTrack(track, blob, options?.startPos || 0, options?.autoPlay ?? false);
        }

        if (!options?.autoPlay) setStatus('paused');

        const updated: TrackRecord = { ...track, lastPlayedAt: Date.now() };
        setTracks((prev) => prev.map((t) => (t.id === updated.id ? updated : t)));
        void updateTrackRecord(updated);
      } catch (err) {
        const msg = err instanceof Error ? err.message : 'Could not load audio file.';
        setLastError(msg);
        setStatus('error');
        pushNotice('error', msg);
      }
    },
    [pushNotice],
  );

  const nextTrack = useCallback(
    async (fromAuto = false, useCrossfade = false) => {
      const nextId = pickNextTrackId(fromAuto);
      if (!nextId) {
        audioEngine.stop();
        setStatus('stopped');
        setCurrentTime(0);
        return;
      }
      if (!fromAuto) mechanicalSfx.play('key');
      if (fromAuto && prefsRef.current.repeat === 'one' && nextId === currentTrackIdRef.current) {
        audioEngine.seek(0);
        await audioEngine.play();
        return;
      }
      await loadAndOptionallyPlay(nextId, { autoPlay: true, crossfade: useCrossfade });
    },
    [loadAndOptionallyPlay, pickNextTrackId],
  );

  const prevTrack = useCallback(async () => {
    mechanicalSfx.play('key');
    if (audioEngine.getCurrentTime() > 3.5) {
      audioEngine.seek(0);
      setCurrentTime(0);
      return;
    }
    const prevId = pickPrevTrackId();
    if (!prevId) return;
    await loadAndOptionallyPlay(prevId, { autoPlay: statusRef.current === 'playing' });
  }, [loadAndOptionallyPlay, pickPrevTrackId]);

  const playTrack = useCallback(
    async (trackId: string, customQueue?: string[], startPos = 0) => {
      if (customQueue && customQueue.length > 0) setQueue(customQueue);
      else if (!queueRef.current.includes(trackId)) setQueue((prev) => [...prev, trackId]);
      mechanicalSfx.play('play');
      await loadAndOptionallyPlay(trackId, { autoPlay: true, startPos });
    },
    [loadAndOptionallyPlay],
  );

  const togglePlayPause = useCallback(async () => {
    if (tracksRef.current.length === 0) {
      pushNotice('info', 'Import audio files to start playback.');
      return;
    }
    if (statusRef.current === 'playing') {
      mechanicalSfx.play('stop');
      audioEngine.pause();
      return;
    }
    mechanicalSfx.play('play');
    if (!currentTrackIdRef.current) {
      const firstId = queueRef.current[0] || tracksRef.current[0].id;
      await loadAndOptionallyPlay(firstId, { autoPlay: true });
      return;
    }
    if (!audioEngine.getActiveTrackMeta() || audioEngine.getActiveTrackMeta()?.id !== currentTrackIdRef.current) {
      await loadAndOptionallyPlay(currentTrackIdRef.current, {
        autoPlay: true,
        startPos: currentTime,
      });
      return;
    }
    await audioEngine.play();
  }, [currentTime, loadAndOptionallyPlay, pushNotice]);

  const stopPlayback = useCallback(() => {
    mechanicalSfx.play('stop');
    audioEngine.stop();
    setStatus('stopped');
    setCurrentTime(0);
  }, []);

  const seekTo = useCallback((seconds: number) => {
    audioEngine.seek(seconds);
    setCurrentTime(seconds);
  }, []);

  const seekBy = useCallback((deltaSeconds: number) => {
    audioEngine.seekBy(deltaSeconds);
    setCurrentTime(audioEngine.getCurrentTime());
  }, []);

  const stopScrubHold = useCallback(() => {
    if (scrubTimerRef.current !== null) {
      window.clearInterval(scrubTimerRef.current);
      scrubTimerRef.current = null;
    }
    if (statusRef.current === 'rewinding' || statusRef.current === 'fastforwarding') {
      setStatus(audioEngine.getIsPlaying() ? 'playing' : 'paused');
    }
  }, []);

  const startScrubHold = useCallback(
    (direction: 'rw' | 'ff') => {
      mechanicalSfx.play('key');
      const step = direction === 'rw' ? -4 : 4;
      seekBy(step);
      setStatus(direction === 'rw' ? 'rewinding' : 'fastforwarding');
      if (scrubTimerRef.current !== null) window.clearInterval(scrubTimerRef.current);
      scrubTimerRef.current = window.setInterval(() => seekBy(step), 180);
    },
    [seekBy],
  );

  const ejectTape = useCallback(() => {
    mechanicalSfx.play('eject');
    audioEngine.pause();
    setIsEjecting(true);
    window.setTimeout(() => {
      setIsEjecting(false);
      setSection('library');
    }, 340);
  }, []);

  // Engine callbacks
  useEffect(() => {
    audioEngine.setCallbacks({
      onTimeUpdate: (time, dur) => {
        setCurrentTime(time);
        if (dur > 0) setDuration(dur);

        if (Math.abs(time - lastSavedPosRef.current) > 3 && currentTrackIdRef.current) {
          lastSavedPosRef.current = time;
          setPreferences((prev) => ({
            ...prev,
            lastTrackId: currentTrackIdRef.current,
            lastPosition: time,
          }));
        }

        if (dur > 0 && dur - time < 6 && prefsRef.current.gapless) {
          const nextId = pickNextTrackId(true);
          if (nextId && nextId !== currentTrackIdRef.current && nextId !== preloadedNextIdRef.current) {
            preloadedNextIdRef.current = nextId;
            void getTrackBlob(nextId).then((b) => {
              if (b) audioEngine.preloadStandby(nextId, b);
            });
          }
        }
      },
      onEnded: () => void nextTrack(true, false),
      onCrossfadeStart: () => void nextTrack(true, true),
      onPlayStateChange: (playing) => {
        setStatus((prev) => {
          if (prev === 'rewinding' || prev === 'fastforwarding') return prev;
          return playing ? 'playing' : prev === 'stopped' ? 'stopped' : 'paused';
        });
      },
      onError: (msg) => {
        setLastError(msg);
        setStatus('error');
        pushNotice('error', msg);
      },
    });

    audioEngine.bindMediaSessionHandlers({
      onPlay: () => void audioEngine.play(),
      onPause: () => audioEngine.pause(),
      onNext: () => void nextTrack(false),
      onPrev: () => void prevTrack(),
      onSeekTo: (t) => seekTo(t),
    });
  }, [nextTrack, pickNextTrackId, prevTrack, pushNotice, seekTo]);

  // Boot library + demo tape
  useEffect(() => {
    let active = true;
    async function boot() {
      try {
        let [storedTracks, storedPlaylists] = await Promise.all([
          getAllTracks(),
          getAllPlaylists(),
        ]);

        if (storedTracks.length === 0 && !wasDemoSeeded()) {
          const demos = generateDemoTape();
          for (const item of demos) {
            await saveTrackWithBlob(item.track, item.blob);
          }
          markDemoSeeded();
          storedTracks = demos.map((d) => d.track);
        }

        if (!active) return;
        setTracks(storedTracks);
        setPlaylists(storedPlaylists);
        setQueue(storedTracks.map((t) => t.id));
        void refreshStorageEstimate();

        if (storedTracks.length > 0) {
          const lastId = prefsRef.current.lastTrackId;
          const target = storedTracks.find((t) => t.id === lastId) || storedTracks[0];
          const resumePos =
            target.id === lastId &&
            prefsRef.current.lastPosition > 0 &&
            prefsRef.current.lastPosition < target.duration - 2
              ? prefsRef.current.lastPosition
              : 0;

          setCurrentTrackId(target.id);
          setDuration(target.duration);
          setCurrentTime(resumePos);

          const blob = await getTrackBlob(target.id);
          if (blob && active) {
            await audioEngine.loadTrack(target, blob, resumePos, false);
            setStatus('stopped');
          }
        }
      } catch (err) {
        if (active) {
          pushNotice('error', err instanceof Error ? err.message : 'Unable to open local music storage.');
        }
      } finally {
        if (active) setIsLibraryLoading(false);
      }
    }
    void boot();
    return () => {
      active = false;
    };
  }, [pushNotice, refreshStorageEstimate]);

  // Sleep timer
  useEffect(() => {
    if (!sleepTarget) {
      setSleepRemainingSec(null);
      audioEngine.setSleepFade(1);
      return;
    }
    const tick = () => {
      const remMs = sleepTarget - Date.now();
      if (remMs <= 0) {
        audioEngine.pause();
        audioEngine.setSleepFade(1);
        setSleepTarget(null);
        setSleepRemainingSec(null);
        pushNotice('info', 'Sleep timer finished — deck paused.');
        return;
      }
      setSleepRemainingSec(Math.ceil(remMs / 1000));
      audioEngine.setSleepFade(remMs < 5000 ? Math.max(0, remMs / 5000) : 1);
    };
    tick();
    const timer = window.setInterval(tick, 500);
    return () => window.clearInterval(timer);
  }, [pushNotice, sleepTarget]);

  const importFiles = useCallback(
    async (fileList: FileList | File[]) => {
      const files = Array.from(fileList);
      if (files.length === 0) return;

      setIsImporting(true);
      const imported: TrackRecord[] = [];
      let unsupported = 0;
      let failed = 0;

      for (let i = 0; i < files.length; i++) {
        const file = files[i];
        setImportProgress(`Importing ${i + 1} of ${files.length}: ${file.name}`);

        if (!isSupportedAudioFile(file)) {
          unsupported++;
          continue;
        }

        try {
          const meta = await extractAudioMetadata(file);
          const track: TrackRecord = {
            id: generateId('trk'),
            title: meta.title,
            artist: meta.artist,
            album: meta.album,
            format: meta.format,
            duration: meta.duration,
            size: file.size,
            sampleRate: meta.sampleRate,
            bitrateKbps: meta.bitrateKbps,
            coverArt: meta.coverArt,
            addedAt: Date.now() + i,
            isFavorite: false,
            isDemo: false,
            mimeType: file.type || 'audio/mpeg',
          };
          await saveTrackWithBlob(track, file);
          imported.push(track);
        } catch (err) {
          if (err instanceof StorageQuotaError) {
            pushNotice('error', err.message);
            break;
          }
          failed++;
        }
      }

      if (imported.length > 0) {
        const newestFirst = [...imported].reverse();
        setTracks((prev) => [...newestFirst, ...prev]);
        setQueue((prev) => [...prev, ...imported.map((t) => t.id)]);
        pushNotice(
          'success',
          imported.length === 1
            ? `Added "${imported[0].title}" to cassette library.`
            : `Added ${imported.length} tracks to cassette library.`,
        );
        if (!currentTrackIdRef.current) {
          await loadAndOptionallyPlay(imported[0].id, { autoPlay: false });
        }
      }

      if (unsupported > 0) {
        pushNotice('error', `${unsupported} unsupported file${unsupported > 1 ? 's' : ''} skipped.`);
      }
      if (failed > 0) {
        pushNotice('error', `${failed} audio file${failed > 1 ? 's' : ''} could not be decoded.`);
      }

      setIsImporting(false);
      setImportProgress('');
      void refreshStorageEstimate();
    },
    [loadAndOptionallyPlay, pushNotice, refreshStorageEstimate],
  );

  const triggerImportDialog = useCallback(() => {
    mechanicalSfx.play('key');
    fileInputRef.current?.click();
  }, []);

  const setVolume = useCallback((volume: number) => {
    const v = clamp(volume, 0, 1);
    setPreferences((prev) => ({ ...prev, volume: v, muted: v === 0 }));
  }, []);

  const toggleMute = useCallback(() => {
    mechanicalSfx.play('toggle');
    setPreferences((prev) => ({ ...prev, muted: !prev.muted }));
  }, []);

  const cycleRepeat = useCallback(() => {
    mechanicalSfx.play('toggle');
    const order: RepeatMode[] = ['off', 'all', 'one'];
    setPreferences((prev) => ({
      ...prev,
      repeat: order[(order.indexOf(prev.repeat) + 1) % order.length],
    }));
  }, []);

  const toggleShuffle = useCallback(() => {
    mechanicalSfx.play('toggle');
    setPreferences((prev) => ({ ...prev, shuffle: !prev.shuffle }));
  }, []);

  const toggleFavorite = useCallback(async (trackId: string) => {
    mechanicalSfx.play('toggle');
    const target = tracksRef.current.find((t) => t.id === trackId);
    if (!target) return;
    const updated = { ...target, isFavorite: !target.isFavorite };
    setTracks((prev) => prev.map((t) => (t.id === trackId ? updated : t)));
    await updateTrackRecord(updated);
  }, []);

  const removeTrack = useCallback(
    async (trackId: string) => {
      mechanicalSfx.play('eject');
      const wasCurrent = currentTrackIdRef.current === trackId;
      audioEngine.unloadTrackIfActive(trackId);
      await deleteTrackWithBlob(trackId);
      setTracks((prev) => prev.filter((t) => t.id !== trackId));
      setQueue((prev) => prev.filter((id) => id !== trackId));
      setPlaylists((prev) =>
        prev.map((pl) => {
          if (!pl.trackIds.includes(trackId)) return pl;
          const nextPl = { ...pl, trackIds: pl.trackIds.filter((id) => id !== trackId) };
          void idbSavePlaylist(nextPl);
          return nextPl;
        }),
      );
      if (wasCurrent) {
        const remaining = tracksRef.current.filter((t) => t.id !== trackId);
        if (remaining.length > 0) {
          await loadAndOptionallyPlay(remaining[0].id, { autoPlay: statusRef.current === 'playing' });
        } else {
          setCurrentTrackId(null);
          setCurrentTime(0);
          setDuration(0);
          setStatus('stopped');
        }
      }
      pushNotice('info', 'Track removed from local library.');
      void refreshStorageEstimate();
    },
    [loadAndOptionallyPlay, pushNotice, refreshStorageEstimate],
  );

  const createPlaylist = useCallback(
    async (name: string): Promise<PlaylistRecord | null> => {
      const trimmed = name.trim();
      if (!trimmed) return null;
      mechanicalSfx.play('key');
      const playlist: PlaylistRecord = {
        id: generateId('pl'),
        name: trimmed,
        trackIds: [],
        createdAt: Date.now(),
      };
      await idbSavePlaylist(playlist);
      setPlaylists((prev) => [...prev, playlist]);
      pushNotice('success', `Playlist "${trimmed}" created.`);
      return playlist;
    },
    [pushNotice],
  );

  const renamePlaylist = useCallback(async (playlistId: string, name: string) => {
    const trimmed = name.trim();
    if (!trimmed) return;
    setPlaylists((prev) =>
      prev.map((pl) => {
        if (pl.id !== playlistId) return pl;
        const next = { ...pl, name: trimmed };
        void idbSavePlaylist(next);
        return next;
      }),
    );
  }, []);

  const deletePlaylist = useCallback(
    async (playlistId: string) => {
      mechanicalSfx.play('stop');
      await idbDeletePlaylist(playlistId);
      setPlaylists((prev) => prev.filter((pl) => pl.id !== playlistId));
      pushNotice('info', 'Playlist deleted.');
    },
    [pushNotice],
  );

  const addTrackToPlaylist = useCallback(
    async (playlistId: string, trackId: string) => {
      mechanicalSfx.play('toggle');
      setPlaylists((prev) =>
        prev.map((pl) => {
          if (pl.id !== playlistId || pl.trackIds.includes(trackId)) return pl;
          const next = { ...pl, trackIds: [...pl.trackIds, trackId] };
          void idbSavePlaylist(next);
          pushNotice('success', `Added to "${pl.name}".`);
          return next;
        }),
      );
    },
    [pushNotice],
  );

  const removeTrackFromPlaylist = useCallback(async (playlistId: string, trackId: string) => {
    mechanicalSfx.play('key');
    setPlaylists((prev) =>
      prev.map((pl) => {
        if (pl.id !== playlistId) return pl;
        const next = { ...pl, trackIds: pl.trackIds.filter((id) => id !== trackId) };
        void idbSavePlaylist(next);
        return next;
      }),
    );
  }, []);

  const playQueueFromList = useCallback(
    async (trackIds: string[], startTrackId: string) => {
      setQueue(trackIds);
      await playTrack(startTrackId, trackIds);
    },
    [playTrack],
  );

  // ---- Retro Transformation DSP Actions ----
  const updateDsp = useCallback((updater: (prev: DspSettings) => DspSettings) => {
    setDsp((prev) => updater(prev));
  }, []);

  const updateRetroParam = useCallback(
    <K extends keyof RetroParams>(key: K, value: RetroParams[K]) => {
      setDsp((prev) => ({
        ...prev,
        abMode: 'B',
        masterEnabled: true,
        params: {
          ...prev.params,
          [key]: value,
        },
      }));
    },
    [],
  );

  const selectRetroPreset = useCallback(
    (presetId: string) => {
      const target = allPresets.find((p) => p.id === presetId);
      if (!target) return;
      mechanicalSfx.play('toggle');
      setDsp((prev) => ({
        ...prev,
        activePresetId: target.id,
        abMode: 'B',
        masterEnabled: true,
        retroIntensity: prev.retroIntensity === 0 ? 50 : prev.retroIntensity,
        params: structuredClone(target.params),
      }));
    },
    [allPresets],
  );

  const setRetroIntensity = useCallback((intensity: number) => {
    const val = Math.round(clamp(intensity, 0, 100));
    setDsp((prev) => ({
      ...prev,
      retroIntensity: val,
      abMode: val > 0 ? 'B' : prev.abMode,
    }));
  }, []);

  const setAbMode = useCallback((mode: AbMode) => {
    mechanicalSfx.play('toggle');
    setDsp((prev) => ({ ...prev, abMode: mode }));
  }, []);

  const toggleAbMode = useCallback(() => {
    mechanicalSfx.play('toggle');
    setDsp((prev) => ({ ...prev, abMode: prev.abMode === 'A' ? 'B' : 'A' }));
  }, []);

  const resetActivePreset = useCallback(() => {
    mechanicalSfx.play('stop');
    setDsp((prev) => ({
      ...prev,
      params: structuredClone(activePreset.params),
      retroIntensity: 50,
      masterEnabled: true,
      abMode: 'B',
    }));
    pushNotice('info', `Reset "${activePreset.name}" to factory profile.`);
  }, [activePreset, pushNotice]);

  const saveCustomPreset = useCallback(
    (name: string) => {
      const trimmed = name.trim();
      if (!trimmed) return;
      mechanicalSfx.play('key');
      const preset: RetroPreset = {
        id: generateId('custom_preset'),
        code: 'U',
        name: trimmed,
        shortName: trimmed.length > 14 ? `${trimmed.slice(0, 13)}…` : trimmed,
        era: 'Custom',
        description: `Saved custom sound profile (${dsp.retroIntensity}% intensity).`,
        makeupDb: activePreset.makeupDb,
        params: structuredClone(dsp.params),
        isCustom: true,
      };
      setCustomPresets((prev) => [...prev, preset]);
      setDsp((prev) => ({ ...prev, activePresetId: preset.id }));
      pushNotice('success', `Saved preset "${trimmed}".`);
    },
    [activePreset.makeupDb, dsp.params, dsp.retroIntensity, pushNotice],
  );

  const deleteCustomPreset = useCallback(
    (presetId: string) => {
      mechanicalSfx.play('stop');
      setCustomPresets((prev) => prev.filter((p) => p.id !== presetId));
      setDsp((prev) => {
        if (prev.activePresetId !== presetId) return prev;
        const fallback = RETRO_PRESETS.find((p) => p.id === 'cassette_1980') || RETRO_PRESETS[0];
        return {
          ...prev,
          activePresetId: fallback.id,
          params: structuredClone(fallback.params),
        };
      });
      pushNotice('info', 'Custom preset deleted.');
    },
    [pushNotice],
  );

  const setTheme = useCallback((theme: HardwareTheme) => {
    mechanicalSfx.play('toggle');
    setPreferences((prev) => ({ ...prev, theme }));
  }, []);

  const updatePreferences = useCallback((patch: Partial<PlayerPreferences>) => {
    setPreferences((prev) => ({ ...prev, ...patch }));
  }, []);

  const setVisualizerMode = useCallback((mode: VisualizerMode) => {
    mechanicalSfx.play('toggle');
    setPreferences((prev) => ({ ...prev, visualizerMode: mode }));
  }, []);

  const setSleepTimer = useCallback(
    (minutes: number | null) => {
      mechanicalSfx.play('toggle');
      if (!minutes) {
        setSleepTarget(null);
        pushNotice('info', 'Sleep timer cancelled.');
      } else {
        setSleepTarget(Date.now() + minutes * 60 * 1000);
        pushNotice('info', `Sleep timer set for ${minutes} min.`);
      }
    },
    [pushNotice],
  );

  const reloadDemoTape = useCallback(async () => {
    mechanicalSfx.play('play');
    try {
      const demos = generateDemoTape();
      const added: TrackRecord[] = [];
      for (const item of demos) {
        await saveTrackWithBlob(item.track, item.blob);
        added.push(item.track);
      }
      setTracks((prev) => {
        const map = new Map(prev.map((t) => [t.id, t]));
        added.forEach((t) => map.set(t.id, t));
        return Array.from(map.values()).sort((a, b) => b.addedAt - a.addedAt);
      });
      setQueue((prev) => {
        const next = [...prev];
        added.forEach((t) => {
          if (!next.includes(t.id)) next.push(t.id);
        });
        return next;
      });
      if (!currentTrackIdRef.current && added.length > 0) {
        await loadAndOptionallyPlay(added[0].id, { autoPlay: false });
      }
      pushNotice('success', 'Demo tape restored to cassette library.');
      void refreshStorageEstimate();
    } catch {
      pushNotice('error', 'Failed to restore demo tape.');
    }
  }, [loadAndOptionallyPlay, pushNotice, refreshStorageEstimate]);

  const restoreDefaultSettings = useCallback(() => {
    mechanicalSfx.play('stop');
    setDsp(structuredClone(DEFAULT_DSP_SETTINGS));
    setPreferences((prev) => ({
      ...DEFAULT_PREFERENCES,
      lastTrackId: prev.lastTrackId,
      lastPosition: prev.lastPosition,
    }));
    setSleepTarget(null);
    pushNotice('info', 'All player settings and retro presets restored to defaults.');
  }, [pushNotice]);

  // Global keyboard shortcuts
  useEffect(() => {
    const onKeyDown = (e: KeyboardEvent) => {
      const target = e.target as HTMLElement | null;
      if (
        target &&
        (target.tagName === 'INPUT' ||
          target.tagName === 'TEXTAREA' ||
          target.tagName === 'SELECT' ||
          target.isContentEditable)
      ) {
        return;
      }
      if (e.metaKey || e.ctrlKey || e.altKey) return;

      switch (e.code) {
        case 'Space':
          e.preventDefault();
          void togglePlayPause();
          break;
        case 'ArrowLeft':
          e.preventDefault();
          seekBy(-5);
          break;
        case 'ArrowRight':
          e.preventDefault();
          seekBy(5);
          break;
        case 'ArrowUp':
          e.preventDefault();
          setVolume(prefsRef.current.volume + 0.05);
          break;
        case 'ArrowDown':
          e.preventDefault();
          setVolume(prefsRef.current.volume - 0.05);
          break;
        case 'KeyN':
          e.preventDefault();
          void nextTrack(false);
          break;
        case 'KeyP':
          e.preventDefault();
          void prevTrack();
          break;
        case 'KeyM':
          e.preventDefault();
          toggleMute();
          break;
      }
    };

    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [nextTrack, prevTrack, seekBy, setVolume, toggleMute, togglePlayPause]);

  const value: PlayerContextValue = {
    section,
    setSection: (s) => {
      mechanicalSfx.play('key');
      setSection(s);
    },
    tracks,
    playlists,
    isLibraryLoading,
    isImporting,
    importProgress,
    storageInfo,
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
    allPresets,
    customPresets,
    activePreset,
    effectiveParams,
    sleepRemainingSec,
    notices,
    dismissNotice,
    triggerImportDialog,
    importFiles,
    playTrack,
    togglePlayPause,
    stopPlayback,
    nextTrack,
    prevTrack,
    seekTo,
    seekBy,
    startScrubHold,
    stopScrubHold,
    ejectTape,
    setVolume,
    toggleMute,
    cycleRepeat,
    toggleShuffle,
    toggleFavorite,
    removeTrack,
    createPlaylist,
    renamePlaylist,
    deletePlaylist,
    addTrackToPlaylist,
    removeTrackFromPlaylist,
    playQueueFromList,
    updateDsp,
    updateRetroParam,
    selectRetroPreset,
    setRetroIntensity,
    setAbMode,
    toggleAbMode,
    resetActivePreset,
    saveCustomPreset,
    deleteCustomPreset,
    setTheme,
    updatePreferences,
    setSleepTimer,
    setVisualizerMode,
    reloadDemoTape,
    restoreDefaultSettings,
  };

  return (
    <PlayerContext.Provider value={value}>
      <input
        ref={fileInputRef}
        type="file"
        multiple
        accept="audio/*,.mp3,.wav,.flac,.m4a,.aac,.ogg,.opus,.webm"
        className="hidden"
        onChange={(e) => {
          if (e.target.files && e.target.files.length > 0) {
            void importFiles(e.target.files);
          }
          e.target.value = '';
        }}
      />
      {children}
    </PlayerContext.Provider>
  );
}

export function usePlayer() {
  const ctx = useContext(PlayerContext);
  if (!ctx) throw new Error('usePlayer must be used inside PlayerProvider');
  return ctx;
}
