package com.inventaux.inventory.feature.movements

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inventaux.inventory.core.domain.model.MovementEntry
import com.inventaux.inventory.core.model.MovementReason
import com.inventaux.inventory.core.model.MovementType
import com.inventaux.inventory.core.ui.R as CoreR
import com.inventaux.inventory.core.ui.adaptive.isCompactWidth
import com.inventaux.inventory.core.ui.component.ChoiceChips
import com.inventaux.inventory.core.ui.component.EmptyState
import com.inventaux.inventory.core.ui.component.FormField
import com.inventaux.inventory.core.ui.component.StatusBadge
import com.inventaux.inventory.core.ui.format.Formatters
import com.inventaux.inventory.core.ui.format.labelRes
import com.inventaux.inventory.core.ui.format.message

/** Historial con fecha, hora, producto, cantidad, tipo, motivo y tablet, con filtros y corrección (E4-4, E4-5, E4-6). */
@Composable
fun HistoryScreen(viewModel: HistoryViewModel = hiltViewModel()) {
    val filters by viewModel.filters.collectAsStateWithLifecycle()
    val entries by viewModel.entries.collectAsStateWithLifecycle()
    val devices by viewModel.devices.collectAsStateWithLifecycle()
    val product by viewModel.product.collectAsStateWithLifecycle()
    val currency by viewModel.currency.collectAsStateWithLifecycle()
    val correction by viewModel.correction.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize().padding(if (isCompactWidth()) 16.dp else 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.history_title), style = MaterialTheme.typography.headlineMedium)
        val filterChips: @Composable () -> Unit = {
            ChoiceChips(
                options = Period.entries,
                selected = filters.period,
                onSelect = viewModel::onPeriod,
                label = {
                    stringResource(
                        when (it) {
                            Period.TODAY -> R.string.history_today
                            Period.WEEK -> R.string.history_week
                            Period.MONTH -> R.string.history_month
                            Period.ALL -> R.string.history_all_time
                        },
                    )
                },
            )
            ChoiceChips(
                options = listOf(null, MovementType.IN, MovementType.OUT, MovementType.ADJ, MovementType.TRANSFER),
                selected = filters.type,
                onSelect = viewModel::onType,
                label = { type -> if (type == null) stringResource(R.string.history_all) else stringResource(type.labelRes()) },
            )
        }
        if (isCompactWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { filterChips() }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) { filterChips() }
        }
        if (devices.size > 1) {
            ChoiceChips(
                options = listOf(null) + devices.map { it.id },
                selected = filters.deviceId,
                onSelect = viewModel::onDevice,
                label = { id ->
                    devices.firstOrNull { it.id == id }?.let { stringResource(R.string.history_tablet, it.letter.toString(), it.name) }
                        ?: stringResource(R.string.history_all)
                },
            )
        }
        product?.let { p ->
            InputChip(
                selected = true,
                onClick = viewModel::clearProduct,
                label = { Text(stringResource(R.string.history_product_filter, p.product.name) + " ✕") },
            )
        }
        val list = entries
        when {
            list == null -> Unit
            list.isEmpty() -> EmptyState(stringResource(R.string.history_empty))
            else -> {
                if (list.size >= HistoryViewModel.LIMIT) Text(stringResource(R.string.history_limit, HistoryViewModel.LIMIT))
                val seqById = list.associate { it.movement.id to it.movement.deviceSeq }
                LazyColumn(Modifier.fillMaxSize()) {
                    items(list, key = { it.movement.id.value }) { entry ->
                        HistoryRow(entry, currency, seqById, onCorrect = { viewModel.startCorrection(entry) })
                        HorizontalDivider()
                    }
                }
            }
        }
    }

    correction?.let { state ->
        val m = state.entry.movement
        AlertDialog(
            onDismissRequest = viewModel::cancelCorrection,
            title = { Text(stringResource(R.string.history_correct_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.history_correct_text, Formatters.signedQuantity(-m.quantity, state.entry.unit)))
                    FormField(value = state.note, onValueChange = viewModel::onCorrectionNote, label = stringResource(CoreR.string.field_note))
                    state.error?.let { Text(it.message(), color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = { TextButton(onClick = viewModel::confirmCorrection) { Text(stringResource(CoreR.string.action_confirm)) } },
            dismissButton = { TextButton(onClick = viewModel::cancelCorrection) { Text(stringResource(CoreR.string.action_cancel)) } },
        )
    }
}

@Composable
private fun HistoryRow(
    entry: MovementEntry,
    currency: String?,
    seqById: Map<com.inventaux.inventory.core.model.MovementId, Long>,
    onCorrect: () -> Unit,
) {
    val m = entry.movement
    val whenText = Formatters.dateTime(m.occurredAt)
    val tabletText = "${entry.deviceLetter} · #${m.deviceSeq}"
    val isTransfer = m.type == MovementType.TRANSFER
    val place = m.location?.let { stringResource(it.labelRes()) }
    val typeText = when {
        isTransfer -> stringResource(R.string.history_to, stringResource(m.type.labelRes()), place.orEmpty().lowercase())
        place != null -> "${stringResource(m.type.labelRes())} · ${stringResource(m.reason.labelRes())} · $place"
        else -> "${stringResource(m.type.labelRes())} · ${stringResource(m.reason.labelRes())}"
    }
    val quantityText = if (isTransfer) Formatters.quantity(m.quantity, entry.unit) else Formatters.signedQuantity(m.quantity, entry.unit)
    val detail = listOfNotNull(
        m.deliveredOn?.let { stringResource(R.string.history_delivered, Formatters.calendarDate(it)) },
        m.unitCost?.let { stringResource(R.string.history_cost, Formatters.money(it, currency)) },
        m.unitPrice?.let { stringResource(R.string.history_price, Formatters.money(it, currency)) },
        m.correctsId?.let { id -> seqById[id]?.let { stringResource(R.string.history_corrects, it.toInt()) } },
        m.note,
    ).joinToString(" · ")
    val quantityColor = if (isTransfer) MaterialTheme.colorScheme.onSurface else if (m.quantity.milli > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
    val action: @Composable () -> Unit = {
        when {
            entry.corrected -> StatusBadge(stringResource(R.string.history_corrected), MaterialTheme.colorScheme.onSurfaceVariant)
            m.reason != MovementReason.CORRECTION -> TextButton(onClick = onCorrect) { Text(stringResource(R.string.history_correct)) }
        }
    }

    if (isCompactWidth()) {
        // Teléfono: dos líneas por movimiento en vez de seis columnas.
        Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(entry.productName, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(quantityText, style = MaterialTheme.typography.titleMedium, color = quantityColor)
            }
            Text("${entry.productCode} · $typeText", style = MaterialTheme.typography.bodyMedium)
            Text("$whenText · $tabletText", style = MaterialTheme.typography.bodySmall)
            if (detail.isNotEmpty()) Text(detail, style = MaterialTheme.typography.bodySmall)
            Row { action() }
        }
        return
    }
    Row(
        Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.weight(0.9f)) {
            Text(whenText, style = MaterialTheme.typography.bodyMedium)
            Text(tabletText, style = MaterialTheme.typography.bodySmall)
        }
        Column(Modifier.weight(2f)) {
            Text(entry.productName, style = MaterialTheme.typography.titleMedium)
            Text(entry.productCode, style = MaterialTheme.typography.bodySmall)
        }
        Column(Modifier.weight(1.4f)) {
            Text(typeText)
            if (detail.isNotEmpty()) Text(detail, style = MaterialTheme.typography.bodySmall)
        }
        Text(
            quantityText,
            style = MaterialTheme.typography.titleMedium,
            color = quantityColor,
            modifier = Modifier.weight(0.9f),
        )
        Row(Modifier.weight(1f)) { action() }
    }
}
