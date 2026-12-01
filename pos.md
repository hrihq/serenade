# POS — Konteks Proyek Serenade

Baca file ini dulu di session baru sebelum kerja apa pun di repo ini.
Instruksi tetap terbaru: JANGAN PERNAH build atau test lokal Android; selalu gunakan GitHub Actions. Equalizer tetap DIHAPUS. JANGAN RILIS (release/tag/situs) kecuali user bilang eksplisit "rilis"; build CI + commit kode boleh, publikasi tunggu perintah. Versi kode mobile aktif: **1.30 / versionCode 38** (lihat changelog paling akhir). System overlay Dynamic Island di luar app (`SYSTEM_ALERT_WINDOW`), login YouTube Music & Spotify via WebView cookie (`SAPISID`, `sp_dc`), kartu tumpuk swipeable + dynamic expand di Home, FlowRow palet warna + animasi tema, transisi tab directional slide non-bounce, dan motion blur di navbar/island diimplementasikan. Desktop on hold.
Terakhir diperbarui: 2026-11-22. Lihat catatan paling akhir.

## Identitas

- App: **Serenade** — music player Android, streaming katalog YouTube Music.
- Package: `com.serenade.app` · Repo: `hrihq/serenade` (GitHub, private).
- Lokal: `C:\Users\heri\serenade` · APK hasil: `C:\Users\heri\serenade\apk\`.
- Rilis situs publik terakhir: **1.23** (versionCode 27). Kode mobile lokal & repo saat ini: **1.28 / versionCode 36** (CI sukses; tahan publikasi ke situs hingga instruksi user). Klien Desktop: **desktop/** (Pure Rust, tanpa webview).
- **DUA APK TERPISAH (jangan digabung — permintaan user):**
  - `modern` — Android 13+ (minSdk 33), liquid glass penuh (backdrop).
  - `legacy` — Android 10–12 (minSdk 29), UI solid tanpa kaca.
  Source set: `app/src/modern/` (glass/ + AppShell glass) vs
  `app/src/legacy/` (AppShell solid + LegacyNavBar). Kode fitur di `main/`.
  Artifact CI: `serenade-modern-apk`, `serenade-legacy-apk`.
- **Google login DIHAPUS TOTAL** (permintaan user; jaringan user memblokir
  DNS youtube.com + consent gagal). App langsung masuk tanpa akun.
  File GoogleLoginScreen/TvAuth dihapus; play-services-auth dihapus.
  YouTubeSession masih ada (InnerTube.authHeader, selalu null sekarang).
- Asal: user minta app seperti auralys.net. Hasil bongkar APK Auralys 4.1.0:
  itu rebrand **Metrolist**; musiknya dari YouTube Music InnerTube, bukan
  server rahasia. Serenade dibangun dengan pipeline sama yang diverifikasi live.
- Catatan kepemilikan: repo GitHub masih atas akun `hrihq` (token di PC ini),
  user pernah bilang "itu bukan aku" — bila user mau pindah repo, butuh
  username GitHub dia + login kredensial dia sendiri.

## Stack

- AGP 9.2.1 / Gradle 9.4.1 / Kotlin 2.4.20 · compileSdk 37, minSdk 33, targetSdk 36.
- UI: Compose + **miuix 0.9.4** (liquid glass) + kyant0/backdrop 2.0.1.
- Playback: Media3 1.8.0 (ExoPlayer + MediaSessionService).
- Gambar: Coil 2.7.0 · Login: play-services-auth 21.3.0 (Authorization API).
- Stream: NewPipeExtractor v0.27.1 (JitPack) + Rhino 1.8.1.
- Lirik: lrclib.net. Ikon: material-icons-extended. Tanpa emoji di UI.

## Pipeline musik (terverifikasi)

- Katalog/metadata: InnerTube `POST https://music.youtube.com/youtubei/v1/{endpoint}`
  client WEB_REMIX (clientName 67, versi 1.20260707.12.00), tanpa login/key.
  search (params Songs `EgWKAQIIAWoKEAkQBRAKEAMQBA==`), browse FEmusic_home,
  browse VLPL…, next radio `RDAMVM<videoId>`.
- URL stream: JANGAN dari InnerTube player (SABR-only/cipher). Pakai NPE:
  `getStreamExtractor(watch?v=ID).fetchPage()` → audioStreams itag 140/251.
- Login opsional: Bearer token + X-Goog-AuthUser: 0. Bila request Bearer
  gagal/kosong → fallback otomatis tanpa login (InnerTube.post).
- Skill terkait: `youtube-music-streaming` (detail API + jebakan).

## Peta file penting

- `app/src/main/java/com/serenade/app/`
  - `SerenadeApp.kt` — singleton engine+library; tick widget 450ms/5s; refresh token.
  - `MainActivity.kt` — onboarding/login/AppShell (tema tanpa AnimatedContent).
  - `data/InnerTube.kt` — klien katalog + parser + fallback auth + guard body kosong.
  - `data/StreamResolver.kt` — NPE init + cache URL.
  - `data/TvAuth.kt` — device flow TV (cadangan login) + accountInfo.
  - `data/YouTubeSession.kt` — state sesi (SharedPreferences serenade_session).
  - `data/LibraryStore.kt` — favorit, riwayat, searches, playlist lokal, **play_log.json** (events).
  - `data/Stats.kt` — topArtists/topSongs/totalMinutes/monthly (RecapPeriod MONTH/YEAR/ALL).
  - `data/Model.kt` — Song, HomeShelf, PlayEvent, LocalPlaylist, Lyrics, dll.
  - `playback/PlaybackEngine.kt` — antrian, resolve, recordPlay, error handling.
  - `playback/PlaybackService.kt` — notifikasi media SATU jalur (anti-stuck/dobel).
  - `ui/navigation/AppShell.kt` — 3 tab + Overlay (Player/Settings/Login/Recap/RecapStory/Playlist/LocalPlaylist).
  - `ui/features/home/` — HomeViewModel: rak personal ("Sering Anda putar",
    "Karena suka {artis}") + kategori; refreshIfStale saat balik tab.
  - `ui/features/recap/` — RecapScreen (statistik+grafik), **RecapStoryScreen**
    (slide story beranimasi), **RecapShareImage** (render Canvas 1080×1920 + share FileProvider).
  - `ui/features/player/PlayerScreen.kt` — player + lirik (fade DstOut, glow, spring).
  - `ui/features/onboarding/GoogleLoginScreen.kt` — Authorization API native + kode TV.
  - `ui/components/` — Common.kt (Artwork, SongRow, pressClickable, PlayPauseIcon),
    AnimatedLikeButton (pop+cincin+partikel).
  - `widget/` — MusicWidgetProvider (5 varian), WidgetUpdater (EQ animasi, fade ganti lagu),
    WidgetActionReceiver. Layout: res/layout/widget_{small,medium,wide,compact,nowplaying}.xml.
  - `glass/` — navbar liquid glass (dari MoneySav).
- `keystore/serenade.keystore` — signing TETAP (alias serenade, pass serenade123).
- `.github/workflows/build.yml` — CI.
- `README.md` — termasuk instruksi setup Google Cloud Console.

## Build & CI (tidak ada JDK/SDK lokal)

- Push ke main → GitHub Actions: JDK17 temurin + SDK manual
  (`platforms;android-37.0`, `build-tools;37.0.0`, symlink android-37) →
  assembleDebug + assembleRelease (R8) → artifact `serenade-release-apk`.
- Ambil APK: **selalu dengan run ID eksplisit**:
  `gh run download <runId> --repo hrihq/serenade -n serenade-modern-apk -D <dir>`
  (dan `serenade-legacy-apk`) lalu rename. Tanpa run ID bisa dapat artifact LAMA.
- Verifikasi: ukuran harus beda dari build sebelumnya; versionName UTF-8 di
  manifest. Nama class TIDAK bisa dicek (R8 obfuscate).
- Token GitHub: `git credential fill` (input protocol=https host=github.com
  username=hrihq) → baris password. Jangan pernah tulis token literal.
  gh CLI tidak login; pakai env GH_TOKEN dari token itu.
- Log error CI: `gh api --allow-escape-sequences repos/hrihq/serenade/actions/jobs/<jid>/logs`
  (strip ANSI, filter `\be: |error:`).
- Signing: debug & release pakai keystore tetap → update langsung install.
  SHA-1: `F0:DE:CB:4C:72:FE:A5:E3:03:34:4B:6D:7A:33:14:46:C5:F3:A2:9D`.

## Login Google — DIHAPUS

Jangan tambahkan lagi login Google/TV kecuali user minta. Riwayat:
Authorization API + device-flow TV dua-duanya gagal di jaringan user
(DNS youtube.com diblokir + consent cancel). App sekarang tanpa akun.

## Fitur v1.12 (terbaru)

- **Fix swipe recent**: PlaybackService.onTaskRemoved dulu hanya stop
  bila !playWhenReady → musik tetap jalan setelah app di-swipe. Sekarang
  SELALU engine.stop() + stopSelf(). Keluar via home tetap background.
- **Tab Story baru** (nav ke-4, ikon AutoAwesome): kartu musik melayang
  dengan EFEK DEPTH — `data/DepthSegmenter.kt` (ML Kit Selfie
  Segmentation 16.0.0-beta6, model bundled offline) menghasilkan mask
  orang; render: foto → kartu → orang di depan (PorterDuff DST_IN).
  PENTING: SegmentationMask.getBuffer() = ByteBuffer (float confidence,
  nativeOrder, baca via getFloat()), BUKAN FloatBuffer; enableRawSizeMask
  → mask 256×256 lalu di-scale ke ukuran foto.
  `ui/features/story/DepthCardRenderer.kt` + `StoryScreen.kt`:
  pilih foto, tambah 3–5 lagu (dialog cari InnerTube + lagu sedang
  diputar), kartu BISA DI-DRAG (snapshotFlow posisi → preview live),
  rotasi+bayangan = kesan 3D, slot default menyebar, ekspor 1080×1920.
  Tanpa orang terdeteksi → kartu di atas foto + hint. Tanpa foto →
  latar gradien gelap.
- Tulisan "(gaya Spotify)" dihapus dari label settings cache otomatis.
- Fitur kartu estetik v1.11 (AestheticCard*) DIHAPUS — digantikan tab
  Story; tombol share player kembali ke kartu klasik SongShareImage.

## Fitur v1.11

- **Kartu estetik** (referensi gambar user: foto + floating player card):
  `ui/features/recap/AestheticCard.kt` (render Canvas 1080×1920) +
  `AestheticCardScreen.kt`. Alur: tombol share di player → pilih
  template (Klasik/Float/Kaca/Polaroid/Tipografi/Vinyl) → opsional foto
  latar dari galeri (tanpa foto = artwork blur) → preview live →
  Bagikan (caption "Judul — Artis", tanpa branding). Ikon
  play/prev/next/heart/progress digambar path Canvas; posisi waktu
  dummy 38% durasi. Overlay.ShareCard(song) di kedua flavor.

## Fitur v1.10

- **Offline gaya Spotify**: lagu yang mulai diputar otomatis di-cache
  (OfflineStore.autoCacheSong, silent, maks 60 lagu LRU — Entry.auto;
  unduhan manual permanen tak di-evict). Toggle "Cache otomatis" di
  Settings → Penyimpanan + jumlah cache. Tanpa internet: player pakai
  file lokal; error jelas "belum tersimpan offline". Unduhan massal
  kini lewat DownloadSelectionDialog (pilih lagu, bukan langsung semua).
- **Background gambar pilihan pengguna**: Pengaturan → Tampilan →
  "Background aplikasi" (Ganti gambar / Hapus). PickVisualMedia →
  salin ke filesDir/background.jpg → ThemeState.bgImage (persisten).
  AnimatedBackdrop(imagePath): gambar crop + scrim surface 62% agar
  teks terbaca; berlaku di semua tab (layar tab transparan).

- **Sumber NetEase Cloud Music (FLAC/hi-res)** — `data/NetEase.kt`,
  port protokol eapi dari Music163Api-Go (XiaoMengXinX), TERVERIFIKASI
  live (search/detail/url code 200):
  - eapi: payload `path-36cd479b6b5-{json}-36cd479b6b5-{md5}`,
    AES-128-ECB key `e82ckenh8dichen8` → hex kapital → POST
    `music.163.com/eapi/<path>` body `params=…`; cookie os=Android,
    appver=9.3.40, deviceId, MUSIC_U (VIP) atau MUSIC_A anonim.
  - search `/api/cloudsearch/pc` {s,type:1,limit,offset} — relevansi bagus
    (lagu Indonesia ketemu: Sheila On 7/Dewa 19/Tulus/Nadin/Denny Caknan),
    result.songs[]: ar[], al{name,picUrl}, dt. picUrl http→https (cleartext
    diblok). Lagu Indonesia kebanyakan fee=1 (VIP) / fee=8 → URL null
    tanpa cookie; butuh MUSIC_U VIP.
  - stream `/api/song/enhance/player/url/v1`
    level hires→lossless→higher→standard (fallback otomatis).
  - **FLAC butuh cookie MUSIC_U akun VIP** (Pengaturan → NetEase,
    terima tempelan cookie utuh). Tanpa cookie: MP3 320k (terverifikasi).
  - UI: Library → kartu "NetEase FLAC" → NetEaseScreen (cari, putar
    semua, favorit, titik tiga = opsi lagu termasuk unduh offline).
  - videoId "ne:<id>"; PlaybackEngine & OfflineStore cabang ne: →
    NetEase.resolve; unduhan FLAC ext .flac; cache URL 20 menit.
  - Referensi: github.com/XiaoMengXinX/Music163bot-Go + Music163Api-Go.

## Fitur v1.9

- **Equalizer + Bass Boost + Virtualizer** (`playback/AudioEffects.kt`):
  efek audio sistem terikat audio session ExoPlayer (re-bind otomatis via
  onAudioSessionIdChanged). Settings → Audio: switch EQ + preset chips +
  slider per band (dB), bass & virtualizer switch + strength. Persisten
  di SharedPreferences "serenade_settings". Perangkat tanpa efek →
  pesan "tidak tersedia" (semua API dibungkus runCatching).
- **Settings baru**: Pemutaran → "Radio otomatis" (gate autoplayRadio);
  Penyimpanan → jumlah+MB lagu offline + "Hapus semua unduhan"
  (ConfirmDialog). Tentang hanya "Versi aplikasi".
- **Support FLAC = lagu lokal perangkat** (`data/LocalMusic.kt` +
  `ui/features/local/LocalMusicScreen.kt`): YouTube tidak stream FLAC,
  jadi FLAC diputar dari file lokal. MediaStore scan (izin
  READ_MEDIA_AUDIO / READ_EXTERNAL_STORAGE≤32), badge format
  (FLAC di-highlight), "Putar semua". Song.localUri baru (persist di
  library.json); PlaybackEngine: localUri → MediaItem content URI tanpa
  resolve; prefetch skip. Entry: Library → kartu "Lagu lokal".
  videoId lagu lokal = "local:<mediaId>".

## Fitur v1.8

- **Impor Spotify diperbaiki**: halaman embed Spotify berubah ke Next.js —
  JSON lama `<script id="resource">` hilang. Parser baru baca
  `__NEXT_DATA__ → props.pageProps.state.data.entity` (name + trackList
  title/subtitle), format lama tetap jadi fallback. Link pendek
  spotify.link/spotify.app.link diikuti redirect-nya. Playlist privat →
  embed 404 → pesan error jelas: "Jadikan publik di Spotify atau pakai
  mode Teks". (Playlist user 1r5Aui5LP5I55MQNZ3oUkL = privat/404.)
- **Mode offline** (`data/OfflineStore.kt` + `playback/DownloadService.kt`):
  unduh audio ke `filesDir/offline/<videoId>.m4a|webm` + indeks
  `offline.json`. Unduhan di FOREGROUND SERVICE (dataSync) + notifikasi
  progres + tombol Batal → tetap jalan saat app ditutup/layar mati.
  3 lagu PARALEL (semaphore), progres agregat x/y + persen; resume
  HTTP Range dari file .part (tidak ulang dari nol). Progress bar
  animasi (LinearProgressIndicator) di pill playlist & kartu impor.
  Tombol "Unduh offline" di layar playlist lokal & kartu hasil impor;
  menu titik tiga lagu = "Opsi lagu" (unduh/hapus offline + tambah
  playlist + hapus dari playlist bila dari playlist lokal); badge
  DownloadDone di SongRow; menu "Hapus unduhan offline" di playlist.
  PlaybackEngine.playCurrent: file lokal menang atas stream
  (Uri.fromFile, tanpa resolve/jaringan); prefetch dilewati untuk lagu
  offline. File <50KB ditolak, indeks yatim dibersihkan saat load.
- **Statistik real**: menit didengar = akumulasi wall-clock player
  berbunyi (LibraryStore.addListenMs, listen.json per bulan "YYYY-MM"),
  bukan durasi×jumlah. Putar dihitung HANYA saat lagu selesai
  (STATE_ENDED → recordPlay), bukan saat mulai. Recap layar/story/gambar
  pakai Stats.realMinutes(totalMs, months, period).
- **Recap story memutar lagu dari TENGAH** (engine.playHighlight: tunggu
  STATE_READY lalu seek durasi/2) tiap slide lagu teratas.
- **Branding dibersihkan**: Settings "Tentang" hanya "Versi aplikasi"
  (nama app/sumber musik/lrclib/NewPipeExtractor dihapus).
- **Share lagu tanpa branding**: kartu SongShareImage buang logo+teks
  "Serenade", pill jadi "Sedang diputar", footer "YouTube Music •
  Serenade" dihapus; caption intent = "Judul — Artis" (bukan nama app).
  Recap tetap ber-branding (fitur terpisah).

## Fitur v1.7

- **Impor playlist** (Library → Impor playlist): Spotify (embed page JSON),
  YT Music (InnerTube browse VLPL…), Apple Music (serialized-server-data),
  atau teks "Judul - Artis". Lagu dicocokkan via search InnerTube →
  playlist lokal. Sumber harus publik. data/PlaylistImport.kt +
  ui/features/importer/ImportPlaylistScreen.kt.
- **Smart queue**: autoplay ujung antrian = radio lagu terakhir + selipan
  lagu artis teratas pengguna (2:1). PlaybackEngine.autoplayRadio.
- **Daily Mix**: rak home deterministik per tanggal dari artis favorit.
- **Mood discovery**: chip mood di home (Santai/Semangat/Sedih/Fokus/Pesta/
  Romantis) → langsung putar mix hasil search.
- **Riwayat lengkap**: Library → "Lihat semua" → HistoryScreen per hari
  (Hari ini/Kemarin/tanggal) dari play_log; hapus = clearEvents.
- **Share kartu lagu**: tombol share di player → SongShareImage 1080×1920
  (artwork blur + sampul besar) → chooser/IG/WA.
- **Recap story memutar lagu**: tiap slide Track memanggil engine.playQueue.
- **Serenade Wrapped**: periode Tahun/Semua di story & gambar = "Wrapped".
- Gambar recap gaya Wrapped (referensi user): hitam, alur vinyl, statistik
  3 kolom, top 5 artwork moody (desaturasi), footer + hati.

## Konvensi kerja

- Bahasa Indonesia, respons ultra-ringkas/telegrafis (user di Telegram/CLI).
- UI elegan & bersih: pill, banyak ruang, tanpa emoji (pakai ikon), animasi
  halus (spring/tween, tanpa overshoot berlebihan).
- Minimal-diff; jangan rebuild dari scratch; jaga CI hijau.
- Compose gotchas: `animateColorAsState` dari `androidx.compose.animation`
  (bukan .core); `pressClickable(onClick, pressedScale)` — trailing lambda
  salah, pakai named onClick; AsyncImage crossfade via ImageRequest.Builder.
- `JSONObject("")` di Android = NPE getClass() on null → selalu guard isBlank.
- CancellationException jangan ditampilkan sebagai error (throw ulang).
- Notifikasi media: satu ID/channel (DefaultMediaNotificationProvider),
  tanpa placeholder; idle tanpa media → cancel + stopSelf.

## Riwayat versi

- v1.0–1.1: scaffold dari MoneySav, pipeline musik, UI dasar, rename Serenade.
- v1.2: onboarding, login TV, playlist lokal, home cache, FGS fix.
- v1.3: account picker, notifikasi custom, home kategori, kartu bulat, lirik
  dinamis, navbar inset, fix ganti tema, sampul playlist, ikon full-bleed.
- v1.3.1: ikon asli dari gambar user (bitmap adaptive + monochrome).
- v1.4: widget 5 varian, login Authorization API, keystore tetap, notifikasi anti-stuck.
- v1.4.1: fix NPE beranda (body kosong), fallback tanpa-login, login tak ditahan accountInfo.
- v1.5: home personal, recap, widget EQ animasi + fade, lirik fade asli + glow,
  like beranimasi, fix hasil login non-OK, versi dinamis.
- v1.6: recap story + share gambar 1080×1920 (IG/WA, FileProvider), fix stream cancelled.
- v1.7: dua APK modern/legacy, Google dihapus, smart queue, daily mix, mood
  discovery, riwayat lengkap, share kartu lagu, story memutar lagu, Wrapped,
  impor playlist Spotify/YTM/Apple/teks.

## Tertunda / perlu dicek user di perangkat

- Semua fitur v1.7 belum diuji di perangkat (tidak ada adb/HP di agent).
- Impor Spotify/Apple bergantung halaman publik — bisa berubah sewaktu-waktu;
  bila gagal, fallback teks selalu ada.
- Recap & home personal terisi setelah ada riwayat putar.
- Kemungkinan pindah repo ke akun GitHub user sendiri.
- Jaringan user kadang memblokir DNS youtube.com (error "Unable to resolve
  host") — bukan bug app; InnerTube pakai music.youtube.com.

## Website (hrihq/serenade-site)

- URL live: **https://hrihq.github.io/serenade-site/** (repo publik, Pages dari main/).
- Lokal: `C:\Users\heri\serenade-site\index.html` (CSS+JS inline, tanpa build).
- Deploy: push ke main → `.github/workflows/pages.yml` (upload-pages-artifact + deploy-pages).
- APK TIDAK disimpan di repo: diunggah sebagai **release asset** dengan nama tetap
  `serenade-modern.apk` / `serenade-legacy.apk` (tag versi, mis. v1.12). Halaman
  memakai `releases/latest/download/<nama>` sehingga update versi cukup buat
  release baru dengan dua nama file itu — link di situs tidak perlu diubah.
- Saat ganti versi: perbarui angka versi di index.html (hero eyebrow, dl-facts),
  FAQ bila ada fitur baru, lalu commit.

## Cara resume session baru

1. Baca pos.md ini + `git -C C:\Users\heri\serenade log --oneline -8`.
2. Cek CI run terakhir (GitHub API via token credential fill).
3. Lihat folder apk/ — APK terbaru = versi terakhir yang dikirim ke user.
4. Skill `youtube-music-streaming` untuk detail teknis pipeline.

## v1.13 (rilis terbaru)

- **Antrean bisa di-drag**: tab Antrian di player punya ikon geser (drag) untuk mengatur
  urutan lagu berikutnya. `PlaybackEngine.moveInQueue(from,to)` menjaga indeks lagu
  yang sedang diputar.
- **Putar berikutnya / Tambah ke antrian**: ada di dialog opsi lagu (titik-tiga) →
  `engine.playNext(song)` / `engine.appendToQueue(listOf(song))`. Tanpa harus memutar
  lagunya dulu.
- **Tab Story DIHAPUS** beserta ML Kit selfie segmentation (sering gagal di perangkat,
  dan Auralys sumber inspirasinya ternyata tidak memakai segmentasi apa pun).
  Efek samping bagus: APK turun dari 20,2/20,4 MB → **9,0/9,2 MB**.
- **OTA dibetulkan**: `OtaChecker` kini menunjuk `hrihq/serenade-site` (repo `hrihq/serenade`
  tidak punya release sama sekali) dan memilih berkas sesuai varian
  (`serenade-modern.apk` untuk Android 13+, `serenade-legacy.apk` untuk 10–12).
  Tombol baru "Unduh & pasang" memakai `DownloadManager` (data/ApkInstaller.kt) lalu
  membuka pemasang paket; izin `REQUEST_INSTALL_PACKAGES` ditambahkan di manifest.
- Rilis situs: **v1.13** (asset nama tetap) — tautan `releases/latest/download/...`
  di website otomatis mengarah ke versi terbaru tanpa mengubah HTML.
- CI: 5 run merah diperbaiki (TimeUnit, User-Agent OtaChecker, rememberCoroutineScope,
  destructuring IntArray, Color.WHITE, state noPerson) → hijau.

## Website (ringkas)

- `serenade-site`: tema krem/amber ala pixelos.net, navbar pill melayang, font Apple
  (SF + Inter), galeri 9 screenshot dengan tumpukan kartu gaya recent-apps (drag/roda/
  panah/klik → lightbox), animasi mikro di seluruh UI.
- Jebakan yang pernah mematikan seluruh JS: blok CSS ikut ter-insent ke dalam `<script>`
  (Python `str.replace` tanpa batas jumlah mengganti SEMUA kemunculan komentar penanda).
  Setelah mengedit HTML dengan skrip, selalu cek `new Function(script)` di browser.

## Pengerjaan equalizer dan Teman (2026-11-20)

- Pekerjaan lokal berlanjut dari 4193d98. Splash aplikasi dihapus, dan layar Teman sedang disempurnakan untuk pencarian nama dan profil.
- Equalizer aplikasi dipasang di jalur PCM untuk varian modern dan legacy. Sedang memeriksa kompatibilitas Media3 dan menyiapkan build.
- Animasi layar Teman sekarang naik dari bawah. Leaderboard berada di atas daftar dan pencarian membuka profil yang dapat diikuti.
- Uji PostgreSQL untuk migrasi pencarian lulus. Supabase aktif masih mengembalikan HTTP 404 untuk RPC baru dan memerlukan migrasi `backend/migrations/001_social_find_profiles.sql`.
- Build Gradle dan lint rilis kedua varian lulus. Kedua APK memiliki tanda tangan valid dan tersimpan di `app/build/outputs/apk/`. Modern membutuhkan API 33, legacy API 29. Pengujian langsung di HP masih diperlukan.

## v1.21 (rilis)

- **Equalizer software tersedia di semua perangkat**: pemrosesan PCM 5-band terpasang langsung ke audio sink Media3, dengan fallback perangkat untuk bass boost dan virtualizer.
- **Teman berbasis pencarian nama**: cari profil yang berbagi aktivitas, buka profil, lalu ikuti tanpa perlu bertukar kode. Leaderboard mingguan tampil di atas daftar teman.
- **Animasi Teman diperbaiki**: layar Teman masuk dari kanan, bukan dari kiri atas.
- **Splash dihapus**: aplikasi langsung membuka layar utama tanpa animasi splash khusus.
- **Aktivitas sosial diperbarui tiap 3 menit** selama layar Teman terbuka atau musik aktif.
- Build modern (Android 13+) dan legacy (Android 10–12) melalui GitHub Actions; rilis situs memakai asset `serenade-modern.apk` dan `serenade-legacy.apk` untuk OTA.

## Perbaikan layanan Teman (2026-11-21)

- HTTP 404 saat pencarian nama berarti RPC `social_find_profiles` belum tersedia pada proyek Supabase yang dipakai APK (atau URL project build salah). Untuk project `vacfjpzztfghnrmoexdv`, jalankan `backend/migrations/001_social_find_profiles.sql` melalui Supabase SQL Editor; migration ini menambahkan RPC pencarian tanpa menghapus data.
- `SocialStore` kini memberi pesan khusus untuk HTTP 404 RPC pencarian dan URL layanan, agar masalah backend tidak dilaporkan sebagai koneksi umum.
- Setelah SQL dijalankan, tutup dan buka lagi layar Teman lalu coba cari nama. Perubahan pesan APK membutuhkan build/release baru.
- Perbaikan diagnostik 404 RPC dikemas sebagai v1.22 (versionCode 26); release asset OTA mengikuti setelah CI sukses.
- Mengikuti referensi UI Teman: leaderboard dan aktivitas di beranda, kolom pencarian teman, serta kartu profil dengan banner/avatar dari galeri. Banner dan avatar disimpan lokal di `filesDir/social-profile` dan tidak diunggah.
- PlaybackEngine tidak lagi otomatis melompat ke lagu selanjutnya saat resolve stream atau player error; lagu yang dipilih tetap aktif dengan pesan error agar pengguna bisa mencoba ulang atau memilih lagu lain.
- v1.22 CI sebelumnya dibatalkan sesuai instruksi pengguna; perubahan UI Teman dan playback ini belum dirilis.
- Avatar dan banner profil yang dipilih dari galeri disimpan lokal di `filesDir/social-profile`; keduanya tidak dikirim ke backend. Overlay Teman memakai transisi horizontal dan kartu profil mengikuti referensi yang diberikan.

## Investigasi error playback runtime (2026-11-20)

- Laporan perangkat: `ERROR_CODE_FAILED_RUNTIME_CHECK`. Penyebab belum terkonfirmasi; belum ada logcat atau perangkat ADB yang terhubung. Jangan menyimpulkan bahwa equalizer adalah penyebab hanya dari kode error ini.
- Saat mulai investigasi sudah ada perubahan lokal di `SoftwareEqualizerAudioProcessor.kt` (enabled default dan guard format) serta penambahan pesan cause di `PlaybackEngine.kt`; perubahan tersebut dipertahankan.
- Diagnostik `onPlayerError` dilengkapi: logcat tag `SerenadePlayback` mencatat exception lengkap; UI menampilkan jenis exception dan, khusus runtime check, lokasi stack teratas walaupun exception tidak punya pesan. Tidak mengubah aturan antrean atau melompati lagu otomatis.
- Untuk melanjutkan: pengguna sudah mengonfirmasi SEMUA lagu terdampak. Minta versi APK/Android dan teks error lengkap dari APK diagnostik, atau logcat `StreamResolver`/`SerenadePlayback`/`ExoPlayerImplInternal`. Build sukses tidak berarti masalah perangkat sudah diperbaiki.
- Laporan lanjutan: semua lagu terdampak; pada legacy muncul "Pengambil stream tidak kompatibel dengan perangkat ini". Pesan itu berasal dari catch `LinkageError` di `StreamResolver`, bukan diagnosis jenis API yang hilang. Wrapper kini menyertakan nama exception dan pesan asli; batas tampilan error resolve dinaikkan dari 80 menjadi 240 karakter agar nama kelas/method tidak terpotong. Penyebab spesifik masih memerlukan detail dari APK diagnostik.

### Status build dan langkah berikutnya

- Pengguna meminta build **via GitHub Actions**. Tetap buat dua APK terpisah; jangan menganggap APK lokal sebagai hasil Actions.
- Commit `4532460`: guard format equalizer dan diagnostik runtime playback. Actions **44868917276 SUKSES**, terverifikasi saat pembaruan catatan ini: https://github.com/hrihq/serenade/actions/runs/44868917276.
- Commit terbaru kode `0d4aec2`: tampilkan detail `LinkageError` extractor pada legacy dan perpanjang pesan resolve. Actions **44869757234 MASIH BERJALAN** saat diperiksa: debug modern sukses, release modern sedang dibangun, release legacy serta upload artifact belum berjalan. Periksa ulang sebelum menyatakan selesai: https://github.com/hrihq/serenade/actions/runs/44869757234.
- Build lokal kedua release sebelum commit `0d4aec2` sukses, dan tanda tangan kedua APK valid. Validasi ini TIDAK mencakup perubahan detail extractor di commit tersebut.
- Versi kode tetap **1.22 / versionCode 26**. Pada sesi ini belum membuat GitHub Release atau memperbarui asset OTA/situs. Sukses CI tidak sama dengan rilis OTA.
- Setelah Actions terbaru sukses, gunakan artifact `serenade-legacy-apk` dari run ID **44869757234**, pasang di perangkat terdampak, lalu minta teks error lengkap (misalnya `NoSuchMethodError`/`NoClassDefFoundError` beserta nama API). Jangan mengambil artifact run lama untuk menguji diagnostik extractor terbaru.
- Akar masalah legacy dan `ERROR_CODE_FAILED_RUNTIME_CHECK` belum terkonfirmasi; jangan menganggap keduanya pasti satu penyebab atau menyatakan playback sudah diperbaiki tanpa uji perangkat.

### Penyebab runtime ditemukan dari APK CI

- Laporan terbaru pengguna: `ERROR_CODE_FAILED_RUNTIME_CHECK (IllegalArgumentException: The source buffer is this buffer ...)` dari APK CI terbaru.
- Penyebab di equalizer: sebelum alokasi pertama, buffer output `BaseAudioProcessor` sama dengan `AudioProcessor.EMPTY_BUFFER`. Media3 dapat mengirim buffer kosong ketika polling/drain; cabang flat/nonaktif menjalankan `output.put(input)` ke objek yang sama, sehingga melempar exception tersebut walaupun panjangnya nol.
- Perbaikan: `queueInput` langsung kembali untuk input kosong, sebelum memanggil `replaceOutputBuffer`. Ini juga mempertahankan output yang masih menunggu dibaca. Equalizer dan pemrosesan input berisi audio tetap aktif.
- Ditambahkan empat tes regresi: buffer kosong pertama, buffer kosong saat EQ mati setelah reset, output tertunda tidak hilang, serta salin audio flat dan akhir stream. Workflow Actions menjalankan unit test modern dan legacy sebelum build release.
- **Instruksi pengguna: jangan pernah build lokal. Semua build dan pengujian mulai sekarang wajib lewat GitHub Actions.** Jangan menjalankan Gradle/build/test lokal pada sesi berikutnya.
- Perbaikan ini menargetkan self-copy buffer runtime. `LinkageError` extractor legacy merupakan laporan terpisah; jangan menganggapnya selesai tanpa detail error/tes perangkat.

### v1.23: equalizer dihapus atas permintaan pengguna

- Pengguna memilih "hapus aja" setelah pembahasan error buffer. Keputusan terbaru ini menggantikan rencana mempertahankan equalizer dengan guard buffer kosong.
- Hapus `SoftwareEqualizerAudioProcessor`, state/preset/band/setter equalizer di `AudioEffects`, dan switch/preset/slider equalizer di Settings. Hapus juga tes khusus processor yang sudah tidak ada dan langkah CI khusus tes tersebut.
- `PlaybackEngine` kembali memakai `ExoPlayer.Builder(context)` dengan renderer/audio sink bawaan, tanpa pemasangan processor PCM kustom. Bass boost, virtualizer, radio otomatis, dan peralihan halus tetap tersedia.
- Versi kode dinaikkan menjadi **1.23 / versionCode 27** agar APK penghapusan equalizer dapat dibedakan dari build diagnostik 1.22. Dua flavor modern dan legacy tetap terpisah.
- Build/pengujian hanya lewat **GitHub Actions**, tidak ada build lokal untuk perubahan penghapusan ini. Commit `4925555`, Actions **44871785779 SUKSES** (status `completed`, conclusion `success`, sudah diperiksa): https://github.com/hrihq/serenade/actions/runs/44871785779. Artifact terpisah: `serenade-modern-apk` dan `serenade-legacy-apk`; ambil dengan run ID eksplisit tersebut.
- Pengguna mengonfirmasi **"oke bisa"** setelah build tanpa equalizer. Pemutaran dinyatakan bisa berdasarkan konfirmasi ini; jangan menganggap kedua flavor/semua versi Android telah diuji karena perangkat/flavor tidak disebutkan.
- Equalizer tetap DIHAPUS; jangan menambahkan kembali tanpa permintaan pengguna. Error self-copy buffer ditangani dengan penghapusan processor kustom. Tidak ada konfirmasi terpisah mengenai `LinkageError` extractor legacy; cek detailnya hanya jika masih dilaporkan, bukan menganggap seluruh masalah legacy sudah terbukti selesai.
- Rilis/OTA/situs 1.23 sekarang SUDAH dipublikasikan atas instruksi pengguna "gas release"; lihat rincian verifikasi berikut.

### v1.23 resmi dirilis

- Release publik **v1.23**, status latest (bukan draft/prerelease): https://github.com/hrihq/serenade-site/releases/tag/v1.23. Release ID `453475172`.
- Sumber APK hanya artifact GitHub Actions **44871785779**, commit aplikasi `49255557c2bd6a4637ac645ab0e14a0e86be5560`; tidak ada build atau test lokal. File diunduh menggunakan run ID eksplisit ke `release-v1.23-ci44871785779/`.
- Asset tetap OTA: `serenade-modern.apk` (9.538.983 byte; SHA-256 `c46627944caa876b821a32da0a0b2b6bb7d9bab11c1c9ea5c3ec38d76f741252`) dan `serenade-legacy.apk` (9.712.203 byte; SHA-256 `2374a52d56b7ee100c418856404b380e8cc6de5bc479e8528002e61d12374a2e`). Ukuran dan digest asset di GitHub cocok dengan APK hasil unduhan CI.
- API OTA publik `releases/latest` sudah mengembalikan `v1.23`. Kedua tautan `releases/latest/download/serenade-modern.apk` dan `serenade-legacy.apk` telah diperiksa: HTTP 200.
- Situs diperbarui ke 1.23 (versi, tautan catatan rilis, fitur terkini, penghapusan klaim equalizer, pencarian teman berdasarkan nama), commit situs `6525b8e`. Deploy GitHub Pages **44873145136 SUKSES**: https://github.com/hrihq/serenade-site/actions/runs/44873145136.
- Pengguna dapat memicu OTA lewat **Pengaturan → Tentang → Periksa pembaruan**, atau mengunduh APK dari situs https://hrihq.github.io/serenade-site/. Pemeriksaan otomatis aplikasi maksimal sekali per 24 jam; jangan menjanjikan notifikasi langsung di semua perangkat.

### v1.24: UI Teman, nama unik, ranking permanen, kartu share (belum dirilis)

- Versi kode **1.24 / versionCode 28**. Rilis publik terakhir tetap 1.23. Pengguna mengizinkan commit/push dan build Actions lewat jawaban "ya"; kode aplikasi commit `2a1cfd7870b1e7ecc3ec0c58aa7fc7ad1497ff1a` sudah dikirim ke main. Tidak ada build/test lokal.
- Modern dan legacy kini memiliki empat tab: **Beranda / Cari / Teman / Koleksi**. Tombol Teman di header dan Overlay.Social dihapus; mini player dan navbar tetap tersedia saat membuka Teman.
- UI Teman mengikuti struktur referensi: beranda dengan podium ranking dan aktivitas, pencarian terpisah (Semua/Mengikuti), profil sendiri dengan banner/avatar, edit nama, dan dialog profil teman. Warna mengikuti tema aplikasi. Foto/banner tetap lokal; tidak menampilkan username, bio atau angka pengikut rekaan karena backend belum menyediakannya.
- Nama harus unik dengan normalisasi lower(trim(name)); konflik menampilkan **Nama sudah digunakan. Silakan pilih nama lain.** dan menyimpan nama lama. Klaim nama dijamin atomik di database, bukan hanya pemeriksaan pencarian di klien. Menyimpan nama sendiri diperbolehkan.
- Ranking mengambil SUM seluruh bucket riwayat listening, tanpa batas minggu/bulan/tahun. Data mingguan yang sudah ada dipertahankan dan ikut dihitung; mematikan berbagi tidak menghapus total.
- **WAJIB diterapkan di server sebelum menganggap nama unik/ranking permanen sudah aktif:** `backend/migrations/002_unique_names_lifetime_ranking.sql` melalui Supabase SQL Editor. Belum diterapkan pada project aktif di sesi ini (tidak ada akses administrasi Supabase yang dikonfigurasi). Bila pencarian belum terpasang, jalankan migration 001 lebih dahulu.
- Migration 002 tidak mengganti nama atau menghapus profil lama yang duplikat. Reservasi diberikan deterministik ke UUID terkecil, lalu pemeriksaan terhadap semua profil memastikan nama yang masih duplikat wajib diganti saat menyimpan/mengaktifkan berbagi. Nama lama tetap tidak bisa diklaim orang baru selama masih digunakan profil lain, termasuk setelah pemegang reservasi berganti nama. Mematikan berbagi dengan nama lama tetap diperbolehkan. Lihat `backend/README.md`.
- Kartu **share lagu** dan **share recap** dirancang ulang di Canvas 1080×1920: gradasi pink lembut, panel terang, tipografi besar, artwork center-crop dan placeholder jika gambar gagal. Judul lagu dibatasi dua baris dengan ellipsis; recap menampilkan statistik asli serta lima lagu teratas, dan periode ALL berlabel Sepanjang waktu.
- `ShareCardStyle.kt` berbagi palet, panel, crop artwork dan layout teks untuk kedua ekspor; share lagu tetap tanpa branding. Jalur Android share yang ada dipertahankan.
- Actions **44874885993 SUKSES**, status `completed`, conclusion `success`, untuk commit aplikasi `2a1cfd7`: debug modern, release modern (R8), release legacy (R8), dan upload kedua artifact semuanya sukses. URL: https://github.com/hrihq/serenade/actions/runs/44874885993.
- Perbaikan SQL lanjutan commit `16b694b` mempertahankan larangan klaim nama yang masih dipakai profil duplikat lama. Commit ini hanya mengubah backend/; tidak ada perubahan app/ atau workflow dari sumber APK yang dibangun Actions. Tidak perlu membangun APK yang sama lagi untuk perubahan SQL tersebut.
- Sebelum rilis: terapkan migration 002 di server dan lakukan pengujian backend/perangkat yang tercantum di `backend/README.md`. Build sukses belum membuktikan migrasi atau tampilan di HP. Belum membuat release/OTA/situs 1.24.
- Kedua APK diunduh hanya dari artifact Actions **44874885993**, memakai run ID eksplisit, ke `C:\Users\heri\serenade\release-v1.24-ci44874885993\`. Modern: `app-modern-release.apk`, **9.565.659 byte**, SHA-256 `c0b92828cf604d0c6d24373f8c66fd894baad19f5992c939462a404e00ceff12`. Legacy: `app-legacy-release.apk`, **9.736.175 byte**, SHA-256 `e335157195dd42baa46f5c712133665f9078d73921a161118909d1c738c8ce95`. Hash dihitung dari hasil unduhan; belum ada asset OTA 1.24.

## 2026-11-20 — Tambahan v1.24: header semua tab dan poster lagu

- Permintaan pengguna: bagian atas semua tab mengikuti referensi header kaca dengan tombol bulat dan judul di tengah; tambahkan fitur poster seperti Auralys ke update 1.24. Detail poster Auralys belum dapat diverifikasi dari sumber publik, sehingga implementasi mengikuti kebutuhan poster lagu tanpa mengklaim salinan persis.
- App tetap versionName **1.24**, versionCode dinaikkan menjadi **29** agar dapat menggantikan APK percobaan v1.24 sebelumnya. Release/OTA publik tetap 1.23.
- `AppHeader.kt` dipakai Beranda, Cari, Teman dan Koleksi: judul/subjudul kontekstual, tombol kembali yang menghormati navigasi subhalaman, serta menu Pengaturan/Recap musik/Riwayat putar. Teman tetap di navbar bawah.
- Modern memakai `HeaderSurface` kaca buram, legacy memakai permukaan solid. Permukaan kaca kosong terpisah dari konten dan berada di luar layerBackdrop untuk menghindari penangkapan diri/rekursi RenderThread.
- Pemutar mendapat tombol **Buat poster** (ikon Wallpaper). `PosterEditor.kt` menyediakan pratinjau, desain Pastel/Malam/Editorial, Story 1080×1920 atau Persegi 1080×1080, dan pesan pribadi opsional maksimal 120 karakter. Teks panjang dipersingkat di gambar.
- `SongPoster.kt` merender artwork, judul/artis dan pesan ke PNG, menyimpan ke Pictures/Serenade melalui MediaStore Android 10+ tanpa izin storage tambahan, atau membagikan lewat FileProvider dengan file unik. Tombol ekspor menunggu render sesuai pilihan terbaru; kegagalan render/simpan/bagikan ditampilkan ke pengguna.
- Share lagu cepat dan share recap tetap tersedia. Tidak ada perubahan backend pada tambahan ini; migration 002 untuk nama unik dan ranking permanen masih wajib diterapkan sebelum verifikasi fitur Teman di server.
- Validasi tambahan ini: tinjauan kode dan `git diff --check`; build hanya melalui GitHub Actions. Belum diuji di HP dan belum membuat release/OTA/situs 1.24.
- Actions **44877708461 SUKSES**, status `completed`, conclusion `success`, sumber aplikasi commit `0565a1ad9eb2d62e553c2a16f5b3018eb48c7907`. Debug modern, release modern R8, release legacy R8 dan upload kedua artifact sukses; durasi job 10 menit 53 detik. URL: https://github.com/hrihq/serenade/actions/runs/44877708461.
- Kedua artifact diunduh memakai run ID eksplisit tersebut ke `C:\Users\heri\serenade\release-v1.24-ci44877708461\`. Modern `app-modern-release.apk`: **9.590.875 byte**, SHA-256 `a5fcaed0c8508ab262d5cb60e1cef8427ba7e9f0f43c90790073445baf4dfc1b`. Legacy `app-legacy-release.apk`: **9.764.263 byte**, SHA-256 `5dd00d30564d661be779709bec050cecc88bccfc49b2702ace36d987abc0dd0e`.
- Belum ada pengujian perangkat untuk pratinjau/hasil poster, simpan galeri, share antar-app, navigasi kembali atau kaca di berbagai tema. Build sukses membuktikan kompilasi dan packaging kedua varian. Migration 002 tetap belum diterapkan; release/OTA/situs 1.24 belum dipublikasikan.

## 2026-11-20 — v1.24: kaca header, poster, streak, dan menu

- Koreksi permukaan header modern: lapisan kaca tetap menangkap halaman di belakangnya, dengan gradien transparan bertingkat supaya isi tetap terlihat di balik blur; tombol bulat mendapat permukaan lembut tersendiri. Header kini menumpang di atas halaman Teman, Beranda, dan Koleksi yang bergulir di belakangnya. Cari tetap menaruh kolom pencarian di bawah header.
- Menu titik tiga memakai popup kustom dengan fade dan scale terarah tanpa overshoot, termasuk animasi tutup.
- Poster tidak lagi menampilkan label `MUSIC / POSTER` atau `SOUNDTRACK TO MY DAY`. Artwork dibuat lebih dominan dengan bingkai artwork blur yang lembut dan cover pusat; footer menampilkan artis/durasi saja.
- Beranda menampilkan streak 7 hari yang dihitung dari riwayat lagu selesai, memakai tanggal dan zona waktu perangkat.
- Kode aplikasi dinaikkan ke versionCode 30; versionName tetap 1.24. Tidak ada build/test lokal. GitHub Actions **44881811298 SUKSES** untuk commit aplikasi `e4a484bf743a487f8524d3509c314abe6e0d9c34`; debug modern, release modern R8, release legacy R8, dan kedua upload artifact berhasil: https://github.com/hrihq/serenade/actions/runs/44881811298. Awalnya build run 44881500177 gagal pada Canvas.clipRoundRect; diperbaiki memakai Path.clipPath sebelum run sukses. APK dari run sukses diunduh ke `release-v1.24-ci44881811298/`: modern 9.602.127 byte, SHA-256 `753ED2074032E1FA01018821B65FEBBEC2F867AED6533D1717F8D144E6B8B6E1`; legacy 9.774.015 byte, SHA-256 `B8C30D53BCD81408C4F341784FC54249749DC32FB53706964CC5DC75B1FF78BE`. Belum diuji di perangkat; tidak dirilis/OTA.
## 2026-11-21 — Permintaan tambahan v1.24: navbar, Listen Together, menu, dan berbagi lirik

- Saat halaman digulir ke bawah, navbar mengecil dan bertransisi ke posisi tengah seperti lingkaran mengambang pada screenshot referensi; sertakan animasi.
- Tambahkan **Listen Together** dengan kolom untuk memasukkan username dan room code, serta akses ke pengaturan.
- Tampilan menu titik tiga dibuat ringkas/kecil; saat dibuka, tampil dengan animasi bounce ringan bergaya iPhone.
- Tambahkan fitur berbagi lirik. Pengguna dapat memilih bagian lirik yang akan dibagikan, memilih font (misalnya iOS, iOS Rounded, System, dan lainnya), format share (misalnya Story 9:16 dan Square 1:1), serta gaya latar **glass**, **solid**, **liquid glass Miuix**, atau **gradient**.
- Implementasi dalam kode: navbar menyusut menjadi tombol tab terpilih saat scroll turun dan kembali menjadi navbar penuh saat scroll naik; popup menu lebih ringkas dengan animasi bounce; editor berbagi lirik dengan pemilihan rentang, font, format Story/Kotak, dan latar Glass/Solid/Liquid Glass Miuix/Gradient; Listen Together memiliki room backend, kode 6 karakter, daftar pendengar, dan sinkronisasi posisi/status host untuk lagu YouTube.
- Perbaikan Android 11: dependency extractor dipisah per flavor. Modern tetap NewPipeExtractor 0.27.1; legacy memakai 0.26.5 yang dibangun dengan target Java 11 untuk menghindari kegagalan API runtime pada Android 10–12. Diagnosis berdasarkan pesan LinkageError extractor; belum diverifikasi pada perangkat Android 11.
- VersionCode dinaikkan menjadi **31** (versionName tetap 1.24). GitHub Actions **44892100932 SUKSES** untuk commit aplikasi `c5e18fe2f87461675b5003007ab8db194260a503`: debug modern, release modern R8, release legacy R8, dan kedua upload artifact lolos (durasi 12m14s). Run: https://github.com/hrihq/serenade/actions/runs/44892100932. Perbaikan compile setelah run 44891476998 gagal ada di commit `c5e18fe`.
- APK diunduh dari run ID eksplisit 44892100932 ke `release-v1.24-ci44892100932/`: modern **9.649.927 byte**, SHA-256 `A6BB12361492E5CC9D636060D01EE5951348A87FEFCA717F743ADC57BCD32F98`; legacy **9.818.867 byte**, SHA-256 `4DC016D6E7D9E438F5638969A9C1D2925117D9B0FC836004ACBAB6BC7909F4DB`. Tidak ada build/test lokal dan belum diuji di perangkat.
- Sebelum Listen Together berfungsi pada server, terapkan `backend/migrations/003_listen_together.sql` setelah migration komunitas 001/002. Migration 002 juga masih belum diterapkan. Belum ada uji perangkat atau rilis/OTA.

## 2026-11-21 — Perbaikan Listen Together, navbar hilang, dan lirik share

- **Fix Listen Together**:
  - Migration `backend/migrations/003_listen_together.sql` baris 69: ambigu `room_code` di `listen_room_join` diperbaiki dengan kualifikasi `lr.room_code = room.room_code`.
  - `SocialStore.kt`: auto-sinkronisasi status playback lagu & posisi ke PlaybackEngine peserta saat bergabung, deteksi error ambigu secara eksplisit.
  - `ListenTogetherScreen.kt`: pembatasan 6 karakter room code dan pesan error tampil jelas di bawah tombol aksi.
- **Fix icon navbar hilang**:
  - `AppShell.kt` (modern & legacy): `Crossfade` diberi `Modifier.fillMaxSize()`, dan `GlassNavBarContent`/`LegacyNavBar` memakai `Modifier.fillMaxSize()` menggantikan `matchParentSize()` yang runtuh ke ukuran nol di dalam `Crossfade`.
  - Sensitivitas scroll disesuaikan ke ambang 12f agar tidak mudah terpicu saat sentuhan halus.
- **Fix bentuk kartu share lirik**:
  - `LyricsShareImage.kt`: Seluruh konten (judul lagu, artis, pemisah halus, teks lirik, watermark "♫ Serenade") berada di DALAM kartu rounded tunggal yang proporsional.
  - Lirik rata kiri (`Layout.Alignment.ALIGN_NORMAL`) dengan `textAlign = LEFT` dan penskalaan ukuran dinamis berdasarkan jumlah baris (bebas dari pemotongan teks / double-centering).
  - `LyricsShareEditor.kt`: Dialog pratinjau diperkecil ke 270 dp (Story) / 210 dp (Kotak) dan tinggi pemilih lirik dibatasi 170 dp sehingga seluruh opsi font, format, dan latar terlihat tanpa terdorong ke luar layar.
- VersionCode dinaikkan ke **32** (versionName tetap 1.24). `git diff --check` lolos. Tidak ada build atau test lokal; siap dibangun via GitHub Actions.

## 2026-11-21 — v1.25 (versionCode 33): Notifikasi follower, kartu lirik Spotify-style, poster cover art, dan fix Listen Together

- **Notifikasi Follower Baru**:
  - Dibuat helper `SocialNotifier.kt` dengan notification channel `social_follows` ("Pengikut Baru") dan intent menuju MainActivity.
  - Ditambahkan migrasi `backend/migrations/004_follower_notifications.sql` yang memperluas `social_feed` dengan array `followers`.
  - Di `SocialStore.kt`, background heartbeat/sync otomatis membandingkan daftar pengikut dengan `known_followers` di SharedPreferences dan memunculkan notifikasi status bar jika ada akun baru yang mem-follow profil.
- **Fix Share Lirik & Desain Spotify-Style**:
  - Di `recap_file_paths.xml`, ditambahkan `<cache-path name="lyrics_share" path="lyrics-share/" />` dan `<cache-path name="cache" path="." />` untuk mengatasi crash `IllegalArgumentException` pada FileProvider saat klik tombol Bagikan.
  - Desain kartu lirik di `LyricsShareImage.kt` diperbarui menyerupai kartu Spotify: album cover art di kiri atas, judul lagu bold & artis di samping kanan cover, lirik rata kiri besar dan jelas, serta watermark "♫ Serenade" di kiri bawah.
- **Penyempurnaan Music Poster**:
  - Di `SongPoster.kt`, ditambahkan fallback YouTube thumbnail jika `song.thumbnail` kosong, dan cover art memenuhi card dengan bayangan lembut serta border tanpa pemotongan bingkai ganda.
- **Fix Sinkronisasi Listen Together**:
  - Di `SocialStore.kt`, host identity tidak lagi hilang akibat decoding JWT unpadded base64; flag `NO_PADDING` ditambahkan dan status host dipertahankan.
  - Sinkronisasi anggota room ditangani terpusat di `SocialStore` dengan kompensasi latensi jaringan dan pemeriksaan status resolving, mencegah bentrokan dengan `LaunchedEffect` di UI.
- VersionCode dinaikkan ke **33**, versionName **1.25**.

## 2026-11-21 — v1.26: Rising pill player, scroll-to-top, dan sinkronisasi aktivitas

- **Rising Pill Mini Player**:
  - Mini player pill mengangkat dengan animasi spring saat muncul, dilengkapi progress bar pill terintegrasi.
  - Mengetuk tab Beranda saat aktif otomatis menggulirkan daftar kembali ke posisi paling atas (scroll to top).
- **Backend & Social Activity**:
  - Penanganan graceful konflik HTTP 409 saat profiling sosial/room search.
  - Perbaikan query migrasi SQL Listen Together dan sinkronisasi status playback real-time antar anggota room.
- **Card Styling**:
  - Kartu share lagu berbasis vektor, penyempurnaan dark mode room box, dan animasi droplet player.

## 2026-11-22 — v1.27 (versionCode 35): Dynamic Island capsule, expanding pill, dan fix navbar clipping

- **Dynamic Island Next-Track Notification**:
  - Tampilan notifikasi lagu berikutnya menggunakan kapsul solid gelap (`#141419` opacity 94%) mengambang di atas dengan kontras tinggi, border halus, dan bayangan lembut.
  - Dilengkapi gesture swipe-up dan swipe horizontal untuk dismiss notifikasi secara interaktif.
  - Tab header di belakang otomatis tergeser ke atas (`-80.dp`) dengan fade-out alpha saat notifikasi aktif agar tidak bertumpuk.
- **Expanding Pill Player & Safe Insets**:
  - Transisi corner radius (`playerPillCorner`), padding samping, dan padding bawah menggunakan interpolasi animasi terikat (clamped non-negative dp) untuk mencegah crash rendering.
- **Fix Pemotongan Navbar saat Ditekan/Drag**:
  - Masalah: Navbar tampak terpotong di bagian atas saat disentuh/didrag karena `SliderPressedOverhang` (4dp) memaksa slider keluar batas dock (`y = -4dp`) dan terpotong oleh `animateContentSize` serta container induk.
  - Solusi:
    - Menghapus `animateContentSize` pada nav Box (digantikan dengan `animateDpAsState` pada `navHeight`).
    - Mengurangi `SliderPressedGrowth` menjadi 2.5dp sehingga sisa margin 2.5dp tetap aman di dalam dock tanpa pernah tembus/terpotong.
    - Menstabilkan `BarPressedScale = 1.0f` agar dock tidak membesar melebihi area kliping.
- **Validasi CI**:
  - GitHub Actions **45000419867 SUKSES** untuk commit `557af46`: build modern APK (R8), legacy APK (R8), dan upload kedua artifact berhasil.

## 2026-11-22 — v1.27 (versionCode 35): Rilis Publik & Hybrid Desktop Client

- **Rilis Mobile v1.27**:
  - Publikasi GitHub Release `v1.27` ke repository `hrihq/serenade-site`: `serenade-modern.apk` (Android 13+) dan `serenade-legacy.apk` (Android 10–12).
  - Update konten situs `serenade-site/index.html` mencakup kartu fitur v1.27 (Dynamic Island capsule, expanding pill, dock bar anti-kliping), unduhan, dan panduan OTA.
- **Serenade Desktop Client (Pure Rust Windows - Hybrid)**:
  - **Arsitektur Native Windows**: Folder `desktop/` murni Rust 2024 tanpa webview (Slint UI, Rodio WASAPI, Tokio, Reqwest, Serde).
  - **Hybrid Playback**:
    - **Streaming YouTube Music**: In-memory streaming (RAM cursor tanpa unduhan disk) via `yt-dlp` pipe ke Rodio.
    - **Pemindai Musik Lokal PC (`scanner.rs`)**: Pemindaian otomatis file audio lokal di folder Music, Downloads/Audio, Downloads (`.mp3`, `.flac`, `.wav`, `.m4a`, `.aac`, `.ogg`) dengan deduplikasi path.
    - **Pemutaran File Lokal**: Langsung dibaca dan didecode oleh Rodio tanpa latensi (0ms offline).
  - **Redesign UI Slint (`app.slint`)**:
    - Desain elegan Serenade dark violet (`#09080F`, `#26193C`, `#9D62FF`) dengan ikon asli Serenade (`serenade_icon.png`).
    - Tab sidebar: Beranda (Streaming), Pencarian (YouTube Music), Musik Lokal (PC).
    - Kolom lagu full-width dengan tag status pembeda `PC LOKAL` vs `STREAM`, info durasi/ukuran file.
    - Tombol "Pindai Ulang" di tab Musik Lokal untuk me-refresh berkas musik komputer secara instan.
    - Kontrol player responsif dengan status playback real-time (Offline vs Streaming).

## v1.28 (Pengembangan Berjalan)

- **Versi**: `versionCode = 36`, `versionName = "1.28"`.
- **System Overlay Dynamic Island di Luar Aplikasi**: Service `DynamicIslandOverlayService` dengan izin `SYSTEM_ALERT_WINDOW` (`Settings.canDrawOverlays`) menampilkan kapsul pemutar Miuix liquid glass melayang di atas aplikasi lain saat pengguna meminimalkan aplikasi.
- **Autentikasi YouTube Music & Spotify via Web Login**: Menggantikan Google TV device flow dan OAuth client ID yang ditolak dengan dialog login berbasis WebView (`YouTubeLoginDialog`, `SpotifyLoginDialog`), mengekstrak cookie `SAPISID`/`SID` untuk InnerTube dan `sp_dc` untuk Spotify Web Player API.
- **Stacked Card Deck Swipeable & Auto-Expand**: Tumpukan kartu lagu di Beranda kini mendukung gesture geser horizontal (`detectHorizontalDragGestures`), auto-rotate saat digeser, label teks instruksi dihapus diganti indikator indeks, dan tinggi kartu mengembang dinamis dengan `animateContentSize` sehingga judul 2 baris dan tombol "Putar Lagu" tidak pernah terpotong.
- **Pemilih Palet Kustom FlowRow & Transisi Tema Animasi**: Baris lingkaran warna palet di Pengaturan menggunakan `FlowRow` yang membungkus ke bawah saat sempit, dilengkapi animasi transisi warna halus (`animateColorAsState`) saat berganti mode gelap/terang.
- **Transisi Tab Slide Terarah Standar**: Pergantian tab navigasi di `modern` dan `legacy` AppShell diubah dari bounce elastis menjadi slide terarah murni (`FastOutSlowInEasing`) yang stabil dan presisi.
- **Efek Motion Blur pada Navbar & Dynamic Island**: Navbar saat menyusut/mengembang dan Dynamic Island saat bergerak/masuk/digeser kini menerapkan efek motion blur dinamis (`Modifier.blur`).
- **Optimalisasi CI Build**: Matikan `checkReleaseBuilds` dan bypass `lintVital` pada task release Gradle via `build.gradle.kts` dan `-x lint` di workflow untuk mengeliminasi freeze/hang 25+ menit pada tahap desugaring legacy di GitHub Actions runner.
- **Refinement v1.28 & Fitur Sosial Baru**:
  - Hapus system overlay luar aplikasi `DynamicIslandOverlayService` dan izin `SYSTEM_ALERT_WINDOW`.
  - Notifikasi Ganti Lagu & Lagu Berikutnya: komponen `TrackNotificationCapsule` melayang di atas layar saat ganti lagu (NowPlaying dengan visualizer live selama 3.5 detik) dan saat mendekati akhir lagu (<15 detik dengan tombol skip). Dilengkapi swipe dismiss interaktif, saklar di Pengaturan, serta transisi halus di mana header/bar atas otomatis bergeser ke atas (`-100.dp` fade-out) saat notifikasi muncul sehingga tidak saling menumpuk.
  - Fitur Share Link Playlist: serialisasi playlist (`PlaylistShare`) berbasis GZIP + Base64 URL-safe (`https://serenade.app/playlist?d=...` / `serenade://playlist`). Terintegrasi dengan deep link `MainActivity` dan `PlaylistImport` untuk impor 1-tap instan tanpa scraping.
  - Fitur Invite Teman Listen Together & Fallback Handshake: dialog ajak teman di dalam room, backend RPC `listen_room_invite`, serta fallback instan share sheet per-teman jika backend RPC belum diaplikasikan di Supabase, ditambah deep link `serenade://together?room=...`.
  - Kembalikan Mini Player ke Tinggi Semula & Bentuk Dinamis: `MiniHeight` dikembalikan ke 64dp, artwork 40dp (corner 12dp), progress bar ramping 2dp dengan padding horizontal 22dp dan bottom 4dp, berhias border gradasi halus `Brush.horizontalGradient` pada kapsul `RoundedCornerShape(50)`.
  - Halaman Awal Install Dinamis: `OnboardingScreen` diperbarui dengan visualizer audio mikro beranimasi live, ring ripple gelombang berdenyut berulang, kartu fitur interaktif, dan CTA "Mulai Mendengarkan".
  - Notifikasi Kapsul Liquid Glass v1.27: `TrackNotificationCapsule` menerima slot latar custom; di flavor modern dipasangi `liquidGlass(backdrop, shape = RoundedCornerShape(50), refractionHeight = 14.dp, refractionAmount = 20.dp)` dengan border gradasi putih halus, sementara flavor legacy tetap memakai solid surface.
  - Perbaikan Nama Tersinkron & Nama Terpakai: Migrasi `backend/migrations/007_fix_name_claims_and_all_leaders.sql` dan `backend/social.sql` memindahkan kepemilikan riwayat/relasi akun lama jika nama yang sama disimpan ulang (mencegah `SOCIAL_NAME_TAKEN` saat simpan ulang profil setelah re-auth/reinstall). Di `SocialStore.kt`, exception palsu dieliminasi.
  - Tampilkan Seluruh Pengguna di Leaderboard: Query `social_feed()` menggunakan `LEFT JOIN` pada tabel listening sehingga semua pengguna berstatus sharing (termasuk yang 0 detik) muncul di leaderboard hingga 500 pengguna. Tombol "Lihat semua" di `SocialScreen.kt` menampilkan seluruh anggota tanpa limitasi 47.
  - **Fitur Baru v1.28 (10 Fitur Tambahan & Penyempurnaan Player/Playback)**:
    1. **Sleep Timer (Pewaktu Tidur)**: Pilihan 15, 30, 45, 60 menit, atau "Di akhir lagu ini", dengan volume fade-out halus 15 detik sebelum musik dijeda otomatis. Tersedia di Pengaturan dan shortcut ikon Timer di player.
    2. **Lanjutkan Mendengarkan (Resume Sesi)**: Posisi dan lagu terakhir tersimpan otomatis. Kartu interaktif 1-ketuk muncul di Beranda untuk melanjutkan pemutaran instan.
    3. **Offset Sinkronisasi Lirik (±0.5s)**: Tombol kalibrasi `[-0.5s]` dan `[+0.5s]` serta indikator offset (klik untuk reset) di header lirik player.
    4. **Smart Pre-cache Track Berikutnya**: Otomatis mengunduh lagu berikutnya di antrean antrian ke cache offline saat lagu berjalan, mencegah jeda buffering. Saklar di Pengaturan.
    5. **Tutup Player dengan Swipe Down**: Gesture tarik ke bawah di bar atas player untuk meminimalkan player ke mini player.
    6. **Sematkan Playlist di Beranda (Pin Playlist)**: Opsi sematkan di menu playlist lokal; playlist tersemat tampil di rak khusus Beranda untuk akses cepat.
    7. **Double Tap to Seek (±10s)**: Ketuk 2x cover art sisi kiri untuk mundur 10s, sisi kanan maju 10s dengan animasi badge indikator. Saklar toggle di Pengaturan.
    8. **Goyang HP untuk Acak (Shake to Shuffle)**: Sensor akselerometer bawaan (`SensorManager`), deteksi gerakan goyang untuk memutar lagu acak berikutnya. Saklar toggle di Pengaturan.
    9. **Mode Hemat Kuota (Data Saver)**: Memilih aliran audio bitrate hemat secara otomatis. Saklar toggle di Pengaturan.
    10. **Lompat Hening (Skip Silence)**: Memotong jeda kosong hening di awal dan akhir lagu menggunakan fitur native ExoPlayer `skipSilenceEnabled`. Saklar toggle di Pengaturan.
    11. **Salin Lirik Tekan Lama**: Tekan lama baris lirik apa saja (sinkron maupun teks biasa) untuk menyalin teks ke clipboard disertai haptic feedback.
- **Validasi CI**: GitHub Actions **45494633629 SUKSES** untuk commit `22396fe` (APK modern & legacy siap).

## v1.28 Resmi Dirilis (2026-11-24)

- **Release Publik**: `v1.28`, status latest: https://github.com/hrihq/serenade-site/releases/tag/v1.28.
- **Sumber APK**: Artifact GitHub Actions **45494633629** dari repo `hrihq/serenade`.
  - `serenade-modern.apk` (Android 13+): 9.824.372 byte, SHA-256 `3989B251C5DCEBAD3B26E3B6BF30FC85928EB7FF6814809DEF61FEF2CD4B5008`.
  - `serenade-legacy.apk` (Android 10–12): 9.994.008 byte, SHA-256 `FFAE2DA47E8724727874BB412F24ADF17CE22E22356808F60277713CA34F8EA8`.
- **API OTA & Unduhan**: Endpoint `releases/latest/download/serenade-modern.apk` dan `serenade-legacy.apk` terverifikasi HTTP 200.
- **Situs & GitHub Pages**: Repo `hrihq/serenade-site` diperbarui ke v1.28 (commit `e317b55`), Pages deploy `45497649667` SUKSES di https://hrihq.github.io/serenade-site/.

## 2026-11-28 — v1.29 (versionCode 37) — DIRILIS 2026-11-30

- **Fix widget "Tidak dapat memuat widget" (root cause)**: semua layout widget memakai `<View>` (`android.view.View`) yang TIDAK ber-annotasi `@RemoteView` → host inflate gagal (`Class not allowed to be inflated android.view.View`) di SEMUA varian. Diganti `<FrameLayout>`. Turut: per-variant capability flags di `WidgetUpdater` (hasArt/hasEq/hasCast/hasPrev) agar `setViewId` tak menunjuk id yang tak ada di layout varian tertentu.
- **Poles widget**: ikon app jadi **bulat** (`serenade_icon_round.png` + ring `widget_icon_ring.xml`), tombol putar berdenyut saat memutar (alpha sinus RemoteViews), tick widget dipercepat (450→300 ms saat playing). Notifikasi media: `setCategory(CATEGORY_TRANSPORT)` + `FOREGROUND_SERVICE_IMMEDIATE` + `setShowWhen(false)` untuk kompat OEM (vivo OriginOS / Samsung Now Bar).
- **Dynamic Island iQOO/OriginOS**: bukan kapsul in-app, tapi media notification + MediaSession sistem. Di OriginOS aktifkan **设置 → 通知与状态栏 → 更多通知设置 → 显示原子随身听**. Selain itu wajib: izin notifikasi, autostart ON, dan battery "tanpa batas" (OriginOS agresif membunuh foreground service → MediaSession hilang → island tak muncul).

## 2026-12-01 - v1.30 (versionCode 38) - DIRILIS 2026-12-01

- **Fix playback EOF/IO**: laporan user "Gagal memutar: ERROR_CODE_IO_UNSPECIFIED (EOFException)" pada lagu NOAH. Akar: URL stream di cache `StreamResolver` bisa kedaluwarsa/ditolak server walau TTL cache belum habis. `StreamResolver.invalidate(videoId)` baru membuang cache normal + `:low`. `PlaybackEngine.onPlayerError` kini mendeteksi ERROR_CODE_IO_UNSPECIFIED/NETWORK_CONNECTION_FAILED/TIMEOUT/BAD_HTTP_STATUS, invalidate cache, lalu `playCurrent()` ulang SEKALI per lagu (guard `ioRetrySongId`, reset saat STATE_READY / `playQueue`). Dilewati untuk lagu `ne:` (NewPipe lokal), `localUri` lokal, dan file offline.
- **CI**: GitHub Actions **46742614944 SUKSES** (17m10s) untuk commit `20c09e8`.
- **Release publik**: `v1.30` https://github.com/hrihq/serenade-site/releases/tag/v1.30. Situs commit `9c93511`.
  - `serenade-modern.apk`: 9.884.696 byte, SHA-256 `0C0FB444AEB270EE62125B6A48BE835CFABB70311478C3FC8FC666D6FAA425D9`.
  - `serenade-legacy.apk`: 10.054.684 byte, SHA-256 `467561B162A3F3B2E353D7805363FCEFD8F788989DA811DE2544E621B777096F`.
- **OTA**: `releases/latest/download/serenade-modern.apk` & `serenade-legacy.apk` terverifikasi HTTP 200 dengan ukuran benar.
