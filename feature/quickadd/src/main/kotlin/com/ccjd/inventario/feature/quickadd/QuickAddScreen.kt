package com.ccjd.inventario.feature.quickadd

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ccjd.inventario.core.model.StockLocation
import com.ccjd.inventario.core.scanner.CameraScanner
import com.ccjd.inventario.core.ui.R as CoreR
import com.ccjd.inventario.core.ui.adaptive.isCompactWidth
import com.ccjd.inventario.core.ui.component.ChoiceChips
import com.ccjd.inventario.core.ui.component.ErrorText
import com.ccjd.inventario.core.ui.component.FormField
import com.ccjd.inventario.core.ui.component.SectionCard
import com.ccjd.inventario.core.ui.format.Formatters
import com.ccjd.inventario.core.ui.format.generalMessage
import com.ccjd.inventario.core.ui.format.labelRes
import com.ccjd.inventario.core.ui.format.messageFor
import com.ccjd.inventario.core.validation.Field

/**
 * Registro rápido: la cámara queda abierta y cada lectura abre un formulario corto.
 * Al guardar se vuelve a la cámara para el siguiente producto.
 */
@Composable
fun QuickAddScreen(viewModel: QuickAddViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val currency by viewModel.currency.collectAsStateWithLifecycle()
    val compact = isCompactWidth()

    Box(Modifier.fillMaxSize().padding(if (compact) 16.dp else 24.dp), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 720.dp).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.quick_title), style = MaterialTheme.typography.headlineMedium)
            Text(stringResource(R.string.quick_intro), style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(R.string.quick_arrive_at), style = MaterialTheme.typography.labelLarge)
            ChoiceChips(
                options = listOf(StockLocation.DISPLAY, StockLocation.STORAGE),
                selected = state.arriveAt,
                onSelect = viewModel::onArriveAt,
                label = { stringResource(it.labelRes()) },
            )

            when (val panel = state.panel) {
                null -> Scanning(state, viewModel, compact)
                is QuickPanel.AddStock -> AddStockPanel(panel, state, currency, viewModel)
                is QuickPanel.NewProduct -> NewProductPanel(panel, state, viewModel)
            }

            if (state.recent.isNotEmpty()) {
                HorizontalDivider()
                Text(stringResource(R.string.quick_recent), style = MaterialTheme.typography.titleMedium)
                state.recent.forEach { Text(messageText(it), style = MaterialTheme.typography.bodyMedium) }
            }
        }
    }
}

@Composable
private fun Scanning(state: QuickAddUiState, viewModel: QuickAddViewModel, compact: Boolean) {
    CameraScanner(onCode = viewModel::onCode, height = if (compact) 240.dp else 320.dp)
    state.message?.let { message ->
        val isProblem = message is QuickMessage.Unreadable || message is QuickMessage.Archived
        Text(
            messageText(message),
            color = if (isProblem) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.titleMedium,
        )
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = state.manualCode,
            onValueChange = viewModel::onManualCode,
            label = { Text(stringResource(R.string.quick_manual_code)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { viewModel.onManualSubmit() }, onDone = { viewModel.onManualSubmit() }),
            modifier = Modifier.weight(1f),
        )
        FilledTonalButton(onClick = viewModel::onManualSubmit, modifier = Modifier.heightIn(min = 56.dp)) {
            Text(stringResource(R.string.quick_search))
        }
    }
    OutlinedButton(onClick = viewModel::onNoBarcode, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
        Text(stringResource(R.string.quick_no_barcode))
    }
    ErrorText(state.error.generalMessage(emptySet()))
}

@Composable
private fun AddStockPanel(panel: QuickPanel.AddStock, state: QuickAddUiState, currency: String?, viewModel: QuickAddViewModel) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(panel.product.id) { runCatching { focus.requestFocus() } }
    val p = panel.product
    SectionCard(stringResource(R.string.quick_existing_title)) {
        Text(p.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Text(stringResource(R.string.quick_existing_stock, p.code, Formatters.quantity(panel.stock, p.unit)))
        FormField(
            value = panel.quantity,
            onValueChange = viewModel::onQuantity,
            label = stringResource(R.string.quick_quantity_in),
            error = state.error.messageFor(Field.QUANTITY),
            keyboardType = KeyboardType.Decimal,
            modifier = Modifier.focusRequester(focus),
        )
        FormField(
            value = panel.cost,
            onValueChange = viewModel::onCost,
            label = stringResource(R.string.quick_cost),
            error = state.error.messageFor(Field.UNIT_COST),
            supportingText = panel.lastCost?.let { stringResource(R.string.quick_cost_last, Formatters.money(it, currency)) }
                ?: stringResource(R.string.quick_cost_hint),
            keyboardType = KeyboardType.Decimal,
        )
        ErrorText(state.error.generalMessage(setOf(Field.QUANTITY, Field.UNIT_COST)))
        PanelButtons(state.busy, viewModel)
    }
}

@Composable
private fun NewProductPanel(panel: QuickPanel.NewProduct, state: QuickAddUiState, viewModel: QuickAddViewModel) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(panel.barcode) { runCatching { focus.requestFocus() } }
    SectionCard(stringResource(R.string.quick_new_title)) {
        Text(
            panel.barcode?.let { stringResource(R.string.quick_new_barcode, it) } ?: stringResource(R.string.quick_new_generated),
            style = MaterialTheme.typography.bodyMedium,
        )
        FormField(
            value = panel.name,
            onValueChange = viewModel::onName,
            label = stringResource(CoreR.string.field_product_name),
            error = state.error.messageFor(Field.PRODUCT_NAME),
            modifier = Modifier.focusRequester(focus),
        )
        FormField(
            value = panel.price,
            onValueChange = viewModel::onPrice,
            label = stringResource(CoreR.string.field_sale_price),
            error = state.error.messageFor(Field.SALE_PRICE),
            keyboardType = KeyboardType.Decimal,
        )
        FormField(
            value = panel.cost,
            onValueChange = viewModel::onCost,
            label = stringResource(R.string.quick_cost),
            error = state.error.messageFor(Field.UNIT_COST),
            supportingText = stringResource(R.string.quick_cost_hint),
            keyboardType = KeyboardType.Decimal,
        )
        FormField(
            value = panel.quantity,
            onValueChange = viewModel::onQuantity,
            label = stringResource(R.string.quick_stock_initial),
            error = state.error.messageFor(Field.QUANTITY),
            keyboardType = KeyboardType.Number,
        )
        Text(stringResource(R.string.quick_new_hint), style = MaterialTheme.typography.bodySmall)
        ErrorText(state.error.generalMessage(setOf(Field.PRODUCT_NAME, Field.SALE_PRICE, Field.UNIT_COST, Field.QUANTITY)))
        PanelButtons(state.busy, viewModel)
    }
}

@Composable
private fun PanelButtons(busy: Boolean, viewModel: QuickAddViewModel) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(onClick = viewModel::onCancel, modifier = Modifier.weight(1f).heightIn(min = 56.dp)) {
            Text(stringResource(R.string.quick_cancel))
        }
        Button(onClick = viewModel::save, enabled = !busy, modifier = Modifier.weight(2f).heightIn(min = 56.dp)) {
            Text(stringResource(R.string.quick_save))
        }
    }
}

@Composable
private fun messageText(message: QuickMessage): String = when (message) {
    is QuickMessage.Added -> stringResource(R.string.quick_added, message.name, Formatters.quantity(message.quantity, message.unit))
    is QuickMessage.Created -> stringResource(R.string.quick_created, message.name, Formatters.quantity(message.quantity))
    is QuickMessage.Unreadable -> stringResource(R.string.quick_unreadable, message.code)
    is QuickMessage.Archived -> stringResource(R.string.quick_archived, message.name)
}
