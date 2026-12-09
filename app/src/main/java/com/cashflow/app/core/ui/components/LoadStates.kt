package com.cashflow.app.core.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cashflow.app.core.ui.theme.Cashflow
import com.cashflow.app.core.ui.theme.Radius
import com.cashflow.app.core.ui.theme.Space
import kotlinx.coroutines.delay

/**
 * App-wide strip under the status bar. Appears when the phone has no usable internet (Android's
 * own validation, with a short grace period so network hand-overs don't flash it) and, once the
 * connection is back, says so briefly and folds away.
 */
@Composable
fun ConnectionBanner(online: Boolean, modifier: Modifier = Modifier) {
    val c = Cashflow.colors
    var wasOffline by rememberSaveable { mutableStateOf(false) }
    var showBack by remember { mutableStateOf(false) }
    LaunchedEffect(online) {
        if (!online) {
            wasOffline = true
            showBack = false
        } else if (wasOffline) {
            showBack = true
            delay(BACK_ONLINE_MS)
            showBack = false
            wasOffline = false
        }
    }
    AnimatedVisibility(
        visible = !online || showBack,
        enter = expandVertically(tween(220)) + fadeIn(tween(220)),
        exit = shrinkVertically(tween(260)) + fadeOut(tween(200)),
        modifier = modifier,
    ) {
        val offline = !online
        Row(
            Modifier
                .fillMaxWidth()
                .background(if (offline) c.group else c.incomeTint)
                .semantics { liveRegion = LiveRegionMode.Polite }
                .padding(horizontal = Space.gutter, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                if (offline) Icons.Rounded.CloudOff else Icons.Rounded.CloudDone,
                contentDescription = null,
                tint = if (offline) c.textSecondary else c.income,
                modifier = Modifier.size(20.dp),
            )
            if (offline) {
                Column {
                    Text("You're offline", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Showing what's saved on this phone. Saving needs internet.",
                        style = MaterialTheme.typography.bodySmall, color = c.textSecondary,
                    )
                }
            } else {
                Text("Back online", style = MaterialTheme.typography.titleSmall, color = c.income)
            }
        }
    }
}

private const val BACK_ONLINE_MS = 1_800L

/** A list or total that couldn't be read: what went wrong, in plain words, and a way to try again. */
@Composable
fun LoadErrorCard(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val c = Cashflow.colors
    Group(modifier) {
        Column(Modifier.padding(Space.md)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                Text("Couldn't load this", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(4.dp))
            Text(message, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
            Spacer(Modifier.height(Space.sm))
            SecondaryButton("Try again", onClick = onRetry, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** A soft placeholder block shown where a figure will appear once data arrives. */
@Composable
fun Skeleton(width: Dp, height: Dp, modifier: Modifier = Modifier, corner: Dp = 10.dp) {
    val pulse by rememberInfiniteTransition(label = "skeleton").animateFloat(
        initialValue = 1f, targetValue = 0.55f,
        animationSpec = infiniteRepeatable(tween(850), RepeatMode.Reverse), label = "skeletonAlpha",
    )
    Box(
        modifier
            .size(width, height)
            .alpha(pulse)
            .clip(RoundedCornerShape(corner))
            .background(Cashflow.colors.group),
    )
}

/** A full-width placeholder card, the height of a typical row or tile. */
@Composable
fun SkeletonCard(height: Dp, modifier: Modifier = Modifier) {
    val pulse by rememberInfiniteTransition(label = "skeletonCard").animateFloat(
        initialValue = 1f, targetValue = 0.55f,
        animationSpec = infiniteRepeatable(tween(850), RepeatMode.Reverse), label = "skeletonCardAlpha",
    )
    Box(modifier.fillMaxWidth().height(height).alpha(pulse).clip(Radius.Group).background(Cashflow.colors.group))
}

/** Pull down to re-read from the cloud. The spinner uses the brand colour. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RefreshBox(refreshing: Boolean, onRefresh: () -> Unit, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val state = rememberPullToRefreshState()
    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = onRefresh,
        state = state,
        modifier = modifier,
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = state, isRefreshing = refreshing,
                color = Cashflow.colors.brand, containerColor = MaterialTheme.colorScheme.background,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        },
        content = content,
    )
}

/** Lets a short, non-scrolling state (empty, error) still be pulled to refresh. */
@Composable
fun PullableArea(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.fillMaxSize().verticalScroll(rememberScrollState())) { content() }
}

/** Rows that stand in for a list while its first read is on its way. */
@Composable
fun ListSkeleton(modifier: Modifier = Modifier) {
    Column(modifier.padding(horizontal = Space.gutter, vertical = Space.md), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        Skeleton(140.dp, 28.dp)
        repeat(4) { SkeletonCard(72.dp) }
    }
}
