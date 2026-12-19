import {
  DEFAULT_DSP_SETTINGS,
  DEFAULT_PREFERENCES,
  DspSettings,
  PlayerPreferences,
  PlaylistRecord,
  RetroPreset,
  TrackRecord,
} from '../types/audio';

const DB_NAME = 'retro_wave_db';
const DB_VERSION = 1;
const STORE_TRACKS = 'tracks';
const STORE_BLOBS = 'audioBlobs';
const STORE_PLAYLISTS = 'playlists';

const PREFS_KEY = 'retro_wave_preferences_v1';
const DSP_KEY = 'retro_wave_dsp_v2';
const CUSTOM_PRESETS_KEY = 'retro_wave_custom_presets_v1';
const DEMO_SEEDED_KEY = 'retro_wave_demo_seeded_v1';

let dbPromise: Promise<IDBDatabase> | null = null;

function openDb(): Promise<IDBDatabase> {
  if (dbPromise) return dbPromise;
  dbPromise = new Promise((resolve, reject) => {
    const req = indexedDB.open(DB_NAME, DB_VERSION);
    req.onupgradeneeded = () => {
      const db = req.result;
      if (!db.objectStoreNames.contains(STORE_TRACKS)) {
        db.createObjectStore(STORE_TRACKS, { keyPath: 'id' });
      }
      if (!db.objectStoreNames.contains(STORE_BLOBS)) {
        db.createObjectStore(STORE_BLOBS);
      }
      if (!db.objectStoreNames.contains(STORE_PLAYLISTS)) {
        db.createObjectStore(STORE_PLAYLISTS, { keyPath: 'id' });
      }
    };
    req.onsuccess = () => resolve(req.result);
    req.onerror = () => {
      dbPromise = null;
      reject(req.error || new Error('Failed to open local database.'));
    };
  });
  return dbPromise;
}

function isQuotaError(err: unknown): boolean {
  if (!err) return false;
  if (err instanceof DOMException) {
    return (
      err.name === 'QuotaExceededError' ||
      err.name === 'NS_ERROR_DOM_QUOTA_REACHED' ||
      err.code === 22 ||
      err.code === 1014
    );
  }
  return String(err).toLowerCase().includes('quota');
}

export class StorageQuotaError extends Error {
  constructor(message = 'Browser storage is full. Remove a few tracks to import more music.') {
    super(message);
    this.name = 'StorageQuotaError';
  }
}

export async function getAllTracks(): Promise<TrackRecord[]> {
  const db = await openDb();
  return new Promise((resolve, reject) => {
    const tx = db.transaction(STORE_TRACKS, 'readonly');
    const req = tx.objectStore(STORE_TRACKS).getAll();
    req.onsuccess = () => {
      const items = (req.result || []) as TrackRecord[];
      items.sort((a, b) => b.addedAt - a.addedAt);
      resolve(items);
    };
    req.onerror = () => reject(req.error);
  });
}

export async function saveTrackWithBlob(track: TrackRecord, blob: Blob): Promise<void> {
  const db = await openDb();
  return new Promise((resolve, reject) => {
    const tx = db.transaction([STORE_TRACKS, STORE_BLOBS], 'readwrite');
    tx.objectStore(STORE_TRACKS).put(track);
    tx.objectStore(STORE_BLOBS).put(blob, track.id);
    tx.oncomplete = () => resolve();
    tx.onabort = () => {
      const err = tx.error;
      reject(isQuotaError(err) ? new StorageQuotaError() : err || new Error('Failed to save track.'));
    };
    tx.onerror = () => {
      const err = tx.error;
      reject(isQuotaError(err) ? new StorageQuotaError() : err || new Error('Failed to save track.'));
    };
  });
}

export async function updateTrackRecord(track: TrackRecord): Promise<void> {
  const db = await openDb();
  return new Promise((resolve, reject) => {
    const tx = db.transaction(STORE_TRACKS, 'readwrite');
    tx.objectStore(STORE_TRACKS).put(track);
    tx.oncomplete = () => resolve();
    tx.onerror = () => reject(tx.error);
  });
}

export async function deleteTrackWithBlob(trackId: string): Promise<void> {
  const db = await openDb();
  return new Promise((resolve, reject) => {
    const tx = db.transaction([STORE_TRACKS, STORE_BLOBS], 'readwrite');
    tx.objectStore(STORE_TRACKS).delete(trackId);
    tx.objectStore(STORE_BLOBS).delete(trackId);
    tx.oncomplete = () => resolve();
    tx.onerror = () => reject(tx.error);
  });
}

export async function getTrackBlob(trackId: string): Promise<Blob | null> {
  const db = await openDb();
  return new Promise((resolve, reject) => {
    const tx = db.transaction(STORE_BLOBS, 'readonly');
    const req = tx.objectStore(STORE_BLOBS).get(trackId);
    req.onsuccess = () => resolve((req.result as Blob | undefined) || null);
    req.onerror = () => reject(req.error);
  });
}

export async function getAllPlaylists(): Promise<PlaylistRecord[]> {
  const db = await openDb();
  return new Promise((resolve, reject) => {
    const tx = db.transaction(STORE_PLAYLISTS, 'readonly');
    const req = tx.objectStore(STORE_PLAYLISTS).getAll();
    req.onsuccess = () => {
      const items = (req.result || []) as PlaylistRecord[];
      items.sort((a, b) => a.createdAt - b.createdAt);
      resolve(items);
    };
    req.onerror = () => reject(req.error);
  });
}

export async function savePlaylist(playlist: PlaylistRecord): Promise<void> {
  const db = await openDb();
  return new Promise((resolve, reject) => {
    const tx = db.transaction(STORE_PLAYLISTS, 'readwrite');
    tx.objectStore(STORE_PLAYLISTS).put(playlist);
    tx.oncomplete = () => resolve();
    tx.onerror = () => reject(tx.error);
  });
}

export async function deletePlaylist(playlistId: string): Promise<void> {
  const db = await openDb();
  return new Promise((resolve, reject) => {
    const tx = db.transaction(STORE_PLAYLISTS, 'readwrite');
    tx.objectStore(STORE_PLAYLISTS).delete(playlistId);
    tx.oncomplete = () => resolve();
    tx.onerror = () => reject(tx.error);
  });
}

export async function getStorageEstimate(): Promise<{ usage: number; quota: number } | null> {
  if (typeof navigator === 'undefined' || !navigator.storage?.estimate) return null;
  try {
    const est = await navigator.storage.estimate();
    return {
      usage: est.usage || 0,
      quota: est.quota || 0,
    };
  } catch {
    return null;
  }
}

export function loadPreferences(): PlayerPreferences {
  try {
    const raw = localStorage.getItem(PREFS_KEY);
    if (!raw) return { ...DEFAULT_PREFERENCES };
    const parsed = JSON.parse(raw) as Partial<PlayerPreferences>;
    return { ...DEFAULT_PREFERENCES, ...parsed };
  } catch {
    return { ...DEFAULT_PREFERENCES };
  }
}

export function savePreferences(prefs: PlayerPreferences): void {
  try {
    localStorage.setItem(PREFS_KEY, JSON.stringify(prefs));
  } catch {
    // Ignore storage restriction
  }
}

export function loadDspSettings(): DspSettings {
  try {
    const raw = localStorage.getItem(DSP_KEY);
    if (!raw) return structuredClone(DEFAULT_DSP_SETTINGS);
    const parsed = JSON.parse(raw) as Partial<DspSettings>;
    return {
      ...DEFAULT_DSP_SETTINGS,
      ...parsed,
      params: {
        ...DEFAULT_DSP_SETTINGS.params,
        ...(parsed.params || {}),
      },
    };
  } catch {
    return structuredClone(DEFAULT_DSP_SETTINGS);
  }
}

export function saveDspSettings(dsp: DspSettings): void {
  try {
    localStorage.setItem(DSP_KEY, JSON.stringify(dsp));
  } catch {
    // Ignore storage restriction
  }
}

export function loadCustomPresets(): RetroPreset[] {
  try {
    const raw = localStorage.getItem(CUSTOM_PRESETS_KEY);
    if (!raw) return [];
    const parsed = JSON.parse(raw) as RetroPreset[];
    return Array.isArray(parsed) ? parsed : [];
  } catch {
    return [];
  }
}

export function saveCustomPresets(presets: RetroPreset[]): void {
  try {
    localStorage.setItem(CUSTOM_PRESETS_KEY, JSON.stringify(presets));
  } catch {
    // Ignore storage restriction
  }
}

export function wasDemoSeeded(): boolean {
  try {
    return localStorage.getItem(DEMO_SEEDED_KEY) === '1';
  } catch {
    return false;
  }
}

export function markDemoSeeded(): void {
  try {
    localStorage.setItem(DEMO_SEEDED_KEY, '1');
  } catch {
    // Ignore
  }
}
