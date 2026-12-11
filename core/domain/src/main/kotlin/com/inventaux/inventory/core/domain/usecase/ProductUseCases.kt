package com.inventaux.inventory.core.domain.usecase

import com.inventaux.inventory.core.domain.model.DomainError
import com.inventaux.inventory.core.domain.model.Outcome
import com.inventaux.inventory.core.domain.model.ProductWithStock
import com.inventaux.inventory.core.domain.model.failure
import com.inventaux.inventory.core.domain.model.success
import com.inventaux.inventory.core.domain.repository.BusinessRepository
import com.inventaux.inventory.core.domain.repository.CategoryRepository
import com.inventaux.inventory.core.domain.repository.IdGenerator
import com.inventaux.inventory.core.domain.repository.MovementRepository
import com.inventaux.inventory.core.domain.repository.ProductRepository
import com.inventaux.inventory.core.domain.repository.TimeProvider
import com.inventaux.inventory.core.model.CategoryId
import com.inventaux.inventory.core.model.Device
import com.inventaux.inventory.core.model.MeasureUnit
import com.inventaux.inventory.core.model.Money
import com.inventaux.inventory.core.model.Product
import com.inventaux.inventory.core.model.ProductId
import com.inventaux.inventory.core.model.Quantity
import com.inventaux.inventory.core.validation.Barcodes
import com.inventaux.inventory.core.validation.Field
import com.inventaux.inventory.core.validation.FieldValidators
import com.inventaux.inventory.core.validation.ProductCode
import com.inventaux.inventory.core.validation.ProductCodes
import com.inventaux.inventory.core.validation.ValidationError
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** Datos editables de un producto. El código interno no está aquí: se genera y nunca cambia. */
data class ProductForm(
    val name: String,
    val categoryId: CategoryId,
    val unit: MeasureUnit,
    val salePrice: Money,
    val minStock: Quantity,
    /** Código de barras del fabricante; vacío o null = sin código. */
    val barcode: String? = null,
    /** Generar un EAN-13 interno (prefijo 20) si no hay código del fabricante (E2-4). */
    val generateBarcode: Boolean = false,
    /** Se vende directo del almacén, sin pasar por exhibición. */
    val sellsFromStorage: Boolean = false,
)

/** Validaciones comunes de alta y edición. Devuelve el nombre normalizado y el código de barras validado. */
internal class ProductFormValidator(
    private val products: ProductRepository,
    private val categories: CategoryRepository,
) {
    data class Checked(val name: String, val barcode: String?)

    suspend fun check(form: ProductForm, editing: ProductId?): Outcome<Checked> {
        val errors = mutableListOf<ValidationError>()
        val name = FieldValidators.productName(form.name)
        errors += name.errorsOrEmpty
        if (form.salePrice.cents < 0) errors += ValidationError.Negative(Field.SALE_PRICE)
        if (form.minStock.isNegative) errors += ValidationError.Negative(Field.MIN_STOCK)
        if (!form.unit.allowsDecimals && form.minStock.milli % Quantity.SCALE != 0L) {
            errors += ValidationError.DecimalsNotAllowed(Field.MIN_STOCK)
        }
        var barcode: String? = null
        if (!form.barcode.isNullOrBlank()) {
            val result = Barcodes.validate(form.barcode)
            errors += result.errorsOrEmpty
            barcode = result.valueOrNull
            if (barcode != null) {
                val owner = products.byBarcode(barcode)
                if (owner != null && owner.id != editing) errors += ValidationError.Duplicate(Field.BARCODE)
            }
        }
        if (categories.byId(form.categoryId) == null) errors += ValidationError.Required(Field.CATEGORY_NAME)
        if (errors.isNotEmpty()) return failure(DomainError.Invalid(errors))
        return success(Checked(name.valueOrNull!!, barcode))
    }
}

internal suspend fun ProductRepository.generateInternalBarcode(self: Device): Outcome<String> {
    if (self.number !in 0..9) return failure(DomainError.InternalBarcodeUnavailable)
    while (true) {
        val sequence = nextSequence("EAN:${self.letter}")
        if (sequence > 999_999_999L) return failure(DomainError.InternalBarcodeUnavailable)
        val code = Barcodes.internalEan13(self.number, sequence)
        // Un código del fabricante con prefijo 20 podría ocupar el número: se salta.
        if (byBarcode(code) == null) return success(code)
    }
}

/** Registra un producto y genera su código interno `PPP-LNNNN-C` (E2-2, E2-3, E2-4). */
class RegisterProductUseCase @Inject constructor(
    private val products: ProductRepository,
    private val categories: CategoryRepository,
    private val business: BusinessRepository,
    private val ids: IdGenerator,
    private val time: TimeProvider,
) {
    suspend operator fun invoke(form: ProductForm): Outcome<Product> {
        val self = business.selfDevice() ?: return failure(DomainError.BusinessNotConfigured)
        val checked = when (val r = ProductFormValidator(products, categories).check(form, editing = null)) {
            is Outcome.Failure -> return r
            is Outcome.Success -> r.value
        }
        val category = categories.byId(form.categoryId)!!

        val code = nextFreeCode(category.prefix, self) ?: return failure(DomainError.CodeSequenceExhausted)
        val barcode = when {
            checked.barcode != null -> checked.barcode
            form.generateBarcode -> when (val r = products.generateInternalBarcode(self)) {
                is Outcome.Failure -> return r
                is Outcome.Success -> r.value
            }
            else -> null
        }
        val now = time.now()
        val product = Product(
            id = ProductId(ids.newId()),
            code = code.value,
            barcode = barcode,
            name = checked.name,
            categoryId = category.id,
            unit = form.unit,
            salePrice = form.salePrice,
            minStock = form.minStock,
            archived = false,
            sellsFromStorage = form.sellsFromStorage,
            createdAt = now,
            updatedAt = now,
            updatedBy = self.id,
        )
        products.insert(product)
        return success(product)
    }

    /** La secuencia es por prefijo y tablet; un código nunca se reutiliza. */
    private suspend fun nextFreeCode(prefix: String, self: Device): ProductCode? {
        while (true) {
            val sequence = products.nextSequence("CODE:$prefix-${self.letter}")
            if (sequence > ProductCode.MAX_SEQUENCE) return null
            val code = ProductCode(prefix, self.letter, sequence.toInt())
            if (products.byCode(code.value) == null) return code
        }
    }
}

/** Edita nombre, categoría, unidad, precio, mínimo y código de barras; el código interno no cambia (E2-6). */
class UpdateProductUseCase @Inject constructor(
    private val products: ProductRepository,
    private val categories: CategoryRepository,
    private val movements: MovementRepository,
    private val business: BusinessRepository,
    private val time: TimeProvider,
) {
    suspend operator fun invoke(id: ProductId, form: ProductForm): Outcome<Product> {
        val self = business.selfDevice() ?: return failure(DomainError.BusinessNotConfigured)
        val current = products.byId(id) ?: return failure(DomainError.NotFound)
        val checked = when (val r = ProductFormValidator(products, categories).check(form, editing = id)) {
            is Outcome.Failure -> return r
            is Outcome.Success -> r.value
        }
        // Cambiar la unidad cambiaría el significado de las cantidades ya registradas.
        if (form.unit != current.unit && movements.hasMovements(id)) return failure(DomainError.UnitLocked)

        val barcode = when {
            checked.barcode != null -> checked.barcode
            form.generateBarcode -> when (val r = products.generateInternalBarcode(self)) {
                is Outcome.Failure -> return r
                is Outcome.Success -> r.value
            }
            else -> null
        }
        val updated = current.copy(
            name = checked.name,
            categoryId = form.categoryId,
            unit = form.unit,
            salePrice = form.salePrice,
            minStock = form.minStock,
            barcode = barcode,
            sellsFromStorage = form.sellsFromStorage,
            updatedAt = time.now(),
            updatedBy = self.id,
        )
        products.update(updated)
        return success(updated)
    }
}

/** Archiva o restaura un producto (E2-7). Su código nunca se reutiliza. */
class SetProductArchivedUseCase @Inject constructor(
    private val products: ProductRepository,
    private val business: BusinessRepository,
    private val time: TimeProvider,
) {
    suspend operator fun invoke(id: ProductId, archived: Boolean): Outcome<Product> {
        val self = business.selfDevice() ?: return failure(DomainError.BusinessNotConfigured)
        val current = products.byId(id) ?: return failure(DomainError.NotFound)
        val updated = current.copy(archived = archived, updatedAt = time.now(), updatedBy = self.id)
        products.update(updated)
        return success(updated)
    }
}

/** Busca por código (con o sin guiones), código de barras o nombre (E2-5). */
class ObserveProductsUseCase @Inject constructor(private val products: ProductRepository) {
    operator fun invoke(query: String = "", includeArchived: Boolean = false): Flow<List<ProductWithStock>> =
        products.observeProducts(query.trim().take(MAX_QUERY), includeArchived)

    private companion object {
        const val MAX_QUERY = 80
    }
}

class ObserveProductUseCase @Inject constructor(private val products: ProductRepository) {
    operator fun invoke(id: ProductId): Flow<ProductWithStock?> = products.observeProduct(id)
}

/** Busca un producto exacto por código interno (con o sin guiones) o por código de barras. */
class FindProductByCodeUseCase @Inject constructor(private val products: ProductRepository) {
    suspend operator fun invoke(input: String): Product? {
        val text = input.trim()
        if (text.isEmpty()) return null
        if (text.all { it.isDigit() }) products.byBarcode(text)?.let { return it }
        val parsed = ProductCodes.parse(text).valueOrNull ?: return null
        return products.byCode(parsed.value)
    }
}
