package com.cashflow.app.core.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cashflow.app.core.ui.theme.Palette

/**
 * The Cashflow mark (open coin + haldi dot), drawn tightly cropped to the ring so it can sit
 * inline with text. Same proportions as the launcher icon: ring r=18 stroke 7, dot r=4.5 at +23.
 */
@Composable
fun LogoMark(size: Dp = 40.dp, ring: Color = Palette.Khata, dot: Color = Palette.Haldi, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        // Crop box in icon units: x 29.5..78.5, y 32.5..75.5  (≈ 49 x 43); fit by width.
        val u = this.size.width / 49f
        val ox = -29.5f * u
        val oy = (this.size.height - 43f * u) / 2f - 32.5f * u
        val r = 18f * u
        val c = Offset(51f * u + ox, 54f * u + oy)
        drawArc(ring, 35f, 290f, false, Offset(c.x - r, c.y - r), Size(r * 2, r * 2), style = Stroke(7f * u, cap = StrokeCap.Round))
        drawCircle(dot, 4.5f * u, Offset(74f * u + ox, 54f * u + oy))
    }
}
