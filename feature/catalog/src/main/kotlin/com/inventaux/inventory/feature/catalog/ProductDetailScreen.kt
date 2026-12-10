package com.inventaux.inventory.feature.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inventaux.inventory.core.engine.InventoryEngine
import com.inventaux.inventory.core.engine.InventoryValue
import com.inventaux.inventory.core.engine.ValuationItem
import com.inventaux.inventory.core.domain.model.ProductLots
import com.inventaux.inventory.core.engine.LotRotation
import com.inventaux.inventory.core.engine.LotStatus
import com.inventaux.inventory.core.model.MeasureUnit
import com.inventaux.inventory.core.model.ProductId
import com.inventaux.inventory.core.model.StockLocation
import androidx.compose.material3.HorizontalDivider
import com.inventaux.inventory.core.ui.component.ChoiceChips
import com.inventaux.inventory.core.ui.component.StatusBadge
import com.inventaux.inventory.core.ui.R as CoreR
import com.inventaux.inventory.core.ui.adaptive.AdaptiveRow
import com.inventaux.inventory.core.ui.component.ErrorText
import com.inventaux.inventory.core.ui.component.FormField
import com.inventaux.inventory.core.ui.component.LabeledValue
import com.inventaux.inventory.core.ui.component.SectionCard
import com.inventaux.inventory.core.ui.format.Formatters
import com.inventaux.inventory.core.ui.format.labelRes
import com.inventaux.inventory.core.ui.format.message
import com.inventaux.inventory.core.ui.format.messageFor
import com.inventaux.inventory.core.validation.Field

/** Ficha del producto: datos, stock, costo, margen, conteo físico y acciones (E2-6, E2-7, E3-3, E3-4). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProductDetailScreen(
    onBack: () -> Unit,
    onEdit: (ProductId) -> Unit,
    onRegisterMovement: (ProductId) -> Unit,
    onHistory: (ProductId) -> Unit,
    viewModel: ProductDetailViewModel = hiltViewModel(),
) {
    val item by viewModel.product.collectAsStateWithLifecycle()
    val currency by viewModel.currency.collectAsStateWithLifecycle()
    val count by viewModel.count.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val lots by viewModel.lots.collectAsStateWithLifecycle()
    var confirmArchive by remember { mutableStateOf(false) }

    val current = item ?: return
    val p = current.product
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text(stringResource(CoreR.string.action_back)) }
            Text(p.name, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
            ProductBadges(current)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { onRegisterMovement(p.id) }, enabled = !p.archived) { Text(stringResource(R.string.detail_register_movement)) }
            OutlinedButton(onClick = { onEdit(p.id) }) { Text(stringResource(R.string.detail_edit)) }
            OutlinedButton(onClick = { onHistory(p.id) }) { Text(stringResource(R.string.detail_history)) }
            if (p.archived) {
                OutlinedButton(onClick = { viewModel.setArchived(false) }) { Text(stringResource(R.string.detail_restore)) }
            } else {
                OutlinedButton(onClick = { confirmArchive = true }) { Text(stringResource(R.string.detail_archive)) }
            }
        }
        error?.let { ErrorText(it.message()) }

        AdaptiveRow(listOf(
            { m -> SectionCard(stringResource(R.string.detail_stock), m) {
                val value: InventoryValue = InventoryEngine.inventoryValue(listOf(ValuationItem(p.id, current.stock, p.salePrice)))
                val margin = InventoryEngine.margin(p.salePrice, current.stock.averageCost)
                LabeledValue(stringResource(R.string.detail_stock), Formatters.quantity(current.stock.quantity, p.unit))
                LabeledValue(stringResource(R.string.detail_min_stock), Formatters.quantity(p.minStock, p.unit))
                LabeledValue(stringResource(R.string.detail_avg_cost), Formatters.money(current.stock.averageCost, currency))
                LabeledValue(stringResource(R.string.detail_sale_price), Formatters.money(p.salePrice, currency))
                LabeledValue(
                    stringResource(R.string.detail_margin),
                    Formatters.money(margin.absolute, currency) + (margin.percentBasisPoints?.let { " (${Formatters.percent(it)})" } ?: ""),
                )
                LabeledValue(stringResource(R.string.detail_value), Formatters.money(value.atCost, currency))
            } },
            { m -> SectionCard(stringResource(R.string.detail_code), m) {
                LabeledValue(stringResource(R.string.detail_code), p.code)
                LabeledValue(stringResource(R.string.detail_barcode), p.barcode ?: stringResource(R.string.detail_no_barcode))
                LabeledValue(stringResource(R.string.detail_category), "${current.categoryPrefix} · ${current.categoryName}")
                LabeledValue(stringResource(R.string.detail_unit), stringResource(p.unit.labelRes()))
            } },
        ))

        lots?.let { LotsCard(it, p.unit, p.sellsFromStorage) }

        if (!p.archived) {
            SectionCard(stringResource(R.string.count_title)) {
                Text(stringResource(R.string.count_help), style = MaterialTheme.typography.bodyMedium)
                ChoiceChips(
                    options = listOf(StockLocation.DISPLAY, StockLocation.STORAGE),
                    selected = count.location,
                    onSelect = viewModel::onCountLocation,
                    label = { stringResource(it.labelRes()) },
                )
                FormField(
                    value = count.counted,
                    onValueChange = viewModel::onCounted,
                    label = stringResource(R.string.count_field),
                    error = count.error.messageFor(Field.QUANTITY),
                    keyboardType = KeyboardType.Decimal,
                )
                count.error?.takeIf { count.error.messageFor(Field.QUANTITY) == null }?.let { ErrorText(it.message()) }
                when (val result = count.result) {
                    CountResult.NoDifference -> Text(stringResource(R.string.count_no_difference))
                    is CountResult.Adjusted -> Text(stringResource(R.string.count_adjusted, Formatters.signedQuantity(result.delta, p.unit)))
                    null -> Unit
                }
                Button(onClick = viewModel::applyCount, enabled = !count.saving, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.count_apply))
                }
            }
        }
    }

    if (confirmArchive) {
        AlertDialog(
            onDismissRequest = { confirmArchive = false },
            text = { Text(stringResource(R.string.detail_archive_confirm)) },
            confirmButton = {
                TextButton(onClick = { confirmArchive = false; viewModel.setArchived(true) }) { Text(stringResource(R.string.detail_archive)) }
            },
            dismissButton = { TextButton(onClick = { confirmArchive = false }) { Text(stringResource(CoreR.string.action_cancel)) } },
        )
    }
}

/** Existencias por ubicación y seguimiento de cada lote: entrega, exhibición, agotado y ritmo de venta. */
@Composable
private fun LotsCard(lots: ProductLots, unit: MeasureUnit, sellsFromStorage: Boolean) {
    SectionCard(stringResource(R.string.lots_title)) {
        LabeledValue(stringResource(CoreR.string.location_storage), Formatters.quantity(lots.storage, unit))
        if (!sellsFromStorage) {
            LabeledValue(stringResource(CoreR.string.location_display), Formatters.quantity(lots.display, unit))
        } else {
            Text(stringResource(R.string.lots_sells_from_storage), style = MaterialTheme.typography.bodyMedium)
        }
        if (lots.lots.isEmpty()) {
            Text(stringResource(R.string.lots_empty), style = MaterialTheme.typography.bodyMedium)
        }
        lots.lots.forEach { LotRow(it, unit) }
    }
}

@Composable
internal fun LotRow(rotation: LotRotation, unit: MeasureUnit, modifier: Modifier = Modifier) {
    val lot = rotation.lot
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        HorizontalDivider()
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.lot_delivered, Formatters.calendarDate(lot.deliveredOn)),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
            )
            StatusBadge(
                stringResource(rotation.status.labelRes()),
                if (rotation.status == LotStatus.SLOW || rotation.status == LotStatus.STUCK_IN_STORAGE) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                },
            )
        }
        Text(
            stringResource(
                R.string.lot_amounts,
                Formatters.quantity(lot.received, unit),
                Formatters.quantity(lot.storage, unit),
                Formatters.quantity(lot.display, unit),
                Formatters.quantity(lot.sold, unit),
            ),
            style = MaterialTheme.typography.bodyMedium,
        )
        val dates = listOfNotNull(
            lot.displayedSince?.let { stringResource(R.string.lot_displayed_since, Formatters.date(it)) }
                ?: stringResource(R.string.lot_not_displayed),
            lot.soldOutAt?.let { stringResource(R.string.lot_sold_out_on, Formatters.date(it)) },
        ).joinToString(" · ")
        Text(dates, style = MaterialTheme.typography.bodySmall)
        val pace = listOfNotNull(
            rotation.daysToSellOut?.let { stringResource(R.string.lot_days_to_sell_out, it) },
            rotation.daysOnDisplay?.takeIf { rotation.daysToSellOut == null }?.let { stringResource(R.string.lot_days_on_display, it) },
            stringResource(R.string.lot_sold_percent, Formatters.percent(rotation.soldBasisPoints)),
        ).joinToString(" · ")
        Text(pace, style = MaterialTheme.typography.bodySmall)
    }
}
