package com.inventaux.inventory.core.domain.usecase

import com.inventaux.inventory.core.domain.model.DomainError
import com.inventaux.inventory.core.domain.model.HistoryFilter
import com.inventaux.inventory.core.domain.model.MovementEntry
import com.inventaux.inventory.core.domain.model.Outcome
import com.inventaux.inventory.core.domain.model.failure
import com.inventaux.inventory.core.domain.model.invalid
import com.inventaux.inventory.core.domain.model.success
import com.inventaux.inventory.core.domain.repository.BusinessRepository
import com.inventaux.inventory.core.domain.repository.MovementRepository
import com.inventaux.inventory.core.engine.InventoryEngine
import com.inventaux.inventory.core.engine.LotEngine
import com.inventaux.inventory.core.model.Device
import com.inventaux.inventory.core.model.Money
import com.inventaux.inventory.core.model.Movement
import com.inventaux.inventory.core.model.MovementId
import com.inventaux.inventory.core.model.MovementReason
import com.inventaux.inventory.core.model.MovementType
import com.inventaux.inventory.core.model.ProductId
import com.inventaux.inventory.core.model.Quantity
import com.inventaux.inventory.core.model.StockLocation
import com.inventaux.inventory.core.validation.Field
import com.inventaux.inventory.core.validation.FieldValidators
import com.inventaux.inventory.core.validation.MovementHashing
import com.inventaux.inventory.core.validation.ValidationError
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/**
 * Entrada de mercadería (E4-1): compra con costo unitario o devolución. Crea un lote en el almacén.
 * [deliveredOn] es la fecha de entrega (día calendario, medianoche UTC); null = hoy.
 * [arriveAt] es el almacén, salvo que la mercancía se ponga de una vez en exhibición.
 */
class RegisterEntryUseCase @Inject constructor(private val recorder: MovementRecorder) {
    suspend operator fun invoke(
        productId: ProductId,
        quantity: Quantity,
        reason: MovementReason,
        unitCost: Money?,
        note: String? = null,
        deliveredOn: Long? = null,
        arriveAt: StockLocation = StockLocation.STORAGE,
    ): Outcome<Movement> {
        if (reason !in setOf(MovementReason.PURCHASE, MovementReason.RETURN)) return invalid(ValidationError.Inconsistent(Field.REASON))
        if (!quantity.isPositive) return invalid(ValidationError.MustBePositive(Field.QUANTITY))
        val cleanNote = FieldValidators.note(note)
        cleanNote.errorsOrEmpty.takeIf { it.isNotEmpty() }?.let { return failure(DomainError.Invalid(it)) }
        return recorder.record(
            MovementDraft(
                productId, MovementType.IN, reason, quantity,
                unitCost = unitCost, note = cleanNote.valueOrNull,
                location = arriveAt, deliveredOn = deliveredOn,
            ),
        )
    }
}

/**
 * Traslado de mercancía entre almacén y exhibición. Mueve cantidad del lote más antiguo primero;
 * no cambia el stock total. [to] es el destino.
 */
class TransferStockUseCase @Inject constructor(private val recorder: MovementRecorder) {
    suspend operator fun invoke(
        productId: ProductId,
        quantity: Quantity,
        to: StockLocation,
        note: String? = null,
    ): Outcome<Movement> {
        if (!quantity.isPositive) return invalid(ValidationError.MustBePositive(Field.QUANTITY))
        val cleanNote = FieldValidators.note(note)
        cleanNote.errorsOrEmpty.takeIf { it.isNotEmpty() }?.let { return failure(DomainError.Invalid(it)) }
        return recorder.record(
            MovementDraft(productId, MovementType.TRANSFER, MovementReason.RELOCATE, quantity, note = cleanNote.valueOrNull, location = to),
        )
    }
}

/** Salida de mercadería (E4-2, E4-3): venta con precio o merma. Bloquea si no hay stock suficiente. */
class RegisterExitUseCase @Inject constructor(private val recorder: MovementRecorder) {
    suspend operator fun invoke(
        productId: ProductId,
        quantity: Quantity,
        reason: MovementReason,
        unitPrice: Money?,
        note: String? = null,
    ): Outcome<Movement> {
        if (reason !in setOf(MovementReason.SALE, MovementReason.LOSS)) return invalid(ValidationError.Inconsistent(Field.REASON))
        if (!quantity.isPositive) return invalid(ValidationError.MustBePositive(Field.QUANTITY))
        val cleanNote = FieldValidators.note(note)
        cleanNote.errorsOrEmpty.takeIf { it.isNotEmpty() }?.let { return failure(DomainError.Invalid(it)) }
        return recorder.record(
            MovementDraft(productId, MovementType.OUT, reason, -quantity, unitPrice = unitPrice, note = cleanNote.valueOrNull),
        )
    }
}

/**
 * Conteo físico (E3-4): registra un ajuste por la diferencia con lo calculado en [location] (almacén o exhibición).
 * Devuelve null si el conteo coincide y no hace falta ajuste.
 */
class CountStockUseCase @Inject constructor(
    private val movements: MovementRepository,
    private val recorder: MovementRecorder,
) {
    suspend operator fun invoke(
        productId: ProductId,
        counted: Quantity,
        location: StockLocation,
        note: String? = null,
    ): Outcome<Movement?> {
        if (counted.isNegative) return invalid(ValidationError.Negative(Field.QUANTITY))
        val cleanNote = FieldValidators.note(note)
        cleanNote.errorsOrEmpty.takeIf { it.isNotEmpty() }?.let { return failure(DomainError.Invalid(it)) }
        val current = LotEngine.replay(movements.movementsFor(productId)).quantityAt(location)
        val delta = InventoryEngine.adjustmentFor(counted, current) ?: return success(null)
        return recorder.record(
            MovementDraft(productId, MovementType.ADJ, MovementReason.COUNT, delta, note = cleanNote.valueOrNull, location = location),
        )
    }
}

/**
 * Corrige un movimiento equivocado con uno compensatorio, sin borrar el original (E4-4).
 * Cada movimiento se corrige una sola vez y una corrección no se corrige.
 * Nota: corregir una entrada no recalcula el costo promedio previo (limitación conocida del promedio ponderado).
 */
class CorrectMovementUseCase @Inject constructor(
    private val movements: MovementRepository,
    private val recorder: MovementRecorder,
) {
    suspend operator fun invoke(movementId: MovementId, note: String? = null): Outcome<Movement> {
        val original = movements.byId(movementId) ?: return failure(DomainError.NotFound)
        if (original.reason == MovementReason.CORRECTION) return failure(DomainError.CannotCorrectCorrection)
        if (movements.correctionOf(movementId) != null) return failure(DomainError.AlreadyCorrected)
        val cleanNote = FieldValidators.note(note)
        cleanNote.errorsOrEmpty.takeIf { it.isNotEmpty() }?.let { return failure(DomainError.Invalid(it)) }
        // Un traslado se corrige con el traslado contrario; lo demás, con un ajuste de signo opuesto.
        val isTransfer = original.type == MovementType.TRANSFER
        return recorder.record(
            MovementDraft(
                productId = original.productId,
                type = if (isTransfer) MovementType.TRANSFER else MovementType.ADJ,
                reason = MovementReason.CORRECTION,
                quantity = if (isTransfer) original.quantity else -original.quantity,
                note = cleanNote.valueOrNull,
                correctsId = original.id,
                location = if (isTransfer) {
                    if (original.location == StockLocation.DISPLAY) StockLocation.STORAGE else StockLocation.DISPLAY
                } else {
                    original.location
                },
            ),
        )
    }
}

/** Historial con filtros (E4-5, E4-6). */
class ObserveHistoryUseCase @Inject constructor(private val movements: MovementRepository) {
    operator fun invoke(filter: HistoryFilter = HistoryFilter()): Flow<List<MovementEntry>> = movements.observeHistory(filter)
}

class ObserveDevicesUseCase @Inject constructor(private val business: BusinessRepository) {
    operator fun invoke(): Flow<List<Device>> = business.observeDevices()
}

/** Verifica la cadena de hashes de cada tablet (E5-5). Lista vacía = sin alteraciones. */
class VerifyIntegrityUseCase @Inject constructor(private val movements: MovementRepository) {
    suspend operator fun invoke(): List<MovementHashing.ChainProblem> =
        movements.devicesWithMovements().flatMap { device -> MovementHashing.verifyChain(movements.movementsOfDevice(device)) }
}
