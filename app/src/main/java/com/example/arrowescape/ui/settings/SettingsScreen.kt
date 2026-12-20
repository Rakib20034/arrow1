package com.example.arrowescape.ui.settings

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.arrowescape.core.display.RefreshRateManager
import com.example.arrowescape.core.theme.LocalArrowPalette
import com.example.arrowescape.game.models.AnimationSpeed
import com.example.arrowescape.game.models.AppThemeMode
import com.example.arrowescape.game.models.FrameRatePreference
import com.example.arrowescape.game.models.GameSettings

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: GameSettings,
    onToggleSound: (Boolean) -> Unit,
    onToggleMusic: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onSelectAnimationSpeed: (AnimationSpeed) -> Unit,
    onSelectFrameRate: (FrameRatePreference) -> Unit,
    onSelectTheme: (AppThemeMode) -> Unit,
    onToggleReducedMotion: (Boolean) -> Unit,
    onToggleGridGuides: (Boolean) -> Unit,
    onTogglePerfOverlay: (Boolean) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onResetProgress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalArrowPalette.current
    val context = LocalContext.current
    val displayCaps = remember(context) {
        RefreshRateManager.queryCapabilities(context, context as? Activity)
    }

    var showResetDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(modifier = Modifier.widthIn(max = 600.dp)) {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineMedium,
                color = palette.primaryText
            )
            Text(
                text = "Audio, 120 Hz display pacing, accessibility & data",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.secondaryText
            )

            Spacer(modifier = Modifier.height(20.dp))

            SettingsSectionTitle("Audio & Haptics")
            SettingsCard {
                SettingsToggleRow(
                    title = "Sound Effects",
                    subtitle = "Subtle tactile chimes for extraction and taps",
                    checked = settings.soundEnabled,
                    onCheckedChange = onToggleSound,
                    testTag = "setting_sound_switch"
                )
                SettingsToggleRow(
                    title = "Ambient Soundscape",
                    subtitle = "Soft background harmonic tone",
                    checked = settings.musicEnabled,
                    onCheckedChange = onToggleMusic,
                    testTag = "setting_music_switch"
                )
                SettingsToggleRow(
                    title = "Haptic Feedback",
                    subtitle = "Respects system vibration preferences",
                    checked = settings.hapticsEnabled,
                    onCheckedChange = onToggleHaptics,
                    testTag = "setting_haptics_switch"
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            SettingsSectionTitle("Display & Frame Rate")
            SettingsCard {
                Text(
                    text = "Target Gameplay Refresh Rate",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.primaryText
                )
                Text(
                    text = "Display supports: ${displayCaps.supportedRatesHz.joinToString(" / ") { "${it}Hz" }} • Thermal: ${displayCaps.thermalStatusLabel}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.secondaryText
                )
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FrameRatePreference.entries.forEach { pref ->
                        FilterChip(
                            selected = settings.frameRatePreference == pref,
                            onClick = { onSelectFrameRate(pref) },
                            label = { Text(pref.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.accentBlue,
                                selectedLabelColor = palette.primaryText,
                                labelColor = palette.secondaryText
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Animation Speed",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.primaryText
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AnimationSpeed.entries.forEach { speed ->
                        FilterChip(
                            selected = settings.animationSpeed == speed,
                            onClick = { onSelectAnimationSpeed(speed) },
                            label = { Text(speed.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.accentBlue,
                                selectedLabelColor = palette.primaryText,
                                labelColor = palette.secondaryText
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                SettingsToggleRow(
                    title = "Show Board Grid Guides",
                    subtitle = "Subtle cell alignment dots inside puzzle boards",
                    checked = settings.showGridGuides,
                    onCheckedChange = onToggleGridGuides,
                    testTag = "setting_grid_switch"
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            SettingsSectionTitle("Appearance & Accessibility")
            SettingsCard {
                Text(
                    text = "Visual Theme",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.primaryText
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AppThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { onSelectTheme(mode) },
                            label = { Text(mode.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.accentBlue,
                                selectedLabelColor = palette.primaryText,
                                labelColor = palette.secondaryText
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                SettingsToggleRow(
                    title = "Reduced Motion",
                    subtitle = "Minimizes impact shakes and accelerates transitions",
                    checked = settings.reducedMotion,
                    onCheckedChange = onToggleReducedMotion,
                    testTag = "setting_reduced_motion_switch"
                )

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Language",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.primaryText
                )
                Spacer(modifier = Modifier.height(8.dp))
                val languages = listOf("en" to "English", "es" to "Español", "fr" to "Français", "de" to "Deutsch")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    languages.forEach { (code, name) ->
                        FilterChip(
                            selected = settings.languageCode == code,
                            onClick = { onSelectLanguage(code) },
                            label = { Text(name) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.accentBlue,
                                selectedLabelColor = palette.primaryText,
                                labelColor = palette.secondaryText
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            SettingsSectionTitle("Developer & Privacy")
            SettingsCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .testTag("setting_developer_row"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Developer",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.primaryText
                    )
                    Text(
                        text = "RAKIB",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.primaryLavender
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                SettingsToggleRow(
                    title = "Developer Performance Overlay",
                    subtitle = "Show real-time measured FPS and frame timings in gameplay",
                    checked = settings.showPerfOverlay,
                    onCheckedChange = onTogglePerfOverlay,
                    testTag = "setting_perf_overlay_switch"
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Privacy: TamsharGame operates 100% offline. No analytics, trackers, or personal data ever leave your device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.secondaryText
                )
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = { showResetDialog = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.heartRed.copy(alpha = 0.18f),
                        contentColor = palette.heartRed
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reset_progress_button")
                ) {
                    Text("Reset Campaign Progress")
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = palette.secondaryBackground,
            titleContentColor = palette.primaryText,
            textContentColor = palette.secondaryText,
            title = { Text("Reset all progress?") },
            text = { Text("This clears completed levels, star ratings, daily streaks, and saved boards. Your settings are kept.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onResetProgress()
                        showResetDialog = false
                    }
                ) {
                    Text("Reset", color = palette.heartRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Cancel", color = palette.primaryLavender)
                }
            }
        )
    }
}

@Composable
private fun SettingsSectionTitle(text: String) {
    val palette = LocalArrowPalette.current
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = palette.primaryLavender,
        modifier = Modifier.padding(bottom = 8.dp, start = 4.dp)
    )
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    val palette = LocalArrowPalette.current
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = palette.secondaryBackground,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            content()
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    val palette = LocalArrowPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = palette.primaryText
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.secondaryText
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.primaryText,
                checkedTrackColor = palette.accentBlue,
                uncheckedThumbColor = palette.secondaryText,
                uncheckedTrackColor = palette.background
            )
        )
    }
}
