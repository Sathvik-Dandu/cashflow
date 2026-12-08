package com.cashflow.app.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.cashflow.app.core.ui.theme.Cashflow
import com.cashflow.app.core.ui.theme.Radius

enum class StatusTone { PENDING, PARTIAL, SETTLED, NEUTRAL }

/** Small status label: Pending / Partially repaid / Fully repaid / Converted to expense. */
@Composable
fun StatusPill(text: String, tone: StatusTone, modifier: Modifier = Modifier) {
    val c = Cashflow.colors
    val (bg, fg) = when (tone) {
        StatusTone.PENDING -> c.pendingTint to c.pending
        StatusTone.PARTIAL -> c.pendingTint to c.pending
        StatusTone.SETTLED -> c.incomeTint to c.income
        StatusTone.NEUTRAL -> c.line to c.textSecondary
    }
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = fg,
        modifier = modifier.clip(Radius.Pill).background(bg).padding(horizontal = 10.dp, vertical = 4.dp),
    )
}
