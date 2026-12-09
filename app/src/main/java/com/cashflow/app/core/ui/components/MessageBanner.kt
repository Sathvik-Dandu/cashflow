package com.cashflow.app.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.cashflow.app.core.ui.theme.Cashflow
import com.cashflow.app.core.ui.theme.Radius

enum class BannerTone { ERROR, SUCCESS }

/** Inline message above a form's main button. Announced by screen readers when it appears. */
@Composable
fun MessageBanner(text: String, tone: BannerTone, modifier: Modifier = Modifier) {
    val (bg, fg) = when (tone) {
        BannerTone.ERROR -> (if (Cashflow.colors.isDark) Color(0xFF3A1E21) else Color(0xFFFCE9E9)) to MaterialTheme.colorScheme.error
        BannerTone.SUCCESS -> Cashflow.colors.incomeTint to Cashflow.colors.income
    }
    Row(
        modifier.fillMaxWidth().clip(Radius.Input).background(bg).padding(14.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            if (tone == BannerTone.ERROR) Icons.Rounded.ErrorOutline else Icons.Rounded.CheckCircle,
            contentDescription = null, tint = fg, modifier = Modifier.size(20.dp),
        )
        Text(text, style = MaterialTheme.typography.bodyMedium, color = fg, modifier = Modifier.padding(start = 10.dp))
    }
}
