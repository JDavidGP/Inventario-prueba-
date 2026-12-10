package com.inventaux.inventory.core.database.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import com.inventaux.inventory.core.database.entity.CategoryEntity
import com.inventaux.inventory.core.database.entity.CodeSequenceEntity
import com.inventaux.inventory.core.database.entity.ProductEntity
import kotlinx.coroutines.flow.Flow

/** Producto con categoría y stock en caché, para listas y búsquedas. */
data class ProductRow(
    @Embedded val product: ProductEntity,
    @ColumnInfo(name = "category_prefix") val categoryPrefix: String,
    @ColumnInfo(name = "category_name") val categoryName: String,
    @ColumnInfo(name = "stock_quantity") val stockQuantity: Long,
    @ColumnInfo(name = "stock_avg_cost") val stockAvgCost: Long,
    @ColumnInfo(name = "stock_last_movement_at") val stockLastMovementAt: Long?,
)

private const val PRODUCT_ROW_SELECT = """
    SELECT p.*, c.prefix AS category_prefix, c.name AS category_name,
        COALESCE(s.quantity, 0) AS stock_quantity, COALESCE(s.avg_cost, 0) AS stock_avg_cost,
        s.last_movement_at AS stock_last_movement_at
    FROM product p
    JOIN category c ON c.id = p.category_id
    LEFT JOIN product_stock s ON s.product_id = p.id
"""

@Dao
abstract class CatalogDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    abstract suspend fun insertCategory(category: CategoryEntity)

    @Update
    abstract suspend fun updateCategory(category: CategoryEntity)

    @Query("SELECT * FROM category ORDER BY name COLLATE NOCASE")
    abstract fun observeCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM category WHERE id = :id")
    abstract suspend fun categoryById(id: String): CategoryEntity?

    @Query("SELECT * FROM category WHERE prefix = :prefix")
    abstract suspend fun categoryByPrefix(prefix: String): CategoryEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    abstract suspend fun insertProduct(product: ProductEntity)

    @Update
    abstract suspend fun updateProduct(product: ProductEntity)

    @Query("SELECT * FROM product WHERE id = :id")
    abstract suspend fun productById(id: String): ProductEntity?

    @Query("SELECT * FROM product WHERE code = :code")
    abstract suspend fun productByCode(code: String): ProductEntity?

    @Query("SELECT * FROM product WHERE barcode = :barcode")
    abstract suspend fun productByBarcode(barcode: String): ProductEntity?

    /**
     * Búsqueda por nombre (contiene), código interno sin guiones (empieza por) o código de barras (empieza por).
     * [query] y [compactCode] ya vienen con % y _ escapados con '\'.
     */
    @Query(
        PRODUCT_ROW_SELECT + """
        WHERE (:includeArchived = 1 OR p.archived = 0)
          AND (:query = ''
               OR p.name LIKE '%' || :query || '%' ESCAPE '\'
               OR REPLACE(p.code, '-', '') LIKE :compactCode || '%' ESCAPE '\'
               OR p.barcode LIKE :query || '%' ESCAPE '\')
        ORDER BY p.name COLLATE NOCASE
        """,
    )
    abstract fun observeProducts(query: String, compactCode: String, includeArchived: Boolean): Flow<List<ProductRow>>

    @Query(PRODUCT_ROW_SELECT + " WHERE p.id = :id")
    abstract fun observeProduct(id: String): Flow<ProductRow?>

    @Query("SELECT next_value FROM code_sequence WHERE prefix = :key")
    abstract suspend fun currentSequence(key: String): Long?

    @Upsert
    abstract suspend fun upsertSequence(sequence: CodeSequenceEntity)

    /** Devuelve el siguiente valor del contador [key] y lo incrementa, en una transacción. */
    @Transaction
    open suspend fun nextSequence(key: String): Long {
        val value = currentSequence(key) ?: 1L
        upsertSequence(CodeSequenceEntity(prefix = key, nextValue = value + 1))
        return value
    }
}
