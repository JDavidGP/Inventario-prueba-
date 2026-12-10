package com.inventaux.inventory.core.domain.repository

import com.inventaux.inventory.core.model.Movement
import com.inventaux.inventory.core.model.ProductId

/**
 * Acceso a los movimientos. La interfaz vive en el dominio y la implementa :core:data
 * (inversión de dependencias): el dominio no conoce Room ni Android.
 */
interface MovementRepository {
    suspend fun movementsFor(productId: ProductId): List<Movement>
}
