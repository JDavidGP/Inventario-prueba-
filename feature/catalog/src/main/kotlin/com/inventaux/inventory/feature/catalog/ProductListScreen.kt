package com.inventaux.inventory.feature.catalog

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inventaux.inventory.core.domain.model.ProductWithStock
import com.inventaux.inventory.core.model.ProductId
import com.inventaux.inventory.core.ui.R as CoreR
import com.inventaux.inventory.core.ui.adaptive.isCompactWidth
import com.inventaux.inventory.core.ui.component.EmptyState
import com.inventaux.inventory.core.ui.component.StatusBadge
import com.inventaux.inventory.core.ui.format.Formatters

/** Lista y búsqueda de productos (E2-5). Un lector USB o Bluetooth escribe en el buscador como un teclado. */
@Composable
fun ProductListScreen(
    onOpenProduct: (ProductId) -> Unit,
    onNewProduct: () -> Unit,
    viewModel: ProductListViewModel = hiltViewModel(),
) {
    val query by viewModel.query.collectAsStateWithLifecycle()
    val includeArchived by viewModel.includeArchived.collectAsStateWithLifecycle()
    val products by viewModel.products.collectAsStateWithLifecycle()
    val currency by viewModel.currency.collectAsStateWithLifecycle()

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onNewProduct,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.products_new)) },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = if (isCompactWidth()) 16.dp else 24.dp, vertical = 16.dp)) {
            Text(stringResource(R.string.products_title), style = MaterialTheme.typography.headlineMedium)
            OutlinedTextField(
                value = query,
                onValueChange = viewModel::onQuery,
                label = { Text(stringResource(R.string.products_search)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Switch(checked = includeArchived, onCheckedChange = viewModel::onIncludeArchived)
                Text(stringResource(R.string.products_show_archived))
            }
            val list = products
            when {
                list == null -> Unit
                list.isEmpty() && query.isBlank() -> EmptyState(stringResource(R.string.products_empty))
                list.isEmpty() -> EmptyState(stringResource(R.string.products_no_results))
                else -> LazyColumn(Modifier.fillMaxSize()) {
                    items(list, key = { it.product.id.value }) { item ->
                        ProductRow(item, currency, onClick = { onOpenProduct(item.product.id) })
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun ProductRow(item: ProductWithStock, currency: String?, onClick: () -> Unit) {
    val p = item.product
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(p.name, style = MaterialTheme.typography.titleMedium)
            Text("${p.code} · ${item.categoryName}" + (p.barcode?.let { " · $it" } ?: ""), style = MaterialTheme.typography.bodyMedium)
        }
        ProductBadges(item)
        Column(horizontalAlignment = Alignment.End) {
            Text(stringResource(R.string.products_stock, Formatters.quantity(item.stock.quantity, p.unit)), style = MaterialTheme.typography.titleMedium)
            Text(Formatters.money(p.salePrice, currency), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
internal fun ProductBadges(item: ProductWithStock) {
    val qty = item.stock.quantity
    when {
        item.product.archived -> StatusBadge(stringResource(CoreR.string.badge_archived), MaterialTheme.colorScheme.onSurfaceVariant)
        qty.milli <= 0 -> StatusBadge(stringResource(CoreR.string.badge_out_of_stock))
        item.product.minStock.isPositive && qty <= item.product.minStock ->
            StatusBadge(stringResource(CoreR.string.badge_below_minimum), MaterialTheme.colorScheme.tertiary)
    }
}
