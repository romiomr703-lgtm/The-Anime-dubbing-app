package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.backend.BackendConnectionState
import com.example.data.library.LibraryGroupBy
import com.example.data.library.LibraryPersistenceValidator
import com.example.data.library.LibrarySortOption
import com.example.data.library.LibraryStatusFilter
import com.example.data.local.LibraryVideoEntity
import com.example.data.model.StudioCatalog
import com.example.ui.components.PremiumStudioCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.GlowCyan
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavyCardElevated
import com.example.ui.theme.NavySurface
import com.example.ui.theme.StatusDisconnected
import com.example.ui.theme.StatusReady
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun PermanentStorageOverviewCard(
    totalCount: Int,
    completedCount: Int,
    backendConnectionState: BackendConnectionState,
    isSyncingCloud: Boolean,
    storageErrorBanner: String?,
    onSyncCloudLibrary: () -> Unit,
    onDismissStorageError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isCloudConnected = backendConnectionState is BackendConnectionState.Connected

    PremiumStudioCard(
        contentPadding = PaddingValues(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("library_storage_overview_card")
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
                    imageVector = if (isCloudConnected) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                    contentDescription = null,
                    tint = if (isCloudConnected) StatusReady else StatusWarning,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Permanent Video Storage & Library DB",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = when (backendConnectionState) {
                            is BackendConnectionState.Connected ->
                                "Cloud Storage Connected • Local Room SQLite Persistent"
                            is BackendConnectionState.Disconnected ->
                                "Cloud Storage Unreachable • Local Room SQLite Active"
                            BackendConnectionState.NotConfigured ->
                                "Local Room SQLite Persistent • Cloud Storage API Not Connected"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }

            OutlinedButton(
                onClick = onSyncCloudLibrary,
                enabled = !isSyncingCloud,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.5f)),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("library_sync_button")
            ) {
                if (isSyncingCloud) {
                    CircularProgressIndicator(
                        color = GlowCyan,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Sync,
                        contentDescription = null,
                        tint = GlowCyan,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text("Sync", color = GlowCyan, style = MaterialTheme.typography.labelMedium)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatusPill(
                text = "COMPLETED DUBBED: $completedCount",
                accentColor = if (completedCount > 0) StatusReady else TextSecondary
            )
            StatusPill(
                text = "SAVED IN LIBRARY: $totalCount",
                accentColor = ElectricCyan
            )
            StatusPill(
                text = "PRIVATE • MANUAL DELETE ONLY",
                accentColor = ElectricViolet
            )
        }

        if (!storageErrorBanner.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = StatusDisconnected.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, StatusDisconnected.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("library_storage_error_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = StatusDisconnected,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = storageErrorBanner,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onDismissStorageError,
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("library_dismiss_error_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LibraryFilterAndOrganizationPanel(
    searchQuery: String,
    statusFilter: LibraryStatusFilter,
    languageFilterCode: String?,
    availableLanguageCodes: List<String>,
    sortOption: LibrarySortOption,
    groupBy: LibraryGroupBy,
    onSearchQueryChange: (String) -> Unit,
    onStatusFilterChange: (LibraryStatusFilter) -> Unit,
    onLanguageFilterChange: (String?) -> Unit,
    onSortOptionChange: (LibrarySortOption) -> Unit,
    onGroupByChange: (LibraryGroupBy) -> Unit,
    modifier: Modifier = Modifier
) {
    var showSortMenu by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Search Box
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            singleLine = true,
            placeholder = {
                Text(
                    text = "Search by title, language, or status...",
                    color = TextMuted
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = GlowCyan
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { onSearchQueryChange("") },
                        modifier = Modifier.testTag("library_search_clear_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear search",
                            tint = TextSecondary
                        )
                    }
                }
            },
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = NavySurface,
                unfocusedContainerColor = NavySurface,
                focusedBorderColor = ElectricCyan,
                unfocusedBorderColor = NavyBorder,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("library_search_input")
        )

        // Status Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LibraryStatusFilter.entries.forEach { filter ->
                val selected = statusFilter == filter
                FilterChip(
                    selected = selected,
                    onClick = { onStatusFilterChange(filter) },
                    label = { Text(filter.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricViolet.copy(alpha = 0.28f),
                        selectedLabelColor = TextPrimary,
                        containerColor = NavySurface,
                        labelColor = TextSecondary
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = NavyBorder,
                        selectedBorderColor = ElectricViolet
                    ),
                    modifier = Modifier.testTag("library_status_chip_${filter.name.lowercase()}")
                )
            }
        }

        // Group By (Date / Language / All) + Sort Dropdown Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                LibraryGroupBy.entries.forEach { mode ->
                    val selected = groupBy == mode
                    FilterChip(
                        selected = selected,
                        onClick = { onGroupByChange(mode) },
                        leadingIcon = {
                            when (mode) {
                                LibraryGroupBy.DATE -> Icon(
                                    imageVector = Icons.Rounded.CalendarMonth,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                LibraryGroupBy.LANGUAGE -> Icon(
                                    imageVector = Icons.Rounded.Language,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                LibraryGroupBy.NONE -> Icon(
                                    imageVector = Icons.Rounded.Storage,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        },
                        label = { Text(mode.label, style = MaterialTheme.typography.labelMedium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricCyan.copy(alpha = 0.22f),
                            selectedLabelColor = GlowCyan,
                            selectedLeadingIconColor = GlowCyan,
                            containerColor = NavySurface,
                            labelColor = TextSecondary,
                            iconColor = TextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = NavyBorder,
                            selectedBorderColor = ElectricCyan
                        ),
                        modifier = Modifier.testTag("library_group_chip_${mode.name.lowercase()}")
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Box {
                OutlinedButton(
                    onClick = { showSortMenu = true },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, NavyBorder),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("library_sort_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Sort,
                        contentDescription = "Sort videos",
                        tint = GlowCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = sortOption.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary
                    )
                }

                DropdownMenu(
                    expanded = showSortMenu,
                    onDismissRequest = { showSortMenu = false },
                    containerColor = NavyCardElevated
                ) {
                    LibrarySortOption.entries.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = option.label,
                                    color = if (option == sortOption) GlowCyan else TextPrimary,
                                    fontWeight = if (option == sortOption) FontWeight.SemiBold else FontWeight.Normal
                                )
                            },
                            onClick = {
                                onSortOptionChange(option)
                                showSortMenu = false
                            },
                            modifier = Modifier.testTag("library_sort_option_${option.name.lowercase()}")
                        )
                    }
                }
            }
        }

        // Dynamic Target Language Filter Chips (only shown when user has videos with languages)
        if (availableLanguageCodes.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = languageFilterCode == null,
                    onClick = { onLanguageFilterChange(null) },
                    label = { Text("All Languages") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricCyan.copy(alpha = 0.22f),
                        selectedLabelColor = GlowCyan,
                        containerColor = NavySurface,
                        labelColor = TextSecondary
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = languageFilterCode == null,
                        borderColor = NavyBorder,
                        selectedBorderColor = ElectricCyan
                    ),
                    modifier = Modifier.testTag("library_lang_chip_all")
                )
                availableLanguageCodes.forEach { code ->
                    val lang = StudioCatalog.findLanguageByCode(code)
                    val selected = languageFilterCode.equals(code, ignoreCase = true)
                    FilterChip(
                        selected = selected,
                        onClick = { onLanguageFilterChange(if (selected) null else code) },
                        label = { Text(lang.name) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricCyan.copy(alpha = 0.22f),
                            selectedLabelColor = GlowCyan,
                            containerColor = NavySurface,
                            labelColor = TextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = NavyBorder,
                            selectedBorderColor = ElectricCyan
                        ),
                        modifier = Modifier.testTag("library_lang_chip_$code")
                    )
                }
            }
        }
    }
}

@Composable
fun LibrarySectionHeaderRow(
    header: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = header,
            style = MaterialTheme.typography.titleSmall,
            color = GlowCyan,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted
        )
    }
}

@Composable
fun RenameLibraryVideoDialog(
    video: LibraryVideoEntity,
    onConfirmRename: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var titleInput by remember(video.id) { mutableStateOf(video.title) }
    var inlineError by remember(video.id) { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavyCardElevated,
        title = {
            Text(
                text = "Rename Video",
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (!video.remoteAssetId.isNullOrBlank()) {
                        "Updates the saved video title in your persistent cloud library and local metadata database."
                    } else {
                        "Updates the saved video title in your persistent local library database."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = titleInput,
                    onValueChange = { next ->
                        titleInput = next.take(LibraryPersistenceValidator.MAX_TITLE_LENGTH)
                        inlineError = null
                    },
                    singleLine = true,
                    label = { Text("Video Title") },
                    isError = inlineError != null,
                    supportingText = {
                        Text(
                            text = inlineError ?: "${titleInput.trim().length}/${LibraryPersistenceValidator.MAX_TITLE_LENGTH}",
                            color = if (inlineError != null) StatusDisconnected else TextMuted
                        )
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricCyan,
                        unfocusedBorderColor = NavyBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedLabelColor = GlowCyan,
                        unfocusedLabelColor = TextSecondary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("library_rename_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val validated = LibraryPersistenceValidator.validateRenameTitle(titleInput)
                    validated.fold(
                        onSuccess = { cleanTitle -> onConfirmRename(cleanTitle) },
                        onFailure = { ex -> inlineError = ex.message ?: "Invalid title" }
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("library_rename_confirm_button")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.action_cancel), color = TextSecondary)
            }
        }
    )
}

@Composable
fun LibraryDeleteConfirmationDialog(
    video: LibraryVideoEntity,
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val isRemote = !video.remoteAssetId.isNullOrBlank()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavyCardElevated,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = StatusDisconnected
            )
        },
        title = {
            Text(
                text = "Permanently Delete Video?",
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Text(
                text = if (isRemote) {
                    "Delete \"${video.title}\" permanently from your private cloud storage and library database? Completed videos are never deleted automatically, and this manual action cannot be undone."
                } else {
                    "Remove \"${video.title}\" permanently from your AI Dub Studio Library database? Your original file in Android Photos/Gallery remains untouched."
                },
                color = TextSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirmDelete,
                colors = ButtonDefaults.buttonColors(containerColor = StatusDisconnected),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("library_confirm_delete_button")
            ) {
                Text(stringResource(R.string.action_delete))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.action_cancel), color = TextSecondary)
            }
        }
    )
}
