package com.inventaux.inventory.core.domain.repository

import com.inventaux.inventory.core.domain.model.ProductWithStock
import com.inventaux.inventory.core.model.Product
import com.inventaux.inventory.core.model.ProductId
import kotlinx.coroutines.flow.Flow

interface ProductRepository {
    /**
     * Productos que coinciden con [query] en nombre, código (con o sin guiones) o código de barras.
     * Consulta vacía = todos.
     */
    fun observeProducts(query: String, includeArchived: Boolean): Flow<List<ProductWithStock>>
    fun observeProduct(id: ProductId): Flow<ProductWithStock?>
    suspend fun byId(id: ProductId): Product?
    suspend fun byCode(code: String): Product?
    suspend fun byBarcode(barcode: String): Product?
    suspend fun insert(product: Product)
    suspend fun update(product: Product)

    /** Siguiente valor de un contador local (1, 2, 3…), atómico. */
    suspend fun nextSequence(key: String): Long
}
