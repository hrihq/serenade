mod audio;
mod innertube;
mod scanner;

use audio::AudioPlayer;
use innertube::InnerTubeClient;
use scanner::{LocalScanner, LocalTrack};
use slint::{ComponentHandle, Model, ModelRc, VecModel};
use std::path::PathBuf;
use std::rc::Rc;
use std::sync::{Arc, Mutex};

slint::include_modules!();

#[tokio::main]
async fn main() -> Result<(), Box<dyn std::error::Error>> {
    let main_window = MainWindow::new()?;

    let audio = Arc::new(AudioPlayer::new().expect("Failed to initialize audio output"));
    let tube = Arc::new(InnerTubeClient::new());

    // In-memory cache for online recommendations and local scanned songs
    let online_cache: Arc<Mutex<Vec<SongData>>> = Arc::new(Mutex::new(Vec::new()));
    let local_cache: Arc<Mutex<Vec<SongData>>> = Arc::new(Mutex::new(Vec::new()));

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
                            is_local: false,
                        })
                        .collect();

                    let _ = slint::invoke_from_event_loop(move || {
                        if let Some(ui) = ui_handle.upgrade() {
                            let model = Rc::new(VecModel::from(song_models));
                            ui.set_search_results(ModelRc::from(model));
                            ui.set_status_text(format!("Ditemukan {} lagu dari YouTube Music", count).into());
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

    // Play song handler (Hybrid: plays local file or streams online)
    let window_weak = main_window.as_weak();
    let audio_clone = Arc::clone(&audio);
    main_window.on_play_song(move |idx| {
        let ui_handle = window_weak.clone();
        let audio = Arc::clone(&audio_clone);

        if let Some(ui) = window_weak.upgrade() {
            let results = ui.get_search_results();
            if let Some(song) = results.row_data(idx as usize) {
                let song_id = song.id.to_string();
                let duration_str = song.duration.to_string();
                let is_local = song.is_local;

                ui.set_current_id(song.id);
                ui.set_current_title(song.title);
                ui.set_current_artist(song.artist);
                ui.set_is_playing(true);

                if is_local {
                    ui.set_time_text("Memutar dari PC • Offline".into());
                    let path = PathBuf::from(&song_id);
                    if let Err(e) = audio.play_file(&path) {
                        eprintln!("Gagal memutar file lokal: {}", e);
                        ui.set_time_text("Gagal memutar file lokal".into());
                        ui.set_is_playing(false);
                    } else {
                        ui.set_time_text(format!("Memutar • Lokal ({})", duration_str).into());
                    }
                } else {
                    ui.set_time_text("Streaming audio...".into());
                    tokio::spawn(async move {
                        println!("Streaming online song: {}", song_id);
                        match audio.stream_song(&song_id).await {
                            Ok(()) => {
                                let _ = slint::invoke_from_event_loop(move || {
                                    if let Some(ui) = ui_handle.upgrade() {
                                        ui.set_time_text(format!("Memutar • Stream ({})", duration_str).into());
                                        ui.set_is_playing(true);
                                    }
                                });
                            }
                            Err(e) => {
                                eprintln!("Gagal streaming lagu: {}", e);
                                let _ = slint::invoke_from_event_loop(move || {
                                    if let Some(ui) = ui_handle.upgrade() {
                                        ui.set_time_text("Gagal streaming".into());
                                        ui.set_is_playing(false);
                                    }
                                });
                            }
                        }
                    });
                }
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

    // Tab selected handler
    let window_weak = main_window.as_weak();
    let online_cache_tab = Arc::clone(&online_cache);
    let local_cache_tab = Arc::clone(&local_cache);
    let scan_fn = {
        let local_cache = Arc::clone(&local_cache);
        move || -> Vec<SongData> {
            let dirs = LocalScanner::default_music_dirs();
            let tracks: Vec<LocalTrack> = LocalScanner::scan_directories(&dirs, 2);
            let models: Vec<SongData> = tracks
                .into_iter()
                .map(|t| SongData {
                    id: t.path.to_string_lossy().to_string().into(),
                    title: t.title.into(),
                    artist: t.artist.into(),
                    duration: t.size_desc.into(),
                    is_local: true,
                })
                .collect();
            let mut lc = local_cache.lock().unwrap();
            *lc = models.clone();
            models
        }
    };

    let scan_fn_rescan = scan_fn.clone();
    main_window.on_rescan_local(move || {
        let models = scan_fn_rescan();
        let count = models.len();
        if let Some(ui) = window_weak.upgrade() {
            let model = Rc::new(VecModel::from(models));
            ui.set_search_results(ModelRc::from(model));
            ui.set_status_text(format!("Ditemukan {} file audio di PC", count).into());
        }
    });

    let window_weak = main_window.as_weak();
    let scan_fn_tab = scan_fn.clone();
    main_window.on_tab_selected(move |tab| {
        if let Some(ui) = window_weak.upgrade() {
            match tab {
                0 => {
                    // Beranda
                    let songs = online_cache_tab.lock().unwrap().clone();
                    let count = songs.len();
                    let model = Rc::new(VecModel::from(songs));
                    ui.set_search_results(ModelRc::from(model));
                    ui.set_status_text(format!("Menampilkan {} lagu YouTube Music", count).into());
                }
                2 => {
                    // Musik Lokal
                    let cached = local_cache_tab.lock().unwrap().clone();
                    let songs = if cached.is_empty() {
                        scan_fn_tab()
                    } else {
                        cached
                    };
                    let count = songs.len();
                    let model = Rc::new(VecModel::from(songs));
                    ui.set_search_results(ModelRc::from(model));
                    ui.set_status_text(format!("{} lagu lokal ditemukan di komputer", count).into());
                }
                _ => {}
            }
        }
    });

    // Initial load: Fetch popular songs on startup
    {
        let ui_handle = main_window.as_weak();
        let tube = Arc::clone(&tube);
        let online_cache_init = Arc::clone(&online_cache);
        let local_cache_init = Arc::clone(&local_cache);

        // Pre-scan local songs in background
        tokio::spawn(async move {
            let dirs = LocalScanner::default_music_dirs();
            let tracks = LocalScanner::scan_directories(&dirs, 2);
            let models: Vec<SongData> = tracks
                .into_iter()
                .map(|t| SongData {
                    id: t.path.to_string_lossy().to_string().into(),
                    title: t.title.into(),
                    artist: t.artist.into(),
                    duration: t.size_desc.into(),
                    is_local: true,
                })
                .collect();
            let mut lc = local_cache_init.lock().unwrap();
            *lc = models;
        });

        tokio::spawn(async move {
            if let Ok(results) = tube.search("Hindia").await {
                let song_models: Vec<SongData> = results
                    .into_iter()
                    .map(|s| SongData {
                        id: s.id.into(),
                        title: s.title.into(),
                        artist: s.artist.into(),
                        duration: s.duration.into(),
                        is_local: false,
                    })
                    .collect();

                let mut oc = online_cache_init.lock().unwrap();
                *oc = song_models.clone();

                let _ = slint::invoke_from_event_loop(move || {
                    if let Some(ui) = ui_handle.upgrade() {
                        let model = Rc::new(VecModel::from(song_models));
                        ui.set_search_results(ModelRc::from(model));
                        ui.set_status_text("Katalog Hindia siap diputar".into());
                    }
                });
            }
        });
    }

    main_window.run()?;
    Ok(())
}
