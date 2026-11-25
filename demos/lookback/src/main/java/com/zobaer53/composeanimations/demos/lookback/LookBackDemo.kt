package com.zobaer53.composeanimations.demos.lookback

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Nori, a kid in a cat-ear beanie, turns to look back at you however you tilt the phone (or drag
 * on the stage). Brings its own theme, so it looks the same whatever app hosts it.
 */
@Composable
fun LookBackDemo() {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Ink,
            onPrimary = Color.White,
            secondary = Color(0xFFE56A93),
            background = Color.White,
            onBackground = Ink,
            surface = Color.White,
            onSurface = Ink,
        ),
    ) {
        LookBackScreen()
    }
}
