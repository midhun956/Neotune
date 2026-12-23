package com.example.neotune.data.settings

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import com.example.neotune.R

/**
 * Switchable Chord Pulse launcher icon variants backed by `<activity-alias>`
 * entries in AndroidManifest.xml. [NEON_AMOLED] is enabled by default.
 */
enum class AppIcon(
    val id: String,
    val label: String,
    val aliasClassName: String,
    @param:DrawableRes val previewRes: Int,
) {
    NEON_AMOLED(
        id = "neon_amoled",
        label = "Neon AMOLED",
        aliasClassName = "com.example.neotune.MainActivityNeonAmoled",
        previewRes = R.drawable.ic_icon_neon_amoled_preview,
    ),
    LIQUID_GLASS(
        id = "liquid_glass",
        label = "Liquid Glass",
        aliasClassName = "com.example.neotune.MainActivityLiquidGlass",
        previewRes = R.drawable.ic_icon_liquid_glass_preview,
    ),
    GLASS_DARK(
        id = "glass_dark",
        label = "Glass Dark",
        aliasClassName = "com.example.neotune.MainActivityGlassDark",
        previewRes = R.drawable.ic_icon_glass_dark_preview,
    ),
    GLASS_CLEAR(
        id = "glass_clear",
        label = "Glass Clear",
        aliasClassName = "com.example.neotune.MainActivityGlassClear",
        previewRes = R.drawable.ic_icon_glass_clear_preview,
    ),
    SUNSET_CORAL(
        id = "sunset_coral",
        label = "Sunset Coral",
        aliasClassName = "com.example.neotune.MainActivitySunsetCoral",
        previewRes = R.drawable.ic_icon_sunset_coral_preview,
    ),
    AURORA_CYAN(
        id = "aurora_cyan",
        label = "Aurora Cyan",
        aliasClassName = "com.example.neotune.MainActivityAuroraCyan",
        previewRes = R.drawable.ic_icon_aurora_cyan_preview,
    ),
    EMERALD_LIME(
        id = "emerald_lime",
        label = "Emerald Lime",
        aliasClassName = "com.example.neotune.MainActivityEmeraldLime",
        previewRes = R.drawable.ic_icon_emerald_lime_preview,
    ),
    BW_DARK(
        id = "bw_dark",
        label = "B&W Dark",
        aliasClassName = "com.example.neotune.MainActivityBwDark",
        previewRes = R.drawable.ic_icon_bw_dark_preview,
    ),
    BW_LIGHT(
        id = "bw_light",
        label = "B&W Light",
        aliasClassName = "com.example.neotune.MainActivityBwLight",
        previewRes = R.drawable.ic_icon_bw_light_preview,
    ),
}

object AppIconManager {
    fun getActiveIcon(context: Context): AppIcon {
        val pm = context.packageManager
        val pkg = context.packageName
        for (icon in AppIcon.entries) {
            val state = pm.getComponentEnabledSetting(ComponentName(pkg, icon.aliasClassName))
            if (state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                return icon
            }
        }
        return AppIcon.NEON_AMOLED
    }

    /**
     * Switches the launcher icon by enabling [target] first, then disabling all
     * other aliases so the app never temporarily lacks a launcher entry.
     */
    fun setIcon(context: Context, target: AppIcon) {
        val pm = context.packageManager
        val pkg = context.packageName
        val targetComponent = ComponentName(pkg, target.aliasClassName)
        pm.setComponentEnabledSetting(
            targetComponent,
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP,
        )
        for (icon in AppIcon.entries) {
            if (icon == target) continue
            pm.setComponentEnabledSetting(
                ComponentName(pkg, icon.aliasClassName),
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
        }
    }
}
