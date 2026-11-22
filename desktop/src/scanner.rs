use std::path::{Path, PathBuf};

#[derive(Debug, Clone)]
pub struct LocalTrack {
    pub path: PathBuf,
    pub title: String,
    pub artist: String,
    pub size_desc: String,
}

pub struct LocalScanner;

impl LocalScanner {
    /// Get standard music directories on Windows/Desktop
    pub fn default_music_dirs() -> Vec<PathBuf> {
        let mut dirs = Vec::new();

        if let Ok(user_profile) = std::env::var("USERPROFILE") {
            let p = PathBuf::from(&user_profile);
            dirs.push(p.join("Music"));
            dirs.push(p.join("Downloads").join("Audio"));
            dirs.push(p.join("Downloads"));
        }

        dirs.retain(|d| d.exists());
        dirs
    }

    /// Recursively scan directories for audio files (.mp3, .flac, .wav, .m4a, .aac, .ogg)
    pub fn scan_directories(dirs: &[PathBuf], max_depth: usize) -> Vec<LocalTrack> {
        let mut tracks = Vec::new();
        let mut visited = std::collections::HashSet::new();

        for dir in dirs {
            Self::scan_dir_recursive(dir, 0, max_depth, &mut visited, &mut tracks);
        }
        tracks
    }

    fn scan_dir_recursive(
        dir: &Path,
        depth: usize,
        max_depth: usize,
        visited: &mut std::collections::HashSet<PathBuf>,
        out: &mut Vec<LocalTrack>,
    ) {
        if depth > max_depth {
            return;
        }

        let Ok(entries) = std::fs::read_dir(dir) else {
            return;
        };

        for entry in entries.flatten() {
            let path = entry.path();
            if path.is_dir() {
                // Don't recurse into hidden or system folders
                if let Some(name) = path.file_name().and_then(|n| n.to_str()) {
                    if !name.starts_with('.') && name != "node_modules" && name != "AppData" {
                        Self::scan_dir_recursive(&path, depth + 1, max_depth, visited, out);
                    }
                }
            } else if path.is_file() {
                if let Some(ext) = path.extension().and_then(|e| e.to_str()) {
                    let ext_lower = ext.to_lowercase();
                    if matches!(ext_lower.as_str(), "mp3" | "flac" | "wav" | "m4a" | "aac" | "ogg") {
                        if visited.insert(path.clone()) {
                            if let Some(track) = Self::parse_track(&path) {
                                out.push(track);
                            }
                        }
                    }
                }
            }
        }
    }

    fn parse_track(path: &Path) -> Option<LocalTrack> {
        let file_stem = path.file_stem()?.to_str()?;
        let (artist, title) = if let Some((a, t)) = file_stem.split_once(" - ") {
            (a.trim().to_string(), t.trim().to_string())
        } else {
            ("Audio Lokal".to_string(), file_stem.trim().to_string())
        };

        let size_bytes = std::fs::metadata(path).map(|m| m.len()).unwrap_or(0);
        let size_mb = size_bytes as f64 / (1024.0 * 1024.0);
        let size_desc = if size_mb >= 1.0 {
            format!("{:.1} MB", size_mb)
        } else {
            format!("{} KB", size_bytes / 1024)
        };

        Some(LocalTrack {
            path: path.to_path_buf(),
            title,
            artist,
            size_desc,
        })
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_local_scan() {
        let dirs = LocalScanner::default_music_dirs();
        println!("Scanning dirs: {:?}", dirs);
        let tracks = LocalScanner::scan_directories(&dirs, 2);
        println!("Found {} local tracks", tracks.len());
        for t in tracks.iter().take(5) {
            println!("  [{}] {} - {} ({})", t.size_desc, t.artist, t.title, t.path.display());
        }
    }

    #[test]
    fn test_play_local_file() {
        let dirs = LocalScanner::default_music_dirs();
        let tracks = LocalScanner::scan_directories(&dirs, 2);
        if let Some(track) = tracks.first() {
            let player = crate::audio::AudioPlayer::new().expect("Init player");
            let res = player.play_file(&track.path);
            assert!(res.is_ok(), "Must be able to play local file");
            println!("Successfully decoded and started playing local track: {}", track.title);
        }
    }
}
