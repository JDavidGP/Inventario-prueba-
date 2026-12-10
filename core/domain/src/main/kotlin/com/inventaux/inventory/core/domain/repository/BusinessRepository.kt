package com.inventaux.inventory.core.domain.repository

import com.inventaux.inventory.core.model.BusinessSettings
import com.inventaux.inventory.core.model.Device
import kotlinx.coroutines.flow.Flow

interface BusinessRepository {
    fun observeSettings(): Flow<BusinessSettings?>
    suspend fun settings(): BusinessSettings?
    suspend fun selfDevice(): Device?
    fun observeDevices(): Flow<List<Device>>

    /** Guarda la configuración y la tablet propia en una sola transacción. */
    suspend fun initialize(settings: BusinessSettings, self: Device)
}
