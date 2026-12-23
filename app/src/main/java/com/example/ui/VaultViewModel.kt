package com.example.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.FileCategory
import com.example.data.FileFilterChip
import com.example.data.SortOption
import com.example.data.ThemeMode
import com.example.data.VaultRepository
import com.example.data.ViewMode
import com.example.data.cloud.CloudVaultRepository
import com.example.data.db.FolioDatabase
import com.example.data.db.VaultFileEntity
import com.example.data.db.VaultFolderEntity
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.storage.VaultFileStorage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

enum class MainTab(val label: String) {
    VAULT("Vault"),
    FOLDERS("Folders"),
    STARRED("Starred"),
    STORAGE("Storage"),
}

data class CategoryStorageStat(
    val category: FileCategory,
    val count: Int,
    val bytes: Long,
)

sealed interface CloudSyncUiState {
    data object Loading : CloudSyncUiState
    data class Synced(val fileCount: Int, val folderCount: Int) : CloudSyncUiState
    data class Error(val message: String) : CloudSyncUiState
}

data class VaultUiState(
    val isLoading: Boolean = true,
    val activeTab: MainTab = MainTab.VAULT,
    val activeFolderId: Long? = null,
    val activeFileId: Long? = null,
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    val activeFilter: FileFilterChip = FileFilterChip.ALL,
    val viewMode: ViewMode = ViewMode.GRID,
    val sortOption: SortOption = SortOption.NEWEST,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val allFiles: List<VaultFileEntity> = emptyList(),
    val filteredFiles: List<VaultFileEntity> = emptyList(),
    val starredFiles: List<VaultFileEntity> = emptyList(),
    val folders: List<VaultFolderEntity> = emptyList(),
    val folderCounts: Map<Long, Int> = emptyMap(),
    val folderSizes: Map<Long, Long> = emptyMap(),
    val unfiledCount: Int = 0,
    val categoryStats: List<CategoryStorageStat> = emptyList(),
    val totalStoredBytes: Long = 0L,
    val deviceFreeBytes: Long = 0L,
    val largestFiles: List<VaultFileEntity> = emptyList(),
    val selectedFileIds: Set<Long> = emptySet(),
    val isImporting: Boolean = false,
) {
    val isSelectionMode: Boolean get() = selectedFileIds.isNotEmpty()
    val activeFolder: VaultFolderEntity? get() = folders.firstOrNull { it.id == activeFolderId }
    val activeFile: VaultFileEntity? get() = allFiles.firstOrNull { it.id == activeFileId }
    val activeFolderFiles: List<VaultFileEntity>
        get() = if (activeFolderId == null) emptyList()
        else applySort(
            if (activeFolderId == UNFILED_FOLDER_ID) allFiles.filter { it.folderId == null }
            else allFiles.filter { it.folderId == activeFolderId },
            sortOption,
        )

    companion object {
        const val UNFILED_FOLDER_ID = -100L
    }
}

private fun applySort(list: List<VaultFileEntity>, sortOption: SortOption): List<VaultFileEntity> =
    when (sortOption) {
        SortOption.NEWEST -> list.sortedByDescending { it.createdAt }
        SortOption.OLDEST -> list.sortedBy { it.createdAt }
        SortOption.NAME_ASC -> list.sortedBy { it.displayName.lowercase() }
        SortOption.NAME_DESC -> list.sortedByDescending { it.displayName.lowercase() }
        SortOption.SIZE_DESC -> list.sortedByDescending { it.sizeBytes }
        SortOption.SIZE_ASC -> list.sortedBy { it.sizeBytes }
    }

sealed interface VaultEvent {
    data class ShowMessage(val message: String) : VaultEvent
}

class VaultViewModel(
    application: Application,
    val userId: String,
    private val cloudRepo: CloudVaultRepository = CloudVaultRepository(application),
) : ViewModel() {
    private val database = FolioDatabase.getInstance(application)
    private val storage = VaultFileStorage(application)
    val repository = VaultRepository(database.vaultDao(), storage, cloudRepo)
    private val prefsRepo = UserPreferencesRepository(application)

    private val _activeTab = MutableStateFlow(MainTab.VAULT)
    private val _activeFolderId = MutableStateFlow<Long?>(null)
    private val _activeFileId = MutableStateFlow<Long?>(null)
    private val _searchQuery = MutableStateFlow("")
    private val _isSearchActive = MutableStateFlow(false)
    private val _activeFilter = MutableStateFlow(FileFilterChip.ALL)
    private val _selectedFileIds = MutableStateFlow<Set<Long>>(emptySet())
    private val _isImporting = MutableStateFlow(false)
    private val _isSyncingCloud = MutableStateFlow(false)
    val isSyncingCloud: StateFlow<Boolean> = _isSyncingCloud.asStateFlow()

    private val _events = MutableSharedFlow<VaultEvent>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    private val _pendingExportFile = MutableStateFlow<VaultFileEntity?>(null)
    val pendingExportFile: StateFlow<VaultFileEntity?> = _pendingExportFile.asStateFlow()

    // Two-tier error-safe Firestore observation for cloud sync badge
    val cloudSyncState: StateFlow<CloudSyncUiState> = combine(
        cloudRepo.observeFiles(),
        cloudRepo.observeFolders(),
    ) { cloudFiles, cloudFolders ->
        CloudSyncUiState.Synced(
            fileCount = cloudFiles.size,
            folderCount = cloudFolders.size,
        ) as CloudSyncUiState
    }.catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        emit(CloudSyncUiState.Error(rootError.localizedMessage ?: "Cloud sync unavailable"))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = CloudSyncUiState.Loading,
    )

    init {
        if (userId.isNotBlank()) {
            viewModelScope.launch {
                cloudRepo.ensureUserProfile()
            }
        }
    }

    private data class NavState(
        val tab: MainTab,
        val folderId: Long?,
        val fileId: Long?,
        val searchQuery: String,
        val isSearchActive: Boolean,
        val filter: FileFilterChip,
        val selectedIds: Set<Long>,
        val isImporting: Boolean,
    )

    private val navFlow = combine(
        combine(_activeTab, _activeFolderId, _activeFileId) { tab, fid, fileId ->
            Triple(tab, fid, fileId)
        },
        combine(_searchQuery, _isSearchActive, _activeFilter) { q, active, filter ->
            Triple(q, active, filter)
        },
        combine(_selectedFileIds, _isImporting) { sel, imp -> sel to imp },
    ) { (tab, fid, fileId), (q, active, filter), (sel, imp) ->
        NavState(tab, fid, fileId, q, active, filter, sel, imp)
    }

    val uiState: StateFlow<VaultUiState> = combine(
        repository.allFiles,
        repository.allFolders,
        prefsRepo.preferencesFlow,
        navFlow,
    ) { files, folders, prefs, nav ->
        buildUiState(files, folders, prefs, nav)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = VaultUiState(isLoading = true, deviceFreeBytes = repository.getDeviceFreeBytes()),
    )

    private fun buildUiState(
        files: List<VaultFileEntity>,
        folders: List<VaultFolderEntity>,
        prefs: UserPreferences,
        nav: NavState,
    ): VaultUiState {
        val query = nav.searchQuery.trim().lowercase()
        val filteredByCategory = when (nav.filter) {
            FileFilterChip.ALL -> files
            FileFilterChip.PDF -> files.filter { it.fileCategory == FileCategory.PDF }
            FileFilterChip.IMAGE -> files.filter { it.fileCategory == FileCategory.IMAGE }
            FileFilterChip.DOCUMENT -> files.filter { it.fileCategory == FileCategory.DOCUMENT }
            FileFilterChip.ARCHIVE -> files.filter { it.fileCategory == FileCategory.ARCHIVE }
            FileFilterChip.MEDIA -> files.filter { it.fileCategory == FileCategory.MEDIA }
            FileFilterChip.STARRED -> files.filter { it.isStarred }
        }
        val folderNameMap = folders.associate { it.id to it.name.lowercase() }
        val searched = if (query.isEmpty()) {
            filteredByCategory
        } else {
            filteredByCategory.filter { file ->
                file.displayName.lowercase().contains(query) ||
                    file.extension.lowercase().contains(query) ||
                    file.tags.lowercase().contains(query) ||
                    file.notes.lowercase().contains(query) ||
                    (file.folderId?.let { folderNameMap[it]?.contains(query) } == true)
            }
        }
        val sortedFiltered = applySort(searched, prefs.sortOption)
        val starred = applySort(files.filter { it.isStarred }, prefs.sortOption)

        val counts = mutableMapOf<Long, Int>()
        val sizes = mutableMapOf<Long, Long>()
        var unfiled = 0
        files.forEach { file ->
            val fid = file.folderId
            if (fid == null) {
                unfiled++
            } else {
                counts[fid] = (counts[fid] ?: 0) + 1
                sizes[fid] = (sizes[fid] ?: 0L) + file.sizeBytes
            }
        }

        val stats = FileCategory.entries.map { cat ->
            val matching = files.filter { it.fileCategory == cat }
            CategoryStorageStat(
                category = cat,
                count = matching.size,
                bytes = matching.sumOf { it.sizeBytes },
            )
        }

        val validSelection = nav.selectedIds.intersect(files.map { it.id }.toSet())

        return VaultUiState(
            isLoading = false,
            activeTab = nav.tab,
            activeFolderId = nav.folderId,
            activeFileId = nav.fileId,
            searchQuery = nav.searchQuery,
            isSearchActive = nav.isSearchActive,
            activeFilter = nav.filter,
            viewMode = prefs.viewMode,
            sortOption = prefs.sortOption,
            themeMode = prefs.themeMode,
            allFiles = files,
            filteredFiles = sortedFiltered,
            starredFiles = starred,
            folders = folders,
            folderCounts = counts,
            folderSizes = sizes,
            unfiledCount = unfiled,
            categoryStats = stats,
            totalStoredBytes = files.sumOf { it.sizeBytes },
            deviceFreeBytes = repository.getDeviceFreeBytes(),
            largestFiles = files.sortedByDescending { it.sizeBytes }.take(5),
            selectedFileIds = validSelection,
            isImporting = nav.isImporting,
        )
    }

    // Cloud Sync
    fun syncAllToCloud() {
        viewModelScope.launch {
            _isSyncingCloud.value = true
            repository.syncAllToCloud()
                .onSuccess { count ->
                    _events.emit(VaultEvent.ShowMessage("Synced $count record(s) to Firebase"))
                }
                .onFailure { err ->
                    _events.emit(VaultEvent.ShowMessage(err.localizedMessage ?: "Cloud sync failed"))
                }
            _isSyncingCloud.value = false
        }
    }

    // Navigation
    fun selectTab(tab: MainTab) {
        _activeTab.value = tab
        if (tab != MainTab.FOLDERS) _activeFolderId.value = null
        clearSelection()
    }

    fun openFolder(folderId: Long?) {
        _activeFolderId.value = folderId
        clearSelection()
    }

    fun closeFolder() {
        _activeFolderId.value = null
        clearSelection()
    }

    fun openFile(fileId: Long) {
        _activeFileId.value = fileId
        viewModelScope.launch { repository.markOpened(fileId) }
    }

    fun closeFile() {
        _activeFileId.value = null
    }

    // Search & filter
    fun setSearchActive(active: Boolean) {
        _isSearchActive.value = active
        if (!active) _searchQuery.value = ""
    }

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    fun selectFilter(filter: FileFilterChip) {
        _activeFilter.value = filter
    }

    // Preferences
    fun toggleViewMode() {
        viewModelScope.launch {
            val next = if (uiState.value.viewMode == ViewMode.GRID) ViewMode.LIST else ViewMode.GRID
            prefsRepo.setViewMode(next)
        }
    }

    fun setSortOption(option: SortOption) {
        viewModelScope.launch { prefsRepo.setSortOption(option) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    }

    // Multi-select
    fun toggleSelection(fileId: Long) {
        val current = _selectedFileIds.value
        _selectedFileIds.value = if (fileId in current) current - fileId else current + fileId
    }

    fun selectAllVisible(files: List<VaultFileEntity>) {
        _selectedFileIds.value = files.map { it.id }.toSet()
    }

    fun clearSelection() {
        _selectedFileIds.value = emptySet()
    }

    // Import & file creation
    fun importUris(uris: List<Uri>, folderId: Long? = null, openIfSingle: Boolean = false) {
        if (uris.isEmpty()) return
        val normalizedFolderId = folderId?.takeIf { it > 0L }
        viewModelScope.launch {
            _isImporting.value = true
            val (ok, failed) = repository.importUris(uris, normalizedFolderId)
            _isImporting.value = false
            val msg = when {
                ok > 0 && failed == 0 -> if (ok == 1) "Saved 1 file to Folio" else "Saved $ok files to Folio"
                ok > 0 && failed > 0 -> "Saved $ok files ($failed failed)"
                else -> "Could not import selected file(s)"
            }
            _events.emit(VaultEvent.ShowMessage(msg))
            if (openIfSingle && ok == 1) {
                uiState.value.allFiles.maxByOrNull { it.createdAt }?.let { openFile(it.id) }
            }
        }
    }

    fun createTextNote(title: String, content: String, folderId: Long? = null) {
        val normalizedFolderId = folderId?.takeIf { it > 0L }
        viewModelScope.launch {
            repository.createTextNote(title, content, normalizedFolderId)
                .onSuccess { created ->
                    _events.emit(VaultEvent.ShowMessage("Created ${created.displayName}"))
                    openFile(created.id)
                }
                .onFailure {
                    _events.emit(VaultEvent.ShowMessage("Failed to create note"))
                }
        }
    }

    suspend fun readTextFile(entity: VaultFileEntity): Pair<String, Boolean> =
        repository.readTextFile(entity)

    fun saveTextFile(entity: VaultFileEntity, content: String) {
        viewModelScope.launch {
            repository.saveTextFile(entity, content)
            _events.emit(VaultEvent.ShowMessage("Saved changes"))
        }
    }

    // File actions
    fun toggleStar(file: VaultFileEntity) {
        viewModelScope.launch {
            repository.setStarred(file.id, !file.isStarred)
        }
    }

    fun starSelected(starred: Boolean) {
        val ids = _selectedFileIds.value
        viewModelScope.launch {
            ids.forEach { id -> repository.setStarred(id, starred) }
            clearSelection()
            _events.emit(VaultEvent.ShowMessage(if (starred) "Starred selected files" else "Removed stars"))
        }
    }

    fun renameFile(file: VaultFileEntity, newName: String) {
        viewModelScope.launch {
            repository.renameFile(file.id, newName)
            _events.emit(VaultEvent.ShowMessage("Renamed file"))
        }
    }

    fun updateNotesAndTags(file: VaultFileEntity, notes: String, tags: String) {
        viewModelScope.launch {
            repository.updateNotesAndTags(file.id, notes, tags)
            _events.emit(VaultEvent.ShowMessage("Updated details"))
        }
    }

    fun moveFilesToFolder(ids: List<Long>, folderId: Long?) {
        val targetId = folderId?.takeIf { it > 0L }
        viewModelScope.launch {
            repository.moveFilesToFolder(ids, targetId)
            clearSelection()
            val label = if (targetId == null) "Unfiled"
            else uiState.value.folders.firstOrNull { it.id == targetId }?.name ?: "folder"
            _events.emit(VaultEvent.ShowMessage("Moved to $label"))
        }
    }

    fun deleteFiles(files: List<VaultFileEntity>) {
        if (files.isEmpty()) return
        val deletingActive = files.any { it.id == _activeFileId.value }
        viewModelScope.launch {
            repository.deleteFiles(files)
            if (deletingActive) _activeFileId.value = null
            clearSelection()
            _events.emit(
                VaultEvent.ShowMessage(
                    if (files.size == 1) "Deleted ${files.first().displayName}"
                    else "Deleted ${files.size} files",
                ),
            )
        }
    }

    // Export
    fun prepareExport(file: VaultFileEntity) {
        _pendingExportFile.value = file
    }

    fun clearPendingExport() {
        _pendingExportFile.value = null
    }

    fun exportPendingToUri(targetUri: Uri) {
        val file = _pendingExportFile.value ?: return
        _pendingExportFile.value = null
        viewModelScope.launch {
            repository.exportToUri(targetUri, file)
                .onSuccess { _events.emit(VaultEvent.ShowMessage("Saved copy of ${file.displayName}")) }
                .onFailure { _events.emit(VaultEvent.ShowMessage("Failed to save copy")) }
        }
    }

    // Sharing / external
    fun shareFile(context: Context, file: VaultFileEntity) {
        if (!repository.shareFile(context, file)) {
            viewModelScope.launch { _events.emit(VaultEvent.ShowMessage("Unable to share file")) }
        }
    }

    fun shareSelected(context: Context) {
        val files = uiState.value.allFiles.filter { it.id in _selectedFileIds.value }
        if (!repository.shareMultipleFiles(context, files)) {
            viewModelScope.launch { _events.emit(VaultEvent.ShowMessage("Unable to share files")) }
        }
        clearSelection()
    }

    fun openExternally(context: Context, file: VaultFileEntity) {
        if (!repository.openExternally(context, file)) {
            viewModelScope.launch {
                _events.emit(VaultEvent.ShowMessage("No app found to open this file type"))
            }
        }
    }

    // Folders
    fun createFolder(name: String, colorIndex: Int, iconKey: String) {
        viewModelScope.launch {
            val id = repository.createFolder(name, colorIndex, iconKey)
            if (id > 0L) {
                _events.emit(VaultEvent.ShowMessage("Created folder \"$name\""))
            }
        }
    }

    fun updateFolder(folder: VaultFolderEntity, newName: String, colorIndex: Int, iconKey: String) {
        viewModelScope.launch {
            repository.renameFolder(folder, newName, colorIndex, iconKey)
            _events.emit(VaultEvent.ShowMessage("Updated folder"))
        }
    }

    fun deleteFolder(folder: VaultFolderEntity) {
        viewModelScope.launch {
            if (_activeFolderId.value == folder.id) _activeFolderId.value = null
            repository.deleteFolder(folder)
            _events.emit(VaultEvent.ShowMessage("Removed folder \"${folder.name}\""))
        }
    }

    fun rebuildThumbnails() {
        viewModelScope.launch {
            _isImporting.value = true
            val count = repository.rebuildAllThumbnails()
            _isImporting.value = false
            _events.emit(VaultEvent.ShowMessage("Refreshed $count preview thumbnail(s)"))
        }
    }

    fun getFileOnDisk(file: VaultFileEntity): File = repository.getFileOnDisk(file)
    fun getThumbnailFile(file: VaultFileEntity): File? = repository.getThumbnailFile(file)
}
