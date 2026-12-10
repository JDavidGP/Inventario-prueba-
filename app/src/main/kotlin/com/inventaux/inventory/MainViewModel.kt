package com.inventaux.inventory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.inventaux.inventory.core.domain.usecase.ObserveBusinessSettingsUseCase
import com.inventaux.inventory.core.domain.usecase.VerifyIntegrityUseCase
import com.inventaux.inventory.core.model.BusinessSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface AppState {
    data object Loading : AppState
    data object NeedsSetup : AppState
    data class Ready(val settings: BusinessSettings) : AppState
}

@HiltViewModel
class MainViewModel @Inject constructor(
    observeSettings: ObserveBusinessSettingsUseCase,
    private val verifyIntegrity: VerifyIntegrityUseCase,
) : ViewModel() {
    val appState: StateFlow<AppState> = observeSettings()
        .map { settings -> if (settings == null) AppState.NeedsSetup else AppState.Ready(settings) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppState.Loading)

    /** Cantidad de problemas encontrados en la cadena de hashes al abrir la app (E5-5). */
    private val _integrityProblems = MutableStateFlow(0)
    val integrityProblems: StateFlow<Int> = _integrityProblems.asStateFlow()

    init {
        viewModelScope.launch { _integrityProblems.value = verifyIntegrity().size }
    }

    fun dismissIntegrityWarning() { _integrityProblems.value = 0 }
}
