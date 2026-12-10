package com.inventaux.inventory.core.engine

import com.inventaux.inventory.core.model.Money
import com.inventaux.inventory.core.model.ProductId
import com.inventaux.inventory.core.model.Quantity

/** Valor del inventario a costo y a precio de venta. */
data class InventoryValue(val atCost: Money, val atSalePrice: Money)

/** Datos de un producto necesarios para valorizarlo. */
data class ValuationItem(
    val productId: ProductId,
    val state: StockState,
    val salePrice: Money,
)

/**
 * Margen de venta.
 * @property absolute precio − costo.
 * @property percentBasisPoints margen sobre el precio, en centésimas de punto (2550 = 25,50 %); null si el precio es 0.
 */
data class Margin(val absolute: Money, val percentBasisPoints: Long?)

/** Política ante salidas que dejarían el stock negativo (D7). */
enum class NegativeStockPolicy {
    /** Al capturar en la tablet: se bloquea. */
    BLOCK,

    /** Movimientos recibidos por sincronización: se aceptan y se marcan para revisión. */
    ALLOW,
}

sealed interface Availability {
    data object Ok : Availability
    data class InsufficientStock(val available: Quantity, val requested: Quantity) : Availability
}

/** Nivel de stock de un producto frente a su mínimo. */
data class StockLevel(
    val productId: ProductId,
    val quantity: Quantity,
    val minStock: Quantity,
)

enum class StockAlertKind { OUT_OF_STOCK, BELOW_MINIMUM }

data class StockAlert(val productId: ProductId, val kind: StockAlertKind, val quantity: Quantity)
