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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.rexx.agent.core.model.AppLanguage
import com.rexx.agent.core.model.CommandCategory
import com.rexx.agent.core.model.CommandCatalog
import com.rexx.agent.core.model.SampleDataValidators
import com.rexx.agent.ui.components.RexxTopHeader

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CommandLibraryScreen(
    language: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onTryCommand: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<CommandCategory?>(null) }
    val ext = RexxThemeDefaults.colors

    val filtered = remember(query, selectedCategory, language) {
        SampleDataValidators.filterExamples(
            examples = CommandCatalog.commandExamples,
            category = selectedCategory,
            query = query,
            language = language
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        RexxTopHeader(
            title = "Command library",
            subtitle = "Examples in ${language.nativeName} • ${filtered.size} commands"
        )

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            leadingIcon = { Icon(Icons.Rounded.Search, null, tint = ext.textSecondary) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    androidx.compose.material3.IconButton(onClick = { query = "" }) {
                        Icon(
                            imageVector = androidx.compose.material.icons.Icons.Rounded.Close,
                            contentDescription = "Clear search",
                            tint = ext.textSecondary
                        )
                    }
                }
            },
            placeholder = { Text("Search commands or phrases…", color = ext.textSecondary) },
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
            items(AppLanguage.entries) { lang ->
                FilterChip(
                    selected = lang == language,
                    onClick = { onSelectLanguage(lang) },
                    label = { Text(lang.nativeName) }
                )
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text("All") }
                )
            }
            items(CommandCategory.entries) { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat.title) }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (filtered.isEmpty()) {
                item {
                    RexxNeuCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "No matching commands found.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = ext.textSecondary
                            )
                            TextButton(
                                onClick = {
                                    query = ""
                                    selectedCategory = null
                                }
                            ) {
                                Text("Clear filters")
                            }
                        }
                    }
                }
            }
            items(filtered, key = { it.id }) { example ->
                val phrase = example.phrases[language].orEmpty()
                val itemContext = androidx.compose.ui.platform.LocalContext.current
                RexxNeuCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = example.title,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = if (example.usesIntentOnly) "Direct action" else "Screen assist",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (example.usesIntentOnly) ext.accentPrimary else ext.accentWarm
                            )
                        }
                        Text(
                            text = "\"$phrase\"",
                            style = MaterialTheme.typography.bodyLarge,
                            color = ext.accentWarm
                        )
                        if (language != AppLanguage.ENGLISH) {
                            Text(
                                text = "EN: \"${example.phrases[AppLanguage.ENGLISH].orEmpty()}\"",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.textSecondary
                            )
                        }
                        if (!example.note.isNullOrBlank()) {
                            Text(
                                text = example.note.orEmpty(),
                                style = MaterialTheme.typography.labelMedium,
                                color = ext.textSecondary
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Say this phrase aloud",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.textSecondary.copy(alpha = 0.72f)
                            )
                            androidx.compose.material3.IconButton(
                                onClick = {
                                    val cm = itemContext.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                                    cm?.setPrimaryClip(android.content.ClipData.newPlainText("REXX command", phrase))
                                    android.widget.Toast.makeText(itemContext, "Copied to clipboard", android.widget.Toast.LENGTH_SHORT).show()
                                }
                            ) {
                                Icon(
                                    imageVector = androidx.compose.material.icons.Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy phrase",
                                    tint = ext.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
