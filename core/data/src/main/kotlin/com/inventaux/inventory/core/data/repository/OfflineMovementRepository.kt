package com.inventaux.inventory.core.data.repository

import com.inventaux.inventory.core.database.dao.MovementDao
import com.inventaux.inventory.core.domain.repository.MovementRepository
import com.inventaux.inventory.core.model.Movement
import com.inventaux.inventory.core.model.ProductId
import javax.inject.Inject

/** Implementación local (Room) de [MovementRepository]. */
internal class OfflineMovementRepository @Inject constructor(
    private val dao: MovementDao,
) : MovementRepository {
    override suspend fun movementsFor(productId: ProductId): List<Movement> =
        dao.forProduct(productId.value).map { it.toModel() }
}
