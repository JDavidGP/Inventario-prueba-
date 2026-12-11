package com.inventaux.inventory.feature.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.inventaux.inventory.core.domain.model.ProductRotation
import com.inventaux.inventory.core.domain.usecase.ObserveBusinessSettingsUseCase
import com.inventaux.inventory.core.domain.usecase.ObserveRotationUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class RotationViewModel @Inject constructor(
    observeRotation: ObserveRotationUseCase,
    observeSettings: ObserveBusinessSettingsUseCase,
) : ViewModel() {
    /** Productos con entregas registradas; null mientras carga. */
    val products: StateFlow<List<ProductRotation>?> = observeRotation()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val currency: StateFlow<String?> = observeSettings().map { it?.currency }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
