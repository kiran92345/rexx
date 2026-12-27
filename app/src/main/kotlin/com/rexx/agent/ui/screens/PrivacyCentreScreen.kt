package com.rexx.agent.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rexx.agent.core.designsystem.components.RexxNeuCard
import com.rexx.agent.core.designsystem.theme.RexxThemeDefaults
import com.rexx.agent.core.model.PermissionItemState
import com.rexx.agent.core.model.SampleDataSource
import com.rexx.agent.ui.components.ConfirmDeleteDialog
import com.rexx.agent.ui.components.RexxScreenBackground
import com.rexx.agent.ui.components.RexxTopHeader

@Composable
fun PrivacyCentreScreen(
    permissions: List<PermissionItemState>,
    userEmail: String,
    isSignedIn: Boolean,
    requiresReauthForDeletion: Boolean,
    exportedJsonPreview: String?,
    onExportData: () -> Unit,
    onDismissExport: () -> Unit,
    onDeleteAccount: () -> Unit,
    onReauthAndDelete: (String) -> Unit,
    onDismissReauth: () -> Unit,
    onSignOut: () -> Unit,
    onOpenPermissions: () -> Unit,
    onBack: () -> Unit
) {
    var confirmDelete by remember { mutableStateOf(false) }
    val ext = RexxThemeDefaults.colors

    RexxScreenBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            RexxTopHeader(
                title = "Privacy centre",
                subtitle = "Hard blocks enforced in code • Zero audio stored",
                onBack = onBack
            )

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    RexxNeuCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.Shield, null, tint = ext.accentNeon)
                                Text("Speech & AI data disclosures", style = MaterialTheme.typography.titleMedium)
                            }
                            Text(
                                text = "• Speech recognition prefers on-device models, but may use your device's speech provider when offline packs aren't installed.\n" +
                                    "• Unmatched command text sent to Gemini API free tier may be used by Google to improve its products.\n" +
                                    "• Phone numbers, message bodies, screen content, and contacts are never sent to AI.\n" +
                                    "• Audio is processed in memory and never saved to disk.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.textSecondary
                            )
                        }
                    }
                }

                item {
                    RexxNeuCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Active permissions", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${permissions.count { it.granted }} of ${permissions.size} enabled",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ext.textSecondary
                                )
                            }
                            TextButton(onClick = onOpenPermissions) {
                                Text("Manage")
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "Hard-blocked apps (cannot be overridden)",
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                items(SampleDataSource.blockedApps, key = { it.packageName }) { app ->
                    RexxNeuCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp, elevation = 3.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.Block, null, tint = MaterialTheme.colorScheme.error)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(app.appName, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    "${app.reason} • ${app.packageName}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ext.textSecondary
                                )
                            }
                        }
                    }
                }

                item {
                    RexxNeuCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Your data & account", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Signed in as: $userEmail",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.textSecondary
                            )
                            OutlinedButton(
                                onClick = onExportData,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.Download, null)
                                Text("  Export my settings & routines (JSON)")
                            }
                            if (isSignedIn) {
                                OutlinedButton(
                                    onClick = onSignOut,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Sign out")
                                }
                            }
                            OutlinedButton(
                                onClick = { confirmDelete = true },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                )
                            ) {
                                Icon(Icons.Rounded.DeleteForever, null)
                                Text("  Delete account & data")
                            }
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }

    if (confirmDelete) {
        ConfirmDeleteDialog(
            title = "Delete your REXX account?",
            message = "This permanently deletes your cloud settings, routines, and authentication account, and clears all on-device data.",
            onConfirm = {
                confirmDelete = false
                onDeleteAccount()
            },
            onDismiss = { confirmDelete = false }
        )
    }

    if (requiresReauthForDeletion) {
        val passwordState = rememberTextFieldState()
        AlertDialog(
            onDismissRequest = onDismissReauth,
            title = { Text("Confirm password to delete") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("For security, re-enter your password before deleting your account.")
                    OutlinedSecureTextField(
                        state = passwordState,
                        label = { Text("Password") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { onReauthAndDelete(passwordState.text.toString()) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Confirm delete")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissReauth) {
                    Text("Cancel")
                }
            }
        )
    }

    if (exportedJsonPreview != null) {
        AlertDialog(
            onDismissRequest = onDismissExport,
            title = { Text("Data export (JSON)") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        text = exportedJsonPreview,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = onDismissExport) {
                    Text("Close")
                }
            }
        )
    }
}
