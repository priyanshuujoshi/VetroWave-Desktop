use std::fs;
use std::path::PathBuf;

use serde::{Deserialize, Serialize};
use serde_json::Value;
use url::Url;

use crate::error::YtmError;
use crate::innertube::YtmClient;
use crate::models::{BrowseLink, Thumbnail, Track};
use crate::vault::app_data_dir;

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
#[serde(rename_all = "camelCase")]
pub struct PluginSource {
    pub id: String,
    pub name: String,
    pub kind: String, // "builtin" | "m3u" | "json_feed"
    pub url: String,
    pub description: String,
    pub enabled: bool,
    pub editable: bool,
}

pub fn sources_file_path() -> PathBuf {
    app_data_dir().join("sources.json")
}

pub fn default_sources() -> Vec<PluginSource> {
    vec![
        PluginSource {
            id: "ytm".into(),
            name: "YouTube Music".into(),
            kind: "builtin".into(),
            url: "https://music.youtube.com".into(),
            description: "Streaming catalog, mixes, charts, lyrics & playlists".into(),
            enabled: true,
            editable: false,
        },
        PluginSource {
            id: "local-hires".into(),
            name: "Local Hi-Res Files".into(),
            kind: "builtin".into(),
            url: "local://music".into(),
            description: "FLAC, ALAC, WAV, AIFF, Opus & MP3 folders on disk".into(),
            enabled: true,
            editable: false,
        },
        PluginSource {
            id: "offline-vault".into(),
            name: "Offline Vault".into(),
            kind: "builtin".into(),
            url: "local://downloads".into(),
            description: "Saved offline tracks with embedded artwork & metadata".into(),
            enabled: true,
            editable: false,
        },
    ]
}

pub fn load_sources() -> Vec<PluginSource> {
    let path = sources_file_path();
    if let Ok(raw) = fs::read_to_string(&path) {
        if let Ok(list) = serde_json::from_str::<Vec<PluginSource>>(&raw) {
            if !list.is_empty() {
                return list;
            }
        }
    }
    default_sources()
}

pub fn save_sources(sources: &[PluginSource]) -> Result<(), YtmError> {
    let path = sources_file_path();
    if let Some(parent) = path.parent() {
        fs::create_dir_all(parent).map_err(|e| YtmError::Audio(e.to_string()))?;
    }
    let json = serde_json::to_string_pretty(sources).map_err(|e| YtmError::Audio(e.to_string()))?;
    fs::write(path, json).map_err(|e| YtmError::Audio(e.to_string()))
}

pub fn add_custom_source(
    name: &str,
    url: &str,
    kind: &str,
    description: &str,
) -> Result<Vec<PluginSource>, YtmError> {
    let parsed = Url::parse(url.trim()).map_err(|e| YtmError::Audio(format!("Invalid source URL: {e}")))?;
    if !matches!(parsed.scheme(), "https" | "http") {
        return Err(YtmError::Audio("Only http:// or https:// plugin sources are supported".into()));
    }
    let mut sources = load_sources();
    let id = format!(
        "plugin-{}",
        name.trim()
            .to_lowercase()
            .chars()
            .map(|c| if c.is_ascii_alphanumeric() { c } else { '-' })
            .collect::<String>()
            .trim_matches('-')
    );
    sources.retain(|s| s.id != id);
    sources.push(PluginSource {
        id: if id == "plugin-" {
            format!("plugin-{}", sources.len() + 1)
        } else {
            id
        },
        name: name.trim().to_string(),
        kind: if kind == "json_feed" {
            "json_feed".to_string()
        } else {
            "m3u".to_string()
        },
        url: url.trim().to_string(),
        description: if description.trim().is_empty() {
            "External pluggable audio source".to_string()
        } else {
            description.trim().to_string()
        },
        enabled: true,
        editable: true,
    });
    save_sources(&sources)?;
    Ok(sources)
}

pub fn parse_m3u_tracks(text: &str, source_name: &str) -> Vec<Track> {
    let mut tracks = Vec::new();
    let mut pending_title: Option<String> = None;
    let mut pending_duration: Option<f64> = None;

    for raw in text.lines() {
        let line = raw.trim();
        if line.is_empty() {
            continue;
        }
        if let Some(rest) = line.strip_prefix("#EXTINF:") {
            let (dur_part, title_part) = rest.split_once(',').unwrap_or((rest, ""));
            pending_duration = dur_part.trim().parse::<f64>().ok().filter(|d| *d > 0.0);
            if !title_part.trim().is_empty() {
                pending_title = Some(title_part.trim().to_string());
            }
            continue;
        }
        if line.starts_with('#') {
            continue;
        }
        if let Ok(u) = Url::parse(line) {
            if matches!(u.scheme(), "https" | "http") {
                let raw_title = pending_title
                    .take()
                    .unwrap_or_else(|| {
                        u.path_segments()
                            .and_then(|mut s| s.next_back())
                            .filter(|s| !s.is_empty())
                            .unwrap_or(source_name)
                            .to_string()
                    });
                let (artist_name, title) = if let Some((a, t)) = raw_title.split_once(" - ") {
                    (a.trim().to_string(), t.trim().to_string())
                } else {
                    (source_name.to_string(), raw_title)
                };
                tracks.push(Track {
                    video_id: format!("stream:{line}"),
                    title,
                    artists: vec![BrowseLink {
                        name: artist_name,
                        browse_id: None,
                    }],
                    album: Some(BrowseLink {
                        name: source_name.to_string(),
                        browse_id: None,
                    }),
                    duration: pending_duration.take(),
                    thumbnails: Vec::new(),
                    is_explicit: false,
                    is_video: false,
                    set_video_id: None,
                    note: Some("Plugin Source".into()),
                    plays: None,
                });
            }
        }
    }
    tracks
}

pub fn parse_json_feed_tracks(text: &str, source_name: &str) -> Vec<Track> {
    let Ok(val) = serde_json::from_str::<Value>(text) else {
        return Vec::new();
    };
    let arr = val
        .as_array()
        .or_else(|| val["tracks"].as_array())
        .or_else(|| val["items"].as_array());
    let Some(items) = arr else {
        return Vec::new();
    };
    let mut out = Vec::new();
    for item in items {
        let Some(url) = item["url"]
            .as_str()
            .or_else(|| item["streamUrl"].as_str())
            .filter(|s| Url::parse(s).map(|u| matches!(u.scheme(), "http" | "https")).unwrap_or(false))
        else {
            continue;
        };
        let title = item["title"].as_str().unwrap_or("Stream Track").to_string();
        let artist = item["artist"].as_str().unwrap_or(source_name).to_string();
        let album = item["album"].as_str().map(str::to_string);
        let duration = item["duration"].as_f64().filter(|d| *d > 0.0);
        let artwork = item["artwork"]
            .as_str()
            .or_else(|| item["thumbnail"].as_str())
            .filter(|u| Url::parse(u).map(|p| matches!(p.scheme(), "http" | "https")).unwrap_or(false))
            .map(|u| {
                vec![Thumbnail {
                    url: u.to_string(),
                    width: 512,
                    height: 512,
                }]
            })
            .unwrap_or_default();

        out.push(Track {
            video_id: format!("stream:{url}"),
            title,
            artists: vec![BrowseLink {
                name: artist,
                browse_id: None,
            }],
            album: album.map(|name| BrowseLink {
                name,
                browse_id: None,
            }),
            duration,
            thumbnails: artwork,
            is_explicit: false,
            is_video: false,
            set_video_id: None,
            note: Some("Hi-Res Plugin".into()),
            plays: None,
        });
    }
    out
}

pub async fn fetch_plugin_source_tracks(
    ytm: &YtmClient,
    source: &PluginSource,
) -> Result<Vec<Track>, YtmError> {
    let resp = ytm
        .http()
        .get(&source.url)
        .send()
        .await
        .map_err(|e| YtmError::Transport(e.to_string()))?;
    if !resp.status().is_success() {
        return Err(YtmError::Http {
            status: resp.status().as_u16(),
            message: "Source feed error".into(),
        });
    }
    let body = resp.text().await.map_err(|e| YtmError::Transport(e.to_string()))?;
    let trimmed = body.trim_start();
    if source.kind == "json_feed" || trimmed.starts_with('[') || trimmed.starts_with('{') {
        Ok(parse_json_feed_tracks(&body, &source.name))
    } else {
        Ok(parse_m3u_tracks(&body, &source.name))
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parses_m3u_and_json_plugin_feeds() {
        let m3u = "#EXTM3U\n#EXTINF:245,Daft Punk - Instant Crush\nhttps://example.com/instant.flac\n";
        let m_tracks = parse_m3u_tracks(m3u, "Lossless Feed");
        assert_eq!(m_tracks.len(), 1);
        assert_eq!(m_tracks[0].title, "Instant Crush");
        assert_eq!(m_tracks[0].artists[0].name, "Daft Punk");
        assert_eq!(m_tracks[0].video_id, "stream:https://example.com/instant.flac");
        assert_eq!(m_tracks[0].duration, Some(245.0));

        let json = r#"{"tracks":[{"title":"Strobe","artist":"deadmau5","url":"https://cdn.example.com/strobe.alac","duration":637}]}"#;
        let j_tracks = parse_json_feed_tracks(json, "EDM Hi-Res");
        assert_eq!(j_tracks.len(), 1);
        assert_eq!(j_tracks[0].title, "Strobe");
        assert_eq!(j_tracks[0].duration, Some(637.0));
    }
}
