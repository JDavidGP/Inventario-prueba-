package com.ccjd.inventario.core.domain.repository

import com.ccjd.inventario.core.model.BusinessSettings
import com.ccjd.inventario.core.model.Device
import kotlinx.coroutines.flow.Flow

interface BusinessRepository {
    fun observeSettings(): Flow<BusinessSettings?>
    suspend fun settings(): BusinessSettings?
    suspend fun selfDevice(): Device?
    fun observeDevices(): Flow<List<Device>>

    /** Guarda la configuración y la tablet propia en una sola transacción. */
    suspend fun initialize(settings: BusinessSettings, self: Device)

    suspend fun updateCurrency(currency: String)

    /** Cambia el nombre de esta tablet (la caja). La letra y el id no cambian. */
    suspend fun renameSelfDevice(name: String)
}
