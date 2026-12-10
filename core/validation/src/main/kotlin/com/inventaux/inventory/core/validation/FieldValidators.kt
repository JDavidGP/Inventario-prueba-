package com.inventaux.inventory.core.validation

import com.inventaux.inventory.core.model.MeasureUnit
import com.inventaux.inventory.core.model.Money
import com.inventaux.inventory.core.model.Quantity
import java.math.BigDecimal
import java.text.Normalizer

/** Límites configurables de captura. */
data class InputLimits(
    /** Cantidad máxima por movimiento, en unidades enteras. */
    val maxQuantityUnits: Long = 1_000_000,
    /** Precio o costo máximo, en centavos. */
    val maxMoneyCents: Long = 10_000_000_000,
)

/** Reglas de validación de campos capturados en la interfaz (sección 7.1). */
object FieldValidators {
    private val WHITESPACE = Regex("\\s+")
    private val QUANTITY = Regex("^\\d{1,12}([.,]\\d+)?$")
    private val MONEY = Regex("^\\d{1,13}([.,]\\d+)?$")
    private val LETTERS3 = Regex("^[A-Z]{3}$")

    /** Recorta, une espacios repetidos y normaliza a Unicode NFC. Rechaza caracteres de control. */
    fun text(raw: String, field: Field, min: Int, max: Int): ValidationResult<String> {
        val normalized = Normalizer.normalize(raw, Normalizer.Form.NFC).trim().replace(WHITESPACE, " ")
        if (normalized.isEmpty()) return invalid(ValidationError.Required(field))
        if (normalized.any { Character.isISOControl(it) || Character.getType(it) == Character.FORMAT.toInt() }) {
            return invalid(ValidationError.InvalidCharacters(field))
        }
        val length = normalized.codePointCount(0, normalized.length)
        if (length < min) return invalid(ValidationError.TooShort(field, min))
        if (length > max) return invalid(ValidationError.TooLong(field, max))
        return valid(normalized)
    }

    fun productName(raw: String) = text(raw, Field.PRODUCT_NAME, min = 2, max = 80)
    fun categoryName(raw: String) = text(raw, Field.CATEGORY_NAME, min = 2, max = 40)
    fun businessName(raw: String) = text(raw, Field.BUSINESS_NAME, min = 2, max = 60)
    fun deviceName(raw: String) = text(raw, Field.DEVICE_NAME, min = 2, max = 30)

    /** Nota opcional: vacía = null; máximo 200 caracteres. */
    fun note(raw: String?): ValidationResult<String?> {
        if (raw.isNullOrBlank()) return valid(null)
        return text(raw, Field.NOTE, min = 1, max = 200)
    }

    /** Prefijo de categoría: 3 letras A–Z (se aceptan minúsculas y se convierten). */
    fun categoryPrefix(raw: String): ValidationResult<String> {
        val value = raw.trim().uppercase()
        if (value.isEmpty()) return invalid(ValidationError.Required(Field.CATEGORY_PREFIX))
        if (!LETTERS3.matches(value)) return invalid(ValidationError.InvalidFormat(Field.CATEGORY_PREFIX))
        return valid(value)
    }

    /** Código de moneda ISO 4217: 3 letras. */
    fun currency(raw: String): ValidationResult<String> {
        val value = raw.trim().uppercase()
        if (value.isEmpty()) return invalid(ValidationError.Required(Field.CURRENCY))
        if (!LETTERS3.matches(value)) return invalid(ValidationError.InvalidFormat(Field.CURRENCY))
        return valid(value)
    }

    /**
     * Cantidad capturada (siempre positiva; el signo lo pone el tipo de movimiento).
     * Acepta coma o punto decimal. Decimales solo si la unidad los permite, hasta 3.
     */
    fun quantity(
        raw: String,
        unit: MeasureUnit,
        field: Field = Field.QUANTITY,
        allowZero: Boolean = false,
        limits: InputLimits = InputLimits(),
    ): ValidationResult<Quantity> {
        val text = raw.trim()
        if (text.isEmpty()) return invalid(ValidationError.Required(field))
        if (text.startsWith("-")) return invalid(ValidationError.Negative(field))
        if (!QUANTITY.matches(text)) return invalid(ValidationError.InvalidFormat(field))
        val decimal = BigDecimal(text.replace(',', '.'))
        if (decimal.scale() > 0 && decimal.stripTrailingZeros().scale() > 0) {
            if (!unit.allowsDecimals) return invalid(ValidationError.DecimalsNotAllowed(field))
            if (decimal.stripTrailingZeros().scale() > 3) return invalid(ValidationError.TooManyDecimals(field, 3))
        }
        if (decimal.signum() == 0 && !allowZero) return invalid(ValidationError.MustBePositive(field))
        if (decimal > BigDecimal.valueOf(limits.maxQuantityUnits)) {
            return invalid(ValidationError.TooLarge(field, limits.maxQuantityUnits.toString()))
        }
        return valid(Quantity(decimal.movePointRight(3).longValueExact()))
    }

    /** Importe ≥ 0 con hasta 2 decimales. Acepta coma o punto decimal. */
    fun money(raw: String, field: Field, limits: InputLimits = InputLimits()): ValidationResult<Money> {
        val text = raw.trim()
        if (text.isEmpty()) return invalid(ValidationError.Required(field))
        if (text.startsWith("-")) return invalid(ValidationError.Negative(field))
        if (!MONEY.matches(text)) return invalid(ValidationError.InvalidFormat(field))
        val decimal = BigDecimal(text.replace(',', '.'))
        if (decimal.stripTrailingZeros().scale() > 2) return invalid(ValidationError.TooManyDecimals(field, 2))
        val cents = decimal.movePointRight(2).setScale(0).longValueExact()
        if (cents > limits.maxMoneyCents) return invalid(ValidationError.TooLarge(field, (limits.maxMoneyCents / 100).toString()))
        return valid(Money(cents))
    }
}
