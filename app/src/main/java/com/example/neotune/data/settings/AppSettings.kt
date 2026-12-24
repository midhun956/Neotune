package com.example.neotune.data.settings

import android.content.Context
import android.content.SharedPreferences
import com.example.neotune.LocalStorage
import com.example.neotune.data.innertube.AndroidStreamHooks
import com.example.neotune.data.innertube.StreamResolver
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

object AppSettings {
    private const val PREFS_NAME = "neotune_playback_settings"
    const val DEFAULT_CACHE_LIMIT_BYTES = 1024L * 1024 * 1024 // 1.0 GB

    private var prefs: SharedPreferences? = null

    private val _audioQuality = MutableStateFlow(AudioQuality.BEST)
    val audioQuality: StateFlow<AudioQuality> = _audioQuality.asStateFlow()

    private val _downloadQuality = MutableStateFlow(AudioQuality.BEST)
    val downloadQuality: StateFlow<AudioQuality> = _downloadQuality.asStateFlow()

    private val _autoplay = MutableStateFlow(true)
    val autoplay: StateFlow<Boolean> = _autoplay.asStateFlow()

    private val _audioCacheLimitBytes = MutableStateFlow(DEFAULT_CACHE_LIMIT_BYTES)
    val audioCacheLimitBytes: StateFlow<Long> = _audioCacheLimitBytes.asStateFlow()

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

    private val _loudnessNormalization = MutableStateFlow(false)
    val loudnessNormalization: StateFlow<Boolean> = _loudnessNormalization.asStateFlow()

    private val _crossfadeSeconds = MutableStateFlow(0)
    val crossfadeSeconds: StateFlow<Int> = _crossfadeSeconds.asStateFlow()

    private val _gaplessPlayback = MutableStateFlow(true)
    val gaplessPlayback: StateFlow<Boolean> = _gaplessPlayback.asStateFlow()

    private val _equalizerEnabled = MutableStateFlow(false)
    val equalizerEnabled: StateFlow<Boolean> = _equalizerEnabled.asStateFlow()

    private val _equalizerPreset = MutableStateFlow("Flat")
    val equalizerPreset: StateFlow<String> = _equalizerPreset.asStateFlow()

    private val _equalizerBandsDb = MutableStateFlow(List(10) { 0f })
    val equalizerBandsDb: StateFlow<List<Float>> = _equalizerBandsDb.asStateFlow()

    private val _swipeRightAction = MutableStateFlow(SwipeSongAction.ADD_TO_QUEUE)
    val swipeRightAction: StateFlow<SwipeSongAction> = _swipeRightAction.asStateFlow()

    private val _swipeLeftAction = MutableStateFlow(SwipeSongAction.PLAY_NEXT)
    val swipeLeftAction: StateFlow<SwipeSongAction> = _swipeLeftAction.asStateFlow()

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
        _liquidGlassEnabled.value = p.getBoolean("liquid_glass_enabled", true)
        _glassPerformance.value = p.getBoolean("glass_performance", false)
        _reduceAnimation.value = p.getBoolean("reduce_animation", false)
        _animationSpeed.value = p.getFloat("animation_speed", 1.0f).coerceIn(0.5f, 2.0f)
        _reduceDynamicBlur.value = p.getBoolean("reduce_dynamic_blur", false)
        _loudnessNormalization.value = p.getBoolean("loudness_normalization", false)
        _crossfadeSeconds.value = p.getInt("crossfade_seconds", 0).coerceIn(0, 12)
        _gaplessPlayback.value = p.getBoolean("gapless_playback", true)
        _equalizerEnabled.value = p.getBoolean("equalizer_enabled", false)
        _equalizerPreset.value = p.getString("equalizer_preset", "Flat") ?: "Flat"

        _swipeRightAction.value = p.getString("swipe_right_action", null)
            ?.let { runCatching { SwipeSongAction.valueOf(it) }.getOrNull() }
            ?: SwipeSongAction.ADD_TO_QUEUE
        _swipeLeftAction.value = p.getString("swipe_left_action", null)
            ?.let { runCatching { SwipeSongAction.valueOf(it) }.getOrNull() }
            ?: SwipeSongAction.PLAY_NEXT

        val bandsStr = p.getString("equalizer_bands", null)
        if (!bandsStr.isNullOrBlank()) {
            val parsed = bandsStr.split(",").mapNotNull { it.toFloatOrNull() }
            if (parsed.size == 10) _equalizerBandsDb.value = parsed
        }

        // Sync with legacy LocalStorage cache limit string if present
        val legacyLimit = LocalStorage.loadCacheLimit(app)
        _audioCacheLimitBytes.value = p.getLong(
            "audio_cache_limit_bytes",
            parseCacheLimitBytes(legacyLimit),
        )

        AndroidStreamHooks.qualityMaxKbps = { _audioQuality.value.maxKbps }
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

    fun setLiquidGlassEnabled(enabled: Boolean) {
        _liquidGlassEnabled.value = enabled
        prefs?.edit()?.putBoolean("liquid_glass_enabled", enabled)?.apply()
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
        _equalizerPreset.value = preset
        _equalizerBandsDb.value = bandsDb
        prefs?.edit()
            ?.putString("equalizer_preset", preset)
            ?.putString("equalizer_bands", bandsDb.joinToString(","))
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

    fun parseCacheLimitBytes(limitStr: String): Long = when (limitStr) {
        "500 MB" -> 500L * 1024 * 1024
        "1.0 GB" -> 1024L * 1024 * 1024
        "2.0 GB" -> 2L * 1024 * 1024 * 1024
        "5.0 GB" -> 5L * 1024 * 1024 * 1024
        "Unlimited" -> Long.MAX_VALUE
        else -> DEFAULT_CACHE_LIMIT_BYTES
    }
}
