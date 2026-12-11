package com.ccjd.inventario.core.domain.usecase

import com.ccjd.inventario.core.domain.model.ProductLots
import com.ccjd.inventario.core.domain.model.ProductRotation
import com.ccjd.inventario.core.domain.repository.MovementRepository
import com.ccjd.inventario.core.domain.repository.ProductRepository
import com.ccjd.inventario.core.domain.repository.TimeProvider
import com.ccjd.inventario.core.engine.LotEngine
import com.ccjd.inventario.core.engine.RotationAnalyzer
import com.ccjd.inventario.core.engine.RotationPolicy
import com.ccjd.inventario.core.model.ProductId
import com.ccjd.inventario.core.model.StockLocation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/** Existencias de un producto en almacén y exhibición, con sus lotes y fechas (E3-6). */
class ObserveProductLotsUseCase @Inject constructor(
    private val products: ProductRepository,
    private val movements: MovementRepository,
    private val time: TimeProvider,
) {
    operator fun invoke(productId: ProductId, policy: RotationPolicy = RotationPolicy()): Flow<ProductLots> =
        products.observeProduct(productId).map { lotsOf(productId, policy) }

    internal suspend fun lotsOf(productId: ProductId, policy: RotationPolicy): ProductLots {
        val ledger = LotEngine.replay(movements.movementsFor(productId))
        return ProductLots(
            storage = ledger.quantityAt(StockLocation.STORAGE),
            display = ledger.quantityAt(StockLocation.DISPLAY),
            lots = RotationAnalyzer.analyze(ledger, time.now(), policy),
        )
    }
}

/** Rotación de todos los productos activos: qué se vende y qué no se mueve (E10-4). */
class ObserveRotationUseCase @Inject constructor(
    private val products: ProductRepository,
    private val movements: MovementRepository,
    private val time: TimeProvider,
) {
    operator fun invoke(policy: RotationPolicy = RotationPolicy()): Flow<List<ProductRotation>> =
        products.observeProducts("", includeArchived = false).map { list ->
            val now = time.now()
            list.mapNotNull { item ->
                val ledger = LotEngine.replay(movements.movementsFor(item.product.id))
                if (ledger.lots.isEmpty()) {
                    null
                } else {
                    ProductRotation(
                        item = item,
                        lots = ProductLots(
                            storage = ledger.quantityAt(StockLocation.STORAGE),
                            display = ledger.quantityAt(StockLocation.DISPLAY),
                            lots = RotationAnalyzer.analyze(ledger, now, policy),
                        ),
                    )
                }
            }
        }
}
