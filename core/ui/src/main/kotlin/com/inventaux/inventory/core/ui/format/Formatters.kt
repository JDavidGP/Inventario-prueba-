package com.inventaux.inventory.core.ui.format

import com.inventaux.inventory.core.model.MeasureUnit
import com.inventaux.inventory.core.model.Money
import com.inventaux.inventory.core.model.Quantity
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** Formato de importes, cantidades y fechas según la configuración regional de la tablet. */
object Formatters {
    private fun moneyFormat(): NumberFormat = NumberFormat.getNumberInstance(Locale.getDefault()).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }

    private fun quantityFormat(): NumberFormat = NumberFormat.getNumberInstance(Locale.getDefault()).apply {
        minimumFractionDigits = 0
        maximumFractionDigits = 3
    }

    fun money(money: Money, currency: String? = null): String {
        val amount = moneyFormat().format(BigDecimal.valueOf(money.cents, 2))
        return if (currency.isNullOrBlank()) amount else "$currency $amount"
    }

    fun quantity(quantity: Quantity, unit: MeasureUnit? = null): String {
        val amount = quantityFormat().format(BigDecimal.valueOf(quantity.milli, 3))
        return if (unit == null) amount else "$amount ${unit.name.lowercase()}"
    }

    /** Cantidad con signo explícito para el historial: +10, −3. */
    fun signedQuantity(quantity: Quantity, unit: MeasureUnit): String {
        val sign = if (quantity.milli > 0) "+" else ""
        return sign + quantity(quantity, unit)
    }

    /** Valor para precargar un campo de texto editable (sin separadores de miles). */
    fun moneyInput(money: Money): String = BigDecimal.valueOf(money.cents, 2).stripTrailingZeros().toPlainString()

    fun quantityInput(quantity: Quantity): String = BigDecimal.valueOf(quantity.milli, 3).stripTrailingZeros().toPlainString()

    fun percent(basisPoints: Long): String {
        val format = NumberFormat.getNumberInstance(Locale.getDefault()).apply {
            minimumFractionDigits = 1
            maximumFractionDigits = 1
        }
        return format.format(BigDecimal.valueOf(basisPoints, 2)) + " %"
    }

    /** Fecha de un día calendario guardado como medianoche UTC (fecha de entrega). */
    fun calendarDate(utcMidnightMillis: Long): String =
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
            .withLocale(Locale.getDefault())
            .format(Instant.ofEpochMilli(utcMidnightMillis).atZone(ZoneOffset.UTC))

    /** Fecha local de un instante (inicio de exhibición, agotado). */
    fun date(epochMillis: Long): String =
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
            .withLocale(Locale.getDefault())
            .format(Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()))

    fun dateTime(epochMillis: Long): String =
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT)
            .withLocale(Locale.getDefault())
            .format(Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()))
}
