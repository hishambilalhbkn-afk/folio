package com.example.ui.components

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PermMedia
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FolderIconKeys
import com.example.data.db.VaultFileEntity
import com.example.data.db.VaultFolderEntity
import com.example.data.folderIconForKey
import com.example.data.formatBytes
import com.example.data.formatDateFull
import com.example.ui.theme.FolderPaletteColors
import com.example.ui.theme.PdfRed
import com.example.ui.theme.StarGold

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportActionSheet(
    onDismiss: () -> Unit,
    onImportPdf: () -> Unit,
    onImportAny: () -> Unit,
    onImportMedia: () -> Unit,
    onCreateNote: () -> Unit,
    onCreateFolder: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Text(
                text = "Add to Folio",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Files are stored privately inside Folio on this device.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(16.dp))

            SheetOptionRow(
                icon = Icons.Outlined.PictureAsPdf,
                iconTint = PdfRed,
                iconBg = PdfRed.copy(alpha = 0.12f),
                title = stringResource(R.string.action_import_pdf),
                subtitle = stringResource(R.string.action_import_pdf_desc),
                onClick = {
                    onDismiss()
                    onImportPdf()
                },
                testTag = "import_pdf_option",
            )
            SheetOptionRow(
                icon = Icons.Outlined.UploadFile,
                iconTint = MaterialTheme.colorScheme.primary,
                iconBg = MaterialTheme.colorScheme.primaryContainer,
                title = stringResource(R.string.action_import_any),
                subtitle = stringResource(R.string.action_import_any_desc),
                onClick = {
                    onDismiss()
                    onImportAny()
                },
                testTag = "import_any_option",
            )
            SheetOptionRow(
                icon = Icons.Outlined.PermMedia,
                iconTint = MaterialTheme.colorScheme.tertiary,
                iconBg = MaterialTheme.colorScheme.tertiaryContainer,
                title = stringResource(R.string.action_import_photos),
                subtitle = stringResource(R.string.action_import_photos_desc),
                onClick = {
                    onDismiss()
                    onImportMedia()
                },
                testTag = "import_media_option",
            )

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 8.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            SheetOptionRow(
                icon = Icons.Outlined.NoteAdd,
                iconTint = MaterialTheme.colorScheme.onSurface,
                iconBg = MaterialTheme.colorScheme.surfaceContainer,
                title = stringResource(R.string.action_new_note),
                subtitle = stringResource(R.string.action_new_note_desc),
                onClick = {
                    onDismiss()
                    onCreateNote()
                },
                testTag = "create_note_option",
            )
            SheetOptionRow(
                icon = Icons.Outlined.CreateNewFolder,
                iconTint = MaterialTheme.colorScheme.onSurface,
                iconBg = MaterialTheme.colorScheme.surfaceContainer,
                title = stringResource(R.string.action_new_folder),
                subtitle = stringResource(R.string.action_new_folder_desc),
                onClick = {
                    onDismiss()
                    onCreateFolder()
                },
                testTag = "create_folder_option",
            )
        }
    }
}

@Composable
private fun SheetOptionRow(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .background(iconBg, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileActionsSheet(
    file: VaultFileEntity,
    folderName: String?,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onAskGemini: () -> Unit,
    onToggleStar: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onDetails: () -> Unit,
    onShare: () -> Unit,
    onOpenExternal: () -> Unit,
    onExportCopy: () -> Unit,
    onDelete: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                FileTypeBadge(category = file.fileCategory, extension = file.extension)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = file.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = buildString {
                            append(formatBytes(file.sizeBytes))
                            if (!folderName.isNullOrBlank()) append(" · $folderName")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(6.dp))

            ActionSheetRow(
                icon = Icons.Outlined.FolderOpen,
                label = "Preview in Folio",
                onClick = { onDismiss(); onOpen() },
            )
            ActionSheetRow(
                icon = Icons.Outlined.AutoAwesome,
                iconTint = MaterialTheme.colorScheme.primary,
                label = stringResource(R.string.action_ask_gemini),
                onClick = { onDismiss(); onAskGemini() },
            )
            ActionSheetRow(
                icon = if (file.isStarred) Icons.Filled.Star else Icons.Outlined.StarBorder,
                iconTint = if (file.isStarred) StarGold else MaterialTheme.colorScheme.onSurfaceVariant,
                label = if (file.isStarred) stringResource(R.string.action_unstar) else stringResource(R.string.action_star),
                onClick = { onDismiss(); onToggleStar() },
            )
            ActionSheetRow(
                icon = Icons.Outlined.DriveFileRenameOutline,
                label = stringResource(R.string.action_rename),
                onClick = { onDismiss(); onRename() },
            )
            ActionSheetRow(
                icon = Icons.Outlined.DriveFileMove,
                label = stringResource(R.string.action_move),
                onClick = { onDismiss(); onMove() },
            )
            ActionSheetRow(
                icon = Icons.Outlined.Info,
                label = stringResource(R.string.action_details),
                onClick = { onDismiss(); onDetails() },
            )
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 4.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
            )
            ActionSheetRow(
                icon = Icons.Outlined.Share,
                label = stringResource(R.string.action_share),
                onClick = { onDismiss(); onShare() },
            )
            ActionSheetRow(
                icon = Icons.Outlined.OpenInNew,
                label = stringResource(R.string.action_open_external),
                onClick = { onDismiss(); onOpenExternal() },
            )
            ActionSheetRow(
                icon = Icons.Outlined.FileDownload,
                label = stringResource(R.string.action_export_copy),
                onClick = { onDismiss(); onExportCopy() },
            )
            ActionSheetRow(
                icon = Icons.Outlined.DeleteOutline,
                iconTint = MaterialTheme.colorScheme.error,
                labelColor = MaterialTheme.colorScheme.error,
                label = stringResource(R.string.action_delete),
                onClick = { onDismiss(); onDelete() },
            )
        }
    }
}

@Composable
private fun ActionSheetRow(
    icon: ImageVector,
    label: String,
    iconTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    labelColor: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = labelColor,
        )
    }
}

@Composable
fun RenameDialog(
    currentName: String,
    title: String = "Rename file",
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var name by remember(currentName) { mutableStateOf(currentName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        title = { Text(title, style = MaterialTheme.typography.headlineSmall) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text("Name") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rename_input"),
            )
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onConfirm(name.trim()) },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("rename_confirm_button"),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
fun MoveToFolderDialog(
    folders: List<VaultFolderEntity>,
    currentFolderId: Long?,
    onDismiss: () -> Unit,
    onSelectFolder: (Long?) -> Unit,
    onCreateNewFolder: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        title = { Text(stringResource(R.string.action_move), style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                FolderPickerRow(
                    name = stringResource(R.string.label_unfiled),
                    icon = Icons.Outlined.Folder,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    selected = currentFolderId == null,
                    onClick = { onSelectFolder(null) },
                )
                folders.forEach { folder ->
                    val tint = FolderPaletteColors[folder.colorIndex.mod(FolderPaletteColors.size)]
                    FolderPickerRow(
                        name = folder.name,
                        icon = folderIconForKey(folder.iconKey),
                        tint = tint,
                        selected = currentFolderId == folder.id,
                        onClick = { onSelectFolder(folder.id) },
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onCreateNewFolder()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Outlined.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.action_new_folder))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        },
    )
}

@Composable
private fun FolderPickerRow(
    name: String,
    icon: ImageVector,
    tint: Color,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = name,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (selected) {
            Icon(
                Icons.Filled.Check,
                contentDescription = "Current folder",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FolderEditorDialog(
    existing: VaultFolderEntity? = null,
    onDismiss: () -> Unit,
    onConfirm: (name: String, colorIndex: Int, iconKey: String) -> Unit,
) {
    var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
    var colorIndex by remember(existing) { mutableIntStateOf(existing?.colorIndex ?: 0) }
    var iconKey by remember(existing) { mutableStateOf(existing?.iconKey ?: "folder") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        title = {
            Text(
                text = if (existing == null) stringResource(R.string.action_new_folder) else "Edit Folder",
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.label_folder_name)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("folder_name_input"),
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Color", style = MaterialTheme.typography.titleSmall)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FolderPaletteColors.forEachIndexed { idx, color ->
                            val isSelected = idx == colorIndex
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .border(
                                        width = if (isSelected) 3.dp else 0.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                        shape = CircleShape,
                                    )
                                    .clickable { colorIndex = idx },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isSelected) {
                                    Icon(
                                        Icons.Filled.Check,
                                        contentDescription = "Selected color",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Icon", style = MaterialTheme.typography.titleSmall)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val accent = FolderPaletteColors[colorIndex.mod(FolderPaletteColors.size)]
                        FolderIconKeys.forEach { key ->
                            val isSelected = key == iconKey
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) accent.copy(alpha = 0.16f)
                                else MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(
                                        width = if (isSelected) 1.5.dp else 0.dp,
                                        color = if (isSelected) accent else Color.Transparent,
                                        shape = RoundedCornerShape(10.dp),
                                    )
                                    .clickable { iconKey = key },
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = folderIconForKey(key),
                                        contentDescription = key,
                                        tint = if (isSelected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onConfirm(name.trim(), colorIndex, iconKey) },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("folder_confirm_button"),
            ) {
                Text(if (existing == null) stringResource(R.string.action_create) else stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
fun CreateNoteDialog(
    onDismiss: () -> Unit,
    onCreate: (title: String, content: String) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.EditNote, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.action_new_note), style = MaterialTheme.typography.headlineSmall)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.label_note_title)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("note_title_input"),
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    minLines = 4,
                    maxLines = 8,
                    label = { Text(stringResource(R.string.label_note_content)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("note_content_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(title.ifBlank { "Untitled Note.txt" }, content) },
                modifier = Modifier.testTag("note_create_button"),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
fun FileDetailsDialog(
    file: VaultFileEntity,
    folderName: String?,
    onDismiss: () -> Unit,
    onSaveNotesAndTags: (notes: String, tags: String) -> Unit,
) {
    var notes by remember(file.id) { mutableStateOf(file.notes) }
    var tags by remember(file.id) { mutableStateOf(file.tags) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        title = {
            Text(
                text = stringResource(R.string.label_file_info),
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MetadataLine("Name", file.displayName)
                MetadataLine("Type", "${file.fileCategory.label} (${file.mimeType})")
                MetadataLine("Size", formatBytes(file.sizeBytes))
                if (file.pageCount > 0) MetadataLine("Pages", "${file.pageCount}")
                MetadataLine("Folder", folderName ?: stringResource(R.string.label_unfiled))
                MetadataLine("Added", formatDateFull(file.createdAt))
                file.lastOpenedAt?.let { MetadataLine("Last opened", formatDateFull(it)) }
                if (file.sha256Short.isNotBlank()) {
                    MetadataLine("SHA-256", "${file.sha256Short}…")
                }

                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = tags,
                    onValueChange = { tags = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.label_tags)) },
                    placeholder = { Text("comma-separated: tax, 2026") },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    minLines = 3,
                    maxLines = 5,
                    label = { Text(stringResource(R.string.label_notes)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSaveNotesAndTags(notes, tags)
                    onDismiss()
                },
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        },
    )
}

@Composable
private fun MetadataLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 12.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
fun ConfirmDeleteDialog(
    title: String,
    message: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        title = { Text(title, style = MaterialTheme.typography.headlineSmall) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm()
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
                modifier = Modifier.testTag("confirm_delete_button"),
            ) {
                Text(stringResource(R.string.action_delete))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
