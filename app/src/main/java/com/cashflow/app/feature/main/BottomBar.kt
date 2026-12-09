package com.cashflow.app.feature.main

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.cashflow.app.core.ui.theme.Cashflow
import com.cashflow.app.core.ui.theme.Radius

enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    HOME("home", "Home", Icons.Rounded.Home),
    HISTORY("history", "History", Icons.Rounded.ReceiptLong),
    REPORTS("reports", "Reports", Icons.Rounded.Insights),
    PEOPLE("people", "People", Icons.Rounded.People),
}

/** Four tabs with the add button in the middle, as in the references. */
@Composable
fun BottomBar(current: Tab?, onTab: (Tab) -> Unit, onAdd: () -> Unit) {
    val c = Cashflow.colors
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
        HorizontalDivider(color = c.line, thickness = 0.5.dp)
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().height(68.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceAround,
        ) {
            TabItem(Tab.HOME, current, onTab, Modifier.weight(1f))
            TabItem(Tab.HISTORY, current, onTab, Modifier.weight(1f))
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.size(52.dp).clip(CircleShape).background(Brush.linearGradient(c.gradient))
                        .clickable(role = Role.Button, onClickLabel = "Add income or expense", onClick = onAdd)
                        .semantics { contentDescription = "Add" },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Add, contentDescription = null, tint = c.onGradient, modifier = Modifier.size(28.dp)) }
            }
            TabItem(Tab.REPORTS, current, onTab, Modifier.weight(1f))
            TabItem(Tab.PEOPLE, current, onTab, Modifier.weight(1f))
        }
    }
}

@Composable
private fun TabItem(tab: Tab, current: Tab?, onTab: (Tab) -> Unit, modifier: Modifier) {
    val c = Cashflow.colors
    val on = tab == current
    val tint by animateColorAsState(if (on) MaterialTheme.colorScheme.onBackground else c.textFaint, label = "tabTint")
    val pill by animateDpAsState(if (on) 52.dp else 30.dp, label = "tabPill")
    Column(
        modifier.clip(Radius.Input)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Tab) { onTab(tab) }
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.width(pill).height(30.dp).clip(Radius.Pill)
                .background(if (on) c.group else MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center,
        ) { Icon(tab.icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp)) }
        Spacer(Modifier.height(2.dp))
        Text(tab.label, style = MaterialTheme.typography.labelSmall, color = tint)
    }
}
