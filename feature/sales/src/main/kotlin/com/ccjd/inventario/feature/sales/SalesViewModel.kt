package com.ccjd.inventario.feature.sales

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ccjd.inventario.core.domain.model.Cart
import com.ccjd.inventario.core.domain.model.DomainError
import com.ccjd.inventario.core.domain.model.Outcome
import com.ccjd.inventario.core.domain.model.ProductWithStock
import com.ccjd.inventario.core.domain.model.SaleLine
import com.ccjd.inventario.core.domain.model.SaleMath
import com.ccjd.inventario.core.domain.model.SaleReceipt
import com.ccjd.inventario.core.domain.usecase.FindProductByCodeUseCase
import com.ccjd.inventario.core.domain.usecase.ObserveBusinessSettingsUseCase
import com.ccjd.inventario.core.domain.usecase.ObserveProductUseCase
import com.ccjd.inventario.core.domain.usecase.ObserveProductsUseCase
import com.ccjd.inventario.core.domain.usecase.RegisterSaleUseCase
import com.ccjd.inventario.core.model.Money
import com.ccjd.inventario.core.model.ProductId
import com.ccjd.inventario.core.model.Quantity
import com.ccjd.inventario.core.ui.format.Formatters
import com.ccjd.inventario.core.validation.Field
import com.ccjd.inventario.core.validation.FieldValidators
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Una línea del carrito tal como se muestra: producto, línea calculada y texto de cantidad editable. */
data class CartLineUi(
    val item: ProductWithStock,
    val line: SaleLine,
    val quantityText: String,
    /** La cantidad escrita no es válida (vacía, cero, decimales en unidades enteras…). */
    val quantityInvalid: Boolean,
    /** Lo pedido supera el stock total conocido (se valida de nuevo al cobrar). */
    val exceedsStock: Boolean,
)

data class SalesUiState(
    val lines: List<CartLineUi> = emptyList(),
    val total: Money = Money.ZERO,
    /** "Paga con": importe entregado por el cliente, para calcular el vuelto. */
    val paidText: String = "",
    val paid: Money? = null,
    val change: Money? = null,
    val missing: Money? = null,
    val saving: Boolean = false,
    val notFound: Boolean = false,
    /** Código leído con la cámara que no corresponde a ningún producto. */
    val scannedUnknown: String? = null,
    /** Nombre del último producto agregado con la cámara, para confirmar la lectura. */
    val lastScannedName: String? = null,
    /** La vista de cámara está abierta. */
    val scanning: Boolean = false,
    val error: DomainError? = null,
    /** Producto de la línea que impidió cobrar. */
    val errorProductId: ProductId? = null,
    val lastSale: SaleReceipt? = null,
    /** Vuelto de la última venta, si se indicó con cuánto pagó. */
    val lastChange: Money? = null,
) {
    val canCharge: Boolean get() = lines.isNotEmpty() && lines.none { it.quantityInvalid } && !saving
    val itemCount: Int get() = lines.size
}

/**
 * Pantalla Vender: carrito con calculadora. Se agregan productos buscando o escaneando con un lector,
 * se ajustan cantidades y al cobrar se registra una salida por venta por cada línea, todas juntas.
 */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class SalesViewModel @Inject constructor(
    observeProducts: ObserveProductsUseCase,
    private val observeProduct: ObserveProductUseCase,
    observeSettings: ObserveBusinessSettingsUseCase,
    private val findByCode: FindProductByCodeUseCase,
    private val registerSale: RegisterSaleUseCase,
) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    val results: StateFlow<List<ProductWithStock>> = _query.debounce(150)
        .flatMapLatest { q -> if (q.isBlank()) flowOf(emptyList()) else observeProducts(q).map { it.take(MAX_RESULTS) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val currency: StateFlow<String?> = observeSettings().map { it?.currency }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private var cart = Cart()
    private val items = mutableMapOf<ProductId, ProductWithStock>()
    private val quantityTexts = mutableMapOf<ProductId, String>()
    private val invalid = mutableSetOf<ProductId>()

    private val _state = MutableStateFlow(SalesUiState())
    val state: StateFlow<SalesUiState> = _state.asStateFlow()

    fun onQuery(v: String) {
        _query.value = v
        _state.update { it.copy(notFound = false) }
    }

    /** Enter en el buscador o lectura de un lector de códigos: agrega el producto exacto. */
    fun onSearchSubmit() = viewModelScope.launch {
        val product = findByCode(_query.value)
        if (product == null) {
            // Si la búsqueda por nombre deja un solo resultado, se agrega ese.
            val only = results.value.singleOrNull()
            if (only != null) add(only) else _state.update { it.copy(notFound = true) }
        } else {
            observeProduct(product.id).first()?.let(::add)
        }
    }

    fun toggleScanner() = _state.update { it.copy(scanning = !it.scanning, scannedUnknown = null, lastScannedName = null) }

    /** Código leído con la cámara: agrega el producto igual que el lector o muestra que no existe. */
    fun onScanned(code: String) = viewModelScope.launch {
        val product = scanCandidates(code).firstNotNullOfOrNull { findByCode(it) }
        val item = product?.let { observeProduct(it.id).first() }
        if (item == null) {
            _state.update { it.copy(scannedUnknown = code, lastScannedName = null) }
        } else {
            add(item)
            _state.update { it.copy(scannedUnknown = null, lastScannedName = item.product.name) }
        }
    }

    /** Agrega una unidad del producto (o suma una si ya está en el carrito). */
    fun add(item: ProductWithStock) {
        val id = item.product.id
        items[id] = item
        cart = cart.add(id, Quantity.units(1), item.product.salePrice)
        cart.lines.first { it.productId == id }.let { quantityTexts[id] = Formatters.quantityInput(it.quantity) }
        invalid.remove(id)
        _query.value = ""
        publish(clearResult = true)
    }

    fun increment(id: ProductId) = step(id, Quantity.units(1))
    fun decrement(id: ProductId) = step(id, -Quantity.units(1))

    private fun step(id: ProductId, delta: Quantity) {
        val line = cart.lines.firstOrNull { it.productId == id } ?: return
        val next = line.quantity + delta
        if (!next.isPositive) return
        cart = cart.setQuantity(id, next)
        quantityTexts[id] = Formatters.quantityInput(next)
        invalid.remove(id)
        publish(clearResult = true)
    }

    fun onQuantity(id: ProductId, text: String) {
        val item = items[id] ?: return
        quantityTexts[id] = text
        when (val parsed = FieldValidators.quantity(text, item.product.unit).valueOrNull) {
            null -> invalid.add(id)
            else -> {
                invalid.remove(id)
                cart = cart.setQuantity(id, parsed)
            }
        }
        publish(clearResult = true)
    }

    fun remove(id: ProductId) {
        cart = cart.remove(id)
        items.remove(id)
        quantityTexts.remove(id)
        invalid.remove(id)
        publish(clearResult = true)
    }

    fun clear() {
        cart = cart.clear()
        items.clear()
        quantityTexts.clear()
        invalid.clear()
        _state.update { it.copy(paidText = "") }
        publish(clearResult = true)
    }

    fun onPaid(text: String) {
        _state.update { it.copy(paidText = text) }
        publish(clearResult = false)
    }

    fun charge() {
        val s = _state.value
        if (!s.canCharge) return
        _state.update { it.copy(saving = true, error = null, errorProductId = null) }
        viewModelScope.launch {
            when (val result = registerSale(cart.lines)) {
                is Outcome.Failure -> _state.update {
                    it.copy(
                        saving = false,
                        error = result.error,
                        errorProductId = (result.error as? DomainError.LineFailed)?.productId,
                    )
                }
                is Outcome.Success -> {
                    val change = s.change
                    cart = cart.clear()
                    items.clear()
                    quantityTexts.clear()
                    invalid.clear()
                    _state.update { it.copy(saving = false, paidText = "", lastSale = result.value, lastChange = change) }
                    publish(clearResult = false)
                }
            }
        }
    }

    /** Recalcula líneas, total y vuelto. [clearResult] borra el aviso de la última venta y el error. */
    private fun publish(clearResult: Boolean) {
        val lines = cart.lines.mapNotNull { line ->
            val item = items[line.productId] ?: return@mapNotNull null
            CartLineUi(
                item = item,
                line = line,
                quantityText = quantityTexts[line.productId] ?: Formatters.quantityInput(line.quantity),
                quantityInvalid = line.productId in invalid,
                exceedsStock = line.quantity > item.stock.quantity,
            )
        }
        val total = cart.total
        _state.update { s ->
            val paid = s.paidText.takeIf { it.isNotBlank() }?.let { FieldValidators.money(it, Field.UNIT_PRICE).valueOrNull }
            val change = paid?.let { SaleMath.change(total, it) }
            s.copy(
                lines = lines,
                total = total,
                paid = paid,
                change = change,
                missing = if (paid != null && change == null) total - paid else null,
                notFound = if (clearResult) false else s.notFound,
                error = if (clearResult) null else s.error,
                errorProductId = if (clearResult) null else s.errorProductId,
                lastSale = if (clearResult && lines.isNotEmpty()) null else s.lastSale,
                lastChange = if (clearResult && lines.isNotEmpty()) null else s.lastChange,
            )
        }
    }

    private companion object {
        /**
         * Variantes de un código leído: la cámara entrega UPC-A con 12 dígitos, que en el catálogo puede
         * estar guardado como EAN-13 con un 0 delante, y al revés.
         */
        fun scanCandidates(code: String): List<String> = buildList {
            add(code)
            if (code.length == 12 && code.all(Char::isDigit)) add("0$code")
            if (code.length == 13 && code.startsWith("0") && code.all(Char::isDigit)) add(code.drop(1))
        }

        const val MAX_RESULTS = 20
    }
}
