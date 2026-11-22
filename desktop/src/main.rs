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
            println!("Pencarian YouTube Music: {}", q);
            match tube.search(&q).await {
                Ok(results) => {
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
                        }
                    });
                }
                Err(err) => {
                    eprintln!("Error pencarian: {}", err);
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
                let title = song.title.clone();
                let artist = song.artist.clone();

                ui.set_current_id(song.id);
                ui.set_current_title(title);
                ui.set_current_artist(artist);
                ui.set_is_playing(true);
                ui.set_time_text("Memuat stream…".into());

                tokio::spawn(async move {
                    println!("Memutar video: {}", video_id);
                    match tube.resolve_stream_url(&video_id).await {
                        Ok(url) => {
                            if let Err(e) = audio.play_url(&url).await {
                                eprintln!("Gagal memutar audio: {}", e);
                            } else {
                                let _ = slint::invoke_from_event_loop(move || {
                                    if let Some(ui) = ui_handle.upgrade() {
                                        ui.set_time_text("Memutar".into());
                                    }
                                });
                            }
                        }
                        Err(e) => {
                            eprintln!("Gagal resolusi stream: {}", e);
                            let _ = slint::invoke_from_event_loop(move || {
                                if let Some(ui) = ui_handle.upgrade() {
                                    ui.set_time_text("Gagal memuat".into());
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
    main_window.on_play_toggle(move || {
        let playing = audio_clone.toggle_play();
        println!("Toggle play: {}", playing);
    });

    // Next / Prev handler placeholders
    main_window.on_next_song(move || {
        println!("Next song");
    });

    main_window.on_prev_song(move || {
        println!("Prev song");
    });

    main_window.run()?;
    Ok(())
}
