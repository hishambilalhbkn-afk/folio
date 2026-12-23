package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FileFilterChip
import com.example.data.SortOption
import com.example.data.ViewMode
import com.example.data.accentColor
import com.example.data.db.VaultFileEntity
import com.example.data.formatBytes
import com.example.ui.CategoryStorageStat
import com.example.ui.VaultUiState
import com.example.ui.components.EmptyStateView
import com.example.ui.components.VaultFileGridCard
import com.example.ui.components.VaultFileListRow
import java.io.File

@Composable
fun VaultHomeScreen(
    state: VaultUiState,
    isDark: Boolean,
    getThumbnailFile: (VaultFileEntity) -> File?,
    onImportPdf: () -> Unit,
    onImportAny: () -> Unit,
    onOpenImportSheet: () -> Unit,
    onSelectFilter: (FileFilterChip) -> Unit,
    onSelectSort: (SortOption) -> Unit,
    onToggleViewMode: () -> Unit,
    onFileClick: (VaultFileEntity) -> Unit,
    onFileLongClick: (VaultFileEntity) -> Unit,
    onToggleStar: (VaultFileEntity) -> Unit,
    onMoreClick: (VaultFileEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val folderMap = remember(state.folders) { state.folders.associateBy { it.id } }
    var sortMenuExpanded by remember { mutableStateOf(false) }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val gridColumns = when {
            maxWidth >= 900.dp -> 4
            maxWidth >= 600.dp -> 3
            else -> 2
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 104.dp, top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "importing_indicator") {
                AnimatedVisibility(visible = state.isImporting) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                    ) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(CircleShape),
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Saving file(s) privately to Folio…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            if (!state.isSearchActive) {
                item(key = "hero_banner") {
                    VaultHeroBannerCard(
                        fileCount = state.allFiles.size,
                        totalBytes = state.totalStoredBytes,
                        categoryStats = state.categoryStats,
                        isDark = isDark,
                        onImportPdf = onImportPdf,
                        onImportAny = onImportAny,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }

            item(key = "filter_chips") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(FileFilterChip.entries, key = { it.name }) { chip ->
                        val selected = state.activeFilter == chip
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectFilter(chip) },
                            label = {
                                Text(
                                    text = chip.label,
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = MaterialTheme.colorScheme.outlineVariant,
                                selectedBorderColor = Color.Transparent,
                            ),
                            modifier = Modifier.testTag("filter_chip_${chip.name.lowercase()}"),
                        )
                    }
                }
            }

            item(key = "list_toolbar") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = buildString {
                            val count = state.filteredFiles.size
                            append(if (count == 1) "1 file" else "$count files")
                            if (state.activeFilter != FileFilterChip.ALL) {
                                append(" in ${state.activeFilter.label}")
                            }
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )

                    Box {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { sortMenuExpanded = true }
                                .padding(horizontal = 10.dp, vertical = 12.dp)
                                .testTag("sort_menu_button"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Sort,
                                contentDescription = stringResource(R.string.action_sort),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = state.sortOption.label.substringBefore(" "),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        DropdownMenu(
                            expanded = sortMenuExpanded,
                            onDismissRequest = { sortMenuExpanded = false },
                        ) {
                            SortOption.entries.forEach { opt ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = opt.label,
                                            fontWeight = if (opt == state.sortOption) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (opt == state.sortOption) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurface,
                                        )
                                    },
                                    onClick = {
                                        onSelectSort(opt)
                                        sortMenuExpanded = false
                                    },
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = onToggleViewMode,
                        modifier = Modifier.testTag("toggle_view_mode_button"),
                    ) {
                        Icon(
                            imageVector = if (state.viewMode == ViewMode.GRID) Icons.Outlined.ViewAgenda
                            else Icons.Outlined.GridView,
                            contentDescription = stringResource(R.string.action_toggle_view),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (state.filteredFiles.isEmpty()) {
                item(key = "empty_state") {
                    val hasAnyFiles = state.allFiles.isNotEmpty()
                    EmptyStateView(
                        title = if (hasAnyFiles) stringResource(R.string.empty_filtered_title)
                        else stringResource(R.string.empty_vault_title),
                        subtitle = if (hasAnyFiles) stringResource(R.string.empty_filtered_subtitle)
                        else stringResource(R.string.empty_vault_subtitle),
                        showIllustration = !hasAnyFiles,
                        primaryActionLabel = if (hasAnyFiles) null else "Import PDF or File",
                        onPrimaryAction = if (hasAnyFiles) null else onOpenImportSheet,
                    )
                }
            } else if (state.viewMode == ViewMode.GRID) {
                val chunked = state.filteredFiles.chunked(gridColumns)
                items(
                    items = chunked,
                    key = { row -> row.joinToString("-") { it.id.toString() } },
                ) { rowFiles ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        rowFiles.forEach { file ->
                            VaultFileGridCard(
                                file = file,
                                thumbnailFile = getThumbnailFile(file),
                                folder = file.folderId?.let { folderMap[it] },
                                isSelected = file.id in state.selectedFileIds,
                                isSelectionMode = state.isSelectionMode,
                                isDark = isDark,
                                onClick = { onFileClick(file) },
                                onLongClick = { onFileLongClick(file) },
                                onToggleStar = { onToggleStar(file) },
                                onMoreClick = { onMoreClick(file) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat(gridColumns - rowFiles.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            } else {
                items(
                    items = state.filteredFiles,
                    key = { it.id },
                ) { file ->
                    VaultFileListRow(
                        file = file,
                        thumbnailFile = getThumbnailFile(file),
                        folder = file.folderId?.let { folderMap[it] },
                        isSelected = file.id in state.selectedFileIds,
                        isSelectionMode = state.isSelectionMode,
                        isDark = isDark,
                        onClick = { onFileClick(file) },
                        onLongClick = { onFileLongClick(file) },
                        onToggleStar = { onToggleStar(file) },
                        onMoreClick = { onMoreClick(file) },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun VaultHeroBannerCard(
    fileCount: Int,
    totalBytes: Long,
    categoryStats: List<CategoryStorageStat>,
    isDark: Boolean,
    onImportPdf: () -> Unit,
    onImportAny: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(22.dp),
            ),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Subtle tactile paper banner artwork on the right
            Image(
                painter = painterResource(id = R.drawable.img_vault_banner_1798026498065),
                contentDescription = stringResource(R.string.cd_vault_banner),
                contentScale = ContentScale.Crop,
                alpha = if (isDark) 0.14f else 0.72f,
                modifier = Modifier.matchParentSize(),
            )
            // Legibility gradient mask so left text is crisp in both light & dark themes
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            0f to MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = if (isDark) 0.94f else 0.95f),
                            0.55f to MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = if (isDark) 0.88f else 0.82f),
                            1f to MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = if (isDark) 0.72f else 0.25f),
                        ),
                    ),
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 18.dp),
            ) {
                Text(
                    text = "PRIVATE ARCHIVE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = formatBytes(totalBytes),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (fileCount == 1) "1 file stored" else "$fileCount files stored",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Segmented storage bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    val activeStats = categoryStats.filter { it.bytes > 0L }
                    if (activeStats.isNotEmpty() && totalBytes > 0L) {
                        activeStats.forEach { stat ->
                            val fraction = (stat.bytes.toFloat() / totalBytes.toFloat()).coerceAtLeast(0.03f)
                            Box(
                                modifier = Modifier
                                    .weight(fraction)
                                    .height(7.dp)
                                    .background(stat.category.accentColor()),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onImportPdf,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary,
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("hero_import_pdf_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PictureAsPdf,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add PDF", style = MaterialTheme.typography.labelLarge)
                    }

                    OutlinedButton(
                        onClick = onImportAny,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.88f),
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("hero_import_any_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.UploadFile,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Any File", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}
