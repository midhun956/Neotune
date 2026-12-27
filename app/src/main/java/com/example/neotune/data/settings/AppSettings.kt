package com.example.neotune.data.settings

import android.content.Context
import android.content.SharedPreferences
import com.example.neotune.LocalStorage
import com.example.neotune.data.innertube.AndroidStreamHooks
import com.example.neotune.data.innertube.StreamResolver
import com.example.neotune.data.lyrics.LyricsSource
import com.example.neotune.playback.EqLayout
import com.example.neotune.ui.theme.MaterialYouPalette
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AudioQuality(val label: String, val maxKbps: Int) {
    LOW("Low (64 kbps)", 64),
    MEDIUM("Medium (128 kbps)", 128),
    HIGH("High (256 kbps)", 256),
    BEST("Best Available", Int.MAX_VALUE),
}

enum class SwipeSongAction(val label: String) {
    ADD_TO_QUEUE("Add to queue"),
    PLAY_NEXT("Play next"),
    OFF("Off"),
}

enum class ThemeStyle(val id: String, val label: String, val subtitle: String) {
    MATERIAL_YOU(
        id = "material_you",
        label = "Material You",
        subtitle = "Expressive tonal colors & dynamic palettes",
    ),
    LIQUID_GLASS(
        id = "liquid_glass",
        label = "Liquid Glass",
        subtitle = "Pure monochrome translucent frosted surfaces",
    ),
    ;

    companion object {
        fun fromId(id: String?): ThemeStyle = when (id) {
            LIQUID_GLASS.id, "glass" -> LIQUID_GLASS
            else -> MATERIAL_YOU
        }
    }
}

enum class ThemeMode(val id: String, val label: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark"),
    ;

    companion object {
        fun fromId(id: String?): ThemeMode =
            entries.firstOrNull { it.id == id } ?: SYSTEM
    }
}

enum class GlassStyle(
    val id: String,
    val label: String,
    val subtitle: String,
    val blurRadiusDp: Float,
    val frostBlurRadiusDp: Float,
    val surfaceOpacityDark: Float,
    val surfaceOpacityLight: Float,
    val sheetOpacityDark: Float,
    val sheetOpacityLight: Float,
    val borderAlphaDark: Float,
    val borderAlphaLight: Float,
) {
    CLEAR(
        id = "clear",
        label = "Clear",
        subtitle = "Lighter tint, sharper refraction",
        blurRadiusDp = 6f,
        frostBlurRadiusDp = 12f,
        surfaceOpacityDark = 0.28f,
        surfaceOpacityLight = 0.34f,
        sheetOpacityDark = 0.68f,
        sheetOpacityLight = 0.72f,
        borderAlphaDark = 0.16f,
        borderAlphaLight = 0.12f,
    ),
    BALANCED(
        id = "balanced",
        label = "Balanced",
        subtitle = "Refined glass clarity & legibility",
        blurRadiusDp = 10f,
        frostBlurRadiusDp = 16f,
        surfaceOpacityDark = 0.42f,
        surfaceOpacityLight = 0.48f,
        sheetOpacityDark = 0.78f,
        sheetOpacityLight = 0.82f,
        borderAlphaDark = 0.13f,
        borderAlphaLight = 0.10f,
    ),
    FROSTED(
        id = "frosted",
        label = "Frosted",
        subtitle = "Denser blur, maximum text contrast",
        blurRadiusDp = 16f,
        frostBlurRadiusDp = 22f,
        surfaceOpacityDark = 0.60f,
        surfaceOpacityLight = 0.66f,
        sheetOpacityDark = 0.88f,
        sheetOpacityLight = 0.90f,
        borderAlphaDark = 0.10f,
        borderAlphaLight = 0.08f,
    ),
    ;

    companion object {
        fun fromId(id: String?): GlassStyle =
            entries.firstOrNull { it.id == id } ?: BALANCED
    }
}

object AppSettings {
    private const val PREFS_NAME = "neotune_playback_settings"
    const val DEFAULT_CACHE_LIMIT_BYTES = 1024L * 1024 * 1024 // 1.0 GB
    const val EQ_BAND_COUNT = EqLayout.MANUAL_COUNT // 7 bands matching EqualizerCurve & EqualizerPreset

    private var prefs: SharedPreferences? = null

    private val _audioQuality = MutableStateFlow(AudioQuality.BEST)
    val audioQuality: StateFlow<AudioQuality> = _audioQuality.asStateFlow()

    private val _downloadQuality = MutableStateFlow(AudioQuality.BEST)
    val downloadQuality: StateFlow<AudioQuality> = _downloadQuality.asStateFlow()

    private val _autoplay = MutableStateFlow(true)
    val autoplay: StateFlow<Boolean> = _autoplay.asStateFlow()

    private val _audioCacheLimitBytes = MutableStateFlow(DEFAULT_CACHE_LIMIT_BYTES)
    val audioCacheLimitBytes: StateFlow<Long> = _audioCacheLimitBytes.asStateFlow()

    // --- v2 Theme & Visual System ---
    private val _themeStyle = MutableStateFlow(ThemeStyle.LIQUID_GLASS)
    val themeStyle: StateFlow<ThemeStyle> = _themeStyle.asStateFlow()

    private val _themeMode = MutableStateFlow(ThemeMode.SYSTEM)
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _glassStyle = MutableStateFlow(GlassStyle.BALANCED)
    val glassStyle: StateFlow<GlassStyle> = _glassStyle.asStateFlow()

    private val _materialPalette = MutableStateFlow(MaterialYouPalette.DYNAMIC)
    val materialPalette: StateFlow<MaterialYouPalette> = _materialPalette.asStateFlow()

    private val _pureBlackDark = MutableStateFlow(true)
    val pureBlackDark: StateFlow<Boolean> = _pureBlackDark.asStateFlow()

    // Kept in sync with themeStyle == LIQUID_GLASS so existing Liquid Glass callers stay unified.
    private val _liquidGlassEnabled = MutableStateFlow(true)
    val liquidGlassEnabled: StateFlow<Boolean> = _liquidGlassEnabled.asStateFlow()
    val liquidGlass: StateFlow<Boolean> get() = liquidGlassEnabled

    private val _glassPerformance = MutableStateFlow(false)
    val glassPerformance: StateFlow<Boolean> = _glassPerformance.asStateFlow()

    private val _reduceAnimation = MutableStateFlow(false)
    val reduceAnimation: StateFlow<Boolean> = _reduceAnimation.asStateFlow()

    private val _animationSpeed = MutableStateFlow(1.0f)
    val animationSpeed: StateFlow<Float> = _animationSpeed.asStateFlow()

    private val _reduceDynamicBlur = MutableStateFlow(false)
    val reduceDynamicBlur: StateFlow<Boolean> = _reduceDynamicBlur.asStateFlow()

    private val _hapticsEnabled = MutableStateFlow(true)
    val hapticsEnabled: StateFlow<Boolean> = _hapticsEnabled.asStateFlow()

    private val _loudnessNormalization = MutableStateFlow(false)
    val loudnessNormalization: StateFlow<Boolean> = _loudnessNormalization.asStateFlow()

    private val _crossfadeSeconds = MutableStateFlow(0)
    val crossfadeSeconds: StateFlow<Int> = _crossfadeSeconds.asStateFlow()

    private val _gaplessPlayback = MutableStateFlow(true)
    val gaplessPlayback: StateFlow<Boolean> = _gaplessPlayback.asStateFlow()

    private val _equalizerEnabled = MutableStateFlow(false)
    val equalizerEnabled: StateFlow<Boolean> = _equalizerEnabled.asStateFlow()

    private val _equalizerPreset = MutableStateFlow("FLAT")
    val equalizerPreset: StateFlow<String> = _equalizerPreset.asStateFlow()

    private val _equalizerBandsDb = MutableStateFlow(List(EQ_BAND_COUNT) { 0f })
    val equalizerBandsDb: StateFlow<List<Float>> = _equalizerBandsDb.asStateFlow()

    private val _swipeRightAction = MutableStateFlow(SwipeSongAction.ADD_TO_QUEUE)
    val swipeRightAction: StateFlow<SwipeSongAction> = _swipeRightAction.asStateFlow()

    private val _swipeLeftAction = MutableStateFlow(SwipeSongAction.PLAY_NEXT)
    val swipeLeftAction: StateFlow<SwipeSongAction> = _swipeLeftAction.asStateFlow()

    // --- Lyrics Preferences ---
    private val _lyricsPrioritizeWordSync = MutableStateFlow(true)
    val lyricsPrioritizeWordSync: StateFlow<Boolean> = _lyricsPrioritizeWordSync.asStateFlow()

    private val _lyricsFontSizeScale = MutableStateFlow(1.0f)
    val lyricsFontSizeScale: StateFlow<Float> = _lyricsFontSizeScale.asStateFlow()

    private val _lyricsSourceOrder = MutableStateFlow(LyricsSource.offered)
    val lyricsSourceOrder: StateFlow<List<LyricsSource>> = _lyricsSourceOrder.asStateFlow()

    private val _enabledLyricsSources = MutableStateFlow(LyricsSource.offered.toSet())
    val enabledLyricsSources: StateFlow<Set<LyricsSource>> = _enabledLyricsSources.asStateFlow()

    // --- Experience Toggles ---
    private val _checkUpdatesOnStartup = MutableStateFlow(true)
    val checkUpdatesOnStartup: StateFlow<Boolean> = _checkUpdatesOnStartup.asStateFlow()

    private val _showHomeHeroSection = MutableStateFlow(true)
    val showHomeHeroSection: StateFlow<Boolean> = _showHomeHeroSection.asStateFlow()

    private val _showNowPlayingOutputLabel = MutableStateFlow(true)
    val showNowPlayingOutputLabel: StateFlow<Boolean> = _showNowPlayingOutputLabel.asStateFlow()

    val effectiveAudioQuality: AudioQuality
        get() = _audioQuality.value

    fun init(context: Context) {
        val app = context.applicationContext
        val p = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = p

        _audioQuality.value = p.getString("audio_quality", null)
            ?.let { runCatching { AudioQuality.valueOf(it) }.getOrNull() }
            ?: AudioQuality.BEST

        _downloadQuality.value = p.getString("download_quality", null)
            ?.let { runCatching { AudioQuality.valueOf(it) }.getOrNull() }
            ?: AudioQuality.BEST

        _autoplay.value = p.getBoolean("autoplay", true)

        // Migrate v1 theme preferences once so upgrades keep users' aesthetic choices cleanly.
        val legacyStyle = LocalStorage.loadAppThemeStyle(app)
        val legacyAccent = LocalStorage.loadAmoledAccent(app)
        val legacyGlass = p.getBoolean("liquid_glass_enabled", true)
        val savedStyle = p.getString("theme_style_v2", null)
        val resolvedStyle = if (savedStyle != null) {
            ThemeStyle.fromId(savedStyle)
        } else {
            migrateLegacyThemeStyle(legacyGlass)
        }
        _themeStyle.value = resolvedStyle
        _liquidGlassEnabled.value = resolvedStyle == ThemeStyle.LIQUID_GLASS

        _themeMode.value = p.getString("theme_mode_v2", null)
            ?.let { ThemeMode.fromId(it) }
            ?: if (legacyStyle == "amoled") ThemeMode.DARK else ThemeMode.SYSTEM

        _glassStyle.value = GlassStyle.fromId(p.getString("glass_style_v2", null))

        _materialPalette.value = p.getString("material_palette_v2", null)
            ?.let { MaterialYouPalette.fromId(it) }
            ?: migrateLegacyAccent(legacyStyle, legacyAccent)

        _pureBlackDark.value = p.getBoolean("pure_black_dark_v2", legacyStyle == "amoled")

        _glassPerformance.value = p.getBoolean("glass_performance", false)
        _reduceAnimation.value = p.getBoolean("reduce_animation", false)
        _animationSpeed.value = p.getFloat("animation_speed", 1.0f).coerceIn(0.5f, 2.0f)
        _reduceDynamicBlur.value = p.getBoolean("reduce_dynamic_blur", false)
        _hapticsEnabled.value = p.getBoolean("haptics_enabled", true)
        _loudnessNormalization.value = p.getBoolean("loudness_normalization", false)
        _crossfadeSeconds.value = p.getInt("crossfade_seconds", 0).coerceIn(0, 12)
        _gaplessPlayback.value = p.getBoolean("gapless_playback", true)
        _equalizerEnabled.value = p.getBoolean("equalizer_enabled", false)
        _equalizerPreset.value = normalizePresetName(p.getString("equalizer_preset", "FLAT"))

        _swipeRightAction.value = p.getString("swipe_right_action", null)
            ?.let { runCatching { SwipeSongAction.valueOf(it) }.getOrNull() }
            ?: SwipeSongAction.ADD_TO_QUEUE
        _swipeLeftAction.value = p.getString("swipe_left_action", null)
            ?.let { runCatching { SwipeSongAction.valueOf(it) }.getOrNull() }
            ?: SwipeSongAction.PLAY_NEXT

        _equalizerBandsDb.value = parseEqualizerBands(p.getString("equalizer_bands", null))

        _lyricsPrioritizeWordSync.value = p.getBoolean("lyrics_prioritize_word_sync", true)
        _lyricsFontSizeScale.value = p.getFloat("lyrics_font_size_scale", 1.0f).coerceIn(0.8f, 1.35f)
        _lyricsSourceOrder.value = parseLyricsSourceOrder(p.getString("lyrics_source_order", null))
        _enabledLyricsSources.value = parseEnabledLyricsSources(p.getString("lyrics_enabled_sources", null))

        _checkUpdatesOnStartup.value = p.getBoolean("check_updates_on_startup", true)
        _showHomeHeroSection.value = p.getBoolean("show_home_hero_section", true)
        _showNowPlayingOutputLabel.value = p.getBoolean("show_np_output_label", true)

        // Sync with legacy LocalStorage cache limit string if present
        val legacyLimit = LocalStorage.loadCacheLimit(app)
        _audioCacheLimitBytes.value = p.getLong(
            "audio_cache_limit_bytes",
            parseCacheLimitBytes(legacyLimit),
        )

        AndroidStreamHooks.qualityMaxKbps = { _audioQuality.value.maxKbps }
    }

    internal fun migrateLegacyThemeStyle(legacyGlassEnabled: Boolean): ThemeStyle =
        if (legacyGlassEnabled) ThemeStyle.LIQUID_GLASS else ThemeStyle.MATERIAL_YOU

    internal fun migrateLegacyAccent(legacyStyle: String, legacyAccent: String): MaterialYouPalette =
        if (legacyStyle == "material") {
            MaterialYouPalette.DYNAMIC
        } else {
            when (legacyAccent) {
                "green" -> MaterialYouPalette.FOREST
                "blue" -> MaterialYouPalette.OCEAN
                "coral" -> MaterialYouPalette.ROSE
                "orange" -> MaterialYouPalette.AMBER
                else -> MaterialYouPalette.VIOLET
            }
        }

    internal fun parseEqualizerBands(raw: String?): List<Float> {
        if (raw.isNullOrBlank()) return List(EQ_BAND_COUNT) { 0f }
        val parsed = raw.split(",").mapNotNull { it.trim().toFloatOrNull()?.coerceIn(-12f, 12f) }
        return when {
            parsed.size == EQ_BAND_COUNT -> parsed
            parsed.size > EQ_BAND_COUNT -> List(EQ_BAND_COUNT) { 0f } // Legacy 10-band config resets cleanly to flat 7-band
            else -> List(EQ_BAND_COUNT) { 0f }
        }
    }

    private fun normalizePresetName(raw: String?): String = when (raw?.trim()?.uppercase()) {
        "BASS BOOST", "BASS_BOOST" -> "BASS_BOOST"
        "VOCAL" -> "VOCAL"
        "TREBLE BOOST", "TREBLE_BOOST" -> "TREBLE_BOOST"
        "ROCK" -> "ROCK"
        "POP", "LOUDNESS" -> "LOUDNESS"
        "ELECTRONIC" -> "ELECTRONIC"
        null, "", "FLAT" -> "FLAT"
        else -> raw.trim().uppercase()
    }

    internal fun parseLyricsSourceOrder(raw: String?): List<LyricsSource> {
        if (raw.isNullOrBlank()) return LyricsSource.offered
        val parsed = raw.split(",").mapNotNull { name ->
            runCatching { LyricsSource.valueOf(name.trim()) }.getOrNull()
        }
        return LyricsSource.ordered(parsed)
    }

    internal fun parseEnabledLyricsSources(raw: String?): Set<LyricsSource> {
        if (raw == null) return LyricsSource.offered.toSet()
        if (raw.isBlank()) return emptySet()
        return raw.split(",").mapNotNull { name ->
            runCatching { LyricsSource.valueOf(name.trim()) }.getOrNull()
        }.filter { !it.hidden }.toSet()
    }

    fun setThemeStyle(style: ThemeStyle) {
        _themeStyle.value = style
        val glassOn = style == ThemeStyle.LIQUID_GLASS
        _liquidGlassEnabled.value = glassOn
        prefs?.edit()
            ?.putString("theme_style_v2", style.id)
            ?.putBoolean("liquid_glass_enabled", glassOn)
            ?.apply()
    }

    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
        prefs?.edit()?.putString("theme_mode_v2", mode.id)?.apply()
    }

    fun setGlassStyle(style: GlassStyle) {
        _glassStyle.value = style
        prefs?.edit()?.putString("glass_style_v2", style.id)?.apply()
    }

    fun setMaterialPalette(palette: MaterialYouPalette) {
        _materialPalette.value = palette
        prefs?.edit()?.putString("material_palette_v2", palette.id)?.apply()
    }

    fun setPureBlackDark(enabled: Boolean) {
        _pureBlackDark.value = enabled
        prefs?.edit()?.putBoolean("pure_black_dark_v2", enabled)?.apply()
    }

    fun setLiquidGlassEnabled(enabled: Boolean) {
        setThemeStyle(if (enabled) ThemeStyle.LIQUID_GLASS else ThemeStyle.MATERIAL_YOU)
    }

    fun setAudioQuality(quality: AudioQuality) {
        if (_audioQuality.value != quality) {
            _audioQuality.value = quality
            prefs?.edit()?.putString("audio_quality", quality.name)?.apply()
            StreamResolver.forgetResolved()
        }
    }

    fun setDownloadQuality(quality: AudioQuality) {
        _downloadQuality.value = quality
        prefs?.edit()?.putString("download_quality", quality.name)?.apply()
    }

    fun setAutoplay(enabled: Boolean) {
        _autoplay.value = enabled
        prefs?.edit()?.putBoolean("autoplay", enabled)?.apply()
    }

    fun setShuffleEnabled(enabled: Boolean) {
        prefs?.edit()?.putBoolean("shuffle_enabled", enabled)?.apply()
    }

    fun setAudioCacheLimitBytes(bytes: Long) {
        _audioCacheLimitBytes.value = bytes
        prefs?.edit()?.putLong("audio_cache_limit_bytes", bytes)?.apply()
    }

    fun setGlassPerformance(enabled: Boolean) {
        _glassPerformance.value = enabled
        prefs?.edit()?.putBoolean("glass_performance", enabled)?.apply()
    }

    fun setReduceAnimation(enabled: Boolean) {
        _reduceAnimation.value = enabled
        prefs?.edit()?.putBoolean("reduce_animation", enabled)?.apply()
    }

    fun setAnimationSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        _animationSpeed.value = clamped
        prefs?.edit()?.putFloat("animation_speed", clamped)?.apply()
    }

    fun setReduceDynamicBlur(enabled: Boolean) {
        _reduceDynamicBlur.value = enabled
        prefs?.edit()?.putBoolean("reduce_dynamic_blur", enabled)?.apply()
    }

    fun setHapticsEnabled(enabled: Boolean) {
        _hapticsEnabled.value = enabled
        prefs?.edit()?.putBoolean("haptics_enabled", enabled)?.apply()
    }

    fun setLoudnessNormalization(enabled: Boolean) {
        _loudnessNormalization.value = enabled
        prefs?.edit()?.putBoolean("loudness_normalization", enabled)?.apply()
    }

    fun setCrossfadeSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(0, 12)
        _crossfadeSeconds.value = clamped
        prefs?.edit()?.putInt("crossfade_seconds", clamped)?.apply()
    }

    fun setGaplessPlayback(enabled: Boolean) {
        _gaplessPlayback.value = enabled
        prefs?.edit()?.putBoolean("gapless_playback", enabled)?.apply()
    }

    fun setEqualizerEnabled(enabled: Boolean) {
        _equalizerEnabled.value = enabled
        prefs?.edit()?.putBoolean("equalizer_enabled", enabled)?.apply()
    }

    fun setEqualizerPreset(preset: String, bandsDb: List<Float>) {
        val normalized = if (bandsDb.size == EQ_BAND_COUNT) {
            bandsDb.map { it.coerceIn(-12f, 12f) }
        } else {
            List(EQ_BAND_COUNT) { 0f }
        }
        _equalizerPreset.value = preset
        _equalizerBandsDb.value = normalized
        prefs?.edit()
            ?.putString("equalizer_preset", preset)
            ?.putString("equalizer_bands", normalized.joinToString(","))
            ?.apply()
    }

    fun setSwipeRightAction(action: SwipeSongAction) {
        _swipeRightAction.value = action
        prefs?.edit()?.putString("swipe_right_action", action.name)?.apply()
    }

    fun setSwipeLeftAction(action: SwipeSongAction) {
        _swipeLeftAction.value = action
        prefs?.edit()?.putString("swipe_left_action", action.name)?.apply()
    }

    fun setLyricsPrioritizeWordSync(enabled: Boolean) {
        _lyricsPrioritizeWordSync.value = enabled
        prefs?.edit()?.putBoolean("lyrics_prioritize_word_sync", enabled)?.apply()
    }

    fun setLyricsFontSizeScale(scale: Float) {
        val clamped = scale.coerceIn(0.8f, 1.35f)
        _lyricsFontSizeScale.value = clamped
        prefs?.edit()?.putFloat("lyrics_font_size_scale", clamped)?.apply()
    }

    fun setLyricsSourceOrder(order: List<LyricsSource>) {
        val normalized = LyricsSource.ordered(order)
        _lyricsSourceOrder.value = normalized
        prefs?.edit()?.putString("lyrics_source_order", normalized.joinToString(",") { it.name })?.apply()
    }

    fun setLyricsSourceEnabled(source: LyricsSource, enabled: Boolean) {
        val updated = _enabledLyricsSources.value.toMutableSet().apply {
            if (enabled) add(source) else remove(source)
        }
        _enabledLyricsSources.value = updated
        prefs?.edit()?.putString("lyrics_enabled_sources", updated.joinToString(",") { it.name })?.apply()
    }

    fun resetLyricsSources() {
        _lyricsSourceOrder.value = LyricsSource.offered
        _enabledLyricsSources.value = LyricsSource.offered.toSet()
        prefs?.edit()
            ?.remove("lyrics_source_order")
            ?.remove("lyrics_enabled_sources")
            ?.apply()
    }

    fun setCheckUpdatesOnStartup(enabled: Boolean) {
        _checkUpdatesOnStartup.value = enabled
        prefs?.edit()?.putBoolean("check_updates_on_startup", enabled)?.apply()
    }

    fun setShowHomeHeroSection(enabled: Boolean) {
        _showHomeHeroSection.value = enabled
        prefs?.edit()?.putBoolean("show_home_hero_section", enabled)?.apply()
    }

    fun setShowNowPlayingOutputLabel(enabled: Boolean) {
        _showNowPlayingOutputLabel.value = enabled
        prefs?.edit()?.putBoolean("show_np_output_label", enabled)?.apply()
    }

    fun parseCacheLimitBytes(limitStr: String): Long = when (limitStr) {
        "500 MB" -> 500L * 1024 * 1024
        "1.0 GB" -> 1024L * 1024 * 1024
        "2.0 GB" -> 2L * 1024 * 1024 * 1024
        "5.0 GB" -> 5L * 1024 * 1024 * 1024
        "Unlimited" -> Long.MAX_VALUE
        else -> DEFAULT_CACHE_LIMIT_BYTES
    }
}
