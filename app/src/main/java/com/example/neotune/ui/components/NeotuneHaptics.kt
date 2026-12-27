package com.example.neotune.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import com.example.neotune.data.settings.AppSettings
import com.example.neotune.ui.haptics.Haptic
import com.example.neotune.ui.haptics.Haptics

/**
 * App-wide haptic dispatcher that upgrades standard view calls to composed
 * VibrationEffect primitives via [Haptics] (API 30+) while respecting the
 * user's [AppSettings.hapticsEnabled] preference.
 */
object NeotuneHaptics {
    private fun playComposed(view: View, haptic: Haptic, fallbackConstant: Int) {
        if (!AppSettings.hapticsEnabled.value) return
        runCatching { Haptics(view.context).play(haptic) }
            .onFailure { view.performHapticFeedback(fallbackConstant) }
    }

    fun playClick(view: View) {
        playComposed(view, Haptic.Tap, HapticFeedbackConstants.VIRTUAL_KEY)
    }

    fun playTick(view: View) {
        val fallback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            HapticFeedbackConstants.CLOCK_TICK
        } else {
            HapticFeedbackConstants.KEYBOARD_TAP
        }
        playComposed(view, Haptic.Tick, fallback)
    }

    fun playLongPress(view: View) {
        playComposed(view, Haptic.Select, HapticFeedbackConstants.LONG_PRESS)
    }

    fun playConfirm(view: View) {
        val fallback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }
        playComposed(view, Haptic.ToggleOn, fallback)
    }

    fun playReject(view: View) {
        val fallback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.REJECT
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }
        playComposed(view, Haptic.ToggleOff, fallback)
    }

    fun playGestureStart(view: View) {
        val fallback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.GESTURE_START
        } else {
            HapticFeedbackConstants.VIRTUAL_KEY
        }
        playComposed(view, Haptic.Tick, fallback)
    }

    fun playGestureActivate(view: View) {
        val fallback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }
        playComposed(view, Haptic.Expand, fallback)
    }

    /** Sharp snap impulse when a dragged item crosses a threshold and swaps with its neighbour. */
    fun playDragSnap(view: View) {
        val fallback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CLOCK_TICK
        } else {
            HapticFeedbackConstants.KEYBOARD_TAP
        }
        playComposed(view, Haptic.Tick, fallback)
    }

    fun playToggle(view: View, checked: Boolean) {
        if (checked) playConfirm(view) else playReject(view)
    }
}
