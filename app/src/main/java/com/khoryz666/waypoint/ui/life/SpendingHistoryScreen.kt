package com.khoryz666.waypoint.ui.life

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.khoryz666.waypoint.R
import com.khoryz666.waypoint.data.BalanceEvent
import com.khoryz666.waypoint.domain.BalanceKind
import com.khoryz666.waypoint.domain.formatMoney
import com.khoryz666.waypoint.domain.formatMoneyDelta
import com.khoryz666.waypoint.ui.ConfirmDialog
import com.khoryz666.waypoint.ui.design.WpCard
import com.khoryz666.waypoint.ui.design.WpEmpty
import com.khoryz666.waypoint.ui.design.WpError
import com.khoryz666.waypoint.ui.design.WpErrorRow
import com.khoryz666.waypoint.ui.design.WpHeader
import com.khoryz666.waypoint.ui.log.displayLabel
import com.khoryz666.waypoint.ui.theme.Muted
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Real spending/balance entries from Room, newest first, with delete. No chart. */
@Composable
fun SpendingHistoryScreen(vm: SpendingHistoryViewModel, onBack: () -> Unit) {
    val state by vm.state.collectAsState()
    val locale = LocalConfiguration.current.locales[0]
    var deleting by remember { mutableStateOf<BalanceEvent?>(null) }
    val currency = state.currency

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        WpHeader(title = stringResource(R.string.a_history_spending_title), onBack = onBack)

        state.opError?.let { WpErrorRow(stringResource(R.string.a_history_delete_error)) }

        when {
            state.loading -> Text(stringResource(R.string.a_loading), style = MaterialTheme.typography.bodyMedium, color = Muted)
            state.loadError -> WpError(stringResource(R.string.a_history_error))
            state.records.isEmpty() -> WpEmpty(title = stringResource(R.string.a_history_empty_spending))
            else -> state.records.forEach { event ->
                WpCard(modifier = Modifier.clickable(role = androidx.compose.ui.semantics.Role.Button) { deleting = event }, padding = 16.dp) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                displayLabel(event.note) ?: stringResource(R.string.a_history_spending),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).format(vm.dateOf(event.occurredAt)),
                                style = MaterialTheme.typography.bodySmall,
                                color = Muted,
                            )
                        }
                        Text(
                            if (event.kind == BalanceKind.SET) stringResource(R.string.a_history_set_value, formatMoney(event.amount, currency))
                            else formatMoneyDelta(event.amount, currency),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            stringResource(R.string.a_delete),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clickable(role = androidx.compose.ui.semantics.Role.Button) { deleting = event }
                                .padding(vertical = 12.dp),
                        )
                    }
                }
            }
        }
    }

    deleting?.let { event ->
        val amount = if (event.kind == BalanceKind.SET) stringResource(R.string.a_history_set_value, formatMoney(event.amount, currency)) else formatMoneyDelta(event.amount, currency)
        ConfirmDialog(
            title = stringResource(R.string.a_history_delete_entry),
            text = amount,
            confirm = stringResource(R.string.a_delete),
            onDismiss = { deleting = null },
            onConfirm = {
                vm.delete(event.id)
                deleting = null
            },
        )
    }
}
