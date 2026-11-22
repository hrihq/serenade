use rodio::{Decoder, DeviceSinkBuilder, MixerDeviceSink, Player};
use std::io::Cursor;
use std::sync::{Arc, Mutex};

pub struct AudioPlayer {
    _device_sink: MixerDeviceSink,
    player: Arc<Mutex<Player>>,
    http: reqwest::Client,
}

impl AudioPlayer {
    pub fn new() -> Result<Self, Box<dyn std::error::Error + Send + Sync>> {
        let device_sink = DeviceSinkBuilder::open_default_sink()?;
        let player = Player::connect_new(device_sink.mixer());
        Ok(Self {
            _device_sink: device_sink,
            player: Arc::new(Mutex::new(player)),
            http: reqwest::Client::new(),
        })
    }

    /// Download stream bytes and play immediately
    pub async fn play_url(&self, url: &str) -> Result<(), Box<dyn std::error::Error + Send + Sync>> {
        let resp = self.http.get(url).send().await?;
        let bytes = resp.bytes().await?;
        let cursor = Cursor::new(bytes);

        let decoder = Decoder::new(cursor)?;
        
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
