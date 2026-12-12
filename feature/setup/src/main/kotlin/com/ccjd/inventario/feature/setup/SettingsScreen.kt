package com.ccjd.inventario.feature.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ccjd.inventario.core.ui.R as CoreR
import com.ccjd.inventario.core.ui.adaptive.isCompactWidth
import com.ccjd.inventario.core.ui.component.CurrencyPicker
import com.ccjd.inventario.core.ui.component.ErrorText
import com.ccjd.inventario.core.ui.component.FormField
import com.ccjd.inventario.core.ui.component.SectionCard
import com.ccjd.inventario.core.ui.format.generalMessage
import com.ccjd.inventario.core.ui.format.messageFor
import com.ccjd.inventario.core.validation.Field

/** Ajustes del negocio y de esta caja. */
@Composable
fun SettingsScreen(viewModel: SettingsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize().padding(if (isCompactWidth()) 16.dp else 32.dp), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineMedium)
            if (!state.loaded) return@Column
            Text(stringResource(R.string.settings_business, state.businessName), style = MaterialTheme.typography.bodyLarge)
            SectionCard(stringResource(R.string.settings_device_section)) {
                FormField(
                    value = state.deviceName,
                    onValueChange = viewModel::onDeviceName,
                    label = stringResource(CoreR.string.field_device_name),
                    error = state.error.messageFor(Field.DEVICE_NAME),
                    supportingText = stringResource(R.string.settings_device_letter, state.deviceLetter.toString()),
                )
            }
            SectionCard(stringResource(R.string.settings_currency_section)) {
                // La clave reinicia la lista al bloquearse la moneda.
                key(state.currencyLocked) {
                    CurrencyPicker(
                        value = state.currency,
                        onValueChange = viewModel::onCurrency,
                        label = stringResource(CoreR.string.field_currency),
                        error = state.error.messageFor(Field.CURRENCY),
                        supportingText = stringResource(
                            if (state.currencyLocked) R.string.settings_currency_locked else R.string.settings_currency_open,
                        ),
                        enabled = !state.currencyLocked,
                    )
                }
            }
            ErrorText(state.error.generalMessage(setOf(Field.CURRENCY, Field.DEVICE_NAME)))
            if (state.saved) Text(stringResource(R.string.settings_saved), color = MaterialTheme.colorScheme.primary)
            Button(onClick = viewModel::save, enabled = !state.saving, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.settings_save))
            }
        }
    }
}
