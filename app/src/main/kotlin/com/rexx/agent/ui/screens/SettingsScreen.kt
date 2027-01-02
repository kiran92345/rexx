package com.rexx.agent.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Help
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.rexx.agent.BuildConfig
import com.rexx.agent.core.designsystem.components.RexxNeuCard
import com.rexx.agent.core.designsystem.theme.RexxThemeDefaults
import com.rexx.agent.core.model.ActivationMode
import com.rexx.agent.core.model.AppLanguage
import com.rexx.agent.core.model.ThemeMode
import com.rexx.agent.core.model.UserSettings
import com.rexx.agent.core.model.VisualQualityMode
import com.rexx.agent.ui.components.RexxTopHeader

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: UserSettings,
    lowEndFallbackActive: Boolean,
    backendHealthSummary: String,
    isDefaultAssistant: Boolean = false,
    isSignedIn: Boolean = false,
    userEmail: String = "Not signed in",
    onSelectActivation: (ActivationMode) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSpeechRateChange: (Float) -> Unit,
    onSpeechPitchChange: (Float) -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onReduceMotionChange: (Boolean) -> Unit,
    onSelectQuality: (VisualQualityMode) -> Unit,
    onManualCityChange: (String) -> Unit,
    onRefreshBackendHealth: () -> Unit,
    onOpenSignIn: () -> Unit = {},
    onOpenDefaultAssistant: () -> Unit = {},
    onOpenBatteryGuide: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenPrivacyCentre: () -> Unit,
    onOpenHelpAbout: () -> Unit
) {
    val ext = RexxThemeDefaults.colors

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            RexxTopHeader(
                title = "Settings",
                subtitle = "Activation, languages, voice, theme & battery"
            )
        }

        item {
            RexxNeuCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Activation mode", style = MaterialTheme.typography.titleMedium)
                    ActivationMode.entries.forEach { mode ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectActivation(mode) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = settings.activationMode == mode,
                                onClick = { onSelectActivation(mode) }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(mode.title, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    mode.description,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ext.textSecondary
                                )
                            }
                        }
                    }
                    Text(
                        text = "After restarting your phone, tap REXX's notification to resume hands-free listening.",
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.textSecondary
                    )
                }
            }
        }

        item {
            RexxNeuCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Preferred language", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "REXX auto-detects spoken Telugu, English, Hindi, Kannada, Malayalam & Tamil automatically.",
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.textSecondary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = settings.primaryLanguage == lang,
                                onClick = { onSelectLanguage(lang) },
                                label = { Text(lang.nativeName) }
                            )
                        }
                    }
                }
            }
        }

        item {
            var draftRate by androidx.compose.runtime.remember(settings.speechRate) {
                androidx.compose.runtime.mutableFloatStateOf(settings.speechRate)
            }
            var draftPitch by androidx.compose.runtime.remember(settings.speechPitch) {
                androidx.compose.runtime.mutableFloatStateOf(settings.speechPitch)
            }
            RexxNeuCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Voice speed & pitch", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Speed: ${"%.2f".format(draftRate)}×",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.textSecondary
                    )
                    Slider(
                        value = draftRate,
                        onValueChange = { draftRate = it },
                        onValueChangeFinished = { onSpeechRateChange(draftRate) },
                        valueRange = 0.6f..1.8f
                    )
                    Text(
                        "Pitch: ${"%.2f".format(draftPitch)}×",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.textSecondary
                    )
                    Slider(
                        value = draftPitch,
                        onValueChange = { draftPitch = it },
                        onValueChangeFinished = { onSpeechPitchChange(draftPitch) },
                        valueRange = 0.7f..1.5f
                    )
                }
            }
        }

        item {
            RexxNeuCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Appearance & performance", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { onSelectTheme(mode) },
                                label = { Text(mode.label) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Reduce motion", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "Disables pulsing orb and parallax tilt",
                                style = MaterialTheme.typography.labelMedium,
                                color = ext.textSecondary
                            )
                        }
                        Switch(
                            checked = settings.reduceMotion,
                            onCheckedChange = onReduceMotionChange
                        )
                    }
                    Text("Visual effect quality", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VisualQualityMode.entries.forEach { q ->
                            FilterChip(
                                selected = settings.visualQualityMode == q,
                                onClick = { onSelectQuality(q) },
                                label = { Text(q.label) }
                            )
                        }
                    }
                    if (lowEndFallbackActive) {
                        Text(
                            "Battery-saver visual mode active for smooth performance.",
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.accentWarm
                        )
                    }
                }
            }
        }

        item {
            var draftCity by androidx.compose.runtime.remember(settings.manualCity) {
                androidx.compose.runtime.mutableStateOf(settings.manualCity)
            }
            val cityChanged = draftCity.trim() != settings.manualCity.trim()
            RexxNeuCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Default weather city", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = draftCity,
                        onValueChange = { draftCity = it },
                        singleLine = true,
                        label = { Text("City for weather forecasts") },
                        trailingIcon = {
                            if (cityChanged) {
                                TextButton(onClick = { onManualCityChange(draftCity.trim()) }) {
                                    Text("Save")
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Assistant service: $backendHealthSummary",
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.textSecondary
                    )
                    TextButton(onClick = onRefreshBackendHealth) {
                        Text("Check connection")
                    }
                }
            }
        }

        item {
            RexxNeuCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    SettingsNavRow(
                        icon = Icons.Rounded.AccountCircle,
                        title = if (isSignedIn) "Account" else "Sign in / sync",
                        subtitle = if (isSignedIn) "$userEmail • Manage in Privacy centre"
                        else "Using offline on this device • Tap to sign in",
                        onClick = if (isSignedIn) onOpenPrivacyCentre else onOpenSignIn
                    )
                    SettingsNavRow(
                        icon = Icons.Rounded.Mic,
                        title = "Default digital assistant",
                        subtitle = if (isDefaultAssistant) "REXX is set as default (lock-screen ready)"
                        else "Set REXX for lock-screen & assist-gesture wake",
                        onClick = onOpenDefaultAssistant
                    )
                    SettingsNavRow(
                        icon = Icons.Rounded.BatteryChargingFull,
                        title = "Battery optimisation guide",
                        subtitle = "Xiaomi, OnePlus, Vivo, Oppo & Samsung steps",
                        onClick = onOpenBatteryGuide
                    )
                    SettingsNavRow(
                        icon = Icons.Rounded.Security,
                        title = "Permission setup wizard",
                        subtitle = "Review & manage runtime/special permissions",
                        onClick = onOpenPermissions
                    )
                    SettingsNavRow(
                        icon = Icons.Rounded.PrivacyTip,
                        title = "Privacy centre",
                        subtitle = "Blocked apps, disclosures, export & delete account",
                        onClick = onOpenPrivacyCentre
                    )
                    SettingsNavRow(
                        icon = Icons.AutoMirrored.Rounded.Help,
                        title = "Help, troubleshooting & about",
                        subtitle = "v${BuildConfig.VERSION_NAME} • FAQs, feedback & licenses",
                        onClick = onOpenHelpAbout
                    )
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = RexxThemeDefaults.colors.accentPrimary)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = RexxThemeDefaults.colors.textSecondary
            )
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
    }
}
