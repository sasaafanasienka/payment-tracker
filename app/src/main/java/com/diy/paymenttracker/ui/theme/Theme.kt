package com.diy.paymenttracker.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LedgerColorScheme = lightColorScheme(
    primary = LedgerColors.Primary,
    onPrimary = LedgerColors.OnPrimary,
    primaryContainer = LedgerColors.PrimarySoft,
    onPrimaryContainer = LedgerColors.Primary,
    secondary = LedgerColors.Teal,
    onSecondary = LedgerColors.OnPrimary,
    tertiary = LedgerColors.Gold,
    onTertiary = LedgerColors.InkPrimary,
    background = LedgerColors.Canvas,
    onBackground = LedgerColors.InkPrimary,
    surface = LedgerColors.Raised,
    onSurface = LedgerColors.InkPrimary,
    surfaceVariant = LedgerColors.Canvas,
    onSurfaceVariant = LedgerColors.InkSecondary,
    outline = LedgerColors.Hairline,
    outlineVariant = LedgerColors.Hairline,
    error = LedgerColors.Coral,
    onError = LedgerColors.OnPrimary,
    errorContainer = LedgerColors.CoralSoft,
    onErrorContainer = LedgerColors.Coral,
    scrim = LedgerColors.InkPrimary,
)

@Composable
fun LedgerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LedgerColorScheme,
        typography = LedgerTypography,
        shapes = LedgerMaterialShapes,
        content = content,
    )
}
