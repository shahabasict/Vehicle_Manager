package com.vehiclemanager.app.ui.garagespend

import com.vehiclemanager.app.ui.components.vmTag
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.vehiclemanager.app.ui.TestTags
import com.vehiclemanager.app.ui.components.LoadingState
import com.vehiclemanager.app.ui.components.SectionHeader
import com.vehiclemanager.app.ui.components.VmCard
import com.vehiclemanager.app.ui.components.VmTopBar
import com.vehiclemanager.app.ui.format.icon
import com.vehiclemanager.app.ui.format.label
import com.vehiclemanager.app.ui.spend.BarRow
import com.vehiclemanager.app.ui.spend.TotalCard
import com.vehiclemanager.app.ui.spend.YearSelector
import com.vehiclemanager.domain.logic.GarageSpendSummary
import com.vehiclemanager.domain.usecase.ObserveGarageSpendUseCase
import com.vehiclemanager.domain.util.Clock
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

data class GarageSpendUiState(
    val isLoading: Boolean = true,
    val year: Int = 0,
    val years: List<Int> = emptyList(),
    val summary: GarageSpendSummary? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class GarageSpendViewModel @Inject constructor(observeSpend: ObserveGarageSpendUseCase, clock: Clock) : ViewModel() {
    private val currentYear = clock.today().year
    private val year = MutableStateFlow(currentYear)

    val uiState: StateFlow<GarageSpendUiState> = combine(
        year.flatMapLatest { observeSpend(it) },
        observeSpend.years(currentYear),
    ) { summary, years -> GarageSpendUiState(false, summary.year, years, summary) }
        .catch { emit(GarageSpendUiState(isLoading = false, year = year.value, years = listOf(currentYear), summary = GarageSpendSummary.empty(year.value))) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GarageSpendUiState(year = currentYear))

    fun setYear(y: Int) { year.value = y }
}

@Composable
fun GarageSpendRoute(onBack: () -> Unit, onOpenVehicle: (String) -> Unit, vm: GarageSpendViewModel = hiltViewModel()) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    Scaffold(topBar = { VmTopBar("Spending", onBack = onBack) }, containerColor = MaterialTheme.colorScheme.background) { padding ->
        val s = state.summary
        if (state.isLoading || s == null) { LoadingState(Modifier.padding(padding)); return@Scaffold }
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            YearSelector(state.year, state.years, vm::setYear)
            TotalCard(
                "All vehicles in ${state.year}", s.totalPaise,
                "${s.entryCount} entries across ${s.byVehicle.size} vehicles", TestTags.GS_TOTAL,
            )
            SectionHeader("By vehicle")
            VmCard(Modifier.vmTag(TestTags.GS_BY_VEHICLE)) {
                if (s.byVehicle.isEmpty()) Text("No vehicles yet", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val max = s.byVehicle.maxOfOrNull { it.totalPaise }?.takeIf { it > 0 } ?: 1L
                s.byVehicle.forEach { v ->
                    BarRow(null, v.vehicleName, v.regNumber, v.totalPaise, v.totalPaise.toFloat() / max, onClick = { onOpenVehicle(v.vehicleId) })
                }
            }
            SectionHeader("By category")
            VmCard {
                val max = s.byCategory.values.maxOrNull()?.takeIf { it > 0 } ?: 1L
                s.byCategory.forEach { (c, amount) -> BarRow(c.icon(), c.label(), null, amount, amount.toFloat() / max) }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "Totals include archived vehicles. Amounts come from logs.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(32.dp))
        }
    }
}
