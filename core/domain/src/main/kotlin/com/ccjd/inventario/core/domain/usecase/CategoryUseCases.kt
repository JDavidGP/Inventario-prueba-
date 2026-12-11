package com.ccjd.inventario.core.domain.usecase

import com.ccjd.inventario.core.domain.model.DomainError
import com.ccjd.inventario.core.domain.model.Outcome
import com.ccjd.inventario.core.domain.model.collectErrors
import com.ccjd.inventario.core.domain.model.failure
import com.ccjd.inventario.core.domain.model.invalid
import com.ccjd.inventario.core.domain.model.success
import com.ccjd.inventario.core.domain.repository.BusinessRepository
import com.ccjd.inventario.core.domain.repository.CategoryRepository
import com.ccjd.inventario.core.domain.repository.IdGenerator
import com.ccjd.inventario.core.domain.repository.TimeProvider
import com.ccjd.inventario.core.model.Category
import com.ccjd.inventario.core.model.CategoryId
import com.ccjd.inventario.core.validation.Field
import com.ccjd.inventario.core.validation.FieldValidators
import com.ccjd.inventario.core.validation.ValidationError
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** Prefijos sugeridos (docs/ARQUITECTURA.md, sección 8.1). El negocio puede usar otros. */
object SuggestedCategories {
    val ALL: List<Pair<String, String>> = listOf(
        "ABA" to "Abarrotes", "BEB" to "Bebidas", "LAC" to "Lácteos", "CAR" to "Carnes y embutidos",
        "FRU" to "Frutas y verduras", "LIM" to "Limpieza", "HIG" to "Higiene personal", "SNK" to "Snacks y golosinas",
        "FER" to "Ferretería general", "ELE" to "Eléctrico", "PLO" to "Plomería", "PIN" to "Pinturas",
        "HER" to "Herramientas", "TOR" to "Tornillería", "CON" to "Construcción", "VAR" to "Varios",
    )
}

/** Crea una categoría con prefijo único de 3 letras (E2-1). El prefijo no cambia después. */
class CreateCategoryUseCase @Inject constructor(
    private val categories: CategoryRepository,
    private val business: BusinessRepository,
    private val ids: IdGenerator,
    private val time: TimeProvider,
) {
    suspend operator fun invoke(prefix: String, name: String): Outcome<Category> {
        val prefixResult = FieldValidators.categoryPrefix(prefix)
        val nameResult = FieldValidators.categoryName(name)
        collectErrors(prefixResult, nameResult)?.let { return failure(it) }
        val self = business.selfDevice() ?: return failure(DomainError.BusinessNotConfigured)
        val validPrefix = prefixResult.valueOrNull!!
        if (categories.byPrefix(validPrefix) != null) return invalid(ValidationError.Duplicate(Field.CATEGORY_PREFIX))

        val category = Category(CategoryId(ids.newId()), validPrefix, nameResult.valueOrNull!!, time.now(), self.id)
        categories.insert(category)
        return success(category)
    }
}

/** Cambia el nombre de una categoría; el prefijo se mantiene. */
class RenameCategoryUseCase @Inject constructor(
    private val categories: CategoryRepository,
    private val business: BusinessRepository,
    private val time: TimeProvider,
) {
    suspend operator fun invoke(id: CategoryId, name: String): Outcome<Category> {
        val nameResult = FieldValidators.categoryName(name)
        collectErrors(nameResult)?.let { return failure(it) }
        val self = business.selfDevice() ?: return failure(DomainError.BusinessNotConfigured)
        val current = categories.byId(id) ?: return failure(DomainError.NotFound)
        val updated = current.copy(name = nameResult.valueOrNull!!, updatedAt = time.now(), updatedBy = self.id)
        categories.update(updated)
        return success(updated)
    }
}

class ObserveCategoriesUseCase @Inject constructor(private val categories: CategoryRepository) {
    operator fun invoke(): Flow<List<Category>> = categories.observeAll()
}
