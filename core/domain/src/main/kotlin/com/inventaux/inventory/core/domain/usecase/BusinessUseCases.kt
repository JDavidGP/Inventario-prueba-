package com.inventaux.inventory.core.domain.usecase

import com.inventaux.inventory.core.domain.model.DomainError
import com.inventaux.inventory.core.domain.model.Outcome
import com.inventaux.inventory.core.domain.model.collectErrors
import com.inventaux.inventory.core.domain.model.failure
import com.inventaux.inventory.core.domain.model.success
import com.inventaux.inventory.core.domain.repository.BusinessRepository
import com.inventaux.inventory.core.domain.repository.IdGenerator
import com.inventaux.inventory.core.domain.repository.TimeProvider
import com.inventaux.inventory.core.model.BusinessSettings
import com.inventaux.inventory.core.model.Device
import com.inventaux.inventory.core.model.DeviceId
import com.inventaux.inventory.core.validation.FieldValidators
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
