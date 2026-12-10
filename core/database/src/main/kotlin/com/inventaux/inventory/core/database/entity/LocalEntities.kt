package com.inventaux.inventory.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

/** Caché local del stock calculado por el motor. No se replica. */
@Entity(
    tableName = "product_stock",
    foreignKeys = [
        ForeignKey(entity = ProductEntity::class, parentColumns = ["id"], childColumns = ["product_id"]),
    ],
)
data class ProductStockEntity(
    @PrimaryKey @ColumnInfo(name = "product_id") val productId: String,
    val quantity: Long,
    @ColumnInfo(name = "avg_cost") val avgCost: Long,
    @ColumnInfo(name = "last_movement_at") val lastMovementAt: Long,
)

/** Máxima secuencia recibida de cada tablet (vector de sincronización). */
@Entity(
    tableName = "sync_state",
    foreignKeys = [
        ForeignKey(entity = DeviceEntity::class, parentColumns = ["id"], childColumns = ["device_id"]),
    ],
)
data class SyncStateEntity(
    @PrimaryKey @ColumnInfo(name = "device_id") val deviceId: String,
    @ColumnInfo(name = "max_seq") val maxSeq: Long,
    @ColumnInfo(name = "last_sync_at") val lastSyncAt: Long,
)

/** Contador local para generar códigos internos. */
@Entity(tableName = "code_sequence")
data class CodeSequenceEntity(
    @PrimaryKey val prefix: String,
    @ColumnInfo(name = "next_value") val nextValue: Long,
)

@Entity(tableName = "app_setting")
data class AppSettingEntity(
    @PrimaryKey val key: String,
    val value: String,
)
