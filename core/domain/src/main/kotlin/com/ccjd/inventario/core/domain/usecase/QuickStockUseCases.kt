package com.ccjd.inventario.core.domain.usecase

import com.ccjd.inventario.core.domain.model.DomainError
import com.ccjd.inventario.core.domain.model.Outcome
import com.ccjd.inventario.core.domain.model.failure
import com.ccjd.inventario.core.domain.model.success
import com.ccjd.inventario.core.domain.repository.BusinessRepository
import com.ccjd.inventario.core.domain.repository.CategoryRepository
import com.ccjd.inventario.core.domain.repository.IdGenerator
import com.ccjd.inventario.core.domain.repository.MovementRepository
import com.ccjd.inventario.core.domain.repository.ProductRepository
import com.ccjd.inventario.core.domain.repository.TimeProvider
import com.ccjd.inventario.core.model.Category
import com.ccjd.inventario.core.model.CategoryId
import com.ccjd.inventario.core.model.MeasureUnit
import com.ccjd.inventario.core.model.Money
import com.ccjd.inventario.core.model.Movement
import com.ccjd.inventario.core.model.MovementReason
import com.ccjd.inventario.core.model.MovementType
import com.ccjd.inventario.core.model.Product
import com.ccjd.inventario.core.model.ProductId
import com.ccjd.inventario.core.model.Quantity
import com.ccjd.inventario.core.model.StockLocation
import com.ccjd.inventario.core.validation.Barcodes
import com.ccjd.inventario.core.validation.Field
import com.ccjd.inventario.core.validation.FieldValidators
import com.ccjd.inventario.core.validation.ValidationError
import javax.inject.Inject

/** Resultado de leer un código en el registro rápido. */
sealed interface ScanLookup {
    /**
     * El producto ya existe: se pide la cantidad que llega.
     * @property stock cantidad total actual.
     * @property lastCost costo de la última compra (o el promedio) para proponerlo; null si nunca tuvo costo.
     */
    data class Existing(val product: Product, val stock: Quantity, val lastCost: Money?) : ScanLookup

    /** Código de barras válido que no tiene producto: se abre el formulario mínimo. */
    data class New(val barcode: String) : ScanLookup

    /** No es un código de barras EAN/UPC válido ni un código interno de la app. */
    data class Unreadable(val code: String) : ScanLookup

    /** El producto existe pero está archivado: no admite entradas. */
    data class Archived(val product: Product) : ScanLookup
}

/** Busca el código leído por la cámara o el lector (registro rápido, paso 2). */
class LookupScannedCodeUseCase @Inject constructor(
    private val findProduct: FindProductByCodeUseCase,
    private val movements: MovementRepository,
) {
    suspend operator fun invoke(raw: String): ScanLookup {
        val code = raw.trim()
        val product = findProduct(code)
        if (product != null) {
            if (product.archived) return ScanLookup.Archived(product)
            val stock = movements.stockOf(product.id)
            val lastPurchase = movements.movementsFor(product.id)
                .lastOrNull { it.type == MovementType.IN && it.reason == MovementReason.PURCHASE && it.unitCost != null }
            val lastCost = lastPurchase?.unitCost ?: stock.averageCost.takeIf { it.cents > 0 }
            return ScanLookup.Existing(product, stock.quantity, lastCost)
        }
        val barcode = Barcodes.validate(code).valueOrNull ?: return ScanLookup.Unreadable(code)
        return ScanLookup.New(barcode)
    }
}

/**
 * Suma stock a un producto que ya existe: una compra que crea un lote.
 * El costo de compra es obligatorio porque con él se calcula la ganancia.
 * Un producto que se vende desde el almacén siempre entra al almacén.
 */
class QuickAddStockUseCase @Inject constructor(
    private val products: ProductRepository,
    private val registerEntry: RegisterEntryUseCase,
) {
    suspend operator fun invoke(
        productId: ProductId,
        quantity: Quantity,
        unitCost: Money,
        arriveAt: StockLocation,
    ): Outcome<Movement> {
        val product = products.byId(productId) ?: return failure(DomainError.NotFound)
        val errors = buildList {
            if (!quantity.isPositive) add(ValidationError.MustBePositive(Field.QUANTITY))
            if (unitCost.cents <= 0) add(ValidationError.MustBePositive(Field.UNIT_COST))
        }
        if (errors.isNotEmpty()) return failure(DomainError.Invalid(errors))
        return registerEntry(
            productId = product.id,
            quantity = quantity,
            reason = MovementReason.PURCHASE,
            unitCost = unitCost,
            note = QUICK_NOTE,
            arriveAt = if (product.sellsFromStorage) StockLocation.STORAGE else arriveAt,
        )
    }

    companion object {
        /** Nota que llevan los movimientos del registro rápido (se ve en el historial). */
        const val QUICK_NOTE = "Registro rápido"
    }
}

/** Datos del formulario mínimo de producto nuevo. */
data class QuickProductForm(
    /** Código de barras leído; null = producto sin código (la app genera uno propio). */
    val barcode: String?,
    val name: String,
    val salePrice: Money,
    val unitCost: Money,
    val quantity: Quantity,
    val arriveAt: StockLocation,
)

data class QuickProductResult(val product: Product, val entry: Movement)

/**
 * Alta mínima desde el registro rápido: nombre, precio de venta, costo de compra y cantidad.
 * El producto va a la categoría "Varios" (se crea si no existe) en unidades; luego se puede editar.
 * Sin código de barras, la app le genera uno propio (EAN-13 interno con prefijo 20) para imprimir y escanear;
 * en las tablets K–Z, que no admiten ese formato, queda solo con su código interno PPP-LNNNN-C.
 */
class QuickRegisterProductUseCase @Inject constructor(
    private val products: ProductRepository,
    private val categories: CategoryRepository,
    private val business: BusinessRepository,
    private val ids: IdGenerator,
    private val time: TimeProvider,
    private val registerProduct: RegisterProductUseCase,
    private val registerEntry: RegisterEntryUseCase,
) {
    suspend operator fun invoke(form: QuickProductForm): Outcome<QuickProductResult> {
        business.selfDevice() ?: return failure(DomainError.BusinessNotConfigured)
        // Se valida todo antes de crear el producto, para no dejarlo a medias sin su entrada.
        val errors = buildList {
            addAll(FieldValidators.productName(form.name).errorsOrEmpty)
            if (form.salePrice.cents <= 0) add(ValidationError.MustBePositive(Field.SALE_PRICE))
            if (form.unitCost.cents <= 0) add(ValidationError.MustBePositive(Field.UNIT_COST))
            if (!form.quantity.isPositive) add(ValidationError.MustBePositive(Field.QUANTITY))
            if (form.quantity.milli % Quantity.SCALE != 0L) add(ValidationError.DecimalsNotAllowed(Field.QUANTITY))
            if (form.barcode != null) {
                val barcode = Barcodes.validate(form.barcode)
                addAll(barcode.errorsOrEmpty)
                barcode.valueOrNull?.let { if (products.byBarcode(it) != null) add(ValidationError.Duplicate(Field.BARCODE)) }
            }
        }
        if (errors.isNotEmpty()) return failure(DomainError.Invalid(errors))

        val category = defaultCategory()
        val productForm = ProductForm(
            name = form.name,
            categoryId = category.id,
            unit = MeasureUnit.UND,
            salePrice = form.salePrice,
            minStock = Quantity.ZERO,
            barcode = form.barcode,
            generateBarcode = form.barcode == null,
        )
        var created = registerProduct(productForm)
        if (created is Outcome.Failure && created.error == DomainError.InternalBarcodeUnavailable) {
            created = registerProduct(productForm.copy(generateBarcode = false))
        }
        val product = when (created) {
            is Outcome.Failure -> return created
            is Outcome.Success -> created.value
        }
        val entry = when (
            val r = registerEntry(
                product.id, form.quantity, MovementReason.PURCHASE, form.unitCost,
                note = QuickAddStockUseCase.QUICK_NOTE, arriveAt = form.arriveAt,
            )
        ) {
            is Outcome.Failure -> return r
            is Outcome.Success -> r.value
        }
        return success(QuickProductResult(product, entry))
    }

    private suspend fun defaultCategory(): Category {
        categories.byPrefix(DEFAULT_PREFIX)?.let { return it }
        val self = business.selfDevice()!!
        val category = Category(
            CategoryId(ids.newId()), DEFAULT_PREFIX, DEFAULT_NAME, time.now(), self.id,
        )
        categories.insert(category)
        return category
    }

    companion object {
        const val DEFAULT_PREFIX = "VAR"
        const val DEFAULT_NAME = "Varios"
    }
}
