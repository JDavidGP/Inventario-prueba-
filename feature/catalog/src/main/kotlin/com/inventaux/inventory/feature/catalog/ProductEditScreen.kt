package com.inventaux.inventory.feature.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inventaux.inventory.core.model.MeasureUnit
import com.inventaux.inventory.core.model.ProductId
import com.inventaux.inventory.core.ui.R as CoreR
import com.inventaux.inventory.core.ui.component.ChoiceChips
import com.inventaux.inventory.core.ui.component.Dropdown
import com.inventaux.inventory.core.ui.component.ErrorText
import com.inventaux.inventory.core.ui.component.FormField
import com.inventaux.inventory.core.ui.format.generalMessage
import com.inventaux.inventory.core.ui.format.labelRes
import com.inventaux.inventory.core.ui.format.messageFor
import com.inventaux.inventory.core.validation.Field

/** Alta y edición de producto (E2-2, E2-3, E2-4, E2-6). El código interno se genera y no cambia. */
@Composable
fun ProductEditScreen(
    onBack: () -> Unit,
    onSaved: (ProductId) -> Unit,
    onOpenCategories: () -> Unit,
    viewModel: ProductEditViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.saved.collect { onSaved(it) } }

    val fields = setOf(Field.PRODUCT_NAME, Field.CATEGORY_NAME, Field.SALE_PRICE, Field.MIN_STOCK, Field.BARCODE)
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 720.dp).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row {
                TextButton(onClick = onBack) { Text(stringResource(CoreR.string.action_back)) }
                Text(
                    stringResource(if (viewModel.isNew) R.string.edit_new_title else R.string.edit_title),
                    style = MaterialTheme.typography.headlineMedium,
                )
            }
            if (!state.loaded) return@Column
            Text(
                state.code?.let { stringResource(R.string.edit_code_fixed, it) } ?: stringResource(R.string.edit_code_generated),
                style = MaterialTheme.typography.bodyMedium,
            )
            val cats = categories
            if (cats != null && cats.isEmpty()) {
                Text(stringResource(R.string.edit_no_categories))
                Button(onClick = onOpenCategories) { Text(stringResource(R.string.edit_go_categories)) }
                return@Column
            }
            FormField(
                value = state.name,
                onValueChange = viewModel::onName,
                label = stringResource(CoreR.string.field_product_name),
                error = state.error.messageFor(Field.PRODUCT_NAME),
            )
            Dropdown(
                label = stringResource(CoreR.string.field_category),
                options = cats.orEmpty(),
                selected = cats?.firstOrNull { it.id == state.categoryId },
                onSelect = viewModel::onCategory,
                optionLabel = { "${it.prefix} · ${it.name}" },
                error = state.error.messageFor(Field.CATEGORY_NAME),
            )
            Text(stringResource(R.string.edit_unit), style = MaterialTheme.typography.labelLarge)
            ChoiceChips(
                options = MeasureUnit.entries,
                selected = state.unit,
                onSelect = viewModel::onUnit,
                label = { stringResource(it.labelRes()) },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                FormField(
                    value = state.salePrice,
                    onValueChange = viewModel::onSalePrice,
                    label = stringResource(CoreR.string.field_sale_price),
                    error = state.error.messageFor(Field.SALE_PRICE),
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier.weight(1f),
                )
                FormField(
                    value = state.minStock,
                    onValueChange = viewModel::onMinStock,
                    label = stringResource(CoreR.string.field_min_stock),
                    error = state.error.messageFor(Field.MIN_STOCK),
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier.weight(1f),
                )
            }
            FormField(
                value = state.barcode,
                onValueChange = viewModel::onBarcode,
                label = stringResource(CoreR.string.field_barcode),
                error = state.error.messageFor(Field.BARCODE),
                supportingText = stringResource(R.string.edit_barcode_hint),
                keyboardType = KeyboardType.Number,
            )
            if (state.barcode.isBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = state.generateBarcode, onCheckedChange = viewModel::onGenerateBarcode)
                    Text(stringResource(R.string.edit_generate_barcode))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = state.sellsFromStorage, onCheckedChange = viewModel::onSellsFromStorage)
                Text(stringResource(R.string.edit_sells_from_storage))
            }
            ErrorText(state.error.generalMessage(fields))
            Button(onClick = viewModel::save, enabled = !state.saving, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(CoreR.string.action_save))
            }
        }
    }
}
