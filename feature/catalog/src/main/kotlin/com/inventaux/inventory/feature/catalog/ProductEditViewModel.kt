package com.inventaux.inventory.feature.catalog

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.inventaux.inventory.core.domain.model.DomainError
import com.inventaux.inventory.core.domain.model.Outcome
import com.inventaux.inventory.core.domain.repository.ProductRepository
import com.inventaux.inventory.core.domain.usecase.ObserveCategoriesUseCase
import com.inventaux.inventory.core.domain.usecase.ProductForm
import com.inventaux.inventory.core.domain.usecase.RegisterProductUseCase
import com.inventaux.inventory.core.domain.usecase.UpdateProductUseCase
import com.inventaux.inventory.core.model.Category
import com.inventaux.inventory.core.model.CategoryId
import com.inventaux.inventory.core.model.MeasureUnit
import com.inventaux.inventory.core.model.ProductId
import com.inventaux.inventory.core.ui.format.Formatters
import com.inventaux.inventory.core.validation.Field
import com.inventaux.inventory.core.validation.FieldValidators
import com.inventaux.inventory.core.validation.ValidationError
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProductEditUiState(
    val loaded: Boolean = false,
    val code: String? = null,
    val name: String = "",
    val categoryId: CategoryId? = null,
    val unit: MeasureUnit = MeasureUnit.UND,
    val salePrice: String = "",
    val minStock: String = "0",
    val barcode: String = "",
    val generateBarcode: Boolean = false,
    val sellsFromStorage: Boolean = false,
    val saving: Boolean = false,
    val error: DomainError? = null,
)

@HiltViewModel
class ProductEditViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    observeCategories: ObserveCategoriesUseCase,
    private val products: ProductRepository,
    private val registerProduct: RegisterProductUseCase,
    private val updateProduct: UpdateProductUseCase,
) : ViewModel() {
    private val editingId: ProductId? = savedStateHandle.get<String>(PRODUCT_ID_ARG)?.let(::ProductId)
    val isNew: Boolean = editingId == null

    private val _state = MutableStateFlow(ProductEditUiState(loaded = isNew))
    val state: StateFlow<ProductEditUiState> = _state.asStateFlow()

    val categories: StateFlow<List<Category>?> = observeCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _saved = Channel<ProductId>(Channel.BUFFERED)
    /** Emite el ID del producto guardado, para navegar a su ficha. */
    val saved: Flow<ProductId> = _saved.receiveAsFlow()

    init {
        editingId?.let { id ->
            viewModelScope.launch {
                val p = products.byId(id) ?: return@launch
                _state.value = ProductEditUiState(
                    loaded = true,
                    code = p.code,
                    name = p.name,
                    categoryId = p.categoryId,
                    unit = p.unit,
                    salePrice = Formatters.moneyInput(p.salePrice),
                    minStock = Formatters.quantityInput(p.minStock),
                    barcode = p.barcode.orEmpty(),
                    sellsFromStorage = p.sellsFromStorage,
                )
            }
        }
    }

    fun onName(v: String) = _state.update { it.copy(name = v) }
    fun onCategory(v: Category) = _state.update { it.copy(categoryId = v.id) }
    fun onUnit(v: MeasureUnit) = _state.update { it.copy(unit = v) }
    fun onSalePrice(v: String) = _state.update { it.copy(salePrice = v) }
    fun onMinStock(v: String) = _state.update { it.copy(minStock = v) }
    fun onBarcode(v: String) = _state.update { it.copy(barcode = v.trim()) }
    fun onGenerateBarcode(v: Boolean) = _state.update { it.copy(generateBarcode = v) }
    fun onSellsFromStorage(v: Boolean) = _state.update { it.copy(sellsFromStorage = v) }

    fun save() {
        val s = _state.value
        if (s.saving) return
        val price = FieldValidators.money(s.salePrice, Field.SALE_PRICE)
        val min = FieldValidators.quantity(s.minStock.ifBlank { "0" }, s.unit, Field.MIN_STOCK, allowZero = true)
        val errors = price.errorsOrEmpty + min.errorsOrEmpty +
            (if (s.categoryId == null) listOf(ValidationError.Required(Field.CATEGORY_NAME)) else emptyList())
        if (errors.isNotEmpty()) {
            _state.update { it.copy(error = DomainError.Invalid(errors)) }
            return
        }
        val form = ProductForm(
            name = s.name,
            categoryId = s.categoryId!!,
            unit = s.unit,
            salePrice = price.valueOrNull!!,
            minStock = min.valueOrNull!!,
            barcode = s.barcode.ifBlank { null },
            generateBarcode = s.barcode.isBlank() && s.generateBarcode,
            sellsFromStorage = s.sellsFromStorage,
        )
        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            val result = if (editingId == null) registerProduct(form) else updateProduct(editingId, form)
            when (result) {
                is Outcome.Failure -> _state.update { it.copy(saving = false, error = result.error) }
                is Outcome.Success -> {
                    _state.update { it.copy(saving = false) }
                    _saved.send(result.value.id)
                }
            }
        }
    }
}
