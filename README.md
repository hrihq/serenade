# Serenade

Pemutar musik Android dengan antarmuka **miuix Liquid Glass** (blur + refraksi
lens, slider jelly yang bisa digeser), lirik sinkron, unduhan offline, recap
ala story, dan widget layar utama. Tanpa akun, tanpa iklan.

![Beranda](docs/beranda.jpg)
![Riwayat](docs/library.jpg)
![Pengaturan & audio](docs/pengaturan.jpg)

*(Tangkapan layar asli dari aplikasi; tema mengikuti warna aksen pilihan.)*

## Dua varian APK

Repo ini menghasilkan **dua APK terpisah** — tidak digabung agar tampilan kaca
tetap maksimal di perangkat baru dan tetap ringan di perangkat lama:

| Varian | Android | Tampilan |
|---|---|---|
| `modern` | 13+ (minSdk 33) | Liquid glass penuh: blur, refraksi lens, animasi blur antar tab |
| `legacy` | 10–12 (minSdk 29) | Permukaan solid tanpa efek kaca |

Fitur dan sumber musik di kedua varian identik. Kode glass ada di
`app/src/modern/`, padanan solidnya di `app/src/legacy/`; fitur bersama di
`app/src/main/`.

## Fitur

- **Katalog lengkap**: pencarian, beranda, playlist, radio, dan autoplay —
  katalog YouTube Music lewat InnerTube (klien `WEB_REMIX`), URL audio
  di-resolve dengan NewPipeExtractor.
- **Sumber kedua (FLAC/hi-res)**: NetEase Cloud Music. Tanpa akun tersedia
  MP3 320 kbps; dengan cookie akun VIP, kualitas lossless aktif.
- **Lirik sinkron** dari lrclib.net: baris aktif membesar dengan glow lembut,
  ketuk baris untuk melompat ke bagian lagu itu.
- **Offline**: cache otomatis untuk lagu yang sering diputar (batas bisa dipilih
  sendiri: 5/10/25/50, LRU) dan
  unduhan permanen. Tiga unduhan paralel di layanan latar depan, tetap jalan
  saat aplikasi ditutup, bisa dilanjutkan dari posisi terakhir.
- **Lagu lokal**: pindai audio perangkat (termasuk FLAC) dan putar bersama
  antrean streaming.
- **Recap / Wrapped**: periode bulan ini, tahun ini, atau sepanjang waktu,
  dihitung dari menit mendengar sungguhan. Setiap slide lagu teratas memutar
  lagunya, dan hasilnya bisa diekspor jadi gambar 1080×1920 untuk Instagram
  Story atau WhatsApp.
- **Widget 5 varian** (Small 2×2, Medium 4×1, Wide 4×2, Compact pill, Now
  Playing 5×2): monochrome gelap, artwork sebagai aksen, equalizer bergerak,
  fade saat ganti lagu — tersambung langsung ke engine pemutaran.
- **Impor playlist** dari Spotify, YouTube Music, Apple Music, atau daftar teks
  “Judul - Artis”; tiap lagu dicocokkan ke katalog lalu disimpan sebagai
  playlist lokal.
- **Tab Story**: tempel foto, tambahkan 3–5 lagu, atur posisi kartu — orang di
  foto tampil di depan kartu (pemisahan kedalaman), ekspor 1080×1920.
- **Personal**: “Sering Anda putar”, “Karena suka {artis}”, Daily Mix harian,
  dan mood discovery (Santai, Semangat, Sedih, Fokus, Pesta, Romantis).
- **Suara**: equalizer 5 band + preset, bass boost, virtualizer.
- **Tampilan**: mode gelap/terang, warna aksen bebas, background gambar
  pilihan sendiri dengan scrim adaptif.

## Arsitektur singkat

- `data/InnerTube.kt` — klien katalog + parser.
- `data/StreamResolver.kt` — resolusi URL audio (NewPipeExtractor + Rhino).
- `data/NetEase.kt` — sumber kedua (protokol eapi, kualitas bertingkat).
- `data/OfflineStore.kt`, `playback/DownloadService.kt` — unduhan & cache.
- `playback/PlaybackEngine.kt`, `playback/PlaybackService.kt` — antrean,
  smart queue, notifikasi media satu jalur.
- `data/LibraryStore.kt`, `data/Stats.kt` — pustaka lokal + statistik dengar.
- `ui/features/…` — beranda, cari, library, player, recap, story, importer.
- `widget/` — lima varian widget + pembaru state.

## Build

Tanpa JDK/SDK lokal — lewat GitHub Actions (JDK 17 Temurin, SDK 37 manual):
push ke `main` menghasilkan `assembleModernRelease` + `assembleLegacyRelease`
beserta artifact APK-nya. Secara lokal:

```bash
./gradlew :app:assembleModernRelease   # Android 13+
./gradlew :app:assembleLegacyRelease   # Android 10–12
```

Stack: AGP 9.2.1 / Gradle 9.4.1 / Kotlin 2.4.20 · compileSdk 37 · miuix 0.9.4 ·
kyant0/backdrop 2.0.1 · Media3 1.8.0 · Coil 2.7.0.

## Signing & update

Semua build (debug dan release, CI maupun lokal) ditandatangani **keystore
tetap** di `keystore/serenade.keystore`, jadi APK baru bisa dipasang langsung
menimpa versi lama tanpa uninstall dan tanpa kehilangan pustaka.

## Kredit

- [NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor) (GPL-3.0) — resolusi aliran audio.
- [lrclib.net](https://lrclib.net) — lirik sinkron.
- [miuix](https://github.com/miuix-kmp/miuix) + [kyant0/backdrop](https://github.com/Kyant0/AndroidLiquidGlass) — bahasa visual kaca.
- [Media3](https://developer.android.com/media/media3) dan [Coil](https://github.com/coil-kt/coil) — pemutaran dan gambar.

Musik dan hak ciptanya tetap milik pemegangnya masing-masing.
