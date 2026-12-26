package com.vehiclemanager.app.ui.logform

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vehiclemanager.app.ui.TestTags
import com.vehiclemanager.app.ui.common.DeleteAction
import com.vehiclemanager.app.ui.common.FormMode
import com.vehiclemanager.app.ui.common.FormScaffold
import com.vehiclemanager.app.ui.components.ChipPicker
import com.vehiclemanager.app.ui.components.DateField
import com.vehiclemanager.app.ui.components.VmTextField
import com.vehiclemanager.app.ui.format.icon
import com.vehiclemanager.app.ui.format.label
import com.vehiclemanager.domain.logic.Odometer
import com.vehiclemanager.domain.model.Field
import com.vehiclemanager.domain.model.LogCategory

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LogFormRoute(onBack: () -> Unit, vm: LogFormViewModel = hiltViewModel()) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.effects.collect { onBack() } }
    val editable = state.mode != FormMode.READ_ONLY
    FormScaffold(
        title = when (state.mode) { FormMode.CREATE -> "Add log"; FormMode.EDIT -> "Edit log"; FormMode.READ_ONLY -> "Log" },
        isLoading = state.isLoading,
        onBack = onBack,
        showSave = editable,
        isSaving = state.isSaving,
        saveTag = TestTags.LF_SAVE,
        onSave = vm::save,
        delete = if (state.canDelete) DeleteAction(TestTags.LF_DELETE, "Delete this log?", "This removes it for every member.", vm::delete) else null,
    ) {
        ChipPicker(LogCategory.entries, state.category, { it.label() }, vm::onCategory, TestTags::lfCategory, icon = { it.icon() }, enabled = editable)
        VmTextField(state.title, vm::onTitle, "What was done", error = state.errors[Field.TITLE], maxLength = 60,
            enabled = editable, tag = TestTags.LF_TITLE)
        if (editable) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                titleSuggestions(state.category).forEach { s -> SuggestionChip(onClick = { vm.onTitle(s) }, label = { Text(s) }) }
            }
        }
        DateField(state.date, vm::onDate, "Date", TestTags.LF_DATE, error = state.errors[Field.DATE], allowFuture = false, enabled = editable)
        VmTextField(state.odometerText, vm::onOdometer, "Odometer (optional)", suffix = "km", error = state.errors[Field.ODOMETER],
            supporting = "Current: ${Odometer.format(state.currentOdometerKm)}. A higher reading updates the vehicle.",
            keyboardType = KeyboardType.Number, maxLength = 9, enabled = editable, tag = TestTags.LF_ODOMETER)
        VmTextField(state.amountText, vm::onAmount, "Amount (optional)", prefix = "₹", error = state.errors[Field.AMOUNT],
            keyboardType = KeyboardType.Decimal, maxLength = 14, enabled = editable, tag = TestTags.LF_AMOUNT)
        VmTextField(state.vendor, vm::onVendor, "Shop / vendor (optional)", error = state.errors[Field.VENDOR], maxLength = 60,
            capitalization = KeyboardCapitalization.Words, enabled = editable, tag = TestTags.LF_VENDOR)
        VmTextField(state.notes, vm::onNotes, "Notes (optional)", error = state.errors[Field.NOTES], singleLine = false, minLines = 3,
            maxLength = 500, imeAction = ImeAction.Default, enabled = editable, tag = TestTags.LF_NOTES)
        if (state.mode != FormMode.CREATE && state.loggedByName.isNotBlank()) {
            Text("Logged by ${state.loggedByName}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
