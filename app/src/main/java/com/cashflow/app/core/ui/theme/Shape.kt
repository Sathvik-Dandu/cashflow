package com.cashflow.app.core.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/** Radius follows hierarchy: hero 28 > group 20 > input 14 > pill. */
object Radius {
    val Hero = RoundedCornerShape(28.dp)
    val Group = RoundedCornerShape(20.dp)
    val Input = RoundedCornerShape(14.dp)
    val Pill = RoundedCornerShape(percent = 50)
}

val CashflowShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = Radius.Input,
    medium = Radius.Group,
    large = Radius.Hero,
    extraLarge = RoundedCornerShape(32.dp),
)

/** 8dp grid. */
object Space {
    val xxs = 4.dp
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val gutter = 20.dp
    val lg = 24.dp
    val xl = 32.dp
    val xxl = 48.dp
}
