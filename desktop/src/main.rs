mod audio;
mod innertube;

use audio::AudioPlayer;
use innertube::InnerTubeClient;
use slint::{ComponentHandle, Model, ModelRc, VecModel};
use std::rc::Rc;
use std::sync::Arc;

slint::include_modules!();

#[tokio::main]
async fn main() -> Result<(), Box<dyn std::error::Error>> {
    let main_window = MainWindow::new()?;

    let audio = Arc::new(AudioPlayer::new().expect("Failed to initialize audio output"));
    let tube = Arc::new(InnerTubeClient::new());

    // Search submit handler
    let window_weak = main_window.as_weak();
    let tube_clone = Arc::clone(&tube);
    main_window.on_search_submit(move |query| {
        let q = query.to_string();
        let ui_handle = window_weak.clone();
        let tube = Arc::clone(&tube_clone);

        tokio::spawn(async move {
            let _ = slint::invoke_from_event_loop({
                let ui = ui_handle.clone();
                let q_str = q.clone();
                move || {
                    if let Some(ui) = ui.upgrade() {
                        ui.set_status_text(format!("Mencari \"{}\"...", q_str).into());
                    }
                }
            });

            match tube.search(&q).await {
                Ok(results) => {
                    let count = results.len();
                    let song_models: Vec<SongData> = results
                        .into_iter()
                        .map(|s| SongData {
                            id: s.id.into(),
                            title: s.title.into(),
                            artist: s.artist.into(),
                            duration: s.duration.into(),
                        })
                        .collect();

                    let _ = slint::invoke_from_event_loop(move || {
                        if let Some(ui) = ui_handle.upgrade() {
                            let model = Rc::new(VecModel::from(song_models));
                            ui.set_search_results(ModelRc::from(model));
                            ui.set_status_text(format!("Ditemukan {} lagu", count).into());
                        }
                    });
                }
                Err(err) => {
                    eprintln!("Error pencarian: {}", err);
                    let _ = slint::invoke_from_event_loop(move || {
                        if let Some(ui) = ui_handle.upgrade() {
                            ui.set_status_text("Pencarian gagal, periksa koneksi internet".into());
                        }
                    });
                }
            }
        });
    });

    // Play song handler
    let window_weak = main_window.as_weak();
    let audio_clone = Arc::clone(&audio);
    let tube_clone = Arc::clone(&tube);
    main_window.on_play_song(move |idx| {
        let ui_handle = window_weak.clone();
        let audio = Arc::clone(&audio_clone);
        let tube = Arc::clone(&tube_clone);

        if let Some(ui) = window_weak.upgrade() {
            let results = ui.get_search_results();
            if let Some(song) = results.row_data(idx as usize) {
                let video_id = song.id.to_string();
                let duration_str = song.duration.to_string();
                ui.set_current_id(song.id);
                ui.set_current_title(song.title);
                ui.set_current_artist(song.artist);
                ui.set_is_playing(true);
                ui.set_time_text("Memuat audio...".into());

                tokio::spawn(async move {
                    println!("Memutar video: {}", video_id);
                    match audio.play_song(&video_id).await {
                        Ok(()) => {
                            let _ = slint::invoke_from_event_loop(move || {
                                if let Some(ui) = ui_handle.upgrade() {
                                    ui.set_time_text(format!("Memutar • {}", duration_str).into());
                                    ui.set_is_playing(true);
                                }
                            });
                        }
                        Err(e) => {
                            eprintln!("Gagal memutar lagu: {}", e);
                            let _ = slint::invoke_from_event_loop(move || {
                                if let Some(ui) = ui_handle.upgrade() {
                                    ui.set_time_text("Gagal memuat".into());
                                    ui.set_is_playing(false);
                                }
                            });
                        }
                    }
                });
            }
        }
    });

    // Toggle play handler
    let audio_clone = Arc::clone(&audio);
    let window_weak = main_window.as_weak();
    main_window.on_play_toggle(move || {
        let playing = audio_clone.toggle_play();
        if let Some(ui) = window_weak.upgrade() {
            ui.set_is_playing(playing);
        }
    });

    // Next song handler
    let window_weak = main_window.as_weak();
    main_window.on_next_song(move || {
        if let Some(ui) = window_weak.upgrade() {
            let results = ui.get_search_results();
            let current_id = ui.get_current_id();
            let total = results.row_count();
            if total > 0 {
                let mut current_idx = 0;
                for i in 0..total {
                    if let Some(s) = results.row_data(i) {
                        if s.id == current_id {
                            current_idx = i;
                            break;
                        }
                    }
                }
                let next_idx = (current_idx + 1) % total;
                ui.invoke_play_song(next_idx as i32);
            }
        }
    });

    // Prev song handler
    let window_weak = main_window.as_weak();
    main_window.on_prev_song(move || {
        if let Some(ui) = window_weak.upgrade() {
            let results = ui.get_search_results();
            let current_id = ui.get_current_id();
            let total = results.row_count();
            if total > 0 {
                let mut current_idx = 0;
                for i in 0..total {
                    if let Some(s) = results.row_data(i) {
                        if s.id == current_id {
                            current_idx = i;
                            break;
                        }
                    }
                }
                let prev_idx = if current_idx == 0 { total - 1 } else { current_idx - 1 };
                ui.invoke_play_song(prev_idx as i32);
            }
        }
    });

    // Initial load: Fetch real popular songs on startup
    {
        let ui_handle = main_window.as_weak();
        let tube = Arc::clone(&tube);
        tokio::spawn(async move {
            if let Ok(results) = tube.search("Hindia").await {
                let song_models: Vec<SongData> = results
                    .into_iter()
                    .map(|s| SongData {
                        id: s.id.into(),
                        title: s.title.into(),
                        artist: s.artist.into(),
                        duration: s.duration.into(),
                    })
                    .collect();

                let _ = slint::invoke_from_event_loop(move || {
                    if let Some(ui) = ui_handle.upgrade() {
                        let model = Rc::new(VecModel::from(song_models));
                        ui.set_search_results(ModelRc::from(model));
                        ui.set_status_text("Memuat rekomendasi Hindia".into());
                    }
                });
            }
        });
    }

    main_window.run()?;
    Ok(())
}
