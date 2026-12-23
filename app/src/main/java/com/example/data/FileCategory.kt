package com.example.data

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.ui.theme.ArchiveAmber
import com.example.ui.theme.ArchiveAmberTintDark
import com.example.ui.theme.ArchiveAmberTintLight
import com.example.ui.theme.DocCobalt
import com.example.ui.theme.DocCobaltTintDark
import com.example.ui.theme.DocCobaltTintLight
import com.example.ui.theme.ImageEmerald
import com.example.ui.theme.ImageEmeraldTintDark
import com.example.ui.theme.ImageEmeraldTintLight
import com.example.ui.theme.MediaPlum
import com.example.ui.theme.MediaPlumTintDark
import com.example.ui.theme.MediaPlumTintLight
import com.example.ui.theme.OtherGraphite
import com.example.ui.theme.OtherGraphiteTintDark
import com.example.ui.theme.OtherGraphiteTintLight
import com.example.ui.theme.PdfRed
import com.example.ui.theme.PdfRedTintDark
import com.example.ui.theme.PdfRedTintLight
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.log10
import kotlin.math.pow

enum class FileCategory(val label: String) {
    PDF("PDF"),
    IMAGE("Images"),
    DOCUMENT("Docs"),
    ARCHIVE("Archives"),
    MEDIA("Media"),
    OTHER("Other"),
}

enum class FileFilterChip(val label: String) {
    ALL("All"),
    PDF("PDF"),
    IMAGE("Images"),
    DOCUMENT("Docs"),
    ARCHIVE("Archives"),
    MEDIA("Media"),
    STARRED("Starred"),
}

enum class SortOption(val label: String) {
    NEWEST("Newest first"),
    OLDEST("Oldest first"),
    NAME_ASC("Name (A–Z)"),
    NAME_DESC("Name (Z–A)"),
    SIZE_DESC("Largest first"),
    SIZE_ASC("Smallest first"),
}

enum class ViewMode {
    GRID,
    LIST,
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
}

fun FileCategory.accentColor(): Color = when (this) {
    FileCategory.PDF -> PdfRed
    FileCategory.IMAGE -> ImageEmerald
    FileCategory.DOCUMENT -> DocCobalt
    FileCategory.ARCHIVE -> ArchiveAmber
    FileCategory.MEDIA -> MediaPlum
    FileCategory.OTHER -> OtherGraphite
}

fun FileCategory.containerColor(isDark: Boolean): Color = when (this) {
    FileCategory.PDF -> if (isDark) PdfRedTintDark else PdfRedTintLight
    FileCategory.IMAGE -> if (isDark) ImageEmeraldTintDark else ImageEmeraldTintLight
    FileCategory.DOCUMENT -> if (isDark) DocCobaltTintDark else DocCobaltTintLight
    FileCategory.ARCHIVE -> if (isDark) ArchiveAmberTintDark else ArchiveAmberTintLight
    FileCategory.MEDIA -> if (isDark) MediaPlumTintDark else MediaPlumTintLight
    FileCategory.OTHER -> if (isDark) OtherGraphiteTintDark else OtherGraphiteTintLight
}

fun FileCategory.icon(extension: String = "", mimeType: String = ""): ImageVector = when (this) {
    FileCategory.PDF -> Icons.Outlined.PictureAsPdf
    FileCategory.IMAGE -> Icons.Outlined.Image
    FileCategory.DOCUMENT -> when (extension.lowercase()) {
        "kt", "java", "py", "js", "ts", "html", "css", "json", "xml", "yaml", "yml", "sh" -> Icons.Outlined.Code
        "md", "txt", "rtf" -> Icons.Outlined.Article
        else -> Icons.Outlined.Description
    }
    FileCategory.ARCHIVE -> Icons.Outlined.Archive
    FileCategory.MEDIA -> if (mimeType.startsWith("audio/") || extension.lowercase() in AUDIO_EXTS) {
        Icons.Outlined.AudioFile
    } else {
        Icons.Outlined.VideoFile
    }
    FileCategory.OTHER -> Icons.Outlined.InsertDriveFile
}

val PDF_EXTS = setOf("pdf")
val IMAGE_EXTS = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif", "avif")
val DOC_EXTS = setOf(
    "doc", "docx", "xls", "xlsx", "ppt", "pptx", "odt", "ods", "odp",
    "txt", "md", "csv", "tsv", "json", "xml", "html", "htm", "rtf",
    "log", "yaml", "yml", "ini", "cfg", "kt", "java", "py", "js", "ts", "css", "sh", "sql",
)
val TEXT_PREVIEW_EXTS = setOf(
    "txt", "md", "csv", "tsv", "json", "xml", "html", "htm", "log",
    "yaml", "yml", "ini", "cfg", "kt", "java", "py", "js", "ts", "css", "sh", "sql",
)
val ARCHIVE_EXTS = setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz")
val AUDIO_EXTS = setOf("mp3", "wav", "m4a", "aac", "ogg", "flac", "opus")
val VIDEO_EXTS = setOf("mp4", "mkv", "mov", "avi", "webm", "3gp")

fun categorizeFile(extension: String, mimeType: String): FileCategory {
    val ext = extension.lowercase(Locale.ROOT)
    val mime = mimeType.lowercase(Locale.ROOT)
    return when {
        mime == "application/pdf" || ext in PDF_EXTS -> FileCategory.PDF
        mime.startsWith("image/") || ext in IMAGE_EXTS -> FileCategory.IMAGE
        mime.startsWith("text/") || ext in DOC_EXTS ||
            mime.contains("word") || mime.contains("excel") ||
            mime.contains("spreadsheet") || mime.contains("powerpoint") ||
            mime.contains("presentation") || mime.contains("opendocument") ||
            mime == "application/json" || mime == "application/xml" || mime == "application/rtf" ->
            FileCategory.DOCUMENT
        ext in ARCHIVE_EXTS || mime.contains("zip") || mime.contains("tar") ||
            mime.contains("compressed") || mime.contains("rar") -> FileCategory.ARCHIVE
        mime.startsWith("audio/") || mime.startsWith("video/") ||
            ext in AUDIO_EXTS || ext in VIDEO_EXTS -> FileCategory.MEDIA
        else -> FileCategory.OTHER
    }
}

fun isTextPreviewable(extension: String, mimeType: String): Boolean {
    val ext = extension.lowercase(Locale.ROOT)
    val mime = mimeType.lowercase(Locale.ROOT)
    return ext in TEXT_PREVIEW_EXTS || mime.startsWith("text/") ||
        mime == "application/json" || mime == "application/xml"
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    val digitGroups = (log10(bytes.toDouble()) / log10(1024.0)).toInt().coerceIn(0, units.lastIndex)
    val value = bytes / 1024.0.pow(digitGroups.toDouble())
    val pattern = if (digitGroups == 0) "#,##0" else if (value < 10) "#,##0.0" else "#,##0.#"
    return "${DecimalFormat(pattern).format(value)} ${units[digitGroups]}"
}

fun formatDateShort(timestampMillis: Long): String {
    val now = System.currentTimeMillis()
    val diff = now - timestampMillis
    return when {
        diff < 60_000L -> "Just now"
        diff < 3_600_000L -> "${diff / 60_000L}m ago"
        diff < 86_400_000L -> "${diff / 3_600_000L}h ago"
        diff < 604_800_000L -> "${diff / 86_400_000L}d ago"
        else -> SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(timestampMillis))
    }
}

fun formatDateFull(timestampMillis: Long): String =
    SimpleDateFormat("MMM d, yyyy · h:mm a", Locale.getDefault()).format(Date(timestampMillis))

val FolderIconKeys = listOf("folder", "work", "school", "bookmark", "article", "image")

fun folderIconForKey(key: String): ImageVector = when (key) {
    "work" -> Icons.Outlined.WorkOutline
    "school" -> Icons.Outlined.School
    "bookmark" -> Icons.Outlined.Bookmark
    "article" -> Icons.Outlined.Article
    "image" -> Icons.Outlined.Image
    else -> Icons.Outlined.Folder
}
