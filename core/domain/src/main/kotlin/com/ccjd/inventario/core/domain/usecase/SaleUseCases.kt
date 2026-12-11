package com.ccjd.inventario.core.domain.usecase

import com.ccjd.inventario.core.domain.model.DomainError
import com.ccjd.inventario.core.domain.model.Outcome
import com.ccjd.inventario.core.domain.model.SaleLine
import com.ccjd.inventario.core.domain.model.SaleMath
import com.ccjd.inventario.core.domain.model.SaleReceipt
import com.ccjd.inventario.core.domain.model.failure
import com.ccjd.inventario.core.domain.model.success
import com.ccjd.inventario.core.domain.repository.BusinessRepository
import com.ccjd.inventario.core.domain.repository.ProductRepository
import com.ccjd.inventario.core.model.MovementReason
import com.ccjd.inventario.core.model.MovementType
import com.ccjd.inventario.core.validation.Field
import com.ccjd.inventario.core.validation.ValidationError
import javax.inject.Inject

/**
 * Registra una venta de uno o varios productos (pantalla Vender).
 *
 * Cada línea se guarda como una salida por venta en el historial, con su precio unitario y la nota
 * "Venta A-12". La salida usa el mismo camino que una salida suelta: sale de exhibición (o del
 * almacén si el producto se vende de ahí), lote más antiguo primero, y se bloquea si no alcanza.
 * Es todo o nada: si una línea no tiene existencias suficientes no se guarda ninguna.
 */
class RegisterSaleUseCase @Inject constructor(
    private val recorder: MovementRecorder,
    private val products: ProductRepository,
    private val business: BusinessRepository,
) {
    suspend operator fun invoke(lines: List<SaleLine>): Outcome<SaleReceipt> {
        if (lines.isEmpty()) return failure(DomainError.EmptySale)
        val merged = merge(lines)
        merged.forEach { line ->
            val errors = buildList {
                if (!line.quantity.isPositive) add(ValidationError.MustBePositive(Field.QUANTITY))
                if (line.unitPrice.cents < 0) add(ValidationError.Negative(Field.UNIT_PRICE))
            }
            if (errors.isNotEmpty()) return failure(DomainError.LineFailed(line.productId, DomainError.Invalid(errors)))
        }
        val self = business.selfDevice() ?: return failure(DomainError.BusinessNotConfigured)
        val number = "${self.letter}-${products.nextSequence("SALE:${self.letter}")}"
        val drafts = merged.map { line ->
            MovementDraft(
                productId = line.productId,
                type = MovementType.OUT,
                reason = MovementReason.SALE,
                quantity = -line.quantity,
                unitPrice = line.unitPrice,
                note = "Venta $number",
            )
        }
        return when (val result = recorder.recordAll(drafts)) {
            is Outcome.Failure -> result
            is Outcome.Success -> success(
                SaleReceipt(number, merged, SaleMath.total(merged), result.value.first().occurredAt),
            )
        }
    }

    /** Junta líneas repetidas del mismo producto (se conserva el precio de la primera). */
    private fun merge(lines: List<SaleLine>): List<SaleLine> =
        lines.groupBy { it.productId }.map { (_, group) ->
            group.first().copy(quantity = group.drop(1).fold(group.first().quantity) { acc, l -> acc + l.quantity })
        }
}
