package com.example.data

import android.content.Context
import android.net.Uri
import com.example.data.db.VaultDao
import com.example.data.db.VaultFileEntity
import com.example.data.db.VaultFolderEntity
import com.example.data.storage.VaultFileStorage
import kotlinx.coroutines.flow.Flow
import java.io.File

class VaultRepository(
    private val dao: VaultDao,
    val storage: VaultFileStorage,
) {
    val allFiles: Flow<List<VaultFileEntity>> = dao.observeAllFiles()
    val allFolders: Flow<List<VaultFolderEntity>> = dao.observeAllFolders()

    fun observeFile(id: Long): Flow<VaultFileEntity?> = dao.observeFileById(id)

    suspend fun importUris(uris: List<Uri>, folderId: Long? = null): Pair<Int, Int> {
        var successCount = 0
        var failCount = 0
        for (uri in uris) {
            storage.importFromUri(uri, folderId)
                .onSuccess { entity ->
                    dao.insertFile(entity)
                    successCount++
                }
                .onFailure {
                    failCount++
                }
        }
        return successCount to failCount
    }

    suspend fun createTextNote(
        title: String,
        content: String,
        folderId: Long? = null,
    ): Result<VaultFileEntity> {
        return storage.createTextNote(title, content, folderId).mapCatching { entity ->
            val id = dao.insertFile(entity)
            entity.copy(id = id)
        }
    }

    suspend fun readTextFile(entity: VaultFileEntity): Pair<String, Boolean> =
        storage.readTextContent(entity.storedFileName)

    suspend fun saveTextFile(entity: VaultFileEntity, content: String) {
        val (size, checksum) = storage.overwriteTextContent(entity.storedFileName, content)
        dao.updateSizeAndChecksum(entity.id, size, checksum)
    }

    suspend fun setStarred(id: Long, starred: Boolean) = dao.setStarred(id, starred)

    suspend fun renameFile(id: Long, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isNotEmpty()) dao.renameFile(id, trimmed)
    }

    suspend fun updateNotesAndTags(id: Long, notes: String, tags: String) =
        dao.updateNotesAndTags(id, notes.trim(), tags.trim())

    suspend fun moveFilesToFolder(ids: List<Long>, folderId: Long?) {
        if (ids.isNotEmpty()) dao.moveFilesToFolder(ids, folderId)
    }

    suspend fun markOpened(id: Long) = dao.markOpened(id, System.currentTimeMillis())

    suspend fun deleteFiles(files: List<VaultFileEntity>) {
        files.forEach { file ->
            storage.deletePhysicalFile(file.storedFileName, file.thumbnailFileName)
            dao.deleteFileById(file.id)
        }
    }

    suspend fun createFolder(name: String, colorIndex: Int, iconKey: String): Long {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return -1L
        return dao.insertFolder(
            VaultFolderEntity(
                name = trimmed,
                colorIndex = colorIndex,
                iconKey = iconKey,
            ),
        )
    }

    suspend fun renameFolder(folder: VaultFolderEntity, newName: String, colorIndex: Int, iconKey: String) {
        val trimmed = newName.trim()
        if (trimmed.isNotEmpty()) {
            dao.updateFolder(folder.copy(name = trimmed, colorIndex = colorIndex, iconKey = iconKey))
        }
    }

    suspend fun deleteFolder(folder: VaultFolderEntity) {
        dao.unassignFilesFromFolder(folder.id)
        dao.deleteFolderById(folder.id)
    }

    suspend fun rebuildAllThumbnails(): Int {
        val files = dao.getAllFilesSnapshot()
        var rebuilt = 0
        for (file in files) {
            if (file.fileCategory != FileCategory.PDF && file.fileCategory != FileCategory.IMAGE) continue
            val physical = storage.getFile(file.storedFileName)
            if (!physical.exists()) continue
            val key = file.storedFileName.substringBeforeLast('.')
            val (thumb, pages) = storage.generateThumbnail(physical, file.fileCategory, key)
            if (thumb != null) {
                dao.updateThumbnailAndPages(file.id, thumb, pages)
                rebuilt++
            }
        }
        return rebuilt
    }

    suspend fun exportToUri(targetUri: Uri, entity: VaultFileEntity): Result<Unit> =
        storage.exportToUri(targetUri, entity.storedFileName)

    fun getFileOnDisk(entity: VaultFileEntity): File = storage.getFile(entity.storedFileName)

    fun getThumbnailFile(entity: VaultFileEntity): File? =
        storage.getThumbnailFile(entity.thumbnailFileName)

    fun getDeviceFreeBytes(): Long = storage.getDeviceFreeBytes()

    fun shareFile(context: Context, entity: VaultFileEntity): Boolean =
        storage.shareFile(context, entity)

    fun shareMultipleFiles(context: Context, entities: List<VaultFileEntity>): Boolean =
        storage.shareMultipleFiles(context, entities)

    fun openExternally(context: Context, entity: VaultFileEntity): Boolean =
        storage.openExternally(context, entity)
}
