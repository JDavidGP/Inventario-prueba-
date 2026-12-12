package com.ccjd.inventario.core.domain.usecase

import com.ccjd.inventario.core.domain.model.DomainError
import com.ccjd.inventario.core.domain.model.Outcome
import com.ccjd.inventario.core.domain.model.collectErrors
import com.ccjd.inventario.core.domain.model.failure
import com.ccjd.inventario.core.domain.model.success
import com.ccjd.inventario.core.domain.repository.BusinessRepository
import com.ccjd.inventario.core.domain.repository.IdGenerator
import com.ccjd.inventario.core.domain.repository.MovementRepository
import com.ccjd.inventario.core.domain.repository.TimeProvider
import com.ccjd.inventario.core.model.BusinessSettings
import com.ccjd.inventario.core.model.Device
import com.ccjd.inventario.core.model.DeviceId
import com.ccjd.inventario.core.validation.FieldValidators
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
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

/** La tablet propia (la caja) y sus cambios de nombre. */
class ObserveSelfDeviceUseCase @Inject constructor(private val business: BusinessRepository) {
    operator fun invoke(): Flow<Device?> = business.observeDevices().map { list -> list.firstOrNull { it.isSelf } }
}

/** true cuando la moneda ya no se puede cambiar: hay al menos una venta registrada. */
class IsCurrencyLockedUseCase @Inject constructor(private val movements: MovementRepository) {
    suspend operator fun invoke(): Boolean = movements.hasSales()
}

/**
 * Cambia la moneda del negocio. Solo antes de la primera venta: después, los importes ya registrados
 * quedarían en otra moneda.
 */
class UpdateCurrencyUseCase @Inject constructor(
    private val business: BusinessRepository,
    private val movements: MovementRepository,
) {
    suspend operator fun invoke(currency: String): Outcome<String> {
        val money = FieldValidators.currency(currency)
        collectErrors(money)?.let { return failure(it) }
        val current = business.settings() ?: return failure(DomainError.BusinessNotConfigured)
        val value = money.valueOrNull!!
        if (value == current.currency) return success(value)
        if (movements.hasSales()) return failure(DomainError.CurrencyLocked)
        business.updateCurrency(value)
        return success(value)
    }
}

/** Cambia el nombre de esta tablet (por ejemplo "Caja 1"). Se mostrará en las ventas que registre. */
class RenameSelfDeviceUseCase @Inject constructor(private val business: BusinessRepository) {
    suspend operator fun invoke(name: String): Outcome<String> {
        val result = FieldValidators.deviceName(name)
        collectErrors(result)?.let { return failure(it) }
        business.selfDevice() ?: return failure(DomainError.BusinessNotConfigured)
        val value = result.valueOrNull!!
        business.renameSelfDevice(value)
        return success(value)
    }
}
