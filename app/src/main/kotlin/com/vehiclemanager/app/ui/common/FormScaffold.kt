package com.vehiclemanager.app.ui.common

import com.vehiclemanager.app.ui.components.vmTag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.vehiclemanager.app.ui.components.ConfirmDialog
import com.vehiclemanager.app.ui.components.LoadingState
import com.vehiclemanager.app.ui.components.OfflineBanner
import com.vehiclemanager.app.ui.components.VmTopBar

/** Shared layout for the document and log forms: top bar with optional Delete, scrolling fields, Save at the bottom. */
@Composable
fun FormScaffold(
    title: String,
    isLoading: Boolean,
    onBack: () -> Unit,
    showSave: Boolean,
    isSaving: Boolean,
    saveTag: String,
    onSave: () -> Unit,
    delete: DeleteAction? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    var menu by rememberSaveable { mutableStateOf(false) }
    var confirm by rememberSaveable { mutableStateOf(false) }
    Scaffold(
        topBar = {
            VmTopBar(title, onBack = onBack) {
                if (delete != null) {
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "More options") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(
                                text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                                onClick = { menu = false; confirm = true },
                                modifier = Modifier.vmTag(delete.tag),
                            )
                        }
                    }
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        if (isLoading) { LoadingState(Modifier.padding(padding)); return@Scaffold }
        Column(Modifier.fillMaxSize().padding(padding).imePadding().navigationBarsPadding()) {
            OfflineBanner()
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                content = content,
            )
            if (showSave) {
                Button(
                    onClick = onSave,
                    enabled = !isSaving,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth().padding(16.dp).height(52.dp).vmTag(saveTag),
                ) {
                    if (isSaving) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Text("Save")
                }
            }
        }
    }
    if (confirm && delete != null) {
        ConfirmDialog(delete.title, delete.message, "Delete", onConfirm = delete.onConfirm, onDismiss = { confirm = false }, destructive = true)
    }
}

data class DeleteAction(val tag: String, val title: String, val message: String, val onConfirm: () -> Unit)
