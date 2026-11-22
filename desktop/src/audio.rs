use rodio::{Decoder, DeviceSinkBuilder, MixerDeviceSink, Player};
use std::fs::File;
use std::io::BufReader;
use std::path::{Path, PathBuf};
use std::sync::{Arc, Mutex};

pub struct AudioPlayer {
    _device_sink: MixerDeviceSink,
    player: Arc<Mutex<Player>>,
}

impl AudioPlayer {
    pub fn new() -> Result<Self, Box<dyn std::error::Error + Send + Sync>> {
        let device_sink = DeviceSinkBuilder::open_default_sink()?;
        let player = Player::connect_new(device_sink.mixer());
        Ok(Self {
            _device_sink: device_sink,
            player: Arc::new(Mutex::new(player)),
        })
    }

    /// Play local audio file (m4a / mp3 / wav / flac)
    pub fn play_file<P: AsRef<Path>>(&self, path: P) -> Result<(), Box<dyn std::error::Error + Send + Sync>> {
        let file = File::open(path)?;
        let reader = BufReader::new(file);
        let decoder = Decoder::new(reader)?;

        let player = self.player.lock().unwrap();
        player.clear();
        player.append(decoder);
        player.play();

        Ok(())
    }

    /// Ensure song is cached via yt-dlp and play immediately
    pub async fn play_song(&self, video_id: &str) -> Result<(), Box<dyn std::error::Error + Send + Sync>> {
        let current_exe = std::env::current_exe().unwrap_or_default();
        let current_dir = current_exe.parent().unwrap_or(Path::new(""));

        let candidate_cache_dirs = vec![
            PathBuf::from("desktop/cache"),
            PathBuf::from("cache"),
            current_dir.join("cache"),
        ];

        let mut cache_dir = candidate_cache_dirs[0].clone();
        for d in candidate_cache_dirs {
            if d.exists() || std::fs::create_dir_all(&d).is_ok() {
                cache_dir = d;
                break;
            }
        }

        let target_file = cache_dir.join(format!("{}.m4a", video_id));

        // If not already in cache, download via yt-dlp
        if !target_file.exists() || std::fs::metadata(&target_file)?.len() == 0 {
            let candidate_paths = vec![
                PathBuf::from("desktop/bin/yt-dlp.exe"),
                PathBuf::from("bin/yt-dlp.exe"),
                PathBuf::from("yt-dlp.exe"),
                current_dir.join("yt-dlp.exe"),
                current_dir.join("bin/yt-dlp.exe"),
                PathBuf::from(r"C:\Users\heri\serenade\desktop\bin\yt-dlp.exe"),
            ];

            let mut ytdlp = None;
            for p in candidate_paths {
                if p.exists() {
                    ytdlp = Some(p);
                    break;
                }
            }

            let cmd_bin = ytdlp.unwrap_or_else(|| PathBuf::from("yt-dlp"));

            let status = tokio::process::Command::new(&cmd_bin)
                .args([
                    "-f", "ba[ext=m4a]/ba",
                    "--no-warnings",
                    "-o", target_file.to_str().unwrap(),
                    &format!("https://www.youtube.com/watch?v={}", video_id),
                ])
                .status()
                .await?;

            if !status.success() {
                return Err(format!("yt-dlp download failed with status {:?}", status).into());
            }
        }

        self.play_file(&target_file)
    }

    pub fn toggle_play(&self) -> bool {
        let player = self.player.lock().unwrap();
        if player.is_paused() {
            player.play();
            true
        } else {
            player.pause();
            false
        }
    }

    pub fn is_playing(&self) -> bool {
        let player = self.player.lock().unwrap();
        !player.is_paused() && !player.empty()
    }

    pub fn stop(&self) {
        let player = self.player.lock().unwrap();
        player.stop();
    }

    pub fn set_volume(&self, vol: f32) {
        let player = self.player.lock().unwrap();
        player.set_volume(vol.clamp(0.0, 1.0));
    }
}
