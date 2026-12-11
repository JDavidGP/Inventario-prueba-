package com.ccjd.inventario.core.domain.model

import com.ccjd.inventario.core.model.Money
import com.ccjd.inventario.core.model.ProductId
import com.ccjd.inventario.core.model.Quantity
import java.math.BigDecimal
import java.math.RoundingMode

/** Una línea del carrito de venta: producto, cantidad vendida y precio unitario. */
data class SaleLine(
    val productId: ProductId,
    val quantity: Quantity,
    val unitPrice: Money,
) {
    /** Subtotal de la línea: cantidad × precio, redondeado al centavo (medio hacia arriba). */
    val subtotal: Money get() = SaleMath.lineTotal(quantity, unitPrice)
}

/** Cálculos de la venta en enteros (centavos y milésimas), sin coma flotante. */
object SaleMath {
    fun lineTotal(quantity: Quantity, unitPrice: Money): Money {
        val cents = BigDecimal.valueOf(quantity.milli)
            .multiply(BigDecimal.valueOf(unitPrice.cents))
            .divide(BigDecimal.valueOf(Quantity.SCALE), 0, RoundingMode.HALF_UP)
        return Money(cents.longValueExact())
    }

    fun total(lines: List<SaleLine>): Money = lines.fold(Money.ZERO) { acc, line -> acc + line.subtotal }

    /** Vuelto a entregar; null si el pago no alcanza. */
    fun change(total: Money, paid: Money): Money? = if (paid >= total) paid - total else null
}

/**
 * Carrito de una venta (inmutable). Cada producto aparece una sola vez: agregar uno que ya está
 * suma la cantidad a su línea. El orden de las líneas es el orden en que se agregaron.
 */
data class Cart(val lines: List<SaleLine> = emptyList()) {
    val total: Money get() = SaleMath.total(lines)
    val isEmpty: Boolean get() = lines.isEmpty()

    fun add(productId: ProductId, quantity: Quantity, unitPrice: Money): Cart {
        val existing = lines.firstOrNull { it.productId == productId }
            ?: return Cart(lines + SaleLine(productId, quantity, unitPrice))
        return setQuantity(productId, existing.quantity + quantity)
    }

    fun setQuantity(productId: ProductId, quantity: Quantity): Cart =
        Cart(lines.map { if (it.productId == productId) it.copy(quantity = quantity) else it })

    fun setPrice(productId: ProductId, unitPrice: Money): Cart =
        Cart(lines.map { if (it.productId == productId) it.copy(unitPrice = unitPrice) else it })

    fun remove(productId: ProductId): Cart = Cart(lines.filterNot { it.productId == productId })

    fun clear(): Cart = Cart()
}

/** Venta registrada: número (letra de la tablet + consecutivo, p. ej. A-12), líneas y total. */
data class SaleReceipt(
    val number: String,
    val lines: List<SaleLine>,
    val total: Money,
    val occurredAt: Long,
)
