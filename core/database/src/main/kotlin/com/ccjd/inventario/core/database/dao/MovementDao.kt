package com.ccjd.inventario.core.database.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.ccjd.inventario.core.database.entity.MovementEntity
import com.ccjd.inventario.core.database.entity.ProductStockEntity
import kotlinx.coroutines.flow.Flow

/** Fila del historial: movimiento con producto, tablet y si ya fue corregido. */
data class HistoryRow(
    @Embedded val movement: MovementEntity,
    @ColumnInfo(name = "product_name") val productName: String,
    @ColumnInfo(name = "product_code") val productCode: String,
    @ColumnInfo(name = "product_unit") val productUnit: String,
    @ColumnInfo(name = "device_letter") val deviceLetter: String,
    @ColumnInfo(name = "device_name") val deviceName: String,
    val corrected: Boolean,
)

@Dao
abstract class MovementDao {
    /** Los movimientos nunca se reemplazan: un duplicado (device_id, device_seq) falla. */
    @Insert(onConflict = OnConflictStrategy.ABORT)
    abstract suspend fun insert(movement: MovementEntity)

    @Upsert
    abstract suspend fun upsertStock(stock: ProductStockEntity)

    /** Movimiento y caché de stock en una sola transacción. */
    @Transaction
    open suspend fun insertWithStock(movement: MovementEntity, stock: ProductStockEntity) {
        insert(movement)
        upsertStock(stock)
    }

    /** Varios movimientos con su caché de stock en una sola transacción (una venta de varios productos). */
    @Transaction
    open suspend fun insertAllWithStock(movements: List<MovementEntity>, stocks: List<ProductStockEntity>) {
        movements.forEach { insert(it) }
        stocks.forEach { upsertStock(it) }
    }

    @Query("SELECT * FROM movement WHERE product_id = :productId ORDER BY occurred_at, device_id, device_seq")
    abstract suspend fun forProduct(productId: String): List<MovementEntity>

    @Query("SELECT * FROM movement WHERE id = :id")
    abstract suspend fun byId(id: String): MovementEntity?

    @Query("SELECT * FROM movement WHERE device_id = :deviceId ORDER BY device_seq DESC LIMIT 1")
    abstract suspend fun lastOfDevice(deviceId: String): MovementEntity?

    @Query("SELECT * FROM movement WHERE corrects_id = :id LIMIT 1")
    abstract suspend fun correctionOf(id: String): MovementEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM movement WHERE product_id = :productId)")
    abstract suspend fun hasMovements(productId: String): Boolean

    @Query("SELECT COALESCE(MAX(device_seq), 0) FROM movement WHERE device_id = :deviceId")
    abstract suspend fun maxSeq(deviceId: String): Long

    @Query("SELECT DISTINCT device_id FROM movement")
    abstract suspend fun devicesWithMovements(): List<String>

    @Query("SELECT * FROM movement WHERE device_id = :deviceId ORDER BY device_seq")
    abstract suspend fun ofDevice(deviceId: String): List<MovementEntity>

    @Query("SELECT * FROM product_stock WHERE product_id = :productId")
    abstract suspend fun stockOf(productId: String): ProductStockEntity?

    @Query(
        """
        SELECT m.*, p.name AS product_name, p.code AS product_code, p.unit AS product_unit,
            d.letter AS device_letter, d.name AS device_name,
            EXISTS(SELECT 1 FROM movement c WHERE c.corrects_id = m.id) AS corrected
        FROM movement m
        JOIN product p ON p.id = m.product_id
        JOIN device d ON d.id = m.device_id
        WHERE (:from IS NULL OR m.occurred_at >= :from)
          AND (:to IS NULL OR m.occurred_at < :to)
          AND (:productId IS NULL OR m.product_id = :productId)
          AND (:type IS NULL OR m.type = :type)
          AND (:deviceId IS NULL OR m.device_id = :deviceId)
        ORDER BY m.occurred_at DESC, m.device_id, m.device_seq DESC
        LIMIT :limit
        """,
    )
    abstract fun observeHistory(
        from: Long?,
        to: Long?,
        productId: String?,
        type: String?,
        deviceId: String?,
        limit: Int,
    ): Flow<List<HistoryRow>>
}
