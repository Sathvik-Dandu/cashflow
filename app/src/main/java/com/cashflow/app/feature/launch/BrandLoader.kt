package com.cashflow.app.feature.launch

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import com.cashflow.app.core.ui.theme.Cashflow
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.cashflow.app.core.ui.theme.BrandFont
import com.cashflow.app.core.ui.theme.Palette
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Launch animation, drawn on the same khata red as the system splash so the hand-over is invisible.
 * The ring draws itself, then the haldi dot flows out through the gap and the wordmark settles in.
 * While [ready] is false after the intro, the dot keeps gently flowing in and out.
 *
 * Geometry matches the launcher icon (108-unit grid): ring centre (51,54) r=18 stroke 7, dot (74,54) r=4.5.
 */
@Composable
fun BrandLoader(ready: Boolean, onFinished: () -> Unit) {
    val context = LocalContext.current
    val reduceMotion = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val sweep = remember { Animatable(if (reduceMotion) 1f else 0f) }
    val dot = remember { Animatable(if (reduceMotion) 1f else 0f) }
    val word = remember { Animatable(if (reduceMotion) 1f else 0f) }
    val breathe = remember { Animatable(0f) }
    val isReady by rememberUpdatedState(ready)

    LaunchedEffect(Unit) {
        if (!reduceMotion) coroutineScope {
            launch { sweep.animateTo(1f, tween(650, easing = FastOutSlowInEasing)) }
            launch { delay(430); dot.animateTo(1f, tween(420, easing = LinearOutSlowInEasing)) }
            launch { delay(650); word.animateTo(1f, tween(380, easing = FastOutSlowInEasing)) }
        }
        // Hold for the app to become ready; the dot breathes so it never looks frozen.
        if (!isReady) coroutineScope {
            val breathing = if (reduceMotion) null else launch {
                breathe.animateTo(1f, infiniteRepeatable(tween(700), RepeatMode.Reverse))
            }
            snapshotFlow { isReady }.first { it }
            breathing?.cancel()
        }
        delay(if (reduceMotion) 0 else 160)
        onFinished()
    }

    Box(
        Modifier.fillMaxSize().background(Brush.linearGradient(Cashflow.colors.gradient)).semantics { contentDescription = "Cashflow is loading" },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(Modifier.size(216.dp)) {
                val u = size.minDimension / 108f
                val ringR = 18f * u
                val centre = Offset(51f * u, 54f * u)
                drawArc(
                    color = Palette.Paper,
                    startAngle = 35f,
                    sweepAngle = 290f * sweep.value,
                    useCenter = false,
                    topLeft = Offset(centre.x - ringR, centre.y - ringR),
                    size = Size(ringR * 2, ringR * 2),
                    style = Stroke(width = 7f * u, cap = StrokeCap.Round),
                )
                // Dot travels from the ring's centre out through the gap.
                val t = dot.value
                val x = 51f + (74f - 51f) * t + 2.5f * breathe.value
                drawCircle(
                    color = Palette.Haldi,
                    radius = 4.5f * u * t,
                    center = Offset(x * u, 54f * u),
                )
            }
            Text(
                "cashflow",
                color = Palette.Paper,
                fontSize = 30.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = BrandFont,
                letterSpacing = (-0.02).em,
                modifier = Modifier
                    .offset(y = (-28 + 8 * (1 - word.value)).dp)
                    .alpha(word.value),
            )
        }
    }
}
