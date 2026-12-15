import { lazy, Suspense, useCallback, useEffect, useMemo, useRef, useState } from "react";
import { invoke } from "@tauri-apps/api/core";
import { listen } from "@tauri-apps/api/event";
import {
  ChevronDownIcon,
  ChevronLeftIcon,
  ChevronRightIcon,
  ChevronUpIcon,
  DiscIcon,
  DownloadIcon,
  ExpandIcon,
  ExploreIcon,
  FolderMusicIcon,
  GoogleGIcon,
  HeartIcon,
  HistoryIcon,
  HomeIcon,
  LyricsIcon,
  MoreHorizontalIcon,
  MusicNoteIcon,
  NextIcon,
  PaletteIcon,
  PauseIcon,
  PlayIcon,
  PlaylistIcon,
  PlugIcon,
  PrevIcon,
  QueueNextIcon,
  RepeatIcon,
  SearchIcon,
  ShareIcon,
  ShuffleIcon,
  SidebarIcon,
  SleepTimerIcon,
  SlidersIcon,
  ThumbDownIcon,
  ThumbUpIcon,
  AddToPlaylistIcon,
  TrashIcon,
  UserIcon,
  UsersIcon,
  VetroWaveLogo,
  VolumeIcon,
} from "./icons";
import { MorphGlassTabs, MorphSidebarScope } from "./MorphGlassTabs";

const AmLyricsView = lazy(() =>
  import("./AmLyricsView").then((m) => ({ default: m.AmLyricsView }))
);
import {
  DEFAULT_THEME_SETTINGS,
  extractPaletteFromDataUrl,
  hexToRgb,
  loadThemeSettings,
  saveThemeSettings,
  THEME_PRESETS,
  type GlassMode,
  type ThemePalette,
  type ThemePresetId,
  type ThemeSettings,
} from "./theme";
import type {
  ArtistPage,
  AudioSettings,
  AuthState,
  BrowsePage,
  CollectionPage,
  CommentsPage,
  HistorySection,
  HomePage,
  LibraryPage,
  LibrarySection,
  LibrarySort,
  LocalLibraryState,
  Lyrics,
  OfflineDownload,
  PlaybackSnapshot,
  PlaylistCard,
  PluginSource,
  Rating,
  RelatedPage,
  ResolvedLink,
  SearchFilter,
  SearchResults,
  SearchSuggestions,
  Shelf,
  ShelfItem,
  Thumbnail,
  Track,
  WatchNext,
} from "./types";

type Route =
  | { kind: "home" }
  | { kind: "explore" }
  | { kind: "search"; query: string; filter: SearchFilter | null }
  | { kind: "browse"; browseId: string; params: string | null; title?: string }
  | { kind: "collection"; browseId: string }
  | { kind: "artist"; browseId: string }
  | { kind: "liked" }
  | { kind: "library"; section: LibrarySection }
  | { kind: "downloads" }
  | { kind: "local" }
  | { kind: "sources" }
  | { kind: "history" };

type RepeatMode = "off" | "all" | "one";

function shuffleExcludingCurrent(tracks: Track[], current?: Track | null): Track[] {
  const rest = current ? tracks.filter((t) => t.videoId !== current.videoId) : [...tracks];
  for (let i = rest.length - 1; i > 0; i--) {
    const j = Math.floor(Math.random() * (i + 1));
    [rest[i], rest[j]] = [rest[j], rest[i]];
  }
  return current && tracks.some((t) => t.videoId === current.videoId)
    ? [current, ...rest]
    : rest;
}

const DEFAULT_AUTH: AuthState = {
  signedIn: false,
  accountId: null,
  name: null,
  handle: null,
  photo: null,
  authUser: 0,
  pageId: null,
  isPremium: null,
  channels: [],
};

const SEARCH_FILTERS: { label: string; value: SearchFilter | null }[] = [
  { label: "All", value: null },
  { label: "Songs", value: "songs" },
  { label: "Videos", value: "videos" },
  { label: "Albums", value: "albums" },
  { label: "Artists", value: "artists" },
  { label: "Playlists", value: "playlists" },
];

function bestThumb(thumbs: Thumbnail[]): string | undefined {
  if (thumbs.length === 0) return undefined;
  return thumbs[thumbs.length - 1]?.url ?? thumbs[0]?.url;
}

function formatTime(secs: number): string {
  if (!Number.isFinite(secs) || secs < 0) return "0:00";
  const total = Math.floor(secs);
  const h = Math.floor(total / 3600);
  const m = Math.floor((total % 3600) / 60);
  const s = total % 60;
  if (h > 0) {
    return `${h}:${String(m).padStart(2, "0")}:${String(s).padStart(2, "0")}`;
  }
  return `${m}:${String(s).padStart(2, "0")}`;
}

function formatRemaining(position: number, duration: number): string {
  if (!Number.isFinite(duration) || duration <= 0) return "-0:00";
  return `-${formatTime(Math.max(0, duration - position))}`;
}

function artistLine(track: Track): string {
  if (track.artists.length > 0) {
    return track.artists.map((a) => a.name).join(", ");
  }
  return track.note ?? "YouTube Music";
}

function ExploreButtonIcon({ icon }: { icon: string | null }) {
  const name = icon?.toUpperCase() ?? "";
  if (name.includes("TREND") || name.includes("CHART")) {
    return (
      <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
        <polyline points="22 7 13.5 15.5 8.5 10.5 2 17" />
        <polyline points="16 7 22 7 22 13" />
      </svg>
    );
  }
  if (name.includes("MOOD") || name.includes("TAG") || name.includes("GENRE")) {
    return (
      <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
        <circle cx="12" cy="12" r="9" />
        <path d="M8 14s1.5 2 4 2 4-2 4-2" />
        <line x1="9" y1="9" x2="9.01" y2="9" />
        <line x1="15" y1="9" x2="15.01" y2="9" />
      </svg>
    );
  }
  return (
    <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
      <path d="M12 3l1.9 4.6L18.5 9.5l-4.6 1.9L12 16l-1.9-4.6L5.5 9.5l4.6-1.9L12 3z" />
    </svg>
  );
}

function tracksFromShelf(shelf: Shelf): Track[] {
  return shelf.items
    .filter((i): i is { kind: "track"; value: Track } => i.kind === "track")
    .map((i) => i.value);
}

function getTimeGreeting(name: string): string {
  const hour = new Date().getHours();
  const base =
    hour >= 5 && hour < 12
      ? "Good morning"
      : hour >= 12 && hour < 17
      ? "Good afternoon"
      : hour >= 17 && hour < 22
      ? "Good evening"
      : "Good night";
  return name.trim() ? `${base}, ${name.trim()}` : base;
}

function AutoLoadSentinel({
  onVisible,
  loading,
  label,
}: {
  onVisible: () => void;
  loading: boolean;
  label?: string;
}) {
  const ref = useRef<HTMLDivElement | null>(null);
  const cbRef = useRef(onVisible);
  cbRef.current = onVisible;

  useEffect(() => {
    const el = ref.current;
    if (!el || loading) return;
    const observer = new IntersectionObserver(
      (entries) => {
        if (entries.some((e) => e.isIntersecting)) {
          cbRef.current();
        }
      },
      { rootMargin: "320px 0px" }
    );
    observer.observe(el);
    return () => observer.disconnect();
  }, [loading]);

  return (
    <div ref={ref} className="load-more-row auto-load-sentinel">
      {loading ? <span className="status-text">{label ?? "Loading more..."}</span> : null}
    </div>
  );
}

export default function App() {
  const [history, setHistory] = useState<Route[]>([{ kind: "home" }]);
  const [historyIdx, setHistoryIdx] = useState(0);
  const route = history[historyIdx] ?? { kind: "home" };

  const [sidebarOpen, setSidebarOpen] = useState(() => window.innerWidth >= 860);
  const [nowPlayingOpen, setNowPlayingOpen] = useState(false);
  const [nowPlayingTab, setNowPlayingTab] = useState<
    "upNext" | "lyrics" | "comments" | "related"
  >("upNext");
  const [isFullscreen, setIsFullscreen] = useState(false);
  const [volumePopoverOpen, setVolumePopoverOpen] = useState(false);
  const [themePopoverOpen, setThemePopoverOpen] = useState(false);

  const [themeSettings, setThemeSettings] = useState<ThemeSettings>(loadThemeSettings);
  const [albumPalette, setAlbumPalette] = useState<ThemePalette | null>(null);
  const [scrollY, setScrollY] = useState(0);

  const [watchNext, setWatchNext] = useState<WatchNext | null>(null);
  const [watchNextLoadedFor, setWatchNextLoadedFor] = useState<string | null>(null);
  const [lyricsData, setLyricsData] = useState<Lyrics | null>(null);
  const [lyricsLoading, setLyricsLoading] = useState(false);
  const [lyricsForVideo, setLyricsForVideo] = useState<string | null>(null);
  const [lyricsFollowPaused, setLyricsFollowPaused] = useState(false);
  const [commentsData, setCommentsData] = useState<CommentsPage | null>(null);
  const [commentsLoading, setCommentsLoading] = useState(false);
  const [relatedData, setRelatedData] = useState<RelatedPage | null>(null);
  const [relatedLoading, setRelatedLoading] = useState(false);

  const [homePage, setHomePage] = useState<HomePage | null>(null);
  const [activeChip, setActiveChip] = useState<string | null>(null);
  const [explorePage, setExplorePage] = useState<BrowsePage | null>(null);
  const [browsePage, setBrowsePage] = useState<BrowsePage | null>(null);
  const [collectionPage, setCollectionPage] = useState<CollectionPage | null>(null);
  const [artistPage, setArtistPage] = useState<ArtistPage | null>(null);

  const [auth, setAuth] = useState<AuthState>(DEFAULT_AUTH);
  const [authPopoverOpen, setAuthPopoverOpen] = useState(false);
  const [authBusy, setAuthBusy] = useState(false);
  const [likedTracks, setLikedTracks] = useState<Track[] | null>(null);
  const [libraryPage, setLibraryPage] = useState<LibraryPage | null>(null);
  const [historySections, setHistorySections] = useState<HistorySection[] | null>(null);
  const [userPlaylists, setUserPlaylists] = useState<PlaylistCard[]>([]);
  const [ratings, setRatings] = useState<Record<string, Rating>>({});
  const [subscribedChannels, setSubscribedChannels] = useState<Record<string, boolean>>({});

  const [pageLoading, setPageLoading] = useState(false);
  const [pageError, setPageError] = useState<string | null>(null);

  const [query, setQuery] = useState("");
  const [filter, setFilter] = useState<SearchFilter | null>(null);
  const [suggestions, setSuggestions] = useState<SearchSuggestions | null>(null);
  const [showSuggestions, setShowSuggestions] = useState(false);
  const [searchResults, setSearchResults] = useState<SearchResults | null>(null);

  const [contextTracks, setContextTracks] = useState<Track[]>([]);
  const [contextLabel, setContextLabel] = useState<string>("Current list");
  const [contextBrowseId, setContextBrowseId] = useState<string | null>(null);
  const [shuffleEnabled, setShuffleEnabled] = useState(false);
  const [repeatMode, setRepeatMode] = useState<RepeatMode>("off");
  const [autoContinuePlaylists, setAutoContinuePlaylists] = useState(true);
  const [backgroundPlayback, setBackgroundPlayback] = useState(true);
  const [audioSettings, setAudioSettings] = useState<AudioSettings>({
    crossfadeSecs: 4,
    crossfadeMode: "smart",
    crossfadeCurve: "equalPower",
    gaplessAlbums: true,
    automixDj: false,
    normalizeLoudness: true,
  });
  const [popoverTab, setPopoverTab] = useState<"theme" | "audio">("theme");
  const [lyricsEngine, setLyricsEngine] = useState<"am" | "lrc">("am");
  const [sleepTimerPreset, setSleepTimerPreset] = useState<
    "off" | "15" | "30" | "45" | "60" | "track" | "custom"
  >("off");
  const [customSleepMins, setCustomSleepMins] = useState("25");
  const [sleepEndsAt, setSleepEndsAt] = useState<number | null>(null);
  const [sleepRemainingSecs, setSleepRemainingSecs] = useState<number | null>(null);
  const [sleepPopoverOpen, setSleepPopoverOpen] = useState(false);
  const [npMoreSubmenu, setNpMoreSubmenu] = useState<"root" | "sleep" | "playlist">("root");
  const [npShareCopied, setNpShareCopied] = useState(false);
  const [localSavedMix, setLocalSavedMix] = useState<Record<string, string[]>>(() => {
    try {
      const raw = localStorage.getItem("vetrowave_local_playlists_v1");
      return raw ? (JSON.parse(raw) as Record<string, string[]>) : { Favorites: [] };
    } catch {
      return { Favorites: [] };
    }
  });
  const [newLocalMixName, setNewLocalMixName] = useState("");

  const [downloads, setDownloads] = useState<OfflineDownload[]>([]);
  const [downloadingIds, setDownloadingIds] = useState<Record<string, boolean>>({});
  const [localLibrary, setLocalLibrary] = useState<LocalLibraryState>({ folders: [], tracks: [] });
  const [scanningLocal, setScanningLocal] = useState(false);
  const [pluginSources, setPluginSources] = useState<PluginSource[]>([]);
  const [activePluginTracks, setActivePluginTracks] = useState<{ name: string; tracks: Track[] } | null>(null);
  const [newPluginName, setNewPluginName] = useState("");
  const [newPluginUrl, setNewPluginUrl] = useState("");
  const [newPluginKind, setNewPluginKind] = useState<"m3u" | "json_feed">("m3u");

  const [player, setPlayer] = useState<PlaybackSnapshot>({
    isPlaying: false,
    isLoading: false,
    positionSecs: 0,
    durationSecs: 0,
    volume: 0.85,
    codec: null,
    sampleRate: null,
    bitDepth: null,
    sourceKind: null,
    endedSeq: 0,
    currentTrack: null,
    error: null,
  });
  const [scrubbingSecs, setScrubbingSecs] = useState<number | null>(null);
  const unshuffledTracksRef = useRef<Track[]>([]);
  const crossfadeFiredForRef = useRef<string | null>(null);
  const advancingRef = useRef(false);
  const autoLoadLockRef = useRef(false);
  const currentTrackRef = useRef<Track | null>(null);
  currentTrackRef.current = player.currentTrack;
  const currentDurationRef = useRef(0);
  currentDurationRef.current = player.durationSecs;
  const watchNextRef = useRef<WatchNext | null>(null);
  watchNextRef.current = watchNext;
  const lyricsReqIdRef = useRef(0);
  const [queueToast, setQueueToast] = useState<string | null>(null);
  const toastTimerRef = useRef<number | null>(null);
  const [dragQueueIdx, setDragQueueIdx] = useState<number | null>(null);
  const [dragOverQueueIdx, setDragOverQueueIdx] = useState<number | null>(null);
  const queueListRef = useRef<HTMLDivElement | null>(null);
  const skipNextQueueClickRef = useRef(false);
  const [trackMenu, setTrackMenu] = useState<{
    track: Track;
    top: number;
    left: number;
    submenu: "root" | "playlist";
  } | null>(null);
  const trackMenuRef = useRef<HTMLDivElement | null>(null);
  const [onboarding, setOnboarding] = useState<{
    completed: boolean;
    step: "name" | "signin";
    name: string;
  }>(() => {
    try {
      const raw = localStorage.getItem("vetrowave_onboarding_v1");
      if (raw) {
        const parsed = JSON.parse(raw) as { completed?: boolean; name?: string };
        return {
          completed: Boolean(parsed.completed),
          step: "name",
          name: parsed.name ?? "",
        };
      }
    } catch {
      // ignore storage errors
    }
    return { completed: false, step: "name", name: "" };
  });
  const [greetingTick, setGreetingTick] = useState(0);
  const finishOnboarding = useCallback((nameValue: string) => {
    const clean = nameValue.trim();
    try {
      localStorage.setItem(
        "vetrowave_onboarding_v1",
        JSON.stringify({ completed: true, name: clean })
      );
    } catch {
      // ignore storage errors
    }
    setOnboarding({ completed: true, step: "name", name: clean });
  }, []);

  const lastVolumeRef = useRef(0.85);
  const searchInputRef = useRef<HTMLInputElement | null>(null);
  const searchBoxRef = useRef<HTMLDivElement | null>(null);
  const volBoxRef = useRef<HTMLDivElement | null>(null);
  const themeBoxRef = useRef<HTMLDivElement | null>(null);
  const authBoxRef = useRef<HTMLDivElement | null>(null);
  const sleepBoxRef = useRef<HTMLDivElement | null>(null);
  const scrollViewRef = useRef<HTMLElement | null>(null);
  const lyricsListRef = useRef<HTMLDivElement | null>(null);
  const activeLyricRef = useRef<HTMLButtonElement | null>(null);
  const lyricsPauseTimerRef = useRef<number | null>(null);

  const navigate = useCallback(
    (next: Route) => {
      setHistory((prev) => [...prev.slice(0, historyIdx + 1), next]);
      setHistoryIdx((i) => i + 1);
      setNowPlayingOpen(false);
      setShowSuggestions(false);
      setScrollY(0);
      if (scrollViewRef.current) {
        scrollViewRef.current.scrollTop = 0;
      }
    },
    [historyIdx]
  );

  const canGoBack = historyIdx > 0;
  const canGoForward = historyIdx < history.length - 1;

  const goBack = useCallback(() => {
    if (canGoBack) setHistoryIdx((i) => i - 1);
  }, [canGoBack]);

  const goForward = useCallback(() => {
    if (canGoForward) setHistoryIdx((i) => i + 1);
  }, [canGoForward]);

  const loadHome = useCallback(async (chipParams: string | null = null) => {
    setPageLoading(true);
    setPageError(null);
    setActiveChip(chipParams);
    try {
      const data = await invoke<HomePage>("home", { chipParams });
      setHomePage(data);
    } catch (err) {
      setPageError(String(err));
    } finally {
      setPageLoading(false);
    }
  }, []);

  const loadMoreHome = async () => {
    if (!homePage?.continuation || pageLoading || autoLoadLockRef.current) return;
    autoLoadLockRef.current = true;
    setPageLoading(true);
    try {
      const more = await invoke<HomePage>("home_continuation", {
        token: homePage.continuation,
      });
      setHomePage((prev) =>
        prev
          ? {
              ...prev,
              shelves: [...prev.shelves, ...more.shelves],
              continuation: more.continuation,
            }
          : more
      );
    } catch (err) {
      setPageError(String(err));
    } finally {
      autoLoadLockRef.current = false;
      setPageLoading(false);
    }
  };

  useEffect(() => {
    let cancelled = false;
    const loadRoute = async () => {
      setPageError(null);
      if (route.kind === "home") {
        if (!homePage) {
          await loadHome(activeChip);
        }
        return;
      }
      setPageLoading(true);
      try {
        if (route.kind === "explore") {
          const data = await invoke<BrowsePage>("browse", {
            browseId: "FEmusic_explore",
            params: null,
          });
          if (!cancelled) setExplorePage(data);
        } else if (route.kind === "browse") {
          const data = await invoke<BrowsePage>("browse", {
            browseId: route.browseId,
            params: route.params,
          });
          if (!cancelled) setBrowsePage(data);
        } else if (route.kind === "collection") {
          const data = await invoke<CollectionPage>("collection", {
            browseId: route.browseId,
          });
          if (!cancelled) setCollectionPage(data);
        } else if (route.kind === "artist") {
          const data = await invoke<ArtistPage>("artist", {
            browseId: route.browseId,
          });
          if (!cancelled) setArtistPage(data);
        } else if (route.kind === "search") {
          const data = await invoke<SearchResults>("search", {
            query: route.query,
            filter: route.filter,
          });
          if (!cancelled) setSearchResults(data);
        } else if (route.kind === "liked") {
          const data = await invoke<Track[]>("liked_songs");
          if (!cancelled) {
            setLikedTracks(data);
            setRatings((prev) => {
              const next = { ...prev };
              for (const t of data) next[t.videoId] = "like";
              return next;
            });
          }
        } else if (route.kind === "library") {
          const data = await invoke<LibraryPage>("library", {
            section: route.section,
            sort: null,
          });
          if (!cancelled) setLibraryPage(data);
        } else if (route.kind === "history") {
          const data = await invoke<HistorySection[]>("history");
          if (!cancelled) setHistorySections(data);
        }
      } catch (err) {
        if (!cancelled) setPageError(String(err));
      } finally {
        if (!cancelled) setPageLoading(false);
      }
    };
    loadRoute();
    return () => {
      cancelled = true;
    };
  }, [route, homePage, activeChip, loadHome]);

  useEffect(() => {
    invoke<AuthState>("auth_state")
      .then(setAuth)
      .catch(() => {});
    const unlistenAuthPromise = listen<AuthState>("auth-changed", (event) => {
      setAuth(event.payload);
      setAuthBusy(false);
      if (event.payload.signedIn) {
        setOnboarding((prev) => {
          if (prev.completed || prev.step !== "signin") return prev;
          const clean = prev.name.trim() || event.payload.name || "";
          try {
            localStorage.setItem(
              "vetrowave_onboarding_v1",
              JSON.stringify({ completed: true, name: clean })
            );
          } catch {
            // ignore storage errors
          }
          return { completed: true, step: "name", name: clean };
        });
      }
      setHomePage(null);
      setLikedTracks(null);
      setLibraryPage(null);
      setHistorySections(null);
      if (!event.payload.signedIn) {
        setUserPlaylists([]);
      }
    });
    invoke<PlaybackSnapshot>("player_state")
      .then(setPlayer)
      .catch(() => {});
    invoke<AudioSettings>("get_audio_settings")
      .then(setAudioSettings)
      .catch(() => {});
    invoke<boolean>("get_background_playback")
      .then(setBackgroundPlayback)
      .catch(() => {});
    invoke<OfflineDownload[]>("list_downloads")
      .then(setDownloads)
      .catch(() => {});
    invoke<LocalLibraryState>("get_local_library")
      .then(setLocalLibrary)
      .catch(() => {});
    invoke<PluginSource[]>("list_plugin_sources")
      .then(setPluginSources)
      .catch(() => {});
    const unlistenPromise = listen<PlaybackSnapshot>("player-state", (event) => {
      setPlayer(event.payload);
    });
    return () => {
      unlistenAuthPromise.then((unlisten) => unlisten());
      unlistenPromise.then((unlisten) => unlisten());
    };
  }, []);

  useEffect(() => {
    if (!auth.signedIn) {
      setUserPlaylists([]);
      return;
    }
    let cancelled = false;
    invoke<PlaylistCard[]>("user_playlists")
      .then((list) => {
        if (!cancelled) setUserPlaylists(list);
      })
      .catch(() => {});
    return () => {
      cancelled = true;
    };
  }, [auth.signedIn, auth.pageId]);

  useEffect(() => {
    const id = window.setInterval(() => setGreetingTick((t) => t + 1), 60000);
    return () => window.clearInterval(id);
  }, []);

  useEffect(() => {
    const onDocClick = (e: MouseEvent) => {
      const target = e.target as Node;
      if (searchBoxRef.current && !searchBoxRef.current.contains(target)) {
        setShowSuggestions(false);
      }
      if (volBoxRef.current && !volBoxRef.current.contains(target)) {
        setVolumePopoverOpen(false);
      }
      if (themeBoxRef.current && !themeBoxRef.current.contains(target)) {
        setThemePopoverOpen(false);
      }
      if (authBoxRef.current && !authBoxRef.current.contains(target)) {
        setAuthPopoverOpen(false);
      }
      if (sleepBoxRef.current && !sleepBoxRef.current.contains(target)) {
        setSleepPopoverOpen(false);
        setNpMoreSubmenu("root");
      }
      if (trackMenuRef.current && !trackMenuRef.current.contains(target)) {
        setTrackMenu(null);
      }
    };
    document.addEventListener("mousedown", onDocClick);
    return () => document.removeEventListener("mousedown", onDocClick);
  }, []);

  useEffect(() => {
    const trimmed = query.trim();
    if (!trimmed) {
      setSuggestions(null);
      return;
    }
    const timer = window.setTimeout(async () => {
      try {
        const s = await invoke<SearchSuggestions>("search_suggestions", { input: trimmed });
        setSuggestions(s);
      } catch {
        setSuggestions(null);
      }
    }, 220);
    return () => window.clearTimeout(timer);
  }, [query]);

  const playTrack = useCallback(
    async (
      track: Track,
      list?: Track[],
      label?: string,
      browseIdOverride?: string | null,
      sameAlbum = false
    ) => {
      if (list && list.length > 0) {
        unshuffledTracksRef.current = list;
        const ordered = shuffleEnabled ? shuffleExcludingCurrent(list, track) : list;
        setContextTracks(ordered);
        if (label) setContextLabel(label);
        if (browseIdOverride !== undefined) {
          setContextBrowseId(browseIdOverride);
        } else if (route.kind === "collection") {
          setContextBrowseId(route.browseId);
        } else {
          setContextBrowseId(null);
        }
      }
      crossfadeFiredForRef.current = null;
      try {
        const snap = await invoke<PlaybackSnapshot>("play_track", {
          track,
          sameAlbum,
        });
        setPlayer(snap);
      } catch (err) {
        setPlayer((p) => ({ ...p, error: String(err) }));
      }
    },
    [shuffleEnabled, route]
  );

  const playShuffled = useCallback(
    (list: Track[], label: string, browseId: string | null = null) => {
      if (list.length === 0) return;
      unshuffledTracksRef.current = list;
      setShuffleEnabled(true);
      const shuffled = shuffleExcludingCurrent(list, null);
      setContextTracks(shuffled);
      setContextLabel(label);
      setContextBrowseId(browseId);
      playTrack(shuffled[0]);
    },
    [playTrack]
  );

  const toggleShuffle = useCallback(() => {
    setShuffleEnabled((prev) => {
      const next = !prev;
      if (next) {
        const base =
          unshuffledTracksRef.current.length > 0 ? unshuffledTracksRef.current : contextTracks;
        unshuffledTracksRef.current = base;
        if (base.length > 1) {
          setContextTracks(shuffleExcludingCurrent(base, player.currentTrack));
        }
      } else if (unshuffledTracksRef.current.length > 0) {
        setContextTracks(unshuffledTracksRef.current);
      }
      return next;
    });
  }, [contextTracks, player.currentTrack]);

  const showToast = useCallback((msg: string) => {
    setQueueToast(msg);
    if (toastTimerRef.current !== null) {
      window.clearTimeout(toastTimerRef.current);
    }
    toastTimerRef.current = window.setTimeout(() => {
      setQueueToast(null);
      toastTimerRef.current = null;
    }, 2200);
  }, []);

  const playNextInQueue = useCallback(
    (track: Track) => {
      const current = currentTrackRef.current;
      if (!current) {
        playTrack(track, [track], "Up Next");
        showToast(`Playing ${track.title}`);
        return;
      }
      if (current.videoId === track.videoId) {
        showToast("Already playing now");
        return;
      }
      setContextTracks((prev) => {
        const base =
          prev.length > 0
            ? prev
            : watchNextRef.current?.queue && watchNextRef.current.queue.length > 0
            ? watchNextRef.current.queue
            : [current];
        const activeIdx = base.findIndex((x) => x.videoId === current.videoId);
        const withoutDup = base.filter(
          (x, i) => x.videoId !== track.videoId || i === activeIdx
        );
        const insertAt =
          activeIdx >= 0
            ? withoutDup.findIndex((x) => x.videoId === current.videoId) + 1
            : 1;
        const next = [...withoutDup];
        next.splice(Math.min(insertAt, next.length), 0, track);
        return next;
      });
      showToast(`Playing next: ${track.title}`);
    },
    [playTrack, showToast]
  );

  const addToQueue = useCallback(
    (track: Track) => {
      const current = currentTrackRef.current;
      if (!current) {
        playTrack(track, [track], "Up Next");
        showToast(`Playing ${track.title}`);
        return;
      }
      setContextTracks((prev) => {
        const base =
          prev.length > 0
            ? prev
            : watchNextRef.current?.queue && watchNextRef.current.queue.length > 0
            ? watchNextRef.current.queue
            : [current];
        if (base.some((x) => x.videoId === track.videoId)) {
          return base;
        }
        return [...base, track];
      });
      showToast(`Added to queue: ${track.title}`);
    },
    [playTrack, showToast]
  );

  const openTrackMenu = useCallback((e: React.MouseEvent<HTMLButtonElement>, track: Track) => {
    e.stopPropagation();
    const r = e.currentTarget.getBoundingClientRect();
    const menuWidth = 248;
    const menuHeight = 350;
    const left = Math.max(12, Math.min(r.right - menuWidth, window.innerWidth - menuWidth - 12));
    const top =
      r.bottom + 8 + menuHeight > window.innerHeight
        ? Math.max(12, r.top - menuHeight - 6)
        : r.bottom + 6;
    setTrackMenu((prev) =>
      prev?.track.videoId === track.videoId ? null : { track, top, left, submenu: "root" }
    );
  }, []);

  const reorderQueue = useCallback(
    (fromIdx: number, toIdx: number, sourceList: Track[]) => {
      if (fromIdx === toIdx || fromIdx < 0 || toIdx < 0) return;
      if (fromIdx >= sourceList.length || toIdx >= sourceList.length) return;
      const next = [...sourceList];
      const [moved] = next.splice(fromIdx, 1);
      if (!moved) return;
      next.splice(toIdx, 0, moved);
      setContextTracks(next);
    },
    []
  );

  const cycleRepeat = useCallback(() => {
    setRepeatMode((prev) => (prev === "off" ? "all" : prev === "all" ? "one" : "off"));
  }, []);

  const updateAudioSettings = useCallback(async (patch: Partial<AudioSettings>) => {
    setAudioSettings((prev) => {
      const merged = { ...prev, ...patch };
      invoke<AudioSettings>("set_audio_settings", { settings: merged }).catch(() => {});
      return merged;
    });
  }, []);

  const toggleBackgroundMode = useCallback(async (enabled: boolean) => {
    setBackgroundPlayback(enabled);
    await invoke<boolean>("set_background_playback", { enabled }).catch(() => {});
  }, []);

  const togglePlay = useCallback(async () => {
    if (!player.currentTrack) return;
    const snap = await invoke<PlaybackSnapshot>("toggle_play");
    setPlayer(snap);
  }, [player.currentTrack]);

  const commitSeek = useCallback(async (seconds: number) => {
    setScrubbingSecs(null);
    const snap = await invoke<PlaybackSnapshot>("seek_playback", { seconds });
    setPlayer(snap);
  }, []);

  const selectSleepTimer = useCallback(
    (preset: "off" | "15" | "30" | "45" | "60" | "track" | "custom", customMinsOverride?: number) => {
      setSleepTimerPreset(preset);
      if (preset === "off" || preset === "track") {
        setSleepEndsAt(null);
        setSleepRemainingSecs(null);
        return;
      }
      const mins =
        preset === "custom"
          ? Math.max(1, Math.min(720, Math.round(customMinsOverride ?? (Number(customSleepMins) || 25))))
          : Number(preset);
      const endsAt = Date.now() + mins * 60_000;
      setSleepEndsAt(endsAt);
      setSleepRemainingSecs(mins * 60);
    },
    [customSleepMins]
  );

  useEffect(() => {
    if (sleepEndsAt === null) {
      setSleepRemainingSecs(null);
      return;
    }
    const tick = () => {
      const rem = Math.max(0, Math.ceil((sleepEndsAt - Date.now()) / 1000));
      setSleepRemainingSecs(rem);
      if (rem <= 0) {
        setSleepEndsAt(null);
        setSleepTimerPreset("off");
        setSleepRemainingSecs(null);
        invoke<PlaybackSnapshot>("pause_playback").then(setPlayer).catch(() => {});
      }
    };
    tick();
    const id = window.setInterval(tick, 1000);
    return () => window.clearInterval(id);
  }, [sleepEndsAt]);

  const continueFromNextPlaylist = useCallback(
    async (lastTrack: Track) => {
      const seen = new Set(contextTracks.map((t) => t.videoId));
      seen.add(lastTrack.videoId);
      const collectFresh = (items: Track[]): Track[] => {
        const out: Track[] = [];
        for (const t of items) {
          if (!seen.has(t.videoId)) {
            seen.add(t.videoId);
            out.push(t);
          }
        }
        return out;
      };

      let radioBatch: Track[] = [];
      let relatedLabel = "Related Songs & Radio";

      // 1. Always try Related / WatchNext tracks for the finished album or recommendation
      if (!lastTrack.videoId.startsWith("local:") && !lastTrack.videoId.startsWith("stream:")) {
        try {
          const wn = await invoke<WatchNext>("watch_next", { videoId: lastTrack.videoId });
          radioBatch = collectFresh(wn.queue);
          if (radioBatch.length < 4 && wn.relatedId) {
            try {
              const rel = await invoke<RelatedPage>("related_page", { browseId: wn.relatedId });
              const shelfTracks: Track[] = [];
              const relPlaylists: PlaylistCard[] = [];
              for (const s of rel.shelves) {
                for (const it of s.items) {
                  if (it.kind === "track") shelfTracks.push(it.value);
                  else if (it.kind === "playlist") relPlaylists.push(it.value);
                }
              }
              radioBatch.push(...collectFresh(shelfTracks));
              if (radioBatch.length < 4 && relPlaylists.length > 0) {
                const col = await invoke<CollectionPage>("collection", {
                  browseId: relPlaylists[0].browseId,
                });
                radioBatch.push(...collectFresh(col.tracks));
              }
            } catch {
              // continue to Home / playlist fallback
            }
          }
        } catch {
          // continue to Home / playlist fallback
        }
      }

      // 2. Gather tracks across other Home / Explore recommendation shelves (Music videos, Quick picks, etc.)
      if (radioBatch.length < 4) {
        const homeRecs: Track[] = [];
        const grabTracks = (shelves?: Shelf[]) => {
          if (!shelves) return;
          for (const s of shelves) {
            for (const it of s.items) {
              if (it.kind === "track") homeRecs.push(it.value);
            }
          }
        };
        grabTracks(homePage?.shelves);
        grabTracks(explorePage?.shelves);
        radioBatch.push(...collectFresh(homeRecs));
      }

      if (radioBatch.length > 0) {
        const nextFirst = radioBatch[0];
        const expanded = [...contextTracks, ...radioBatch];
        await playTrack(nextFirst, expanded, relatedLabel, contextBrowseId, false);
        return true;
      }

      // 3. Cycle to a different playlist from User Library / Home / Explore mixes
      const pool: PlaylistCard[] = [...userPlaylists];
      const pushShelfPlaylists = (shelves?: Shelf[]) => {
        if (!shelves) return;
        for (const s of shelves) {
          for (const it of s.items) {
            if (it.kind === "playlist" && !pool.some((p) => p.browseId === it.value.browseId)) {
              pool.push(it.value);
            }
          }
        }
      };
      pushShelfPlaylists(homePage?.shelves);
      pushShelfPlaylists(explorePage?.shelves);

      if (pool.length > 0) {
        const curIdx = contextBrowseId
          ? pool.findIndex((p) => p.browseId === contextBrowseId)
          : -1;
        for (let offset = 1; offset <= pool.length; offset++) {
          const candidate = pool[(curIdx + offset) % pool.length];
          if (candidate.browseId === contextBrowseId && pool.length > 1) continue;
          try {
            const col = await invoke<CollectionPage>("collection", {
              browseId: candidate.browseId,
            });
            const nextPlTracks = collectFresh(col.tracks);
            const list = nextPlTracks.length > 0 ? nextPlTracks : col.tracks;
            if (list.length > 0) {
              await playTrack(list[0], list, col.title, candidate.browseId, false);
              return true;
            }
          } catch {
            // Try next playlist
          }
        }
      }

      return false;
    },
    [contextTracks, userPlaylists, homePage, explorePage, contextBrowseId, playTrack]
  );

  const stepTrack = useCallback(
    async (delta: -1 | 1, fromAutoEnd = false) => {
      const current = player.currentTrack;
      if (!current) return;
      if (fromAutoEnd && sleepTimerPreset === "track") {
        setSleepTimerPreset("off");
        setSleepRemainingSecs(null);
        await invoke<PlaybackSnapshot>("pause_playback").then(setPlayer).catch(() => {});
        return;
      }
      if (!fromAutoEnd && delta === -1 && player.positionSecs > 3) {
        commitSeek(0);
        return;
      }
      if (fromAutoEnd && repeatMode === "one") {
        await commitSeek(0);
        await invoke<PlaybackSnapshot>("resume_playback").then(setPlayer).catch(() => {});
        return;
      }
      const idx = contextTracks.findIndex((t) => t.videoId === current.videoId);
      const nextIdx = idx === -1 ? (delta === 1 ? 0 : -1) : idx + delta;
      if (nextIdx >= 0 && nextIdx < contextTracks.length) {
        const next = contextTracks[nextIdx];
        const sameAlbum = Boolean(
          next.album?.name &&
            current.album?.name &&
            next.album.name === current.album.name
        );
        await playTrack(next, undefined, undefined, undefined, sameAlbum);
        return;
      }
      if (delta === 1 && repeatMode === "all" && contextTracks.length > 0) {
        await playTrack(contextTracks[0]);
        return;
      }
      if (delta === 1 && autoContinuePlaylists && !advancingRef.current) {
        advancingRef.current = true;
        try {
          await continueFromNextPlaylist(current);
        } finally {
          advancingRef.current = false;
        }
      }
    },
    [
      player.currentTrack,
      player.positionSecs,
      repeatMode,
      contextTracks,
      autoContinuePlaylists,
      sleepTimerPreset,
      commitSeek,
      playTrack,
      continueFromNextPlaylist,
    ]
  );

  const stepTrackRef = useRef(stepTrack);
  stepTrackRef.current = stepTrack;

  useEffect(() => {
    const unlistenEnded = listen("track-ended", () => {
      stepTrackRef.current(1, true);
    });
    const unlistenTray = listen<number>("tray-step", (event) => {
      stepTrackRef.current(event.payload < 0 ? -1 : 1, false);
    });
    return () => {
      unlistenEnded.then((fn) => fn());
      unlistenTray.then((fn) => fn());
    };
  }, []);

  useEffect(() => {
    const cur = player.currentTrack;
    if (!cur || !player.isPlaying || player.isLoading) return;
    const effectiveFade = audioSettings.automixDj
      ? Math.max(audioSettings.crossfadeSecs, 7)
      : audioSettings.crossfadeSecs;
    if (effectiveFade <= 0.25 || player.durationSecs <= 12) return;
    const remaining = player.durationSecs - player.positionSecs;
    if (remaining > 0.2 && remaining <= effectiveFade && crossfadeFiredForRef.current !== cur.videoId) {
      crossfadeFiredForRef.current = cur.videoId;
      stepTrack(1, true);
    }
  }, [
    player.currentTrack,
    player.isPlaying,
    player.isLoading,
    player.positionSecs,
    player.durationSecs,
    audioSettings.crossfadeSecs,
    audioSettings.automixDj,
    stepTrack,
  ]);

  const closeNowPlaying = useCallback(() => {
    setNowPlayingOpen(false);
    if (isFullscreen) {
      invoke<boolean>("toggle_fullscreen")
        .then(setIsFullscreen)
        .catch(() => {});
    }
  }, [isFullscreen]);

  const toggleFullscreen = useCallback(async () => {
    try {
      const next = await invoke<boolean>("toggle_fullscreen");
      setIsFullscreen(next);
    } catch {
      // ignore if unsupported
    }
  }, []);

  const openArtistProfile = useCallback(
    async (artistName: string, browseId?: string | null) => {
      if (browseId) {
        closeNowPlaying();
        navigate({ kind: "artist", browseId });
        return;
      }
      const clean = artistName.split(/[&,•·]/)[0]?.trim();
      if (!clean) return;
      try {
        const res = await invoke<SearchResults>("search", {
          query: clean,
          filter: "artists",
        });
        const hit =
          res.topResult?.kind === "artist"
            ? res.topResult.value
            : res.sections.flatMap((s) => s.items).find((it) => it.kind === "artist")?.value;
        if (hit) {
          closeNowPlaying();
          navigate({ kind: "artist", browseId: hit.browseId });
        }
      } catch {
        // ignore search lookup errors
      }
    },
    [closeNowPlaying, navigate]
  );

  useEffect(() => {
    const onKeyDown = (e: KeyboardEvent) => {
      const tag = (e.target as HTMLElement | null)?.tagName;
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === "f") {
        e.preventDefault();
        setSidebarOpen(true);
        setTimeout(() => searchInputRef.current?.focus(), 30);
        return;
      }
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === "s") {
        e.preventDefault();
        setSidebarOpen((v) => !v);
        return;
      }
      if (e.key === "F11") {
        e.preventDefault();
        toggleFullscreen();
        return;
      }
      if (e.key === "Escape") {
        if (trackMenu) {
          setTrackMenu(null);
          return;
        }
        if (nowPlayingOpen) {
          closeNowPlaying();
          return;
        }
      }
      if (e.code === "Space" && tag !== "INPUT" && tag !== "TEXTAREA") {
        e.preventDefault();
        togglePlay();
      }
    };
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, [togglePlay, toggleFullscreen, closeNowPlaying, nowPlayingOpen, player.currentTrack]);

  const changeVolume = async (vol: number) => {
    if (vol > 0) lastVolumeRef.current = vol;
    const snap = await invoke<PlaybackSnapshot>("set_volume", { volume: vol });
    setPlayer(snap);
  };

  const openItem = (item: ShelfItem, shelfTracks?: Track[], shelfTitle?: string) => {
    if (item.kind === "track") {
      playTrack(item.value, shelfTracks, shelfTitle);
    } else if (item.kind === "album" || item.kind === "playlist") {
      navigate({ kind: "collection", browseId: item.value.browseId });
    } else if (item.kind === "artist") {
      navigate({ kind: "artist", browseId: item.value.browseId });
    } else if (item.kind === "button") {
      navigate({
        kind: "browse",
        browseId: item.value.browseId,
        params: item.value.params,
        title: item.value.title,
      });
    }
  };

  const loadMoreSearch = async () => {
    if (!searchResults?.continuation || pageLoading || autoLoadLockRef.current) return;
    autoLoadLockRef.current = true;
    setPageLoading(true);
    try {
      const more = await invoke<SearchResults>("search_continuation", {
        token: searchResults.continuation,
      });
      setSearchResults((prev) => {
        if (!prev) return more;
        const extra = more.sections.flatMap((s) => s.items);
        const sections = [...prev.sections];
        if (sections.length > 0 && extra.length > 0) {
          sections[sections.length - 1] = {
            ...sections[sections.length - 1],
            items: [...sections[sections.length - 1].items, ...extra],
          };
        }
        return { ...prev, sections, continuation: more.continuation };
      });
    } catch (err) {
      setPageError(String(err));
    } finally {
      autoLoadLockRef.current = false;
      setPageLoading(false);
    }
  };

  const loadMoreCollection = async () => {
    if (!collectionPage?.continuation || pageLoading || autoLoadLockRef.current) return;
    autoLoadLockRef.current = true;
    setPageLoading(true);
    try {
      const [moreTracks, nextToken] = await invoke<[Track[], string | null]>(
        "collection_continuation",
        { token: collectionPage.continuation }
      );
      setCollectionPage((prev) =>
        prev
          ? {
              ...prev,
              tracks: [...prev.tracks, ...moreTracks],
              continuation: nextToken,
            }
          : prev
      );
    } catch (err) {
      setPageError(String(err));
    } finally {
      autoLoadLockRef.current = false;
      setPageLoading(false);
    }
  };

  const openSignIn = async () => {
    setPageError(null);
    setAuthBusy(true);
    try {
      await invoke("open_sign_in_window");
    } catch (err) {
      setPageError(String(err));
    } finally {
      setAuthBusy(false);
    }
  };

  const handleSignOut = async () => {
    setAuthPopoverOpen(false);
    setAuthBusy(true);
    try {
      const next = await invoke<AuthState>("sign_out");
      setAuth(next);
    } catch (err) {
      setPageError(String(err));
    } finally {
      setAuthBusy(false);
    }
  };

  const handleSwitchChannel = async (pageId: string | null) => {
    setAuthBusy(true);
    setAuthPopoverOpen(false);
    try {
      const next = await invoke<AuthState>("switch_brand_channel", { pageId });
      setAuth(next);
    } catch (err) {
      setPageError(String(err));
    } finally {
      setAuthBusy(false);
    }
  };

  const handleSortLibrary = async (section: LibrarySection, sort: LibrarySort) => {
    setPageLoading(true);
    setPageError(null);
    try {
      const page = await invoke<LibraryPage>("library", { section, sort });
      setLibraryPage(page);
    } catch (err) {
      setPageError(String(err));
    } finally {
      setPageLoading(false);
    }
  };

  const loadMoreLibrary = async () => {
    if (!libraryPage?.continuation || pageLoading || autoLoadLockRef.current) return;
    autoLoadLockRef.current = true;
    setPageLoading(true);
    try {
      const more = await invoke<LibraryPage>("library_continuation", {
        token: libraryPage.continuation,
      });
      setLibraryPage((prev) =>
        prev
          ? {
              ...prev,
              items: [...prev.items, ...more.items],
              continuation: more.continuation,
            }
          : more
      );
    } catch (err) {
      setPageError(String(err));
    } finally {
      autoLoadLockRef.current = false;
      setPageLoading(false);
    }
  };

  const handleRemoveHistory = async (feedbackToken: string) => {
    try {
      await invoke("remove_from_history", { feedbackToken });
      setHistorySections((prev) =>
        prev
          ? prev
              .map((sec) => ({
                ...sec,
                items: sec.items.filter((i) => i.feedbackToken !== feedbackToken),
              }))
              .filter((sec) => sec.items.length > 0)
          : prev
      );
    } catch (err) {
      setPageError(String(err));
    }
  };

  const handleRate = async (videoId: string, desired: "like" | "dislike") => {
    if (!auth.signedIn) {
      await openSignIn();
      return;
    }
    const current = ratings[videoId] ?? "indifferent";
    const next: Rating = current === desired ? "indifferent" : desired;
    setRatings((prev) => ({ ...prev, [videoId]: next }));
    try {
      await invoke("rate_song", { videoId, rating: next });
    } catch (err) {
      setRatings((prev) => ({ ...prev, [videoId]: current }));
      setPageError(String(err));
    }
  };

  const handleSubscribe = async (channelId: string) => {
    if (!auth.signedIn) {
      await openSignIn();
      return;
    }
    const currently = subscribedChannels[channelId] ?? false;
    const next = !currently;
    setSubscribedChannels((prev) => ({ ...prev, [channelId]: next }));
    try {
      await invoke("subscribe_channel", { channelId, subscribed: next });
    } catch (err) {
      setSubscribedChannels((prev) => ({ ...prev, [channelId]: currently }));
      setPageError(String(err));
    }
  };

  const handleDownloadOffline = async (track: Track) => {
    if (track.videoId.startsWith("local:") || track.videoId.startsWith("stream:")) return;
    setDownloadingIds((prev) => ({ ...prev, [track.videoId]: true }));
    try {
      await invoke<OfflineDownload>("download_track", { track });
      const fresh = await invoke<OfflineDownload[]>("list_downloads");
      setDownloads(fresh);
    } catch (err) {
      setPageError(String(err));
    } finally {
      setDownloadingIds((prev) => ({ ...prev, [track.videoId]: false }));
    }
  };

  const handleRemoveDownload = async (videoId: string) => {
    try {
      const fresh = await invoke<OfflineDownload[]>("remove_download", { videoId });
      setDownloads(fresh);
    } catch (err) {
      setPageError(String(err));
    }
  };

  const handleScanLocal = async () => {
    setScanningLocal(true);
    try {
      const next = await invoke<LocalLibraryState>("scan_local_library");
      setLocalLibrary(next);
    } catch (err) {
      setPageError(String(err));
    } finally {
      setScanningLocal(false);
    }
  };

  const handlePickLocalFolder = async () => {
    try {
      const picked = await invoke<string | null>("pick_local_folder");
      if (!picked) return;
      setScanningLocal(true);
      const next = await invoke<LocalLibraryState>("add_local_folder", { path: picked });
      setLocalLibrary(next);
    } catch (err) {
      setPageError(String(err));
    } finally {
      setScanningLocal(false);
    }
  };

  const handleRemoveLocalFolder = async (folderPath: string) => {
    setScanningLocal(true);
    try {
      const next = await invoke<LocalLibraryState>("remove_local_folder", { path: folderPath });
      setLocalLibrary(next);
    } catch (err) {
      setPageError(String(err));
    } finally {
      setScanningLocal(false);
    }
  };

  const handleAddPluginSource = async () => {
    if (!newPluginName.trim() || !newPluginUrl.trim()) return;
    try {
      const list = await invoke<PluginSource[]>("add_plugin_source", {
        name: newPluginName.trim(),
        url: newPluginUrl.trim(),
        kind: newPluginKind,
        description: `${newPluginKind.toUpperCase()} pluggable audio source`,
      });
      setPluginSources(list);
      setNewPluginName("");
      setNewPluginUrl("");
    } catch (err) {
      setPageError(String(err));
    }
  };

  const handleTogglePluginSource = async (id: string, enabled: boolean) => {
    try {
      const list = await invoke<PluginSource[]>("toggle_plugin_source", { id, enabled });
      setPluginSources(list);
    } catch (err) {
      setPageError(String(err));
    }
  };

  const handleRemovePluginSource = async (id: string) => {
    try {
      const list = await invoke<PluginSource[]>("remove_plugin_source", { id });
      setPluginSources(list);
    } catch (err) {
      setPageError(String(err));
    }
  };

  const handleOpenPluginSource = async (src: PluginSource) => {
    if (src.id === "local-hires") {
      navigate({ kind: "local" });
      return;
    }
    if (src.id === "offline-vault") {
      navigate({ kind: "downloads" });
      return;
    }
    if (src.id === "ytm") {
      navigate({ kind: "home" });
      return;
    }
    setPageLoading(true);
    setPageError(null);
    try {
      const tracks = await invoke<Track[]>("fetch_plugin_tracks", { sourceId: src.id });
      setActivePluginTracks({ name: src.name, tracks });
    } catch (err) {
      setPageError(String(err));
    } finally {
      setPageLoading(false);
    }
  };

  const activeArtwork = useMemo(
    () => (player.currentTrack ? bestThumb(player.currentTrack.thumbnails) : undefined),
    [player.currentTrack]
  );

  const smallestArtwork = useMemo(
    () =>
      player.currentTrack
        ? player.currentTrack.thumbnails[0]?.url ?? activeArtwork
        : undefined,
    [player.currentTrack, activeArtwork]
  );

  // Save theme settings whenever changed
  useEffect(() => {
    saveThemeSettings(themeSettings);
  }, [themeSettings]);

  // Extract dynamic palette from the current track's cover when dynamic mode is active
  useEffect(() => {
    const wantsAlbumArt =
      themeSettings.followAlbumArt || themeSettings.presetId === "album-art";
    if (!wantsAlbumArt || !smallestArtwork) {
      if (!smallestArtwork) setAlbumPalette(null);
      return;
    }
    let cancelled = false;
    invoke<string>("fetch_thumbnail_data_url", { url: smallestArtwork })
      .then((dataUrl) => extractPaletteFromDataUrl(dataUrl))
      .then((palette) => {
        if (!cancelled) setAlbumPalette(palette);
      })
      .catch(() => {
        // fallback cleanly to current preset if thumbnail fetch fails
      });
    return () => {
      cancelled = true;
    };
  }, [smallestArtwork, themeSettings.followAlbumArt, themeSettings.presetId]);

  const effectivePalette: ThemePalette = useMemo(() => {
    const dynamicActive =
      (themeSettings.followAlbumArt || themeSettings.presetId === "album-art") &&
      albumPalette !== null;
    if (dynamicActive && albumPalette) {
      return albumPalette;
    }
    if (themeSettings.presetId === "custom") {
      return {
        primary: themeSettings.customPrimary,
        secondary: themeSettings.customSecondary,
        deep: themeSettings.customDeep,
        mode: themeSettings.customMode ?? "dark",
      };
    }
    return (
      THEME_PRESETS.find((p) => p.id === themeSettings.presetId)?.palette ??
      THEME_PRESETS[0].palette
    );
  }, [themeSettings, albumPalette]);

  // Load WatchNext tabs (Up Next, Lyrics ID, Comments token, Related ID) when current track changes
  useEffect(() => {
    const vid = player.currentTrack?.videoId;
    lyricsReqIdRef.current += 1;
    setWatchNext(null);
    setWatchNextLoadedFor(null);
    setLyricsData(null);
    setLyricsLoading(false);
    setLyricsForVideo(null);
    setLyricsFollowPaused(false);
    setCommentsData(null);
    setRelatedData(null);
    if (!vid) return;
    let cancelled = false;
    invoke<WatchNext>("watch_next", { videoId: vid })
      .then((wn) => {
        if (!cancelled) {
          setWatchNext(wn);
          setWatchNextLoadedFor(vid);
        }
      })
      .catch(() => {
        if (!cancelled) setWatchNextLoadedFor(vid);
      });
    return () => {
      cancelled = true;
    };
  }, [player.currentTrack?.videoId]);

  useEffect(() => {
    const track = currentTrackRef.current;
    if (!track) return;
    if (lyricsForVideo === track.videoId) return;
    if (watchNextLoadedFor !== track.videoId) return;
    if (!nowPlayingOpen && nowPlayingTab !== "lyrics") return;

    const reqId = ++lyricsReqIdRef.current;
    const targetVideoId = track.videoId;
    setLyricsLoading(true);
    invoke<Lyrics | null>("ytm_lyrics", {
      browseId: watchNextRef.current?.lyricsId ?? null,
      title: track.title,
      artist: artistLine(track),
      album: track.album?.name ?? null,
      duration:
        currentDurationRef.current > 0 ? currentDurationRef.current : track.duration,
    })
      .then((res) => {
        if (lyricsReqIdRef.current === reqId) {
          setLyricsData(res);
          setLyricsForVideo(targetVideoId);
        }
      })
      .catch(() => {
        if (lyricsReqIdRef.current === reqId) {
          setLyricsForVideo(targetVideoId);
        }
      })
      .finally(() => {
        if (lyricsReqIdRef.current === reqId) {
          setLyricsLoading(false);
        }
      });
  }, [
    player.currentTrack?.videoId,
    watchNextLoadedFor,
    lyricsForVideo,
    nowPlayingOpen,
    nowPlayingTab,
  ]);

  useEffect(() => {
    if (
      !nowPlayingOpen ||
      nowPlayingTab !== "comments" ||
      !watchNext?.commentsToken ||
      commentsData
    ) {
      return;
    }
    let cancelled = false;
    setCommentsLoading(true);
    invoke<CommentsPage>("comments_page", { token: watchNext.commentsToken })
      .then((res) => {
        if (!cancelled) setCommentsData(res);
      })
      .catch(() => {})
      .finally(() => {
        if (!cancelled) setCommentsLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [nowPlayingOpen, nowPlayingTab, watchNext?.commentsToken, commentsData]);

  useEffect(() => {
    if (!nowPlayingOpen || nowPlayingTab !== "related" || !watchNext?.relatedId || relatedData) {
      return;
    }
    let cancelled = false;
    setRelatedLoading(true);
    invoke<RelatedPage>("related_page", { browseId: watchNext.relatedId })
      .then((res) => {
        if (!cancelled) setRelatedData(res);
      })
      .catch(() => {})
      .finally(() => {
        if (!cancelled) setRelatedLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [nowPlayingOpen, nowPlayingTab, watchNext?.relatedId, relatedData]);

  const rootThemeStyle = useMemo(() => {
    const p = hexToRgb(effectivePalette.primary);
    const s = hexToRgb(effectivePalette.secondary);
    const d = hexToRgb(effectivePalette.deep);
    const isLight = effectivePalette.mode === "light";
    const glassMode: GlassMode =
      themeSettings.liquidGlass === false
        ? "off"
        : themeSettings.glassMode ?? "frosted";
    const clarity = themeSettings.glassClarity / 100;
    const opacity = (themeSettings.glassOpacity ?? 28) / 100;
    const blurPx =
      glassMode === "off"
        ? 0
        : glassMode === "clear"
        ? Math.max(8, Math.round(16 - clarity * 6))
        : Math.round(36 - clarity * 8);
    const tintAlpha =
      glassMode === "clear"
        ? (isLight ? 0.14 + opacity * 0.28 : opacity * 0.16).toFixed(3)
        : (isLight ? 0.34 + opacity * 0.42 : 0.18 + opacity * 0.32).toFixed(3);
    return {
      "--theme-primary": effectivePalette.primary,
      "--theme-secondary": effectivePalette.secondary,
      "--theme-deep": effectivePalette.deep,
      "--theme-primary-rgb": `${p.r}, ${p.g}, ${p.b}`,
      "--theme-secondary-rgb": `${s.r}, ${s.g}, ${s.b}`,
      "--theme-deep-rgb": `${d.r}, ${d.g}, ${d.b}`,
      "--glass-blur": `${blurPx}px`,
      "--glass-tint-alpha": tintAlpha,
    } as React.CSSProperties;
  }, [
    effectivePalette,
    themeSettings.glassClarity,
    themeSettings.glassOpacity,
    themeSettings.glassMode,
    themeSettings.liquidGlass,
  ]);

  const activePlayerStyle: "toolbar" | "floating" | "sidebar" = useMemo(() => {
    const pref = themeSettings.playerStyle ?? "auto";
    if (pref !== "auto") return pref;
    if (scrollY >= 260) {
      return sidebarOpen ? "sidebar" : "floating";
    }
    if (scrollY >= 80) {
      return "floating";
    }
    return "toolbar";
  }, [themeSettings.playerStyle, scrollY, sidebarOpen]);

  const activeLyricsIdx = useMemo(() => {
    if (!lyricsData?.isSynced) return -1;
    const pos = (scrubbingSecs ?? player.positionSecs) + 0.15;
    let found = -1;
    for (let i = 0; i < lyricsData.lines.length; i++) {
      const start = lyricsData.lines[i].start;
      if (start != null && start <= pos) {
        found = i;
      }
    }
    return found;
  }, [lyricsData, scrubbingSecs, player.positionSecs]);

  const scrollLyricsToActive = useCallback(() => {
    const container = lyricsListRef.current;
    const el = activeLyricRef.current;
    if (!container || !el) return;
    const targetTop = el.offsetTop - container.clientHeight * 0.42 + el.clientHeight * 0.5;
    container.scrollTo({ top: Math.max(0, targetTop), behavior: "smooth" });
  }, []);

  useEffect(() => {
    if (!nowPlayingOpen || nowPlayingTab !== "lyrics") return;
    if (lyricsFollowPaused || activeLyricsIdx < 0) return;
    scrollLyricsToActive();
  }, [activeLyricsIdx, nowPlayingOpen, nowPlayingTab, lyricsFollowPaused, scrollLyricsToActive]);

  const pauseLyricsAutoScroll = () => {
    setLyricsFollowPaused(true);
    if (lyricsPauseTimerRef.current != null) {
      window.clearTimeout(lyricsPauseTimerRef.current);
    }
    lyricsPauseTimerRef.current = window.setTimeout(() => {
      setLyricsFollowPaused(false);
    }, 4500);
  };

  const playFromLyric = async (secs: number) => {
    setLyricsFollowPaused(false);
    if (lyricsPauseTimerRef.current != null) {
      window.clearTimeout(lyricsPauseTimerRef.current);
      lyricsPauseTimerRef.current = null;
    }
    setScrubbingSecs(null);
    try {
      const snap = await invoke<PlaybackSnapshot>("seek_playback", { seconds: secs });
      setPlayer(snap);
      if (!snap.isPlaying) {
        const resumed = await invoke<PlaybackSnapshot>("resume_playback");
        setPlayer(resumed);
      }
    } catch {
      // ignore transient errors
    }
  };

  const selectPreset = (id: ThemePresetId) => {
    const preset = THEME_PRESETS.find((p) => p.id === id);
    setThemeSettings((prev) => ({
      ...prev,
      presetId: id,
      followAlbumArt: id === "album-art" ? true : prev.followAlbumArt && id !== "custom" ? false : prev.followAlbumArt,
      ...(preset
        ? {
            customPrimary: preset.palette.primary,
            customSecondary: preset.palette.secondary,
            customDeep: preset.palette.deep,
            customMode: preset.palette.mode,
          }
        : {}),
    }));
  };

  const displayPosition = scrubbingSecs ?? player.positionSecs;
  const maxDuration = Math.max(player.durationSecs, 1);
  const progressPct =
    player.durationSecs > 0
      ? Math.min(100, Math.max(0, (displayPosition / player.durationSecs) * 100))
      : 0;

  const renderTrackTile = (
    t: Track,
    list: Track[],
    listLabel: string,
    indexBadge?: number
  ) => {
    const active = player.currentTrack?.videoId === t.videoId;
    return (
      <div
        key={`${t.videoId}-${indexBadge ?? ""}-${t.title}`}
        role="button"
        tabIndex={0}
        className={`track-tile ${active ? "active" : ""}`}
        onClick={() => playTrack(t, list, listLabel)}
        onKeyDown={(e) => {
          if (e.key === "Enter" || e.key === " ") {
            e.preventDefault();
            playTrack(t, list, listLabel);
          }
        }}
      >
        {indexBadge != null && <span className="tile-rank">{indexBadge}</span>}
        <div className="tile-thumb">
          {bestThumb(t.thumbnails) ? (
            <img src={bestThumb(t.thumbnails)} alt="" loading="lazy" />
          ) : (
            <div className="thumb-placeholder" />
          )}
        </div>
        <div className="tile-meta">
          <div className="tile-title">
            <span>{t.title}</span>
            {t.isExplicit && <span className="badge">E</span>}
          </div>
          <div className="tile-sub">
            {t.artists.length > 0 ? (
              t.artists.map((a, idx) => (
                <span key={`${a.name}-${idx}`}>
                  {idx > 0 ? ", " : ""}
                  <span
                    role="link"
                    tabIndex={-1}
                    className="artist-inline-link"
                    onClick={(e) => {
                      e.stopPropagation();
                      openArtistProfile(a.name, a.browseId);
                    }}
                  >
                    {a.name}
                  </span>
                </span>
              ))
            ) : (
              artistLine(t)
            )}
            {t.album ? ` • ${t.album.name}` : ""}
          </div>
        </div>
        <button
          type="button"
          className={`tile-next-btn ${
            trackMenu?.track.videoId === t.videoId ? "menu-open" : ""
          }`}
          title="Track options"
          onClick={(e) => openTrackMenu(e, t)}
        >
          <MoreHorizontalIcon size={14} />
        </button>
        {t.duration != null && (
          <span className="tile-dur">{formatTime(t.duration)}</span>
        )}
      </div>
    );
  };

  const renderCard = (item: ShelfItem, idx: number, shelfTracks: Track[], title?: string) => {
    if (item.kind === "track") {
      const t = item.value;
      const active = player.currentTrack?.videoId === t.videoId;
      return (
        <div
          key={`${t.videoId}-${idx}`}
          role="button"
          tabIndex={0}
          className={`media-card ${active ? "active" : ""}`}
          onClick={() => playTrack(t, shelfTracks, title)}
          onKeyDown={(e) => {
            if (e.key === "Enter" || e.key === " ") {
              e.preventDefault();
              playTrack(t, shelfTracks, title);
            }
          }}
        >
          <div className={`media-art ${t.isVideo ? "wide" : ""}`}>
            {bestThumb(t.thumbnails) && (
              <img src={bestThumb(t.thumbnails)} alt="" loading="lazy" />
            )}
            <button
              type="button"
              className={`card-next-btn ${
                trackMenu?.track.videoId === t.videoId ? "menu-open" : ""
              }`}
              title="Track options"
              onClick={(e) => openTrackMenu(e, t)}
            >
              <MoreHorizontalIcon size={14} />
            </button>
          </div>
          <div className="media-title">{t.title}</div>
          <div className="media-sub">{artistLine(t)}</div>
        </div>
      );
    }
    if (item.kind === "album") {
      const a = item.value;
      return (
        <button
          key={`${a.browseId}-${idx}`}
          type="button"
          className="media-card"
          onClick={() => openItem(item)}
        >
          <div className="media-art">
            {bestThumb(a.thumbnails) && (
              <img src={bestThumb(a.thumbnails)} alt="" loading="lazy" />
            )}
          </div>
          <div className="media-title">{a.title}</div>
          <div className="media-sub">{a.subtitle || "Album"}</div>
        </button>
      );
    }
    if (item.kind === "playlist") {
      const p = item.value;
      return (
        <button
          key={`${p.browseId}-${idx}`}
          type="button"
          className="media-card"
          onClick={() => openItem(item)}
        >
          <div className="media-art">
            {bestThumb(p.thumbnails) && (
              <img src={bestThumb(p.thumbnails)} alt="" loading="lazy" />
            )}
          </div>
          <div className="media-title">{p.title}</div>
          <div className="media-sub">{p.subtitle || "Playlist"}</div>
        </button>
      );
    }
    if (item.kind === "artist") {
      const a = item.value;
      return (
        <button
          key={`${a.browseId}-${idx}`}
          type="button"
          className="media-card"
          onClick={() => openItem(item)}
        >
          <div className="media-art round">
            {bestThumb(a.thumbnails) && (
              <img src={bestThumb(a.thumbnails)} alt="" loading="lazy" />
            )}
          </div>
          <div className="media-title">{a.name}</div>
          <div className="media-sub">{a.subtitle || "Artist"}</div>
        </button>
      );
    }
    return null;
  };

  const renderShelf = (shelf: Shelf, idx: number, numbered = false) => {
    const allButtons = shelf.items.every((i) => i.kind === "button");
    if (allButtons) {
      return (
        <div key={idx} className="shelf">
          {shelf.title && <h2>{shelf.title}</h2>}
          <div className="explore-buttons">
            {shelf.items.map((item, i) => {
              if (item.kind !== "button") return null;
              const b = item.value;
              return (
                <button
                  key={`${b.browseId}-${i}`}
                  type="button"
                  className="explore-tile"
                  onClick={() => openItem(item)}
                >
                  <span className="explore-tile-icon">
                    <ExploreButtonIcon icon={b.icon} />
                  </span>
                  <span>{b.title}</span>
                </button>
              );
            })}
          </div>
        </div>
      );
    }

    const tracks = tracksFromShelf(shelf);
    const mostlyTracks =
      tracks.length > 0 && tracks.length >= Math.ceil(shelf.items.length * 0.6);
    const shelfLabel = shelf.title ?? "YouTube Music";

    if (mostlyTracks) {
      return (
        <div key={idx} className="shelf">
          <div className="shelf-head">
            {shelf.title && <h2>{shelf.title}</h2>}
            <div className="shelf-actions">
              {tracks.length > 1 && (
                <button
                  type="button"
                  className="coral-pill"
                  onClick={() => playTrack(tracks[0], tracks, shelfLabel)}
                >
                  <PlayIcon size={12} />
                  <span>Play all</span>
                </button>
              )}
              {shelf.seeAll && (
                <button
                  type="button"
                  className="glass-pill-sm"
                  onClick={() =>
                    navigate({
                      kind: "browse",
                      browseId: shelf.seeAll!.browseId,
                      params: shelf.seeAll!.params,
                      title: shelf.title ?? undefined,
                    })
                  }
                >
                  See all
                </button>
              )}
            </div>
          </div>
          <div className={numbered ? "track-grid-2" : "track-grid-3"}>
            {shelf.items.map((item, i) =>
              item.kind === "track"
                ? renderTrackTile(
                    item.value,
                    tracks,
                    shelfLabel,
                    numbered ? i + 1 : undefined
                  )
                : null
            )}
          </div>
        </div>
      );
    }

    return (
      <div key={idx} className="shelf">
        <div className="shelf-head">
          {shelf.title && <h2>{shelf.title}</h2>}
          {shelf.seeAll && (
            <button
              type="button"
              className="glass-pill-sm"
              onClick={() =>
                navigate({
                  kind: "browse",
                  browseId: shelf.seeAll!.browseId,
                  params: shelf.seeAll!.params,
                  title: shelf.title ?? undefined,
                })
              }
            >
              See all
            </button>
          )}
        </div>
        <div className="carousel">
          {shelf.items.map((item, i) => renderCard(item, i, tracks, shelfLabel))}
        </div>
      </div>
    );
  };

  const activeGlassMode: GlassMode =
    themeSettings.liquidGlass === false ? "off" : themeSettings.glassMode ?? "frosted";

  return (
    <div
      className="app-root"
      data-theme-mode={effectivePalette.mode}
      data-theme-preset={
        themeSettings.followAlbumArt || themeSettings.presetId === "album-art"
          ? "album-art"
          : themeSettings.presetId
      }
      data-glass={activeGlassMode}
      style={rootThemeStyle}
    >
      <div className="wallpaper-rays" />
      <div className="top-wash" />
      {/* Dynamic / Theme Ambient Backdrop */}
      {activeArtwork && (themeSettings.followAlbumArt || themeSettings.presetId === "album-art") && (
        <div
          className="ambient-backdrop"
          style={{ backgroundImage: `url(${activeArtwork})` }}
        />
      )}
      <div className="ambient-scrim" />

      <div className={`shell-frame ${sidebarOpen ? "with-sidebar" : "no-sidebar"}`}>
        {/* Smooth Collapsible Liquid Glass Sidebar */}
        <aside className={`glass-sidebar ${sidebarOpen ? "open" : "collapsed"}`}>
            <div className="sidebar-brand">
              <VetroWaveLogo size={20} />
              <span className="sidebar-brand-name">VetroWave</span>
              <span className="sidebar-brand-ver">v1.0</span>
            </div>
            <div className="search-wrap" ref={searchBoxRef}>
              <form
                className="sidebar-search"
                onSubmit={async (e) => {
                  e.preventDefault();
                  const trimmed = query.trim();
                  if (!trimmed) return;
                  if (trimmed.includes("youtube.com") || trimmed.includes("youtu.be")) {
                    try {
                      const link = await invoke<ResolvedLink | null>("resolve_youtube_link", {
                        input: trimmed,
                      });
                      if (link?.track) {
                        await playTrack(link.track, [link.track], "YouTube link");
                        if (link.startSecs && link.startSecs > 0) {
                          window.setTimeout(() => commitSeek(link.startSecs!), 600);
                        }
                        setShowSuggestions(false);
                        return;
                      }
                      if (link?.listId) {
                        navigate({ kind: "collection", browseId: link.listId });
                        return;
                      }
                    } catch {
                      // fall through to search
                    }
                  }
                  navigate({ kind: "search", query: trimmed, filter });
                }}
              >
                <SearchIcon />
                <input
                  ref={searchInputRef}
                  type="search"
                  placeholder="Songs, albums, artists"
                  value={query}
                  onFocus={() => setShowSuggestions(true)}
                  onChange={(e) => {
                    setQuery(e.target.value);
                    setShowSuggestions(true);
                  }}
                />
                <kbd className="kbd-hint">Ctrl+F</kbd>
              </form>

              {showSuggestions &&
                suggestions &&
                (suggestions.queries.length > 0 || suggestions.hits.length > 0) && (
                  <div className="suggestions-popover glass-panel">
                    {suggestions.queries.map((q) => (
                      <button
                        key={q}
                        type="button"
                        className="suggestion-query"
                        onClick={() => {
                          setQuery(q);
                          navigate({ kind: "search", query: q, filter });
                        }}
                      >
                        <SearchIcon />
                        <span>{q}</span>
                      </button>
                    ))}
                    {suggestions.hits.map((hit, idx) => {
                      if (hit.kind === "track") {
                        const t = hit.value;
                        return renderTrackTile(t, [t], "Search suggestions");
                      }
                      if (hit.kind === "artist") {
                        const a = hit.value;
                        return (
                          <button
                            key={`${a.browseId}-${idx}`}
                            type="button"
                            className="track-tile"
                            onClick={() => openItem(hit)}
                          >
                            <div className="tile-thumb round">
                              {bestThumb(a.thumbnails) && (
                                <img src={bestThumb(a.thumbnails)} alt="" />
                              )}
                            </div>
                            <div className="tile-meta">
                              <div className="tile-title">{a.name}</div>
                              <div className="tile-sub">Artist</div>
                            </div>
                          </button>
                        );
                      }
                      if (hit.kind === "album" || hit.kind === "playlist") {
                        const item = hit.value;
                        return (
                          <button
                            key={`${item.browseId}-${idx}`}
                            type="button"
                            className="track-tile"
                            onClick={() => openItem(hit)}
                          >
                            <div className="tile-thumb">
                              {bestThumb(item.thumbnails) && (
                                <img src={bestThumb(item.thumbnails)} alt="" />
                              )}
                            </div>
                            <div className="tile-meta">
                              <div className="tile-title">{item.title}</div>
                              <div className="tile-sub">{item.subtitle}</div>
                            </div>
                          </button>
                        );
                      }
                      return null;
                    })}
                  </div>
                )}
            </div>

            <MorphSidebarScope
              activeKey={
                route.kind === "library"
                  ? `lib-${route.section}`
                  : route.kind === "collection"
                  ? `col-${route.browseId}`
                  : route.kind
              }
            >
              <nav className="sidebar-nav">
                <button
                  type="button"
                  className={`sidebar-item ${route.kind === "home" ? "active" : ""}`}
                  onClick={() => navigate({ kind: "home" })}
                >
                  <HomeIcon />
                  <span>Home</span>
                </button>
                <button
                  type="button"
                  className={`sidebar-item ${route.kind === "explore" ? "active" : ""}`}
                  onClick={() => navigate({ kind: "explore" })}
                >
                  <ExploreIcon />
                  <span>Explore</span>
                </button>
              </nav>

              <div className="sidebar-section-label">Library</div>
              <nav className="sidebar-nav">
                <button
                  type="button"
                  className={`sidebar-item ${route.kind === "liked" ? "active" : ""}`}
                  onClick={() => navigate({ kind: "liked" })}
                >
                  <HeartIcon />
                  <span>Liked songs</span>
                </button>
                <button
                  type="button"
                  className={`sidebar-item ${
                    route.kind === "library" && route.section === "albums" ? "active" : ""
                  }`}
                  onClick={() => navigate({ kind: "library", section: "albums" })}
                >
                  <DiscIcon />
                  <span>Albums</span>
                </button>
                <button
                  type="button"
                  className={`sidebar-item ${
                    route.kind === "library" && route.section === "artists" ? "active" : ""
                  }`}
                  onClick={() => navigate({ kind: "library", section: "artists" })}
                >
                  <UsersIcon />
                  <span>Artists</span>
                </button>
                <button
                  type="button"
                  className={`sidebar-item ${route.kind === "downloads" ? "active" : ""}`}
                  onClick={() => navigate({ kind: "downloads" })}
                >
                  <DownloadIcon />
                  <span>Downloads</span>
                </button>
                <button
                  type="button"
                  className={`sidebar-item ${route.kind === "local" ? "active" : ""}`}
                  onClick={() => navigate({ kind: "local" })}
                >
                  <FolderMusicIcon />
                  <span>Local Hi-Res</span>
                </button>
                <button
                  type="button"
                  className={`sidebar-item ${route.kind === "sources" ? "active" : ""}`}
                  onClick={() => navigate({ kind: "sources" })}
                >
                  <PlugIcon />
                  <span>Sources</span>
                </button>
                <button
                  type="button"
                  className={`sidebar-item ${route.kind === "history" ? "active" : ""}`}
                  onClick={() => navigate({ kind: "history" })}
                >
                  <HistoryIcon />
                  <span>History</span>
                </button>
              </nav>

              {auth.signedIn ? (
                <>
                  <div className="sidebar-section-label">Playlists</div>
                  <div className="sidebar-playlists">
                    {userPlaylists.map((pl) => (
                      <button
                        key={pl.browseId}
                        type="button"
                        className={`sidebar-item sidebar-playlist-item ${
                          route.kind === "collection" && route.browseId === pl.browseId ? "active" : ""
                        }`}
                        onClick={() => navigate({ kind: "collection", browseId: pl.browseId })}
                        title={pl.title}
                      >
                        <PlaylistIcon />
                        <span className="sidebar-pl-title">{pl.title}</span>
                      </button>
                    ))}
                    {userPlaylists.length === 0 && (
                      <div className="sidebar-note">No saved playlists yet.</div>
                    )}
                  </div>
                </>
              ) : (
                <div className="sidebar-signin-card">
                  <div className="sidebar-note">
                    Sign in with Google to load your library, liked songs, playlists, and history.
                  </div>
                  <button
                    type="button"
                    className="coral-pill sidebar-signin-btn"
                    disabled={authBusy}
                    onClick={openSignIn}
                  >
                    <UserIcon />
                    <span>{authBusy ? "Opening..." : "Sign in"}</span>
                  </button>
                </div>
              )}
            </MorphSidebarScope>

            <div className={`card-player p-side ${activePlayerStyle === "sidebar" ? "is-visible" : ""}`}>
                <div className="card-player-top">
                  <button
                    type="button"
                    className="card-player-meta-btn"
                    onClick={() => player.currentTrack && setNowPlayingOpen(true)}
                  >
                    {activeArtwork ? (
                      <img className="card-player-art" src={activeArtwork} alt="" />
                    ) : (
                      <div className="card-player-art placeholder">
                        <MusicNoteIcon />
                      </div>
                    )}
                    <div className="card-player-text">
                      <div className="capsule-title">
                        {player.currentTrack ? player.currentTrack.title : "Not Playing"}
                      </div>
                      <div className="capsule-sub">
                        {player.currentTrack ? artistLine(player.currentTrack) : "Pick a song"}
                      </div>
                    </div>
                  </button>
                  {player.currentTrack && (
                    <button
                      type="button"
                      className={`icon-btn cluster-like-btn ${
                        ratings[player.currentTrack.videoId] === "like" ? "liked-active" : ""
                      }`}
                      onClick={() => handleRate(player.currentTrack!.videoId, "like")}
                      title="Like song"
                    >
                      <ThumbUpIcon
                        filled={ratings[player.currentTrack.videoId] === "like"}
                        size={14}
                      />
                    </button>
                  )}
                </div>
                <div className="card-player-progress">
                  <span>{formatTime(displayPosition)}</span>
                  <div className="card-progress-bar">
                    <div
                      className="card-progress-fill"
                      style={{ width: `${progressPct}%` }}
                    />
                  </div>
                  <span>{formatRemaining(displayPosition, player.durationSecs)}</span>
                </div>
                <div className="card-player-ctrls">
                  <button
                    type="button"
                    className="icon-btn"
                    disabled={!player.currentTrack}
                    onClick={() => stepTrack(-1)}
                    title="Previous"
                  >
                    <PrevIcon size={14} />
                  </button>
                  <button
                    type="button"
                    className="card-play-btn"
                    disabled={!player.currentTrack}
                    onClick={togglePlay}
                    title="Play / Pause"
                  >
                    {player.isPlaying ? <PauseIcon size={15} /> : <PlayIcon size={15} />}
                  </button>
                  <button
                    type="button"
                    className="icon-btn"
                    disabled={!player.currentTrack}
                    onClick={() => stepTrack(1)}
                    title="Next"
                  >
                    <NextIcon size={14} />
                  </button>
                </div>
                <div className="card-player-utils">
                  <button
                    type="button"
                    className="icon-btn"
                    disabled={!player.currentTrack}
                    onClick={() => {
                      setNowPlayingTab("lyrics");
                      setNowPlayingOpen(true);
                    }}
                    title="Lyrics"
                  >
                    <LyricsIcon />
                  </button>
                  <button
                    type="button"
                    className="icon-btn"
                    disabled={!player.currentTrack}
                    onClick={() => {
                      setNowPlayingTab("upNext");
                      setNowPlayingOpen(true);
                    }}
                    title="Up Next"
                  >
                    <PlaylistIcon />
                  </button>
                  <button
                    type="button"
                    className="icon-btn"
                    onClick={() =>
                      changeVolume(player.volume > 0 ? 0 : lastVolumeRef.current || 0.85)
                    }
                    title="Mute / Unmute"
                  >
                    <VolumeIcon muted={player.volume === 0} />
                  </button>
                  <button
                    type="button"
                    className="icon-btn"
                    disabled={!player.currentTrack}
                    onClick={() => setNowPlayingOpen(true)}
                    title="Open Now Playing"
                  >
                    <ExpandIcon />
                  </button>
                </div>
              </div>

            <div className="sidebar-footer">
              <span className="status-pill">
                {auth.signedIn
                  ? `${onboarding.name.trim() || auth.name || "Signed in"}${
                      auth.isPremium ? " • Premium" : ""
                    }`
                  : onboarding.name.trim() || "Guest"}
                {" • "}
                {player.currentTrack ? (player.isPlaying ? "Playing" : "Paused") : "Ready"}
              </span>
            </div>
          </aside>

        {/* Main Content Area with Floating Glass Top Bar */}
        <div className={`main-column player-mode-${activePlayerStyle}`}>
          <div className="topblur" />
          <header className="floating-topbar">
            <div className="toolbar-left">
              <button
                type="button"
                className="glass-circle"
                title="Toggle sidebar (Ctrl+S)"
                onClick={() => setSidebarOpen((v) => !v)}
              >
                <SidebarIcon />
              </button>
              <div className="glass-group nav-arrows">
                <button
                  type="button"
                  className="icon-btn"
                  disabled={!canGoBack}
                  onClick={goBack}
                  title="Back"
                >
                  <ChevronLeftIcon />
                </button>
                <button
                  type="button"
                  className="icon-btn"
                  disabled={!canGoForward}
                  onClick={goForward}
                  title="Forward"
                >
                  <ChevronRightIcon />
                </button>
              </div>
            </div>

            {/* Apple-style Clear / Frosted Liquid Glass Clustered Player Bar */}
            <div className={`player-cluster p-toolbar ${activePlayerStyle === "toolbar" ? "is-visible" : "docked-away"}`}>
              <div className="glass-capsule cluster-transport">
                <button
                  type="button"
                  className={`icon-btn ${shuffleEnabled ? "ctrl-active" : ""}`}
                  onClick={toggleShuffle}
                  title={shuffleEnabled ? "Shuffle On" : "Shuffle Off"}
                >
                  <ShuffleIcon size={13} />
                </button>
                <button
                  type="button"
                  className="icon-btn"
                  disabled={!player.currentTrack}
                  onClick={() => stepTrack(-1)}
                  title="Previous"
                >
                  <PrevIcon size={14} />
                </button>
                <button
                  type="button"
                  className="icon-btn play-inline"
                  disabled={!player.currentTrack}
                  onClick={togglePlay}
                  title="Play / Pause (Space)"
                >
                  {player.isPlaying ? <PauseIcon size={15} /> : <PlayIcon size={15} />}
                </button>
                <button
                  type="button"
                  className="icon-btn"
                  disabled={!player.currentTrack}
                  onClick={() => stepTrack(1)}
                  title="Next"
                >
                  <NextIcon size={14} />
                </button>
                <button
                  type="button"
                  className={`icon-btn repeat-btn ${repeatMode !== "off" ? "ctrl-active" : ""}`}
                  onClick={cycleRepeat}
                  title={`Repeat: ${repeatMode}`}
                >
                  <RepeatIcon size={13} />
                  {repeatMode === "one" && <span className="repeat-one-badge">1</span>}
                </button>
              </div>

              <div className="glass-capsule cluster-now">
                {activeArtwork && (
                  <span
                    className="capsule-art-glow"
                    style={{ backgroundImage: `url(${activeArtwork})` }}
                  />
                )}
                <button
                  type="button"
                  className="cluster-now-main"
                  onClick={() => player.currentTrack && setNowPlayingOpen(true)}
                  title={player.currentTrack ? "Open Now Playing" : undefined}
                >
                  {activeArtwork ? (
                    <img className="capsule-art" src={activeArtwork} alt="" />
                  ) : (
                    <div className="capsule-art placeholder">
                      <MusicNoteIcon />
                    </div>
                  )}
                  <div className="capsule-text">
                    <div className="capsule-title">
                      {player.currentTrack ? player.currentTrack.title : "Not Playing"}
                    </div>
                    <div className="capsule-sub">
                      {player.error
                        ? player.error
                        : player.isLoading
                        ? "Loading stream..."
                        : player.currentTrack
                        ? `${artistLine(player.currentTrack)}${
                            player.currentTrack.album
                              ? ` — ${player.currentTrack.album.name}`
                              : ""
                          }`
                        : "Pick a song to play"}
                    </div>
                  </div>
                </button>
                {player.currentTrack ? (
                  <button
                    type="button"
                    className={`icon-btn cluster-like-btn ${
                      ratings[player.currentTrack.videoId] === "like" ? "liked-active" : ""
                    }`}
                    onClick={() => handleRate(player.currentTrack!.videoId, "like")}
                    title={
                      ratings[player.currentTrack.videoId] === "like"
                        ? "Remove like"
                        : "Like song"
                    }
                  >
                    <ThumbUpIcon
                      filled={ratings[player.currentTrack.videoId] === "like"}
                      size={14}
                    />
                  </button>
                ) : (
                  <span className="capsule-spacer" />
                )}
                {player.currentTrack && (
                  <div className="capsule-progress-track">
                    <div
                      className="capsule-progress-fill"
                      style={{ width: `${progressPct}%` }}
                    />
                  </div>
                )}
              </div>

              <div className="glass-capsule cluster-actions" ref={volBoxRef}>
                <button
                  type="button"
                  className="icon-btn"
                  disabled={!player.currentTrack}
                  onClick={() => {
                    setNowPlayingTab("lyrics");
                    setNowPlayingOpen(true);
                  }}
                  title="Lyrics"
                >
                  <LyricsIcon />
                </button>
                <button
                  type="button"
                  className="icon-btn"
                  disabled={!player.currentTrack}
                  onClick={() => {
                    setNowPlayingTab("upNext");
                    setNowPlayingOpen(true);
                  }}
                  title="Up Next"
                >
                  <PlaylistIcon />
                </button>
                <button
                  type="button"
                  className="icon-btn"
                  onClick={() => setVolumePopoverOpen((v) => !v)}
                  title="Volume"
                >
                  <VolumeIcon muted={player.volume === 0} />
                </button>
                <button
                  type="button"
                  className="icon-btn"
                  disabled={!player.currentTrack}
                  onClick={() => setNowPlayingOpen(true)}
                  title="Open Now Playing"
                >
                  <ExpandIcon />
                </button>

                {volumePopoverOpen && (
                  <div className="volume-popover glass-panel">
                    <button
                      type="button"
                      className="icon-btn"
                      onClick={() =>
                        changeVolume(player.volume > 0 ? 0 : lastVolumeRef.current || 0.85)
                      }
                    >
                      <VolumeIcon muted={player.volume === 0} />
                    </button>
                    <input
                      type="range"
                      min={0}
                      max={1}
                      step={0.01}
                      value={player.volume}
                      onChange={(e) => changeVolume(Number(e.target.value))}
                    />
                    <span className="vol-label">{Math.round(player.volume * 100)}%</span>
                  </div>
                )}
              </div>
            </div>

            <div className="toolbar-right">
              <div className="theme-box" ref={themeBoxRef}>
                <button
                  type="button"
                  className="glass-circle"
                  onClick={() => {
                    if (themePopoverOpen && popoverTab === "audio") {
                      setPopoverTab("theme");
                    } else {
                      setPopoverTab("theme");
                      setThemePopoverOpen((v) => !v);
                    }
                  }}
                  title="Theme & Colors"
                >
                  <PaletteIcon />
                </button>
                <button
                  type="button"
                  className={`glass-circle repeat-btn ${
                    sleepTimerPreset !== "off" ? "ctrl-active" : ""
                  }`}
                  onClick={() => {
                    if (themePopoverOpen && popoverTab === "audio") {
                      setThemePopoverOpen(false);
                    } else {
                      setPopoverTab("audio");
                      setThemePopoverOpen(true);
                    }
                  }}
                  title={
                    sleepRemainingSecs !== null
                      ? `Audio & Mix · Sleep timer ${formatTime(sleepRemainingSecs)}`
                      : sleepTimerPreset === "track"
                      ? "Audio & Mix · Pausing after current song"
                      : "Audio, Crossfade, Sleep Timer & Automix DJ"
                  }
                >
                  <SlidersIcon />
                  {sleepTimerPreset !== "off" && <span className="sleep-dot" />}
                </button>

                {themePopoverOpen && (
                  <div className="theme-popover glass-panel">
                    <div className="theme-pop-head">
                      <span>{popoverTab === "theme" ? "Appearance" : "Audio & Mix"}</span>
                      <button
                        type="button"
                        className="theme-reset-btn"
                        onClick={() => {
                          if (popoverTab === "theme") {
                            setThemeSettings(DEFAULT_THEME_SETTINGS);
                          } else {
                            updateAudioSettings({
                              crossfadeSecs: 4,
                              crossfadeMode: "smart",
                              crossfadeCurve: "equalPower",
                              gaplessAlbums: true,
                              automixDj: false,
                              normalizeLoudness: true,
                            });
                          }
                        }}
                      >
                        Reset
                      </button>
                    </div>

                    <MorphGlassTabs
                      className="theme-mode-pills morph-capsule-strip"
                      itemClassName="theme-mode-pill"
                      value={popoverTab}
                      options={[
                        { id: "theme", label: "Appearance" },
                        { id: "audio", label: "Audio & Mix" },
                      ]}
                      onChange={(t) => setPopoverTab(t)}
                    />

                    {popoverTab === "audio" ? (
                      <div className="audio-settings-pane">
                        <div className="theme-clarity-row">
                          <span>Crossfade ({audioSettings.crossfadeSecs.toFixed(0)}s)</span>
                          <input
                            type="range"
                            min={0}
                            max={12}
                            step={1}
                            value={audioSettings.crossfadeSecs}
                            onChange={(e) =>
                              updateAudioSettings({ crossfadeSecs: Number(e.target.value) })
                            }
                          />
                        </div>

                        <div className="theme-section-label">Fade Mode</div>
                        <MorphGlassTabs
                          className="theme-mode-pills morph-capsule-strip"
                          itemClassName="theme-mode-pill"
                          value={audioSettings.crossfadeMode}
                          options={[
                            { id: "smart", label: "Smart Silence" },
                            { id: "fixed", label: "Fixed Time" },
                          ]}
                          onChange={(m) => updateAudioSettings({ crossfadeMode: m })}
                        />

                        <div className="theme-section-label">Transition Curve</div>
                        <MorphGlassTabs
                          className="player-style-pills morph-capsule-strip"
                          itemClassName="theme-mode-pill"
                          value={audioSettings.crossfadeCurve}
                          options={[
                            { id: "equalPower", label: "Equal Power" },
                            { id: "linear", label: "Linear" },
                            { id: "sCurve", label: "S-Curve" },
                          ]}
                          onChange={(c) => updateAudioSettings({ crossfadeCurve: c })}
                        />

                        <div className="theme-toggle-row">
                          <div>
                            <div className="theme-toggle-title">
                              Automix DJ <span className="beta-pill">Beta</span>
                            </div>
                            <div className="theme-toggle-sub">
                              Extended harmonic 7s DJ blends between songs
                            </div>
                          </div>
                          <button
                            type="button"
                            role="switch"
                            aria-checked={audioSettings.automixDj}
                            className={`glass-switch ${audioSettings.automixDj ? "on" : ""}`}
                            onClick={() =>
                              updateAudioSettings({ automixDj: !audioSettings.automixDj })
                            }
                          >
                            <span className="glass-switch-knob" />
                          </button>
                        </div>

                        <div className="theme-toggle-row">
                          <div>
                            <div className="theme-toggle-title">Gapless albums</div>
                            <div className="theme-toggle-sub">
                              Skip crossfade between tracks on the same album
                            </div>
                          </div>
                          <button
                            type="button"
                            role="switch"
                            aria-checked={audioSettings.gaplessAlbums}
                            className={`glass-switch ${audioSettings.gaplessAlbums ? "on" : ""}`}
                            onClick={() =>
                              updateAudioSettings({ gaplessAlbums: !audioSettings.gaplessAlbums })
                            }
                          >
                            <span className="glass-switch-knob" />
                          </button>
                        </div>

                        <div className="theme-toggle-row">
                          <div>
                            <div className="theme-toggle-title">Match loudness</div>
                            <div className="theme-toggle-sub">
                              Normalize stream &amp; local Hi-Res volume (-14 LUFS)
                            </div>
                          </div>
                          <button
                            type="button"
                            role="switch"
                            aria-checked={audioSettings.normalizeLoudness}
                            className={`glass-switch ${audioSettings.normalizeLoudness ? "on" : ""}`}
                            onClick={() =>
                              updateAudioSettings({
                                normalizeLoudness: !audioSettings.normalizeLoudness,
                              })
                            }
                          >
                            <span className="glass-switch-knob" />
                          </button>
                        </div>

                        <div className="theme-toggle-row">
                          <div>
                            <div className="theme-toggle-title">Continue to next playlist</div>
                            <div className="theme-toggle-sub">
                              Auto-switch to another playlist when queue ends
                            </div>
                          </div>
                          <button
                            type="button"
                            role="switch"
                            aria-checked={autoContinuePlaylists}
                            className={`glass-switch ${autoContinuePlaylists ? "on" : ""}`}
                            onClick={() => setAutoContinuePlaylists((v) => !v)}
                          >
                            <span className="glass-switch-knob" />
                          </button>
                        </div>

                        <div className="theme-toggle-row">
                          <div>
                            <div className="theme-toggle-title">Background tray playback</div>
                            <div className="theme-toggle-sub">
                              Keep playing in system tray when window closes
                            </div>
                          </div>
                          <button
                            type="button"
                            role="switch"
                            aria-checked={backgroundPlayback}
                            className={`glass-switch ${backgroundPlayback ? "on" : ""}`}
                            onClick={() => toggleBackgroundMode(!backgroundPlayback)}
                          >
                            <span className="glass-switch-knob" />
                          </button>
                        </div>

                        <div className="theme-section-label">
                          Sleep Timer{" "}
                          {sleepRemainingSecs !== null
                            ? `(${formatTime(sleepRemainingSecs)})`
                            : sleepTimerPreset === "track"
                            ? "(End of song)"
                            : ""}
                        </div>
                        <MorphGlassTabs
                          className="player-style-pills morph-capsule-strip sleep-timer-strip"
                          itemClassName="theme-mode-pill"
                          value={sleepTimerPreset}
                          options={[
                            { id: "off", label: "Off" },
                            { id: "15", label: "15m" },
                            { id: "30", label: "30m" },
                            { id: "45", label: "45m" },
                            { id: "60", label: "60m" },
                            { id: "track", label: "End of song" },
                          ]}
                          onChange={(p) => selectSleepTimer(p)}
                        />
                        <form
                          className="sleep-custom-row"
                          onSubmit={(e) => {
                            e.preventDefault();
                            const val = Number(customSleepMins);
                            if (Number.isFinite(val) && val >= 1) {
                              selectSleepTimer("custom", val);
                            }
                          }}
                        >
                          <input
                            type="number"
                            min={1}
                            max={720}
                            className="sleep-custom-input"
                            value={customSleepMins}
                            onChange={(e) => setCustomSleepMins(e.target.value)}
                            aria-label="Custom sleep timer minutes"
                          />
                          <span className="sleep-custom-unit">min</span>
                          <button type="submit" className="glass-pill-sm sleep-custom-btn">
                            Set Custom
                          </button>
                        </form>

                        <div className="theme-about-note">
                          Hi-Res FLAC / ALAC · WASAPI · VetroWave Desktop
                        </div>
                      </div>
                    ) : (
                      <>

                    <div className="theme-section-label">Player Style</div>
                    <MorphGlassTabs
                      className="player-style-pills player-style-4 morph-capsule-strip"
                      itemClassName="theme-mode-pill"
                      value={themeSettings.playerStyle ?? "auto"}
                      options={[
                        { id: "auto", label: "Auto" },
                        { id: "toolbar", label: "Toolbar" },
                        { id: "floating", label: "Floating" },
                        { id: "sidebar", label: "Sidebar" },
                      ]}
                      onChange={(id) =>
                        setThemeSettings((prev) => ({ ...prev, playerStyle: id }))
                      }
                    />

                    <div className="theme-section-label">Glass Finish</div>
                    <MorphGlassTabs
                      className="player-style-pills morph-capsule-strip"
                      itemClassName="theme-mode-pill"
                      value={activeGlassMode}
                      options={[
                        { id: "clear", label: "Clear Glass" },
                        { id: "frosted", label: "Frosted" },
                        { id: "off", label: "Solid" },
                      ]}
                      onChange={(id) =>
                        setThemeSettings((prev) => ({
                          ...prev,
                          glassMode: id,
                          liquidGlass: id !== "off",
                        }))
                      }
                    />

                    <div className="theme-toggle-row">
                      <div>
                        <div className="theme-toggle-title">Color from album art</div>
                        <div className="theme-toggle-sub">
                          Adapts background &amp; glow to current song
                        </div>
                      </div>
                      <button
                        type="button"
                        role="switch"
                        aria-checked={
                          themeSettings.followAlbumArt || themeSettings.presetId === "album-art"
                        }
                        className={`glass-switch ${
                          themeSettings.followAlbumArt || themeSettings.presetId === "album-art"
                            ? "on"
                            : ""
                        }`}
                        onClick={() =>
                          setThemeSettings((prev) => ({
                            ...prev,
                            followAlbumArt: !(
                              prev.followAlbumArt || prev.presetId === "album-art"
                            ),
                            presetId:
                              prev.presetId === "album-art" ? "golden-gate" : prev.presetId,
                          }))
                        }
                      >
                        <span className="glass-switch-knob" />
                      </button>
                    </div>

                    <div className="theme-section-label">Themes</div>
                    <div className="theme-preset-grid">
                      {THEME_PRESETS.map((preset) => {
                        const selected = themeSettings.presetId === preset.id;
                        return (
                          <button
                            key={preset.id}
                            type="button"
                            className={`theme-preset-card ${selected ? "active" : ""}`}
                            onClick={() => selectPreset(preset.id)}
                          >
                            <span
                              className="theme-swatch"
                              style={{
                                background: `linear-gradient(135deg, ${preset.palette.primary}, ${preset.palette.secondary}, ${preset.palette.deep})`,
                              }}
                            />
                            <span className="theme-preset-name">{preset.name}</span>
                          </button>
                        );
                      })}
                    </div>

                    <div className="theme-section-label">Custom Colors &amp; Surface</div>
                    <MorphGlassTabs
                      className="theme-mode-pills morph-capsule-strip"
                      itemClassName="theme-mode-pill"
                      value={effectivePalette.mode}
                      options={[
                        { id: "dark", label: "Dark Glass" },
                        { id: "light", label: "Light Glass" },
                      ]}
                      onChange={(mode) =>
                        setThemeSettings((prev) => ({
                          ...prev,
                          presetId: "custom",
                          followAlbumArt: false,
                          customMode: mode,
                        }))
                      }
                    />
                    <div className="theme-color-pickers">
                      <label className="color-pick">
                        <span>Primary</span>
                        <input
                          type="color"
                          value={effectivePalette.primary}
                          onChange={(e) =>
                            setThemeSettings((prev) => ({
                              ...prev,
                              presetId: "custom",
                              followAlbumArt: false,
                              customPrimary: e.target.value,
                            }))
                          }
                        />
                      </label>
                      <label className="color-pick">
                        <span>Glow</span>
                        <input
                          type="color"
                          value={effectivePalette.secondary}
                          onChange={(e) =>
                            setThemeSettings((prev) => ({
                              ...prev,
                              presetId: "custom",
                              followAlbumArt: false,
                              customSecondary: e.target.value,
                            }))
                          }
                        />
                      </label>
                      <label className="color-pick">
                        <span>Base</span>
                        <input
                          type="color"
                          value={effectivePalette.deep}
                          onChange={(e) =>
                            setThemeSettings((prev) => ({
                              ...prev,
                              presetId: "custom",
                              followAlbumArt: false,
                              customDeep: e.target.value,
                            }))
                          }
                        />
                      </label>
                    </div>

                    <div className="theme-clarity-row">
                      <span>Liquid Glass Clarity</span>
                      <input
                        type="range"
                        min={10}
                        max={100}
                        value={themeSettings.glassClarity}
                        onChange={(e) =>
                          setThemeSettings((prev) => ({
                            ...prev,
                            glassClarity: Number(e.target.value),
                          }))
                        }
                      />
                    </div>

                    <div className="theme-clarity-row">
                      <span>Liquid Glass Opacity ({themeSettings.glassOpacity ?? 20}%)</span>
                      <input
                        type="range"
                        min={0}
                        max={100}
                        value={themeSettings.glassOpacity ?? 20}
                        onChange={(e) =>
                          setThemeSettings((prev) => ({
                            ...prev,
                            glassOpacity: Number(e.target.value),
                          }))
                        }
                      />
                    </div>
                    <div className="theme-about-note">
                      VetroWave Desktop v1.0.0 · Crafted by Priyanshu &amp; Antigravity (MIT)
                    </div>
                      </>
                    )}
                  </div>
                )}
              </div>

              <button
                type="button"
                className="glass-circle"
                onClick={toggleFullscreen}
                title={isFullscreen ? "Exit Fullscreen (F11)" : "Toggle Fullscreen (F11)"}
              >
                <ExpandIcon />
              </button>

              <div className="auth-box" ref={authBoxRef}>
                {auth.signedIn ? (
                  <button
                    type="button"
                    className="glass-circle avatar-btn"
                    onClick={() => setAuthPopoverOpen((v) => !v)}
                    title={auth.name ?? "Account"}
                  >
                    {auth.photo ? (
                      <img src={auth.photo} alt="" className="avatar-img" />
                    ) : (
                      <span className="avatar-initial">
                        {(auth.name?.[0] ?? "Y").toUpperCase()}
                      </span>
                    )}
                  </button>
                ) : (
                  <button
                    type="button"
                    className="glass-pill-sm signin-pill"
                    disabled={authBusy}
                    onClick={openSignIn}
                    title="Sign in with Google"
                  >
                    <UserIcon />
                    <span>Sign in</span>
                  </button>
                )}

                {auth.signedIn && authPopoverOpen && (
                  <div className="account-popover glass-panel">
                    <div className="account-head">
                      <div className="account-avatar-lg">
                        {auth.photo ? (
                          <img src={auth.photo} alt="" />
                        ) : (
                          <span>{(auth.name?.[0] ?? "Y").toUpperCase()}</span>
                        )}
                      </div>
                      <div className="account-meta">
                        <div className="account-name">{auth.name ?? "YouTube Music"}</div>
                        {auth.handle && <div className="account-handle">{auth.handle}</div>}
                        {auth.isPremium && <span className="premium-badge">YouTube Premium</span>}
                      </div>
                    </div>

                    {auth.channels.length > 0 && (
                      <div className="account-channels">
                        <div className="theme-section-label">Brand Channels</div>
                        <button
                          type="button"
                          className={`account-channel-row ${auth.pageId === null ? "active" : ""}`}
                          onClick={() => handleSwitchChannel(null)}
                        >
                          <span>Primary Account</span>
                          {auth.pageId === null && <span className="channel-dot" />}
                        </button>
                        {auth.channels.map((ch) => (
                          <button
                            key={ch.pageId}
                            type="button"
                            className={`account-channel-row ${
                              auth.pageId === ch.pageId ? "active" : ""
                            }`}
                            onClick={() => handleSwitchChannel(ch.pageId)}
                          >
                            <span>{ch.name}</span>
                            {auth.pageId === ch.pageId && <span className="channel-dot" />}
                          </button>
                        ))}
                      </div>
                    )}

                    <div className="account-actions">
                      <button
                        type="button"
                        className="glass-pill-sm"
                        onClick={async () => {
                          setAuthBusy(true);
                          try {
                            const next = await invoke<AuthState>("refresh_auth");
                            setAuth(next);
                          } catch (err) {
                            setPageError(String(err));
                          } finally {
                            setAuthBusy(false);
                          }
                        }}
                      >
                        Refresh
                      </button>
                      <button
                        type="button"
                        className="glass-pill-sm"
                        onClick={() => {
                          setAuthPopoverOpen(false);
                          setOnboarding((prev) => ({
                            completed: false,
                            step: "name",
                            name: prev.name || auth.name || "",
                          }));
                        }}
                      >
                        Edit Name
                      </button>
                      <button
                        type="button"
                        className="glass-pill-sm danger-pill"
                        onClick={handleSignOut}
                      >
                        Sign out
                      </button>
                    </div>
                  </div>
                )}
              </div>
            </div>
          </header>

          <main
            ref={scrollViewRef}
            className="scroll-view"
            onScroll={(e) => {
              setScrollY((e.currentTarget as HTMLElement).scrollTop);
            }}
          >
            {pageError && <div className="error-banner">{pageError}</div>}

            {route.kind === "home" && (
              <div className="page-body">
                <div className="home-greeting-row" data-tick={greetingTick}>
                  <h1 className="home-greeting">
                    {getTimeGreeting(onboarding.name.trim() || auth.name || "")}
                  </h1>
                </div>
                {homePage && homePage.chips.length > 0 && (
                  <div className="chip-row">
                    <button
                      type="button"
                      className={`glass-chip ${activeChip === null ? "active" : ""}`}
                      onClick={() => loadHome(null)}
                    >
                      All
                    </button>
                    {homePage.chips.map((c) => (
                      <button
                        key={c.params}
                        type="button"
                        className={`glass-chip ${activeChip === c.params ? "active" : ""}`}
                        onClick={() => loadHome(c.params)}
                      >
                        {c.title}
                      </button>
                    ))}
                  </div>
                )}

                {pageLoading && !homePage && <div className="status-text">Loading Home...</div>}
                {homePage?.shelves.map((s, i) => renderShelf(s, i, false))}
                {homePage?.continuation && (
                  <AutoLoadSentinel onVisible={loadMoreHome} loading={pageLoading} />
                )}
              </div>
            )}

            {route.kind === "explore" && (
              <div className="page-body">
                <h1 className="page-title">Explore</h1>
                {pageLoading && !explorePage && (
                  <div className="status-text">Loading Explore...</div>
                )}
                {explorePage?.shelves.map((s, i) => renderShelf(s, i, true))}
              </div>
            )}

            {route.kind === "browse" && (
              <div className="page-body">
                <h1 className="page-title">
                  {browsePage?.title ?? route.title ?? "Browse"}
                </h1>
                {pageLoading && <div className="status-text">Loading...</div>}
                {browsePage?.shelves.map((s, i) => renderShelf(s, i, true))}
              </div>
            )}

            {route.kind === "search" && (
              <div className="page-body">
                <div className="page-head-row">
                  <h1 className="page-title">Search: {route.query}</h1>
                </div>
                <MorphGlassTabs
                  className="search-filter-capsule glass-capsule"
                  itemClassName="np-tab search-filter-tab"
                  value={filter ?? "all"}
                  options={SEARCH_FILTERS.map((f) => ({
                    id: f.value ?? "all",
                    label: f.label,
                  }))}
                  onChange={(id) => {
                    const nextFilter = id === "all" ? null : (id as SearchFilter);
                    setFilter(nextFilter);
                    navigate({ kind: "search", query: route.query, filter: nextFilter });
                  }}
                />
                {pageLoading && <div className="status-text">Searching...</div>}
                {searchResults?.topResult && (
                  <div className="shelf">
                    <h2>Top result</h2>
                    <div className="track-grid-2">
                      {searchResults.topResult.kind === "track"
                        ? renderTrackTile(
                            searchResults.topResult.value,
                            [searchResults.topResult.value],
                            "Top result"
                          )
                        : renderCard(searchResults.topResult, 0, [], "Top result")}
                    </div>
                  </div>
                )}
                {searchResults?.sections.map((s, i) => (
                  <div key={i} className="shelf">
                    {s.title && <h2>{s.title}</h2>}
                    <div className="track-grid-2">
                      {s.items.map((item, idx) =>
                        item.kind === "track"
                          ? renderTrackTile(
                              item.value,
                              tracksFromShelf(s),
                              s.title ?? route.query
                            )
                          : renderCard(item, idx, tracksFromShelf(s), s.title ?? route.query)
                      )}
                    </div>
                  </div>
                ))}
                {searchResults?.continuation && (
                  <AutoLoadSentinel onVisible={loadMoreSearch} loading={pageLoading} />
                )}
              </div>
            )}

            {route.kind === "collection" && (
              <div className="page-body">
                {pageLoading && !collectionPage && (
                  <div className="status-text">Loading collection...</div>
                )}
                {collectionPage && (
                  <>
                    <div className="collection-hero">
                      <div className="hero-art">
                        {bestThumb(collectionPage.thumbnails) && (
                          <img src={bestThumb(collectionPage.thumbnails)} alt="" />
                        )}
                      </div>
                      <div className="hero-meta">
                        <div className="hero-sub">{collectionPage.subtitle}</div>
                        <h1 className="page-title">{collectionPage.title}</h1>
                        {collectionPage.artists.length > 0 && (
                          <div className="hero-artists">
                            {collectionPage.artists.map((a, i) => (
                              <button
                                key={`${a.name}-${i}`}
                                type="button"
                                className="link-btn"
                                disabled={!a.browseId}
                                onClick={() =>
                                  a.browseId &&
                                  navigate({ kind: "artist", browseId: a.browseId })
                                }
                              >
                                {a.name}
                              </button>
                            ))}
                          </div>
                        )}
                        {collectionPage.summary && (
                          <div className="hero-summary">{collectionPage.summary}</div>
                        )}
                        {collectionPage.tracks.length > 0 && (
                          <div className="hero-actions">
                            <button
                              type="button"
                              className="coral-pill"
                              onClick={() =>
                                playTrack(
                                  collectionPage.tracks[0],
                                  collectionPage.tracks,
                                  collectionPage.title,
                                  route.browseId
                                )
                              }
                            >
                              <PlayIcon size={13} />
                              <span>Play all</span>
                            </button>
                            <button
                              type="button"
                              className="glass-pill-sm"
                              onClick={() =>
                                playShuffled(
                                  collectionPage.tracks,
                                  collectionPage.title,
                                  route.browseId
                                )
                              }
                            >
                              <ShuffleIcon size={14} />
                              <span>Shuffle</span>
                            </button>
                          </div>
                        )}
                      </div>
                    </div>

                    <div className="track-list-vertical">
                      {collectionPage.tracks.map((t, i) =>
                        renderTrackTile(t, collectionPage.tracks, collectionPage.title, i + 1)
                      )}
                    </div>

                    {collectionPage.continuation && (
                      <AutoLoadSentinel onVisible={loadMoreCollection} loading={pageLoading} />
                    )}
                  </>
                )}
              </div>
            )}

            {route.kind === "artist" && (
              <div className="page-body">
                {pageLoading && !artistPage && (
                  <div className="status-text">Loading artist...</div>
                )}
                {artistPage && (
                  <>
                    <div className="artist-banner-hero">
                      {bestThumb(artistPage.banner) && (
                        <div
                          className="artist-banner-img"
                          style={{ backgroundImage: `url(${bestThumb(artistPage.banner)})` }}
                        />
                      )}
                      <div className="artist-banner-scrim" />
                      <div className="artist-banner-inner">
                        <div className="hero-art hero-art-artist round">
                          {bestThumb(
                            artistPage.portrait.length > 0
                              ? artistPage.portrait
                              : artistPage.banner
                          ) && (
                            <img
                              src={bestThumb(
                                artistPage.portrait.length > 0
                                  ? artistPage.portrait
                                  : artistPage.banner
                              )}
                              alt=""
                            />
                          )}
                        </div>
                        <div className="hero-meta">
                          <div className="hero-sub">
                            {artistPage.isChannel ? "Channel" : "Artist"}
                          </div>
                          <h1 className="page-title">{artistPage.name}</h1>
                          {artistPage.audience && (
                            <div className="hero-summary">{artistPage.audience}</div>
                          )}
                          {(artistPage.songsPlaylist || artistPage.channelId) && (
                            <div className="hero-actions hero-actions-row">
                              {artistPage.songsPlaylist && (
                                <button
                                  type="button"
                                  className="coral-pill"
                                  onClick={() =>
                                    navigate({
                                      kind: "collection",
                                      browseId: artistPage.songsPlaylist!,
                                    })
                                  }
                                >
                                  <PlayIcon size={13} />
                                  <span>Play</span>
                                </button>
                              )}
                              {artistPage.channelId && (
                                <button
                                  type="button"
                                  className="glass-pill-sm"
                                  onClick={() => handleSubscribe(artistPage.channelId!)}
                                >
                                  {subscribedChannels[artistPage.channelId]
                                    ? "Subscribed"
                                    : "Subscribe"}
                                </button>
                              )}
                            </div>
                          )}
                        </div>
                      </div>
                    </div>
                    {artistPage.shelves.map((s, i) => renderShelf(s, i, false))}
                  </>
                )}
              </div>
            )}

            {route.kind === "liked" && (
              <div className="page-body">
                <div className="page-head-row">
                  <div>
                    <div className="hero-sub">Library</div>
                    <h1 className="page-title">Liked songs</h1>
                  </div>
                  {likedTracks && likedTracks.length > 0 && (
                    <div className="hero-actions">
                      <button
                        type="button"
                        className="coral-pill"
                        onClick={() =>
                          playTrack(likedTracks[0], likedTracks, "Liked songs")
                        }
                      >
                        <PlayIcon size={13} />
                        <span>Play all</span>
                      </button>
                      <button
                        type="button"
                        className="glass-pill-sm"
                        onClick={() => playShuffled(likedTracks, "Liked songs")}
                      >
                        <ShuffleIcon size={14} />
                        <span>Shuffle</span>
                      </button>
                    </div>
                  )}
                </div>
                {!auth.signedIn ? (
                  <div className="library-empty glass-panel">
                    <p>Sign in with Google to view and play your Liked songs.</p>
                    <button type="button" className="coral-pill" onClick={openSignIn}>
                      Sign in
                    </button>
                  </div>
                ) : pageLoading && !likedTracks ? (
                  <div className="status-text">Loading Liked songs...</div>
                ) : likedTracks && likedTracks.length === 0 ? (
                  <div className="status-text">No liked songs found.</div>
                ) : (
                  <div className="track-list-vertical">
                    {likedTracks?.map((t, i) =>
                      renderTrackTile(t, likedTracks, "Liked songs", i + 1)
                    )}
                  </div>
                )}
              </div>
            )}

            {route.kind === "library" && (
              <div className="page-body">
                <div className="page-head-row">
                  <div>
                    <div className="hero-sub">Library</div>
                    <h1 className="page-title">
                      {route.section === "albums"
                        ? "Albums"
                        : route.section === "artists"
                        ? "Artists"
                        : "Playlists"}
                    </h1>
                  </div>
                </div>
                {!auth.signedIn ? (
                  <div className="library-empty glass-panel">
                    <p>Sign in with Google to browse your library {route.section}.</p>
                    <button type="button" className="coral-pill" onClick={openSignIn}>
                      Sign in
                    </button>
                  </div>
                ) : (
                  <>
                    {libraryPage && libraryPage.sorts.length > 0 && (
                      <div className="chip-row">
                        {libraryPage.sorts.map((s) => (
                          <button
                            key={s.token}
                            type="button"
                            className={`glass-chip ${
                              libraryPage.sort?.title === s.title ? "active" : ""
                            }`}
                            onClick={() => handleSortLibrary(route.section, s)}
                          >
                            {s.title}
                          </button>
                        ))}
                      </div>
                    )}
                    {pageLoading && !libraryPage && (
                      <div className="status-text">Loading library...</div>
                    )}
                    {libraryPage && libraryPage.items.length === 0 && !pageLoading && (
                      <div className="status-text">Nothing saved here yet.</div>
                    )}
                    {libraryPage && libraryPage.items.length > 0 && (
                      <div className="library-grid">
                        {libraryPage.items.map((item, i) =>
                          renderCard(item, i, [], route.section)
                        )}
                      </div>
                    )}
                    {libraryPage?.continuation && (
                      <AutoLoadSentinel onVisible={loadMoreLibrary} loading={pageLoading} />
                    )}
                  </>
                )}
              </div>
            )}

            {route.kind === "downloads" && (
              <div className="page-body">
                <div className="page-head-row">
                  <div>
                    <div className="hero-sub">Offline Vault</div>
                    <h1 className="page-title">Downloads ({downloads.length})</h1>
                  </div>
                  {downloads.length > 0 && (
                    <div className="hero-actions">
                      <button
                        type="button"
                        className="coral-pill"
                        onClick={() => {
                          const list = downloads.map((d) => d.track);
                          playTrack(list[0], list, "Offline Vault");
                        }}
                      >
                        <PlayIcon size={13} />
                        <span>Play all</span>
                      </button>
                      <button
                        type="button"
                        className="glass-pill-sm"
                        onClick={() =>
                          playShuffled(
                            downloads.map((d) => d.track),
                            "Offline Vault"
                          )
                        }
                      >
                        <ShuffleIcon size={14} />
                        <span>Shuffle</span>
                      </button>
                    </div>
                  )}
                </div>
                {downloads.length === 0 ? (
                  <div className="library-empty glass-panel">
                    <p>
                      No offline tracks saved yet. Click the Download button inside Now Playing to
                      save songs with embedded cover art &amp; tags for offline playback.
                    </p>
                  </div>
                ) : (
                  <div className="track-list-vertical">
                    {downloads.map((d, i) => (
                      <div key={d.videoId} className="history-row">
                        {renderTrackTile(
                          d.track,
                          downloads.map((x) => x.track),
                          "Offline Vault",
                          i + 1
                        )}
                        <span className="source-meta-badge">
                          {d.codec} · {(d.sizeBytes / (1024 * 1024)).toFixed(1)} MB
                        </span>
                        <button
                          type="button"
                          className="glass-circle history-remove-btn"
                          title="Delete offline copy"
                          onClick={() => handleRemoveDownload(d.videoId)}
                        >
                          <TrashIcon />
                        </button>
                      </div>
                    ))}
                  </div>
                )}
              </div>
            )}

            {route.kind === "local" && (
              <div className="page-body">
                <div className="page-head-row">
                  <div>
                    <div className="hero-sub">FLAC · ALAC · WAV · Lossless</div>
                    <h1 className="page-title">Local Hi-Res ({localLibrary.tracks.length})</h1>
                  </div>
                  <div className="hero-actions">
                    <button
                      type="button"
                      className="coral-pill"
                      disabled={scanningLocal}
                      onClick={handleScanLocal}
                    >
                      <span>{scanningLocal ? "Scanning..." : "Scan Folders"}</span>
                    </button>
                    <button
                      type="button"
                      className="glass-pill-sm"
                      disabled={scanningLocal}
                      onClick={handlePickLocalFolder}
                    >
                      <span>Add Folder…</span>
                    </button>
                    {localLibrary.tracks.length > 0 && (
                      <button
                        type="button"
                        className="glass-pill-sm"
                        onClick={() =>
                          playShuffled(
                            localLibrary.tracks.map((t) => t.track),
                            "Local Hi-Res"
                          )
                        }
                      >
                        <ShuffleIcon size={14} />
                        <span>Shuffle</span>
                      </button>
                    )}
                  </div>
                </div>
                {localLibrary.folders.length > 0 && (
                  <div className="chip-row">
                    {localLibrary.folders.map((folder) => (
                      <div key={folder} className="glass-chip folder-chip">
                        <span>{folder}</span>
                        <button
                          type="button"
                          className="folder-remove-x"
                          onClick={() => handleRemoveLocalFolder(folder)}
                          title="Remove folder"
                        >
                          ×
                        </button>
                      </div>
                    ))}
                  </div>
                )}
                {localLibrary.tracks.length === 0 ? (
                  <div className="library-empty glass-panel">
                    <p>
                      Click &ldquo;Scan Folders&rdquo; or &ldquo;Add Folder…&rdquo; to index
                      your local FLAC, ALAC, WAV, AIFF, Opus, and MP3 collection with full metadata
                      and artwork.
                    </p>
                  </div>
                ) : (
                  <div className="track-list-vertical">
                    {localLibrary.tracks.map((item, i) => (
                      <div key={item.id} className="history-row">
                        {renderTrackTile(
                          item.track,
                          localLibrary.tracks.map((x) => x.track),
                          "Local Hi-Res",
                          i + 1
                        )}
                        <span className={`source-meta-badge ${item.isLossless ? "hires" : ""}`}>
                          {item.codec}
                          {item.bitDepth ? ` ${item.bitDepth}-bit` : ""}
                          {item.sampleRate ? `/${(item.sampleRate / 1000).toFixed(1)}kHz` : ""}
                        </span>
                      </div>
                    ))}
                  </div>
                )}
              </div>
            )}

            {route.kind === "sources" && (
              <div className="page-body">
                <div className="page-head-row">
                  <div>
                    <div className="hero-sub">Pluggable Audio Providers</div>
                    <h1 className="page-title">Sources</h1>
                  </div>
                </div>
                <div className="sources-grid">
                  {pluginSources.map((src) => (
                    <div key={src.id} className="source-card glass-panel">
                      <div className="source-card-top">
                        <div>
                          <div className="source-card-title">{src.name}</div>
                          <div className="source-card-sub">{src.description}</div>
                        </div>
                        {src.editable && (
                          <button
                            type="button"
                            role="switch"
                            aria-checked={src.enabled}
                            className={`glass-switch ${src.enabled ? "on" : ""}`}
                            onClick={() => handleTogglePluginSource(src.id, !src.enabled)}
                          >
                            <span className="glass-switch-knob" />
                          </button>
                        )}
                      </div>
                      <div className="source-card-actions">
                        <button
                          type="button"
                          className="glass-pill-sm"
                          disabled={!src.enabled}
                          onClick={() => handleOpenPluginSource(src)}
                        >
                          Open Source
                        </button>
                        {src.editable && (
                          <button
                            type="button"
                            className="glass-circle history-remove-btn"
                            onClick={() => handleRemovePluginSource(src.id)}
                            title="Remove plugin source"
                          >
                            <TrashIcon />
                          </button>
                        )}
                      </div>
                    </div>
                  ))}
                </div>

                <div className="plugin-add-box glass-panel">
                  <div className="theme-section-label">Add External M3U / JSON Hi-Res Feed</div>
                  <div className="plugin-form-row">
                    <input
                      type="text"
                      className="plugin-input"
                      placeholder="Source Name (e.g. Radio Paradise FLAC)"
                      value={newPluginName}
                      onChange={(e) => setNewPluginName(e.target.value)}
                    />
                    <select
                      className="plugin-select"
                      value={newPluginKind}
                      onChange={(e) => setNewPluginKind(e.target.value as "m3u" | "json_feed")}
                    >
                      <option value="m3u">M3U / M3U8 Playlist</option>
                      <option value="json_feed">JSON Track Feed</option>
                    </select>
                    <input
                      type="url"
                      className="plugin-input plugin-input-url"
                      placeholder="https://example.com/playlist.m3u8"
                      value={newPluginUrl}
                      onChange={(e) => setNewPluginUrl(e.target.value)}
                    />
                    <button type="button" className="coral-pill" onClick={handleAddPluginSource}>
                      Add Source
                    </button>
                  </div>
                </div>

                {activePluginTracks && (
                  <div className="shelf">
                    <div className="shelf-head">
                      <h2>{activePluginTracks.name}</h2>
                      {activePluginTracks.tracks.length > 0 && (
                        <button
                          type="button"
                          className="coral-pill"
                          onClick={() =>
                            playTrack(
                              activePluginTracks.tracks[0],
                              activePluginTracks.tracks,
                              activePluginTracks.name
                            )
                          }
                        >
                          <PlayIcon size={13} />
                          <span>Play all</span>
                        </button>
                      )}
                    </div>
                    <div className="track-list-vertical">
                      {activePluginTracks.tracks.map((t, i) =>
                        renderTrackTile(
                          t,
                          activePluginTracks.tracks,
                          activePluginTracks.name,
                          i + 1
                        )
                      )}
                    </div>
                  </div>
                )}
              </div>
            )}

            {route.kind === "history" && (
              <div className="page-body">
                <div className="page-head-row">
                  <div>
                    <div className="hero-sub">Library</div>
                    <h1 className="page-title">History</h1>
                  </div>
                </div>
                {!auth.signedIn ? (
                  <div className="library-empty glass-panel">
                    <p>Sign in with Google to view your playback history.</p>
                    <button type="button" className="coral-pill" onClick={openSignIn}>
                      Sign in
                    </button>
                  </div>
                ) : pageLoading && !historySections ? (
                  <div className="status-text">Loading History...</div>
                ) : historySections && historySections.length === 0 ? (
                  <div className="status-text">No playback history yet.</div>
                ) : (
                  historySections?.map((section) => {
                    const secTracks = section.items.map((i) => i.track);
                    return (
                      <div key={section.title} className="shelf">
                        <h2>{section.title}</h2>
                        <div className="track-list-vertical">
                          {section.items.map((item) => (
                            <div
                              key={`${item.track.videoId}-${item.feedbackToken ?? item.track.title}`}
                              className="history-row"
                            >
                              {renderTrackTile(item.track, secTracks, section.title)}
                              {item.feedbackToken && (
                                <button
                                  type="button"
                                  className="glass-circle history-remove-btn"
                                  title="Remove from history"
                                  onClick={() => handleRemoveHistory(item.feedbackToken!)}
                                >
                                  <TrashIcon />
                                </button>
                              )}
                            </div>
                          ))}
                        </div>
                      </div>
                    );
                  })
                )}
              </div>
            )}
          </main>

          {/* Bottom Floating Bar Mode (morphs smoothly here first on scroll, or when pinned to Floating bar) */}
          <div className={`bottom-player-bar glass-capsule p-bar ${activePlayerStyle === "floating" ? "is-visible" : ""}`}>
            {activeArtwork && (
              <span
                className="capsule-art-glow"
                style={{ backgroundImage: `url(${activeArtwork})` }}
              />
            )}
            <div className="floating-bar-left">
              <button
                type="button"
                className="dock-main-btn"
                onClick={() => player.currentTrack && setNowPlayingOpen(true)}
              >
                {activeArtwork ? (
                  <img className="dock-art" src={activeArtwork} alt="" />
                ) : (
                  <div className="dock-art placeholder">
                    <MusicNoteIcon />
                  </div>
                )}
                <div className="dock-meta">
                  <div className="dock-title">
                    {player.currentTrack ? player.currentTrack.title : "Not Playing"}
                  </div>
                  <div className="dock-sub">
                    {player.currentTrack ? artistLine(player.currentTrack) : "Pick a song"}
                  </div>
                </div>
              </button>
              {player.currentTrack && (
                <button
                  type="button"
                  className={`icon-btn cluster-like-btn ${
                    ratings[player.currentTrack.videoId] === "like" ? "liked-active" : ""
                  }`}
                  onClick={() => handleRate(player.currentTrack!.videoId, "like")}
                  title="Like song"
                >
                  <ThumbUpIcon
                    filled={ratings[player.currentTrack.videoId] === "like"}
                    size={14}
                  />
                </button>
              )}
            </div>

            <div className="floating-bar-center">
              <div className="floating-bar-btns">
                <button
                  type="button"
                  className={`icon-btn ${shuffleEnabled ? "ctrl-active" : ""}`}
                  onClick={toggleShuffle}
                  title={shuffleEnabled ? "Shuffle On" : "Shuffle Off"}
                >
                  <ShuffleIcon size={13} />
                </button>
                <button
                  type="button"
                  className="icon-btn"
                  disabled={!player.currentTrack}
                  onClick={() => stepTrack(-1)}
                  title="Previous"
                >
                  <PrevIcon size={14} />
                </button>
                <button
                  type="button"
                  className="dock-play-btn"
                  disabled={!player.currentTrack}
                  onClick={togglePlay}
                  title="Play / Pause"
                >
                  {player.isPlaying ? <PauseIcon size={14} /> : <PlayIcon size={14} />}
                </button>
                <button
                  type="button"
                  className="icon-btn"
                  disabled={!player.currentTrack}
                  onClick={() => stepTrack(1)}
                  title="Next"
                >
                  <NextIcon size={14} />
                </button>
                <button
                  type="button"
                  className={`icon-btn repeat-btn ${repeatMode !== "off" ? "ctrl-active" : ""}`}
                  onClick={cycleRepeat}
                  title={`Repeat: ${repeatMode}`}
                >
                  <RepeatIcon size={13} />
                  {repeatMode === "one" && <span className="repeat-one-badge">1</span>}
                </button>
              </div>
              <div className="floating-bar-scrub">
                <span>{formatTime(displayPosition)}</span>
                <div className="np-seek-wrap">
                  <div className="np-seek-fill" style={{ width: `${progressPct}%` }} />
                  <input
                    type="range"
                    className="np-seek-slider"
                    min={0}
                    max={maxDuration}
                    step={0.25}
                    disabled={player.durationSecs <= 0}
                    value={Math.min(displayPosition, maxDuration)}
                    onChange={(e) => setScrubbingSecs(Number(e.target.value))}
                    onMouseUp={(e) => commitSeek(Number((e.target as HTMLInputElement).value))}
                  />
                </div>
                <span>{formatRemaining(displayPosition, player.durationSecs)}</span>
              </div>
            </div>

            <div className="floating-bar-right">
              <button
                type="button"
                className="icon-btn"
                disabled={!player.currentTrack}
                onClick={() => {
                  setNowPlayingTab("lyrics");
                  setNowPlayingOpen(true);
                }}
                title="Lyrics"
              >
                <LyricsIcon />
              </button>
              <button
                type="button"
                className="icon-btn"
                disabled={!player.currentTrack}
                onClick={() => {
                  setNowPlayingTab("upNext");
                  setNowPlayingOpen(true);
                }}
                title="Up Next"
              >
                <PlaylistIcon />
              </button>
              <button
                type="button"
                className="icon-btn"
                onClick={() =>
                  changeVolume(player.volume > 0 ? 0 : lastVolumeRef.current || 0.85)
                }
                title="Volume"
              >
                <VolumeIcon muted={player.volume === 0} />
              </button>
              <input
                type="range"
                className="floating-vol-slider"
                min={0}
                max={1}
                step={0.01}
                value={player.volume}
                onChange={(e) => changeVolume(Number(e.target.value))}
              />
              {scrollY >= 80 && (
                <button
                  type="button"
                  className="icon-btn"
                  onClick={() => scrollViewRef.current?.scrollTo({ top: 0, behavior: "smooth" })}
                  title="Back to top"
                >
                  <ChevronUpIcon />
                </button>
              )}
              <button
                type="button"
                className="icon-btn"
                disabled={!player.currentTrack}
                onClick={() => setNowPlayingOpen(true)}
                title="Open Now Playing"
              >
                <ExpandIcon />
              </button>
            </div>
          </div>
        </div>
      </div>

      {/* Full-Window / Fullscreen Now Playing Overlay (Image 1) */}
      {nowPlayingOpen && player.currentTrack && (
        <div className={`now-playing-overlay ${isFullscreen ? "is-np-fullscreen" : ""}`}>
          {activeArtwork &&
            (themeSettings.followAlbumArt || themeSettings.presetId === "album-art") && (
              <>
                <div
                  className="np-backdrop np-backdrop-a"
                  style={{ backgroundImage: `url(${activeArtwork})` }}
                />
                <div
                  className="np-backdrop np-backdrop-b"
                  style={{ backgroundImage: `url(${activeArtwork})` }}
                />
              </>
            )}
          <div className="np-scrim" />

          <div className="np-top-hoverzone">
            <div className="np-topbar">
              <button
                type="button"
                className="glass-circle"
                onClick={closeNowPlaying}
                title="Close Now Playing (Esc)"
              >
                <ChevronDownIcon />
              </button>

              <MorphGlassTabs
                className="np-tabs glass-capsule"
                itemClassName="np-tab"
                value={nowPlayingTab}
                options={[
                  { id: "upNext", label: "Up Next" },
                  { id: "lyrics", label: "Lyrics" },
                  { id: "comments", label: "Comments" },
                  { id: "related", label: "Related" },
                ]}
                onChange={(tab) => setNowPlayingTab(tab)}
              />

              <button
                type="button"
                className="glass-circle"
                onClick={toggleFullscreen}
                title={isFullscreen ? "Exit Fullscreen (F11)" : "Fullscreen (F11)"}
              >
                <ExpandIcon />
              </button>
            </div>
          </div>

          <div className="np-stage">
            <div className="np-left">
              <div className="np-column-inner">
                <div className="np-artwork">
                  {activeArtwork ? (
                    <img src={activeArtwork} alt="" />
                  ) : (
                    <div className="thumb-placeholder" />
                  )}
                </div>

                <div className="np-song-row">
                  <div className="np-song-head">
                    <div className="np-title">{player.currentTrack.title}</div>
                    <div className="np-artist">
                      {player.currentTrack.artists.length > 0 ? (
                        player.currentTrack.artists.map((a, idx) => (
                          <span key={`${a.name}-${idx}`}>
                            {idx > 0 ? ", " : ""}
                            <button
                              type="button"
                              className="np-artist-link"
                              onClick={() => openArtistProfile(a.name, a.browseId)}
                              title={`Open ${a.name} profile`}
                            >
                              {a.name}
                            </button>
                          </span>
                        ))
                      ) : (
                        artistLine(player.currentTrack)
                      )}
                    </div>
                  </div>
                  <div className="np-song-actions">
                    <button
                      type="button"
                      className={`glass-circle np-mini-btn ${
                        ratings[player.currentTrack.videoId] === "like" ? "liked-active" : ""
                      }`}
                      onClick={() => handleRate(player.currentTrack!.videoId, "like")}
                      title={ratings[player.currentTrack.videoId] === "like" ? "Remove like" : "Like song"}
                    >
                      <ThumbUpIcon
                        filled={ratings[player.currentTrack.videoId] === "like"}
                        size={14}
                      />
                    </button>

                    <div className="np-sleep-wrap" ref={sleepBoxRef}>
                      <button
                        type="button"
                        className={`glass-circle np-mini-btn ${
                          sleepPopoverOpen || sleepTimerPreset !== "off" ? "ctrl-active" : ""
                        }`}
                        onClick={() => {
                          setSleepPopoverOpen((v) => {
                            if (v) setNpMoreSubmenu("root");
                            return !v;
                          });
                        }}
                        title="More options"
                      >
                        <MoreHorizontalIcon size={15} />
                        {sleepTimerPreset !== "off" && <span className="sleep-dot" />}
                      </button>

                      {sleepPopoverOpen && (
                        <div className="np-more-menu glass-panel">
                          {npMoreSubmenu === "root" && (
                            <>
                              <button
                                type="button"
                                className="np-more-item"
                                onClick={() => setNpMoreSubmenu("sleep")}
                              >
                                <SleepTimerIcon size={15} />
                                <span className="np-more-label">Sleep Timer</span>
                                {sleepTimerPreset !== "off" && (
                                  <span className="np-more-badge">
                                    {sleepRemainingSecs !== null
                                      ? formatTime(sleepRemainingSecs)
                                      : "Song"}
                                  </span>
                                )}
                              </button>

                              {!player.currentTrack.videoId.startsWith("local:") &&
                                !player.currentTrack.videoId.startsWith("stream:") && (() => {
                                  const track = player.currentTrack!;
                                  const isSaved = downloads.some((d) => d.videoId === track.videoId);
                                  const isBusy = Boolean(downloadingIds[track.videoId]);
                                  return (
                                    <button
                                      type="button"
                                      className="np-more-item"
                                      disabled={isBusy}
                                      onClick={() => {
                                        if (isSaved) {
                                          handleRemoveDownload(track.videoId);
                                        } else {
                                          handleDownloadOffline(track);
                                        }
                                        setSleepPopoverOpen(false);
                                      }}
                                    >
                                      <DownloadIcon size={15} />
                                      <span className="np-more-label">
                                        {isBusy ? "Downloading..." : isSaved ? "Downloaded" : "Download"}
                                      </span>
                                      {isSaved && <span className="np-more-badge">Remove</span>}
                                    </button>
                                  );
                                })()}

                              <button
                                type="button"
                                className={`np-more-item ${
                                  ratings[player.currentTrack.videoId] === "dislike" ? "is-active" : ""
                                }`}
                                onClick={() => {
                                  handleRate(player.currentTrack!.videoId, "dislike");
                                  setSleepPopoverOpen(false);
                                }}
                              >
                                <ThumbDownIcon
                                  filled={ratings[player.currentTrack.videoId] === "dislike"}
                                  size={15}
                                />
                                <span className="np-more-label">Dislike</span>
                              </button>

                              <button
                                type="button"
                                className="np-more-item"
                                onClick={() => {
                                  playNextInQueue(player.currentTrack!);
                                }}
                              >
                                <QueueNextIcon size={15} />
                                <span className="np-more-label">Play Next</span>
                              </button>

                              <button
                                type="button"
                                className="np-more-item"
                                onClick={() => setNpMoreSubmenu("playlist")}
                              >
                                <AddToPlaylistIcon size={15} />
                                <span className="np-more-label">Add to Playlist</span>
                              </button>

                              <button
                                type="button"
                                className="np-more-item"
                                onClick={() => {
                                  const t = player.currentTrack!;
                                  const shareText =
                                    !t.videoId.startsWith("local:") && !t.videoId.startsWith("stream:")
                                      ? `https://music.youtube.com/watch?v=${t.videoId}`
                                      : `${t.title} - ${artistLine(t)}`;
                                  navigator.clipboard?.writeText(shareText).catch(() => {});
                                  setNpShareCopied(true);
                                  window.setTimeout(() => setNpShareCopied(false), 1600);
                                }}
                              >
                                <ShareIcon size={15} />
                                <span className="np-more-label">Share</span>
                                {npShareCopied && <span className="np-more-badge">Copied</span>}
                              </button>
                            </>
                          )}

                          {npMoreSubmenu === "sleep" && (
                            <div className="np-more-sub">
                              <div className="np-more-subhead">
                                <button
                                  type="button"
                                  className="np-more-back"
                                  onClick={() => setNpMoreSubmenu("root")}
                                >
                                  ← Back
                                </button>
                                <span className="np-sleep-status">
                                  {sleepRemainingSecs !== null
                                    ? formatTime(sleepRemainingSecs)
                                    : sleepTimerPreset === "track"
                                    ? "End of song"
                                    : "Off"}
                                </span>
                              </div>
                              <MorphGlassTabs
                                className="player-style-pills morph-capsule-strip sleep-timer-strip"
                                itemClassName="theme-mode-pill"
                                value={sleepTimerPreset}
                                options={[
                                  { id: "off", label: "Off" },
                                  { id: "15", label: "15m" },
                                  { id: "30", label: "30m" },
                                  { id: "45", label: "45m" },
                                  { id: "60", label: "60m" },
                                  { id: "track", label: "End of song" },
                                ]}
                                onChange={(p) => {
                                  selectSleepTimer(p);
                                  setSleepPopoverOpen(false);
                                  setNpMoreSubmenu("root");
                                }}
                              />
                              <form
                                className="sleep-custom-row"
                                onSubmit={(e) => {
                                  e.preventDefault();
                                  const val = Number(customSleepMins);
                                  if (Number.isFinite(val) && val >= 1) {
                                    selectSleepTimer("custom", val);
                                    setSleepPopoverOpen(false);
                                    setNpMoreSubmenu("root");
                                  }
                                }}
                              >
                                <input
                                  type="number"
                                  min={1}
                                  max={720}
                                  className="sleep-custom-input"
                                  value={customSleepMins}
                                  onChange={(e) => setCustomSleepMins(e.target.value)}
                                  aria-label="Custom sleep timer minutes"
                                />
                                <span className="sleep-custom-unit">min</span>
                                <button type="submit" className="glass-pill-sm sleep-custom-btn">
                                  Set Custom
                                </button>
                              </form>
                            </div>
                          )}

                          {npMoreSubmenu === "playlist" && (
                            <div className="np-more-sub">
                              <div className="np-more-subhead">
                                <button
                                  type="button"
                                  className="np-more-back"
                                  onClick={() => setNpMoreSubmenu("root")}
                                >
                                  ← Add to Playlist
                                </button>
                              </div>
                              {Object.entries(localSavedMix).map(([mixName, ids]) => {
                                const vid = player.currentTrack!.videoId;
                                const inMix = ids.includes(vid);
                                return (
                                  <button
                                    key={mixName}
                                    type="button"
                                    className="np-more-item"
                                    onClick={() => {
                                      setLocalSavedMix((prev) => {
                                        const cur = prev[mixName] ?? [];
                                        const nextIds = cur.includes(vid)
                                          ? cur.filter((x) => x !== vid)
                                          : [...cur, vid];
                                        const next = { ...prev, [mixName]: nextIds };
                                        try {
                                          localStorage.setItem(
                                            "vetrowave_local_playlists_v1",
                                            JSON.stringify(next)
                                          );
                                        } catch {
                                          // ignore storage quota errors
                                        }
                                        return next;
                                      });
                                    }}
                                  >
                                    <PlaylistIcon />
                                    <span className="np-more-label">{mixName}</span>
                                    <span className="np-more-badge">{inMix ? "Saved" : `${ids.length}`}</span>
                                  </button>
                                );
                              })}
                              <form
                                className="sleep-custom-row"
                                onSubmit={(e) => {
                                  e.preventDefault();
                                  const trimmed = newLocalMixName.trim();
                                  if (!trimmed) return;
                                  const vid = player.currentTrack!.videoId;
                                  setLocalSavedMix((prev) => {
                                    const cur = prev[trimmed] ?? [];
                                    const nextIds = cur.includes(vid) ? cur : [...cur, vid];
                                    const next = { ...prev, [trimmed]: nextIds };
                                    try {
                                      localStorage.setItem(
                                        "vetrowave_local_playlists_v1",
                                        JSON.stringify(next)
                                      );
                                    } catch {
                                      // ignore storage quota errors
                                    }
                                    return next;
                                  });
                                  setNewLocalMixName("");
                                }}
                              >
                                <input
                                  type="text"
                                  placeholder="New playlist..."
                                  className="sleep-custom-input"
                                  value={newLocalMixName}
                                  onChange={(e) => setNewLocalMixName(e.target.value)}
                                />
                                <button type="submit" className="glass-pill-sm sleep-custom-btn">
                                  Create
                                </button>
                              </form>
                            </div>
                          )}
                        </div>
                      )}
                    </div>
                  </div>
                </div>

                <div className="np-seek">
                  <div className="np-seek-wrap">
                    <div
                      className="np-seek-fill"
                      style={{ width: `${progressPct}%` }}
                    />
                    <input
                      type="range"
                      className="np-seek-slider"
                      min={0}
                      max={maxDuration}
                      step={0.25}
                      disabled={player.durationSecs <= 0}
                      value={Math.min(displayPosition, maxDuration)}
                      onChange={(e) => setScrubbingSecs(Number(e.target.value))}
                      onMouseUp={(e) => commitSeek(Number((e.target as HTMLInputElement).value))}
                      onTouchEnd={(e) => commitSeek(Number((e.target as HTMLInputElement).value))}
                      onKeyUp={(e) => {
                        if (e.key === "ArrowLeft" || e.key === "ArrowRight") {
                          commitSeek(Number((e.target as HTMLInputElement).value));
                        }
                      }}
                    />
                  </div>
                  <div className="np-times">
                    <span>{formatTime(displayPosition)}</span>
                    <span>{formatRemaining(displayPosition, player.durationSecs)}</span>
                  </div>
                </div>

                <div className="np-controls">
                  <button
                    type="button"
                    className={`np-ctrl-btn ${shuffleEnabled ? "ctrl-active" : "np-ctrl-dim"}`}
                    onClick={toggleShuffle}
                    title={shuffleEnabled ? "Shuffle On" : "Shuffle Off"}
                  >
                    <ShuffleIcon size={16} />
                  </button>
                  <button
                    type="button"
                    className="np-ctrl-btn"
                    onClick={() => stepTrack(-1)}
                    title="Previous"
                  >
                    <PrevIcon size={22} />
                  </button>
                  <button
                    type="button"
                    className="np-play-circle glass-circle"
                    onClick={togglePlay}
                    title="Play / Pause"
                  >
                    {player.isPlaying ? <PauseIcon size={24} /> : <PlayIcon size={24} />}
                  </button>
                  <button
                    type="button"
                    className="np-ctrl-btn"
                    onClick={() => stepTrack(1)}
                    title="Next"
                  >
                    <NextIcon size={22} />
                  </button>
                  <button
                    type="button"
                    className={`np-ctrl-btn repeat-btn ${repeatMode !== "off" ? "ctrl-active" : "np-ctrl-dim"}`}
                    onClick={cycleRepeat}
                    title={
                      repeatMode === "off"
                        ? "Repeat Off (click for Repeat All)"
                        : repeatMode === "all"
                        ? "Repeat All (click for Repeat One)"
                        : "Repeat One (click for Off)"
                    }
                  >
                    <RepeatIcon size={16} />
                    {repeatMode === "one" && <span className="repeat-one-badge">1</span>}
                  </button>
                </div>

                <div className="np-volume">
                  <button
                    type="button"
                    className="np-vol-icon"
                    onClick={() =>
                      changeVolume(player.volume > 0 ? 0 : lastVolumeRef.current || 0.85)
                    }
                    title="Mute / Unmute"
                  >
                    <VolumeIcon muted={player.volume === 0} />
                  </button>
                  <div className="np-vol-wrap">
                    <div
                      className="np-vol-fill"
                      style={{ width: `${Math.round(player.volume * 100)}%` }}
                    />
                    <input
                      type="range"
                      min={0}
                      max={1}
                      step={0.01}
                      value={player.volume}
                      onChange={(e) => changeVolume(Number(e.target.value))}
                    />
                  </div>
                  <button
                    type="button"
                    className="np-vol-icon"
                    onClick={() => changeVolume(1)}
                    title="Max Volume"
                  >
                    <VolumeIcon muted={false} />
                  </button>
                </div>

                {player.error && <div className="error-banner">{player.error}</div>}
              </div>
            </div>

            <div className={`np-right ${nowPlayingTab === "lyrics" ? "lyrics-open" : ""}`}>
              {nowPlayingTab === "upNext" && (() => {
                const list =
                  contextTracks.length > 1
                    ? contextTracks
                    : watchNext?.queue && watchNext.queue.length > 0
                    ? watchNext.queue
                    : contextTracks;
                return (
                  <>
                    <div className="np-panel-head">
                      <span className="np-panel-kicker">
                        Playing from {contextLabel} • Drag ≡ to reorder
                      </span>
                      <h3>Up Next</h3>
                    </div>
                    <div className="np-queue-list" ref={queueListRef}>
                      {list.length === 0 ? (
                        <div className="status-text">
                          Play from a shelf, album, or search list to see upcoming tracks.
                        </div>
                      ) : (
                        list.map((t, qIdx) => {
                          const active = player.currentTrack?.videoId === t.videoId;
                          const isDragging = dragQueueIdx === qIdx;
                          const dropBefore =
                            dragQueueIdx !== null &&
                            dragOverQueueIdx === qIdx &&
                            dragQueueIdx > qIdx;
                          const dropAfter =
                            dragQueueIdx !== null &&
                            dragOverQueueIdx === qIdx &&
                            dragQueueIdx < qIdx;
                          return (
                            <div
                              key={`${t.videoId}-${qIdx}`}
                              role="button"
                              tabIndex={0}
                              data-qidx={qIdx}
                              className={`np-queue-row ${active ? "active" : ""} ${
                                isDragging ? "is-dragging" : ""
                              } ${dropBefore ? "drop-before" : ""} ${
                                dropAfter ? "drop-after" : ""
                              }`}
                              onPointerDown={(e) => {
                                if (e.button !== 0) return;
                                if ((e.target as HTMLElement).closest(".np-queue-next-btn")) {
                                  return;
                                }
                                const startY = e.clientY;
                                let moved = false;
                                let latestOver: number | null = qIdx;

                                const onMove = (ev: PointerEvent) => {
                                  if (!moved && Math.abs(ev.clientY - startY) > 6) {
                                    moved = true;
                                    setDragQueueIdx(qIdx);
                                  }
                                  if (!moved || !queueListRef.current) return;
                                  const rows = queueListRef.current.querySelectorAll<HTMLElement>(
                                    "[data-qidx]"
                                  );
                                  let hit = qIdx;
                                  let bestDist = Infinity;
                                  rows.forEach((row) => {
                                    const rect = row.getBoundingClientRect();
                                    const midY = rect.top + rect.height / 2;
                                    const d = Math.abs(ev.clientY - midY);
                                    const idxAttr = Number(row.dataset.qidx);
                                    if (Number.isFinite(idxAttr) && d < bestDist) {
                                      bestDist = d;
                                      hit = idxAttr;
                                    }
                                  });
                                  latestOver = hit;
                                  setDragOverQueueIdx(hit);
                                };

                                const onUp = () => {
                                  window.removeEventListener("pointermove", onMove);
                                  window.removeEventListener("pointerup", onUp);
                                  window.removeEventListener("pointercancel", onUp);
                                  if (moved) {
                                    skipNextQueueClickRef.current = true;
                                    window.setTimeout(() => {
                                      skipNextQueueClickRef.current = false;
                                    }, 80);
                                    if (latestOver !== null && latestOver !== qIdx) {
                                      reorderQueue(qIdx, latestOver, list);
                                    }
                                  }
                                  setDragQueueIdx(null);
                                  setDragOverQueueIdx(null);
                                };

                                window.addEventListener("pointermove", onMove);
                                window.addEventListener("pointerup", onUp);
                                window.addEventListener("pointercancel", onUp);
                              }}
                              onClick={() => {
                                if (skipNextQueueClickRef.current) return;
                                playTrack(t, list, contextLabel);
                              }}
                              onKeyDown={(e) => {
                                if (e.key === "Enter" || e.key === " ") {
                                  e.preventDefault();
                                  playTrack(t, list, contextLabel);
                                }
                              }}
                            >
                              <div className="np-queue-thumb">
                                {bestThumb(t.thumbnails) ? (
                                  <img src={bestThumb(t.thumbnails)} alt="" loading="lazy" />
                                ) : (
                                  <div className="thumb-placeholder" />
                                )}
                              </div>
                              <div className="tile-meta">
                                <div className="tile-title">{t.title}</div>
                                <div className="tile-sub">{artistLine(t)}</div>
                              </div>
                              {!active && (
                                <button
                                  type="button"
                                  className="np-queue-next-btn"
                                  title="Play Next"
                                  onClick={(e) => {
                                    e.stopPropagation();
                                    playNextInQueue(t);
                                  }}
                                >
                                  <QueueNextIcon size={13} />
                                </button>
                              )}
                              {active && player.isPlaying ? (
                                <span className="eq-bars">
                                  <i />
                                  <i />
                                  <i />
                                </span>
                              ) : (
                                <span className="np-queue-grip" title="Drag to reorder">
                                  ≡
                                </span>
                              )}
                            </div>
                          );
                        })
                      )}
                    </div>
                  </>
                );
              })()}

              {nowPlayingTab === "lyrics" && (
                <div className="np-lyrics-pane">
                  <div className="np-lyrics-header">
                    <MorphGlassTabs
                      className="np-tabs glass-capsule lyrics-mode-tabs"
                      itemClassName="np-tab"
                      value={lyricsEngine}
                      options={[
                        { id: "am", label: "Apple Music Motion" },
                        { id: "lrc", label: "Classic Sync" },
                      ]}
                      onChange={(m) => setLyricsEngine(m)}
                    />
                  </div>
                  {lyricsEngine === "am" ? (
                    <Suspense fallback={<div className="status-text np-lyrics-empty">Loading synced motion lyrics...</div>}>
                      <AmLyricsView
                        title={player.currentTrack.title}
                        artist={artistLine(player.currentTrack)}
                        album={player.currentTrack.album?.name ?? null}
                        durationSecs={player.durationSecs}
                        positionSecs={displayPosition}
                        isPlaying={player.isPlaying}
                        isLightMode={effectivePalette.mode === "light"}
                        onSeekSecs={playFromLyric}
                      />
                    </Suspense>
                  ) : lyricsLoading ? (
                    <div className="status-text np-lyrics-empty">Loading synced lyrics...</div>
                  ) : !lyricsData || lyricsData.lines.length === 0 ? (
                    <div className="status-text np-lyrics-empty">
                      No lyrics found for this track on YouTube Music or LRCLib.
                    </div>
                  ) : (
                    <>
                      <div
                        ref={lyricsListRef}
                        className="np-lyrics-list"
                        onWheel={pauseLyricsAutoScroll}
                        onTouchStart={pauseLyricsAutoScroll}
                      >
                        {lyricsData.lines.map((line, i) => {
                          const isActive = i === activeLyricsIdx;
                          const isPast = activeLyricsIdx >= 0 && i < activeLyricsIdx;
                          const clickable = line.start != null;
                          return (
                            <button
                              key={i}
                              ref={isActive ? activeLyricRef : undefined}
                              type="button"
                              disabled={!clickable}
                              className={`np-lyric-line ${isActive ? "active" : ""} ${
                                isPast ? "past" : ""
                              } ${clickable ? "seekable" : ""}`}
                              onClick={() => clickable && playFromLyric(line.start!)}
                              title={clickable ? `Jump to ${formatTime(line.start!)}` : undefined}
                            >
                              {line.text || "♪"}
                            </button>
                          );
                        })}
                        <div className="np-lyrics-footer">
                          {lyricsData.source ?? "YouTube Music"}
                          {lyricsData.isSynced ? " · synced to the song" : " · plain text"}
                        </div>
                      </div>
                      {lyricsData.isSynced && lyricsFollowPaused && (
                        <button
                          type="button"
                          className="glass-pill-sm np-resync-pill"
                          onClick={() => {
                            setLyricsFollowPaused(false);
                            scrollLyricsToActive();
                          }}
                        >
                          Sync to song
                        </button>
                      )}
                    </>
                  )}
                </div>
              )}

              {nowPlayingTab === "comments" && (
                <div className="np-comments-pane">
                  <div className="np-panel-head">
                    <span className="np-panel-kicker">
                      {commentsData?.count ?? "Track Discussion"}
                    </span>
                    <h3>Comments</h3>
                  </div>
                  {commentsLoading && !commentsData ? (
                    <div className="status-text">Loading comments...</div>
                  ) : !watchNext?.commentsToken ? (
                    <div className="status-text">Comments are unavailable for this track.</div>
                  ) : !commentsData || commentsData.comments.length === 0 ? (
                    <div className="status-text">No comments found.</div>
                  ) : (
                    <div className="np-comments-list">
                      {commentsData.comments.map((c) => (
                        <div key={c.id} className="np-comment-card">
                          <div className="np-comment-head">
                            {c.authorPhoto && (
                              <img className="np-comment-avatar" src={c.authorPhoto} alt="" />
                            )}
                            <span className="np-comment-author">{c.author}</span>
                            {c.published && (
                              <span className="np-comment-time">{c.published}</span>
                            )}
                          </div>
                          <div className="np-comment-body">{c.text}</div>
                          {(c.likes || c.replyCount || c.isHearted) && (
                            <div className="np-comment-meta">
                              {c.likes && <span>👍 {c.likes}</span>}
                              {c.isHearted && <span>❤️ Artist</span>}
                              {c.replyCount && <span>{c.replyCount}</span>}
                            </div>
                          )}
                        </div>
                      ))}
                      {commentsData.continuation && (
                        <AutoLoadSentinel
                          loading={commentsLoading}
                          label="Loading comments..."
                          onVisible={async () => {
                            if (!commentsData.continuation || commentsLoading) return;
                            setCommentsLoading(true);
                            try {
                              const more = await invoke<CommentsPage>("comments_page", {
                                token: commentsData.continuation,
                              });
                              setCommentsData((prev) =>
                                prev
                                  ? {
                                      ...prev,
                                      comments: [...prev.comments, ...more.comments],
                                      continuation: more.continuation,
                                    }
                                  : more
                              );
                            } finally {
                              setCommentsLoading(false);
                            }
                          }}
                        />
                      )}
                    </div>
                  )}
                </div>
              )}

              {nowPlayingTab === "related" && (
                <div className="np-related-pane">
                  <div className="np-panel-head">
                    <span className="np-panel-kicker">Similar tracks &amp; artists</span>
                    <h3>Related</h3>
                  </div>
                  {relatedLoading ? (
                    <div className="status-text">Loading related music...</div>
                  ) : !relatedData ? (
                    <div className="status-text">
                      No related recommendations available for this track.
                    </div>
                  ) : (
                    <div className="np-related-scroll">
                      {relatedData.shelves.map((s, idx) => (
                        <div key={idx} className="np-related-shelf">
                          {s.title && <h4>{s.title}</h4>}
                          <div className="track-list-vertical">
                            {s.items.slice(0, 6).map((item, i) =>
                              item.kind === "track"
                                ? renderTrackTile(
                                    item.value,
                                    tracksFromShelf(s),
                                    s.title ?? "Related"
                                  )
                                : renderCard(item, i, tracksFromShelf(s), s.title ?? "Related")
                            )}
                          </div>
                        </div>
                      ))}
                      {relatedData.about && (
                        <div className="np-about-card">
                          <h4>About the artist</h4>
                          <p>{relatedData.about}</p>
                        </div>
                      )}
                    </div>
                  )}
                </div>
              )}
            </div>
          </div>
        </div>
      )}
      {trackMenu && (() => {
        const t = trackMenu.track;
        const isLiked = ratings[t.videoId] === "like";
        const isDisliked = ratings[t.videoId] === "dislike";
        const isSavedOffline = downloads.some((d) => d.videoId === t.videoId);
        const isDownloading = Boolean(downloadingIds[t.videoId]);
        const isRemoteTrack = !t.videoId.startsWith("local:") && !t.videoId.startsWith("stream:");
        return (
          <div
            ref={trackMenuRef}
            className="track-context-menu glass-panel"
            style={{ top: `${trackMenu.top}px`, left: `${trackMenu.left}px` }}
            onClick={(e) => e.stopPropagation()}
          >
            <div className="track-menu-header">
              {bestThumb(t.thumbnails) ? (
                <img src={bestThumb(t.thumbnails)} alt="" />
              ) : (
                <div className="thumb-placeholder" />
              )}
              <div className="track-menu-meta">
                <div className="track-menu-title">{t.title}</div>
                <div className="track-menu-sub">{artistLine(t)}</div>
              </div>
            </div>

            {trackMenu.submenu === "root" ? (
              <>
                <button
                  type="button"
                  className="np-more-item"
                  onClick={() => {
                    playNextInQueue(t);
                    setTrackMenu(null);
                  }}
                >
                  <QueueNextIcon size={15} />
                  <span className="np-more-label">Play Next</span>
                </button>

                <button
                  type="button"
                  className="np-more-item"
                  onClick={() => {
                    addToQueue(t);
                    setTrackMenu(null);
                  }}
                >
                  <PlaylistIcon />
                  <span className="np-more-label">Add to queue</span>
                </button>

                <button
                  type="button"
                  className={`np-more-item ${isLiked ? "is-active" : ""}`}
                  onClick={() => {
                    handleRate(t.videoId, "like");
                    showToast(isLiked ? "Removed from Liked songs" : "Added to Liked songs");
                    setTrackMenu(null);
                  }}
                >
                  <ThumbUpIcon filled={isLiked} size={15} />
                  <span className="np-more-label">
                    {isLiked ? "Remove from Liked songs" : "Add to liked songs"}
                  </span>
                </button>

                <button
                  type="button"
                  className="np-more-item"
                  onClick={() =>
                    setTrackMenu((prev) => (prev ? { ...prev, submenu: "playlist" } : null))
                  }
                >
                  <AddToPlaylistIcon size={15} />
                  <span className="np-more-label">Add to playlist</span>
                </button>

                {isRemoteTrack && (
                  <button
                    type="button"
                    className="np-more-item"
                    disabled={isDownloading}
                    onClick={() => {
                      if (isSavedOffline) {
                        handleRemoveDownload(t.videoId);
                        showToast(`Removed download: ${t.title}`);
                      } else {
                        handleDownloadOffline(t);
                        showToast(`Downloading: ${t.title}`);
                      }
                      setTrackMenu(null);
                    }}
                  >
                    <DownloadIcon size={15} />
                    <span className="np-more-label">
                      {isDownloading
                        ? "Downloading..."
                        : isSavedOffline
                        ? "Downloaded"
                        : "Download"}
                    </span>
                    {isSavedOffline && <span className="np-more-badge">Remove</span>}
                  </button>
                )}

                {t.artists.length > 0 && (
                  <button
                    type="button"
                    className="np-more-item"
                    onClick={() => {
                      openArtistProfile(t.artists[0].name, t.artists[0].browseId);
                      setTrackMenu(null);
                    }}
                  >
                    <UserIcon />
                    <span className="np-more-label">Go to artist</span>
                  </button>
                )}

                <button
                  type="button"
                  className={`np-more-item ${isDisliked ? "is-active" : ""}`}
                  onClick={() => {
                    handleRate(t.videoId, "dislike");
                    setTrackMenu(null);
                  }}
                >
                  <ThumbDownIcon filled={isDisliked} size={15} />
                  <span className="np-more-label">Dislike</span>
                </button>

                <button
                  type="button"
                  className="np-more-item"
                  onClick={() => {
                    const shareText = isRemoteTrack
                      ? `https://music.youtube.com/watch?v=${t.videoId}`
                      : `${t.title} - ${artistLine(t)}`;
                    navigator.clipboard?.writeText(shareText).catch(() => {});
                    showToast("Copied share link");
                    setTrackMenu(null);
                  }}
                >
                  <ShareIcon size={15} />
                  <span className="np-more-label">Share</span>
                </button>
              </>
            ) : (
              <div className="np-more-sub track-menu-sub">
                <div className="np-more-subhead">
                  <button
                    type="button"
                    className="np-more-back"
                    onClick={() =>
                      setTrackMenu((prev) => (prev ? { ...prev, submenu: "root" } : null))
                    }
                  >
                    ← Back
                  </button>
                </div>
                {Object.entries(localSavedMix).map(([mixName, ids]) => {
                  const inMix = ids.includes(t.videoId);
                  return (
                    <button
                      key={mixName}
                      type="button"
                      className="np-more-item"
                      onClick={() => {
                        setLocalSavedMix((prev) => {
                          const cur = prev[mixName] ?? [];
                          const nextIds = cur.includes(t.videoId)
                            ? cur.filter((x) => x !== t.videoId)
                            : [...cur, t.videoId];
                          const next = { ...prev, [mixName]: nextIds };
                          try {
                            localStorage.setItem(
                              "vetrowave_local_playlists_v1",
                              JSON.stringify(next)
                            );
                          } catch {
                            // ignore storage errors
                          }
                          return next;
                        });
                        showToast(inMix ? `Removed from ${mixName}` : `Saved to ${mixName}`);
                      }}
                    >
                      <PlaylistIcon />
                      <span className="np-more-label">{mixName}</span>
                      <span className="np-more-badge">{inMix ? "Saved" : `${ids.length}`}</span>
                    </button>
                  );
                })}
                <form
                  className="sleep-custom-row"
                  onSubmit={(e) => {
                    e.preventDefault();
                    const trimmed = newLocalMixName.trim();
                    if (!trimmed) return;
                    setLocalSavedMix((prev) => {
                      const cur = prev[trimmed] ?? [];
                      const nextIds = cur.includes(t.videoId) ? cur : [...cur, t.videoId];
                      const next = { ...prev, [trimmed]: nextIds };
                      try {
                        localStorage.setItem(
                          "vetrowave_local_playlists_v1",
                          JSON.stringify(next)
                        );
                      } catch {
                        // ignore storage errors
                      }
                      return next;
                    });
                    showToast(`Added to ${trimmed}`);
                    setNewLocalMixName("");
                  }}
                >
                  <input
                    type="text"
                    placeholder="New playlist..."
                    className="sleep-custom-input"
                    value={newLocalMixName}
                    onChange={(e) => setNewLocalMixName(e.target.value)}
                  />
                  <button type="submit" className="glass-pill-sm sleep-custom-btn">
                    Create
                  </button>
                </form>
              </div>
            )}
          </div>
        );
      })()}
      {!onboarding.completed && (
        <div
          className={`onboarding-overlay ${
            onboarding.step === "signin" ? "step-signin" : "step-name"
          }`}
        >
          <div className="onboarding-mesh" />
          <div className="onboarding-frame glass-panel">
            {onboarding.step === "name" ? (
              <form
                className="onboarding-canvas"
                onSubmit={(e) => {
                  e.preventDefault();
                  if (!onboarding.name.trim()) return;
                  setOnboarding((prev) => ({ ...prev, step: "signin" }));
                }}
              >
                <div className="onboarding-hero">
                  <div className="onboarding-top-meta">
                    <div className="onboarding-mark">
                      <VetroWaveLogo size={38} />
                    </div>
                    <span className="onboarding-step-chip">Step 1 of 2</span>
                  </div>
                  <h1 className="onboarding-hero-title">
                    Welcome to
                    <br />
                    VetroWave
                  </h1>
                  <p className="onboarding-hero-sub">
                    High-resolution audio, live motion lyrics, and seamless mixes — framed in
                    Liquid Glass for your desktop.
                  </p>
                </div>

                <div className="onboarding-bottom">
                  <label className="onboarding-label" htmlFor="onboarding-name-input">
                    Enter your name
                  </label>
                  <input
                    id="onboarding-name-input"
                    type="text"
                    autoFocus
                    maxLength={40}
                    className="onboarding-input"
                    placeholder="Your display name"
                    value={onboarding.name}
                    onChange={(e) =>
                      setOnboarding((prev) => ({ ...prev, name: e.target.value }))
                    }
                  />
                  <p className="onboarding-caption">
                    Used for your daily Home greeting. Update anytime in Account settings.
                  </p>

                  <button
                    type="submit"
                    className="onboarding-next-btn"
                    disabled={!onboarding.name.trim()}
                  >
                    Get Started
                  </button>
                </div>
              </form>
            ) : (
              <div className="onboarding-canvas">
                <div className="onboarding-hero">
                  <div className="onboarding-top-meta">
                    <button
                      type="button"
                      className="onboarding-back-circle"
                      onClick={() =>
                        setOnboarding((prev) => ({ ...prev, step: "name" }))
                      }
                      title="Back"
                    >
                      <ChevronLeftIcon />
                    </button>
                    <span className="onboarding-step-chip">Step 2 of 2</span>
                  </div>
                  <h1 className="onboarding-hero-title">
                    Sync your
                    <br />
                    music world
                  </h1>
                  <p className="onboarding-hero-sub">
                    Link your YouTube Music library, playlists, and mixes,{" "}
                    {onboarding.name.trim()} — or jump straight into streaming right away.
                  </p>
                </div>

                <div className="onboarding-bottom onboarding-actions">
                  {auth.signedIn ? (
                    <button
                      type="button"
                      className="onboarding-google-btn"
                      onClick={() => finishOnboarding(onboarding.name)}
                    >
                      <GoogleGIcon size={18} />
                      <span>Continue as {auth.name ?? onboarding.name.trim()}</span>
                    </button>
                  ) : (
                    <button
                      type="button"
                      className="onboarding-google-btn"
                      disabled={authBusy}
                      onClick={openSignIn}
                    >
                      <GoogleGIcon size={18} />
                      <span>{authBusy ? "Opening Google Sign-In..." : "Sign in with Google"}</span>
                    </button>
                  )}

                  <button
                    type="button"
                    className="onboarding-skip-pill"
                    onClick={() => finishOnboarding(onboarding.name)}
                  >
                    Continue without signing in
                  </button>
                </div>
              </div>
            )}
          </div>
        </div>
      )}
      {queueToast && <div className="vw-toast glass-panel">{queueToast}</div>}
    </div>
  );
}
