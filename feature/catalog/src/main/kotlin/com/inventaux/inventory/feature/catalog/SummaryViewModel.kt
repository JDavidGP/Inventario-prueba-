package com.inventaux.inventory.feature.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.inventaux.inventory.core.domain.model.InventorySummary
import com.inventaux.inventory.core.domain.usecase.ObserveBusinessSettingsUseCase
import com.inventaux.inventory.core.domain.usecase.ObserveInventorySummaryUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class SummaryViewModel @Inject constructor(
    observeSummary: ObserveInventorySummaryUseCase,
    observeSettings: ObserveBusinessSettingsUseCase,
) : ViewModel() {
    val summary: StateFlow<InventorySummary?> = observeSummary()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val currency: StateFlow<String?> = observeSettings().map { it?.currency }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
