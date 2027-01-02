package com.kmoji.keyboard.ui.theme

import androidx.annotation.FontRes
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.kmoji.keyboard.R

object KmojiStudioFonts {
    val BeVietnamProBold = FontFamily(
        Font(resId = R.font.be_vietnam_pro_bold, weight = FontWeight.Bold)
    )

    val Baloo2ExtraBold = FontFamily(
        Font(resId = R.font.baloo2_extrabold, weight = FontWeight.ExtraBold)
    )

    val BangersRegular = FontFamily(
        Font(resId = R.font.bangers_regular, weight = FontWeight.Normal)
    )

    val JetBrainsMonoBold = FontFamily(
        Font(resId = R.font.jetbrains_mono_bold, weight = FontWeight.Bold)
    )

    val options: List<KmojiStudioFontOption>
        get() = KmojiStudioFontOption.entries
}

val KmojiTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = KmojiStudioFonts.Baloo2ExtraBold,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 24.sp,
        lineHeight = 32.sp
    ),
    titleLarge = TextStyle(
        fontFamily = KmojiStudioFonts.Baloo2ExtraBold,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = KmojiStudioFonts.BeVietnamProBold,
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontFamily = KmojiStudioFonts.BeVietnamProBold,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 16.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

object KmojiImeTextStyles {
    val KeyPrimary = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 22.sp,
        lineHeight = 24.sp
    )

    val KeyPrimaryUppercase = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 20.sp,
        lineHeight = 24.sp
    )

    val KeyNumeric = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 19.sp,
        lineHeight = 22.sp
    )

    val KeyHint = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 12.sp
    )

    val KeyFunctional = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 16.sp
    )

    val SpacebarLabel = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 14.sp
    )

    val KeyPreviewPopup = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 32.sp,
        lineHeight = 36.sp
    )

    val ToolbarSuggestion = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 16.sp
    )
}

enum class KmojiStudioFontOption(
    val id: String,
    val displayLabel: String,
    @FontRes val fontResId: Int,
    val fontFamily: FontFamily
) {
    BE_VIETNAM_PRO(
        id = "be_vietnam_pro_bold",
        displayLabel = "Be Vietnam Pro",
        fontResId = R.font.be_vietnam_pro_bold,
        fontFamily = KmojiStudioFonts.BeVietnamProBold
    ),
    BALOO_2(
        id = "baloo2_extrabold",
        displayLabel = "Baloo 2",
        fontResId = R.font.baloo2_extrabold,
        fontFamily = KmojiStudioFonts.Baloo2ExtraBold
    ),
    BANGERS(
        id = "bangers_regular",
        displayLabel = "Bangers",
        fontResId = R.font.bangers_regular,
        fontFamily = KmojiStudioFonts.BangersRegular
    ),
    JETBRAINS_MONO(
        id = "jetbrains_mono_bold",
        displayLabel = "JetBrains Mono",
        fontResId = R.font.jetbrains_mono_bold,
        fontFamily = KmojiStudioFonts.JetBrainsMonoBold
    )
}
