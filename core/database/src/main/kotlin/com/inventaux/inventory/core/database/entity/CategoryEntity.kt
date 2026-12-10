package com.inventaux.inventory.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "category",
    foreignKeys = [
        ForeignKey(entity = DeviceEntity::class, parentColumns = ["id"], childColumns = ["updated_by"]),
    ],
    indices = [Index(value = ["prefix"], unique = true), Index("updated_by")],
)
data class CategoryEntity(
    @PrimaryKey val id: String,
    /** Prefijo de 3 letras, p. ej. BEB. */
    val prefix: String,
    val name: String,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "updated_by") val updatedBy: String,
)
