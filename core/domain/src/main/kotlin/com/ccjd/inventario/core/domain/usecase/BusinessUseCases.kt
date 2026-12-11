package com.ccjd.inventario.core.domain.usecase

import com.ccjd.inventario.core.domain.model.DomainError
import com.ccjd.inventario.core.domain.model.Outcome
import com.ccjd.inventario.core.domain.model.collectErrors
import com.ccjd.inventario.core.domain.model.failure
import com.ccjd.inventario.core.domain.model.success
import com.ccjd.inventario.core.domain.repository.BusinessRepository
import com.ccjd.inventario.core.domain.repository.IdGenerator
import com.ccjd.inventario.core.domain.repository.TimeProvider
import com.ccjd.inventario.core.model.BusinessSettings
import com.ccjd.inventario.core.model.Device
import com.ccjd.inventario.core.model.DeviceId
import com.ccjd.inventario.core.validation.FieldValidators
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/**
 * Primera apertura (E1-1, E1-2): crea el negocio y registra esta tablet con la letra A.
 */
class SetupBusinessUseCase @Inject constructor(
    private val business: BusinessRepository,
    private val ids: IdGenerator,
    private val time: TimeProvider,
) {
    suspend operator fun invoke(businessName: String, currency: String, deviceName: String): Outcome<Device> {
        val name = FieldValidators.businessName(businessName)
        val money = FieldValidators.currency(currency)
        val device = FieldValidators.deviceName(deviceName)
        collectErrors(name, money, device)?.let { return failure(it) }
        if (business.settings() != null) return failure(DomainError.AlreadyConfigured)

        val self = Device(
            id = DeviceId(ids.newId()),
            letter = FIRST_DEVICE_LETTER,
            name = device.valueOrNull!!,
            isSelf = true,
            pairedAt = time.now(),
        )
        business.initialize(BusinessSettings(name.valueOrNull!!, money.valueOrNull!!), self)
        return success(self)
    }

    companion object {
        const val FIRST_DEVICE_LETTER = 'A'
    }
}

class ObserveBusinessSettingsUseCase @Inject constructor(private val business: BusinessRepository) {
    operator fun invoke(): Flow<BusinessSettings?> = business.observeSettings()
}
