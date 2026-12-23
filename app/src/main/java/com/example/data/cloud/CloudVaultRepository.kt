package com.example.data.cloud

import android.content.Context
import com.example.R
import com.example.data.FolderIconKeys
import com.example.data.db.VaultFileEntity
import com.example.data.db.VaultFolderEntity
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private val ALLOWED_CATEGORIES = setOf("PDF", "IMAGE", "DOCUMENT", "ARCHIVE", "MEDIA", "OTHER")

class CloudVaultRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id),
        ),
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google to sync with Firestore.")

    private fun folderDocId(localFolderId: Long): String = "folder_$localFolderId"

    private fun fileDocId(file: VaultFileEntity): String {
        val raw = file.storedFileName.substringBeforeLast('.')
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return cleaned.take(128).ifBlank { "file_${file.id}" }
    }

    fun observeFolders(): Flow<List<CloudVaultFolder>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/folders"
        emitAll(
            db.collection("users").document(uid).collection("folders")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudVaultFolder::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                },
        )
    }

    fun observeFiles(): Flow<List<CloudVaultFileMeta>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/files"
        emitAll(
            db.collection("users").document(uid).collection("files")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudVaultFileMeta::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                },
        )
    }

    suspend fun ensureUserProfile(): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
            val uid = user.uid
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            val safeName = (user.displayName ?: user.email?.substringBefore('@') ?: "Folio User")
                .trim()
                .ifBlank { "Folio User" }
                .take(120)
            val safeEmail = user.email?.trim()?.take(200)?.takeIf { it.isNotEmpty() }

            val existing = ref.get().await()
            if (existing.exists()) {
                val updateMap = mutableMapOf<String, Any?>(
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                ref.update(updateMap).await()
            } else {
                val createMap = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                ref.set(createMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertFolder(folder: VaultFolderEntity): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/folders"
        return try {
            val uid = requireUserId()
            val id = folderDocId(folder.id)
            val ref = db.collection("users").document(uid).collection("folders").document(id)
            docPath = ref.path
            val safeName = folder.name.trim().ifBlank { "Folder" }.take(80)
            val safeColor = folder.colorIndex.coerceIn(0, 32)
            val safeIcon = if (folder.iconKey in FolderIconKeys) folder.iconKey else "folder"

            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "name" to safeName,
                        "colorIndex" to safeColor.toLong(),
                        "iconKey" to safeIcon,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "name" to safeName,
                        "colorIndex" to safeColor.toLong(),
                        "iconKey" to safeIcon,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteFolder(localFolderId: Long): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/folders"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("folders").document(folderDocId(localFolderId))
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertFile(file: VaultFileEntity): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/files"
        return try {
            val uid = requireUserId()
            val id = fileDocId(file)
            val ref = db.collection("users").document(uid).collection("files").document(id)
            docPath = ref.path

            val safeDisplay = file.displayName.trim().ifBlank { "Untitled" }.take(200)
            val safeOrig = file.originalFileName.trim().ifBlank { safeDisplay }.take(200)
            val safeExt = file.extension.trim().lowercase().take(16)
            val safeMime = file.mimeType.trim().ifBlank { "application/octet-stream" }.take(128)
            val safeCategory = if (file.category in ALLOWED_CATEGORIES) file.category else "OTHER"
            val safeFolder = file.folderId?.takeIf { it > 0L }?.let { folderDocId(it) }
            val safeTags = file.tagList.map { it.take(40) }.take(20)
            val safeNotes = file.notes.take(4000)
            val safePages = file.pageCount.coerceIn(0, 100_000).toLong()
            val safeSize = file.sizeBytes.coerceIn(0L, 10_737_418_240L)
            val safeSha = file.sha256Short.take(64)

            val snap = ref.get().await()
            if (snap.exists()) {
                val updateMap = mutableMapOf<String, Any>(
                    "displayName" to safeDisplay,
                    "folderId" to (safeFolder ?: FieldValue.delete()),
                    "starred" to file.isStarred,
                    "tags" to safeTags,
                    "notes" to safeNotes,
                    "sizeBytes" to safeSize,
                    "sha256Short" to safeSha,
                    "pageCount" to safePages,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                ref.update(updateMap).await()
            } else {
                val createMap = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "displayName" to safeDisplay,
                    "originalFileName" to safeOrig,
                    "extension" to safeExt,
                    "mimeType" to safeMime,
                    "sizeBytes" to safeSize,
                    "category" to safeCategory,
                    "folderId" to safeFolder,
                    "starred" to file.isStarred,
                    "tags" to safeTags,
                    "notes" to safeNotes,
                    "pageCount" to safePages,
                    "sha256Short" to safeSha,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                ref.set(createMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteFile(file: VaultFileEntity): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/files"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("files").document(fileDocId(file))
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncAllLocalToCloud(
        folders: List<VaultFolderEntity>,
        files: List<VaultFileEntity>,
    ): Result<Int> {
        return try {
            ensureUserProfile().getOrThrow()
            folders.forEach { upsertFolder(it).getOrThrow() }
            files.forEach { upsertFile(it).getOrThrow() }
            Result.success(files.size + folders.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
