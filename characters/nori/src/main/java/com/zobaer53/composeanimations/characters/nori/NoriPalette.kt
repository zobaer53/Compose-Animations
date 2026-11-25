package com.zobaer53.composeanimations.characters.nori

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp as lerpColor

/** The recolourable parts of Nori's outfit. Hair and skin stay fixed. */
@Immutable
data class NoriPalette(
    /** Beanie dome, cat ears, hoodie. */
    val main: Color,
    /** Beanie cuff, hood, collar flaps. */
    val shade: Color,
    /** Inner ears, drawstrings. */
    val light: Color,
    /** Star pin, drawstring tips. */
    val accent: Color,
) {
    companion object {
        val Rose = NoriPalette(
            main = Color(0xFFFF8FB3), shade = Color(0xFFE56A93), light = Color(0xFFFFD6E3), accent = Color(0xFFFFD45C),
        )
        val Lilac = NoriPalette(
            main = Color(0xFFB69CFF), shade = Color(0xFF8F74E6), light = Color(0xFFE6DCFF), accent = Color(0xFFFFD45C),
        )
        val Mint = NoriPalette(
            main = Color(0xFF8EDB7C), shade = Color(0xFF63B955), light = Color(0xFFDDF6D2), accent = Color(0xFFFF8FB3),
        )
        val Honey = NoriPalette(
            main = Color(0xFFFFD84A), shade = Color(0xFFE9B21E), light = Color(0xFFFFF3BF), accent = Color(0xFFFF8FB3),
        )

        /** Every preset, in picker order. */
        val All: List<NoriPalette> = listOf(Rose, Lilac, Mint, Honey)
    }
}

fun lerp(start: NoriPalette, stop: NoriPalette, fraction: Float) = NoriPalette(
    main = lerpColor(start.main, stop.main, fraction),
    shade = lerpColor(start.shade, stop.shade, fraction),
    light = lerpColor(start.light, stop.light, fraction),
    accent = lerpColor(start.accent, stop.accent, fraction),
)
