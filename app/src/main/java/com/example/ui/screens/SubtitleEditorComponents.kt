package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.EpisodeEntity
import com.example.data.local.SeriesEntity
import com.example.data.local.SeriesWithSeasons
import com.example.data.model.StudioCatalog
import com.example.data.subtitles.EditableSubtitleCue
import com.example.data.subtitles.SubtitleAlignment
import com.example.data.subtitles.SubtitleAppearanceSettings
import com.example.data.subtitles.SubtitleDisplayMode
import com.example.data.subtitles.SubtitleEngine
import com.example.data.subtitles.SubtitleFontStyle
import com.example.data.subtitles.SubtitlePosition
import com.example.ui.components.PremiumStudioCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.GlowCyan
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavyCard
import com.example.ui.theme.NavyCardElevated
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusDisconnected
import com.example.ui.theme.StatusReady
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private val SubtitleColorSwatches = listOf(
    0xFFFFFFFFL to "White",
    0xFFFFEA00L to "Cinema Yellow",
    0xFF22D3EEL to "Studio Cyan",
    0xFF6EE7B7L to "Mint",
    0xFFFDE68AL to "Warm Gold"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubtitleAppearanceCard(
    appearance: SubtitleAppearanceSettings,
    displayMode: SubtitleDisplayMode,
    sampleCue: EditableSubtitleCue?,
    sourceLanguageName: String,
    targetLanguageName: String,
    onUpdateAppearance: ((SubtitleAppearanceSettings) -> SubtitleAppearanceSettings) -> Unit,
    modifier: Modifier = Modifier
) {
    PremiumStudioCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("subtitle_appearance_card")
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.Palette,
                contentDescription = null,
                tint = GlowCyan,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Subtitle Appearance & Live Preview",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Live Preview Canvas (shows actual cue text if available, otherwise language-mode preview)
        val previewText = remember(sampleCue, displayMode, sourceLanguageName, targetLanguageName) {
            val fromCue = sampleCue?.let { SubtitleEngine.renderCueDisplayText(it, displayMode) }.orEmpty()
            if (fromCue.isNotBlank()) {
                fromCue
            } else {
                when (displayMode) {
                    SubtitleDisplayMode.NO_SUBTITLES -> "Subtitles hidden (No Subtitles mode)"
                    SubtitleDisplayMode.ORIGINAL_ONLY -> "$sourceLanguageName subtitle preview"
                    SubtitleDisplayMode.TRANSLATED_ONLY -> "$targetLanguageName translated subtitle preview"
                    SubtitleDisplayMode.BOTH_LANGUAGES -> "$sourceLanguageName original line\n$targetLanguageName translated line"
                }
            }
        }
        val boxAlignment = when (appearance.position) {
            SubtitlePosition.TOP -> Alignment.TopCenter
            SubtitlePosition.MIDDLE -> Alignment.Center
            SubtitlePosition.BOTTOM -> Alignment.BottomCenter
        }
        val horizAlignment = when (appearance.alignment) {
            SubtitleAlignment.LEFT -> Alignment.CenterStart
            SubtitleAlignment.CENTER -> Alignment.Center
            SubtitleAlignment.RIGHT -> Alignment.CenterEnd
        }
        val textAlign = when (appearance.alignment) {
            SubtitleAlignment.LEFT -> TextAlign.Start
            SubtitleAlignment.CENTER -> TextAlign.Center
            SubtitleAlignment.RIGHT -> TextAlign.End
        }
        val fontFamily = when (appearance.fontStyle) {
            SubtitleFontStyle.SANS_SERIF, SubtitleFontStyle.BOLD_CINEMA -> FontFamily.SansSerif
            SubtitleFontStyle.SERIF -> FontFamily.Serif
            SubtitleFontStyle.MONOSPACE -> FontFamily.Monospace
        }
        val fontWeight = if (appearance.fontStyle == SubtitleFontStyle.BOLD_CINEMA) {
            FontWeight.Bold
        } else {
            FontWeight.Medium
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.linearGradient(
                        listOf(ObsidianBlack, DeepNavy, Color(0xFF1A1436))
                    )
                )
                .border(1.dp, NavyBorder, RoundedCornerShape(14.dp))
                .padding(12.dp)
                .testTag("subtitle_live_appearance_preview")
        ) {
            Box(
                modifier = Modifier
                    .align(boxAlignment)
                    .fillMaxWidth(),
                contentAlignment = horizAlignment
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Black.copy(alpha = appearance.backgroundOpacity.coerceIn(0f, 1f))
                ) {
                    Text(
                        text = previewText,
                        color = if (displayMode == SubtitleDisplayMode.NO_SUBTITLES) {
                            TextSecondary
                        } else {
                            Color(appearance.textColorArgb)
                        },
                        fontSize = appearance.fontSizeSp.coerceIn(12f, 32f).sp,
                        fontFamily = fontFamily,
                        fontWeight = fontWeight,
                        textAlign = textAlign,
                        lineHeight = (appearance.fontSizeSp * 1.25f).sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Font Size
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Font Size", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Text("${appearance.fontSizeSp.toInt()} sp", style = MaterialTheme.typography.labelMedium, color = GlowCyan)
        }
        Slider(
            value = appearance.fontSizeSp,
            onValueChange = { sz -> onUpdateAppearance { it.copy(fontSizeSp = sz) } },
            valueRange = 12f..32f,
            colors = SliderDefaults.colors(
                thumbColor = GlowCyan,
                activeTrackColor = ElectricCyan,
                inactiveTrackColor = NavyBorder
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("subtitle_font_size_slider")
        )

        // Background Opacity
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Background Opacity", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Text("${(appearance.backgroundOpacity * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = GlowCyan)
        }
        Slider(
            value = appearance.backgroundOpacity,
            onValueChange = { op -> onUpdateAppearance { it.copy(backgroundOpacity = op) } },
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(
                thumbColor = GlowCyan,
                activeTrackColor = ElectricViolet,
                inactiveTrackColor = NavyBorder
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("subtitle_bg_opacity_slider")
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Font Style
        Text("Font Style", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SubtitleFontStyle.entries.forEach { style ->
                FilterChip(
                    selected = appearance.fontStyle == style,
                    onClick = { onUpdateAppearance { it.copy(fontStyle = style) } },
                    label = { Text(style.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricViolet.copy(alpha = 0.28f),
                        selectedLabelColor = TextPrimary
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("subtitle_font_style_${style.name.lowercase()}")
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Text Color
        Text("Text Color", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SubtitleColorSwatches.forEach { (argb, label) ->
                val selected = appearance.textColorArgb == argb
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color(argb))
                        .border(
                            width = if (selected) 3.dp else 1.dp,
                            color = if (selected) ElectricCyan else NavyBorder,
                            shape = CircleShape
                        )
                        .clickable { onUpdateAppearance { it.copy(textColorArgb = argb) } }
                        .testTag("subtitle_color_${label.lowercase().replace(" ", "_")}"),
                    contentAlignment = Alignment.Center
                ) {
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Selected color $label",
                            tint = ObsidianBlack,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Position & Alignment
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Position", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SubtitlePosition.entries.forEach { pos ->
                        FilterChip(
                            selected = appearance.position == pos,
                            onClick = { onUpdateAppearance { it.copy(position = pos) } },
                            label = { Text(pos.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricCyan.copy(alpha = 0.24f),
                                selectedLabelColor = TextPrimary
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("subtitle_pos_${pos.name.lowercase()}")
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text("Alignment", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SubtitleAlignment.entries.forEach { align ->
                        FilterChip(
                            selected = appearance.alignment == align,
                            onClick = { onUpdateAppearance { it.copy(alignment = align) } },
                            label = { Text(align.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricViolet.copy(alpha = 0.24f),
                                selectedLabelColor = TextPrimary
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("subtitle_align_${align.name.lowercase()}")
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SubtitleCueEditorDialog(
    existingCue: EditableSubtitleCue?,
    defaultStartMs: Long,
    sourceLanguageName: String,
    targetLanguageName: String,
    onDismiss: () -> Unit,
    onSave: (startMs: Long, endMs: Long, originalText: String, translatedText: String) -> String?
) {
    var startInput by remember(existingCue) {
        mutableStateOf(
            SubtitleEngine.formatSrtTimestamp(existingCue?.startMs ?: defaultStartMs)
        )
    }
    var endInput by remember(existingCue) {
        mutableStateOf(
            SubtitleEngine.formatSrtTimestamp(existingCue?.endMs ?: (defaultStartMs + 3_000L))
        )
    }
    var originalText by remember(existingCue) { mutableStateOf(existingCue?.originalText.orEmpty()) }
    var translatedText by remember(existingCue) { mutableStateOf(existingCue?.translatedText.orEmpty()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavyCard,
        title = {
            Text(
                text = if (existingCue == null) "Add Subtitle Cue" else "Edit Subtitle #${existingCue.index}",
                color = TextPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = startInput,
                        onValueChange = { startInput = it; errorMsg = null },
                        label = { Text("Start (HH:MM:SS,mmm)") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("subtitle_cue_start_input")
                    )
                    OutlinedTextField(
                        value = endInput,
                        onValueChange = { endInput = it; errorMsg = null },
                        label = { Text("End (HH:MM:SS,mmm)") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("subtitle_cue_end_input")
                    )
                }

                OutlinedTextField(
                    value = originalText,
                    onValueChange = { originalText = it; errorMsg = null },
                    label = { Text("Original Text ($sourceLanguageName)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("subtitle_cue_original_input")
                )

                OutlinedTextField(
                    value = translatedText,
                    onValueChange = { translatedText = it; errorMsg = null },
                    label = { Text("Translated Text ($targetLanguageName)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("subtitle_cue_translated_input")
                )

                if (errorMsg != null) {
                    Text(
                        text = errorMsg.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusDisconnected
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val startMs = SubtitleEngine.parseTimestampMs(startInput)
                    if (startMs == null) {
                        errorMsg = "Invalid start timestamp. Use HH:MM:SS,mmm (e.g. 00:00:02,500)."
                        return@TextButton
                    }
                    val endMs = SubtitleEngine.parseTimestampMs(endInput)
                    if (endMs == null) {
                        errorMsg = "Invalid end timestamp. Use HH:MM:SS,mmm (e.g. 00:00:05,500)."
                        return@TextButton
                    }
                    val err = onSave(startMs, endMs, originalText, translatedText)
                    if (err != null) {
                        errorMsg = err
                    } else {
                        onDismiss()
                    }
                },
                modifier = Modifier.testTag("subtitle_cue_save_button")
            ) {
                Text("Apply", color = GlowCyan)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

@Composable
fun EpisodeSubtitlePickerDialog(
    seriesList: List<SeriesWithSeasons>,
    selectedEpisodeId: Long?,
    episodeIdsWithSubtitles: Set<Long>,
    onSelectEpisode: (EpisodeEntity, SeriesEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val allEpisodes = remember(seriesList) {
        seriesList.flatMap { s ->
            s.seasons.sortedBy { it.season.seasonNumber }.flatMap { season ->
                season.episodes.sortedBy { it.episodeNumber }.map { ep ->
                    Triple(s.series, season.season.seasonNumber, ep)
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavyCard,
        title = { Text("Select Episode Subtitles", color = TextPrimary) },
        text = {
            if (allEpisodes.isEmpty()) {
                Text(
                    text = "No episodes exist in Series Manager yet. Create a Series and Episode first to save per-episode subtitle tracks.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    allEpisodes.forEach { (series, seasonNum, ep) ->
                        val isSelected = ep.id == selectedEpisodeId
                        val hasSaved = episodeIdsWithSubtitles.contains(ep.id)
                        Surface(
                            onClick = {
                                onSelectEpisode(ep, series)
                                onDismiss()
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) ElectricViolet.copy(alpha = 0.25f) else NavyCardElevated,
                            border = BorderStroke(1.dp, if (isSelected) ElectricCyan else NavyBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("subtitle_episode_option_${ep.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${series.title} • S$seasonNum EP ${ep.episodeNumber}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (hasSaved) {
                                        StatusPill(text = "SAVED SUBS", accentColor = StatusReady)
                                    }
                                }
                                Text(
                                    text = "${ep.title} (${StudioCatalog.findLanguageByCode(ep.sourceLanguageCode).name} → ${StudioCatalog.findLanguageByCode(ep.targetLanguageCode).name})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = GlowCyan)
            }
        }
    )
}

@Composable
fun UnsavedSubtitleChangesDialog(
    actionLabel: String,
    onSaveAndProceed: () -> Unit,
    onDiscardAndProceed: () -> Unit,
    onCancel: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = NavyCard,
        title = { Text("Unsaved Subtitle Edits", color = TextPrimary) },
        text = {
            Text(
                text = "You have unsaved subtitle changes. Save them before $actionLabel, or discard them?",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        },
        confirmButton = {
            TextButton(
                onClick = onSaveAndProceed,
                modifier = Modifier.testTag("unsaved_subs_save_button")
            ) {
                Text("Save & Continue", color = StatusReady)
            }
        },
        dismissButton = {
            Row {
                TextButton(
                    onClick = onDiscardAndProceed,
                    modifier = Modifier.testTag("unsaved_subs_discard_button")
                ) {
                    Text("Discard", color = StatusDisconnected)
                }
                TextButton(onClick = onCancel) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        }
    )
}
