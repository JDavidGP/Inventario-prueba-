package com.inventaux.inventory.feature.catalog

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.inventaux.inventory.core.domain.model.DomainError
import com.inventaux.inventory.core.domain.model.Outcome
import com.inventaux.inventory.core.domain.model.ProductLots
import com.inventaux.inventory.core.domain.model.ProductWithStock
import com.inventaux.inventory.core.domain.usecase.CountStockUseCase
import com.inventaux.inventory.core.domain.usecase.ObserveBusinessSettingsUseCase
import com.inventaux.inventory.core.domain.usecase.ObserveProductLotsUseCase
import com.inventaux.inventory.core.domain.usecase.ObserveProductUseCase
import com.inventaux.inventory.core.domain.usecase.SetProductArchivedUseCase
import com.inventaux.inventory.core.model.Quantity
import com.inventaux.inventory.core.model.StockLocation
import com.inventaux.inventory.core.validation.FieldValidators
import com.inventaux.inventory.core.validation.ValidationResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.inventaux.inventory.core.model.ProductId
import javax.inject.Inject

/** Resultado del último conteo físico, para mostrarlo bajo el formulario. */
sealed interface CountResult {
    data object NoDifference : CountResult
    data class Adjusted(val delta: Quantity) : CountResult
}

data class CountUiState(
    val counted: String = "",
    val saving: Boolean = false,
    val error: DomainError? = null,
    val result: CountResult? = null,
    /** Dónde se contó: almacén o exhibición. */
    val location: StockLocation = StockLocation.DISPLAY,
)

@HiltViewModel
class ProductDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    observeProduct: ObserveProductUseCase,
    observeLots: ObserveProductLotsUseCase,
    observeSettings: ObserveBusinessSettingsUseCase,
    private val setArchived: SetProductArchivedUseCase,
    private val countStock: CountStockUseCase,
) : ViewModel() {
    val productId = ProductId(checkNotNull(savedStateHandle.get<String>(PRODUCT_ID_ARG)))

    val product: StateFlow<ProductWithStock?> = observeProduct(productId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val lots: StateFlow<ProductLots?> = observeLots(productId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val currency: StateFlow<String?> = observeSettings().map { it?.currency }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _count = MutableStateFlow(CountUiState())
    val count: StateFlow<CountUiState> = _count.asStateFlow()

    private val _error = MutableStateFlow<DomainError?>(null)
    val error: StateFlow<DomainError?> = _error.asStateFlow()

    fun setArchived(archived: Boolean) = viewModelScope.launch {
        _error.value = (setArchived(productId, archived) as? Outcome.Failure)?.error
    }

    fun onCounted(value: String) = _count.update { it.copy(counted = value, result = null, error = null) }
    fun onCountLocation(location: StockLocation) = _count.update { it.copy(location = location, result = null, error = null) }

    fun applyCount() {
        val item = product.value ?: return
        val state = _count.value
        if (state.saving) return
        val parsed = FieldValidators.quantity(state.counted, item.product.unit, allowZero = true)
        if (parsed is ValidationResult.Invalid) {
            _count.update { it.copy(error = DomainError.Invalid(parsed.errors)) }
            return
        }
        _count.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            when (val result = countStock(productId, parsed.valueOrNull!!, state.location)) {
                is Outcome.Failure -> _count.update { it.copy(saving = false, error = result.error) }
                is Outcome.Success -> _count.update {
                    CountUiState(
                        location = state.location,
                        result = result.value?.let { m -> CountResult.Adjusted(m.quantity) } ?: CountResult.NoDifference,
                    )
                }
            }
        }
    }
}
