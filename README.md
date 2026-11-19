# Serenade

Music player Android dengan navbar **miuix Liquid Glass** (blur + refraksi lens,
slider jelly yang bisa digeser) — streaming dari katalog **YouTube Music**,
tanpa login.

## Dari mana musiknya?

Terinspirasi Auralys (auralys.net). Hasil bongkar APK-nya: Auralys adalah
rebrand **Metrolist** (open-source, MetrolistGroup/Metrolist). Musiknya bukan
dari server rahasia — melainkan **YouTube Music via InnerTube API**
(`music.youtube.com/youtubei/v1`), stream audio dari `googlevideo.com`.

Serenade memakai pipeline yang sama, diverifikasi live:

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
- **Widget home screen 5 varian** (Small 2×2, Medium 4×1, Wide 4×2,
  Compact pill 4×1, Now Playing 5×2): monochrome gelap, artwork sebagai
  aksen, progress + waktu, kontrol prev/play/next/shuffle/repeat/cast —
  tersambung langsung ke playback engine (RemoteViews, update 1 detik
  saat memutar, hanya bila widget terpasang).
- Login Google native (Authorization API → bottom sheet pilih akun asli),
  cadangan kode TV tanpa setup.

## Setup login Google (Google Cloud Console)

Login native butuh aplikasi terdaftar di Google Cloud Console. Tanpa ini
muncul error `UnregisteredOnApiConsole` — jalur **kode TV** tetap bisa dipakai.

Yang harus dikonfigurasi (sekali):

1. Buat project di https://console.cloud.google.com (atau pakai yang ada).
2. **OAuth consent screen**: External; isi nama app + email; tambahkan akun
   Google Anda sebagai **test user**; scope `https://www.googleapis.com/auth/youtube`.
3. **Credentials → Create credentials → OAuth client ID → Android**:
   - Package name: `com.serenade.app`
   - SHA-1 certificate fingerprint (keystore tetap repo ini):
     `F0:DE:CB:4C:72:FE:A5:E3:03:34:4B:6D:7A:33:14:46:C5:F3:A2:9D`
4. **APIs & Services → Enable**: YouTube Data API v3.
5. Tunggu beberapa menit propagasi, lalu coba "Lanjut dengan Google".

Tidak ada client ID yang di-hardcode di kode: Authorization API mengenali
aplikasi dari packageName + signature APK. Debug & release memakai keystore
yang sama (`keystore/serenade.keystore`, alias `serenade`), jadi SHA-1 di atas
berlaku untuk semua build.

## Signing & update

Semua build (debug/release, CI/lokal) ditandatangani **keystore tetap** di
`keystore/serenade.keystore`. Akibatnya update bisa langsung install tanpa
uninstall. (Build lama memakai debug key CI yang acak per build — signature
tidak cocok, makanya dulu harus uninstall.) Instalasi pertama versi bertanda
tangan baru masih perlu uninstall sekali dari build lama.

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