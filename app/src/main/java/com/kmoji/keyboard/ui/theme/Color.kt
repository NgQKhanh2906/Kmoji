package com.kmoji.keyboard.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

@Immutable
data class StickerBorderColorOption(
    val name: String,
    val hex: String,
    val color: Color
)

@Immutable
data class KmojiExtendedColors(
    val imeBackground: Color,
    val imeToolbarSurface: Color,
    val imeToolbarDivider: Color,
    val imeKeyNormal: Color,
    val imeKeyNormalPressed: Color,
    val imeKeyFunctional: Color,
    val imeKeyFunctionalPressed: Color,
    val imeKeyAction: Color,
    val imeKeyActionPressed: Color,
    val imeKeyActionOn: Color,
    val imeTextPrimary: Color,
    val imeTextSecondary: Color,
    val imePopupBackground: Color,
    val imeAccent: Color,
    val imeAccentContainer: Color,
    val appBackground: Color,
    val appSurface: Color,
    val appSurfaceVariant: Color,
    val appOutline: Color,
    val appTextPrimary: Color,
    val appTextSecondary: Color,
    val statusSuccess: Color,
    val statusSuccessBg: Color,
    val statusWarning: Color,
    val statusWarningBg: Color,
    val statusError: Color,
    val statusErrorBg: Color
)

val LightKmojiExtendedColors = KmojiExtendedColors(
    imeBackground = Color(0xFFEAEEF4),
    imeToolbarSurface = Color(0xFFEAEEF4),
    imeToolbarDivider = Color(0xFFD7DEE8),
    imeKeyNormal = Color(0xFFFFFFFF),
    imeKeyNormalPressed = Color(0xFFDCE3EE),
    imeKeyFunctional = Color(0xFFD3DBE6),
    imeKeyFunctionalPressed = Color(0xFFBEC8D6),
    imeKeyAction = Color(0xFF1A73E8),
    imeKeyActionPressed = Color(0xFF1558B0),
    imeKeyActionOn = Color(0xFFFFFFFF),
    imeTextPrimary = Color(0xFF1B1F26),
    imeTextSecondary = Color(0xFF5F6978),
    imePopupBackground = Color(0xFFFFFFFF),
    imeAccent = Color(0xFF1A73E8),
    imeAccentContainer = Color(0xFFD2E3FC),
    appBackground = Color(0xFFF6F8FB),
    appSurface = Color(0xFFFFFFFF),
    appSurfaceVariant = Color(0xFFEDF1F7),
    appOutline = Color(0xFFD4DCE7),
    appTextPrimary = Color(0xFF171B22),
    appTextSecondary = Color(0xFF5C6675),
    statusSuccess = Color(0xFF188038),
    statusSuccessBg = Color(0xFFE6F4EA),
    statusWarning = Color(0xFFB06000),
    statusWarningBg = Color(0xFFFEF7E0),
    statusError = Color(0xFFC5221F),
    statusErrorBg = Color(0xFFFCE8E6)
)

val DarkKmojiExtendedColors = KmojiExtendedColors(
    imeBackground = Color(0xFF121417),
    imeToolbarSurface = Color(0xFF121417),
    imeToolbarDivider = Color(0xFF242830),
    imeKeyNormal = Color(0xFF2A2E35),
    imeKeyNormalPressed = Color(0xFF404650),
    imeKeyFunctional = Color(0xFF1F2329),
    imeKeyFunctionalPressed = Color(0xFF343A43),
    imeKeyAction = Color(0xFF669DF6),
    imeKeyActionPressed = Color(0xFF8AB4F8),
    imeKeyActionOn = Color(0xFF0C213D),
    imeTextPrimary = Color(0xFFF1F3F6),
    imeTextSecondary = Color(0xFF9CA4B0),
    imePopupBackground = Color(0xFF383D47),
    imeAccent = Color(0xFF8AB4F8),
    imeAccentContainer = Color(0xFF1E3A5F),
    appBackground = Color(0xFF0F1115),
    appSurface = Color(0xFF181B21),
    appSurfaceVariant = Color(0xFF232831),
    appOutline = Color(0xFF2F3642),
    appTextPrimary = Color(0xFFEEF1F6),
    appTextSecondary = Color(0xFF9AA3B2),
    statusSuccess = Color(0xFF81C995),
    statusSuccessBg = Color(0xFF153220),
    statusWarning = Color(0xFFFDD663),
    statusWarningBg = Color(0xFF332914),
    statusError = Color(0xFFF28B82),
    statusErrorBg = Color(0xFF3A1B19)
)

val KmojiLightColorScheme = lightColorScheme(
    primary = LightKmojiExtendedColors.imeAccent,
    onPrimary = LightKmojiExtendedColors.imeKeyActionOn,
    primaryContainer = LightKmojiExtendedColors.imeAccentContainer,
    onPrimaryContainer = LightKmojiExtendedColors.appTextPrimary,
    secondary = LightKmojiExtendedColors.appTextSecondary,
    onSecondary = LightKmojiExtendedColors.appSurface,
    secondaryContainer = LightKmojiExtendedColors.appSurfaceVariant,
    onSecondaryContainer = LightKmojiExtendedColors.appTextPrimary,
    tertiary = LightKmojiExtendedColors.statusSuccess,
    onTertiary = LightKmojiExtendedColors.appSurface,
    tertiaryContainer = LightKmojiExtendedColors.statusSuccessBg,
    onTertiaryContainer = LightKmojiExtendedColors.statusSuccess,
    background = LightKmojiExtendedColors.appBackground,
    onBackground = LightKmojiExtendedColors.appTextPrimary,
    surface = LightKmojiExtendedColors.appSurface,
    onSurface = LightKmojiExtendedColors.appTextPrimary,
    surfaceVariant = LightKmojiExtendedColors.appSurfaceVariant,
    onSurfaceVariant = LightKmojiExtendedColors.appTextSecondary,
    outline = LightKmojiExtendedColors.appOutline,
    outlineVariant = LightKmojiExtendedColors.imeToolbarDivider,
    error = LightKmojiExtendedColors.statusError,
    onError = LightKmojiExtendedColors.appSurface,
    errorContainer = LightKmojiExtendedColors.statusErrorBg,
    onErrorContainer = LightKmojiExtendedColors.statusError
)

val KmojiDarkColorScheme = darkColorScheme(
    primary = DarkKmojiExtendedColors.imeAccent,
    onPrimary = DarkKmojiExtendedColors.imeKeyActionOn,
    primaryContainer = DarkKmojiExtendedColors.imeAccentContainer,
    onPrimaryContainer = DarkKmojiExtendedColors.appTextPrimary,
    secondary = DarkKmojiExtendedColors.appTextSecondary,
    onSecondary = DarkKmojiExtendedColors.appBackground,
    secondaryContainer = DarkKmojiExtendedColors.appSurfaceVariant,
    onSecondaryContainer = DarkKmojiExtendedColors.appTextPrimary,
    tertiary = DarkKmojiExtendedColors.statusSuccess,
    onTertiary = DarkKmojiExtendedColors.statusSuccessBg,
    tertiaryContainer = DarkKmojiExtendedColors.statusSuccessBg,
    onTertiaryContainer = DarkKmojiExtendedColors.statusSuccess,
    background = DarkKmojiExtendedColors.appBackground,
    onBackground = DarkKmojiExtendedColors.appTextPrimary,
    surface = DarkKmojiExtendedColors.appSurface,
    onSurface = DarkKmojiExtendedColors.appTextPrimary,
    surfaceVariant = DarkKmojiExtendedColors.appSurfaceVariant,
    onSurfaceVariant = DarkKmojiExtendedColors.appTextSecondary,
    outline = DarkKmojiExtendedColors.appOutline,
    outlineVariant = DarkKmojiExtendedColors.imeToolbarDivider,
    error = DarkKmojiExtendedColors.statusError,
    onError = DarkKmojiExtendedColors.statusErrorBg,
    errorContainer = DarkKmojiExtendedColors.statusErrorBg,
    onErrorContainer = DarkKmojiExtendedColors.statusError
)

val KmojiStickerBorderColors: List<StickerBorderColorOption> = listOf(
    StickerBorderColorOption(
        name = "Trắng",
        hex = "#FFFFFF",
        color = Color(0xFFFFFFFF)
    ),
    StickerBorderColorOption(
        name = "Đen",
        hex = "#111317",
        color = Color(0xFF111317)
    ),
    StickerBorderColorOption(
        name = "Vàng chanh",
        hex = "#FFD43B",
        color = Color(0xFFFFD43B)
    ),
    StickerBorderColorOption(
        name = "Hồng phấn",
        hex = "#FF7597",
        color = Color(0xFFFF7597)
    ),
    StickerBorderColorOption(
        name = "Xanh dương",
        hex = "#3B82F6",
        color = Color(0xFF3B82F6)
    ),
    StickerBorderColorOption(
        name = "Xanh lá",
        hex = "#22C55E",
        color = Color(0xFF22C55E)
    ),
    StickerBorderColorOption(
        name = "Cam",
        hex = "#F97316",
        color = Color(0xFFF97316)
    ),
    StickerBorderColorOption(
        name = "Tím",
        hex = "#A855F7",
        color = Color(0xFFA855F7)
    )
)
