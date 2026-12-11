package com.inventaux.inventory.core.domain.usecase

import com.inventaux.inventory.core.domain.model.DomainError
import com.inventaux.inventory.core.domain.model.Outcome
import com.inventaux.inventory.core.domain.model.failure
import com.inventaux.inventory.core.domain.model.success
import com.inventaux.inventory.core.domain.repository.BusinessRepository
import com.inventaux.inventory.core.domain.repository.IdGenerator
import com.inventaux.inventory.core.domain.repository.MovementRepository
import com.inventaux.inventory.core.domain.repository.ProductRepository
import com.inventaux.inventory.core.domain.repository.TimeProvider
import com.inventaux.inventory.core.engine.InventoryEngine
import com.inventaux.inventory.core.engine.LotEngine
import com.inventaux.inventory.core.model.Money
import com.inventaux.inventory.core.model.Movement
import com.inventaux.inventory.core.model.MovementId
import com.inventaux.inventory.core.model.MovementReason
import com.inventaux.inventory.core.model.MovementType
import com.inventaux.inventory.core.model.ProductId
import com.inventaux.inventory.core.model.Quantity
import com.inventaux.inventory.core.model.StockLocation
import com.inventaux.inventory.core.validation.Field
import com.inventaux.inventory.core.validation.MovementHashing
import com.inventaux.inventory.core.validation.MovementRules
import com.inventaux.inventory.core.validation.ValidationError
import com.inventaux.inventory.core.validation.ValidationResult
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/** Movimiento por registrar, antes de asignarle ID, secuencia y hash. */
internal data class MovementDraft(
    val productId: ProductId,
    val type: MovementType,
    val reason: MovementReason,
    /** Delta con signo, en milésimas. */
    val quantity: Quantity,
    val unitCost: Money? = null,
    val unitPrice: Money? = null,
    val note: String? = null,
    val correctsId: MovementId? = null,
    /** Ubicación: dónde llega una entrada, de dónde sale una salida o a dónde va un traslado. */
    val location: StockLocation? = null,
    /** Fecha de entrega de una entrada (día calendario, medianoche UTC en milisegundos). */
    val deliveredOn: Long? = null,
)

/**
 * Única puerta de escritura de movimientos en esta tablet.
 *
 * Asigna la siguiente secuencia de la tablet, encadena el hash con el movimiento anterior,
 * valida las reglas, bloquea el stock negativo (D7) y guarda movimiento y stock juntos.
 * El candado evita que dos registros simultáneos tomen la misma secuencia.
 */
@Singleton
class MovementRecorder @Inject constructor(
    private val movements: MovementRepository,
    private val products: ProductRepository,
    private val business: BusinessRepository,
    private val ids: IdGenerator,
    private val time: TimeProvider,
) {
    private val lock = Mutex()

    internal suspend fun record(draft: MovementDraft): Outcome<Movement> = lock.withLock {
        val self = business.selfDevice() ?: return failure(DomainError.BusinessNotConfigured)
        val product = products.byId(draft.productId) ?: return failure(DomainError.NotFound)
        if (product.archived && draft.reason != MovementReason.CORRECTION) return failure(DomainError.ProductArchived)

        val now = time.now()
        // Una salida sale de exhibición, o del almacén si el producto se vende directo de ahí.
        val location = draft.location ?: if (draft.type == MovementType.OUT) {
            if (product.sellsFromStorage) StockLocation.STORAGE else StockLocation.DISPLAY
        } else {
            null
        }
        if (draft.deliveredOn != null && draft.deliveredOn > now + MAX_FUTURE_DELIVERY_MS) {
            return failure(DomainError.Invalid(listOf(ValidationError.Inconsistent(Field.DELIVERY_DATE))))
        }

        val current = movements.stockOf(draft.productId)
        if (draft.quantity.isNegative && (current.quantity + draft.quantity).isNegative) {
            return failure(DomainError.InsufficientStock(available = current.quantity, requested = -draft.quantity))
        }
        // Salidas y traslados solo pueden usar lo que hay en su ubicación de origen.
        if (draft.correctsId == null && location != null &&
            (draft.type == MovementType.OUT || draft.type == MovementType.TRANSFER)
        ) {
            val source = if (draft.type == MovementType.OUT) location else other(location)
            val requested = if (draft.type == MovementType.OUT) -draft.quantity else draft.quantity
            val available = LotEngine.replay(movements.movementsFor(draft.productId)).quantityAt(source)
            if (requested > available) return failure(DomainError.InsufficientStockAt(source, available, requested))
        }

        val last = movements.lastOfDevice(self.id)
        val movement = MovementHashing.seal(
            Movement(
                id = MovementId(ids.newId()),
                deviceId = self.id,
                deviceSeq = (last?.deviceSeq ?: 0L) + 1,
                productId = draft.productId,
                type = draft.type,
                reason = draft.reason,
                quantity = draft.quantity,
                unitCost = draft.unitCost,
                unitPrice = draft.unitPrice,
                note = draft.note,
                occurredAt = now,
                correctsId = draft.correctsId,
                location = location,
                deliveredOn = draft.deliveredOn,
                prevHash = last?.hash ?: MovementHashing.GENESIS,
            ),
        )
        when (val check = MovementRules.validate(movement)) {
            is ValidationResult.Invalid -> return failure(DomainError.Invalid(check.errors))
            is ValidationResult.Valid -> Unit
        }

        val lastAt = current.lastMovementAt
        val newState = if (lastAt == null || movement.occurredAt >= lastAt) {
            InventoryEngine.applyMovement(current, movement)
        } else {
            // El reloj retrocedió: se recalcula todo para mantener el orden canónico.
            InventoryEngine.replay(movements.movementsFor(draft.productId) + movement)
        }
        movements.append(movement, newState)
        success(movement)
    }

    private fun other(location: StockLocation) =
        if (location == StockLocation.STORAGE) StockLocation.DISPLAY else StockLocation.STORAGE

    private companion object {
        /** Tolerancia para fechas de entrega: hasta un día adelante por diferencias de zona horaria. */
        const val MAX_FUTURE_DELIVERY_MS = 86_400_000L
    }
}
