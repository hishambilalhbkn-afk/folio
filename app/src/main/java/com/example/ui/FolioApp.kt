package com.example.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Workspaces
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Workspaces
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.ai.FolioAiViewModel
import com.example.data.ThemeMode
import com.example.data.db.VaultFileEntity
import com.example.data.db.VaultFolderEntity
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.CreateNoteDialog
import com.example.ui.components.DocumentAiSheet
import com.example.ui.components.FileActionsSheet
import com.example.ui.components.FileDetailsDialog
import com.example.ui.components.FolderEditorDialog
import com.example.ui.components.ImportActionSheet
import com.example.ui.components.MoveToFolderDialog
import com.example.ui.components.RenameDialog
import com.example.ui.screens.FileViewerScreen
import com.example.ui.screens.FolderDetailScreen
import com.example.ui.screens.FoldersScreen
import com.example.ui.screens.StarredScreen
import com.example.ui.screens.StorageSettingsScreen
import com.example.ui.screens.VaultHomeScreen
import com.example.ui.theme.FolioTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolioApp(
    viewModel: VaultViewModel,
    userName: String,
    userEmail: String?,
    onSignOut: () -> Unit,
    incomingUris: List<Uri>,
    onConsumeIncomingUris: () -> Unit,
    aiViewModel: FolioAiViewModel = viewModel(key = viewModel.userId),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val cloudSyncState by viewModel.cloudSyncState.collectAsStateWithLifecycle()
    val isSyncingCloud by viewModel.isSyncingCloud.collectAsStateWithLifecycle()
    val pendingExport by viewModel.pendingExportFile.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val systemDark = isSystemInDarkTheme()
    val isDark = when (state.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    // Consume shared / VIEW intent URIs into the vault
    LaunchedEffect(incomingUris) {
        if (incomingUris.isNotEmpty()) {
            viewModel.importUris(incomingUris, folderId = null, openIfSingle = false)
            onConsumeIncomingUris()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is VaultEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    // Zero-permission SAF & Photo Picker launchers
    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importUris(uris, folderId = state.activeFolderId)
        }
    }

    val anyFilePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importUris(uris, folderId = state.activeFolderId)
        }
    }

    val mediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importUris(uris, folderId = state.activeFolderId)
        }
    }

    val exportFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*"),
    ) { uri ->
        if (uri != null) {
            viewModel.exportPendingToUri(uri)
        } else {
            viewModel.clearPendingExport()
        }
    }

    LaunchedEffect(pendingExport?.id) {
        val target = pendingExport
        if (target != null) {
            exportFileLauncher.launch(target.displayName)
        }
    }

    // Sheet & dialog state
    var showImportSheet by remember { mutableStateOf(false) }
    var actionSheetFile by remember { mutableStateOf<VaultFileEntity?>(null) }
    var aiSheetFile by remember { mutableStateOf<VaultFileEntity?>(null) }
    var renameTargetFile by remember { mutableStateOf<VaultFileEntity?>(null) }
    var moveTargetIds by remember { mutableStateOf<List<Long>?>(null) }
    var detailsTargetFile by remember { mutableStateOf<VaultFileEntity?>(null) }
    var deleteTargetFiles by remember { mutableStateOf<List<VaultFileEntity>?>(null) }
    var showFolderEditor by remember { mutableStateOf(false) }
    var editingFolder by remember { mutableStateOf<VaultFolderEntity?>(null) }
    var deletingFolder by remember { mutableStateOf<VaultFolderEntity?>(null) }
    var showCreateNote by remember { mutableStateOf(false) }

    val folderNameMap = remember(state.folders) { state.folders.associate { it.id to it.name } }

    FolioTheme(darkTheme = isDark) {
        val activeFile = state.activeFile

        if (activeFile != null) {
            FileViewerScreen(
                file = activeFile,
                physicalFile = viewModel.getFileOnDisk(activeFile),
                folderName = activeFile.folderId?.let { folderNameMap[it] },
                isDark = isDark,
                readText = { viewModel.readTextFile(it) },
                onSaveText = { f, text -> viewModel.saveTextFile(f, text) },
                onBack = { viewModel.closeFile() },
                onAskGemini = { aiSheetFile = activeFile },
                onToggleStar = { viewModel.toggleStar(activeFile) },
                onShare = { viewModel.shareFile(context, activeFile) },
                onOpenExternal = { viewModel.openExternally(context, activeFile) },
                onExportCopy = { viewModel.prepareExport(activeFile) },
                onRename = { renameTargetFile = activeFile },
                onMove = { moveTargetIds = listOf(activeFile.id) },
                onDetails = { detailsTargetFile = activeFile },
                onDelete = { deleteTargetFiles = listOf(activeFile) },
            )
        } else {
            // Back handler to exit selection or search cleanly
            BackHandler(enabled = state.isSelectionMode || state.isSearchActive) {
                when {
                    state.isSelectionMode -> viewModel.clearSelection()
                    state.isSearchActive -> viewModel.setSearchActive(false)
                }
            }

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavRail = maxWidth >= 600.dp

                Row(modifier = Modifier.fillMaxSize()) {
                    if (useNavRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            header = {
                                Spacer(modifier = Modifier.size(12.dp))
                                FloatingActionButton(
                                    onClick = { showImportSheet = true },
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.testTag("rail_import_fab"),
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.action_import))
                                }
                                Spacer(modifier = Modifier.size(12.dp))
                            },
                            modifier = Modifier
                                .fillMaxHeight()
                                .windowInsetsPadding(WindowInsets.safeDrawing),
                        ) {
                            MainTab.entries.forEach { tab ->
                                val selected = state.activeTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(tab) },
                                    icon = { TabIcon(tab = tab, selected = selected) },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag("nav_rail_${tab.name.lowercase()}"),
                                )
                            }
                        }
                    }

                    Scaffold(
                        modifier = Modifier.weight(1f),
                        containerColor = MaterialTheme.colorScheme.background,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        topBar = {
                            if (state.isSelectionMode) {
                                SelectionTopBar(
                                    selectedCount = state.selectedFileIds.size,
                                    onClear = { viewModel.clearSelection() },
                                    onSelectAll = {
                                        val visible = when {
                                            state.activeFolderId != null -> state.activeFolderFiles
                                            state.activeTab == MainTab.STARRED -> state.starredFiles
                                            else -> state.filteredFiles
                                        }
                                        viewModel.selectAllVisible(visible)
                                    },
                                    onMove = { moveTargetIds = state.selectedFileIds.toList() },
                                    onStar = { viewModel.starSelected(true) },
                                    onShare = { viewModel.shareSelected(context) },
                                    onDelete = {
                                        deleteTargetFiles = state.allFiles.filter { it.id in state.selectedFileIds }
                                    },
                                )
                            } else if (state.activeFolderId == null) {
                                MainTopBar(
                                    activeTab = state.activeTab,
                                    isSearchActive = state.isSearchActive,
                                    searchQuery = state.searchQuery,
                                    onToggleSearch = {
                                        viewModel.setSearchActive(!state.isSearchActive)
                                        if (!state.isSearchActive && state.activeTab != MainTab.VAULT) {
                                            viewModel.selectTab(MainTab.VAULT)
                                        }
                                    },
                                    onSearchQueryChange = { viewModel.onSearchQueryChange(it) },
                                )
                            } else {
                                // Spacer top inset for FolderDetailScreen which renders its own header
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .windowInsetsPadding(WindowInsets.safeDrawing),
                                )
                            }
                        },
                        floatingActionButton = {
                            if (!useNavRail && !state.isSelectionMode && state.activeTab != MainTab.STORAGE) {
                                ExtendedFloatingActionButton(
                                    onClick = { showImportSheet = true },
                                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                                    text = { Text(stringResource(R.string.action_import)) },
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.testTag("main_import_fab"),
                                )
                            }
                        },
                        bottomBar = {
                            if (!useNavRail) {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                    tonalElevation = 0.dp,
                                    windowInsets = WindowInsets.navigationBars,
                                ) {
                                    MainTab.entries.forEach { tab ->
                                        val selected = state.activeTab == tab
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { viewModel.selectTab(tab) },
                                            icon = { TabIcon(tab = tab, selected = selected) },
                                            label = {
                                                Text(
                                                    text = tab.label,
                                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                                )
                                            },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            ),
                                            modifier = Modifier.testTag("nav_bar_${tab.name.lowercase()}"),
                                        )
                                    }
                                }
                            }
                        },
                    ) { innerPadding ->
                        AnimatedContent(
                            targetState = Pair(state.activeTab, state.activeFolderId),
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "main_tab_content",
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding),
                        ) { (tab, activeFolderId) ->
                            if (activeFolderId != null) {
                                FolderDetailScreen(
                                    folder = state.activeFolder,
                                    files = state.activeFolderFiles,
                                    allFolders = state.folders,
                                    selectedIds = state.selectedFileIds,
                                    isDark = isDark,
                                    getThumbnailFile = { viewModel.getThumbnailFile(it) },
                                    onBack = { viewModel.closeFolder() },
                                    onImportHere = { showImportSheet = true },
                                    onFileClick = { file ->
                                        if (state.isSelectionMode) viewModel.toggleSelection(file.id)
                                        else viewModel.openFile(file.id)
                                    },
                                    onFileLongClick = { file -> viewModel.toggleSelection(file.id) },
                                    onToggleStar = { viewModel.toggleStar(it) },
                                    onMoreClick = { actionSheetFile = it },
                                )
                            } else {
                                when (tab) {
                                    MainTab.VAULT -> VaultHomeScreen(
                                        state = state,
                                        isDark = isDark,
                                        getThumbnailFile = { viewModel.getThumbnailFile(it) },
                                        onImportPdf = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
                                        onImportAny = { anyFilePickerLauncher.launch(arrayOf("*/*")) },
                                        onOpenImportSheet = { showImportSheet = true },
                                        onSelectFilter = { viewModel.selectFilter(it) },
                                        onSelectSort = { viewModel.setSortOption(it) },
                                        onToggleViewMode = { viewModel.toggleViewMode() },
                                        onFileClick = { file ->
                                            if (state.isSelectionMode) viewModel.toggleSelection(file.id)
                                            else viewModel.openFile(file.id)
                                        },
                                        onFileLongClick = { file -> viewModel.toggleSelection(file.id) },
                                        onToggleStar = { viewModel.toggleStar(it) },
                                        onMoreClick = { actionSheetFile = it },
                                    )

                                    MainTab.FOLDERS -> FoldersScreen(
                                        state = state,
                                        onOpenFolder = { viewModel.openFolder(it) },
                                        onCreateFolder = {
                                            editingFolder = null
                                            showFolderEditor = true
                                        },
                                        onEditFolder = {
                                            editingFolder = it
                                            showFolderEditor = true
                                        },
                                        onDeleteFolder = { deletingFolder = it },
                                    )

                                    MainTab.STARRED -> StarredScreen(
                                        state = state,
                                        isDark = isDark,
                                        getThumbnailFile = { viewModel.getThumbnailFile(it) },
                                        onFileClick = { file ->
                                            if (state.isSelectionMode) viewModel.toggleSelection(file.id)
                                            else viewModel.openFile(file.id)
                                        },
                                        onFileLongClick = { file -> viewModel.toggleSelection(file.id) },
                                        onToggleStar = { viewModel.toggleStar(it) },
                                        onMoreClick = { actionSheetFile = it },
                                    )

                                    MainTab.STORAGE -> StorageSettingsScreen(
                                        state = state,
                                        userName = userName,
                                        userEmail = userEmail,
                                        cloudSyncState = cloudSyncState,
                                        isSyncingCloud = isSyncingCloud,
                                        onSyncNow = { viewModel.syncAllToCloud() },
                                        onSignOut = onSignOut,
                                        onSelectTheme = { viewModel.setThemeMode(it) },
                                        onOpenFile = { viewModel.openFile(it.id) },
                                        onRebuildThumbnails = { viewModel.rebuildThumbnails() },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom sheets & dialogs
        if (showImportSheet) {
            ImportActionSheet(
                onDismiss = { showImportSheet = false },
                onImportPdf = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
                onImportAny = { anyFilePickerLauncher.launch(arrayOf("*/*")) },
                onImportMedia = {
                    mediaPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo),
                    )
                },
                onCreateNote = { showCreateNote = true },
                onCreateFolder = {
                    editingFolder = null
                    showFolderEditor = true
                },
            )
        }

        actionSheetFile?.let { file ->
            FileActionsSheet(
                file = file,
                folderName = file.folderId?.let { folderNameMap[it] },
                onDismiss = { actionSheetFile = null },
                onOpen = { viewModel.openFile(file.id) },
                onAskGemini = { aiSheetFile = file },
                onToggleStar = { viewModel.toggleStar(file) },
                onRename = { renameTargetFile = file },
                onMove = { moveTargetIds = listOf(file.id) },
                onDetails = { detailsTargetFile = file },
                onShare = { viewModel.shareFile(context, file) },
                onOpenExternal = { viewModel.openExternally(context, file) },
                onExportCopy = { viewModel.prepareExport(file) },
                onDelete = { deleteTargetFiles = listOf(file) },
            )
        }

        renameTargetFile?.let { file ->
            RenameDialog(
                currentName = file.displayName,
                onDismiss = { renameTargetFile = null },
                onConfirm = { newName ->
                    viewModel.renameFile(file, newName)
                    renameTargetFile = null
                },
            )
        }

        moveTargetIds?.let { ids ->
            val currentFolder = if (ids.size == 1) {
                state.allFiles.firstOrNull { it.id == ids.first() }?.folderId
            } else null
            MoveToFolderDialog(
                folders = state.folders,
                currentFolderId = currentFolder,
                onDismiss = { moveTargetIds = null },
                onSelectFolder = { folderId ->
                    viewModel.moveFilesToFolder(ids, folderId)
                    moveTargetIds = null
                },
                onCreateNewFolder = {
                    editingFolder = null
                    showFolderEditor = true
                },
            )
        }

        detailsTargetFile?.let { file ->
            FileDetailsDialog(
                file = file,
                folderName = file.folderId?.let { folderNameMap[it] },
                onDismiss = { detailsTargetFile = null },
                onSaveNotesAndTags = { notes, tags ->
                    viewModel.updateNotesAndTags(file, notes, tags)
                },
            )
        }

        deleteTargetFiles?.let { files ->
            val title = if (files.size == 1) stringResource(R.string.label_delete_confirm_title)
            else "Delete ${files.size} files?"
            val message = if (files.size == 1) {
                "\"${files.first().displayName}\" will be permanently removed from Folio."
            } else {
                "These ${files.size} files will be permanently removed from Folio."
            }
            ConfirmDeleteDialog(
                title = title,
                message = message,
                onDismiss = { deleteTargetFiles = null },
                onConfirm = { viewModel.deleteFiles(files) },
            )
        }

        if (showFolderEditor) {
            FolderEditorDialog(
                existing = editingFolder,
                onDismiss = {
                    showFolderEditor = false
                    editingFolder = null
                },
                onConfirm = { name, colorIndex, iconKey ->
                    val existing = editingFolder
                    if (existing == null) {
                        viewModel.createFolder(name, colorIndex, iconKey)
                    } else {
                        viewModel.updateFolder(existing, name, colorIndex, iconKey)
                    }
                    showFolderEditor = false
                    editingFolder = null
                },
            )
        }

        deletingFolder?.let { folder ->
            ConfirmDeleteDialog(
                title = stringResource(R.string.label_delete_folder_title),
                message = stringResource(R.string.label_delete_folder_msg),
                onDismiss = { deletingFolder = null },
                onConfirm = { viewModel.deleteFolder(folder) },
            )
        }

        if (showCreateNote) {
            CreateNoteDialog(
                onDismiss = { showCreateNote = false },
                onCreate = { title, content ->
                    viewModel.createTextNote(title, content, folderId = state.activeFolderId)
                    showCreateNote = false
                },
            )
        }

        aiSheetFile?.let { target ->
            val freshFile = state.allFiles.firstOrNull { it.id == target.id } ?: target
            DocumentAiSheet(
                file = freshFile,
                physicalFile = viewModel.getFileOnDisk(freshFile),
                aiViewModel = aiViewModel,
                onApplyTagsAndNotes = { tags, notes ->
                    viewModel.updateNotesAndTags(freshFile, notes, tags)
                },
                onDismiss = { aiSheetFile = null },
            )
        }
    }
}

@Composable
private fun TabIcon(tab: MainTab, selected: Boolean) {
    val icon = when (tab) {
        MainTab.VAULT -> if (selected) Icons.Filled.Workspaces else Icons.Outlined.Workspaces
        MainTab.FOLDERS -> if (selected) Icons.Filled.Folder else Icons.Outlined.Folder
        MainTab.STARRED -> if (selected) Icons.Filled.Star else Icons.Outlined.StarBorder
        MainTab.STORAGE -> if (selected) Icons.Filled.PieChart else Icons.Outlined.PieChart
    }
    Icon(imageVector = icon, contentDescription = tab.label)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainTopBar(
    activeTab: MainTab,
    isSearchActive: Boolean,
    searchQuery: String,
    onToggleSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
) {
    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            titleContentColor = MaterialTheme.colorScheme.onBackground,
        ),
        title = {
            AnimatedVisibility(visible = isSearchActive) {
                TextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.action_search)) },
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_input"),
                )
            }
            if (!isSearchActive) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (activeTab == MainTab.VAULT) stringResource(R.string.app_name) else activeTab.label,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        if (activeTab == MainTab.VAULT) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "VAULT",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                    }
                }
            }
        },
        actions = {
            if (isSearchActive) {
                IconButton(
                    onClick = onToggleSearch,
                    modifier = Modifier.testTag("close_search_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.action_clear_search),
                    )
                }
            } else if (activeTab == MainTab.VAULT) {
                IconButton(
                    onClick = onToggleSearch,
                    modifier = Modifier.testTag("open_search_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = stringResource(R.string.action_search),
                    )
                }
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectionTopBar(
    selectedCount: Int,
    onClear: () -> Unit,
    onSelectAll: () -> Unit,
    onMove: () -> Unit,
    onStar: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        navigationIcon = {
            IconButton(onClick = onClear) {
                Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.action_clear_selection))
            }
        },
        title = {
            Text(
                text = "$selectedCount selected",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        actions = {
            IconButton(onClick = onSelectAll) {
                Icon(Icons.Outlined.SelectAll, contentDescription = stringResource(R.string.action_select_all))
            }
            IconButton(onClick = onStar) {
                Icon(Icons.Outlined.StarBorder, contentDescription = stringResource(R.string.action_star))
            }
            IconButton(onClick = onMove) {
                Icon(Icons.Outlined.DriveFileMove, contentDescription = stringResource(R.string.action_move))
            }
            IconButton(onClick = onShare) {
                Icon(Icons.Outlined.Share, contentDescription = stringResource(R.string.action_share))
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Outlined.DeleteOutline,
                    contentDescription = stringResource(R.string.action_delete),
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        },
    )
}
