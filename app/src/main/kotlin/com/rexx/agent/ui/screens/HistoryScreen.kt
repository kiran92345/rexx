package com.rexx.agent.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rexx.agent.core.designsystem.components.RexxNeuCard
import com.rexx.agent.core.designsystem.theme.RexxThemeDefaults
import com.rexx.agent.core.i18n.R as I18nR
import com.rexx.agent.core.model.CommandSource
import com.rexx.agent.core.model.HistoryItem
import com.rexx.agent.ui.components.ConfirmDeleteDialog
import com.rexx.agent.ui.components.RexxTopHeader

@Composable
fun HistoryScreen(
    items: List<HistoryItem>,
    onReportAiItem: (String) -> Unit,
    onClearAll: () -> Unit
) {
    var confirmClear by remember { mutableStateOf(false) }
    val ext = RexxThemeDefaults.colors

    Column(modifier = Modifier.fillMaxSize()) {
        RexxTopHeader(
            title = "History",
            subtitle = "Stored on device only • Audio is never saved",
            trailing = {
                if (items.isNotEmpty()) {
                    IconButton(onClick = { confirmClear = true }) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = "Clear history",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (items.isEmpty()) {
                item {
                    RexxNeuCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Your on-device history is empty.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = ext.textSecondary
                        )
                    }
                }
            }
            items(items, key = { it.id }) { item ->
                RexxNeuCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentRim = if (!item.succeeded) MaterialTheme.colorScheme.error.copy(alpha = 0.5f) else null
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${item.language.nativeName} • ${
                                    when (item.source) {
                                        CommandSource.RULE_ENGINE -> "Local rules"
                                        CommandSource.GEMINI_PROXY -> "Gemini proxy"
                                        CommandSource.ROUTINE -> "Routine"
                                        CommandSource.SAMPLE -> "Sample preview"
                                    }
                                }",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (item.source == CommandSource.GEMINI_PROXY) ext.accentMint else ext.accentNeon
                            )
                            Text(
                                text = item.timestampLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = ext.textSecondary
                            )
                        }
                        Text(
                            text = "\"${item.transcript}\"",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = item.reply,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (item.succeeded) ext.textSecondary else MaterialTheme.colorScheme.error
                        )
                        if (item.source == CommandSource.GEMINI_PROXY) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(
                                    onClick = { onReportAiItem(item.id) },
                                    enabled = !item.aiReported
                                ) {
                                    Icon(Icons.Rounded.Flag, contentDescription = null)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        if (item.aiReported) "Reported"
                                        else stringResource(I18nR.string.action_report_ai)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmClear) {
        ConfirmDeleteDialog(
            title = "Clear all history?",
            message = "This permanently deletes all ${items.size} history entries from this device.",
            onConfirm = {
                onClearAll()
                confirmClear = false
            },
            onDismiss = { confirmClear = false }
        )
    }
}
