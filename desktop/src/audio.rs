use rodio::{Decoder, DeviceSinkBuilder, MixerDeviceSink, Player};
use std::io::Cursor;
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

    /// Stream audio directly into memory buffer (RAM) and play immediately without saving to disk.
    pub async fn stream_song(&self, video_id: &str) -> Result<(), Box<dyn std::error::Error + Send + Sync>> {
        let current_exe = std::env::current_exe().unwrap_or_default();
        let current_dir = current_exe.parent().unwrap_or(Path::new(""));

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

        // Pipe raw stream bytes directly to stdout buffer in RAM (NO FILE ON DISK)
        let output = tokio::process::Command::new(&cmd_bin)
            .args([
                "-f", "ba[ext=m4a]/ba",
                "--no-warnings",
                "-o", "-",
                &format!("https://www.youtube.com/watch?v={}", video_id),
            ])
            .output()
            .await?;

        if !output.status.success() || output.stdout.is_empty() {
            let err = String::from_utf8_lossy(&output.stderr);
            return Err(format!("Gagal streaming audio: {}", err).into());
        }

        let cursor = Cursor::new(output.stdout);
        let decoder = Decoder::new(cursor)?;

        let player = self.player.lock().unwrap();
        player.clear();
        player.append(decoder);
        player.play();

        Ok(())
    }

    /// Play local audio file directly from disk (MP3, FLAC, WAV, M4A, etc.)
    pub fn play_file<P: AsRef<Path>>(&self, path: P) -> Result<(), Box<dyn std::error::Error + Send + Sync>> {
        let file = std::fs::File::open(path)?;
        let reader = std::io::BufReader::new(file);
        let decoder = Decoder::new(reader)?;

        let player = self.player.lock().unwrap();
        player.clear();
        player.append(decoder);
        player.play();

        Ok(())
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

    #[allow(dead_code)]
    pub fn is_playing(&self) -> bool {
        let player = self.player.lock().unwrap();
        !player.is_paused() && !player.empty()
    }

    #[allow(dead_code)]
    pub fn stop(&self) {
        let player = self.player.lock().unwrap();
        player.stop();
    }

    #[allow(dead_code)]
    pub fn set_volume(&self, vol: f32) {
        let player = self.player.lock().unwrap();
        player.set_volume(vol.clamp(0.0, 1.0));
    }
}
