package com.ccjd.inventario.core.domain.repository

import com.ccjd.inventario.core.domain.model.HistoryFilter
import com.ccjd.inventario.core.domain.model.MovementEntry
import com.ccjd.inventario.core.engine.StockState
import com.ccjd.inventario.core.model.DeviceId
import com.ccjd.inventario.core.model.Movement
import com.ccjd.inventario.core.model.MovementId
import com.ccjd.inventario.core.model.ProductId
import kotlinx.coroutines.flow.Flow

/**
 * Acceso a los movimientos. La interfaz vive en el dominio y la implementa :core:data
 * (inversión de dependencias): el dominio no conoce Room ni Android.
 */
interface MovementRepository {
    suspend fun movementsFor(productId: ProductId): List<Movement>
    suspend fun byId(id: MovementId): Movement?
    suspend fun lastOfDevice(deviceId: DeviceId): Movement?
    suspend fun correctionOf(id: MovementId): Movement?
    suspend fun hasMovements(productId: ProductId): Boolean

    /** Stock en caché del producto; [StockState.EMPTY] si no tiene movimientos. */
    suspend fun stockOf(productId: ProductId): StockState

    /** Guarda el movimiento y el nuevo stock en una sola transacción. */
    suspend fun append(movement: Movement, newState: StockState)

    /** Guarda varios movimientos con su nuevo stock en una sola transacción: todos o ninguno. */
    suspend fun appendAll(entries: List<Pair<Movement, StockState>>)

    fun observeHistory(filter: HistoryFilter): Flow<List<MovementEntry>>
    suspend fun devicesWithMovements(): List<DeviceId>
    suspend fun movementsOfDevice(deviceId: DeviceId): List<Movement>
}
