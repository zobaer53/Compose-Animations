package com.zobaer53.composeanimations.demos.lookback

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.zobaer53.composeanimations.characters.nori.NoriPalette

/**
 * One choice in the picker: Nori's outfit plus the screen colours that go with it. All washes are
 * pale, because the host activity forces dark system-bar icons.
 *
 * @param label the picker's content description; the record script looks these up, so keep them
 *   short fixed words.
 * @param wash the top of the background gradient.
 * @param glow the soft blobs and the halo behind Nori.
 */
@Immutable
internal data class LookStyle(
    val label: String,
    val palette: NoriPalette,
    val wash: Color,
    val glow: Color,
) {
    companion object {
        val Rose = LookStyle("Rose", NoriPalette.Rose, wash = Color(0xFFFFF1F5), glow = Color(0xFFFFC2D6))
        val Lilac = LookStyle("Lilac", NoriPalette.Lilac, wash = Color(0xFFF4F0FF), glow = Color(0xFFD3C4FF))
        val Mint = LookStyle("Mint", NoriPalette.Mint, wash = Color(0xFFF0FBEF), glow = Color(0xFFBFEBB3))
        val Honey = LookStyle("Honey", NoriPalette.Honey, wash = Color(0xFFFFF9E3), glow = Color(0xFFFFE590))

        val All: List<LookStyle> = listOf(Rose, Lilac, Mint, Honey)
    }
}
