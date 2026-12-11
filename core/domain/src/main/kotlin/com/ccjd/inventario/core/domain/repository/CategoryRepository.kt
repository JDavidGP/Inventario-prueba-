package com.ccjd.inventario.core.domain.repository

import com.ccjd.inventario.core.model.Category
import com.ccjd.inventario.core.model.CategoryId
import kotlinx.coroutines.flow.Flow

interface CategoryRepository {
    fun observeAll(): Flow<List<Category>>
    suspend fun byId(id: CategoryId): Category?
    suspend fun byPrefix(prefix: String): Category?
    suspend fun insert(category: Category)
    suspend fun update(category: Category)
}
