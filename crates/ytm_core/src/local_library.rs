use std::fs;
use std::path::{Path, PathBuf};

use base64::engine::general_purpose::STANDARD;
use base64::Engine;
use lofty::file::{AudioFile, FileType};
use lofty::picture::MimeType;
use lofty::prelude::*;
use lofty::probe::Probe;
use serde::{Deserialize, Serialize};

use crate::error::YtmError;
use crate::models::{BrowseLink, Thumbnail, Track};
use crate::vault::app_data_dir;

const AUDIO_EXTS: &[&str] = &[
    "flac", "alac", "m4a", "mp4", "wav", "aiff", "aif", "mp3", "opus", "ogg", "oga", "webm",
];

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
#[serde(rename_all = "camelCase")]
pub struct LocalTrack {
    pub id: String,
    pub file_path: String,
    pub title: String,
    pub artist: String,
    pub album: Option<String>,
    pub duration: Option<f64>,
    pub codec: String,
    pub sample_rate: Option<u32>,
    pub bit_depth: Option<u32>,
    pub channels: Option<u8>,
    pub is_lossless: bool,
    pub size_bytes: u64,
    pub cover_data_url: Option<String>,
    pub track: Track,
}

#[derive(Debug, Clone, Default, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct LocalLibraryState {
    pub folders: Vec<String>,
    pub tracks: Vec<LocalTrack>,
}

pub fn local_folders_path() -> PathBuf {
    app_data_dir().join("local_folders.json")
}

pub fn local_index_path() -> PathBuf {
    app_data_dir().join("local_library.json")
}

pub fn default_folders() -> Vec<String> {
    if let Ok(raw) = fs::read_to_string(local_folders_path()) {
        if let Ok(list) = serde_json::from_str::<Vec<String>>(&raw) {
            if !list.is_empty() {
                return list;
            }
        }
    }
    if let Some(music) = dirs::audio_dir() {
        if music.exists() {
            return vec![music.to_string_lossy().into_owned()];
        }
    }
    Vec::new()
}

pub fn save_folders(folders: &[String]) -> Result<(), YtmError> {
    let p = local_folders_path();
    if let Some(parent) = p.parent() {
        fs::create_dir_all(parent).map_err(|e| YtmError::Audio(e.to_string()))?;
    }
    let json = serde_json::to_string_pretty(folders).map_err(|e| YtmError::Audio(e.to_string()))?;
    fs::write(p, json).map_err(|e| YtmError::Audio(e.to_string()))
}

pub fn load_local_library() -> LocalLibraryState {
    let folders = default_folders();
    let tracks = fs::read_to_string(local_index_path())
        .ok()
        .and_then(|raw| serde_json::from_str::<Vec<LocalTrack>>(&raw).ok())
        .unwrap_or_default()
        .into_iter()
        .filter(|t| Path::new(&t.file_path).exists())
        .collect();
    LocalLibraryState { folders, tracks }
}

fn codec_label_from(file_type: FileType, ext: &str) -> (&'static str, bool) {
    match file_type {
        FileType::Flac => ("FLAC", true),
        FileType::Wav => ("WAV PCM", true),
        FileType::Aiff => ("AIFF", true),
        FileType::Mp4 => {
            if ext.eq_ignore_ascii_case("alac") {
                ("ALAC", true)
            } else {
                ("M4A / ALAC-AAC", false)
            }
        }
        FileType::Opus => ("Opus", false),
        FileType::Vorbis => ("Vorbis", false),
        FileType::Mpeg => ("MP3", false),
        _ => ("Audio", false),
    }
}

pub fn inspect_audio_file(path: &Path) -> Option<LocalTrack> {
    let meta = fs::metadata(path).ok()?;
    let size_bytes = meta.len();
    let ext = path
        .extension()
        .and_then(|e| e.to_str())
        .unwrap_or("")
        .to_ascii_lowercase();
    if !AUDIO_EXTS.contains(&ext.as_str()) {
        return None;
    }

    let file_stem = path
        .file_stem()
        .and_then(|s| s.to_str())
        .unwrap_or("Unknown Track")
        .to_string();

    let mut title = file_stem.clone();
    let mut artist = String::from("Local Library");
    let mut album: Option<String> = None;
    let mut duration: Option<f64> = None;
    let mut sample_rate: Option<u32> = None;
    let mut bit_depth: Option<u32> = None;
    let mut channels: Option<u8> = None;
    let mut codec = ext.to_ascii_uppercase();
    let mut is_lossless = matches!(ext.as_str(), "flac" | "alac" | "wav" | "aiff" | "aif");
    let mut cover_data_url: Option<String> = None;

    if let Ok(probe) = Probe::open(path) {
        if let Ok(tagged) = probe.read() {
            let props = tagged.properties();
            let dur = props.duration().as_secs_f64();
            if dur > 0.0 {
                duration = Some(dur);
            }
            sample_rate = props.sample_rate();
            bit_depth = props.bit_depth().map(u32::from);
            channels = props.channels();

            let (label, lossless) = codec_label_from(tagged.file_type(), &ext);
            codec = label.to_string();
            is_lossless = lossless || bit_depth.is_some_and(|b| b >= 16) && matches!(tagged.file_type(), FileType::Flac | FileType::Wav | FileType::Aiff);

            if let Some(tag) = tagged.primary_tag().or_else(|| tagged.first_tag()) {
                if let Some(t) = tag.title().map(|s| s.trim().to_string()).filter(|s| !s.is_empty()) {
                    title = t;
                }
                if let Some(a) = tag.artist().map(|s| s.trim().to_string()).filter(|s| !s.is_empty()) {
                    artist = a;
                }
                if let Some(alb) = tag.album().map(|s| s.trim().to_string()).filter(|s| !s.is_empty()) {
                    album = Some(alb);
                }
                if let Some(pic) = tag.pictures().first() {
                    let mime = pic
                        .mime_type()
                        .map(MimeType::as_str)
                        .unwrap_or("image/jpeg");
                    cover_data_url = Some(format!("data:{mime};base64,{}", STANDARD.encode(pic.data())));
                }
            }
        }
    }

    let path_str = path.to_string_lossy().into_owned();
    let video_id = format!("local:{path_str}");
    let thumbs = cover_data_url
        .as_ref()
        .map(|url| {
            vec![Thumbnail {
                url: url.clone(),
                width: 512,
                height: 512,
            }]
        })
        .unwrap_or_default();

    let track = Track {
        video_id: video_id.clone(),
        title: title.clone(),
        artists: vec![BrowseLink {
            name: artist.clone(),
            browse_id: None,
        }],
        album: album.as_ref().map(|a| BrowseLink {
            name: a.clone(),
            browse_id: None,
        }),
        duration,
        thumbnails: thumbs,
        is_explicit: false,
        is_video: false,
        set_video_id: None,
        note: Some(
            match (sample_rate, bit_depth) {
                (Some(sr), Some(bd)) => format!("{codec} {bd}-bit/{:.1}kHz", sr as f64 / 1000.0),
                (Some(sr), None) => format!("{codec} {:.1}kHz", sr as f64 / 1000.0),
                _ => codec.clone(),
            },
        ),
        plays: None,
    };

    Some(LocalTrack {
        id: video_id,
        file_path: path_str,
        title,
        artist,
        album,
        duration,
        codec,
        sample_rate,
        bit_depth,
        channels,
        is_lossless,
        size_bytes,
        cover_data_url,
        track,
    })
}

fn walk_folder(dir: &Path, out: &mut Vec<LocalTrack>, limit: usize) {
    if out.len() >= limit {
        return;
    }
    let Ok(entries) = fs::read_dir(dir) else {
        return;
    };
    for entry in entries.flatten() {
        if out.len() >= limit {
            break;
        }
        let path = entry.path();
        if path.is_dir() {
            walk_folder(&path, out, limit);
        } else if path.is_file() {
            if let Some(track) = inspect_audio_file(&path) {
                out.push(track);
            }
        }
    }
}

pub fn scan_local_folders(folders: &[String]) -> Result<LocalLibraryState, YtmError> {
    let mut tracks = Vec::new();
    for folder in folders {
        let path = PathBuf::from(folder);
        if path.is_dir() {
            walk_folder(&path, &mut tracks, 2500);
        }
    }
    tracks.sort_by(|a, b| a.title.to_lowercase().cmp(&b.title.to_lowercase()));
    let idx_path = local_index_path();
    if let Some(parent) = idx_path.parent() {
        fs::create_dir_all(parent).map_err(|e| YtmError::Audio(e.to_string()))?;
    }
    let json = serde_json::to_string_pretty(&tracks).map_err(|e| YtmError::Audio(e.to_string()))?;
    fs::write(idx_path, json).map_err(|e| YtmError::Audio(e.to_string()))?;
    Ok(LocalLibraryState {
        folders: folders.to_vec(),
        tracks,
    })
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn scans_wav_pcm_file_in_temp_folder() {
        let dir = std::env::temp_dir().join("vetrowave_local_scan_test");
        let _ = fs::remove_dir_all(&dir);
        fs::create_dir_all(&dir).unwrap();
        let wav = dir.join("HiResSample.wav");
        // Minimal valid 44-byte RIFF/WAVE header + 4800 bytes PCM (48kHz 16-bit mono 0.05s)
        let mut bytes = Vec::with_capacity(44 + 4800);
        bytes.extend_from_slice(b"RIFF");
        bytes.extend_from_slice(&(36u32 + 4800).to_le_bytes());
        bytes.extend_from_slice(b"WAVEfmt ");
        bytes.extend_from_slice(&16u32.to_le_bytes());
        bytes.extend_from_slice(&1u16.to_le_bytes());
        bytes.extend_from_slice(&1u16.to_le_bytes());
        bytes.extend_from_slice(&48000u32.to_le_bytes());
        bytes.extend_from_slice(&(48000u32 * 2).to_le_bytes());
        bytes.extend_from_slice(&2u16.to_le_bytes());
        bytes.extend_from_slice(&16u16.to_le_bytes());
        bytes.extend_from_slice(b"data");
        bytes.extend_from_slice(&4800u32.to_le_bytes());
        bytes.resize(44 + 4800, 0);
        fs::write(&wav, &bytes).unwrap();

        let item = inspect_audio_file(&wav).unwrap();
        assert_eq!(item.title, "HiResSample");
        assert!(item.is_lossless);
        assert_eq!(item.sample_rate, Some(48000));
        assert!(item.id.starts_with("local:"));

        let _ = fs::remove_dir_all(&dir);
    }
}
