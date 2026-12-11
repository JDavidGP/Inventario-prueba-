package com.ccjd.inventario.core.domain.usecase

import com.ccjd.inventario.core.domain.model.InventorySummary
import com.ccjd.inventario.core.domain.model.ProductAlert
import com.ccjd.inventario.core.domain.model.ProductMargin
import com.ccjd.inventario.core.domain.repository.ProductRepository
import com.ccjd.inventario.core.engine.InventoryEngine
import com.ccjd.inventario.core.engine.StockLevel
import com.ccjd.inventario.core.engine.ValuationItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/** Valor del inventario, margen por producto y alertas de agotados o bajo mínimo (E3-3, E3-5). */
class ObserveInventorySummaryUseCase @Inject constructor(private val products: ProductRepository) {
    operator fun invoke(): Flow<InventorySummary> = products.observeProducts(query = "", includeArchived = false).map { items ->
        val byId = items.associateBy { it.product.id }
        val value = InventoryEngine.inventoryValue(
            items.map { ValuationItem(it.product.id, it.stock, it.product.salePrice) },
        )
        val alerts = InventoryEngine.belowMinimum(items.map { StockLevel(it.product.id, it.stock.quantity, it.product.minStock) })
            .map { ProductAlert(byId.getValue(it.productId), it.kind) }
        val margins = items
            .filter { it.stock.lastMovementAt != null }
            .map { ProductMargin(it, InventoryEngine.margin(it.product.salePrice, it.stock.averageCost)) }
            .sortedBy { it.margin.percentBasisPoints ?: Long.MIN_VALUE }
        InventorySummary(productCount = items.size, value = value, alerts = alerts, margins = margins)
    }
}
