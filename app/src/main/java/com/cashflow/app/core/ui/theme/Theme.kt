package com.cashflow.app.core.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf

private val LightScheme = lightColorScheme(
    primary = Palette.Khata,
    onPrimary = Palette.Paper,
    primaryContainer = Palette.KhataTint,
    onPrimaryContainer = Palette.KhataDeep,
    secondary = Palette.HaldiText,
    onSecondary = Palette.Paper,
    secondaryContainer = Palette.HaldiTint,
    onSecondaryContainer = Palette.HaldiText,
    tertiary = Palette.Leaf,
    background = Palette.Paper,
    onBackground = Palette.Ink,
    surface = Palette.Paper,
    onSurface = Palette.Ink,
    surfaceVariant = Palette.Slate,
    onSurfaceVariant = Palette.InkSoft,
    surfaceContainerLowest = Palette.Paper,
    surfaceContainerLow = Palette.Slate,
    surfaceContainer = Palette.Slate,
    surfaceContainerHigh = Palette.Paper,
    surfaceContainerHighest = Palette.Slate,
    outline = Palette.SlateLine,
    outlineVariant = Palette.SlateLine,
    error = Palette.Alarm,
    onError = Palette.Paper,
)

private val DarkScheme = darkColorScheme(
    primary = Palette.KhataNight,
    onPrimary = Palette.NightBg,
    primaryContainer = Palette.KhataDeep,
    onPrimaryContainer = Palette.NightInk,
    secondary = Palette.Haldi,
    onSecondary = Palette.NightBg,
    tertiary = Palette.LeafNight,
    background = Palette.NightBg,
    onBackground = Palette.NightInk,
    surface = Palette.NightBg,
    onSurface = Palette.NightInk,
    surfaceVariant = Palette.NightSurface,
    onSurfaceVariant = Palette.NightInkSoft,
    surfaceContainerLow = Palette.NightSurface,
    surfaceContainer = Palette.NightSurface,
    surfaceContainerHigh = Palette.NightSurface,
    surfaceContainerHighest = Palette.NightLine,
    outline = Palette.NightLine,
    outlineVariant = Palette.NightLine,
    error = Palette.KhataNight,
)

private val LocalCashflowColors = staticCompositionLocalOf { LightCashflowColors }

/** Light or dark, tinted by the chosen [theme]; Midnight unless the user picks another. */
@Composable
fun CashflowTheme(dark: Boolean = false, theme: AppGradient = AppGradient.MIDNIGHT, content: @Composable () -> Unit) {
    val colors = remember(dark, theme) { cashflowColors(dark, theme) }
    val scheme = remember(dark, theme) {
        if (dark) DarkScheme.copy(primary = colors.brand, onPrimary = colors.onBrand)
        else LightScheme.copy(primary = colors.brand, onPrimary = colors.onBrand, primaryContainer = colors.group, onPrimaryContainer = colors.brand)
    }
    CompositionLocalProvider(LocalCashflowColors provides colors) {
        MaterialTheme(
            colorScheme = scheme,
            typography = CashflowTypography,
            shapes = CashflowShapes,
            content = content,
        )
    }
}

object Cashflow {
    val colors: CashflowColors
        @Composable @ReadOnlyComposable get() = LocalCashflowColors.current
}
