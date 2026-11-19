# GlassTune

Music player Android dengan navbar **miuix Liquid Glass** (blur + refraksi lens,
slider jelly yang bisa digeser) — streaming dari katalog **YouTube Music**,
tanpa login.

## Dari mana musiknya?

Terinspirasi Auralys (auralys.net). Hasil bongkar APK-nya: Auralys adalah
rebrand **Metrolist** (open-source, MetrolistGroup/Metrolist). Musiknya bukan
dari server rahasia — melainkan **YouTube Music via InnerTube API**
(`music.youtube.com/youtubei/v1`), stream audio dari `googlevideo.com`.

GlassTune memakai pipeline yang sama, diverifikasi live:

- **Search / beranda / playlist / radio** → InnerTube client `WEB_REMIX`
  (tanpa login, tanpa API key).
- **URL stream** → [NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor)
  v0.27.1: player YouTube 2026 mengembalikan signature-cipher terobfuscasi VM +
  parameter throttle `n`; NPE menjalankan decipher dari base.js asli via Rhino.
  Hasil: direct URL itag 140/251, ~1.7 MB/s tanpa throttling.
- **Lirik synced** → [lrclib.net](https://lrclib.net).
- **Playback** → Media3 ExoPlayer + MediaSessionService (notifikasi media,
  kontrol lockscreen/Bluetooth, audio focus, autoplay radio saat antrian habis).

## Fitur

- 3 tab liquid glass: Beranda (rak YouTube Music), Cari, Library (favorit + riwayat)
- Mini player glass + full player: artwork, seek, shuffle/repeat, antrian, lirik synced
- Buka playlist/album dari beranda, putar semua / acak
- Tema miuix: Monet (ikut wallpaper) atau aksen tetap, mode gelap/terang
- Favorit & riwayat persisten (JSON lokal)

## Build

Tanpa JDK/SDK lokal — via GitHub Actions (JDK 17 Temurin, SDK 37 manual):
push ke `main` → `assembleDebug` + `assembleRelease` → artifact APK.

Stack: AGP 9.2.1 / Gradle 9.4.1 / Kotlin 2.4.20, compileSdk 37, minSdk 33,
miuix 0.9.4, kyant0/backdrop 2.0.1, Media3 1.8.0, Coil 2.7.0.

## Kredit

- Investigasi sumber: APK Auralys 4.1.0 (sha256 011479a9…) = Metrolist.
- [NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor) (GPL-3.0) — resolusi stream.
- [miuix](https://github.com/miuix-kmp/miuix) + [kyant0/backdrop](https://github.com/Kyant0/AndroidLiquidGlass) — UI glass.
- [lrclib](https://lrclib.net) — lirik.