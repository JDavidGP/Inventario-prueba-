package com.inventaux.inventory.feature.catalog

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inventaux.inventory.core.engine.StockAlertKind
import com.inventaux.inventory.core.model.ProductId
import com.inventaux.inventory.core.ui.R as CoreR
import com.inventaux.inventory.core.ui.adaptive.AdaptiveRow
import com.inventaux.inventory.core.ui.component.SectionCard
import com.inventaux.inventory.core.ui.format.Formatters

/** Valor del inventario, ganancia potencial, alertas y márgenes (E3-3, E3-5). */
@Composable
fun SummaryScreen(onOpenProduct: (ProductId) -> Unit, onOpenRotation: () -> Unit, viewModel: SummaryViewModel = hiltViewModel()) {
    val summary by viewModel.summary.collectAsStateWithLifecycle()
    val currency by viewModel.currency.collectAsStateWithLifecycle()
    val s = summary ?: return

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.summary_title), style = MaterialTheme.typography.headlineMedium)
        OutlinedButton(onClick = onOpenRotation, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.summary_open_rotation))
        }
        AdaptiveRow(
            compactColumns = 2,
            items = listOf(
                { m -> Metric(stringResource(R.string.summary_products), s.productCount.toString(), m) },
                { m -> Metric(stringResource(R.string.summary_value_cost), Formatters.money(s.value.atCost, currency), m) },
                { m -> Metric(stringResource(R.string.summary_value_price), Formatters.money(s.value.atSalePrice, currency), m) },
                { m ->
                    Metric(
                        stringResource(R.string.summary_potential),
                        Formatters.money(s.value.atSalePrice - s.value.atCost, currency),
                        m,
                    )
                },
            ),
        )
        AdaptiveRow(
            items = listOf(
                { m ->
                    SectionCard(stringResource(R.string.summary_alerts), m) {
                        if (s.alerts.isEmpty()) Text(stringResource(R.string.summary_no_alerts))
                        s.alerts.forEach { alert ->
                            val p = alert.item.product
                            val label = stringResource(
                                if (alert.kind == StockAlertKind.OUT_OF_STOCK) CoreR.string.badge_out_of_stock else CoreR.string.badge_below_minimum,
                            )
                            Row(Modifier.fillMaxWidth().clickable { onOpenProduct(p.id) }.padding(vertical = 6.dp)) {
                                Text("${p.name} (${p.code})", modifier = Modifier.weight(1f))
                                Text("$label · ${Formatters.quantity(alert.item.stock.quantity, p.unit)}")
                            }
                        }
                    }
                },
                { m ->
                    SectionCard(stringResource(R.string.summary_margins), m) {
                        if (s.margins.isEmpty()) Text(stringResource(R.string.summary_no_margins))
                        s.margins.forEach { row ->
                            val p = row.item.product
                            Column(Modifier.fillMaxWidth().clickable { onOpenProduct(p.id) }.padding(vertical = 6.dp)) {
                                Text("${p.name} (${p.code})", style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    stringResource(
                                        R.string.summary_margin_row,
                                        Formatters.money(p.salePrice, currency),
                                        Formatters.money(row.item.stock.averageCost, currency),
                                        row.margin.percentBasisPoints?.let(Formatters::percent) ?: "—",
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }
                },
            ),
        )
    }
}

@Composable
private fun Metric(label: String, value: String, modifier: Modifier = Modifier) {
    SectionCard(label, modifier) {
        Text(value, style = MaterialTheme.typography.headlineSmall)
    }
}
