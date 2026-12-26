package com.vehiclemanager.app.ui.vehicleform

import com.vehiclemanager.app.ui.components.vmTag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vehiclemanager.app.ui.TestTags
import com.vehiclemanager.app.ui.components.ChipPicker
import com.vehiclemanager.app.ui.components.LoadingState
import com.vehiclemanager.app.ui.components.SegmentedPicker
import com.vehiclemanager.app.ui.components.VmTextField
import com.vehiclemanager.app.ui.components.VmTopBar
import com.vehiclemanager.app.ui.format.label
import com.vehiclemanager.domain.model.Field
import com.vehiclemanager.domain.model.FuelType
import com.vehiclemanager.domain.model.VehicleCategory
import com.vehiclemanager.domain.model.VehicleStatus

@Composable
fun VehicleFormRoute(onBack: () -> Unit, onSaved: (String, Boolean) -> Unit, vm: VehicleFormViewModel = hiltViewModel()) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) {
        vm.effects.collect { if (it is VehicleFormEffect.Saved) onSaved(it.vehicleId, it.created) }
    }
    VehicleFormScreen(state, onBack, vm::onName, vm::onRegNumber, vm::onCategory, vm::onFuel, vm::onOdometer, vm::onStatus, vm::save)
}

@Composable
fun VehicleFormScreen(
    state: VehicleFormUiState,
    onBack: () -> Unit,
    onName: (String) -> Unit,
    onReg: (String) -> Unit,
    onCategory: (VehicleCategory) -> Unit,
    onFuel: (FuelType) -> Unit,
    onOdometer: (String) -> Unit,
    onStatus: (VehicleStatus) -> Unit,
    onSave: () -> Unit,
) {
    Scaffold(
        topBar = { VmTopBar(if (state.isEdit) "Edit vehicle" else "Add vehicle", onBack = onBack) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        if (state.isLoading) { LoadingState(Modifier.padding(padding)); return@Scaffold }
        Column(Modifier.fillMaxSize().padding(padding).imePadding().navigationBarsPadding()) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                VmTextField(state.name, onName, "Vehicle name", supporting = "e.g. Family Swift", error = state.errors[Field.NAME],
                    maxLength = 40, capitalization = KeyboardCapitalization.Words, tag = TestTags.VF_NAME)
                VmTextField(state.regNumber, onReg, "Registration number", supporting = "e.g. KL 01 AB 1234",
                    error = state.errors[Field.REG_NUMBER], maxLength = 15, capitalization = KeyboardCapitalization.Characters, tag = TestTags.VF_REG)
                FieldLabel("Type")
                SegmentedPicker(VehicleCategory.entries, state.category, { it.label() }, onCategory, TestTags::vfCategory)
                FieldLabel("Fuel")
                SegmentedPicker(FuelType.entries, state.fuelType, { it.label() }, onFuel, TestTags::vfFuel)
                VmTextField(state.odometerText, onOdometer, "Current odometer", suffix = "km", error = state.errors[Field.ODOMETER],
                    keyboardType = KeyboardType.Number, imeAction = ImeAction.Done, maxLength = 9, tag = TestTags.VF_ODOMETER)
                if (state.isEdit) {
                    FieldLabel("Status")
                    ChipPicker(VehicleStatus.entries, state.status, { it.label() }, onStatus, TestTags::vfStatus)
                }
            }
            Button(
                onClick = onSave,
                enabled = !state.isSaving,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().padding(16.dp).height(52.dp).vmTag(TestTags.VF_SAVE),
            ) {
                if (state.isSaving) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Text("Save")
            }
        }
    }
}

@Composable
fun FieldLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
