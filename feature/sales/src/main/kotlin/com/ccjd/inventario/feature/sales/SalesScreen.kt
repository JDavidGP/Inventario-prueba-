package com.ccjd.inventario.feature.sales

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ccjd.inventario.core.domain.model.ProductWithStock
import com.ccjd.inventario.core.ui.adaptive.isCompactWidth
import com.ccjd.inventario.core.ui.component.EmptyState
import com.ccjd.inventario.core.ui.component.ErrorText
import com.ccjd.inventario.core.ui.format.Formatters
import com.ccjd.inventario.core.ui.format.message

/**
 * Vender: buscar o escanear productos, ajustar cantidades y cobrar. En tablet, buscador a la izquierda
 * y carrito a la derecha; en teléfono, una sola columna con el total fijo abajo.
 */
@Composable
fun SalesScreen(viewModel: SalesViewModel = hiltViewModel()) {
    val query by viewModel.query.collectAsStateWithLifecycle()
    val results by viewModel.results.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val currency by viewModel.currency.collectAsStateWithLifecycle()

    if (isCompactWidth()) {
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SearchField(query, state.notFound, viewModel)
            }
            Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                if (query.isNotBlank()) {
                    ResultList(results, currency, viewModel)
                } else {
                    CartPanel(state, currency, viewModel)
                }
            }
            TotalsPanel(state, currency, viewModel)
        }
    } else {
        Row(Modifier.fillMaxSize().padding(24.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.sales_title), style = MaterialTheme.typography.headlineMedium)
                SearchField(query, state.notFound, viewModel)
                if (query.isBlank()) {
                    Text(stringResource(R.string.sales_search_help), style = MaterialTheme.typography.bodyMedium)
                } else {
                    ResultList(results, currency, viewModel)
                }
            }
            Card(Modifier.weight(1f).fillMaxSize()) {
                Column(Modifier.fillMaxSize()) {
                    Column(Modifier.weight(1f).padding(horizontal = 16.dp, vertical = 8.dp)) {
                        CartPanel(state, currency, viewModel)
                    }
                    TotalsPanel(state, currency, viewModel)
                }
            }
        }
    }
}

@Composable
private fun SearchField(query: String, notFound: Boolean, viewModel: SalesViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SearchText(query, notFound, viewModel, Modifier.weight(1f))
        FilledTonalButton(onClick = viewModel::toggleScanner, modifier = Modifier.heightIn(min = 56.dp)) {
            Text(stringResource(if (state.scanning) R.string.scan_close else R.string.scan_open))
        }
    }
    if (state.scanning) {
        CameraScanner(onCode = viewModel::onScanned)
        when {
            state.scannedUnknown != null -> ErrorText(stringResource(R.string.scan_unknown, state.scannedUnknown!!))
            state.lastScannedName != null -> Text(
                stringResource(R.string.scan_added, state.lastScannedName!!),
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun SearchText(query: String, notFound: Boolean, viewModel: SalesViewModel, modifier: Modifier) {
    OutlinedTextField(
        value = query,
        onValueChange = viewModel::onQuery,
        label = { Text(stringResource(R.string.sales_search)) },
        supportingText = if (notFound) {
            { Text(stringResource(R.string.sales_not_found)) }
        } else {
            null
        },
        isError = notFound,
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { viewModel.onSearchSubmit() }, onDone = { viewModel.onSearchSubmit() }),
        modifier = modifier,
    )
}

@Composable
private fun ColumnScope.ResultList(results: List<ProductWithStock>, currency: String?, viewModel: SalesViewModel) {
    if (results.isEmpty()) {
        Text(stringResource(R.string.sales_no_results), modifier = Modifier.padding(vertical = 12.dp))
        return
    }
    LazyColumn(Modifier.weight(1f, fill = false)) {
        items(results, key = { it.product.id.value }) { item ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable { viewModel.add(item) }.padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(item.product.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(R.string.sales_result_detail, item.product.code, Formatters.quantity(item.stock.quantity, item.product.unit)),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Text(Formatters.money(item.product.salePrice, currency), style = MaterialTheme.typography.titleMedium)
            }
            HorizontalDivider()
        }
    }
}

@Composable
private fun ColumnScope.CartPanel(state: SalesUiState, currency: String?, viewModel: SalesViewModel) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.sales_cart, state.itemCount),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.weight(1f),
        )
        if (state.lines.isNotEmpty()) TextButton(onClick = viewModel::clear) { Text(stringResource(R.string.sales_clear)) }
    }
    state.lastSale?.let { sale ->
        Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text(
                    stringResource(R.string.sales_done, sale.number, Formatters.money(sale.total, currency)),
                    style = MaterialTheme.typography.titleMedium,
                )
                state.lastChange?.let { Text(stringResource(R.string.sales_done_change, Formatters.money(it, currency))) }
            }
        }
    }
    if (state.lines.isEmpty()) {
        EmptyState(stringResource(R.string.sales_empty), Modifier.weight(1f))
        return
    }
    LazyColumn(Modifier.weight(1f)) {
        items(state.lines, key = { it.line.productId.value }) { line ->
            CartLine(
                line = line,
                currency = currency,
                error = if (state.errorProductId == line.line.productId) state.error?.message() else null,
                viewModel = viewModel,
            )
            HorizontalDivider()
        }
    }
}

@Composable
private fun CartLine(line: CartLineUi, currency: String?, error: String?, viewModel: SalesViewModel) {
    val product = line.item.product
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(product.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.sales_unit_price, Formatters.money(line.line.unitPrice, currency), product.unit.name.lowercase()),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            IconButton(onClick = { viewModel.remove(product.id) }) {
                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.sales_remove))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = { viewModel.decrement(product.id) }) { Text("−") }
            OutlinedTextField(
                value = line.quantityText,
                onValueChange = { viewModel.onQuantity(product.id, it) },
                singleLine = true,
                isError = line.quantityInvalid,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.width(96.dp),
            )
            FilledTonalButton(onClick = { viewModel.increment(product.id) }) { Text("+") }
            Text(
                Formatters.money(line.line.subtotal, currency),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f).padding(start = 8.dp),
                textAlign = TextAlign.End,
            )
        }
        if (line.quantityInvalid) ErrorText(stringResource(R.string.sales_quantity_invalid))
        if (line.exceedsStock && error == null) {
            Text(
                stringResource(R.string.sales_exceeds_stock, Formatters.quantity(line.item.stock.quantity, product.unit)),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        ErrorText(error)
    }
}

@Composable
private fun TotalsPanel(state: SalesUiState, currency: String?, viewModel: SalesViewModel) {
    Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.sales_total), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                Text(
                    Formatters.money(state.total, currency),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = state.paidText,
                    onValueChange = viewModel::onPaid,
                    label = { Text(stringResource(R.string.sales_paid)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                )
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    state.change?.let {
                        Text(stringResource(R.string.sales_change), style = MaterialTheme.typography.labelLarge)
                        Text(Formatters.money(it, currency), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                    state.missing?.let {
                        Text(stringResource(R.string.sales_missing), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error)
                        Text(Formatters.money(it, currency), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            if (state.errorProductId == null) ErrorText(state.error?.message())
            Button(
                onClick = viewModel::charge,
                enabled = state.canCharge,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            ) {
                Text(
                    stringResource(R.string.sales_charge, Formatters.money(state.total, currency)),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}
