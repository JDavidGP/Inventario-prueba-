package com.inventaux.inventory.core.domain.usecase

import com.inventaux.inventory.core.domain.repository.MovementRepository
import com.inventaux.inventory.core.engine.InventoryEngine
import com.inventaux.inventory.core.engine.StockState
import com.inventaux.inventory.core.model.ProductId
import javax.inject.Inject

/** Calcula el estado de stock de un producto a partir de su historial de movimientos. */
class GetStockUseCase @Inject constructor(
    private val movements: MovementRepository,
) {
    suspend operator fun invoke(productId: ProductId): StockState =
        InventoryEngine.replay(movements.movementsFor(productId))
}
