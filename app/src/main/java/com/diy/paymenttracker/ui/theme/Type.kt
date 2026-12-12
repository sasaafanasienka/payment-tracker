package com.diy.paymenttracker.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.diy.paymenttracker.R

/**
 * Poppins is the design-system typeface (OFL, shipped in `res/font`). It covers Latin and the
 * digits of every amount; Cyrillic glyphs fall back to the platform grotesk exactly as the
 * approved mockup's CSS falls back to the system font.
 */
val Poppins = FontFamily(
    Font(R.font.poppins_regular, FontWeight.Normal),
    Font(R.font.poppins_medium, FontWeight.Medium),
    Font(R.font.poppins_semibold, FontWeight.SemiBold),
)

/** The six typography roles DESIGN.md names, in the sizes the approved mockups use. */
object LedgerText {
    val Display = TextStyle(
        fontFamily = Poppins,
        fontSize = 32.sp,
        lineHeight = 40.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.5).sp,
    )
    val Title = TextStyle(
        fontFamily = Poppins,
        fontSize = 22.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp,
    )
    val Header = TextStyle(
        fontFamily = Poppins,
        fontSize = 19.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp,
    )
    val Heading = TextStyle(
        fontFamily = Poppins,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.1).sp,
    )
    val Body = TextStyle(
        fontFamily = Poppins,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
    )
    val Meta = TextStyle(
        fontFamily = Poppins,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Normal,
    )
    val Amount = TextStyle(
        fontFamily = Poppins,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp,
        fontFeatureSettings = "tnum",
    )
}

internal val LedgerTypography = Typography(
    displaySmall = LedgerText.Display,
    headlineMedium = LedgerText.Title,
    titleLarge = LedgerText.Header,
    titleMedium = LedgerText.Heading,
    bodyLarge = LedgerText.Body,
    bodyMedium = LedgerText.Body,
    labelMedium = LedgerText.Meta,
    labelSmall = LedgerText.Meta,
)
