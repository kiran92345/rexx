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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rexx.agent.core.designsystem.components.RexxNeuButton
import com.rexx.agent.core.designsystem.components.RexxNeuCard
import com.rexx.agent.core.designsystem.theme.RexxThemeDefaults
import com.rexx.agent.core.model.PermissionItemState
import com.rexx.agent.core.model.PermissionKind
import com.rexx.agent.ui.components.RexxScreenBackground
import com.rexx.agent.ui.components.RexxTopHeader

@Composable
fun PermissionsWizardScreen(
    permissions: List<PermissionItemState>,
    onTogglePermission: (PermissionKind) -> Unit,
    onContinueToHome: () -> Unit,
    onBack: (() -> Unit)? = null
) {
    val ext = RexxThemeDefaults.colors
    val grantedCount = permissions.count { it.granted }

    RexxScreenBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            RexxTopHeader(
                title = "Permission setup",
                subtitle = "$grantedCount of ${permissions.size} active • Requested only when first used",
                onBack = onBack
            )

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(permissions, key = { it.kind.name }) { item ->
                    RexxNeuCard(
                        modifier = Modifier.fillMaxWidth(),
                        accentRim = if (item.granted) ext.accentNeon.copy(alpha = 0.5f) else null
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (item.granted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = if (item.granted) "Granted" else "Not granted",
                                    tint = if (item.granted) ext.accentNeon else ext.textSecondary
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = item.kind.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Text(
                                text = item.kind.whyNeeded,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.textSecondary
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = null,
                                    tint = ext.accentMint
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Asked on: ${item.kind.whenRequested}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ext.accentMint
                                )
                            }
                            Text(
                                text = "If declined: ${item.kind.optionalLimitedFallback}",
                                style = MaterialTheme.typography.labelMedium,
                                color = ext.textSecondary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                if (item.granted) {
                                    OutlinedButton(onClick = { onTogglePermission(item.kind) }) {
                                        Text("Turn off (preview)")
                                    }
                                } else {
                                    Button(onClick = { onTogglePermission(item.kind) }) {
                                        Text(
                                            if (item.kind.requiresDisclosure) "Review disclosure"
                                            else "Allow (preview)"
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(8.dp)) }
            }

            RexxNeuButton(
                onClick = onContinueToHome,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                Text(
                    text = "Go to REXX Home",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    }
}
