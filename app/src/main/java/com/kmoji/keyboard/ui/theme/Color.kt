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
    val statusErrorBg: Color,
    val cardApricot: Color,
    val cardSage: Color,
    val cardSand: Color,
    val heroTaupe: Color,
    val caramelAccent: Color
)

val LightKmojiExtendedColors = KmojiExtendedColors(
    imeBackground = Color(0xFFEFE9DF),
    imeToolbarSurface = Color(0xFFEFE9DF),
    imeToolbarDivider = Color(0xFFDFD6C8),
    imeKeyNormal = Color(0xFFFFFFFF),
    imeKeyNormalPressed = Color(0xFFE5DCCE),
    imeKeyFunctional = Color(0xFFE2D9CC),
    imeKeyFunctionalPressed = Color(0xFFD3C7B6),
    imeKeyAction = Color(0xFF3D241C),
    imeKeyActionPressed = Color(0xFF2B1812),
    imeKeyActionOn = Color(0xFFFAF7F2),
    imeTextPrimary = Color(0xFF3D241C),
    imeTextSecondary = Color(0xFF6A5B51),
    imePopupBackground = Color(0xFFFFFFFF),
    imeAccent = Color(0xFF3D241C),
    imeAccentContainer = Color(0xFFFCE8CF),
    appBackground = Color(0xFFFAF7F2),
    appSurface = Color(0xFFFFFFFF),
    appSurfaceVariant = Color(0xFFF3EDE4),
    appOutline = Color(0xFFE6DDD0),
    appTextPrimary = Color(0xFF3D241C),
    appTextSecondary = Color(0xFF6F5F55),
    statusSuccess = Color(0xFF3B5E2B),
    statusSuccessBg = Color(0xFFE6F0D8),
    statusWarning = Color(0xFF8C4B12),
    statusWarningBg = Color(0xFFFDEBD0),
    statusError = Color(0xFF9E3828),
    statusErrorBg = Color(0xFFF8E1DC),
    cardApricot = Color(0xFFF8CA88),
    cardSage = Color(0xFFB8D293),
    cardSand = Color(0xFFEFE6D8),
    heroTaupe = Color(0xFF6C5D53),
    caramelAccent = Color(0xFF9A511D)
)

val DarkKmojiExtendedColors = KmojiExtendedColors(
    imeBackground = Color(0xFF161311),
    imeToolbarSurface = Color(0xFF161311),
    imeToolbarDivider = Color(0xFF2E2723),
    imeKeyNormal = Color(0xFF2B2521),
    imeKeyNormalPressed = Color(0xFF3E3630),
    imeKeyFunctional = Color(0xFF241F1C),
    imeKeyFunctionalPressed = Color(0xFF352E29),
    imeKeyAction = Color(0xFFF5BC70),
    imeKeyActionPressed = Color(0xFFE5A44E),
    imeKeyActionOn = Color(0xFF2A1811),
    imeTextPrimary = Color(0xFFF6EFE6),
    imeTextSecondary = Color(0xFFB9ACA0),
    imePopupBackground = Color(0xFF2F2824),
    imeAccent = Color(0xFFF5BC70),
    imeAccentContainer = Color(0xFF3B2C1B),
    appBackground = Color(0xFF141110),
    appSurface = Color(0xFF1F1A18),
    appSurfaceVariant = Color(0xFF2A2320),
    appOutline = Color(0xFF3A312C),
    appTextPrimary = Color(0xFFF6EFE6),
    appTextSecondary = Color(0xFFBEB1A4),
    statusSuccess = Color(0xFFB5D18E),
    statusSuccessBg = Color(0xFF212C1A),
    statusWarning = Color(0xFFF7C983),
    statusWarningBg = Color(0xFF332515),
    statusError = Color(0xFFF29C89),
    statusErrorBg = Color(0xFF381E1A),
    cardApricot = Color(0xFF362819),
    cardSage = Color(0xFF212C1B),
    cardSand = Color(0xFF2B241F),
    heroTaupe = Color(0xFF2D2623),
    caramelAccent = Color(0xFFF5BC70)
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
