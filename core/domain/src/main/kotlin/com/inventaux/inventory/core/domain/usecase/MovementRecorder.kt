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
import com.inventaux.inventory.core.model.Money
import com.inventaux.inventory.core.model.Movement
import com.inventaux.inventory.core.model.MovementId
import com.inventaux.inventory.core.model.MovementReason
import com.inventaux.inventory.core.model.MovementType
import com.inventaux.inventory.core.model.ProductId
import com.inventaux.inventory.core.model.Quantity
import com.inventaux.inventory.core.validation.MovementHashing
import com.inventaux.inventory.core.validation.MovementRules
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

        val current = movements.stockOf(draft.productId)
        if (draft.quantity.isNegative && (current.quantity + draft.quantity).isNegative) {
            return failure(DomainError.InsufficientStock(available = current.quantity, requested = -draft.quantity))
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
                occurredAt = time.now(),
                correctsId = draft.correctsId,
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
}
