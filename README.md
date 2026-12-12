<h1 align="center">Trove VR</h1>

<p align="center"><b>A third-party NetEase Cloud Music client for PICO Spatial</b><br />The PICO Spatial adaptation of Trove: spatial window, Augment sidecar player, local library and online streaming.</p>

<p align="center">
<img src="https://img.shields.io/badge/license-GPLv3-orange" alt="License: GPL-3.0" />
<img src="https://img.shields.io/badge/platform-PICO%20Spatial%20SDK%206.3.4-3DDC84" alt="PICO Spatial SDK 6.3.4" />
<img src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF" alt="Kotlin + Compose" />
<img src="https://img.shields.io/badge/version-1.4.0--beta-blue" alt="Version 1.4.0-beta" />
</p>

<p align="center"><a href="README.md">English</a> · <a href="README.zh-CN.md">简体中文</a></p>

> [!IMPORTANT]
> Trove VR is an unofficial, independently maintained project. It is not affiliated with,
> endorsed by, or connected to NetEase Cloud Music, Apple, or PICO. Online features rely on
> third-party endpoints and may break at any time; please support the official services.
> The app has no ads and no analytics: apart from the NetEase endpoints themselves it
> uploads nothing, and your login credentials stay on the device.

## What is different from the phone app

- Runs as a spatial window app on top of **PICO Spatial SDK 6.3.4** (`com.pico.spatial` BOM), with a 1200×720dp resizable default window.
- **Augment sidecar player**: the fullscreen player can collapse into an Augment window on the side while you keep browsing the main window.
- Spatial UI: PICO Spatial Compose components, 3D hover lift, inspect mode, and a window-scoped modal host.
- Package `com.mashiro.trove.vr`, installable side by side with the phone app `com.mashiro.trove`.

## Features

### NetEase Cloud Music

- Sign in with a QR code, phone number + password, or SMS code; requests use the official eapi fingerprint with an optional web-compatible mode.
- Home: daily recommendations, Private Radar, Heartbeat mode, recommended playlists. Discover: playlist square, new albums, artist chart.
- Search hot words and suggestions; playlist import by link, creation, favouriting, reordering and privacy settings.
- Cloud disk, listening footprints, artist pages, saved albums, similar songs, and comments.
- "Like" is separate from local favourites; trial clips play with a hint, and failed stream resolutions are classified and retried.
- Downloads in multiple quality tiers with a custom folder, notification progress, and optional Wi-Fi playlist auto-cache.

### Local library

- Scan device audio and browse or search by track, artist, album, genre, composer, folder, and playlist.
- Recently added, duplicate cleanup, hiding tracks under 40 seconds, and smart playlist rules.
- Custom playlist covers and artist pictures; M3U import/export, NCM decoding; batch multi-select.

### Playback engine

- Custom FFmpeg + AAudio JNI core: FLAC, MP3, M4A/AAC, OGG, Opus, WAV, AIFF, APE, WavPack, DSF/DFF, WMA, and more.
- Gapless playback and crossfade up to 12 seconds; WSOLA speed 0.5×–2.0×; A-B loop; sleep timer.
- 10-band equalizer with profiles; BS.1770 LUFS dynamic volume normalisation; queue with shuffle and repeat.

### Lyrics

- Word-level (yrc) karaoke, translations, romanisation, duet lines split by singer, and interlude dots.
- Sources tried in order: NetEase → AMLL → LRCLIB → Kugou, configurable per track.
- ONNX forced alignment on device (Chinese / English / Japanese) when word timings are missing; models download on demand.
- System lyrics, a standalone lyrics notification, LRC export, and lyric offset calibration.

### Interface and data

- Apple Music-inspired visuals: glass and blur, dynamic backdrops, five now-playing themes, adaptive colours.
- 12 UI languages, light/dark themes, and a reduce-transparency option.
- Data analysis: library growth, audio quality mix, genre distribution, a listening heatmap, footprints timeline, and an annual report — all computed locally.
- Desktop library sync over LAN, mesh, or public addresses with pairing codes and certificate pinning; backup export and restore.

## Download

Get the APK from [Releases](https://github.com/MisakaMkotoo/TroveVR/releases). Current version: **1.4.0-beta** (`TroveVR-v1.4.0-beta_arm64-v8a.apk`).

Requires a **PICO headset running a system that supports Spatial SDK 6.3.4** (PICO OS 6), arm64-v8a. All builds use the same signing key, so future versions install over the current one; if an update reports a signature conflict, the old build came from a different key and must be uninstalled first.

Install:

```bash
adb install -r TroveVR-v1.4.0-beta_arm64-v8a.apk
```

Launch it from the app library; it opens as a 1200×720dp spatial window that can be moved and resized.

## Tech stack

- Kotlin Multiplatform: `androidApp` + `sharedLogic`, Compose Multiplatform 1.11.1 / Material3.
- PICO Spatial SDK 6.3.4 (`com.pico.spatial` BOM, hosted on the Volcengine artifact repository).
- Native playback core: FFmpeg 8.1.2 + AAudio (JNI), OpenSSL 3.0.x.
- ONNX Runtime 1.32.0 for lyric forced alignment.
- Toolchain: Kotlin 2.4.10, AGP 9.3.1, Gradle 9.5.0, JDK 21, NDK 30.0.16248370, `compileSdk 37` / `targetSdk 36` / `minSdk 31`.

## Building

Requirements:

- JDK 21
- Android SDK 37 (`compileSdk = 37`, `targetSdk = 36`, `minSdk = 31`)
- Android NDK 30.0.16248370
- Access to the Volcengine artifact repository (PICO Spatial SDK is configured in `settings.gradle.kts`)
- The Gradle wrapper bundled in this repository

Prebuilt FFmpeg and ONNX Runtime `.so` files are not distributed with the repository (`androidApp/src/main/jniLibs/` is ignored). Generate them first:

```bash
bash scripts/build-ffmpeg-android.sh all
bash scripts/build-onnxruntime-android.sh
```

Then:

```bash
# Debug build
./gradlew :androidApp:assembleProdDebug

# Release build (requires signing env vars)
export MOBILE_KEYSTORE_FILE=/path/to/keystore
export MOBILE_KEYSTORE_PASSWORD=...
export MOBILE_KEY_ALIAS=...
export MOBILE_KEY_PASSWORD=...
./gradlew :androidApp:assembleProdRelease
```

Without the signing variables the release build falls back to the debug signature, which is only suitable for local testing.

## Project layout

```text
androidApp/     Android / PICO app (spatial UI, playback service, NetEase, sync)
sharedLogic/    Shared playback queue and library models
scripts/        FFmpeg / OpenSSL / ONNX Runtime build and tooling scripts
tools/          Font subsetting and romanization data
licenses/       Full third-party license texts
brand/          App icon sources
fastlane/       Store metadata
```

## Upstream and acknowledgements

Trove VR is the PICO Spatial adaptation of [Trove](https://github.com/MisakaMkotoo/Trove).
Trove started from **Tune** by [exodi_dio](https://github.com/Exodi-dio) (GPL-3.0), a local music player,
and was later rebuilt into a NetEase Cloud Music third-party client.

- Interface design language: [Airmedy](https://github.com/misa198/airmedy) by misa198 (GPL-3.0).
- Some artist-page interactions adapted from [BitChord](https://github.com/kushagrasinghx/BitChord) (GPL-3.0).
- Lyric forced-alignment pipeline and ONNX models follow [MeloX-Android](https://github.com/lladlam/MeloX-Android) (GPL-3.0).
- NetEase endpoints, lyric source ranking, and request fingerprinting are heavily informed by [MeiloX](https://github.com/MeiloX/MeiloX) (GPL-3.0); no code is reused directly.
- Glass motion adapted from Glasmio (NEORUAA) and AndroidLiquidGlass (Kyant0); the artwork-flow backdrop is based on Kawarp (Better Lyrics); NCM decoding follows ncmdump.
- Full component and provenance list: [NOTICE](NOTICE).

## License

Licensed under the **GNU General Public License v3.0 (GPLv3)** — see [LICENSE](LICENSE).
As a GPLv3 derivative, redistributing modified builds requires keeping the copyright notices and license, and providing the corresponding source.
