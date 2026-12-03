package com.novafilemanager.model

import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Represents a file or folder in the file manager.
 */
data class FileItem(
    val name: String,
    val path: String,
    val size: Long = 0,
    val isDirectory: Boolean = false,
    val isHidden: Boolean = false,
    val lastModified: Long = 0,
    val mimeType: String = "application/octet-stream",
    val fileType: FileType = FileType.OTHER,
    var isSelected: Boolean = false,
    var isExpanded: Boolean = false
) {
    val displaySize: String get() = FileSizeFormatter.format(size)
    val displayDate: String get() {
        val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
        return sdf.format(Date(lastModified))
    }
    val extension: String get() {
        if (isDirectory) return ""
        val lastDot = name.lastIndexOf('.')
        return if (lastDot > 0 && lastDot < name.length - 1) name.substring(lastDot + 1).lowercase() else ""
    }

    val file: File get() = File(path)

    fun copy(newName: String = name, newPath: String = path): FileItem =
        copy(name = newName, path = newPath)

    companion object {
        fun fromFile(file: File): FileItem {
            val mime = mimeTypeOf(file)
            return FileItem(
                name = file.name,
                path = file.absolutePath,
                size = if (file.isDirectory) 0 else file.length(),
                isDirectory = file.isDirectory,
                isHidden = file.isHidden,
                lastModified = file.lastModified(),
                mimeType = mime.first,
                fileType = mime.second
            )
        }

        private fun mimeTypeOf(file: File): Pair<String, FileType> {
            if (file.isDirectory) return "inode/directory" to FileType.FOLDER
            val name = file.name.lowercase()
            val ext = when {
                name.contains(".") -> name.substringAfterLast(".")
                else -> ""
            }
            val mime = when (ext) {
                // Images
                "jpg", "jpeg", "png", "gif", "webp", "bmp", "svg", "ico", "heic" -> "image/*" to FileType.IMAGE
                // Video
                "mp4", "mkv", "avi", "mov", "wmv", "flv", "webm", "3gp" -> "video/*" to FileType.VIDEO
                // Audio
                "mp3", "wav", "ogg", "aac", "flac", "m4a", "wma" -> "audio/*" to FileType.AUDIO
                // Documents
                "pdf" -> "application/pdf" to FileType.DOCUMENT
                "doc", "docx" -> "application/msword" to FileType.DOCUMENT
                "xls", "xlsx" -> "application/vnd.ms-excel" to FileType.DOCUMENT
                "ppt", "pptx" -> "application/vnd.ms-powerpoint" to FileType.DOCUMENT
                "txt" -> "text/plain" to FileType.DOCUMENT
                "rtf" -> "application/rtf" to FileType.DOCUMENT
                "csv" -> "text/csv" to FileType.DOCUMENT
                "html", "htm" -> "text/html" to FileType.DOCUMENT
                "md" -> "text/markdown" to FileType.DOCUMENT
                "json" -> "application/json" to FileType.DOCUMENT
                "xml" -> "application/xml" to FileType.DOCUMENT
                // APK
                "apk" -> "application/vnd.android.package-archive" to FileType.APK
                // Archives
                "zip" -> "application/zip" to FileType.ARCHIVE
                "rar" -> "application/x-rar-compressed" to FileType.ARCHIVE
                "7z" -> "application/x-7z-compressed" to FileType.ARCHIVE
                "tar", "gz", "bz2" -> "application/x-tar" to FileType.ARCHIVE
                // Default
                else -> "application/octet-stream" to FileType.OTHER
            }
            return mime
        }
    }
}

/** Categorization of file types for icons and filtering. */
enum class FileType {
    FOLDER, IMAGE, VIDEO, AUDIO, DOCUMENT, APK, ARCHIVE, OTHER
}

/** Helper to format byte sizes into human readable strings. */
object FileSizeFormatter {
    private const val KB = 1024L
    private const val MB = KB * 1024
    private const val GB = MB * 1024
    private const val TB = GB * 1024

    fun format(bytes: Long): String {
        return when {
            bytes < KB -> "$bytes B"
            bytes < MB -> "%.2f KB".format(bytes / KB.toDouble())
            bytes < GB -> "%.2f MB".format(bytes / MB.toDouble())
            bytes < TB -> "%.2f GB".format(bytes / GB.toDouble())
            else -> "%.2f TB".format(bytes / TB.toDouble())
        }
    }

    fun formatExact(bytes: Long): String {
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var unitIndex = 0
        while (value >= 1024 && unitIndex < units.size - 1) {
            value /= 1024
            unitIndex++
        }
        return "%.2f %s".format(value, units[unitIndex])
    }
}
