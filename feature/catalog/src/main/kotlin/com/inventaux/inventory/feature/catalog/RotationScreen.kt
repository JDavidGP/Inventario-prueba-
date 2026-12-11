package com.inventaux.inventory.feature.catalog

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inventaux.inventory.core.domain.model.ProductRotation
import com.inventaux.inventory.core.engine.LotStatus
import com.inventaux.inventory.core.model.Money
import com.inventaux.inventory.core.model.ProductId
import com.inventaux.inventory.core.ui.R as CoreR
import com.inventaux.inventory.core.ui.adaptive.isCompactWidth
import com.inventaux.inventory.core.ui.component.EmptyState
import com.inventaux.inventory.core.ui.component.SectionCard
import com.inventaux.inventory.core.ui.format.Formatters

/**
 * Rotación (E10-4): lo que no se mueve, para decidir qué liquidar y dónde poner dinero nuevo,
 * y lo que sí se vende, con cuánto tarda cada lote en agotarse.
 */
@Composable
fun RotationScreen(
    onBack: () -> Unit,
    onOpenProduct: (ProductId) -> Unit,
    viewModel: RotationViewModel = hiltViewModel(),
) {
    val products by viewModel.products.collectAsStateWithLifecycle()
    val currency by viewModel.currency.collectAsStateWithLifecycle()
    val list = products ?: return

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(if (isCompactWidth()) 16.dp else 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        TextButton(onClick = onBack) { Text(stringResource(CoreR.string.action_back)) }
        Text(stringResource(R.string.rotation_title), style = MaterialTheme.typography.headlineMedium)
        Text(stringResource(R.string.rotation_help), style = MaterialTheme.typography.bodyMedium)
        if (list.isEmpty()) {
            EmptyState(stringResource(R.string.rotation_empty))
            return@Column
        }

        val slow = list.filter { it.problemLots.isNotEmpty() }.sortedByDescending { it.tiedCapital.cents }
        val tied = slow.fold(Money.ZERO) { acc, row -> acc + row.tiedCapital }
        SectionCard(stringResource(R.string.rotation_slow_title)) {
            if (slow.isEmpty()) {
                Text(stringResource(R.string.rotation_slow_empty))
            } else {
                Text(
                    stringResource(R.string.rotation_tied, Formatters.money(tied, currency)),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.error,
                )
                slow.forEach { row -> ProductBlock(row, currency, onOpenProduct, onlyProblems = true) }
            }
        }

        val selling = list.filter { row -> row.lots.lots.any { it.status == LotStatus.SELLING || it.status == LotStatus.SOLD_OUT } }
            .sortedByDescending { row -> row.lots.lots.sumOf { it.soldMilliPerDay } }
        SectionCard(stringResource(R.string.rotation_selling_title)) {
            if (selling.isEmpty()) Text(stringResource(R.string.rotation_selling_empty))
            selling.forEach { row -> ProductBlock(row, currency, onOpenProduct, onlyProblems = false) }
        }
    }
}

@Composable
private fun ProductBlock(
    row: ProductRotation,
    currency: String?,
    onOpenProduct: (ProductId) -> Unit,
    onlyProblems: Boolean,
) {
    val unit = row.item.product.unit
    Column(
        Modifier.fillMaxWidth().clickable { onOpenProduct(row.item.product.id) }.padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text("${row.item.product.name} (${row.item.product.code})", style = MaterialTheme.typography.titleMedium)
        if (onlyProblems) {
            Text(stringResource(R.string.rotation_product_tied, Formatters.money(row.tiedCapital, currency)), style = MaterialTheme.typography.bodyMedium)
        }
        val shown = if (onlyProblems) {
            row.lots.lots.filter { it.status == LotStatus.SLOW || it.status == LotStatus.STUCK_IN_STORAGE }
        } else {
            row.lots.lots.filter { it.status == LotStatus.SELLING || it.status == LotStatus.SOLD_OUT }
        }
        shown.forEach { lot ->
            LotRow(lot, unit)
            if (!onlyProblems && lot.soldMilliPerDay > 0) {
                Text(
                    stringResource(R.string.rotation_rate, Formatters.quantity(com.inventaux.inventory.core.model.Quantity(lot.soldMilliPerDay), unit)),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}
