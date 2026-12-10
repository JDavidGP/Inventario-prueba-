package com.inventaux.inventory.feature.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inventaux.inventory.core.ui.R as CoreR
import com.inventaux.inventory.core.ui.adaptive.isCompactWidth
import com.inventaux.inventory.core.ui.component.ErrorText
import com.inventaux.inventory.core.ui.component.FormField
import com.inventaux.inventory.core.ui.component.SectionCard
import com.inventaux.inventory.core.ui.format.generalMessage
import com.inventaux.inventory.core.ui.format.messageFor
import com.inventaux.inventory.core.validation.Field

/** Categorías con prefijo de 3 letras y lista sugerida editable (E2-1). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoriesScreen(viewModel: CategoriesViewModel = hiltViewModel()) {
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val suggestions by viewModel.suggestions.collectAsStateWithLifecycle()
    val form by viewModel.form.collectAsStateWithLifecycle()
    val rename by viewModel.rename.collectAsStateWithLifecycle()

    val listPane: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier) {
            Text(stringResource(R.string.categories_title), style = MaterialTheme.typography.headlineMedium)
            val list = categories
            if (list != null && list.isEmpty()) {
                Text(stringResource(R.string.categories_empty), modifier = Modifier.padding(vertical = 16.dp))
            } else {
                list.orEmpty().forEach { category ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(category.prefix, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(end = 16.dp))
                        Text(category.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        TextButton(onClick = { viewModel.startRename(category) }) { Text(stringResource(R.string.categories_rename)) }
                    }
                    HorizontalDivider()
                }
            }
        }
    }
    val formPane: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SectionCard(stringResource(R.string.categories_new)) {
                FormField(
                    value = form.prefix,
                    onValueChange = viewModel::onPrefix,
                    label = stringResource(CoreR.string.field_category_prefix),
                    error = form.error.messageFor(Field.CATEGORY_PREFIX),
                    supportingText = stringResource(R.string.categories_prefix_hint),
                )
                FormField(
                    value = form.name,
                    onValueChange = viewModel::onName,
                    label = stringResource(CoreR.string.field_category),
                    error = form.error.messageFor(Field.CATEGORY_NAME),
                )
                ErrorText(form.error.generalMessage(setOf(Field.CATEGORY_PREFIX, Field.CATEGORY_NAME)))
                Button(onClick = viewModel::create, enabled = !form.saving, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.categories_add))
                }
            }
            if (suggestions.isNotEmpty()) {
                Text(stringResource(R.string.categories_suggested), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    suggestions.forEach { (prefix, name) ->
                        SuggestionChip(onClick = { viewModel.useSuggestion(prefix, name) }, label = { Text("$prefix · $name") })
                    }
                }
            }
        }
    }

    if (isCompactWidth()) {
        // Teléfono: primero el formulario, después la lista, todo en una columna con desplazamiento.
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            formPane(Modifier.fillMaxWidth())
            listPane(Modifier.fillMaxWidth())
        }
    } else {
        Row(Modifier.fillMaxSize().padding(24.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            listPane(Modifier.weight(1f).verticalScroll(rememberScrollState()))
            formPane(Modifier.weight(1f).verticalScroll(rememberScrollState()))
        }
    }

    rename?.let { state ->
        AlertDialog(
            onDismissRequest = viewModel::cancelRename,
            title = { Text("${state.category.prefix} · ${stringResource(R.string.categories_rename)}") },
            text = {
                FormField(
                    value = state.name,
                    onValueChange = viewModel::onRenameText,
                    label = stringResource(CoreR.string.field_category),
                    error = state.error.messageFor(Field.CATEGORY_NAME),
                )
            },
            confirmButton = { TextButton(onClick = viewModel::confirmRename) { Text(stringResource(CoreR.string.action_save)) } },
            dismissButton = { TextButton(onClick = viewModel::cancelRename) { Text(stringResource(CoreR.string.action_cancel)) } },
        )
    }
}
