package com.rexx.agent.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.rexx.agent.core.designsystem.components.RexxNeuCard
import com.rexx.agent.core.designsystem.theme.RexxThemeDefaults
import com.rexx.agent.core.model.AppLanguage
import com.rexx.agent.core.model.Routine
import com.rexx.agent.ui.components.ConfirmDeleteDialog
import com.rexx.agent.ui.components.RexxTopHeader

@Composable
fun RoutinesScreen(
    routines: List<Routine>,
    defaultLanguage: AppLanguage,
    onUpsertRoutine: (String?, String, String, AppLanguage, List<String>) -> Boolean,
    onToggleRoutine: (String) -> Unit,
    onDeleteRoutine: (String) -> Unit,
    onRunRoutine: (String) -> Unit = {}
) {
    var editingRoutine by remember { mutableStateOf<Routine?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<Routine?>(null) }
    val ext = RexxThemeDefaults.colors

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0),
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingRoutine = null
                    showEditor = true
                },
                shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Create routine")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            RexxTopHeader(
                title = "Routines",
                subtitle = "Fixed user-created step lists • Triggered by your phrase only"
            )
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (routines.isEmpty()) {
                    item {
                        RexxNeuCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                "No routines yet. Tap + to create your first fixed routine.",
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
                items(routines, key = { it.id }) { routine ->
                    RexxNeuCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = routine.name,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "Say: \"${routine.triggerPhrase}\" (${routine.language.nativeName})" +
                                            if (!routine.isEnabled) " • Paused" else "",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (routine.isEnabled) ext.accentWarm else ext.textSecondary
                                    )
                                }
                                Switch(
                                    checked = routine.isEnabled,
                                    onCheckedChange = { onToggleRoutine(routine.id) }
                                )
                            }
                            routine.steps.forEachIndexed { idx, step ->
                                Text(
                                    text = "${idx + 1}. ${step.label}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ext.textSecondary
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = { onRunRoutine(routine.triggerPhrase) },
                                    enabled = routine.isEnabled && routine.triggerPhrase.isNotBlank()
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                    Text("Run now")
                                }
                                Row {
                                    IconButton(
                                        onClick = {
                                            editingRoutine = routine
                                            showEditor = true
                                        }
                                    ) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit routine")
                                    }
                                    IconButton(onClick = { deleteCandidate = routine }) {
                                        Icon(
                                            Icons.Rounded.Delete,
                                            contentDescription = "Delete routine",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(72.dp)) }
            }
        }
    }

    if (showEditor) {
        RoutineEditorDialog(
            existing = editingRoutine,
            defaultLanguage = defaultLanguage,
            onDismiss = { showEditor = false },
            onSave = { name, trigger, steps ->
                val ok = onUpsertRoutine(
                    editingRoutine?.id,
                    name,
                    trigger,
                    editingRoutine?.language ?: defaultLanguage,
                    steps
                )
                if (ok) showEditor = false
                ok
            }
        )
    }

    deleteCandidate?.let { routine ->
        ConfirmDeleteDialog(
            title = "Delete \"${routine.name}\"?",
            message = "This removes the routine and its ${routine.steps.size} fixed steps.",
            onConfirm = {
                onDeleteRoutine(routine.id)
                deleteCandidate = null
            },
            onDismiss = { deleteCandidate = null }
        )
    }
}

@Composable
private fun RoutineEditorDialog(
    existing: Routine?,
    defaultLanguage: AppLanguage,
    onDismiss: () -> Unit,
    onSave: (String, String, List<String>) -> Boolean
) {
    var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
    var trigger by remember(existing) { mutableStateOf(existing?.triggerPhrase.orEmpty()) }
    var stepsText by remember(existing) {
        mutableStateOf(
            existing?.steps?.joinToString("\n") { it.label }.orEmpty()
                .ifBlank { "Turn off flashlight\nSet volume to 50%" }
        )
    }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Create routine" else "Edit routine") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text("Routine name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = trigger,
                    onValueChange = { trigger = it; error = null },
                    label = { Text("Trigger phrase (${(existing?.language ?: defaultLanguage).nativeName})") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = stepsText,
                    onValueChange = { stepsText = it; error = null },
                    label = { Text("Steps (one per line)") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Text(
                        text = error.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val steps = stepsText.lines()
                    if (!onSave(name, trigger, steps)) {
                        error = "Enter a name, trigger phrase, and at least one step."
                    }
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
