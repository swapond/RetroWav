import React, { useMemo, useState } from 'react';
import {
  Search,
  Upload,
  Heart,
  Trash2,
  Plus,
  Play,
  ListMusic,
  X,
  Disc3,
  FolderPlus,
} from 'lucide-react';
import { usePlayer } from '../context/PlayerContext';
import { LibrarySort } from '../types/audio';
import { formatBytes, formatTime } from '../utils/format';

type FilterScope = 'all' | 'recent' | 'favorites' | string;

export function LibraryView() {
  const {
    tracks,
    playlists,
    currentTrack,
    status,
    storageInfo,
    isImporting,
    importProgress,
    triggerImportDialog,
    playQueueFromList,
    toggleFavorite,
    removeTrack,
    createPlaylist,
    renamePlaylist,
    deletePlaylist,
    addTrackToPlaylist,
    removeTrackFromPlaylist,
    setSection,
  } = usePlayer();

  const [scope, setScope] = useState<FilterScope>('all');
  const [query, setQuery] = useState('');
  const [sortBy, setSortBy] = useState<LibrarySort>('recent');
  const [newPlaylistName, setNewPlaylistName] = useState('');
  const [showNewPlaylist, setShowNewPlaylist] = useState(false);
  const [playlistMenuTrackId, setPlaylistMenuTrackId] = useState<string | null>(null);
  const [editingPlaylistId, setEditingPlaylistId] = useState<string | null>(null);
  const [editingName, setEditingName] = useState('');

  const activePlaylist = useMemo(
    () => playlists.find((p) => p.id === scope) || null,
    [playlists, scope],
  );

  const filteredTracks = useMemo(() => {
    let list = [...tracks];

    if (scope === 'favorites') {
      list = list.filter((t) => t.isFavorite);
    } else if (scope === 'recent') {
      list = list
        .filter((t) => Boolean(t.lastPlayedAt))
        .sort((a, b) => (b.lastPlayedAt || 0) - (a.lastPlayedAt || 0));
    } else if (activePlaylist) {
      list = activePlaylist.trackIds
        .map((id) => tracks.find((t) => t.id === id))
        .filter((t): t is NonNullable<typeof t> => t !== undefined);
    }

    const q = query.trim().toLowerCase();
    if (q) {
      list = list.filter(
        (t) =>
          t.title.toLowerCase().includes(q) ||
          t.artist.toLowerCase().includes(q) ||
          t.album.toLowerCase().includes(q),
      );
    }

    if (scope !== 'recent' && !activePlaylist) {
      if (sortBy === 'title') {
        list.sort((a, b) => a.title.localeCompare(b.title));
      } else if (sortBy === 'artist') {
        list.sort((a, b) => a.artist.localeCompare(b.artist));
      } else {
        list.sort((a, b) => b.addedAt - a.addedAt);
      }
    }

    return list;
  }, [tracks, scope, activePlaylist, query, sortBy]);

  const handleCreatePlaylist = async (e: React.FormEvent) => {
    e.preventDefault();
    const created = await createPlaylist(newPlaylistName);
    if (created) {
      setNewPlaylistName('');
      setShowNewPlaylist(false);
      setScope(created.id);
    }
  };

  const handleRenameSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (editingPlaylistId) {
      await renamePlaylist(editingPlaylistId, editingName);
      setEditingPlaylistId(null);
      setEditingName('');
    }
  };

  const totalSizeBytes = tracks.reduce((sum, t) => sum + (t.size || 0), 0);

  return (
    <div className="max-w-6xl mx-auto px-4 sm:px-6 py-5 sm:py-8">
      <div className="rw-chassis rounded-[8px] p-4 sm:p-6 lg:p-8 space-y-6">
        {/* Header Row */}
        <div className="flex flex-wrap items-end justify-between gap-4 pb-4 border-b border-[var(--rw-border)]">
          <div>
            <h1 className="font-display text-2xl sm:text-3xl font-bold tracking-[0.1em] uppercase text-[var(--rw-ink)] leading-none">
              Tape Library
            </h1>
            <p className="mt-1.5 text-xs text-[var(--rw-ink-muted)] rw-tabular">
              {tracks.length} {tracks.length === 1 ? 'track' : 'tracks'}
              <span aria-hidden="true"> · </span>
              {formatBytes(totalSizeBytes)} stored locally
              {storageInfo && storageInfo.quota > 0 && (
                <>
                  <span aria-hidden="true"> · </span>
                  {Math.round((storageInfo.usage / storageInfo.quota) * 100)}% browser quota used
                </>
              )}
            </p>
          </div>

          <div className="flex items-center gap-2.5">
            <button
              type="button"
              onClick={() => setShowNewPlaylist((v) => !v)}
              className="rw-key inline-flex items-center gap-1.5 px-3.5 py-2 rounded-[3px] text-xs font-medium cursor-pointer whitespace-nowrap"
            >
              <FolderPlus className="w-3.5 h-3.5" />
              New Playlist
            </button>
            <button
              type="button"
              onClick={triggerImportDialog}
              className="rw-key rw-key-accent inline-flex items-center gap-1.5 px-3.5 py-2 rounded-[3px] text-xs font-semibold uppercase tracking-[0.06em] cursor-pointer whitespace-nowrap"
            >
              <Upload className="w-3.5 h-3.5" />
              Import Music
            </button>
          </div>
        </div>

        {isImporting && (
          <div className="px-4 py-2.5 rounded-[3px] border border-[var(--rw-accent)]/40 bg-[var(--rw-well)] font-mono text-xs text-[var(--rw-accent)]">
            {importProgress || 'Importing local audio files...'}
          </div>
        )}

        {/* New Playlist Form */}
        {showNewPlaylist && (
          <form
            onSubmit={handleCreatePlaylist}
            className="rw-panel rounded-[4px] p-3.5 flex flex-wrap items-center gap-2.5"
          >
            <input
              type="text"
              value={newPlaylistName}
              onChange={(e) => setNewPlaylistName(e.target.value)}
              placeholder="Playlist title (e.g., Night Drive Mix)"
              maxLength={48}
              autoFocus
              className="flex-1 min-w-[200px] px-3 py-2 rounded-[3px] bg-[var(--rw-well)] border border-[var(--rw-border-strong)] text-sm text-[var(--rw-ink)] placeholder:text-[var(--rw-ink-dim)]"
            />
            <button
              type="submit"
              disabled={!newPlaylistName.trim()}
              className="rw-key rw-key-accent px-4 py-2 rounded-[3px] text-xs font-semibold uppercase tracking-[0.06em] cursor-pointer disabled:opacity-45"
            >
              Create
            </button>
            <button
              type="button"
              onClick={() => setShowNewPlaylist(false)}
              className="rw-key px-3 py-2 rounded-[3px] text-xs cursor-pointer"
            >
              Cancel
            </button>
          </form>
        )}

        {/* Filter Scope Tabs & Search / Sort Toolbar */}
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-5 items-start">
          {/* Left: Playlists & Collections */}
          <aside className="lg:col-span-3 space-y-4">
            <div>
              <div className="font-display text-[11px] tracking-[0.18em] uppercase text-[var(--rw-ink-dim)] mb-2 px-1">
                Collections
              </div>
              <div className="flex lg:flex-col gap-1.5 overflow-x-auto pb-1 lg:pb-0">
                {[
                  { id: 'all', label: 'All Tracks', count: tracks.length },
                  {
                    id: 'recent',
                    label: 'Recently Played',
                    count: tracks.filter((t) => Boolean(t.lastPlayedAt)).length,
                  },
                  {
                    id: 'favorites',
                    label: 'Favorites',
                    count: tracks.filter((t) => t.isFavorite).length,
                  },
                ].map((item) => {
                  const active = scope === item.id;
                  return (
                    <button
                      key={item.id}
                      type="button"
                      onClick={() => setScope(item.id)}
                      className={`flex items-center justify-between gap-3 px-3 py-2 rounded-[3px] text-xs font-medium whitespace-nowrap cursor-pointer transition-colors ${
                        active
                          ? 'bg-[var(--rw-well)] text-[var(--rw-accent)] border border-[var(--rw-border-strong)]'
                          : 'text-[var(--rw-ink-muted)] hover:text-[var(--rw-ink)] hover:bg-[var(--rw-chassis-elevated)]/50 border border-transparent'
                      }`}
                    >
                      <span>{item.label}</span>
                      <span className="font-mono text-[11px] rw-tabular opacity-75">
                        {item.count}
                      </span>
                    </button>
                  );
                })}
              </div>
            </div>

            <div>
              <div className="font-display text-[11px] tracking-[0.18em] uppercase text-[var(--rw-ink-dim)] mb-2 px-1">
                Playlists
              </div>
              {playlists.length === 0 ? (
                <p className="px-2 text-xs text-[var(--rw-ink-dim)]">
                  Create a mix tape playlist to organize your tracks.
                </p>
              ) : (
                <div className="flex lg:flex-col gap-1.5 overflow-x-auto pb-1 lg:pb-0">
                  {playlists.map((pl) => {
                    const active = scope === pl.id;
                    return (
                      <div key={pl.id} className="flex items-center gap-1 min-w-0">
                        <button
                          type="button"
                          onClick={() => setScope(pl.id)}
                          className={`flex-1 min-w-0 flex items-center justify-between gap-2 px-3 py-2 rounded-[3px] text-xs font-medium whitespace-nowrap cursor-pointer transition-colors ${
                            active
                              ? 'bg-[var(--rw-well)] text-[var(--rw-accent)] border border-[var(--rw-border-strong)]'
                              : 'text-[var(--rw-ink-muted)] hover:text-[var(--rw-ink)] hover:bg-[var(--rw-chassis-elevated)]/50 border border-transparent'
                          }`}
                        >
                          <span className="inline-flex items-center gap-2 truncate">
                            <ListMusic className="w-3.5 h-3.5 shrink-0" />
                            <span className="truncate">{pl.name}</span>
                          </span>
                          <span className="font-mono text-[11px] rw-tabular opacity-75 shrink-0">
                            {pl.trackIds.length}
                          </span>
                        </button>
                      </div>
                    );
                  })}
                </div>
              )}
            </div>
          </aside>

          {/* Right: Search, Sort & Track List */}
          <div className="lg:col-span-9 space-y-4 min-w-0">
            <div className="flex flex-wrap items-center gap-3">
              <div className="relative flex-1 min-w-[200px]">
                <Search className="w-4 h-4 absolute left-3 top-1/2 -translate-y-1/2 text-[var(--rw-ink-dim)] pointer-events-none" />
                <input
                  type="search"
                  value={query}
                  onChange={(e) => setQuery(e.target.value)}
                  placeholder="Search by title, artist, or album..."
                  className="w-full pl-9 pr-3 py-2 rounded-[3px] bg-[var(--rw-well)] border border-[var(--rw-border-strong)] text-sm text-[var(--rw-ink)] placeholder:text-[var(--rw-ink-dim)]"
                />
              </div>

              {scope !== 'recent' && !activePlaylist && (
                <select
                  aria-label="Sort tracks"
                  value={sortBy}
                  onChange={(e) => setSortBy(e.target.value as LibrarySort)}
                  className="px-3 py-2 rounded-[3px] bg-[var(--rw-well)] border border-[var(--rw-border-strong)] text-xs font-mono uppercase tracking-[0.06em] text-[var(--rw-ink)] cursor-pointer"
                >
                  <option value="recent">Sort: Recent</option>
                  <option value="title">Sort: Title</option>
                  <option value="artist">Sort: Artist</option>
                </select>
              )}
            </div>

            {/* Active playlist header controls */}
            {activePlaylist && (
              <div className="flex flex-wrap items-center justify-between gap-3 py-2 px-3 rounded-[3px] bg-[var(--rw-panel)] border border-[var(--rw-border)]">
                {editingPlaylistId === activePlaylist.id ? (
                  <form onSubmit={handleRenameSubmit} className="flex items-center gap-2 flex-1">
                    <input
                      type="text"
                      value={editingName}
                      onChange={(e) => setEditingName(e.target.value)}
                      autoFocus
                      className="flex-1 px-2.5 py-1 rounded-[2px] bg-[var(--rw-well)] border border-[var(--rw-border-strong)] text-sm text-[var(--rw-ink)]"
                    />
                    <button
                      type="submit"
                      className="rw-key rw-key-accent px-3 py-1 rounded-[2px] text-xs font-semibold cursor-pointer"
                    >
                      Save
                    </button>
                    <button
                      type="button"
                      onClick={() => setEditingPlaylistId(null)}
                      className="rw-key px-2.5 py-1 rounded-[2px] text-xs cursor-pointer"
                    >
                      Cancel
                    </button>
                  </form>
                ) : (
                  <>
                    <div className="min-w-0">
                      <span className="font-display text-lg font-semibold tracking-[0.08em] uppercase text-[var(--rw-ink)]">
                        {activePlaylist.name}
                      </span>
                    </div>
                    <div className="flex items-center gap-2">
                      <button
                        type="button"
                        onClick={() => {
                          setEditingPlaylistId(activePlaylist.id);
                          setEditingName(activePlaylist.name);
                        }}
                        className="rw-key px-2.5 py-1 rounded-[2px] text-[11px] cursor-pointer"
                      >
                        Rename
                      </button>
                      <button
                        type="button"
                        onClick={() => {
                          void deletePlaylist(activePlaylist.id);
                          setScope('all');
                        }}
                        className="rw-key px-2.5 py-1 rounded-[2px] text-[11px] text-[var(--rw-danger)] cursor-pointer"
                      >
                        Delete
                      </button>
                    </div>
                  </>
                )}
              </div>
            )}

            {/* Track List */}
            {filteredTracks.length === 0 ? (
              <div className="rw-panel rounded-[5px] p-10 text-center space-y-3">
                <Disc3 className="w-8 h-8 mx-auto text-[var(--rw-ink-dim)]" />
                <p className="text-sm text-[var(--rw-ink-muted)]">
                  {tracks.length === 0
                    ? 'Your tape rack is empty. Import local MP3, WAV, FLAC, M4A, or OGG files—nothing ever leaves your device.'
                    : query.trim()
                      ? 'No tracks matched your search.'
                      : activePlaylist
                        ? 'No tracks in this playlist yet. Use the + button on any track to add it.'
                        : 'No tracks in this view yet.'}
                </p>
                {tracks.length === 0 && (
                  <button
                    type="button"
                    onClick={triggerImportDialog}
                    className="rw-key rw-key-accent mt-2 px-4 py-2 rounded-[3px] text-xs font-semibold uppercase tracking-[0.08em] cursor-pointer"
                  >
                    Choose Audio Files
                  </button>
                )}
              </div>
            ) : (
              <div className="border-t border-b border-[var(--rw-border)] divide-y divide-[var(--rw-border)]">
                {filteredTracks.map((track) => {
                  const isCurrent = currentTrack?.id === track.id;
                  const menuOpen = playlistMenuTrackId === track.id;

                  return (
                    <div
                      key={track.id}
                      className={`group relative flex items-center gap-3 px-2 sm:px-3 py-2.5 transition-colors hover:bg-[var(--rw-chassis-elevated)]/55 ${
                        isCurrent ? 'bg-[var(--rw-chassis-elevated)]/80' : ''
                      }`}
                    >
                      {/* Album art / cassette thumbnail */}
                      <button
                        type="button"
                        onClick={() => {
                          void playQueueFromList(
                            filteredTracks.map((t) => t.id),
                            track.id,
                          );
                          setSection('player');
                        }}
                        aria-label={`Play ${track.title}`}
                        className="relative w-11 h-11 rounded-[3px] overflow-hidden shrink-0 border border-[var(--rw-border-strong)] bg-[var(--rw-well)] flex items-center justify-center cursor-pointer"
                      >
                        {track.coverArt ? (
                          <img
                            src={track.coverArt}
                            alt=""
                            referrerPolicy="no-referrer"
                            className="w-full h-full object-cover"
                          />
                        ) : (
                          <Disc3
                            className={`w-5 h-5 ${
                              isCurrent ? 'text-[var(--rw-accent)]' : 'text-[var(--rw-ink-dim)]'
                            } ${isCurrent && status === 'playing' ? 'rw-reel-spin' : ''}`}
                          />
                        )}
                        <span className="absolute inset-0 bg-black/50 opacity-0 group-hover:opacity-100 flex items-center justify-center text-white transition-opacity">
                          <Play className="w-4 h-4" fill="currentColor" />
                        </span>
                      </button>

                      {/* Metadata */}
                      <button
                        type="button"
                        onClick={() => {
                          void playQueueFromList(
                            filteredTracks.map((t) => t.id),
                            track.id,
                          );
                        }}
                        className="flex-1 min-w-0 text-left cursor-pointer"
                      >
                        <p
                          className={`text-sm font-medium truncate ${
                            isCurrent ? 'text-[var(--rw-accent)]' : 'text-[var(--rw-ink)]'
                          }`}
                        >
                          {track.title}
                        </p>
                        <p className="text-xs text-[var(--rw-ink-muted)] truncate">
                          {track.artist}
                          <span aria-hidden="true"> · </span>
                          {track.format}
                          {track.isDemo ? ' · Demo' : ''}
                        </p>
                      </button>

                      {/* Duration */}
                      <span className="hidden sm:inline font-mono text-xs rw-tabular text-[var(--rw-ink-muted)] shrink-0">
                        {formatTime(track.duration)}
                      </span>

                      {/* Row actions */}
                      <div className="flex items-center gap-1 shrink-0">
                        <button
                          type="button"
                          onClick={() => void toggleFavorite(track.id)}
                          aria-label={track.isFavorite ? 'Remove favorite' : 'Favorite track'}
                          className={`w-8 h-8 rounded-[3px] flex items-center justify-center cursor-pointer transition-colors hover:bg-[var(--rw-well)] ${
                            track.isFavorite ? 'text-[var(--rw-accent)]' : 'text-[var(--rw-ink-dim)] hover:text-[var(--rw-ink)]'
                          }`}
                        >
                          <Heart className="w-3.5 h-3.5" fill={track.isFavorite ? 'currentColor' : 'none'} />
                        </button>

                        {/* Add to playlist menu trigger */}
                        {playlists.length > 0 && !activePlaylist && (
                          <div className="relative">
                            <button
                              type="button"
                              onClick={() => setPlaylistMenuTrackId(menuOpen ? null : track.id)}
                              aria-label="Add to playlist"
                              className="w-8 h-8 rounded-[3px] flex items-center justify-center cursor-pointer text-[var(--rw-ink-dim)] hover:text-[var(--rw-ink)] hover:bg-[var(--rw-well)]"
                            >
                              <Plus className="w-3.5 h-3.5" />
                            </button>
                            {menuOpen && (
                              <div className="absolute right-0 top-9 z-30 min-w-[180px] rw-chassis rounded-[4px] p-1.5 shadow-xl">
                                <div className="flex items-center justify-between px-2 py-1 text-[10px] font-mono uppercase tracking-[0.1em] text-[var(--rw-ink-dim)]">
                                  <span>Add to Playlist</span>
                                  <button
                                    type="button"
                                    onClick={() => setPlaylistMenuTrackId(null)}
                                    className="cursor-pointer hover:text-[var(--rw-ink)]"
                                  >
                                    <X className="w-3 h-3" />
                                  </button>
                                </div>
                                {playlists.map((pl) => {
                                  const already = pl.trackIds.includes(track.id);
                                  return (
                                    <button
                                      key={pl.id}
                                      type="button"
                                      disabled={already}
                                      onClick={() => {
                                        void addTrackToPlaylist(pl.id, track.id);
                                        setPlaylistMenuTrackId(null);
                                      }}
                                      className="w-full text-left px-2.5 py-1.5 rounded-[2px] text-xs text-[var(--rw-ink)] hover:bg-[var(--rw-well)] disabled:opacity-45 cursor-pointer truncate"
                                    >
                                      {pl.name} {already ? '(added)' : ''}
                                    </button>
                                  );
                                })}
                              </div>
                            )}
                          </div>
                        )}

                        {activePlaylist ? (
                          <button
                            type="button"
                            onClick={() => void removeTrackFromPlaylist(activePlaylist.id, track.id)}
                            aria-label="Remove from playlist"
                            title="Remove from playlist"
                            className="w-8 h-8 rounded-[3px] flex items-center justify-center cursor-pointer text-[var(--rw-ink-dim)] hover:text-[var(--rw-danger)] hover:bg-[var(--rw-well)]"
                          >
                            <X className="w-3.5 h-3.5" />
                          </button>
                        ) : (
                          <button
                            type="button"
                            onClick={() => void removeTrack(track.id)}
                            aria-label={`Delete ${track.title}`}
                            title="Delete from local library"
                            className="w-8 h-8 rounded-[3px] flex items-center justify-center cursor-pointer text-[var(--rw-ink-dim)] hover:text-[var(--rw-danger)] hover:bg-[var(--rw-well)]"
                          >
                            <Trash2 className="w-3.5 h-3.5" />
                          </button>
                        )}
                      </div>
                    </div>
                  );
                })}
              </div>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
