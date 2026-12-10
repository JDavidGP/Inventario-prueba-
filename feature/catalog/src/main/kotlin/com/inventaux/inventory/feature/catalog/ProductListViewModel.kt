package com.inventaux.inventory.feature.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.inventaux.inventory.core.domain.model.ProductWithStock
import com.inventaux.inventory.core.domain.usecase.ObserveBusinessSettingsUseCase
import com.inventaux.inventory.core.domain.usecase.ObserveProductsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class ProductListViewModel @Inject constructor(
    observeProducts: ObserveProductsUseCase,
    observeSettings: ObserveBusinessSettingsUseCase,
) : ViewModel() {
    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()
    private val _includeArchived = MutableStateFlow(false)
    val includeArchived: StateFlow<Boolean> = _includeArchived.asStateFlow()

    val products: StateFlow<List<ProductWithStock>?> =
        combine(_query.debounce(150), _includeArchived) { q, archived -> q to archived }
            .flatMapLatest { (q, archived) -> observeProducts(q, archived) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val currency: StateFlow<String?> = observeSettings().map { it?.currency }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun onQuery(value: String) { _query.value = value }
    fun onIncludeArchived(value: Boolean) { _includeArchived.value = value }
}
