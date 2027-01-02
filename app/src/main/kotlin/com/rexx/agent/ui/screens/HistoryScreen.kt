package com.rexx.agent.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class HistoryFilter(val label: String) {
    ALL("All"),
    LOCAL("On-device"),
    AI("Cloud AI"),
    ROUTINE("Routines"),
    FAILED("Failed")
}

internal fun formatHistoryTimestamp(
    epochMs: Long,
    nowMs: Long = System.currentTimeMillis(),
    fallback: String = "Just now"
): String {
    if (epochMs <= 0L) return fallback
    val diffMs = (nowMs - epochMs).coerceAtLeast(0L)
    return when {
        diffMs < 60_000L -> "Just now"
        diffMs < 3_600_000L -> "${diffMs / 60_000L}m ago"
        diffMs < 86_400_000L -> "${diffMs / 3_600_000L}h ago"
        else -> SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(epochMs))
    }
}

internal fun filterHistoryItems(
    items: List<HistoryItem>,
    query: String,
    filter: HistoryFilter
): List<HistoryItem> {
    val trimmed = query.trim().lowercase()
    return items.filter { item ->
        val matchesFilter = when (filter) {
            HistoryFilter.ALL -> true
            HistoryFilter.LOCAL -> item.source == CommandSource.RULE_ENGINE
            HistoryFilter.AI -> item.source == CommandSource.GEMINI_PROXY
            HistoryFilter.ROUTINE -> item.source == CommandSource.ROUTINE
            HistoryFilter.FAILED -> !item.succeeded
        }
        val matchesQuery = trimmed.isEmpty() ||
            item.transcript.lowercase().contains(trimmed) ||
            item.reply.lowercase().contains(trimmed)
        matchesFilter && matchesQuery
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistoryScreen(
    items: List<HistoryItem>,
    onReportAiItem: (String) -> Unit,
    onRunAgain: (String) -> Unit = {},
    onDeleteItem: (String) -> Unit = {},
    onClearAll: () -> Unit
) {
    var confirmClear by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(HistoryFilter.ALL) }
    val ext = RexxThemeDefaults.colors
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            nowMs = System.currentTimeMillis()
        }
    }
    val filteredItems = remember(items, searchQuery, selectedFilter) {
        filterHistoryItems(items, searchQuery, selectedFilter)
    }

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

        if (items.isNotEmpty()) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = ext.textSecondary) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                placeholder = { Text("Search command history…", color = ext.textSecondary) },
                singleLine = true,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.28f),
                    unfocusedBorderColor = ext.hairline,
                    focusedContainerColor = ext.surfaceGlass,
                    unfocusedContainerColor = ext.surfaceGlass
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(HistoryFilter.entries) { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text(filter.label) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }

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
            } else if (filteredItems.isEmpty()) {
                item {
                    RexxNeuCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "No matching history entries.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = ext.textSecondary
                            )
                            TextButton(
                                onClick = {
                                    searchQuery = ""
                                    selectedFilter = HistoryFilter.ALL
                                }
                            ) {
                                Text("Clear filters")
                            }
                        }
                    }
                }
            }
            items(filteredItems, key = { it.id }) { item ->
                val itemContext = androidx.compose.ui.platform.LocalContext.current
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
                                        CommandSource.RULE_ENGINE -> "On-device"
                                        CommandSource.GEMINI_PROXY -> "Cloud AI"
                                        CommandSource.ROUTINE -> "Routine"
                                    }
                                }",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (item.source == CommandSource.GEMINI_PROXY) ext.accentWarm else ext.accentPrimary
                            )
                            Text(
                                text = formatHistoryTimestamp(
                                    epochMs = item.timestampEpochMs,
                                    nowMs = nowMs,
                                    fallback = item.timestampLabel
                                ),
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
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            if (item.source == CommandSource.GEMINI_PROXY) {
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
                            if (item.transcript.isNotBlank()) {
                                TextButton(onClick = { onRunAgain(item.transcript) }) {
                                    Icon(Icons.Rounded.Replay, contentDescription = null)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Re-run")
                                }
                                IconButton(
                                    onClick = {
                                        val cm = itemContext.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                                        cm?.setPrimaryClip(android.content.ClipData.newPlainText("REXX command", item.transcript))
                                        android.widget.Toast.makeText(itemContext, "Copied to clipboard", android.widget.Toast.LENGTH_SHORT).show()
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = "Copy command",
                                        tint = ext.textSecondary
                                    )
                                }
                            }
                            IconButton(onClick = { onDeleteItem(item.id) }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete history item",
                                    tint = ext.textSecondary
                                )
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
