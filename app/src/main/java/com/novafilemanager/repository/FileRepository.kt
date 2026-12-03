package com.novafilemanager.repository

import android.content.Context
import android.os.Environment
import com.novafilemanager.model.FileItem
import com.novafilemanager.model.FileType
import com.novafilemanager.model.StorageInfo
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.channels.FileChannel
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

/**
 * Repository responsible for all file system operations.
 * Abstracts java.io.File behind a clean, suspend-friendly API.
 */
class FileRepository(private val context: Context) {

    private val externalStorageDir: File?
        get() = Environment.getExternalStorageDirectory()

    private val downloadsDir: File?
        get() = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)

    private val documentsDir: File?
        get() = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)

    private val picturesDir: File?
        get() = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)

    private val moviesDir: File?
        get() = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)

    private val musicDir: File?
        get() = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)

    // -----------------------------------------------------------------------
    // Listing
    // -----------------------------------------------------------------------

    /**
     * Lists the immediate children of [path], sorted with folders first then by name.
     * Returns an empty list when [path] is null or not a directory.
     */
    suspend fun listChildren(path: String?): List<FileItem> = suspendCoroutine { cont ->
        val dir = if (path.isNullOrBlank()) externalStorageDir else File(path)
        if (dir == null || !dir.exists() || !dir.isDirectory) {
            cont.resume(emptyList())
            return@suspendCoroutine
        }
        val files = dir.listFiles() ?: emptyArray()
        val items = files.map { FileItem.fromFile(it) }
        val sorted = items.sortedWith(
            compareBy({ !it.isDirectory }, { it.name.lowercase() })
        )
        cont.resume(sorted)
    }

    /** Returns the storage info for the given [path]. */
    suspend fun storageInfo(path: String?): StorageInfo = suspendCoroutine { cont ->
        val target = if (path.isNullOrBlank()) externalStorageDir?.absolutePath else path
        if (target.isNullOrBlank()) {
            cont.resume(StorageInfo())
            return@suspendCoroutine
        }
        cont.resume(StorageInfo.fromPath(target))
    }

    /** Returns the list of root storage locations shown on the home screen. */
    suspend fun getRoots(): List<FileItem> = suspendCoroutine { cont ->
        val roots = mutableListOf<FileItem>()
        // Internal storage
        externalStorageDir?.let {
            roots.add(FileItem.fromFile(it).copy(name = "Internal Storage"))
        }
        downloadsDir?.let { roots.add(FileItem.fromFile(it).copy(name = "Downloads")) }
        documentsDir?.let { roots.add(FileItem.fromFile(it).copy(name = "Documents")) }
        picturesDir?.let { roots.add(FileItem.fromFile(it).copy(name = "Images")) }
        moviesDir?.let { roots.add(FileItem.fromFile(it).copy(name = "Videos")) }
        musicDir?.let { roots.add(FileItem.fromFile(it).copy(name = "Audio")) }
        cont.resume(roots)
    }

    // -----------------------------------------------------------------------
    // Creation / deletion
    // -----------------------------------------------------------------------

    suspend fun createFolder(parentPath: String, folderName: String): Boolean = suspendCoroutine { cont ->
        val parent = File(parentPath)
        if (!parent.exists() || !parent.isDirectory) {
            cont.resume(false); return@suspendCoroutine
        }
        val newFolder = File(parent, folderName)
        cont.resume(newFolder.mkdir())
    }

    suspend fun deleteItem(item: FileItem): Boolean = suspendCoroutine { cont ->
        cont.resume(deleteRecursive(item.file))
    }

    private fun deleteRecursive(file: File): Boolean {
        if (!file.exists()) return true
        if (file.isDirectory) {
            file.listFiles()?.forEach { deleteRecursive(it) }
        }
        return file.delete()
    }

    // -----------------------------------------------------------------------
    // Rename / move / copy
    // -----------------------------------------------------------------------

    suspend fun renameItem(item: FileItem, newName: String): Boolean = suspendCoroutine { cont ->
        if (newName.isBlank()) { cont.resume(false); return@suspendCoroutine }
        val parent = item.file.parentFile
        if (parent == null) { cont.resume(false); return@suspendCoroutine }
        val target = File(parent, newName)
        if (target.exists()) { cont.resume(false); return@suspendCoroutine }
        cont.resume(item.file.renameTo(target))
    }

    suspend fun moveItem(item: FileItem, destinationDir: String): Boolean = suspendCoroutine { cont ->
        val dest = File(destinationDir)
        if (!dest.exists() || !dest.isDirectory) { cont.resume(false); return@suspendCoroutine }
        val target = File(dest, item.name)
        if (target.exists()) { cont.resume(false); return@suspendCoroutine }
        cont.resume(item.file.renameTo(target))
    }

    suspend fun copyItem(item: FileItem, destinationDir: String): Boolean = suspendCoroutine { cont ->
        val src = item.file
        val destDir = File(destinationDir)
        if (!destDir.exists() || !destDir.isDirectory) { cont.resume(false); return@suspendCoroutine }
        val target = File(destDir, src.name)
        if (target.exists()) { cont.resume(false); return@suspendCoroutine }
        cont.resume(copyFileOrDir(src, target))
    }

    private fun copyFileOrDir(src: File, dst: File): Boolean {
        return if (src.isDirectory) {
            if (!dst.mkdirs()) false
            else src.listFiles()?.all { copyFileOrDir(it, File(dst, it.name)) } ?: false
        } else {
            FileChannel copyChannel = null
            FileChannel pasteChannel = null
            try {
                copyChannel = FileInputStream(src).channel
                pasteChannel = FileOutputStream(dst).channel
                pasteChannel.transferFrom(copyChannel, 0, copyChannel.size())
                true
            } catch (e: Exception) {
                false
            } finally {
                copyChannel?.close()
                pasteChannel?.close()
            }
        }
    }

    // -----------------------------------------------------------------------
    // File details / open / share helpers
    // -----------------------------------------------------------------------

    suspend fun getItem(path: String): FileItem? = suspendCoroutine { cont ->
        val file = File(path)
        if (!file.exists()) { cont.resume(null); return@suspendCoroutine }
        cont.resume(FileItem.fromFile(file))
    }

    /** Whether the path points to a directory. */
    fun isDirectory(path: String): Boolean = File(path).isDirectory

    /** List of all files (recursively) under [path] matching optional [type] filter. */
    suspend fun findFiles(path: String, type: FileType? = null): List<FileItem> = suspendCoroutine { cont ->
        val root = File(path)
        if (!root.exists() || !root.isDirectory) { cont.resume(emptyList()); return@suspendCoroutine }
        val result = mutableListOf<FileItem>()
        collectFiles(root, result, type)
        cont.resume(result.sortedBy { it.name.lowercase() })
    }

    private fun collectFiles(dir: File, into: MutableList<FileItem>, type: FileType?) {
        dir.listFiles()?.forEach { file ->
            if (file.isDirectory) {
                collectFiles(file, into, type)
            } else {
                val item = FileItem.fromFile(file)
                if (type == null || item.fileType == type) into.add(item)
            }
        }
    }

    companion object {
        const val ROOT_INTERNAL = "internal"
        const val ROOT_DOWNLOADS = "downloads"
        const val ROOT_DOCUMENTS = "documents"
        const val ROOT_IMAGES = "images"
        const val ROOT_VIDEOS = "videos"
        const val ROOT_AUDIO = "audio"
    }
}
