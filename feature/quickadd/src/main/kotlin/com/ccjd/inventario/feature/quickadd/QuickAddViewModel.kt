package com.ccjd.inventario.feature.quickadd

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ccjd.inventario.core.domain.model.DomainError
import com.ccjd.inventario.core.domain.model.Outcome
import com.ccjd.inventario.core.domain.usecase.LookupScannedCodeUseCase
import com.ccjd.inventario.core.domain.usecase.ObserveBusinessSettingsUseCase
import com.ccjd.inventario.core.domain.usecase.QuickAddStockUseCase
import com.ccjd.inventario.core.domain.usecase.QuickProductForm
import com.ccjd.inventario.core.domain.usecase.QuickRegisterProductUseCase
import com.ccjd.inventario.core.domain.usecase.ScanLookup
import com.ccjd.inventario.core.model.MeasureUnit
import com.ccjd.inventario.core.model.Money
import com.ccjd.inventario.core.ui.format.Formatters
import com.ccjd.inventario.core.model.Product
import com.ccjd.inventario.core.model.Quantity
import com.ccjd.inventario.core.model.StockLocation
import com.ccjd.inventario.core.validation.Field
import com.ccjd.inventario.core.validation.FieldValidators
import com.ccjd.inventario.core.validation.ValidationResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Formulario abierto tras leer un código. Sin formulario, la cámara sigue escaneando. */
sealed interface QuickPanel {
    data class AddStock(
        val product: Product,
        val stock: Quantity,
        val lastCost: Money?,
        val quantity: String = "",
        val cost: String = "",
    ) : QuickPanel

    data class NewProduct(
        val barcode: String?,
        val name: String = "",
        val price: String = "",
        val cost: String = "",
        val quantity: String = "",
    ) : QuickPanel
}

/** Aviso del último código procesado. */
sealed interface QuickMessage {
    data class Added(val name: String, val quantity: Quantity, val unit: MeasureUnit) : QuickMessage
    data class Created(val name: String, val quantity: Quantity) : QuickMessage
    data class Unreadable(val code: String) : QuickMessage
    data class Archived(val name: String) : QuickMessage
}

data class QuickAddUiState(
    val arriveAt: StockLocation = StockLocation.DISPLAY,
    val manualCode: String = "",
    val panel: QuickPanel? = null,
    val message: QuickMessage? = null,
    /** Lo cargado en esta sesión, lo más reciente primero. */
    val recent: List<QuickMessage> = emptyList(),
    val busy: Boolean = false,
    val error: DomainError? = null,
)

/**
 * Registro rápido con cámara en modo continuo (paso 2): leer, sumar stock o dar de alta, y volver a la cámara.
 * Toda compra registrada aquí crea un lote con su costo, igual que una entrada normal.
 */
@HiltViewModel
class QuickAddViewModel @Inject constructor(
    private val lookup: LookupScannedCodeUseCase,
    private val addStock: QuickAddStockUseCase,
    private val registerProduct: QuickRegisterProductUseCase,
    observeSettings: ObserveBusinessSettingsUseCase,
) : ViewModel() {
    private val _state = MutableStateFlow(QuickAddUiState())
    val state: StateFlow<QuickAddUiState> = _state.asStateFlow()

    val currency: StateFlow<String?> = observeSettings().map { it?.currency }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun onArriveAt(location: StockLocation) = _state.update { it.copy(arriveAt = location) }
    fun onManualCode(value: String) = _state.update { it.copy(manualCode = value) }

    fun onManualSubmit() {
        val code = _state.value.manualCode.trim()
        if (code.isEmpty()) return
        _state.update { it.copy(manualCode = "") }
        onCode(code)
    }

    /** Código leído por la cámara o el lector. Se ignora mientras hay un formulario abierto. */
    fun onCode(code: String) {
        val s = _state.value
        if (s.panel != null || s.busy) return
        _state.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            val panel: QuickPanel?
            val message: QuickMessage?
            when (val found = lookup(code)) {
                is ScanLookup.Existing -> {
                    panel = QuickPanel.AddStock(
                        product = found.product,
                        stock = found.stock,
                        lastCost = found.lastCost,
                        cost = found.lastCost?.let(Formatters::moneyInput).orEmpty(),
                    )
                    message = null
                }
                is ScanLookup.New -> { panel = QuickPanel.NewProduct(found.barcode); message = null }
                is ScanLookup.Unreadable -> { panel = null; message = QuickMessage.Unreadable(found.code) }
                is ScanLookup.Archived -> { panel = null; message = QuickMessage.Archived(found.product.name) }
            }
            _state.update { it.copy(busy = false, panel = panel, message = message ?: it.message) }
        }
    }

    fun onNoBarcode() {
        if (_state.value.panel != null) return
        _state.update { it.copy(panel = QuickPanel.NewProduct(barcode = null), error = null) }
    }

    fun onCancel() = _state.update { it.copy(panel = null, error = null) }

    fun onQuantity(value: String) = updatePanel(
        add = { it.copy(quantity = value) },
        new = { it.copy(quantity = value) },
    )
    fun onCost(value: String) = updatePanel(add = { it.copy(cost = value) }, new = { it.copy(cost = value) })
    fun onName(value: String) = updatePanel(add = { it }, new = { it.copy(name = value) })
    fun onPrice(value: String) = updatePanel(add = { it }, new = { it.copy(price = value) })

    private fun updatePanel(add: (QuickPanel.AddStock) -> QuickPanel.AddStock, new: (QuickPanel.NewProduct) -> QuickPanel.NewProduct) =
        _state.update {
            when (val p = it.panel) {
                is QuickPanel.AddStock -> it.copy(panel = add(p))
                is QuickPanel.NewProduct -> it.copy(panel = new(p))
                null -> it
            }
        }

    fun save() {
        val s = _state.value
        if (s.busy) return
        when (val panel = s.panel) {
            is QuickPanel.AddStock -> saveStock(panel, s.arriveAt)
            is QuickPanel.NewProduct -> saveNew(panel, s.arriveAt)
            null -> Unit
        }
    }

    private fun saveStock(panel: QuickPanel.AddStock, arriveAt: StockLocation) {
        val quantity = FieldValidators.quantity(panel.quantity, panel.product.unit)
        val cost = FieldValidators.money(panel.cost, Field.UNIT_COST)
        invalidOf(quantity, cost)?.let { e -> _state.update { it.copy(error = e) }; return }
        submit {
            when (val r = addStock(panel.product.id, quantity.valueOrNull!!, cost.valueOrNull!!, arriveAt)) {
                is Outcome.Failure -> r.error
                is Outcome.Success -> {
                    finish(QuickMessage.Added(panel.product.name, quantity.valueOrNull!!, panel.product.unit))
                    null
                }
            }
        }
    }

    private fun saveNew(panel: QuickPanel.NewProduct, arriveAt: StockLocation) {
        val price = FieldValidators.money(panel.price, Field.SALE_PRICE)
        val cost = FieldValidators.money(panel.cost, Field.UNIT_COST)
        val quantity = FieldValidators.quantity(panel.quantity, MeasureUnit.UND)
        invalidOf(price, cost, quantity)?.let { e ->
            // El nombre se valida en el caso de uso; se muestran juntos todos los errores.
            val name = FieldValidators.productName(panel.name).errorsOrEmpty
            _state.update { it.copy(error = DomainError.Invalid(name + e.errors)) }
            return
        }
        submit {
            val form = QuickProductForm(
                barcode = panel.barcode,
                name = panel.name,
                salePrice = price.valueOrNull!!,
                unitCost = cost.valueOrNull!!,
                quantity = quantity.valueOrNull!!,
                arriveAt = arriveAt,
            )
            when (val r = registerProduct(form)) {
                is Outcome.Failure -> r.error
                is Outcome.Success -> {
                    finish(QuickMessage.Created(r.value.product.name, form.quantity))
                    null
                }
            }
        }
    }

    private fun submit(block: suspend () -> DomainError?) {
        _state.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            val error = block()
            _state.update { it.copy(busy = false, error = error) }
        }
    }

    /** Cierra el formulario y vuelve a la cámara. */
    private fun finish(message: QuickMessage) = _state.update {
        it.copy(panel = null, message = message, recent = (listOf(message) + it.recent).take(MAX_RECENT))
    }

    private fun invalidOf(vararg results: ValidationResult<*>): DomainError.Invalid? {
        val errors = results.flatMap { it.errorsOrEmpty }
        return if (errors.isEmpty()) null else DomainError.Invalid(errors)
    }

    private companion object {
        const val MAX_RECENT = 30
    }
}
