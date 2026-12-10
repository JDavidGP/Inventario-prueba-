package com.inventaux.inventory.core.validation

/** Campo al que se refiere un error, para que la UI lo muestre junto al campo correcto. */
enum class Field {
    BUSINESS_NAME, CURRENCY, DEVICE_NAME, DEVICE_LETTER,
    CATEGORY_PREFIX, CATEGORY_NAME,
    PRODUCT_CODE, BARCODE, PRODUCT_NAME, SALE_PRICE, MIN_STOCK,
    QUANTITY, UNIT_COST, UNIT_PRICE, NOTE, REASON, MOVEMENT, LOCATION, DELIVERY_DATE,
}

/**
 * Errores de validación tipados (docs/ARQUITECTURA.md, sección 7.1).
 * La UI los traduce a mensajes en español con strings.xml; no se usan textos aquí.
 */
sealed interface ValidationError {
    val field: Field

    data class Required(override val field: Field) : ValidationError
    data class TooShort(override val field: Field, val min: Int) : ValidationError
    data class TooLong(override val field: Field, val max: Int) : ValidationError
    data class InvalidCharacters(override val field: Field) : ValidationError
    data class InvalidFormat(override val field: Field) : ValidationError
    data class InvalidCheckDigit(override val field: Field) : ValidationError
    data class MustBePositive(override val field: Field) : ValidationError
    data class Negative(override val field: Field) : ValidationError
    data class TooLarge(override val field: Field, val max: String) : ValidationError
    data class TooManyDecimals(override val field: Field, val max: Int) : ValidationError
    data class DecimalsNotAllowed(override val field: Field) : ValidationError
    data class Duplicate(override val field: Field) : ValidationError
    /** El motivo no corresponde al tipo de movimiento, o el signo de la cantidad no cuadra. */
    data class Inconsistent(override val field: Field) : ValidationError
}

sealed interface ValidationResult<out T> {
    data class Valid<T>(val value: T) : ValidationResult<T>
    data class Invalid(val errors: List<ValidationError>) : ValidationResult<Nothing> {
        constructor(error: ValidationError) : this(listOf(error))

        init {
            require(errors.isNotEmpty()) { "Invalid requiere al menos un error" }
        }
    }

    val valueOrNull: T? get() = (this as? Valid<T>)?.value
    val errorsOrEmpty: List<ValidationError> get() = (this as? Invalid)?.errors.orEmpty()
}

internal fun <T> valid(value: T): ValidationResult<T> = ValidationResult.Valid(value)
internal fun invalid(error: ValidationError): ValidationResult<Nothing> = ValidationResult.Invalid(error)
