package com.inventaux.inventory.feature.movements

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.inventaux.inventory.core.domain.model.DomainError
import com.inventaux.inventory.core.domain.model.HistoryFilter
import com.inventaux.inventory.core.domain.model.MovementEntry
import com.inventaux.inventory.core.domain.model.Outcome
import com.inventaux.inventory.core.domain.model.ProductWithStock
import com.inventaux.inventory.core.domain.usecase.CorrectMovementUseCase
import com.inventaux.inventory.core.domain.usecase.ObserveBusinessSettingsUseCase
import com.inventaux.inventory.core.domain.usecase.ObserveDevicesUseCase
import com.inventaux.inventory.core.domain.usecase.ObserveHistoryUseCase
import com.inventaux.inventory.core.domain.usecase.ObserveProductUseCase
import com.inventaux.inventory.core.model.Device
import com.inventaux.inventory.core.model.DeviceId
import com.inventaux.inventory.core.model.MovementType
import com.inventaux.inventory.core.model.ProductId
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

enum class Period { TODAY, WEEK, MONTH, ALL }

data class HistoryFilters(
    val period: Period = Period.WEEK,
    val type: MovementType? = null,
    val deviceId: DeviceId? = null,
    val productId: ProductId? = null,
)

data class CorrectionState(val entry: MovementEntry, val note: String = "", val error: DomainError? = null)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HistoryViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    observeHistory: ObserveHistoryUseCase,
    observeDevices: ObserveDevicesUseCase,
    private val observeProduct: ObserveProductUseCase,
    observeSettings: ObserveBusinessSettingsUseCase,
    private val correctMovement: CorrectMovementUseCase,
) : ViewModel() {
    private val _filters = MutableStateFlow(
        HistoryFilters(
            productId = savedStateHandle.get<String>(MOVEMENT_PRODUCT_ID_ARG)?.let(::ProductId),
        ).let { if (it.productId != null) it.copy(period = Period.ALL) else it },
    )
    val filters: StateFlow<HistoryFilters> = _filters.asStateFlow()

    val entries: StateFlow<List<MovementEntry>?> = _filters
        .flatMapLatest { f -> observeHistory(f.toQuery()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val devices: StateFlow<List<Device>> = observeDevices()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val product: StateFlow<ProductWithStock?> = _filters
        .flatMapLatest { f -> f.productId?.let(observeProduct::invoke) ?: flowOf(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val currency: StateFlow<String?> = observeSettings().map { it?.currency }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _correction = MutableStateFlow<CorrectionState?>(null)
    val correction: StateFlow<CorrectionState?> = _correction.asStateFlow()

    fun onPeriod(p: Period) = _filters.update { it.copy(period = p) }
    fun onType(t: MovementType?) = _filters.update { it.copy(type = t) }
    fun onDevice(d: DeviceId?) = _filters.update { it.copy(deviceId = d) }
    fun clearProduct() = _filters.update { it.copy(productId = null) }

    fun startCorrection(entry: MovementEntry) { _correction.value = CorrectionState(entry) }
    fun onCorrectionNote(v: String) = _correction.update { it?.copy(note = v) }
    fun cancelCorrection() { _correction.value = null }

    fun confirmCorrection() {
        val s = _correction.value ?: return
        viewModelScope.launch {
            when (val result = correctMovement(s.entry.movement.id, s.note.ifBlank { null })) {
                is Outcome.Failure -> _correction.update { it?.copy(error = result.error) }
                is Outcome.Success -> _correction.value = null
            }
        }
    }

    private fun HistoryFilters.toQuery(): HistoryFilter {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val from = when (period) {
            Period.TODAY -> today
            Period.WEEK -> today.minusDays(6)
            Period.MONTH -> today.minusDays(29)
            Period.ALL -> null
        }?.atStartOfDay(zone)?.toInstant()?.toEpochMilli()
        return HistoryFilter(from = from, productId = productId, type = type, deviceId = deviceId, limit = LIMIT)
    }

    companion object {
        const val LIMIT = 500
    }
}
