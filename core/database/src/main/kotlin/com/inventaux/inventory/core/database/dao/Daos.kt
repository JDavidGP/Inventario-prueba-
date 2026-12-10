package com.inventaux.inventory.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.inventaux.inventory.core.database.entity.CategoryEntity
import com.inventaux.inventory.core.database.entity.DeviceEntity
import com.inventaux.inventory.core.database.entity.MovementEntity
import com.inventaux.inventory.core.database.entity.ProductEntity
import com.inventaux.inventory.core.database.entity.ProductStockEntity

@Dao
interface DeviceDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(device: DeviceEntity)

    @Query("SELECT * FROM device WHERE is_self = 1 LIMIT 1")
    suspend fun self(): DeviceEntity?
}

@Dao
interface CatalogDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCategory(category: CategoryEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertProduct(product: ProductEntity)

    @Query("SELECT * FROM product WHERE id = :id")
    suspend fun productById(id: String): ProductEntity?
}

@Dao
interface MovementDao {
    /** Los movimientos nunca se reemplazan: un duplicado (device_id, device_seq) falla. */
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(movement: MovementEntity)

    @Query("SELECT * FROM movement WHERE product_id = :productId ORDER BY occurred_at, device_id, device_seq")
    suspend fun forProduct(productId: String): List<MovementEntity>

    @Query("SELECT COALESCE(MAX(device_seq), 0) FROM movement WHERE device_id = :deviceId")
    suspend fun maxSeq(deviceId: String): Long
}

@Dao
interface StockDao {
    @Upsert
    suspend fun upsert(stock: ProductStockEntity)

    @Query("SELECT * FROM product_stock WHERE product_id = :productId")
    suspend fun forProduct(productId: String): ProductStockEntity?
}
