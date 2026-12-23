package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.VaultFileEntity
import com.example.data.db.VaultFolderEntity
import com.example.data.folderIconForKey
import com.example.data.formatBytes
import com.example.ui.VaultUiState
import com.example.ui.components.EmptyStateView
import com.example.ui.components.VaultFileListRow
import com.example.ui.theme.FolderPaletteColors
import java.io.File

@Composable
fun FoldersScreen(
    state: VaultUiState,
    onOpenFolder: (Long) -> Unit,
    onCreateFolder: () -> Unit,
    onEditFolder: (VaultFolderEntity) -> Unit,
    onDeleteFolder: (VaultFolderEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val columns = if (maxWidth >= 600.dp) 3 else 2

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "header_actions") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (state.folders.size == 1) "1 custom folder"
                        else "${state.folders.size} custom folders",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(
                        onClick = onCreateFolder,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("folders_new_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CreateNewFolder,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("New Folder", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            // Always show Unfiled card when there are unfiled files
            if (state.unfiledCount > 0 || state.folders.isEmpty()) {
                item(key = "unfiled_card") {
                    val unfiledSize = state.allFiles.filter { it.folderId == null }.sumOf { it.sizeBytes }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant,
                                RoundedCornerShape(16.dp),
                            )
                            .clickable { onOpenFolder(VaultUiState.UNFILED_FOLDER_ID) }
                            .testTag("folder_card_unfiled"),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .background(
                                        MaterialTheme.colorScheme.surfaceContainer,
                                        RoundedCornerShape(12.dp),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.FolderOpen,
                                    contentDescription = stringResource(R.string.cd_folder_icon),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.label_unfiled),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "${state.unfiledCount} file${if (state.unfiledCount == 1) "" else "s"} · ${formatBytes(unfiledSize)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            if (state.folders.isEmpty()) {
                item(key = "folders_empty") {
                    EmptyStateView(
                        title = stringResource(R.string.empty_folders_title),
                        subtitle = stringResource(R.string.empty_folders_subtitle),
                        showIllustration = false,
                        primaryActionLabel = "Create Folder",
                        onPrimaryAction = onCreateFolder,
                    )
                }
            } else {
                val rows = state.folders.chunked(columns)
                items(rows, key = { r -> r.joinToString("-") { it.id.toString() } }) { rowFolders ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        rowFolders.forEach { folder ->
                            FolderCard(
                                folder = folder,
                                fileCount = state.folderCounts[folder.id] ?: 0,
                                totalBytes = state.folderSizes[folder.id] ?: 0L,
                                onClick = { onOpenFolder(folder.id) },
                                onEdit = { onEditFolder(folder) },
                                onDelete = { onDeleteFolder(folder) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat(columns - rowFolders.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(84.dp)) }
        }
    }
}

@Composable
private fun FolderCard(
    folder: VaultFolderEntity,
    fileCount: Int,
    totalBytes: Long,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = FolderPaletteColors[folder.colorIndex.mod(FolderPaletteColors.size)]
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("folder_card_${folder.id}"),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(accent.copy(alpha = 0.14f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = folderIconForKey(folder.iconKey),
                        contentDescription = stringResource(R.string.cd_folder_icon),
                        tint = accent,
                        modifier = Modifier.size(24.dp),
                    )
                }

                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = stringResource(R.string.cd_more_options),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                    ) {
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                            text = { Text("Edit folder") },
                            onClick = {
                                menuExpanded = false
                                onEdit()
                            },
                        )
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            },
                            text = {
                                Text("Delete folder", color = MaterialTheme.colorScheme.error)
                            },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = folder.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 10.dp),
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = "$fileCount file${if (fileCount == 1) "" else "s"} · ${formatBytes(totalBytes)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun FolderDetailScreen(
    folder: VaultFolderEntity?,
    files: List<VaultFileEntity>,
    allFolders: List<VaultFolderEntity>,
    selectedIds: Set<Long>,
    isDark: Boolean,
    getThumbnailFile: (VaultFileEntity) -> File?,
    onBack: () -> Unit,
    onImportHere: () -> Unit,
    onFileClick: (VaultFileEntity) -> Unit,
    onFileLongClick: (VaultFileEntity) -> Unit,
    onToggleStar: (VaultFileEntity) -> Unit,
    onMoreClick: (VaultFileEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val title = folder?.name ?: stringResource(R.string.label_unfiled)
    val accent: Color = folder?.let {
        FolderPaletteColors[it.colorIndex.mod(FolderPaletteColors.size)]
    } ?: MaterialTheme.colorScheme.onSurfaceVariant
    val folderMap = remember(allFolders) { allFolders.associateBy { it.id } }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("folder_detail_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                )
            }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(accent.copy(alpha = 0.14f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = folder?.let { folderIconForKey(it.iconKey) } ?: Icons.Outlined.FolderOpen,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(19.dp),
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${files.size} file${if (files.size == 1) "" else "s"} · ${formatBytes(files.sumOf { it.sizeBytes })}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (files.isEmpty()) {
            EmptyStateView(
                title = stringResource(R.string.empty_folder_detail_title),
                subtitle = stringResource(R.string.empty_folder_detail_subtitle),
                showIllustration = false,
                primaryActionLabel = "Import File Here",
                onPrimaryAction = onImportHere,
                modifier = Modifier.weight(1f),
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(files, key = { it.id }) { file ->
                    VaultFileListRow(
                        file = file,
                        thumbnailFile = getThumbnailFile(file),
                        folder = file.folderId?.let { folderMap[it] },
                        isSelected = file.id in selectedIds,
                        isSelectionMode = selectedIds.isNotEmpty(),
                        isDark = isDark,
                        onClick = { onFileClick(file) },
                        onLongClick = { onFileLongClick(file) },
                        onToggleStar = { onToggleStar(file) },
                        onMoreClick = { onMoreClick(file) },
                    )
                }
            }
        }
    }
}
