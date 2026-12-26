package com.vehiclemanager.app.ui.complianceform

import com.vehiclemanager.app.ui.components.vmTag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AssistChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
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
import com.vehiclemanager.app.ui.vehicleform.FieldLabel
import com.vehiclemanager.domain.model.Field

@Composable
fun ComplianceFormRoute(onBack: () -> Unit, vm: ComplianceFormViewModel = hiltViewModel()) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.effects.collect { onBack() } }
    val editable = state.mode != FormMode.READ_ONLY
    FormScaffold(
        title = when (state.mode) { FormMode.CREATE -> "Add document"; FormMode.EDIT -> "Edit document"; FormMode.READ_ONLY -> "Document" },
        isLoading = state.isLoading,
        onBack = onBack,
        showSave = editable,
        isSaving = state.isSaving,
        saveTag = TestTags.CF_SAVE,
        onSave = vm::save,
        delete = if (state.canDelete) DeleteAction(TestTags.CF_DELETE, "Delete this document?", "This removes it for every member.", vm::delete) else null,
    ) {
        FieldLabel("Type")
        ChipPicker(
            options = state.applicableTypes,
            selected = state.docType,
            label = { it.label() },
            onSelect = vm::onType,
            tagFor = TestTags::cfType,
            icon = { it.icon() },
            enabled = state.mode == FormMode.CREATE,
        )
        state.errors[Field.DOC_TYPE]?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        VmTextField(state.referenceNo, vm::onReference, "Reference / policy number", error = state.errors[Field.REFERENCE],
            maxLength = 40, capitalization = KeyboardCapitalization.Characters, enabled = editable, tag = TestTags.CF_REF)
        VmTextField(state.provider, vm::onProvider, "Provider / issuer", supporting = "Insurer, testing centre or RTO",
            error = state.errors[Field.PROVIDER], maxLength = 60, capitalization = KeyboardCapitalization.Words, enabled = editable, tag = TestTags.CF_PROVIDER)
        DateField(state.validFrom, vm::onValidFrom, "Valid from (optional)", TestTags.CF_VALID_FROM, error = state.errors[Field.VALID_FROM], enabled = editable)
        DateField(state.validUntil, vm::onValidUntil, "Valid until", TestTags.CF_VALID_UNTIL, error = state.errors[Field.VALID_UNTIL], enabled = editable)
        if (editable) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(onClick = { vm.plusMonths(6) }, label = { Text("+6 months") }, modifier = Modifier.vmTag(TestTags.CF_PLUS_6M))
                AssistChip(onClick = { vm.plusMonths(12) }, label = { Text("+1 year") }, modifier = Modifier.vmTag(TestTags.CF_PLUS_1Y))
            }
        }
        VmTextField(state.notes, vm::onNotes, "Notes (optional)", error = state.errors[Field.NOTES], singleLine = false, minLines = 3,
            maxLength = 300, imeAction = ImeAction.Default, enabled = editable, tag = TestTags.CF_NOTES)
        if (state.mode != FormMode.CREATE && state.createdByName.isNotBlank()) {
            Text("Added by ${state.createdByName}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
