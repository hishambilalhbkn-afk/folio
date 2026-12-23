package com.example.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.FileCategory

@Entity(
    tableName = "vault_folders",
    indices = [Index(value = ["name"], unique = false)],
)
data class VaultFolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorIndex: Int = 0,
    val iconKey: String = "folder",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "vault_files",
    indices = [Index(value = ["folderId"]), Index(value = ["category"]), Index(value = ["isStarred"])],
)
data class VaultFileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val displayName: String,
    val originalFileName: String,
    val storedFileName: String,
    val extension: String,
    val mimeType: String,
    val sizeBytes: Long,
    val category: String = FileCategory.OTHER.name,
    val folderId: Long? = null,
    val isStarred: Boolean = false,
    val tags: String = "",
    val notes: String = "",
    val pageCount: Int = 0,
    val thumbnailFileName: String? = null,
    val sha256Short: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val lastOpenedAt: Long? = null,
) {
    val fileCategory: FileCategory
        get() = runCatching { FileCategory.valueOf(category) }.getOrDefault(FileCategory.OTHER)

    val tagList: List<String>
        get() = tags.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
}
