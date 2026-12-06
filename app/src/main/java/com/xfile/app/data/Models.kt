package com.xfile.app.data

import java.io.File

/** Classification of a file, drives icon, colour and tap behaviour. */
enum class FileKind {
    FOLDER, IMAGE, VIDEO, AUDIO, PDF, DOCUMENT, SPREADSHEET, PRESENTATION,
    ARCHIVE, APK, TEXT, CODE, FONT, UNKNOWN
}

/** One browsable entry (file or folder). */
data class FileItem(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val size: Long,
    val modified: Long,
    val mimeType: String? = null,
    val extension: String = "",
) {
    val kind: FileKind get() = if (isDirectory) FileKind.FOLDER else FileKinds.fromExtension(extension, mimeType)
    val file: File get() = File(path)
    val isHidden: Boolean get() = name.startsWith(".")
    val isFavoriteMarker: Boolean get() = false
}

/** Smart collections shown on Home / Categories. */
enum class FileCategory(val title: String, val subtitle: String) {
    IMAGES("Images", "Photos & pictures"),
    VIDEOS("Videos", "Movies & clips"),
    AUDIO("Audio", "Music & recordings"),
    DOCUMENTS("Documents", "Docs, sheets & slides"),
    DOWNLOADS("Downloads", "Recently downloaded"),
    APPS("APK Apps", "Installation packages"),
    ARCHIVES("Archives", "ZIP, RAR, 7Z…"),
}

enum class ViewMode { GRID, LIST }

enum class SortMode(val label: String) {
    NAME_ASC("Name A–Z"),
    NAME_DESC("Name Z–A"),
    DATE_DESC("Newest first"),
    DATE_ASC("Oldest first"),
    SIZE_DESC("Largest first"),
    SIZE_ASC("Smallest first"),
    TYPE("Type"),
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
}

enum class ClipboardOp { COPY, CUT }

data class Clipboard(val op: ClipboardOp, val paths: List<String>) {
    val label: String get() = if (op == ClipboardOp.COPY) "Copied" else "Cut"
}

/** A physical storage volume (internal, SD card, USB…). */
data class StorageVolumeInfo(
    val name: String,
    val path: String,
    val totalBytes: Long,
    val freeBytes: Long,
    val isPrimary: Boolean,
) {
    val usedBytes: Long get() = (totalBytes - freeBytes).coerceAtLeast(0)
    val usedFraction: Float get() = if (totalBytes > 0) usedBytes.toFloat() / totalBytes.toFloat() else 0f
}

/** An item sitting in the XFile trash. */
data class TrashItem(
    val name: String,
    val originalPath: String,
    val trashPath: String,
    val deletedAt: Long,
    val size: Long,
    val isDirectory: Boolean,
    val extension: String = "",
) {
    val kind: FileKind get() = if (isDirectory) FileKind.FOLDER else FileKinds.fromExtension(extension, null)
    fun toFileItem() = FileItem(name, trashPath, isDirectory, size, deletedAt, extension = extension)
}

data class FileProperties(
    val name: String,
    val path: String,
    val size: Long,
    val isDirectory: Boolean,
    val extension: String,
    val modified: Long,
    val created: Long,
    val mimeType: String,
    val childCount: Int,
    val readable: Boolean,
    val writable: Boolean,
    val hidden: Boolean,
)

/** A group of byte-identical files found by the Duplicate Finder. */
data class DuplicateGroup(
    val items: List<FileItem>,
    val size: Long,
    val hash: String,
) {
    /** Space recoverable by deleting all but one copy. */
    val wastedBytes: Long get() = size * (items.size - 1).coerceAtLeast(0)
}

/** An installed application (Apps Manager). */
data class AppInfoItem(
    val label: String,
    val packageName: String,
    val sourceApkPath: String,
    val versionName: String,
    val isSystemApp: Boolean,
    val firstInstallTime: Long,
    val lastUpdateTime: Long,
)

/** One entry inside a ZIP archive (ZIP browser). */
data class ZipEntryInfo(
    val name: String,
    val size: Long,
    val isDirectory: Boolean,
    val compressedSize: Long,
)

/** Audio tags read from a media file. */
data class AudioMeta(
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val durationMs: Long = 0,
    val bitrateKbps: Int = 0,
)

/** Snackbar undo payload after moving items to trash. */
data class PendingUndo(
    val items: List<TrashItem>,
    val token: Int,
)

/** Progress of a long running operation (copy, compress, extract…). */
data class OperationProgress(
    val title: String,
    val current: Int,
    val total: Int,
    val currentFile: String = "",
) {
    val fraction: Float get() = if (total <= 0) 0f else current.toFloat() / total.toFloat()
}
