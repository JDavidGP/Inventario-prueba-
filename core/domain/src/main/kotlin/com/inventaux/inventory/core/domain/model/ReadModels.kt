package com.inventaux.inventory.core.domain.model

import com.inventaux.inventory.core.engine.InventoryValue
import com.inventaux.inventory.core.engine.LotRotation
import com.inventaux.inventory.core.engine.LotStatus
import com.inventaux.inventory.core.engine.Margin
import com.inventaux.inventory.core.engine.StockAlertKind
import com.inventaux.inventory.core.engine.StockState
import com.inventaux.inventory.core.model.DeviceId
import com.inventaux.inventory.core.model.MeasureUnit
import com.inventaux.inventory.core.model.Money
import com.inventaux.inventory.core.model.Movement
import com.inventaux.inventory.core.model.MovementType
import com.inventaux.inventory.core.model.Product
import com.inventaux.inventory.core.model.ProductId
import com.inventaux.inventory.core.model.Quantity

/** Producto con su categoría y su stock calculado. */
data class ProductWithStock(
    val product: Product,
    val categoryPrefix: String,
    val categoryName: String,
    val stock: StockState,
)

/** Movimiento del historial con los datos que la pantalla necesita mostrar. */
data class MovementEntry(
    val movement: Movement,
    val productName: String,
    val productCode: String,
    val unit: MeasureUnit,
    val deviceLetter: Char,
    val deviceName: String,
    /** true si ya existe un movimiento que corrige a este. */
    val corrected: Boolean,
)

/** Filtros del historial (E4-6). null = sin filtro. */
data class HistoryFilter(
    val from: Long? = null,
    val to: Long? = null,
    val productId: ProductId? = null,
    val type: MovementType? = null,
    val deviceId: DeviceId? = null,
    val limit: Int = 500,
)

data class ProductMargin(val item: ProductWithStock, val margin: Margin)

data class ProductAlert(val item: ProductWithStock, val kind: StockAlertKind)

/** Resumen del inventario (E3-3, E3-5). */
data class InventorySummary(
    val productCount: Int,
    val value: InventoryValue,
    val alerts: List<ProductAlert>,
    val margins: List<ProductMargin>,
)

/** Existencias de un producto repartidas por ubicación, con el seguimiento de cada lote. */
data class ProductLots(
    val storage: Quantity,
    val display: Quantity,
    val lots: List<LotRotation>,
)

/** Una fila de la pantalla de rotación: el producto y sus lotes. */
data class ProductRotation(
    val item: ProductWithStock,
    val lots: ProductLots,
) {
    /** Lotes que ya no se venden bien o que nunca se exhibieron. */
    val problemLots: List<LotRotation>
        get() = lots.lots.filter { it.status == LotStatus.SLOW || it.status == LotStatus.STUCK_IN_STORAGE }

    /** Costo de la mercancía que sigue sin venderse en esos lotes. */
    val tiedCapital: Money
        get() = problemLots.fold(Money.ZERO) { acc, lot -> acc + (lot.tiedCapital ?: Money.ZERO) }
}
