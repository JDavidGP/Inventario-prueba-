package com.ccjd.inventario.core.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ccjd.inventario.core.ui.R

/** Monedas más usadas por los negocios de la región. Cualquier otra se escribe con su código ISO de 3 letras. */
object Currencies {
    val COMMON: List<Pair<String, String>> = listOf(
        "HNL" to "Lempira",
        "NIO" to "Córdoba",
        "CRC" to "Colón costarricense",
        "GTQ" to "Quetzal",
        "USD" to "Dólar estadounidense",
        "MXN" to "Peso mexicano",
        "DOP" to "Peso dominicano",
        "COP" to "Peso colombiano",
        "PEN" to "Sol peruano",
        "BOB" to "Boliviano",
        "EUR" to "Euro",
    )
    private val CODES = COMMON.map { it.first }.toSet()
    fun isCommon(code: String) = code in CODES
}

/**
 * Elección de moneda: lista con las más comunes y "Otra moneda…" para escribir el código.
 * Desactivado (moneda bloqueada) se muestra como campo de solo lectura.
 */
@Composable
fun CurrencyPicker(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    error: String? = null,
    supportingText: String? = null,
    enabled: Boolean = true,
) {
    if (!enabled) {
        FormField(value = value, onValueChange = {}, label = label, modifier = modifier, supportingText = supportingText, enabled = false)
        return
    }
    val other = stringResource(R.string.currency_other)
    var custom by remember { mutableStateOf(value.isNotEmpty() && !Currencies.isCommon(value)) }
    val options = Currencies.COMMON.map { it.first } + OTHER
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Dropdown(
            label = label,
            options = options,
            selected = if (custom) OTHER else value.takeIf { it.isNotEmpty() },
            onSelect = { code ->
                if (code == OTHER) {
                    custom = true
                    if (Currencies.isCommon(value)) onValueChange("")
                } else {
                    custom = false
                    onValueChange(code)
                }
            },
            optionLabel = { code ->
                if (code == OTHER) other else "$code · ${Currencies.COMMON.first { it.first == code }.second}"
            },
            error = if (custom) null else error,
        )
        if (custom) {
            FormField(
                value = value,
                onValueChange = onValueChange,
                label = stringResource(R.string.currency_other_code),
                error = error,
                supportingText = supportingText,
            )
        } else if (supportingText != null && error == null) {
            Text(supportingText, style = MaterialTheme.typography.bodySmall)
        }
    }
}

private const val OTHER = "*"
