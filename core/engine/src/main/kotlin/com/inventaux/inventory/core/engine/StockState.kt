package com.inventaux.inventory.core.engine

import com.inventaux.inventory.core.model.Money
import com.inventaux.inventory.core.model.Quantity

/**
 * Estado calculado del inventario de un producto (equivale a la caché `product_stock`).
 *
 * @property quantity stock actual en milésimas; puede ser negativo tras una sincronización.
 * @property averageCost costo promedio ponderado por unidad entera, en centavos.
 * @property lastMovementAt fecha del movimiento más reciente aplicado, o null si no hay.
 */
data class StockState(
    val quantity: Quantity,
    val averageCost: Money,
    val lastMovementAt: Long?,
) {
    companion object {
        val EMPTY = StockState(Quantity.ZERO, Money.ZERO, null)
    }
}
