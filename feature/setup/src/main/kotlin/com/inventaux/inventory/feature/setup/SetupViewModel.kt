package com.inventaux.inventory.feature.setup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.inventaux.inventory.core.domain.model.DomainError
import com.inventaux.inventory.core.domain.model.Outcome
import com.inventaux.inventory.core.domain.usecase.SetupBusinessUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SetupUiState(
    val businessName: String = "",
    val currency: String = "",
    val deviceName: String? = null,
    val saving: Boolean = false,
    val error: DomainError? = null,
)

@HiltViewModel
class SetupViewModel @Inject constructor(
    private val setupBusiness: SetupBusinessUseCase,
) : ViewModel() {
    private val _state = MutableStateFlow(SetupUiState())
    val state: StateFlow<SetupUiState> = _state.asStateFlow()

    fun onBusinessName(value: String) = _state.update { it.copy(businessName = value) }
    fun onCurrency(value: String) = _state.update { it.copy(currency = value.take(3).uppercase()) }
    fun onDeviceName(value: String) = _state.update { it.copy(deviceName = value) }

    /** Al terminar, la app detecta la configuración y pasa a la pantalla principal. */
    fun create(defaultDeviceName: String) {
        val s = _state.value
        if (s.saving) return
        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            val result = setupBusiness(s.businessName, s.currency, s.deviceName ?: defaultDeviceName)
            _state.update { it.copy(saving = false, error = (result as? Outcome.Failure)?.error) }
        }
    }
}
