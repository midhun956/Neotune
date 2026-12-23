<p align="center">
  <img src="assets/logo.png" width="128" height="128" alt="NeoTune Logo" />
</p>

<h1 align="center">NeoTune</h1>

<p align="center">
  A native, 100% serverless, account-free Android music streaming and offline playback client built with Kotlin, Jetpack Compose, Media3, and Liquid Glass.
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026%2B)-green.svg?style=flat-square&logo=android" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/Kotlin-2.5.0-purple.svg?style=flat-square&logo=kotlin" alt="Kotlin" />
  <img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-blue.svg?style=flat-square&logo=jetpackcompose" alt="Jetpack Compose" />
  <img src="https://img.shields.io/badge/License-GPL--3.0--or--later-orange.svg?style=flat-square" alt="GPL-3.0-or-later" />
</p>

---

## Features

### Serverless & Account-Free
- **Zero Login or External Server**: Direct on-device YouTube Music discovery, search, artist/album/playlist browsing, radio/autoplay, and audio stream resolution powered by `InnerTubeX`, `NewPipeExtractor`, and a WebView BotGuard PoToken minter—no external backend server, Google sign-in, or cookies required.
- **Home Feed & Regional Charts**: Offline-capable stale-while-revalidate caches for **Trending**, **Quick picks**, **Keep listening**, and **More charts** with a country selector.

### Media3 Playback & Audio Engine
- **Service-Owned Playback**: `PlaybackService` (`MediaSessionService`) manages ExoPlayer, `StableSessionPlayer`, `AudioCache` (`SimpleCache` + `DynamicLruCacheEvictor` + `ChunkedDataSource`), a three-tier queue (`USER_QUEUE`, `CONTEXT`, `AUTOPLAY`), shuffle, repeat modes, autoplay, sleep timer, and automatic stream URL expiration recovery.
- **Audio DSP & Effects**: 7-band manual equalizer (backed by `EqualizerProcessor` with 16 presets + Custom), loudness normalization (`LoudnessProcessor`), peak limiter (`PeakLimiter`), gapless playback, configurable crossfade, and selectable streaming/download quality.

### Offline Downloads & Local-First Privacy
- **Dedicated Offline Downloads**: Atomic chunked track downloads via `DownloadManager` with cached artwork and lyrics, kept separate from the LRU streaming cache with configurable cache limits.
- **Private by Default**: Android cloud backup is disabled (`android:allowBackup="false"`), and libraries, likes, playlists, and settings can be exported/imported locally as JSON via Storage Access Framework (`LocalBackupManager`).

### Liquid Glass UI, Icons & Synced Lyrics
- **Modern Adaptive Visuals**: Ported `Kyant0/backdrop` + `FloatingTabBar` + `GlassNavBar` with spring physics, hardware-accelerated glass/frost rendering, dynamic album-art ambient gradients, AMOLED dark mode, accent presets, configurable animation speed, and automatic fallback on Android < 12 or reduced-blur mode.
- **Switchable Chord Pulse Icons**: Defaults to **Neon AMOLED**, with 8 additional launcher styles (**Liquid Glass**, **Glass Dark**, **Glass Clear**, **Sunset Coral**, **Aurora Cyan**, **Emerald Lime**, **B&W Dark**, **B&W Light**) selectable under **Settings → Appearance → App Icon**, plus an Android 13+ monochrome themed icon layer.
- **Synced Lyrics**: Concurrent multi-provider lyrics resolution (`LyricsRepository`: LrcRed, BetterLyrics, BiniLyrics, LyricsPlus, SimpMusicLyrics, Unison, LRCLIB, KuGou, plus YouTube/Genius support) with auto-scroll, tap-to-seek, per-track timing offset, and local caching.

<p align="center">
  <img src="assets/icon_variants.png" alt="NeoTune Chord Pulse Icon Variants" />
</p>

---

## Project Structure

```text
Neotune/
├── app/                     # Android app (Jetpack Compose, Media3, Coil 3, InnerTube)
├── assets/                  # Branding logo & icon variant preview
└── UPSTREAM_ATTRIBUTION.md  # Ported BitChord/upstream components & license notices
```

---

## Build & Test

**Requirements:** Android Studio / Android SDK (`compileSdk = 37`, `minSdk = 26`, `targetSdk = 36`) and JDK 17+.

```bash
# Run unit tests
./gradlew testDebugUnitTest

# Build debug APKs (ABI splits + universal)
./gradlew assembleDebug

# Build R8-minified release APKs (with resource shrinking & baseline profile)
./gradlew assembleRelease
```

---

## Tech Stack

- **UI & Graphics**: Kotlin, Jetpack Compose, Material 3, Coil 3, Kyant0 Backdrop, Palette, AndroidX Metrics (`JankStats`)
- **Media & DSP**: AndroidX Media3 (`ExoPlayer`, `MediaSessionService`, DASH/HLS/OkHttp datasources), custom EQ/loudness/limiter audio processors
- **Networking & Extraction**: Ktor (`OkHttp` engine), Kotlinx Serialization, `InnerTubeX`, `NewPipeExtractor`, `QuickJS`, `Rhino`

---

## Attribution & License

NeoTune incorporates and adapts open-source components (including **BitChord v1.10.1**, **NewPipeExtractor**, **Echo-Music**, **Kyant0/backdrop**, **InnerTubeX**, and others). See [UPSTREAM_ATTRIBUTION.md](UPSTREAM_ATTRIBUTION.md) for the complete component inventory, pinned versions, and **GPL-3.0-or-later** / **Apache-2.0** license details.
