package com.cashflow.app.feature.ledger

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cashflow.app.core.ui.components.Group
import com.cashflow.app.core.ui.components.GroupDivider
import com.cashflow.app.core.ui.components.GroupHeading
import com.cashflow.app.core.ui.components.GroupRow
import com.cashflow.app.core.ui.components.InitialsBadge
import com.cashflow.app.core.ui.components.RowBadge
import com.cashflow.app.core.ui.theme.Cashflow
import com.cashflow.app.core.ui.theme.Space
import com.cashflow.app.data.ledger.TxType

/** Categories of the open workplace, split by income and expense. Tap one to rename or delete it. */
@Composable
fun CategoriesScreen(vm: LedgerViewModel, onBack: () -> Unit) {
    val data by vm.data.collectAsStateWithLifecycle()
    val c = Cashflow.colors
    val bg = MaterialTheme.colorScheme.background

    Surface(Modifier.fillMaxSize(), color = bg) {
        Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(bottom = Space.xl)) {
            Row(Modifier.padding(start = Space.gutter - 12.dp, top = Space.xs), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
            }
            Column(Modifier.padding(horizontal = Space.gutter)) {
                Text("Categories", style = MaterialTheme.typography.headlineLarge)
                Text(
                    "Optional labels for this workplace. A transaction stays Uncategorized unless you pick one.",
                    style = MaterialTheme.typography.bodyLarge, color = c.textSecondary,
                )
                listOf(TxType.EXPENSE to "Expense categories", TxType.INCOME to "Income categories").forEach { (type, heading) ->
                    Spacer(Modifier.height(Space.lg))
                    GroupHeading(heading)
                    val cats = data.categories.filter { it.type == type }
                    Group(Modifier.animateContentSize()) {
                        cats.forEach { cat ->
                            val used = data.transactions.count { it.categoryId == cat.id }
                            GroupRow(
                                cat.name,
                                subtitle = if (used == 1) "1 transaction" else "$used transactions",
                                leading = { InitialsBadge(cat.name, bg, if (type == TxType.INCOME) c.income else c.brand) },
                                onClick = { vm.startEditCategory(cat) },
                            ) { if (cat.pending) SyncingMark() }
                            GroupDivider()
                        }
                        GroupRow(
                            if (type == TxType.INCOME) "Add income category" else "Add expense category",
                            leading = { RowBadge(Icons.Rounded.Add, c.brand, bg) },
                            onClick = { vm.startAddCategory(type) },
                        )
                    }
                }
            }
        }
    }
}

