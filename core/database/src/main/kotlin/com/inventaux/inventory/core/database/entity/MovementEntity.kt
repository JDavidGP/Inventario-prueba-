package com.inventaux.inventory.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** Movimiento inmutable; se replica entre tablets. */
@Entity(
    tableName = "movement",
    foreignKeys = [
        ForeignKey(entity = DeviceEntity::class, parentColumns = ["id"], childColumns = ["device_id"]),
        ForeignKey(entity = ProductEntity::class, parentColumns = ["id"], childColumns = ["product_id"]),
    ],
    indices = [
        Index(value = ["device_id", "device_seq"], unique = true),
        Index("product_id"),
        Index("occurred_at"),
        // Cada movimiento se corrige como máximo una vez.
        Index(value = ["corrects_id"], unique = true),
    ],
)
data class MovementEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "device_id") val deviceId: String,
    @ColumnInfo(name = "device_seq") val deviceSeq: Long,
    @ColumnInfo(name = "product_id") val productId: String,
    /** IN | OUT | ADJ | TRANSFER */
    val type: String,
    /** PURCHASE | RETURN | SALE | LOSS | COUNT | RELOCATE | CORRECTION */
    val reason: String,
    /** Delta con signo, milésimas. */
    val quantity: Long,
    @ColumnInfo(name = "unit_cost") val unitCost: Long?,
    @ColumnInfo(name = "unit_price") val unitPrice: Long?,
    val note: String?,
    @ColumnInfo(name = "occurred_at") val occurredAt: Long,
    /** Movimiento que este corrige (motivo CORRECTION). Añadido en la versión 2. */
    @ColumnInfo(name = "corrects_id") val correctsId: String? = null,
    /** STORAGE | DISPLAY. null en movimientos anteriores a los lotes (se tratan como exhibición). Versión 3. */
    val location: String? = null,
    /** Fecha de entrega de una entrada (día calendario, medianoche UTC). Versión 3. */
    @ColumnInfo(name = "delivered_on") val deliveredOn: Long? = null,
    @ColumnInfo(name = "prev_hash") val prevHash: String,
    val hash: String,
    @ColumnInfo(name = "user_id") val userId: String? = null,
)
