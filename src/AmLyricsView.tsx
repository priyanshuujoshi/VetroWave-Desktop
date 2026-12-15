import { useEffect, useRef } from "react";
import "@uimaxbai/am-lyrics/am-lyrics.js";

interface AmLyricsElement extends HTMLElement {
  query?: string;
  songTitle?: string;
  songArtist?: string;
  songAlbum?: string;
  songDurationMs?: number;
  highlightColor: string;
  fontFamily?: string;
  autoScroll: boolean;
  interpolate: boolean;
  paused: boolean;
  lineMotion: "staggered" | "uniform" | "instant";
  focusStyle: "default" | "bright" | "dark";
  autoSnapAfterScroll: boolean;
  currentTime: number;
}

const AmLyricsTag = "am-lyrics" as unknown as React.ElementType;

interface AmLyricsViewProps {
  title: string;
  artist: string;
  album?: string | null;
  durationSecs: number;
  positionSecs: number;
  isPlaying: boolean;
  isLightMode: boolean;
  onSeekSecs: (secs: number) => void;
}

/**
 * Wraps the `binimum/am-lyrics` (MPL-2.0) Apple Music syllable-synced Web Component.
 */
export function AmLyricsView({
  title,
  artist,
  album,
  durationSecs,
  positionSecs,
  isPlaying,
  isLightMode,
  onSeekSecs,
}: AmLyricsViewProps) {
  const hostRef = useRef<AmLyricsElement | null>(null);
  const seekRef = useRef(onSeekSecs);
  seekRef.current = onSeekSecs;

  useEffect(() => {
    const el = hostRef.current;
    if (!el) return;
    el.songTitle = title;
    el.songArtist = artist;
    el.songAlbum = album ?? "";
    el.songDurationMs = durationSecs > 0 ? Math.round(durationSecs * 1000) : undefined;
    el.query = `${title} ${artist}`.trim();
    el.highlightColor = isLightMode ? "#111827" : "#ffffff";
    el.fontFamily =
      '"SF Pro Display", -apple-system, BlinkMacSystemFont, "Segoe UI", sans-serif';
    el.autoScroll = true;
    el.interpolate = true;
    el.autoSnapAfterScroll = true;
    el.lineMotion = "staggered";
    el.focusStyle = isLightMode ? "dark" : "bright";
  }, [title, artist, album, durationSecs, isLightMode]);

  useEffect(() => {
    const el = hostRef.current;
    if (!el) return;
    el.paused = !isPlaying;
    el.currentTime = Math.max(0, Math.round(positionSecs * 1000));
  }, [positionSecs, isPlaying]);

  useEffect(() => {
    const el = hostRef.current;
    if (!el) return;
    const onLineClick = (evt: Event) => {
      const ce = evt as CustomEvent<{ timestamp?: number }>;
      const ts = ce.detail?.timestamp;
      if (typeof ts === "number" && Number.isFinite(ts)) {
        seekRef.current(Math.max(0, ts / 1000));
      }
    };
    el.addEventListener("line-click", onLineClick);
    return () => {
      el.removeEventListener("line-click", onLineClick);
    };
  }, []);

  return (
    <div className="am-lyrics-shell">
      <AmLyricsTag ref={hostRef} className="am-lyrics-element" />
    </div>
  );
}
