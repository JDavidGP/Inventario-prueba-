package com.inventaux.inventory.feature.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.inventaux.inventory.core.domain.model.DomainError
import com.inventaux.inventory.core.domain.model.Outcome
import com.inventaux.inventory.core.domain.usecase.CreateCategoryUseCase
import com.inventaux.inventory.core.domain.usecase.ObserveCategoriesUseCase
import com.inventaux.inventory.core.domain.usecase.RenameCategoryUseCase
import com.inventaux.inventory.core.domain.usecase.SuggestedCategories
import com.inventaux.inventory.core.model.Category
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

data class CategoryFormState(
    val prefix: String = "",
    val name: String = "",
    val saving: Boolean = false,
    val error: DomainError? = null,
)

data class RenameState(val category: Category, val name: String, val error: DomainError? = null)

@HiltViewModel
class CategoriesViewModel @Inject constructor(
    observeCategories: ObserveCategoriesUseCase,
    private val createCategory: CreateCategoryUseCase,
    private val renameCategory: RenameCategoryUseCase,
) : ViewModel() {
    val categories: StateFlow<List<Category>?> = observeCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Sugerencias cuyo prefijo todavía no se usa. */
    val suggestions: StateFlow<List<Pair<String, String>>> = observeCategories()
        .map { used -> SuggestedCategories.ALL.filter { (prefix, _) -> used.none { it.prefix == prefix } } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _form = MutableStateFlow(CategoryFormState())
    val form: StateFlow<CategoryFormState> = _form.asStateFlow()

    private val _rename = MutableStateFlow<RenameState?>(null)
    val rename: StateFlow<RenameState?> = _rename.asStateFlow()

    fun onPrefix(v: String) = _form.update { it.copy(prefix = v.take(3).uppercase()) }
    fun onName(v: String) = _form.update { it.copy(name = v) }
    fun useSuggestion(prefix: String, name: String) = _form.update { it.copy(prefix = prefix, name = name, error = null) }

    fun create() {
        val s = _form.value
        if (s.saving) return
        _form.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            when (val result = createCategory(s.prefix, s.name)) {
                is Outcome.Failure -> _form.update { it.copy(saving = false, error = result.error) }
                is Outcome.Success -> _form.value = CategoryFormState()
            }
        }
    }

    fun startRename(category: Category) { _rename.value = RenameState(category, category.name) }
    fun onRenameText(v: String) = _rename.update { it?.copy(name = v) }
    fun cancelRename() { _rename.value = null }

    fun confirmRename() {
        val s = _rename.value ?: return
        viewModelScope.launch {
            when (val result = renameCategory(s.category.id, s.name)) {
                is Outcome.Failure -> _rename.update { it?.copy(error = result.error) }
                is Outcome.Success -> _rename.value = null
            }
        }
    }
}
