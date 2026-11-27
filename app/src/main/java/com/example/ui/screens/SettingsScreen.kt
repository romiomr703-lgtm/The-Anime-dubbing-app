package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.backend.BackendCapability
import com.example.data.model.StudioCatalog
import com.example.data.preferences.AppSettings
import com.example.data.repository.UniversalProviderCatalog
import com.example.ui.components.LanguagePickerDialog
import com.example.ui.components.PremiumStudioCard
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioSectionHeader
import com.example.ui.components.formatDurationSeconds
import com.example.ui.components.formatFileSize
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.GlowCyan
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavyCardElevated
import com.example.ui.theme.StatusReady
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    providerCatalog: UniversalProviderCatalog,
    cacheSizeBytes: Long,
    capabilities: List<BackendCapability>,
    onMaxDurationChange: (Long) -> Unit,
    onChunkSizeChange: (Int) -> Unit,
    onWifiOnlyChange: (Boolean) -> Unit,
    onAutoRetryChange: (Boolean) -> Unit,
    onDefaultSourceLangChange: (String) -> Unit,
    onDefaultTargetLangChange: (String) -> Unit,
    onSampleRateChange: (Int) -> Unit,
    onBitrateChange: (Int) -> Unit,
    onPreserveBgmChange: (Boolean) -> Unit,
    onCacheLimitChange: (Int) -> Unit,
    onKeepOriginalChange: (Boolean) -> Unit,
    onClearCache: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showSourcePicker by remember { mutableStateOf(false) }
    var showTargetPicker by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        StudioSectionHeader(
            title = "App Settings",
            subtitle = "Long-form duration limits, upload transport, audio mastering & storage"
        )

        // 1. Maximum Video Duration (Exact 21,600s / 6 hours frontend + backend limit)
        PremiumStudioCard(highlighted = true, modifier = Modifier.fillMaxWidth()) {
            SettingsCardHeader(
                icon = Icons.Rounded.Timer,
                title = "Maximum Video Duration",
                badge = "21,600s (6H)"
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Enforced identically across frontend import validation and backend upload/job validation: exactly ${formatDurationSeconds(settings.maxVideoDurationSeconds)} (${settings.maxVideoDurationSeconds} seconds). Any valid video shorter than or equal to 6 hours is accepted.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatusPill(text = "FRONTEND: 21,600s", accentColor = StatusReady)
                StatusPill(text = "BACKEND CONTRACT: 21,600s", accentColor = GlowCyan)
            }
        }

        // 2. Upload Settings (Resumable Chunk Upload ready)
        PremiumStudioCard(modifier = Modifier.fillMaxWidth()) {
            SettingsCardHeader(
                icon = Icons.Rounded.CloudUpload,
                title = "Upload Settings",
                badge = "${settings.resumableChunkSizeMb} MB CHUNKS"
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Resumable Chunk Size (for multi-hour 4K/HD film uploads)",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(4, 8, 16, 32, 64).forEach { mb ->
                    FilterChip(
                        selected = settings.resumableChunkSizeMb == mb,
                        onClick = { onChunkSizeChange(mb) },
                        label = { Text("$mb MB") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricCyan.copy(alpha = 0.22f),
                            selectedLabelColor = TextPrimary
                        ),
                        modifier = Modifier.testTag("settings_chunk_$mb")
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            SettingsSwitchRow(
                title = "Upload on Wi-Fi Only",
                subtitle = "Prevent large multi-GB video uploads over cellular data",
                checked = settings.wifiOnlyUpload,
                onCheckedChange = onWifiOnlyChange,
                testTag = "settings_wifi_only_switch"
            )
            SettingsSwitchRow(
                title = "Auto-Retry Interrupted Chunks",
                subtitle = "Automatically resume chunk sessions after network drops",
                checked = settings.autoRetryFailedChunks,
                onCheckedChange = onAutoRetryChange,
                testTag = "settings_auto_retry_switch"
            )
        }

        // 3. Language Preferences
        PremiumStudioCard(modifier = Modifier.fillMaxWidth()) {
            SettingsCardHeader(
                icon = Icons.Rounded.Language,
                title = "Language Preferences",
                badge = "ANY-TO-ANY"
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val src = StudioCatalog.findLanguageByCode(settings.defaultSourceLanguage)
                val tgt = StudioCatalog.findLanguageByCode(settings.defaultTargetLanguage)

                OutlinedButton(
                    onClick = { showSourcePicker = true },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, NavyBorder),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                        .testTag("settings_default_source_lang_button")
                ) {
                    Text("Source: ${src.name}", color = TextPrimary)
                }

                OutlinedButton(
                    onClick = { showTargetPicker = true },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                        .testTag("settings_default_target_lang_button")
                ) {
                    Text("Target: ${tgt.name}", color = GlowCyan)
                }
            }
        }

        // 4. Audio Settings
        PremiumStudioCard(modifier = Modifier.fillMaxWidth()) {
            SettingsCardHeader(
                icon = Icons.Rounded.GraphicEq,
                title = "Audio Settings",
                badge = "${settings.audioSampleRateHz / 1000} kHz • ${settings.audioBitrateKbps} kbps"
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text("Output Sample Rate", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(44_100 to "44.1 kHz", 48_000 to "48 kHz Studio").forEach { (rate, label) ->
                    FilterChip(
                        selected = settings.audioSampleRateHz == rate,
                        onClick = { onSampleRateChange(rate) },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricViolet.copy(alpha = 0.25f)
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text("Audio Mastering Bitrate", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(128, 192, 320).forEach { kbps ->
                    FilterChip(
                        selected = settings.audioBitrateKbps == kbps,
                        onClick = { onBitrateChange(kbps) },
                        label = { Text("$kbps kbps") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricCyan.copy(alpha = 0.22f)
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            SettingsSwitchRow(
                title = "Preserve Original Background Audio by Default",
                subtitle = "Keep cinema music & sound effects separated from dubbed dialogue",
                checked = settings.preserveOriginalBgm,
                onCheckedChange = onPreserveBgmChange,
                testTag = "settings_preserve_bgm_switch"
            )
        }

        // 5. Storage Settings
        PremiumStudioCard(modifier = Modifier.fillMaxWidth()) {
            SettingsCardHeader(
                icon = Icons.Rounded.Storage,
                title = "Storage Settings",
                badge = "${settings.localCacheLimitGb} GB CAP"
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text("Local Cache Quota", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(2, 5, 10, 25, 50).forEach { gb ->
                    FilterChip(
                        selected = settings.localCacheLimitGb == gb,
                        onClick = { onCacheLimitChange(gb) },
                        label = { Text("$gb GB") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricViolet.copy(alpha = 0.25f)
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            SettingsSwitchRow(
                title = "Keep Original Video Reference",
                subtitle = "Retain local link alongside future cloud permanent storage assets",
                checked = settings.keepOriginalVideoCopy,
                onCheckedChange = onKeepOriginalChange,
                testTag = "settings_keep_original_switch"
            )

            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = NavyCardElevated,
                border = BorderStroke(1.dp, NavyBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Local Thumbnail Cache", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text(
                            text = "Currently using ${formatFileSize(cacheSizeBytes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    OutlinedButton(
                        onClick = onClearCache,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("settings_clear_cache_button")
                    ) {
                        Icon(
                            Icons.Rounded.CleaningServices,
                            contentDescription = null,
                            tint = GlowCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Clear", color = GlowCyan)
                    }
                }
            }
        }

        // 6. Backend Security & Readiness Card
        PremiumStudioCard(modifier = Modifier.fillMaxWidth()) {
            SettingsCardHeader(
                icon = Icons.Rounded.Security,
                title = "Backend Integration Readiness",
                badge = "0 SECRETS IN CLIENT"
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "All ${capabilities.size} backend pipeline contracts and Retrofit endpoints are wired. API keys and cloud provider credentials remain strictly server-side.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatusPill(text = "ALL PIPELINE CONTRACTS WIRED", accentColor = StatusReady)
                StatusPill(
                    text = if (providerCatalog.providerStatus.isFullCloudDubbingReady) {
                        "CLOUD PIPELINE CONNECTED"
                    } else {
                        "CLOUD PROVIDERS NOT CONNECTED"
                    },
                    accentColor = if (providerCatalog.providerStatus.isFullCloudDubbingReady) {
                        StatusReady
                    } else {
                        StatusWarning
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }

    if (showSourcePicker) {
        LanguagePickerDialog(
            title = "Default Source Language",
            selectedCode = settings.defaultSourceLanguage,
            includeAutoDetect = true,
            options = providerCatalog.availableSourceLanguages,
            onSelect = { onDefaultSourceLangChange(it.code) },
            onDismiss = { showSourcePicker = false }
        )
    }

    if (showTargetPicker) {
        LanguagePickerDialog(
            title = "Default Target Language (Connected Providers)",
            selectedCode = settings.defaultTargetLanguage,
            includeAutoDetect = false,
            options = providerCatalog.availableTargetLanguages,
            emptyMessage = "No target languages are available from connected TTS providers yet.",
            onSelect = { onDefaultTargetLangChange(it.code) },
            onDismiss = { showTargetPicker = false }
        )
    }
}

@Composable
private fun SettingsCardHeader(
    icon: ImageVector,
    title: String,
    badge: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = GlowCyan,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
        }
        StatusPill(text = badge, accentColor = ElectricViolet)
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = TextPrimary,
                checkedTrackColor = ElectricViolet
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}
