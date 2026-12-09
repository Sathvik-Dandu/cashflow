package com.cashflow.app.core.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cashflow.app.core.money.AmountKeys
import com.cashflow.app.core.ui.theme.Cashflow
import com.cashflow.app.core.ui.theme.NumeralFont
import com.cashflow.app.core.ui.theme.Space

/**
 * Number pad for amounts. Digits sit on the page without tiles; the bottom-left "+/." key slides
 * a curved panel in from the right edge holding + − × ÷ and the decimal point. The panel stays
 * open while you type, and the "+/." key closes it again. Backspace: tap to delete, hold to clear.
 */
@Composable
fun CalcKeypad(
    onKey: (Char) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var operators by rememberSaveable { mutableStateOf(false) }
    val rows = listOf(
        listOf('1', '2', '3'),
        listOf('4', '5', '6'),
        listOf('7', '8', '9'),
    )
    Row(modifier.fillMaxWidth().height(KEY_HEIGHT * 4), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            rows.forEach { row ->
                Row { row.forEach { k -> DigitKey(k.toString(), Modifier.weight(1f)) { onKey(k) } } }
            }
            Row {
                ToggleKey(operators, Modifier.weight(1f)) { operators = !operators }
                DigitKey("0", Modifier.weight(1f)) { onKey('0') }
                BackspaceKey(Modifier.weight(1f), onClick = { onKey(AmountKeys.BACKSPACE) }, onLongClick = onClear)
            }
        }
        AnimatedVisibility(
            visible = operators,
            enter = expandHorizontally(spring(dampingRatio = 0.8f, stiffness = 500f), expandFrom = Alignment.Start) + fadeIn(),
            exit = shrinkHorizontally(shrinkTowards = Alignment.Start) + fadeOut(),
        ) {
            OperatorPanel(onKey)
        }
    }
}

private val KEY_HEIGHT = 66.dp

@Composable
private fun DigitKey(label: String, modifier: Modifier, onClick: () -> Unit) {
    KeyBox(label, modifier, onClick) { pressed ->
        Text(
            label,
            style = MaterialTheme.typography.headlineMedium.copy(fontFamily = NumeralFont, fontSize = 30.sp),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.graphicsLayer { val s = if (pressed) 0.88f else 1f; scaleX = s; scaleY = s },
        )
    }
}

@Composable
private fun ToggleKey(open: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = Cashflow.colors
    KeyBox(
        if (open) "Hide plus, minus, times, divide" else "Show plus, minus, times, divide and point",
        modifier.semantics { stateDescription = if (open) "Open" else "Closed" },
        onClick,
        highlighted = open,
    ) { _ ->
        Text(
            "+/.",
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp),
            color = if (open) c.brand else MaterialTheme.colorScheme.onBackground,
        )
    }
}

@Composable
private fun BackspaceKey(modifier: Modifier, onClick: () -> Unit, onLongClick: () -> Unit) {
    KeyBox("Delete. Hold to clear", modifier, onClick, onLongClick) { pressed ->
        Icon(
            Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = null,
            tint = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.size(36.dp).graphicsLayer { val s = if (pressed) 0.85f else 1f; scaleX = s; scaleY = s },
        )
    }
}

/** A key with no tile: a soft circle shows behind it while pressed (or while [highlighted]). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun KeyBox(
    spoken: String,
    modifier: Modifier,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    highlighted: Boolean = false,
    content: @Composable (pressed: Boolean) -> Unit,
) {
    val c = Cashflow.colors
    val haptics = LocalHapticFeedback.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val circle by animateFloatAsState(if (pressed || highlighted) 1f else 0f, label = "keyCircle")
    Box(
        modifier
            .height(KEY_HEIGHT)
            .combinedClickable(
                interactionSource = source,
                indication = null,
                role = Role.Button,
                onLongClick = onLongClick?.let { action -> { haptics.performHapticFeedback(HapticFeedbackType.LongPress); action() } },
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .semantics { contentDescription = spoken },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(58.dp)
                .graphicsLayer { scaleX = 0.6f + 0.4f * circle; scaleY = 0.6f + 0.4f * circle; alpha = circle }
                .clip(CircleShape)
                .background(c.brand.copy(alpha = if (c.isDark) 0.28f else 0.14f)),
        )
        content(pressed)
    }
}

/** The curved strip on the right edge with + − × ÷ and the point. */
@Composable
private fun OperatorPanel(onKey: (Char) -> Unit) {
    val c = Cashflow.colors
    val keys = listOf('+' to "Plus", '-' to "Minus", '*' to "Times", '/' to "Divide by", '.' to "Point")
    Column(
        Modifier
            .padding(start = 6.dp)
            // Reach past the sheet's side margin so the panel flows into the screen edge.
            .layout { measurable, constraints ->
                val bleed = Space.gutter.roundToPx()
                val placeable = measurable.measure(constraints.copy(minWidth = constraints.minWidth + bleed, maxWidth = constraints.maxWidth + bleed))
                layout(placeable.width - bleed, placeable.height) { placeable.place(0, 0) }
            }
            .width(72.dp + Space.gutter)
            .fillMaxHeight()
            .clip(PanelShape)
            .background(c.brand.copy(alpha = if (c.isDark) 0.22f else 0.10f))
            .padding(top = 18.dp, bottom = 18.dp, end = Space.gutter),
        verticalArrangement = Arrangement.SpaceEvenly,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        keys.forEach { (k, spoken) ->
            KeyBox(spoken, Modifier.fillMaxWidth().weight(1f), onClick = { onKey(k) }) { pressed ->
                Text(
                    when (k) { '-' -> "−"; '*' -> "×"; '/' -> "÷"; '.' -> "•"; else -> "+" },
                    style = MaterialTheme.typography.headlineSmall.copy(fontSize = 26.sp),
                    color = c.brand,
                    modifier = Modifier.graphicsLayer { val s = if (pressed) 0.85f else 1f; scaleX = s; scaleY = s },
                )
            }
        }
    }
}

/** Rounded on the left and flaring into the screen edge at top and bottom, like a tab pulled out from the side. */
private object PanelShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val w = size.width
        val h = size.height
        val flare = h * 0.07f
        val r = w * 0.45f
        val p = Path().apply {
            moveTo(w, 0f)
            cubicTo(w, flare * 0.7f, w * 0.6f, flare, r, flare)
            quadraticTo(0f, flare, 0f, flare + r)
            lineTo(0f, h - flare - r)
            quadraticTo(0f, h - flare, r, h - flare)
            cubicTo(w * 0.6f, h - flare, w, h - flare * 0.7f, w, h)
            close()
        }
        return Outline.Generic(p)
    }
}
