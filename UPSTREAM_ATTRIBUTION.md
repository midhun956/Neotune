# Upstream Attribution, Dependencies & Licensing

NeoTune incorporates and adapts components from open-source projects. In accordance with **GNU General Public License v3.0 (GPL-3.0-or-later)** and **Apache License 2.0**, all upstream sources, versions, and license obligations are documented below.

## Ported Upstream Components

### 1. BitChord (v1.10.1) — GPL-3.0-or-later
- **YouTube Music Engine** (`com.example.neotune.data.innertube.*`, `com.example.neotune.data.YtMusicRepository`):
  - Ported from BitChord `shared/src/jvmSharedMain/kotlin/com/music/bitchord/data/innertube/` and `app/src/main/java/com/music/bitchord/data/innertube/` (`StreamResolver.kt`, `InnerTubeXResolver.kt`, `Innertube.kt`, `InnertubeParser.kt`, `PlayerClient.kt`, `AndroidStreamHooks.kt`, `potoken/*`).
  - Adapted to remove all account, cookie, SAPISIDHASH, and authenticated library logic so NeoTune remains 100% account-free.
- **Service-Owned Playback & Audio Pipeline** (`com.example.neotune.playback.*`):
  - Ported from BitChord `app/src/main/java/com/music/bitchord/playback/` (`PlaybackService.kt`, `PlayerConnection.kt`, `StableSessionPlayer.kt`, `QueueCoordinator.kt`, `QueueTimeline.kt`, `QueueBuilder.kt`, `QueueHistory.kt`, `QueueShuffle.kt`, `Autoplay.kt`, `AudioCache.kt`, `DynamicLruCacheEvictor.kt`, `ChunkedDataSource.kt`, `StreamContainer.kt`, `EqualizerProcessor.kt`, `EqualizerCurve.kt`, `EqualizerPreset.kt`, `LoudnessProcessor.kt`, `PeakLimiter.kt`).
- **Liquid Glass Rendering System** (`com.example.neotune.ui.components.LiquidGlass.kt`, `GlassNavBar.kt`, `floatingtabbar/*`, `backdrop/*`, `OptimizedHaze.kt`, `ui/haptics/Haptics.kt`):
  - Ported directly from BitChord `app/src/main/java/com/music/bitchord/ui/components/` and `sharedUi/.../OptimizedHaze.kt`.
  - Underlying backdrop shader/RenderEffect engine: **Kyant0/backdrop** (Apache-2.0).
  - Integration glue (`Modifier.liquidGlass`, `GlassNavBar`): adapted from **EchoMusicApp/Echo-Music** (GPL-3.0) via BitChord.
- **Synced Lyrics Engine** (`com.example.neotune.data.lyrics.*`):
  - Ported from BitChord `shared/src/jvmSharedMain/kotlin/com/music/bitchord/data/lyrics/` (LRCLIB, KuGou, SimpMusic, BetterLyrics, LyricsPlus, YouTubeLyrics, Genius, EnhancedLrc, TtmlLyrics, LrcWriter).
- **Performance Architecture & UI Patterns** (`PlaybackPosition.kt`, `PlayerState.kt`, `HomeFeedRepository.kt`, `ShelfRow.kt`, `Skeletons.kt`, `PausedWhileScrolling.kt`, `proguard-rules.pro`, `baseline-prof.txt`):
  - Adapted from BitChord v1.10.1 (`PlaybackPosition.kt`, `PlayerState.kt`, `PlayerConnection.kt`, `MainViewModel.kt`, `HomeScreen.kt`, `ShelfRow.kt`, `Skeletons.kt`, `TopPicksShelf.kt`, `proguard-rules.pro`, `baseline-prof.txt`).

### 2. Upstream Extraction Libraries (Pinned Versions)
- **InnerTubeX**: `com.github.MetrolistGroup.innertubex:innertubex-android:v0.7.0`
- **NewPipeExtractor**: `com.github.TeamNewPipe:NewPipeExtractor:v0.26.3` (GPL-3.0-or-later)
  - Includes BitChord's patched `org/schabi/newpipe/extractor/utils/Utils.java` to avoid `URLEncoder(String, Charset)` `NoSuchMethodError` on Android API < 33; the jar's original `Utils.class` is stripped via `stripNewPipeExtractorUtils` in `app/build.gradle.kts`.
- **QuickJS**: `io.github.dokar3:quickjs-kt-android:1.0.14`
- **Rhino**: `org.mozilla:rhino:1.8.1`, `org.mozilla:rhino-engine:1.8.1`

### 3. Core Android / Kotlin Dependencies (Pinned in `gradle/libs.versions.toml`)
- Kotlin `2.3.20`, AGP `9.1.1`
- Media3 `1.11.0` (`media3-exoplayer`, `media3-session`, `media3-common`, `media3-datasource-okhttp`, `media3-exoplayer-dash`, `media3-exoplayer-hls`)
- Ktor `3.5.2` (`ktor-client-core`, `ktor-client-okhttp`, `ktor-client-content-negotiation`, `ktor-serialization-kotlinx-json`)
- Coil 3 `3.0.4` (`coil-compose`, `coil-network-okhttp`)
- Haze `1.3.1` (`haze`, `haze-materials`)
- Compose Foundation `1.10.0` (for `OverscrollFactory` / Liquid Glass)

## SDK Compatibility Note
- `minSdk` was updated from `25` to `26` (Android 8.0) to match BitChord and `innertubex-android` / Media3 1.11.0 requirements.
- `compileSdk` is `37` (`targetSdk = 36`), required by `innertubex-android:v0.7.0`.

## Maintaining the Extraction Engine
1. **Updating InnerTubeX**: Bump `innertubex` in `gradle/libs.versions.toml` and verify `InnerTubeXResolver.kt` against upstream API changes.
2. **Updating NewPipeExtractor**: Bump `newpipeExtractor` in `gradle/libs.versions.toml`. If updating past `v0.26.3`, verify `org/schabi/newpipe/extractor/utils/Utils.java` still matches upstream except for `encodeUrlUtf8`/`decodeUrlUtf8`, and confirm `stripNewPipeExtractorUtils` still strips `Utils.class`.
3. **Keeping Extraction Modular**: All YouTube Music browsing/search/stream resolution is isolated behind `YouTubeMusicApi`, `YtMusicRepository`, `Innertube`, and `StreamResolver` — UI screens never call InnerTube directly.
