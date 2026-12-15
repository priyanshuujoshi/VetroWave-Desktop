use std::fs::{self, File};
use std::io::Write;
use std::path::{Path, PathBuf};
use std::time::{SystemTime, UNIX_EPOCH};

use lofty::config::WriteOptions;
use lofty::picture::{MimeType, Picture, PictureType};
use lofty::prelude::*;
use lofty::probe::Probe;
use lofty::tag::Tag;
use serde::{Deserialize, Serialize};

use crate::error::YtmError;
use crate::innertube::YtmClient;
use crate::models::Track;
use crate::vault::app_data_dir;

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
#[serde(rename_all = "camelCase")]
pub struct OfflineDownload {
    pub video_id: String,
    pub title: String,
    pub artist: String,
    pub album: Option<String>,
    pub duration: Option<f64>,
    pub file_path: String,
    pub cover_path: Option<String>,
    pub codec: String,
    pub size_bytes: u64,
    pub downloaded_at: i64,
    pub track: Track,
}

pub fn downloads_dir() -> PathBuf {
    app_data_dir().join("downloads")
}

pub fn downloads_index_path() -> PathBuf {
    downloads_dir().join("index.json")
}

fn sanitize_filename(raw: &str) -> String {
    let clean: String = raw
        .chars()
        .map(|c| {
            if c.is_ascii_alphanumeric() || c == '-' || c == '_' {
                c
            } else {
                '_'
            }
        })
        .collect();
    if clean.is_empty() {
        "track".to_string()
    } else {
        clean
    }
}

pub fn load_downloads_index(path: &Path) -> Vec<OfflineDownload> {
    let Ok(raw) = fs::read_to_string(path) else {
        return Vec::new();
    };
    let mut items: Vec<OfflineDownload> = serde_json::from_str(&raw).unwrap_or_default();
    items.retain(|item| Path::new(&item.file_path).exists());
    items
}

pub fn save_downloads_index(path: &Path, items: &[OfflineDownload]) -> Result<(), YtmError> {
    if let Some(parent) = path.parent() {
        fs::create_dir_all(parent).map_err(|e| YtmError::Audio(e.to_string()))?;
    }
    let json = serde_json::to_string_pretty(items).map_err(|e| YtmError::Audio(e.to_string()))?;
    fs::write(path, json).map_err(|e| YtmError::Audio(e.to_string()))
}

pub fn find_offline_file(video_id: &str) -> Option<PathBuf> {
    let items = load_downloads_index(&downloads_index_path());
    items
        .into_iter()
        .find(|item| item.video_id == video_id)
        .map(|item| PathBuf::from(item.file_path))
        .filter(|p| p.exists())
}

pub fn list_downloads() -> Vec<OfflineDownload> {
    load_downloads_index(&downloads_index_path())
}

pub fn remove_download(video_id: &str) -> Result<Vec<OfflineDownload>, YtmError> {
    let index_path = downloads_index_path();
    let mut items = load_downloads_index(&index_path);
    let mut remaining = Vec::with_capacity(items.len());
    for item in items.drain(..) {
        if item.video_id == video_id {
            let _ = fs::remove_file(&item.file_path);
            if let Some(ref cover) = item.cover_path {
                let _ = fs::remove_file(cover);
            }
        } else {
            remaining.push(item);
        }
    }
    save_downloads_index(&index_path, &remaining)?;
    Ok(remaining)
}

/// Embeds title, artist, album, comment, and optional front cover image directly into `audio_path`.
pub fn embed_audio_metadata(
    audio_path: &Path,
    title: &str,
    artist: &str,
    album: Option<&str>,
    cover_bytes: Option<&[u8]>,
) -> bool {
    let Ok(probe) = Probe::open(audio_path) else {
        return false;
    };
    let Ok(mut tagged_file) = probe.read() else {
        return false;
    };
    let tag_type = tagged_file.primary_tag_type();
    if tagged_file.tag(tag_type).is_none() {
        tagged_file.insert_tag(Tag::new(tag_type));
    }
    let Some(tag) = tagged_file.tag_mut(tag_type) else {
        return false;
    };
    tag.set_title(title.to_string());
    if !artist.trim().is_empty() {
        tag.set_artist(artist.to_string());
    }
    if let Some(alb) = album.filter(|a| !a.trim().is_empty()) {
        tag.set_album(alb.to_string());
    }
    tag.set_comment("Downloaded offline with VetroWave".to_string());
    if let Some(bytes) = cover_bytes.filter(|b| !b.is_empty()) {
        let mime = if bytes.starts_with(&[0x89, 0x50, 0x4E, 0x47]) {
            MimeType::Png
        } else {
            MimeType::Jpeg
        };
        let pic = Picture::unchecked(bytes.to_vec())
            .pic_type(PictureType::CoverFront)
            .mime_type(mime)
            .build();
        tag.push_picture(pic);
    }
    tag.save_to_path(audio_path, WriteOptions::default()).is_ok()
}

/// Downloads a YouTube Music track to local disk and embeds tags & artwork inside the file.
pub async fn download_track_offline(
    ytm: &YtmClient,
    track: &Track,
) -> Result<OfflineDownload, YtmError> {
    // Prefer M4A/MP4 container first so iTunes/MP4 atoms (`©nam`, `©ART`, `covr`) embed cleanly.
    let stream = match ytm.resolve_stream(&track.video_id, false).await {
        Ok(s) if !s.is_hls => s,
        _ => ytm.resolve_stream(&track.video_id, true).await?,
    };
    if stream.is_hls {
        return Err(YtmError::Audio(
            "Live/HLS-only streams cannot be saved offline yet".into(),
        ));
    }

    let dir = downloads_dir();
    fs::create_dir_all(&dir).map_err(|e| YtmError::Audio(e.to_string()))?;

    let ext = if stream.mime_type.contains("mp4") || stream.mime_type.contains("m4a") {
        "m4a"
    } else if stream.mime_type.contains("webm") {
        "webm"
    } else {
        "m4a"
    };
    let safe_id = sanitize_filename(&track.video_id);
    let audio_path = dir.join(format!("{safe_id}.{ext}"));

    let resp = ytm
        .http()
        .get(&stream.url)
        .header("User-Agent", &stream.user_agent)
        .send()
        .await
        .map_err(|e| YtmError::Transport(e.to_string()))?;
    if !resp.status().is_success() {
        return Err(YtmError::Http {
            status: resp.status().as_u16(),
            message: "Download stream failed".into(),
        });
    }
    let audio_bytes = resp
        .bytes()
        .await
        .map_err(|e| YtmError::Transport(e.to_string()))?;

    let mut file = File::create(&audio_path).map_err(|e| YtmError::Audio(e.to_string()))?;
    file.write_all(&audio_bytes)
        .map_err(|e| YtmError::Audio(e.to_string()))?;
    file.flush().map_err(|e| YtmError::Audio(e.to_string()))?;

    let mut cover_bytes: Option<Vec<u8>> = None;
    let mut cover_path_str: Option<String> = None;
    if let Some(thumb) = track.thumbnails.last().or_else(|| track.thumbnails.first()) {
        if let Ok(img_resp) = ytm.http().get(&thumb.url).send().await {
            if img_resp.status().is_success() {
                if let Ok(bytes) = img_resp.bytes().await {
                    let cover_file = dir.join(format!("{safe_id}.jpg"));
                    if fs::write(&cover_file, &bytes).is_ok() {
                        cover_path_str = Some(cover_file.to_string_lossy().into_owned());
                    }
                    cover_bytes = Some(bytes.to_vec());
                }
            }
        }
    }

    let artist = track
        .artists
        .iter()
        .map(|a| a.name.as_str())
        .collect::<Vec<_>>()
        .join(", ");
    let album = track.album.as_ref().map(|a| a.name.as_str());
    let _ = embed_audio_metadata(
        &audio_path,
        &track.title,
        &artist,
        album,
        cover_bytes.as_deref(),
    );

    let size_bytes = fs::metadata(&audio_path).map(|m| m.len()).unwrap_or(audio_bytes.len() as u64);
    let now = SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map(|d| d.as_secs() as i64)
        .unwrap_or(0);

    let entry = OfflineDownload {
        video_id: track.video_id.clone(),
        title: track.title.clone(),
        artist,
        album: track.album.as_ref().map(|a| a.name.clone()),
        duration: stream.duration.or(track.duration),
        file_path: audio_path.to_string_lossy().into_owned(),
        cover_path: cover_path_str,
        codec: stream.codec_label().to_string(),
        size_bytes,
        downloaded_at: now,
        track: track.clone(),
    };

    let index_path = downloads_index_path();
    let mut items = load_downloads_index(&index_path);
    items.retain(|item| item.video_id != entry.video_id);
    items.insert(0, entry.clone());
    save_downloads_index(&index_path, &items)?;
    Ok(entry)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn offline_index_roundtrip_and_missing_cleanup() {
        let dir = std::env::temp_dir().join("vetrowave_dl_test");
        let _ = fs::remove_dir_all(&dir);
        fs::create_dir_all(&dir).unwrap();
        let file = dir.join("abc123.m4a");
        fs::write(&file, b"dummy").unwrap();
        let idx = dir.join("index.json");

        let entry = OfflineDownload {
            video_id: "abc123".into(),
            title: "Nightlight".into(),
            artist: "Illenium".into(),
            album: Some("Ascend".into()),
            duration: Some(212.0),
            file_path: file.to_string_lossy().into_owned(),
            cover_path: None,
            codec: "AAC".into(),
            size_bytes: 5,
            downloaded_at: 1000,
            track: Track {
                video_id: "abc123".into(),
                title: "Nightlight".into(),
                artists: vec![],
                album: None,
                duration: Some(212.0),
                thumbnails: vec![],
                is_explicit: false,
                is_video: false,
                set_video_id: None,
                note: None,
                plays: None,
            },
        };
        save_downloads_index(&idx, &[entry]).unwrap();
        let loaded = load_downloads_index(&idx);
        assert_eq!(loaded.len(), 1);
        assert_eq!(loaded[0].title, "Nightlight");

        fs::remove_file(&file).unwrap();
        assert!(load_downloads_index(&idx).is_empty());
        let _ = fs::remove_dir_all(&dir);
    }
}
