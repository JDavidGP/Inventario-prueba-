package com.inventaux.inventory.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Una fila por tablet conocida del negocio. */
@Entity(
    tableName = "device",
    indices = [Index(value = ["letter"], unique = true)],
)
data class DeviceEntity(
    @PrimaryKey val id: String,
    /** Letra A..Z que se usa en los códigos de producto. */
    val letter: String,
    val name: String,
    @ColumnInfo(name = "is_self") val isSelf: Boolean,
    @ColumnInfo(name = "paired_at") val pairedAt: Long,
)
