package com.inventaux.inventory.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "product",
    foreignKeys = [
        ForeignKey(entity = CategoryEntity::class, parentColumns = ["id"], childColumns = ["category_id"]),
        ForeignKey(entity = DeviceEntity::class, parentColumns = ["id"], childColumns = ["updated_by"]),
    ],
    indices = [
        Index(value = ["code"], unique = true),
        Index(value = ["barcode"], unique = true),
        Index("category_id"),
        Index("updated_by"),
        Index("name"),
    ],
)
data class ProductEntity(
    @PrimaryKey val id: String,
    /** Código interno PPP-LNNNN-C. */
    val code: String,
    val barcode: String?,
    val name: String,
    @ColumnInfo(name = "category_id") val categoryId: String,
    /** UND | KG | G | LT | ML | MT | CJA */
    val unit: String,
    /** Centavos. */
    @ColumnInfo(name = "sale_price") val salePrice: Long,
    /** Milésimas. */
    @ColumnInfo(name = "min_stock", defaultValue = "0") val minStock: Long = 0,
    @ColumnInfo(defaultValue = "0") val archived: Boolean = false,
    /** Se vende directo del almacén, sin exhibición. Versión 3. */
    @ColumnInfo(name = "sells_from_storage", defaultValue = "0") val sellsFromStorage: Boolean = false,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "updated_by") val updatedBy: String,
)
