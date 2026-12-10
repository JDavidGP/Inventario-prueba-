package com.inventaux.inventory.feature.movements

import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.inventaux.inventory.core.domain.model.ProductLots
import com.inventaux.inventory.core.model.StockLocation
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inventaux.inventory.core.domain.model.ProductWithStock
import com.inventaux.inventory.core.model.MovementReason
import com.inventaux.inventory.core.model.MovementType
import com.inventaux.inventory.core.ui.R as CoreR
import com.inventaux.inventory.core.ui.component.ChoiceChips
import com.inventaux.inventory.core.ui.component.ErrorText
import com.inventaux.inventory.core.ui.component.FormField
import com.inventaux.inventory.core.ui.component.SectionCard
import com.inventaux.inventory.core.ui.format.Formatters
import com.inventaux.inventory.core.ui.format.generalMessage
import com.inventaux.inventory.core.ui.format.labelRes
import com.inventaux.inventory.core.ui.format.messageFor
import com.inventaux.inventory.core.validation.Field

/** Entradas (compra, devolución) y salidas (venta, merma) por código de producto (E4-1, E4-2, E4-3). */
@Composable
fun RegisterMovementScreen(viewModel: RegisterMovementViewModel = hiltViewModel()) {
    val selected by viewModel.selected.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val results by viewModel.results.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val currency by viewModel.currency.collectAsStateWithLifecycle()

    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 760.dp).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(R.string.register_title), style = MaterialTheme.typography.headlineMedium)
            val item = selected
            if (item == null) {
                ProductPicker(query, results, state.notFound, viewModel)
            } else {
                val lots by viewModel.lots.collectAsStateWithLifecycle()
                SelectedProduct(item, currency, lots, onChange = viewModel::clearSelection)
                MovementForm(item, state, viewModel)
            }
        }
    }
}

@Composable
private fun ProductPicker(query: String, results: List<ProductWithStock>, notFound: Boolean, viewModel: RegisterMovementViewModel) {
    OutlinedTextField(
        value = query,
        onValueChange = viewModel::onQuery,
        label = { Text(stringResource(R.string.register_search)) },
        supportingText = { Text(stringResource(if (notFound) R.string.register_not_found else R.string.register_search_hint)) },
        isError = notFound,
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { viewModel.onSearchSubmit() }, onDone = { viewModel.onSearchSubmit() }),
        modifier = Modifier.fillMaxWidth(),
    )
    Text(stringResource(R.string.register_pick_product))
    results.forEach { item ->
        Row(
            Modifier.fillMaxWidth().clickable { viewModel.select(item.product.id) }.padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(item.product.name, style = MaterialTheme.typography.titleMedium)
                Text(item.product.code, style = MaterialTheme.typography.bodyMedium)
            }
            Text(Formatters.quantity(item.stock.quantity, item.product.unit))
        }
        HorizontalDivider()
    }
}

@Composable
private fun SelectedProduct(item: ProductWithStock, currency: String?, lots: ProductLots?, onChange: () -> Unit) {
    SectionCard(item.product.name) {
        Text("${item.product.code} · ${Formatters.money(item.product.salePrice, currency)}")
        Text(
            stringResource(R.string.register_current_stock, Formatters.quantity(item.stock.quantity, item.product.unit)),
            style = MaterialTheme.typography.titleMedium,
        )
        lots?.let {
            Text(
                stringResource(
                    R.string.register_stock_split,
                    Formatters.quantity(it.storage, item.product.unit),
                    Formatters.quantity(it.display, item.product.unit),
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        TextButton(onClick = onChange) { Text(stringResource(R.string.register_change_product)) }
    }
}

@Composable
private fun MovementForm(item: ProductWithStock, state: RegisterUiState, viewModel: RegisterMovementViewModel) {
    val types = listOf(MovementType.IN, MovementType.OUT, MovementType.TRANSFER)
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        types.forEachIndexed { index, type ->
            SegmentedButton(
                selected = state.type == type,
                onClick = { viewModel.onType(type) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = types.size),
            ) {
                Text(
                    stringResource(
                        when (type) {
                            MovementType.IN -> R.string.register_entry
                            MovementType.OUT -> R.string.register_exit
                            else -> R.string.register_transfer
                        },
                    ),
                )
            }
        }
    }
    if (state.type == MovementType.TRANSFER) {
        Text(stringResource(R.string.register_transfer_to), style = MaterialTheme.typography.labelLarge)
        ChoiceChips(
            options = listOf(StockLocation.DISPLAY, StockLocation.STORAGE),
            selected = state.transferTo,
            onSelect = viewModel::onTransferTo,
            label = { stringResource(it.labelRes()) },
        )
        Text(stringResource(R.string.register_transfer_help), style = MaterialTheme.typography.bodyMedium)
    } else {
        val reasons = if (state.type == MovementType.IN) {
            listOf(MovementReason.PURCHASE, MovementReason.RETURN)
        } else {
            listOf(MovementReason.SALE, MovementReason.LOSS)
        }
        ChoiceChips(reasons, state.reason, viewModel::onReason, label = { stringResource(it.labelRes()) })
    }

    FormField(
        value = state.quantity,
        onValueChange = viewModel::onQuantity,
        label = stringResource(CoreR.string.field_quantity) + " (${stringResource(item.product.unit.labelRes()).lowercase()})",
        error = state.error.messageFor(Field.QUANTITY),
        keyboardType = KeyboardType.Decimal,
    )
    if (state.type == MovementType.IN) {
        FormField(
            value = state.unitCost,
            onValueChange = viewModel::onUnitCost,
            label = if (state.reason == MovementReason.RETURN) {
                stringResource(R.string.register_cost_optional)
            } else {
                stringResource(CoreR.string.field_unit_cost)
            },
            error = state.error.messageFor(Field.UNIT_COST),
            supportingText = if (item.stock.lastMovementAt != null) {
                stringResource(R.string.history_cost, Formatters.money(item.stock.averageCost))
            } else {
                null
            },
            keyboardType = KeyboardType.Decimal,
        )
        DeliveryDateField(state.deliveryDate ?: todayUtcMidnight(), viewModel::onDeliveryDate, state.error.messageFor(Field.DELIVERY_DATE))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = state.toDisplay, onCheckedChange = viewModel::onToDisplay)
            Text(stringResource(R.string.register_to_display))
        }
    } else if (state.type == MovementType.OUT && state.reason == MovementReason.SALE) {
        FormField(
            value = state.unitPrice.ifEmpty { Formatters.moneyInput(item.product.salePrice) },
            onValueChange = viewModel::onUnitPrice,
            label = stringResource(CoreR.string.field_unit_price),
            error = state.error.messageFor(Field.UNIT_PRICE),
            keyboardType = KeyboardType.Decimal,
        )
    }
    FormField(
        value = state.note,
        onValueChange = viewModel::onNote,
        label = stringResource(CoreR.string.field_note),
        error = state.error.messageFor(Field.NOTE),
    )
    ErrorText(state.error.generalMessage(setOf(Field.QUANTITY, Field.UNIT_COST, Field.UNIT_PRICE, Field.NOTE, Field.DELIVERY_DATE)))
    state.lastRegistered?.let { m ->
        Text(
            if (m.type == MovementType.TRANSFER) {
                stringResource(
                    R.string.register_done_transfer,
                    Formatters.quantity(m.quantity, item.product.unit),
                    item.product.name,
                    stringResource((m.location ?: StockLocation.DISPLAY).labelRes()).lowercase(),
                )
            } else {
                stringResource(
                    R.string.register_done,
                    stringResource(m.reason.labelRes()),
                    Formatters.signedQuantity(m.quantity, item.product.unit),
                    item.product.name,
                    Formatters.quantity(item.stock.quantity, item.product.unit),
                )
            },
            color = MaterialTheme.colorScheme.primary,
        )
    }
    Button(onClick = viewModel::register, enabled = !state.saving, modifier = Modifier.fillMaxWidth()) {
        Text(
            stringResource(
                when (state.type) {
                    MovementType.IN -> R.string.register_submit_entry
                    MovementType.TRANSFER -> R.string.register_submit_transfer
                    else -> R.string.register_submit_exit
                },
            ),
        )
    }
}

/** Fecha de entrega: muestra el día y abre un calendario para cambiarlo. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeliveryDateField(selected: Long, onSelected: (Long) -> Unit, error: String?) {
    var open by remember { mutableStateOf(false) }
    Column {
        OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.register_delivery, Formatters.calendarDate(selected)))
        }
        ErrorText(error)
    }
    if (open) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = selected)
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let(onSelected)
                    open = false
                }) { Text(stringResource(CoreR.string.action_confirm)) }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text(stringResource(CoreR.string.action_cancel)) } },
        ) { DatePicker(state = pickerState) }
    }
}
