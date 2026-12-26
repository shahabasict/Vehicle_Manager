package com.vehiclemanager.app.ui.garage

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vehiclemanager.domain.model.VehicleStatus
import com.vehiclemanager.domain.usecase.AttentionItem
import com.vehiclemanager.domain.usecase.ObserveGarageUseCase
import com.vehiclemanager.domain.usecase.VehicleCardData
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

enum class GarageFilter { ACTIVE, ARCHIVED }

sealed interface GarageUiState {
    data object Loading : GarageUiState
    data class Content(
        val cards: List<VehicleCardData>,
        val attention: List<AttentionItem>,
        val filter: GarageFilter,
        val activeCount: Int,
        val archivedCount: Int,
        val isEmpty: Boolean,
    ) : GarageUiState
    data class Error(val message: String) : GarageUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class GarageViewModel @Inject constructor(private val observeGarage: ObserveGarageUseCase) : ViewModel() {
    private val filter = MutableStateFlow(GarageFilter.ACTIVE)
    private val retries = MutableStateFlow(0)

    val uiState: StateFlow<GarageUiState> = retries.flatMapLatest {
        combine(observeGarage(), filter) { overview, f ->
            val active = overview.cards.filter { it.vehicle.status != VehicleStatus.ARCHIVED }
            val archived = overview.cards.filter { it.vehicle.status == VehicleStatus.ARCHIVED }
            GarageUiState.Content(
                cards = if (f == GarageFilter.ACTIVE) active else archived,
                attention = overview.attention,
                filter = f,
                activeCount = active.size,
                archivedCount = archived.size,
                isEmpty = overview.cards.isEmpty(),
            ) as GarageUiState
        }.catch { emit(GarageUiState.Error(it.message ?: "Couldn't load your vehicles")) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GarageUiState.Loading)

    fun setFilter(f: GarageFilter) { filter.value = f }
    fun retry() { retries.value++ }
}
