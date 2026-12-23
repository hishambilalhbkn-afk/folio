package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.VaultFileEntity
import com.example.ui.VaultUiState
import com.example.ui.components.EmptyStateView
import com.example.ui.components.VaultFileListRow
import java.io.File

@Composable
fun StarredScreen(
    state: VaultUiState,
    isDark: Boolean,
    getThumbnailFile: (VaultFileEntity) -> File?,
    onFileClick: (VaultFileEntity) -> Unit,
    onFileLongClick: (VaultFileEntity) -> Unit,
    onToggleStar: (VaultFileEntity) -> Unit,
    onMoreClick: (VaultFileEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val folderMap = remember(state.folders) { state.folders.associateBy { it.id } }

    if (state.starredFiles.isEmpty()) {
        EmptyStateView(
            title = stringResource(R.string.empty_starred_title),
            subtitle = stringResource(R.string.empty_starred_subtitle),
            showIllustration = false,
            modifier = modifier.fillMaxSize(),
        )
    } else {
        LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "starred_count") {
                Text(
                    text = if (state.starredFiles.size == 1) "1 pinned file"
                    else "${state.starredFiles.size} pinned files",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(state.starredFiles, key = { it.id }) { file ->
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
                )
            }
            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}
