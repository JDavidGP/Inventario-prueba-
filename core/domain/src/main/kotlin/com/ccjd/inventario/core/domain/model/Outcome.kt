package com.ccjd.inventario.core.domain.model

import com.ccjd.inventario.core.model.ProductId
import com.ccjd.inventario.core.model.Quantity
import com.ccjd.inventario.core.model.StockLocation
import com.ccjd.inventario.core.validation.ValidationError
import com.ccjd.inventario.core.validation.ValidationResult

/** Resultado de un caso de uso que puede fallar por una regla de negocio. */
sealed interface Outcome<out T> {
    data class Success<T>(val value: T) : Outcome<T>
    data class Failure(val error: DomainError) : Outcome<Nothing>
}

/** Errores de negocio. La UI los traduce a mensajes en español. */
sealed interface DomainError {
    data class Invalid(val errors: List<ValidationError>) : DomainError
    data object BusinessNotConfigured : DomainError
    data object AlreadyConfigured : DomainError
    data object NotFound : DomainError
    data object ProductArchived : DomainError
    data class InsufficientStock(val available: Quantity, val requested: Quantity) : DomainError
    /** No hay suficiente mercancía en esa ubicación (almacén o exhibición). */
    data class InsufficientStockAt(val location: StockLocation, val available: Quantity, val requested: Quantity) : DomainError
    data object AlreadyCorrected : DomainError
    data object CannotCorrectCorrection : DomainError
    /** No se puede cambiar la unidad de un producto que ya tiene movimientos. */
    data object UnitLocked : DomainError
    /** El código de barras interno solo admite tablets A–J (0–9). */
    data object InternalBarcodeUnavailable : DomainError
    /** Se agotaron las secuencias de código para el prefijo en esta tablet. */
    data object CodeSequenceExhausted : DomainError
    /** Falló una línea de una operación con varios productos (una venta); no se guardó ninguna. */
    data class LineFailed(val productId: ProductId, val cause: DomainError) : DomainError
    /** Una venta necesita al menos un producto. */
    data object EmptySale : DomainError
}

internal fun <T> success(value: T): Outcome<T> = Outcome.Success(value)
internal fun failure(error: DomainError): Outcome<Nothing> = Outcome.Failure(error)
internal fun invalid(vararg errors: ValidationError): Outcome<Nothing> = failure(DomainError.Invalid(errors.toList()))

/** Junta los errores de varias validaciones; null si todas pasaron. */
internal fun collectErrors(vararg results: ValidationResult<*>): DomainError.Invalid? {
    val errors = results.flatMap { it.errorsOrEmpty }
    return if (errors.isEmpty()) null else DomainError.Invalid(errors)
}
