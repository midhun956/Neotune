package com.example.neotune.ui.theme

import androidx.compose.ui.graphics.Color

// Default expressive violet tones (fallback when dynamic wallpaper color is disabled or < API 31)
val Purple80 = Color(0xFFD0BCFF)
val PurpleGrey80 = Color(0xFFCCC2DC)
val Pink80 = Color(0xFFEFB8C8)

val Purple40 = Color(0xFF6650A4)
val PurpleGrey40 = Color(0xFF625B71)
val Pink40 = Color(0xFF7D5260)

// Strictly monochrome Liquid Glass surface anchors (zero accent hue)
val GlassWhite = Color(0xFFF6F6F7)
val GlassOffWhite = Color(0xFFE9E9EC)
val GlassSilver = Color(0xFFB5B5BC)
val GlassGraphite = Color(0xFF26262A)
val GlassCharcoal = Color(0xFF18181B)
val GlassObsidian = Color(0xFF0E0E10)
val GlassInk = Color(0xFF111113)
val GlassSlate = Color(0xFF5C5C64)

// Curated Material You tonal palette descriptors for visual swatches and schemes
enum class MaterialYouPalette(
    val id: String,
    val label: String,
    val subtitle: String,
    val swatchPrimary: Color,
    val swatchSecondary: Color,
    val swatchTertiary: Color,
) {
    DYNAMIC(
        id = "dynamic",
        label = "Wallpaper",
        subtitle = "Adapts to your system colors",
        swatchPrimary = Color(0xFF6750A4),
        swatchSecondary = Color(0xFF625B71),
        swatchTertiary = Color(0xFF7D5260),
    ),
    VIOLET(
        id = "violet",
        label = "Iris",
        subtitle = "Balanced lavender tones",
        swatchPrimary = Color(0xFF7C63D6),
        swatchSecondary = Color(0xFF9C89C9),
        swatchTertiary = Color(0xFFDF9BB6),
    ),
    OCEAN(
        id = "ocean",
        label = "Tide",
        subtitle = "Cool coastal blues",
        swatchPrimary = Color(0xFF2E79C2),
        swatchSecondary = Color(0xFF5A95B8),
        swatchTertiary = Color(0xFF5EB5AC),
    ),
    FOREST(
        id = "forest",
        label = "Moss",
        subtitle = "Calm botanical greens",
        swatchPrimary = Color(0xFF3E8E68),
        swatchSecondary = Color(0xFF6D9E85),
        swatchTertiary = Color(0xFFB5B46C),
    ),
    ROSE(
        id = "rose",
        label = "Clay",
        subtitle = "Warm terracotta & rose",
        swatchPrimary = Color(0xFFC25D76),
        swatchSecondary = Color(0xFFC98B96),
        swatchTertiary = Color(0xFFE0A47A),
    ),
    AMBER(
        id = "amber",
        label = "Ochre",
        subtitle = "Sunlit gold & sand",
        swatchPrimary = Color(0xFFC0862B),
        swatchSecondary = Color(0xFFC7A46B),
        swatchTertiary = Color(0xFF9EB06C),
    ),
    ;

    companion object {
        fun fromId(id: String?): MaterialYouPalette =
            entries.firstOrNull { it.id == id } ?: DYNAMIC
    }
}