package com.ccjd.inventario.feature.setup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ccjd.inventario.core.domain.model.DomainError
import com.ccjd.inventario.core.domain.model.Outcome
import com.ccjd.inventario.core.domain.usecase.IsCurrencyLockedUseCase
import com.ccjd.inventario.core.domain.usecase.ObserveBusinessSettingsUseCase
import com.ccjd.inventario.core.domain.usecase.ObserveSelfDeviceUseCase
import com.ccjd.inventario.core.domain.usecase.RenameSelfDeviceUseCase
import com.ccjd.inventario.core.domain.usecase.UpdateCurrencyUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val loaded: Boolean = false,
    val businessName: String = "",
    val currency: String = "",
    val currencyLocked: Boolean = false,
    val deviceName: String = "",
    val deviceLetter: Char = 'A',
    val saving: Boolean = false,
    val saved: Boolean = false,
    val error: DomainError? = null,
)

/** Ajustes: moneda (hasta la primera venta) y nombre de esta caja. */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    observeSettings: ObserveBusinessSettingsUseCase,
    observeSelfDevice: ObserveSelfDeviceUseCase,
    private val isCurrencyLocked: IsCurrencyLockedUseCase,
    private val updateCurrency: UpdateCurrencyUseCase,
    private val renameDevice: RenameSelfDeviceUseCase,
) : ViewModel() {
    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val settings = observeSettings().filterNotNull().first()
            val device = observeSelfDevice().filterNotNull().first()
            val locked = isCurrencyLocked()
            _state.update {
                it.copy(
                    loaded = true,
                    businessName = settings.name,
                    currency = settings.currency,
                    currencyLocked = locked,
                    deviceName = device.name,
                    deviceLetter = device.letter,
                )
            }
        }
    }

    fun onCurrency(value: String) = _state.update { it.copy(currency = value.take(3).uppercase(), saved = false) }
    fun onDeviceName(value: String) = _state.update { it.copy(deviceName = value, saved = false) }

    fun save() {
        val s = _state.value
        if (s.saving || !s.loaded) return
        _state.update { it.copy(saving = true, error = null, saved = false) }
        viewModelScope.launch {
            val device = renameDevice(s.deviceName)
            val currency = if (s.currencyLocked) null else updateCurrency(s.currency)
            val error = (device as? Outcome.Failure)?.error ?: (currency as? Outcome.Failure)?.error
            // Una venta pudo llegar entretanto (por ejemplo, sincronizada desde otra caja).
            val locked = s.currencyLocked || error == DomainError.CurrencyLocked
            _state.update { it.copy(saving = false, saved = error == null, error = error, currencyLocked = locked) }
        }
    }
}
