package com.cashflow.app.core.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.cashflow.app.R
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * Anek Latin (Ek Type, SIL OFL 1.1). Cut from the variable font into fixed instances
 * (see design/fonts/README.md) because variable-axis settings on resource fonts are not
 * applied reliably on all devices. It carries its own ₹, so amounts render the same everywhere.
 */
val BrandFont: FontFamily = FontFamily(
    Font(R.font.anek_regular, FontWeight.Normal),
    Font(R.font.anek_medium, FontWeight.Medium),
    Font(R.font.anek_semibold, FontWeight.SemiBold),
    Font(R.font.anek_bold, FontWeight.Bold),
)

/** Large amounts: width 112, so the balance reads as a wide, steady figure. */
val NumeralFont: FontFamily = FontFamily(
    Font(R.font.anek_wide_semibold, FontWeight.SemiBold),
    Font(R.font.anek_wide_bold, FontWeight.Bold),
)

/** Tabular figures so amounts in lists line up digit for digit. */
const val TabularFigures = "tnum"

private fun style(size: Int, line: Int, weight: FontWeight, tracking: Double = 0.0) = TextStyle(
    fontFamily = BrandFont,
    fontSize = size.sp,
    lineHeight = line.sp,
    fontWeight = weight,
    letterSpacing = tracking.em,
)

/**
 * Scale: 56 balance / 28 screen title / 20 section / 16 body / 14 secondary / 12 caption.
 */
val CashflowTypography = Typography(
    displayLarge = style(56, 60, FontWeight.SemiBold, -0.02),
    displayMedium = style(40, 44, FontWeight.SemiBold, -0.02),
    displaySmall = style(32, 36, FontWeight.SemiBold, -0.015),
    headlineLarge = style(28, 34, FontWeight.SemiBold, -0.01),
    headlineMedium = style(24, 30, FontWeight.SemiBold, -0.01),
    headlineSmall = style(20, 26, FontWeight.SemiBold),
    titleLarge = style(20, 26, FontWeight.SemiBold),
    titleMedium = style(16, 22, FontWeight.SemiBold),
    titleSmall = style(14, 20, FontWeight.SemiBold),
    bodyLarge = style(16, 23, FontWeight.Normal),
    bodyMedium = style(14, 20, FontWeight.Normal),
    bodySmall = style(12, 16, FontWeight.Normal),
    labelLarge = style(16, 20, FontWeight.SemiBold),
    labelMedium = style(14, 18, FontWeight.Medium),
    labelSmall = style(12, 16, FontWeight.Medium),
)
