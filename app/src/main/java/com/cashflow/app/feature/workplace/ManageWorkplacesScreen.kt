package com.cashflow.app.feature.workplace

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cashflow.app.core.ui.components.AmountText
import com.cashflow.app.core.ui.components.Group
import com.cashflow.app.core.ui.components.GroupDivider
import com.cashflow.app.core.ui.components.GroupRow
import com.cashflow.app.core.ui.components.InitialsBadge
import com.cashflow.app.core.ui.components.PrimaryButton
import com.cashflow.app.core.ui.theme.Cashflow
import com.cashflow.app.core.ui.theme.Space
import com.cashflow.app.feature.main.MainViewModel
import com.cashflow.app.feature.main.WorkplacesState

/** List of workplaces; tap one to rename it, change its opening balance or delete it. */
@Composable
fun ManageWorkplacesScreen(vm: MainViewModel, onBack: () -> Unit) {
    val state by vm.workplaces.collectAsStateWithLifecycle()
    val c = Cashflow.colors

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.safeDrawingPadding().verticalScroll(rememberScrollState())
                .padding(horizontal = Space.gutter, vertical = Space.sm),
        ) {
            IconButton(onClick = onBack, modifier = Modifier.offset(x = (-12).dp)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Spacer(Modifier.height(Space.sm))
            Text("Workplaces", style = MaterialTheme.typography.headlineLarge)
            Text(
                "Each workplace keeps its own balance and records. Tap one to edit it.",
                style = MaterialTheme.typography.bodyLarge,
                color = c.textSecondary,
            )
            Spacer(Modifier.height(Space.lg))

            when (val s = state) {
                is WorkplacesState.Ready -> {
                    if (s.workplaces.isEmpty()) {
                        Text("You have no workplaces.", style = MaterialTheme.typography.bodyLarge, color = c.textSecondary)
                    } else {
                        Group {
                            s.workplaces.forEachIndexed { i, wp ->
                                if (i > 0) GroupDivider()
                                GroupRow(
                                    wp.name,
                                    subtitle = "Opening balance",
                                    leading = {
                                        val open = wp.id == s.selected?.id
                                        InitialsBadge(wp.name, if (open) c.brand else MaterialTheme.colorScheme.background, if (open) c.onBrand else c.brand)
                                    },
                                    onClick = { vm.startEdit(wp) },
                                ) { AmountText(wp.openingBalance, style = MaterialTheme.typography.bodyLarge) }
                            }
                        }
                    }
                }
                is WorkplacesState.SetupFailed -> Text(s.reason, color = MaterialTheme.colorScheme.error)
                WorkplacesState.Loading -> CircularProgressIndicator(color = c.brand)
            }

            Spacer(Modifier.height(Space.lg))
            PrimaryButton("New workplace", onClick = vm::startCreate, icon = Icons.Rounded.Add, modifier = Modifier.fillMaxWidth())
        }
    }
}
