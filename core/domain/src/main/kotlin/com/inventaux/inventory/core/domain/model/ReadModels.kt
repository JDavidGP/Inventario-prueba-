package com.inventaux.inventory.core.domain.model

import com.inventaux.inventory.core.engine.InventoryValue
import com.inventaux.inventory.core.engine.Margin
import com.inventaux.inventory.core.engine.StockAlertKind
import com.inventaux.inventory.core.engine.StockState
import com.inventaux.inventory.core.model.DeviceId
import com.inventaux.inventory.core.model.MeasureUnit
import com.inventaux.inventory.core.model.Movement
import com.inventaux.inventory.core.model.MovementType
import com.inventaux.inventory.core.model.Product
import com.inventaux.inventory.core.model.ProductId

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
