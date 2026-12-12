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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ccjd.inventario.core.ui.R as CoreR
import com.ccjd.inventario.core.ui.component.CurrencyPicker
import com.ccjd.inventario.core.ui.component.ErrorText
import com.ccjd.inventario.core.ui.component.FormField
import com.ccjd.inventario.core.ui.format.generalMessage
import com.ccjd.inventario.core.ui.format.messageFor
import com.ccjd.inventario.core.validation.Field

/** Primera apertura: crea el negocio y registra esta tablet (E1-1, E1-2). */
@Composable
fun SetupScreen(viewModel: SetupViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val defaultDevice = stringResource(R.string.setup_device_default)
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(R.string.setup_title), style = MaterialTheme.typography.headlineMedium)
            Text(stringResource(R.string.setup_intro), style = MaterialTheme.typography.bodyLarge)
            FormField(
                value = state.businessName,
                onValueChange = viewModel::onBusinessName,
                label = stringResource(CoreR.string.field_business_name),
                error = state.error.messageFor(Field.BUSINESS_NAME),
            )
            CurrencyPicker(
                value = state.currency,
                onValueChange = viewModel::onCurrency,
                label = stringResource(CoreR.string.field_currency),
                error = state.error.messageFor(Field.CURRENCY),
                supportingText = stringResource(R.string.setup_currency_hint),
            )
            FormField(
                value = state.deviceName ?: defaultDevice,
                onValueChange = viewModel::onDeviceName,
                label = stringResource(CoreR.string.field_device_name),
                error = state.error.messageFor(Field.DEVICE_NAME),
                supportingText = stringResource(R.string.setup_device_hint),
            )
            ErrorText(state.error.generalMessage(setOf(Field.BUSINESS_NAME, Field.CURRENCY, Field.DEVICE_NAME)))
            Button(onClick = { viewModel.create(defaultDevice) }, enabled = !state.saving, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.setup_create))
            }
        }
    }
}
