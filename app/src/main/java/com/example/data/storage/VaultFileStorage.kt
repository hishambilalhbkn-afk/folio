package com.example.data.storage

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.os.StatFs
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.example.data.FileCategory
import com.example.data.categorizeFile
import com.example.data.db.VaultFileEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID

data class StoredFileResult(
    val entity: VaultFileEntity,
)

class VaultFileStorage(private val context: Context) {
    private val appContext = context.applicationContext

    val vaultDir: File
        get() = File(appContext.filesDir, "vault").apply { if (!exists()) mkdirs() }

    val thumbDir: File
        get() = File(appContext.filesDir, "thumbnails").apply { if (!exists()) mkdirs() }

    fun getFile(storedFileName: String): File = File(vaultDir, storedFileName)

    fun getThumbnailFile(thumbnailFileName: String?): File? {
        if (thumbnailFileName.isNullOrBlank()) return null
        val file = File(thumbDir, thumbnailFileName)
        return if (file.exists()) file else null
    }

    suspend fun importFromUri(uri: Uri, folderId: Long? = null): Result<VaultFileEntity> =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolver = appContext.contentResolver
                val queriedName = resolveDisplayName(uri)
                val queriedMime = resolver.getType(uri)
                val extFromName = queriedName.substringAfterLast('.', "").lowercase(Locale.ROOT)
                val ext = when {
                    extFromName.isNotBlank() && extFromName.length <= 10 -> extFromName
                    !queriedMime.isNullOrBlank() -> MimeTypeMap.getSingleton()
                        .getExtensionFromMimeType(queriedMime)
                        ?.lowercase(Locale.ROOT)
                        .orEmpty()
                    else -> ""
                }
                val finalMime = queriedMime?.takeIf { it.isNotBlank() }
                    ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
                    ?: "application/octet-stream"

                val originalName = if (queriedName.isNotBlank()) {
                    queriedName
                } else {
                    val base = "File_${System.currentTimeMillis() % 100000}"
                    if (ext.isNotBlank()) "$base.$ext" else base
                }

                val uuid = UUID.randomUUID().toString()
                val storedFileName = if (ext.isNotBlank()) "$uuid.$ext" else uuid
                val destFile = File(vaultDir, storedFileName)

                val digest = MessageDigest.getInstance("SHA-256")
                var totalBytes = 0L

                val inputStream = resolver.openInputStream(uri)
                    ?: throw IllegalStateException("Unable to read selected file.")

                inputStream.use { input ->
                    FileOutputStream(destFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            totalBytes += read
                        }
                        output.flush()
                    }
                }

                val checksumHex = digest.digest().joinToString("") { "%02x".format(it) }.take(12)
                val category = categorizeFile(ext, finalMime)
                val (thumbName, pageCount) = generateThumbnail(destFile, category, uuid)

                VaultFileEntity(
                    displayName = originalName,
                    originalFileName = originalName,
                    storedFileName = storedFileName,
                    extension = ext,
                    mimeType = finalMime,
                    sizeBytes = totalBytes,
                    category = category.name,
                    folderId = folderId,
                    pageCount = pageCount,
                    thumbnailFileName = thumbName,
                    sha256Short = checksumHex,
                    createdAt = System.currentTimeMillis(),
                )
            }
        }

    suspend fun createTextNote(
        rawTitle: String,
        content: String,
        folderId: Long? = null,
    ): Result<VaultFileEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val cleaned = rawTitle.trim().ifBlank { "Untitled Note" }
            val ext = cleaned.substringAfterLast('.', "").lowercase(Locale.ROOT)
            val hasSupportedExt = ext.isNotBlank() && ext.length <= 6 && cleaned.contains('.')
            val fileName = if (hasSupportedExt) cleaned else "$cleaned.txt"
            val finalExt = if (hasSupportedExt) ext else "txt"
            val mimeType = MimeTypeMap.getSingleton().getMimeTypeFromExtension(finalExt)
                ?: "text/plain"

            val uuid = UUID.randomUUID().toString()
            val storedFileName = "$uuid.$finalExt"
            val destFile = File(vaultDir, storedFileName)
            val bytes = content.toByteArray(Charsets.UTF_8)
            destFile.writeBytes(bytes)

            val checksumHex = sha256Short(bytes)

            VaultFileEntity(
                displayName = fileName,
                originalFileName = fileName,
                storedFileName = storedFileName,
                extension = finalExt,
                mimeType = mimeType,
                sizeBytes = bytes.size.toLong(),
                category = categorizeFile(finalExt, mimeType).name,
                folderId = folderId,
                pageCount = 0,
                thumbnailFileName = null,
                sha256Short = checksumHex,
                createdAt = System.currentTimeMillis(),
            )
        }
    }

    suspend fun readTextContent(storedFileName: String, maxBytes: Int = 512 * 1024): Pair<String, Boolean> =
        withContext(Dispatchers.IO) {
            val file = getFile(storedFileName)
            if (!file.exists()) return@withContext "" to false
            val truncated = file.length() > maxBytes
            val text = file.inputStream().use { input ->
                val toRead = minOf(file.length(), maxBytes.toLong()).toInt()
                val buf = ByteArray(toRead)
                var offset = 0
                while (offset < toRead) {
                    val read = input.read(buf, offset, toRead - offset)
                    if (read <= 0) break
                    offset += read
                }
                String(buf, 0, offset, Charsets.UTF_8)
            }
            text to truncated
        }

    suspend fun overwriteTextContent(storedFileName: String, content: String): Pair<Long, String> =
        withContext(Dispatchers.IO) {
            val file = getFile(storedFileName)
            val bytes = content.toByteArray(Charsets.UTF_8)
            file.writeBytes(bytes)
            bytes.size.toLong() to sha256Short(bytes)
        }

    suspend fun exportToUri(targetUri: Uri, storedFileName: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val src = getFile(storedFileName)
                require(src.exists()) { "Stored file missing." }
                val out = appContext.contentResolver.openOutputStream(targetUri)
                    ?: throw IllegalStateException("Unable to write to destination.")
                src.inputStream().use { input ->
                    out.use { output -> input.copyTo(output) }
                }
                Unit
            }
        }

    suspend fun generateThumbnail(
        sourceFile: File,
        category: FileCategory,
        key: String,
    ): Pair<String?, Int> = withContext(Dispatchers.IO) {
        when (category) {
            FileCategory.PDF -> renderPdfThumbnail(sourceFile, key)
            FileCategory.IMAGE -> renderImageThumbnail(sourceFile, key) to 0
            else -> null to 0
        }
    }

    private fun renderPdfThumbnail(file: File, key: String): Pair<String?, Int> {
        return try {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val pages = renderer.pageCount
                    if (pages <= 0) return null to 0
                    renderer.openPage(0).use { page ->
                        val targetWidth = 420
                        val scale = targetWidth.toFloat() / page.width.coerceAtLeast(1)
                        val targetHeight = (page.height * scale).toInt().coerceIn(220, 720)
                        val bitmap = Bitmap.createBitmap(
                            targetWidth,
                            targetHeight,
                            Bitmap.Config.ARGB_8888,
                        )
                        val canvas = Canvas(bitmap)
                        canvas.drawColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                        val thumbName = "$key.png"
                        val thumbFile = File(thumbDir, thumbName)
                        FileOutputStream(thumbFile).use { out ->
                            bitmap.compress(Bitmap.CompressFormat.PNG, 90, out)
                        }
                        bitmap.recycle()
                        thumbName to pages
                    }
                }
            }
        } catch (_: Exception) {
            null to 0
        }
    }

    private fun renderImageThumbnail(file: File, key: String): String? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
            if (maxDim <= 0) return null
            var sample = 1
            while (maxDim / sample > 480) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null
            val thumbName = "$key.jpg"
            val thumbFile = File(thumbDir, thumbName)
            FileOutputStream(thumbFile).use { out ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 82, out)
            }
            bmp.recycle()
            thumbName
        } catch (_: Exception) {
            null
        }
    }

    suspend fun deletePhysicalFile(storedFileName: String, thumbnailFileName: String?) =
        withContext(Dispatchers.IO) {
            runCatching { getFile(storedFileName).delete() }
            if (!thumbnailFileName.isNullOrBlank()) {
                runCatching { File(thumbDir, thumbnailFileName).delete() }
            }
        }

    fun getDeviceFreeBytes(): Long = runCatching {
        val stat = StatFs(appContext.filesDir.absolutePath)
        stat.availableBytes
    }.getOrDefault(0L)

    fun shareFile(hostContext: Context, entity: VaultFileEntity): Boolean {
        return try {
            val file = getFile(entity.storedFileName)
            if (!file.exists()) return false
            val uri = contentUriFor(file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = entity.mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TITLE, entity.displayName)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Share ${entity.displayName}")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            hostContext.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun shareMultipleFiles(hostContext: Context, entities: List<VaultFileEntity>): Boolean {
        if (entities.isEmpty()) return false
        if (entities.size == 1) return shareFile(hostContext, entities.first())
        return try {
            val uris = ArrayList<Uri>()
            entities.forEach { entity ->
                val f = getFile(entity.storedFileName)
                if (f.exists()) uris.add(contentUriFor(f))
            }
            if (uris.isEmpty()) return false
            val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "*/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Share ${uris.size} files")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            hostContext.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openExternally(hostContext: Context, entity: VaultFileEntity): Boolean {
        return try {
            val file = getFile(entity.storedFileName)
            if (!file.exists()) return false
            val uri = contentUriFor(file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, entity.mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Open ${entity.displayName} with…")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            hostContext.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun contentUriFor(file: File): Uri =
        FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", file)

    private fun resolveDisplayName(uri: Uri): String {
        runCatching {
            appContext.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/').orEmpty()
    }

    private fun sha256Short(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { "%02x".format(it) }
            .take(12)
}
