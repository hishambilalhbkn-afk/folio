package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface VaultDao {
    @Query("SELECT * FROM vault_files ORDER BY createdAt DESC")
    fun observeAllFiles(): Flow<List<VaultFileEntity>>

    @Query("SELECT * FROM vault_files WHERE id = :id LIMIT 1")
    fun observeFileById(id: Long): Flow<VaultFileEntity?>

    @Query("SELECT * FROM vault_files WHERE id = :id LIMIT 1")
    suspend fun getFileById(id: Long): VaultFileEntity?

    @Query("SELECT * FROM vault_files")
    suspend fun getAllFilesSnapshot(): List<VaultFileEntity>

    @Query("SELECT * FROM vault_folders")
    suspend fun getAllFoldersSnapshot(): List<VaultFolderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFile(file: VaultFileEntity): Long

    @Update
    suspend fun updateFile(file: VaultFileEntity)

    @Query("DELETE FROM vault_files WHERE id = :id")
    suspend fun deleteFileById(id: Long)

    @Query("UPDATE vault_files SET isStarred = :starred WHERE id = :id")
    suspend fun setStarred(id: Long, starred: Boolean)

    @Query("UPDATE vault_files SET folderId = :folderId WHERE id IN (:ids)")
    suspend fun moveFilesToFolder(ids: List<Long>, folderId: Long?)

    @Query("UPDATE vault_files SET displayName = :newName WHERE id = :id")
    suspend fun renameFile(id: Long, newName: String)

    @Query("UPDATE vault_files SET notes = :notes, tags = :tags WHERE id = :id")
    suspend fun updateNotesAndTags(id: Long, notes: String, tags: String)

    @Query("UPDATE vault_files SET lastOpenedAt = :timestamp WHERE id = :id")
    suspend fun markOpened(id: Long, timestamp: Long)

    @Query("UPDATE vault_files SET sizeBytes = :sizeBytes, sha256Short = :checksum WHERE id = :id")
    suspend fun updateSizeAndChecksum(id: Long, sizeBytes: Long, checksum: String)

    @Query("UPDATE vault_files SET thumbnailFileName = :thumb, pageCount = :pages WHERE id = :id")
    suspend fun updateThumbnailAndPages(id: Long, thumb: String?, pages: Int)

    @Query("UPDATE vault_files SET folderId = NULL WHERE folderId = :folderId")
    suspend fun unassignFilesFromFolder(folderId: Long)

    // Folders
    @Query("SELECT * FROM vault_folders ORDER BY name COLLATE NOCASE ASC")
    fun observeAllFolders(): Flow<List<VaultFolderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFolder(folder: VaultFolderEntity): Long

    @Update
    suspend fun updateFolder(folder: VaultFolderEntity)

    @Query("DELETE FROM vault_folders WHERE id = :id")
    suspend fun deleteFolderById(id: Long)
}
