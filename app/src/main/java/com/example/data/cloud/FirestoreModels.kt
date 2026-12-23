package com.example.data.cloud

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CloudUserProfile(
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CloudVaultFolder(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val colorIndex: Long = 0L,
    val iconKey: String = "folder",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CloudVaultFileMeta(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val originalFileName: String = "",
    val extension: String = "",
    val mimeType: String = "application/octet-stream",
    val sizeBytes: Long = 0L,
    val category: String = "OTHER",
    val folderId: String? = null,
    val starred: Boolean = false,
    val tags: List<String> = emptyList(),
    val notes: String = "",
    val pageCount: Long = 0L,
    val sha256Short: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)
