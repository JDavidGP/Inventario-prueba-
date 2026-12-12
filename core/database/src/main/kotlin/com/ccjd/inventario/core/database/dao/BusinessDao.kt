package com.ccjd.inventario.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.ccjd.inventario.core.database.entity.AppSettingEntity
import com.ccjd.inventario.core.database.entity.DeviceEntity
import kotlinx.coroutines.flow.Flow

@Dao
abstract class BusinessDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    abstract suspend fun insertDevice(device: DeviceEntity)

    @Query("SELECT * FROM device WHERE is_self = 1 LIMIT 1")
    abstract suspend fun selfDevice(): DeviceEntity?

    @Query("SELECT * FROM device ORDER BY letter")
    abstract fun observeDevices(): Flow<List<DeviceEntity>>

    @Query("UPDATE device SET name = :name WHERE is_self = 1")
    abstract suspend fun renameSelf(name: String)

    @Upsert
    abstract suspend fun upsertSettings(settings: List<AppSettingEntity>)

    @Query("SELECT * FROM app_setting")
    abstract fun observeSettings(): Flow<List<AppSettingEntity>>

    @Query("SELECT * FROM app_setting")
    abstract suspend fun settings(): List<AppSettingEntity>

    @Transaction
    open suspend fun initialize(self: DeviceEntity, settings: List<AppSettingEntity>) {
        insertDevice(self)
        upsertSettings(settings)
    }
}
