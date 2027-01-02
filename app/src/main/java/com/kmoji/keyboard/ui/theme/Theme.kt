package com.kmoji.keyboard.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

val LocalKmojiColors = staticCompositionLocalOf { LightKmojiExtendedColors }

@Composable
fun KmojiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) KmojiDarkColorScheme else KmojiLightColorScheme
    val extendedColors = if (darkTheme) DarkKmojiExtendedColors else LightKmojiExtendedColors

    CompositionLocalProvider(LocalKmojiColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = KmojiTypography,
            content = content
        )
    }
}

object KmojiTheme {
    val colors: KmojiExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalKmojiColors.current
}
