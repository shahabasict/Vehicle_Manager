package com.vehiclemanager.app.ui.vehicle.spend

import com.vehiclemanager.app.ui.components.vmTag
import com.vehiclemanager.app.navigation.RouteArgs
import com.vehiclemanager.app.navigation.optionalArg
import com.vehiclemanager.app.navigation.requireArg
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.vehiclemanager.app.ui.TestTags
import com.vehiclemanager.app.ui.components.LoadingState
import com.vehiclemanager.app.ui.components.SectionHeader
import com.vehiclemanager.app.ui.components.VmCard
import com.vehiclemanager.app.ui.format.icon
import com.vehiclemanager.app.ui.format.label
import com.vehiclemanager.app.ui.spend.BarRow
import com.vehiclemanager.app.ui.spend.MonthBars
import com.vehiclemanager.app.ui.spend.TotalCard
import com.vehiclemanager.app.ui.spend.YearSelector
import com.vehiclemanager.domain.logic.SpendCalculator
import com.vehiclemanager.domain.logic.SpendSummary
import com.vehiclemanager.domain.repository.LogRepository
import com.vehiclemanager.domain.util.Clock
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class SpendUiState(
    val isLoading: Boolean = true,
    val year: Int = 0,
    val years: List<Int> = emptyList(),
    val summary: SpendSummary? = null,
    val selectedMonth: Int? = null,
    val currentMonth: Int? = null,
)

@HiltViewModel
class SpendViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    logs: LogRepository,
    private val clock: Clock,
) : ViewModel() {
    private val vehicleId = savedStateHandle.requireArg(RouteArgs.VEHICLE_ID)
    private val year = MutableStateFlow(clock.today().year)
    private val selectedMonth = MutableStateFlow<Int?>(null)

    val uiState: StateFlow<SpendUiState> = combine(logs.observeLogs(vehicleId), year, selectedMonth) { list, y, m ->
        val today = clock.today()
        SpendUiState(
            isLoading = false,
            year = y,
            years = SpendCalculator.availableYears(list, today.year),
            summary = SpendCalculator.forVehicle(list, y),
            selectedMonth = m,
            currentMonth = if (y == today.year) today.monthValue - 1 else null,
        )
    }.catch { emit(SpendUiState(isLoading = false)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SpendUiState())

    fun setYear(y: Int) { year.value = y; selectedMonth.value = null }
    fun selectMonth(m: Int) { selectedMonth.value = if (selectedMonth.value == m) null else m }
}

@Composable
fun SpendTab(vm: SpendViewModel = hiltViewModel()) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val summary = state.summary
    if (state.isLoading || summary == null) { LoadingState(); return }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        YearSelector(state.year, state.years, vm::setYear)
        TotalCard("Spent in ${state.year}", summary.totalPaise, "${summary.entryCount} entries", TestTags.SPEND_TOTAL)
        SectionHeader("By category")
        VmCard(Modifier.vmTag(TestTags.SPEND_BY_CATEGORY)) {
            val max = summary.byCategory.values.maxOrNull()?.takeIf { it > 0 } ?: 1L
            summary.byCategory.forEach { (c, amount) -> BarRow(c.icon(), c.label(), null, amount, amount.toFloat() / max) }
        }
        SectionHeader("By month")
        VmCard(Modifier.vmTag(TestTags.SPEND_BY_MONTH)) {
            MonthBars(summary.byMonth, state.selectedMonth, state.currentMonth, vm::selectMonth)
        }
        Spacer(Modifier.height(32.dp))
    }
}
