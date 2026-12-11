package com.inventaux.inventory.feature.movements

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.inventaux.inventory.core.domain.model.DomainError
import com.inventaux.inventory.core.domain.model.Outcome
import com.inventaux.inventory.core.domain.model.ProductLots
import com.inventaux.inventory.core.domain.model.ProductWithStock
import com.inventaux.inventory.core.domain.usecase.FindProductByCodeUseCase
import com.inventaux.inventory.core.domain.usecase.ObserveBusinessSettingsUseCase
import com.inventaux.inventory.core.domain.usecase.ObserveProductLotsUseCase
import com.inventaux.inventory.core.domain.usecase.ObserveProductUseCase
import com.inventaux.inventory.core.domain.usecase.ObserveProductsUseCase
import com.inventaux.inventory.core.domain.usecase.RegisterEntryUseCase
import com.inventaux.inventory.core.domain.usecase.RegisterExitUseCase
import com.inventaux.inventory.core.domain.usecase.TransferStockUseCase
import com.inventaux.inventory.core.model.Movement
import com.inventaux.inventory.core.model.MovementReason
import com.inventaux.inventory.core.model.MovementType
import com.inventaux.inventory.core.model.ProductId
import com.inventaux.inventory.core.model.StockLocation
import com.inventaux.inventory.core.ui.format.Formatters
import com.inventaux.inventory.core.validation.Field
import com.inventaux.inventory.core.validation.FieldValidators
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneOffset
import javax.inject.Inject

data class RegisterUiState(
    val type: MovementType = MovementType.IN,
    val reason: MovementReason = MovementReason.PURCHASE,
    val quantity: String = "",
    val unitCost: String = "",
    val unitPrice: String = "",
    val note: String = "",
    val saving: Boolean = false,
    val notFound: Boolean = false,
    val error: DomainError? = null,
    val lastRegistered: Movement? = null,
    /** Fecha de entrega (medianoche UTC); null = hoy. */
    val deliveryDate: Long? = null,
    /** La entrada llega directo a exhibición en vez de al almacén. */
    val toDisplay: Boolean = false,
    /** Destino de un traslado. */
    val transferTo: StockLocation = StockLocation.DISPLAY,
)

/** Hoy como día calendario (medianoche UTC), que es como se guarda la fecha de entrega. */
internal fun todayUtcMidnight(): Long = LocalDate.now().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class RegisterMovementViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    observeProducts: ObserveProductsUseCase,
    private val observeProduct: ObserveProductUseCase,
    observeSettings: ObserveBusinessSettingsUseCase,
    private val findByCode: FindProductByCodeUseCase,
    private val registerEntry: RegisterEntryUseCase,
    private val registerExit: RegisterExitUseCase,
    private val transferStock: TransferStockUseCase,
    observeLots: ObserveProductLotsUseCase,
) : ViewModel() {
    private val selectedId = MutableStateFlow(savedStateHandle.get<String>(MOVEMENT_PRODUCT_ID_ARG)?.let(::ProductId))

    val selected: StateFlow<ProductWithStock?> = selectedId
        .flatMapLatest { id -> if (id == null) flowOf(null) else observeProduct(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Existencias del producto elegido, repartidas entre almacén y exhibición. */
    val lots: StateFlow<ProductLots?> = selectedId
        .flatMapLatest { id -> if (id == null) flowOf(null) else observeLots(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    val results: StateFlow<List<ProductWithStock>> = _query.debounce(150)
        .flatMapLatest { q -> observeProducts(q).map { it.take(MAX_RESULTS) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val currency: StateFlow<String?> = observeSettings().map { it?.currency }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _state = MutableStateFlow(RegisterUiState())
    val state: StateFlow<RegisterUiState> = _state.asStateFlow()

    fun onQuery(v: String) {
        _query.value = v
        _state.update { it.copy(notFound = false) }
    }

    /** Enter en el buscador (o lector de códigos): busca el código exacto. */
    fun onSearchSubmit() = viewModelScope.launch {
        val product = findByCode(_query.value)
        if (product == null) {
            _state.update { it.copy(notFound = true) }
        } else {
            select(product.id)
        }
    }

    fun select(id: ProductId) {
        selectedId.value = id
        _query.value = ""
        _state.update { it.copy(notFound = false, error = null, lastRegistered = null) }
    }

    fun clearSelection() { selectedId.value = null }

    fun onType(type: MovementType) = _state.update {
        it.copy(
            type = type,
            reason = when (type) {
                MovementType.IN -> MovementReason.PURCHASE
                MovementType.TRANSFER -> MovementReason.RELOCATE
                else -> MovementReason.SALE
            },
            error = null,
        )
    }

    fun onDeliveryDate(utcMidnight: Long) = _state.update { it.copy(deliveryDate = utcMidnight) }
    fun onToDisplay(v: Boolean) = _state.update { it.copy(toDisplay = v) }
    fun onTransferTo(to: StockLocation) = _state.update { it.copy(transferTo = to, error = null) }

    fun onReason(reason: MovementReason) = _state.update { it.copy(reason = reason, error = null) }
    fun onQuantity(v: String) = _state.update { it.copy(quantity = v) }
    fun onUnitCost(v: String) = _state.update { it.copy(unitCost = v) }
    fun onUnitPrice(v: String) = _state.update { it.copy(unitPrice = v) }
    fun onNote(v: String) = _state.update { it.copy(note = v) }

    fun register() {
        val item = selected.value ?: return
        val s = _state.value
        if (s.saving) return
        val quantity = FieldValidators.quantity(s.quantity, item.product.unit)
        val errors = quantity.errorsOrEmpty.toMutableList()
        val cost = when {
            s.type != MovementType.IN -> null
            s.unitCost.isBlank() && s.reason == MovementReason.RETURN -> null
            else -> FieldValidators.money(s.unitCost, Field.UNIT_COST).also { errors += it.errorsOrEmpty }.valueOrNull
        }
        val priceText = s.unitPrice.ifBlank { Formatters.moneyInput(item.product.salePrice) }
        val price = if (s.type == MovementType.OUT && s.reason == MovementReason.SALE) {
            FieldValidators.money(priceText, Field.UNIT_PRICE).also { errors += it.errorsOrEmpty }.valueOrNull
        } else {
            null
        }
        if (errors.isNotEmpty()) {
            _state.update { it.copy(error = DomainError.Invalid(errors)) }
            return
        }
        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            val qty = quantity.valueOrNull!!
            val note = s.note.ifBlank { null }
            val result = when (s.type) {
                MovementType.IN -> registerEntry(
                    item.product.id, qty, s.reason, cost, note,
                    deliveredOn = s.deliveryDate ?: todayUtcMidnight(),
                    arriveAt = if (s.toDisplay) StockLocation.DISPLAY else StockLocation.STORAGE,
                )
                MovementType.TRANSFER -> transferStock(item.product.id, qty, s.transferTo, note)
                else -> registerExit(item.product.id, qty, s.reason, price, note)
            }
            when (result) {
                is Outcome.Failure -> _state.update { it.copy(saving = false, error = result.error) }
                is Outcome.Success -> _state.update {
                    it.copy(saving = false, quantity = "", note = "", lastRegistered = result.value, toDisplay = false)
                }
            }
        }
    }

    private companion object {
        const val MAX_RESULTS = 20
    }
}
