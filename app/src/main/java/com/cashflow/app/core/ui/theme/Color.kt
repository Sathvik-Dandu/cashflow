package com.cashflow.app.core.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** Raw palette. Screens use [CashflowColors] / MaterialTheme, never these directly. */
object Palette {
    val Khata = Color(0xFF8F1D2C)
    val KhataDeep = Color(0xFF6E1421)
    val KhataTint = Color(0xFFF8E3E5)
    val Haldi = Color(0xFFE8A33D)
    val HaldiTint = Color(0xFFFCEFD8)
    val HaldiText = Color(0xFF7F5300)
    val Ink = Color(0xFF1F1A1B)
    val InkSoft = Color(0xFF615A5C)
    val InkFaint = Color(0xFF9A9395)
    val Paper = Color(0xFFFFFFFF)
    val Slate = Color(0xFFF3F3F5)
    val SlateLine = Color(0xFFE4E3E6)
    val Leaf = Color(0xFF1E7A4C)
    val LeafTint = Color(0xFFDDF1E5)
    val Alarm = Color(0xFFC62828)

    // Dark counterparts
    val NightBg = Color(0xFF151214)
    val NightSurface = Color(0xFF221E20)
    val NightLine = Color(0xFF353033)
    val NightInk = Color(0xFFF2EDEE)
    val NightInkSoft = Color(0xFFB3ABAE)
    val KhataNight = Color(0xFFE6838F)
    val LeafNight = Color(0xFF6FCB98)
}

/** Meaning-based colours that Material's scheme has no slot for. */
@Immutable
data class CashflowColors(
    val brand: Color,
    val onBrand: Color,
    val thread: Color,
    val income: Color,
    val incomeTint: Color,
    val expense: Color,
    val pending: Color,
    val pendingTint: Color,
    val textSecondary: Color,
    val textFaint: Color,
    val group: Color,
    val line: Color,
    val isDark: Boolean,
    /** Stops for the balance card and other hero surfaces; text on it uses [onGradient]. */
    val gradient: List<Color> = listOf(Palette.KhataDeep, Palette.Khata),
    val onGradient: Color = Palette.Paper,
    /** Snackbar and other inverted surfaces. */
    val inverse: Color = Palette.Ink,
    val onInverse: Color = Palette.Paper,
)

fun cashflowColors(dark: Boolean, theme: AppGradient): CashflowColors = if (dark) {
    DarkCashflowColors.copy(
        brand = theme.accentDark, onBrand = Palette.NightBg, gradient = theme.dark,
        inverse = Color(0xFFEDE8E9), onInverse = Palette.NightBg,
    )
} else {
    LightCashflowColors.copy(brand = theme.accentLight, onBrand = Palette.Paper, gradient = theme.light)
}

val LightCashflowColors = CashflowColors(
    brand = Palette.Khata,
    onBrand = Palette.Paper,
    thread = Palette.Haldi,
    income = Palette.Leaf,
    incomeTint = Palette.LeafTint,
    expense = Palette.Ink,
    pending = Palette.HaldiText,
    pendingTint = Palette.HaldiTint,
    textSecondary = Palette.InkSoft,
    textFaint = Palette.InkFaint,
    group = Palette.Slate,
    line = Palette.SlateLine,
    isDark = false,
)

val DarkCashflowColors = CashflowColors(
    brand = Palette.KhataNight,
    onBrand = Palette.NightBg,
    thread = Palette.Haldi,
    income = Palette.LeafNight,
    incomeTint = Color(0xFF1C3327),
    expense = Palette.NightInk,
    pending = Palette.Haldi,
    pendingTint = Color(0xFF3A2C14),
    textSecondary = Palette.NightInkSoft,
    textFaint = Color(0xFF7D7578),
    group = Palette.NightSurface,
    line = Palette.NightLine,
    isDark = true,
)
