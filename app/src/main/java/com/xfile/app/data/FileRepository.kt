package com.xfile.app.data

import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * The XFile file engine: browsing, MediaStore collections, copy/move,
 * ZIP compress/extract, trash, search, hashing and storage analysis.
 * Everything is plain java.io + platform APIs — no native code needed.
 */
class FileRepository(private val context: Context) {

    // ---------------------------------------------------------------- volumes

    fun primaryRoot(): File = Environment.getExternalStorageDirectory()

    fun volumes(): List<StorageVolumeInfo> {
        val roots = linkedMapOf<String, String>() // path -> display name
        val primary = primaryRoot()
        roots[primary.absolutePath] = "Internal storage"

        // Volumes known to the system (SD card, USB OTG…)
        try {
            val sm = context.getSystemService(Context.STORAGE_SERVICE) as? android.os.storage.StorageManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && sm != null) {
                for (vol in sm.storageVolumes) {
                    val dir = vol.directory ?: continue
                    val name = try {
                        vol.getDescription(context).ifBlank { if (vol.isPrimary) "Internal storage" else "SD card" }
                    } catch (e: Exception) {
                        if (vol.isPrimary) "Internal storage" else "SD card"
                    }
                    roots[dir.absolutePath] = name
                }
            }
        } catch (e: Exception) {
            // fall through to external-files based detection
        }

        // App-specific external dirs reveal secondary volumes on older APIs
        context.getExternalFilesDirs(null).forEach { dir ->
            if (dir == null) return@forEach
            var f: File? = dir
            var hops = 0
            while (f != null && f.name != "Android" && hops < 8) {
                f = f.parentFile
                hops++
            }
            val root = f?.parentFile
            if (root != null && root.exists()) {
                roots.putIfAbsent(root.absolutePath, if (root.absolutePath == primary.absolutePath) "Internal storage" else "SD card")
            }
        }

        return roots.keys
            .mapNotNull { path ->
                val file = File(path)
                if (!file.exists()) return@mapNotNull null
                val stat = try {
                    StatFs(path)
                } catch (e: Exception) {
                    return@mapNotNull null
                }
                StorageVolumeInfo(
                    name = roots[path] ?: "Storage",
                    path = path,
                    totalBytes = stat.totalBytes,
                    freeBytes = stat.availableBytes,
                    isPrimary = path == primary.absolutePath,
                )
            }
            .sortedByDescending { it.isPrimary }
    }

    fun volumeForPath(path: String): StorageVolumeInfo? =
        volumes().filter { path == it.path || path.startsWith(it.path + File.separator) }
            .maxByOrNull { it.path.length }

    // ---------------------------------------------------------------- listing

    fun listDirectory(dir: File, showHidden: Boolean, sort: SortMode): List<FileItem> {
        val children = try {
            dir.listFiles()?.toList() ?: return emptyList()
        } catch (e: Exception) {
            return emptyList()
        }
        val filtered = children.filter { showHidden || !it.name.startsWith(".") }
        val items = filtered.map { it.toFileItem() }
        return sortItems(items, sort)
    }

    fun sortItems(items: List<FileItem>, sort: SortMode): List<FileItem> {
        val byName: Comparator<FileItem> = compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
        val comparator: Comparator<FileItem> = when (sort) {
            SortMode.NAME_ASC -> byName
            SortMode.NAME_DESC -> byName.reversed()
            SortMode.DATE_DESC -> compareByDescending<FileItem> { it.modified }
            SortMode.DATE_ASC -> compareBy<FileItem> { it.modified }
            SortMode.SIZE_DESC -> compareByDescending<FileItem> { it.size }
            SortMode.SIZE_ASC -> compareBy<FileItem> { it.size }
            SortMode.TYPE -> compareBy<FileItem> { it.extension }.then(byName)
        }
        // Folders always first (except pure size/date sorts keep grouping too — feels right)
        return items.sortedWith(compareByDescending<FileItem> { it.isDirectory }.then(comparator))
    }

    // ------------------------------------------------------------- MediaStore

    private fun queryFiles(
        selection: String? = null,
        args: Array<String>? = null,
        limit: Int = 600,
        order: String = "${MediaStore.MediaColumns.DATE_MODIFIED} DESC",
    ): List<FileItem> {
        val projection = arrayOf(
            MediaStore.MediaColumns.DATA,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.MIME_TYPE,
        )
        val uri = MediaStore.Files.getContentUri("external")
        val results = mutableListOf<FileItem>()
        var cursor: Cursor? = null
        try {
            cursor = context.contentResolver.query(uri, projection, selection, args, order)
            cursor?.use { c ->
                val dataIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATA)
                val nameIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                val sizeIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                val dateIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED)
                val mimeIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
                while (c.moveToNext() && results.size < limit) {
                    val path = c.getString(dataIdx) ?: continue
                    if (path.contains("/.XFileTrash/")) continue
                    val f = File(path)
                    if (!f.exists() || f.isDirectory) continue
                    results += FileItem(
                        name = c.getString(nameIdx) ?: f.name,
                        path = path,
                        isDirectory = false,
                        size = c.getLong(sizeIdx),
                        modified = c.getLong(dateIdx) * 1000L,
                        mimeType = c.getString(mimeIdx),
                        extension = FileFormatters.extensionOf(f.name),
                    )
                }
            }
        } catch (e: Exception) {
            return emptyList()
        } finally {
            cursor?.close()
        }
        return results
    }

    suspend fun categoryItems(category: FileCategory): List<FileItem> = withContext(Dispatchers.IO) {
        val fromStore: List<FileItem> = when (category) {
            FileCategory.IMAGES -> queryFiles("${MediaStore.MediaColumns.MIME_TYPE} LIKE 'image/%'")
            FileCategory.VIDEOS -> queryFiles("${MediaStore.MediaColumns.MIME_TYPE} LIKE 'video/%'")
            FileCategory.AUDIO -> queryFiles("${MediaStore.MediaColumns.MIME_TYPE} LIKE 'audio/%'")
            FileCategory.DOCUMENTS -> queryFiles(
                "${MediaStore.MediaColumns.MIME_TYPE} IN (?,?,?,?,?,?,?,?,?,?)",
                arrayOf(
                    "application/pdf", "application/msword",
                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                    "application/vnd.ms-excel",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    "application/vnd.ms-powerpoint",
                    "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                    "text/plain", "application/epub+zip", "application/vnd.oasis.opendocument.text",
                ),
            )
            FileCategory.DOWNLOADS -> queryFiles(
                "${MediaStore.MediaColumns.DATA} LIKE ?",
                arrayOf("%/Download/%"),
            )
            FileCategory.APPS -> queryFiles("${MediaStore.MediaColumns.DATA} LIKE '%.apk'")
            FileCategory.ARCHIVES -> {
                val exts = listOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz", "tgz")
                exts.flatMap { queryFiles("${MediaStore.MediaColumns.DATA} LIKE ?", arrayOf("%.$it"), limit = 200) }
                    .distinctBy { it.path }
                    .sortedByDescending { it.modified }
            }
        }
        if (fromStore.isNotEmpty()) return@withContext fromStore
        scanFallback(category)
    }

    private fun scanFallback(category: FileCategory): List<FileItem> {
        val root = primaryRoot()
        val dirs: List<File> = when (category) {
            FileCategory.IMAGES -> listOf("DCIM", "Pictures", "Download")
            FileCategory.VIDEOS -> listOf("DCIM", "Movies", "Pictures", "Download")
            FileCategory.AUDIO -> listOf("Music", "Download", "Sounds", "Recordings")
            FileCategory.DOCUMENTS -> listOf("Documents", "Download")
            FileCategory.DOWNLOADS -> listOf("Download")
            FileCategory.APPS -> listOf("Download", "")
            FileCategory.ARCHIVES -> listOf("Download", "Documents")
        }.map { File(root, it) }.filter { it.exists() }

        val out = mutableListOf<FileItem>()
        var visited = 0
        fun walk(dir: File, depth: Int) {
            if (depth > 6 || visited > 20000) return
            val kids = dir.listFiles() ?: return
            for (k in kids) {
                visited++
                if (k.isDirectory) {
                    if (!k.name.startsWith(".") && k.name != "Android") walk(k, depth + 1)
                } else {
                    val item = k.toFileItem()
                    val wanted = when (category) {
                        FileCategory.IMAGES -> item.kind == FileKind.IMAGE
                        FileCategory.VIDEOS -> item.kind == FileKind.VIDEO
                        FileCategory.AUDIO -> item.kind == FileKind.AUDIO
                        FileCategory.DOCUMENTS -> item.kind in setOf(FileKind.PDF, FileKind.DOCUMENT, FileKind.SPREADSHEET, FileKind.PRESENTATION, FileKind.TEXT)
                        FileCategory.DOWNLOADS -> true
                        FileCategory.APPS -> item.kind == FileKind.APK
                        FileCategory.ARCHIVES -> item.kind == FileKind.ARCHIVE
                    }
                    if (wanted) out += item
                }
            }
        }
        dirs.forEach { walk(it, 0) }
        return out.distinctBy { it.path }.sortedByDescending { it.modified }.take(600)
    }

    suspend fun recentItems(limit: Int = 60): List<FileItem> = withContext(Dispatchers.IO) {
        val items = queryFiles(null, null, limit = limit * 2)
            .filter { it.size > 0 && !it.isHidden }
        if (items.isNotEmpty()) return@withContext items.take(limit)
        // Fallback: newest files across the usual user folders
        val root = primaryRoot()
        val collected = mutableListOf<FileItem>()
        listOf("Download", "DCIM", "Pictures", "Movies", "Music", "Documents").forEach { rel ->
            val dir = File(root, rel)
            if (!dir.exists()) return@forEach
            dir.walkTopDown().maxDepth(4)
                .filter { it.isFile && !it.name.startsWith(".") }
                .forEach { collected += it.toFileItem() }
        }
        collected.sortedByDescending { it.modified }.take(limit)
    }

    // ------------------------------------------------------------ operations

    /** Returns a non-colliding destination for [name] inside [dir]. */
    fun uniqueDestination(dir: File, name: String): File {
        var candidate = File(dir, name)
        if (!candidate.exists()) return candidate
        val ext = FileFormatters.extensionOf(name)
        val base = if (ext.isEmpty()) name else name.dropLast(ext.length + 1)
        var i = 1
        while (candidate.exists()) {
            val newName = if (ext.isEmpty()) "$base ($i)" else "$base ($i).$ext"
            candidate = File(dir, newName)
            i++
        }
        return candidate
    }

    suspend fun copyOrMove(
        sources: List<File>,
        destDir: File,
        cut: Boolean,
        onProgress: (OperationProgress) -> Unit,
    ): Int = withContext(Dispatchers.IO) {
        destDir.mkdirs()
        var done = 0
        sources.forEachIndexed { index, src ->
            ensureActive()
            if (!src.exists()) {
                done++
                return@forEachIndexed
            }
            // Avoid pasting a folder into itself
            val destPath = File(destDir, src.name).absolutePath
            if (src.isDirectory && (destPath == src.absolutePath || destPath.startsWith(src.absolutePath + File.separator))) {
                done++
                return@forEachIndexed
            }
            val dest = uniqueDestination(destDir, src.name)
            val ok = copyRecursive(src, dest)
            if (ok && cut) src.deleteRecursivelySafe()
            done++
            onProgress(OperationProgress(if (cut) "Moving…" else "Copying…", index + 1, sources.size, src.name))
        }
        done
    }

    private fun copyRecursive(src: File, dest: File): Boolean {
        return try {
            if (src.isDirectory) {
                dest.mkdirs()
                var ok = true
                src.listFiles()?.forEach { child ->
                    if (!copyRecursive(child, File(dest, child.name))) ok = false
                }
                ok
            } else {
                dest.parentFile?.mkdirs()
                FileInputStream(src).use { input ->
                    BufferedInputStream(input).use { bin ->
                        FileOutputStream(dest).use { out ->
                            BufferedOutputStream(out).use { bout ->
                                bin.copyTo(bout, 64 * 1024)
                            }
                        }
                    }
                }
                true
            }
        } catch (e: Exception) {
            false
        }
    }

    fun File.deleteRecursivelySafe(): Boolean {
        return try {
            if (isDirectory) {
                listFiles()?.forEach { it.deleteRecursivelySafe() }
            }
            delete()
        } catch (e: Exception) {
            false
        }
    }

    suspend fun rename(target: File, newName: String): Boolean = withContext(Dispatchers.IO) {
        if (newName.isBlank() || newName.contains("/") || newName.contains("\\")) return@withContext false
        val dest = File(target.parentFile, newName)
        if (dest.exists()) return@withContext false
        try {
            if (target.renameTo(dest)) {
                true
            } else {
                copyRecursive(target, dest) && target.deleteRecursivelySafe()
            }
        } catch (e: Exception) {
            false
        }
    }

    suspend fun createFolder(parent: File, name: String): File? = withContext(Dispatchers.IO) {
        val dir = uniqueDestination(parent, name)
        if (dir.mkdirs()) dir else null
    }

    suspend fun createFile(parent: File, name: String): File? = withContext(Dispatchers.IO) {
        val file = uniqueDestination(parent, name)
        try {
            file.parentFile?.mkdirs()
            if (file.createNewFile()) file else null
        } catch (e: Exception) {
            null
        }
    }

    // ------------------------------------------------------------------- ZIP

    suspend fun zipFiles(
        sources: List<File>,
        destDir: File,
        zipName: String,
        onProgress: (OperationProgress) -> Unit,
    ): File? = withContext(Dispatchers.IO) {
        try {
            destDir.mkdirs()
            val outFile = uniqueDestination(destDir, zipName)
            ZipOutputStream(BufferedOutputStream(FileOutputStream(outFile))).use { zos ->
                sources.forEachIndexed { index, src ->
                    ensureActive()
                    if (src.exists()) addToZip(src, src.name, zos)
                    onProgress(OperationProgress("Compressing…", index + 1, sources.size, src.name))
                }
            }
            outFile
        } catch (e: Exception) {
            null
        }
    }

    private fun addToZip(src: File, entryPath: String, zos: ZipOutputStream) {
        if (src.isDirectory) {
            val children = src.listFiles() ?: return
            if (children.isEmpty()) {
                zos.putNextEntry(ZipEntry("$entryPath/"))
                zos.closeEntry()
            }
            children.forEach { addToZip(it, "$entryPath/${it.name}", zos) }
        } else {
            zos.putNextEntry(ZipEntry(entryPath))
            FileInputStream(src).use { it.copyTo(zos, 64 * 1024) }
            zos.closeEntry()
        }
    }

    suspend fun extractZip(
        zipFile: File,
        destDir: File,
        onProgress: (OperationProgress) -> Unit,
    ): Int = withContext(Dispatchers.IO) {
        var count = 0
        try {
            destDir.mkdirs()
            ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    ensureActive()
                    // Zip-slip guard
                    val dest = File(destDir, entry.name)
                    val destCanonical = dest.canonicalPath
                    if (destCanonical.startsWith(destDir.canonicalPath + File.separator) ||
                        destCanonical == destDir.canonicalPath
                    ) {
                        if (entry.isDirectory) {
                            dest.mkdirs()
                        } else {
                            dest.parentFile?.mkdirs()
                            val target = if (dest.exists()) uniqueDestination(destDir, entry.name) else dest
                            FileOutputStream(target).use { out ->
                                zis.copyTo(BufferedOutputStream(out), 64 * 1024)
                            }
                            count++
                            onProgress(OperationProgress("Extracting…", count, count, entry.name))
                        }
                    }
                    entry = zis.nextEntry
                }
            }
        } catch (e: Exception) {
            // partial extraction is reported via count
        }
        count
    }

    // ----------------------------------------------------------------- trash

    private fun trashDirFor(path: String): File {
        val volume = volumeForPath(path)
        val root = volume?.path ?: primaryRoot().absolutePath
        return File(root, ".XFileTrash").apply { mkdirs() }
    }

    private fun trashMetaFile(trashed: File) = File(trashed.parentFile, trashed.name + ".xfilemeta")

    suspend fun moveToTrash(sources: List<File>): List<TrashItem> = withContext(Dispatchers.IO) {
        val trashed = mutableListOf<TrashItem>()
        for (src in sources) {
            if (!src.exists()) continue
            if (src.absolutePath.contains("/.XFileTrash/")) {
                src.deleteRecursivelySafe()
                continue
            }
            // Capture metadata before the move (the source path disappears after)
            val originalPath = src.absolutePath
            val name = src.name
            val isDir = src.isDirectory
            val size = if (isDir) computeSize(src) else src.length()
            val ext = FileFormatters.extensionOf(name)
            try {
                val trashDir = trashDirFor(src.absolutePath)
                val dest = uniqueDestination(trashDir, name)
                val ok = if (src.renameTo(dest)) true else copyRecursive(src, dest) && src.deleteRecursivelySafe()
                if (ok) {
                    val now = System.currentTimeMillis()
                    val meta = trashMetaFile(dest)
                    meta.writeText(
                        listOf(
                            originalPath,
                            now.toString(),
                            isDir.toString(),
                            size.toString(),
                            ext,
                        ).joinToString("\n")
                    )
                    trashed += TrashItem(
                        name = dest.name,
                        originalPath = originalPath,
                        trashPath = dest.absolutePath,
                        deletedAt = now,
                        size = size,
                        isDirectory = isDir,
                        extension = ext,
                    )
                }
            } catch (e: Exception) {
                // skip this item
            }
        }
        trashed
    }

    suspend fun listTrash(): List<TrashItem> = withContext(Dispatchers.IO) {
        val items = mutableListOf<TrashItem>()
        for (vol in volumes()) {
            val trashDir = File(vol.path, ".XFileTrash")
            val kids = trashDir.listFiles() ?: continue
            for (kid in kids) {
                if (kid.name.endsWith(".xfilemeta")) continue
                val metaFile = trashMetaFile(kid)
                val lines = try {
                    if (metaFile.exists()) metaFile.readLines() else emptyList()
                } catch (e: Exception) {
                    emptyList()
                }
                items += TrashItem(
                    name = kid.name,
                    originalPath = lines.getOrNull(0) ?: kid.absolutePath,
                    trashPath = kid.absolutePath,
                    deletedAt = lines.getOrNull(1)?.toLongOrNull() ?: kid.lastModified(),
                    size = if (kid.isDirectory) computeSize(kid) else kid.length(),
                    isDirectory = kid.isDirectory,
                    extension = lines.getOrNull(4) ?: FileFormatters.extensionOf(kid.name),
                )
            }
        }
        items.sortedByDescending { it.deletedAt }
    }

    suspend fun restoreFromTrash(items: List<TrashItem>): Int = withContext(Dispatchers.IO) {
        var restored = 0
        for (item in items) {
            val src = File(item.trashPath)
            if (!src.exists()) continue
            val dest = uniqueDestination(File(item.originalPath).parentFile ?: primaryRoot(), File(item.originalPath).name)
            dest.parentFile?.mkdirs()
            val ok = if (src.renameTo(dest)) true else copyRecursive(src, dest) && src.deleteRecursivelySafe()
            if (ok) {
                trashMetaFile(src).delete()
                restored++
            }
        }
        restored
    }

    suspend fun deletePermanently(items: List<TrashItem>): Int = withContext(Dispatchers.IO) {
        var deleted = 0
        for (item in items) {
            val f = File(item.trashPath)
            if (f.exists() && f.deleteRecursivelySafe()) {
                trashMetaFile(f).delete()
                deleted++
            }
        }
        deleted
    }

    suspend fun emptyTrash(): Int = withContext(Dispatchers.IO) {
        var count = 0
        for (vol in volumes()) {
            val trashDir = File(vol.path, ".XFileTrash")
            trashDir.listFiles()?.forEach { kid ->
                if (!kid.name.endsWith(".xfilemeta")) count++
                kid.deleteRecursivelySafe()
            }
        }
        count
    }

    suspend fun trashSize(): Long = withContext(Dispatchers.IO) {
        listTrash().sumOf { it.size }
    }

    // --------------------------------------------------------------- analysis

    fun computeSize(file: File): Long {
        if (!file.exists()) return 0
        if (!file.isDirectory) return file.length()
        var total = 0L
        val stack = mutableListOf(file)
        var visited = 0
        while (stack.isNotEmpty() && visited < 100_000) {
            val current = stack.removeAt(stack.lastIndex)
            visited++
            val kids = current.listFiles() ?: continue
            for (k in kids) {
                if (k.isDirectory) stack.add(k) else total += k.length()
            }
        }
        return total
    }

    suspend fun properties(file: File): FileProperties = withContext(Dispatchers.IO) {
        val isDir = file.isDirectory
        val size = if (isDir) computeSize(file) else file.length()
        var created = file.lastModified()
        try {
            val attrs = java.nio.file.Files.readAttributes(
                file.toPath(),
                java.nio.file.attribute.BasicFileAttributes::class.java,
            )
            created = attrs.creationTime().toMillis()
        } catch (e: Exception) {
            // lastModified fallback
        }
        FileProperties(
            name = file.name,
            path = file.absolutePath,
            size = size,
            isDirectory = isDir,
            extension = FileFormatters.extensionOf(file.name),
            modified = file.lastModified(),
            created = created,
            mimeType = if (isDir) "Folder" else FileFormatters.mimeFor(file),
            childCount = file.listFiles()?.size ?: 0,
            readable = file.canRead(),
            writable = file.canWrite(),
            hidden = file.name.startsWith("."),
        )
    }

    suspend fun hash(file: File, algorithm: String = "SHA-256"): String? = withContext(Dispatchers.IO) {
        try {
            val digest = MessageDigest.getInstance(algorithm)
            FileInputStream(file).use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    digest.update(buffer, 0, read)
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        } catch (e: Exception) {
            null
        }
    }

    /** Largest files on the primary volume — powers the storage analyser. */
    suspend fun largestFiles(limit: Int = 60): List<FileItem> = withContext(Dispatchers.IO) {
        val root = primaryRoot()
        val largest = java.util.PriorityQueue<FileItem>(16, compareBy<FileItem> { it.size })
        var visited = 0
        val stack = mutableListOf(root)
        while (stack.isNotEmpty() && visited < 80_000) {
            val dir = stack.removeAt(stack.lastIndex)
            val kids = dir.listFiles() ?: continue
            for (k in kids) {
                visited++
                if (k.isDirectory) {
                    if (!k.name.startsWith(".") && k.name != ".XFileTrash") stack.add(k)
                } else if (k.length() > 0) {
                    val item = k.toFileItem()
                    if (largest.size < limit) {
                        largest.offer(item)
                    } else if (largest.isNotEmpty() && item.size > largest.peek().size) {
                        largest.poll()
                        largest.offer(item)
                    }
                }
            }
        }
        largest.toList().sortedByDescending { it.size }
    }

    /** Size per category for the storage breakdown bars. */
    suspend fun categorySizes(): Map<FileCategory, Long> = withContext(Dispatchers.IO) {
        val map = mutableMapOf<FileCategory, Long>()
        FileCategory.entries.forEach { cat ->
            map[cat] = categoryItems(cat).sumOf { it.size }
        }
        map
    }

    // ----------------------------------------------------------------- search

    suspend fun search(query: String, showHidden: Boolean, limit: Int = 400): List<FileItem> =
        withContext(Dispatchers.IO) {
            if (query.isBlank()) return@withContext emptyList()
            val q = query.lowercase(Locale.US)
            val results = mutableListOf<FileItem>()
            var visited = 0
            for (vol in volumes()) {
                if (results.size >= limit || visited > 60_000) break
                val stack = mutableListOf(File(vol.path))
                while (stack.isNotEmpty() && results.size < limit && visited < 60_000) {
                    val dir = stack.removeAt(stack.lastIndex)
                    val kids = dir.listFiles() ?: continue
                    for (k in kids) {
                        visited++
                        if (k.name == ".XFileTrash") continue
                        if (!showHidden && k.name.startsWith(".") && k.isDirectory) continue
                        if (k.isDirectory) {
                            stack.add(k)
                        }
                        if (k.name.lowercase(Locale.US).contains(q)) {
                            results += k.toFileItem()
                            if (results.size >= limit) break
                        }
                    }
                }
            }
            results.sortedWith(compareByDescending<FileItem> { it.isDirectory }.thenBy { it.name.lowercase(Locale.US) })
        }

    // ------------------------------------------------------------------ share

    fun shareFiles(files: List<File>) {
        val uris = files.filter { it.exists() }.map { FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", it) }
        if (uris.isEmpty()) return
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = FileFormatters.mimeFor(files.first())
                putExtra(Intent.EXTRA_STREAM, uris.first())
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "*/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
            }
        }
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(intent, "Share via").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun openExternal(file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val mime = if (file.extension.equals("apk", true)) "application/vnd.android.package-archive" else FileFormatters.mimeFor(file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            val fallback = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "*/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(fallback)
            } catch (e2: Exception) {
                // No handler — caller shows a message
                throw e2
            }
        }
    }

    fun openAppAllFilesSettings() {
        try {
            val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun displayNameForUri(uri: Uri): String {
        var name = uri.lastPathSegment ?: "Folder"
        try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) name = c.getString(0) ?: name
            }
        } catch (e: Exception) {
            // keep fallback
        }
        return name
    }

    // ------------------------------------------------------------- private vault

    fun vaultDir(): File = File(primaryRoot(), ".XFileVault")

    fun isVaultPath(path: String): Boolean =
        path.startsWith(vaultDir().absolutePath + File.separator) || path == vaultDir().absolutePath

    fun ensureVault(): File {
        val dir = vaultDir()
        dir.mkdirs()
        // Keep vault contents out of gallery/media apps
        val nomedia = File(dir, ".nomedia")
        if (!nomedia.exists()) {
            try {
                nomedia.createNewFile()
            } catch (e: Exception) {
                // best effort
            }
        }
        return dir
    }

    suspend fun vaultItems(): List<FileItem> = withContext(Dispatchers.IO) {
        val dir = vaultDir()
        if (!dir.exists()) return@withContext emptyList()
        val items = dir.listFiles()?.filter { it.name != ".nomedia" }?.map { it.toFileItem() } ?: emptyList()
        items.sortedBy { it.name.lowercase(Locale.US) }
    }

    suspend fun moveToVault(sources: List<File>): Int = withContext(Dispatchers.IO) {
        val vault = ensureVault()
        var moved = 0
        for (src in sources) {
            if (!src.exists() || isVaultPath(src.absolutePath)) continue
            val dest = uniqueDestination(vault, src.name)
            val ok = if (src.renameTo(dest)) true else copyRecursive(src, dest) && src.deleteRecursivelySafe()
            if (ok) moved++
        }
        moved
    }

    suspend fun moveOutOfVault(sources: List<File>, destDir: File): Int = withContext(Dispatchers.IO) {
        destDir.mkdirs()
        var moved = 0
        for (src in sources) {
            if (!src.exists()) continue
            val dest = uniqueDestination(destDir, src.name)
            val ok = if (src.renameTo(dest)) true else copyRecursive(src, dest) && src.deleteRecursivelySafe()
            if (ok) moved++
        }
        moved
    }

    suspend fun deleteVaultDir(): Boolean = withContext(Dispatchers.IO) {
        vaultDir().deleteRecursivelySafe()
    }

    // ---------------------------------------------------------- duplicate finder

    suspend fun findDuplicates(
        onProgress: (OperationProgress) -> Unit,
    ): List<DuplicateGroup> = withContext(Dispatchers.IO) {
        val root = primaryRoot()
        val bySize = mutableMapOf<Long, MutableList<File>>()
        var visited = 0
        val stack = mutableListOf(root)
        while (stack.isNotEmpty() && visited < 100_000) {
            val dir = stack.removeAt(stack.lastIndex)
            val kids = dir.listFiles() ?: continue
            for (k in kids) {
                visited++
                if (k.isDirectory) {
                    if (!k.name.startsWith(".") && k.name != ".XFileTrash") stack.add(k)
                } else if (k.length() > 0) {
                    bySize.getOrPut(k.length()) { mutableListOf() }.add(k)
                }
            }
            if (visited % 5000 == 0) {
                onProgress(OperationProgress("Scanning for duplicates…", visited, 100_000))
            }
        }
        val sameSize = bySize.values.filter { it.size > 1 }
        val groups = mutableListOf<DuplicateGroup>()
        sameSize.forEachIndexed { index, files ->
            ensureActive()
            onProgress(OperationProgress("Comparing identical sizes…", index + 1, sameSize.size))
            val byHash = mutableMapOf<String, MutableList<File>>()
            for (f in files) {
                val hash = hash(f, "MD5") ?: continue
                byHash.getOrPut(hash) { mutableListOf() }.add(f)
            }
            byHash.values.filter { it.size > 1 }.forEach { dupes ->
                groups += DuplicateGroup(
                    items = dupes.map { it.toFileItem() }.sortedBy { it.path },
                    size = dupes.first().length(),
                    hash = byHash.entries.firstOrNull { it.value == dupes }?.key ?: "",
                )
            }
        }
        groups.sortedByDescending { it.wastedBytes }
    }

    // --------------------------------------------------------------- apps manager

    suspend fun installedApps(includeSystem: Boolean = false): List<AppInfoItem> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val apps = try {
            pm.getInstalledApplications(0)
        } catch (e: Exception) {
            emptyList()
        }
        apps.filter { app ->
            val isSystem = (app.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0
            includeSystem || !isSystem
        }.map { app ->
            val pkgInfo = try {
                pm.getPackageInfo(app.packageName, 0)
            } catch (e: Exception) {
                null
            }
            AppInfoItem(
                label = pm.getApplicationLabel(app).toString(),
                packageName = app.packageName,
                sourceApkPath = app.sourceDir ?: "",
                versionName = pkgInfo?.versionName ?: "",
                isSystemApp = (app.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0,
                firstInstallTime = pkgInfo?.firstInstallTime ?: 0L,
                lastUpdateTime = pkgInfo?.lastUpdateTime ?: 0L,
            )
        }.sortedBy { it.label.lowercase(Locale.US) }
    }

    fun appIconBitmap(packageName: String, sizePx: Int = 144): android.graphics.Bitmap? {
        return try {
            val drawable = context.packageManager.getApplicationIcon(packageName)
            val bmp = android.graphics.Bitmap.createBitmap(sizePx, sizePx, android.graphics.Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(bmp)
            drawable.setBounds(0, 0, sizePx, sizePx)
            drawable.draw(canvas)
            bmp
        } catch (e: Exception) {
            null
        }
    }

    fun openApp(packageName: String): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName)
        if (intent == null) return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            false
        }
    }

    fun openAppInfo(packageName: String) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:$packageName")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun uninstallApp(packageName: String) {
        val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    suspend fun extractApk(app: AppInfoItem, destDir: File): File? = withContext(Dispatchers.IO) {
        try {
            val src = File(app.sourceApkPath)
            if (!src.exists()) return@withContext null
            destDir.mkdirs()
            val safeLabel = app.label.replace(Regex("[^A-Za-z0-9 _-]"), "").trim().ifBlank { app.packageName }
            val dest = uniqueDestination(destDir, "$safeLabel.apk")
            if (copyRecursive(src, dest)) dest else null
        } catch (e: Exception) {
            null
        }
    }

    // ---------------------------------------------------------------- zip browser

    suspend fun listZipEntries(zipFile: File): List<ZipEntryInfo> = withContext(Dispatchers.IO) {
        val out = mutableListOf<ZipEntryInfo>()
        try {
            java.util.zip.ZipFile(zipFile).use { zip ->
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val e = entries.nextElement()
                    out += ZipEntryInfo(
                        name = e.name,
                        size = e.size,
                        isDirectory = e.isDirectory,
                        compressedSize = e.compressedSize,
                    )
                }
            }
        } catch (e: Exception) {
            // unreadable archive -> empty list
        }
        out
    }

    suspend fun extractZipEntries(
        zipFile: File,
        entryNames: Set<String>,
        destDir: File,
        onProgress: (OperationProgress) -> Unit,
    ): Int = withContext(Dispatchers.IO) {
        var count = 0
        try {
            destDir.mkdirs()
            java.util.zip.ZipFile(zipFile).use { zip ->
                val entries = zip.entries()
                val total = entryNames.size.coerceAtLeast(1)
                while (entries.hasMoreElements()) {
                    ensureActive()
                    val entry = entries.nextElement()
                    if (entry.name !in entryNames) continue
                    val dest = File(destDir, entry.name)
                    if (!dest.canonicalPath.startsWith(destDir.canonicalPath + File.separator) &&
                        dest.canonicalPath != destDir.canonicalPath
                    ) {
                        continue
                    }
                    if (entry.isDirectory) {
                        dest.mkdirs()
                    } else {
                        dest.parentFile?.mkdirs()
                        val target = if (dest.exists()) uniqueDestination(destDir, entry.name) else dest
                        zip.getInputStream(entry).use { input ->
                            FileOutputStream(target).use { out ->
                                input.copyTo(BufferedOutputStream(out), 64 * 1024)
                            }
                        }
                        count++
                        onProgress(OperationProgress("Extracting…", count, total, entry.name))
                    }
                }
            }
        } catch (e: Exception) {
            // partial extraction reported via count
        }
        count
    }

    // ------------------------------------------------------------ folder analysis

    /** Largest folders (by cumulative size) on the primary volume. */
    suspend fun largestFolders(limit: Int = 25): List<FileItem> = withContext(Dispatchers.IO) {
        val root = primaryRoot()
        val sizes = mutableMapOf<String, Long>()
        val dirPaths = mutableMapOf<String, File>()
        var visited = 0
        val stack = mutableListOf(root)
        while (stack.isNotEmpty() && visited < 100_000) {
            val dir = stack.removeAt(stack.lastIndex)
            dirPaths[dir.absolutePath] = dir
            val kids = dir.listFiles() ?: continue
            for (k in kids) {
                visited++
                if (k.isDirectory) {
                    if (!k.name.startsWith(".") && k.name != ".XFileTrash") stack.add(k)
                } else {
                    var parent = k.parentFile
                    while (parent != null) {
                        val key = parent.absolutePath
                        sizes[key] = (sizes[key] ?: 0L) + k.length()
                        if (parent.absolutePath == root.absolutePath) break
                        parent = parent.parentFile
                    }
                }
            }
        }
        sizes.entries
            .filter { it.key != root.absolutePath }
            .sortedByDescending { it.value }
            .take(limit)
            .mapNotNull { (path, size) ->
                val f = dirPaths[path] ?: File(path)
                if (f.exists()) {
                    FileItem(
                        name = f.name.ifBlank { path },
                        path = path,
                        isDirectory = true,
                        size = size,
                        modified = f.lastModified(),
                        extension = "",
                    )
                } else {
                    null
                }
            }
    }

    // --------------------------------------------------------------- media metadata

    fun imageExif(file: File): Map<String, String> {
        val out = linkedMapOf<String, String>()
        try {
            val exif = android.media.ExifInterface(file.absolutePath)
            fun add(label: String, tag: String) {
                val v = exif.getAttribute(tag)?.trim()
                if (!v.isNullOrEmpty()) out[label] = v
            }
            add("Camera", android.media.ExifInterface.TAG_MAKE)
            add("Model", android.media.ExifInterface.TAG_MODEL)
            add("Taken", android.media.ExifInterface.TAG_DATETIME_ORIGINAL)
            add("Software", android.media.ExifInterface.TAG_SOFTWARE)
            add("ISO", android.media.ExifInterface.TAG_ISOSPEED_RATINGS)
            add("Focal length", android.media.ExifInterface.TAG_FOCAL_LENGTH)
            add("Aperture", android.media.ExifInterface.TAG_F_NUMBER)
            add("Exposure", android.media.ExifInterface.TAG_EXPOSURE_TIME)
            val w = exif.getAttributeInt(android.media.ExifInterface.TAG_IMAGE_WIDTH, 0)
            val h = exif.getAttributeInt(android.media.ExifInterface.TAG_IMAGE_LENGTH, 0)
            if (w > 0 && h > 0) out["Dimensions"] = "$w × $h"
            val latLong = FloatArray(2)
            if (exif.getLatLong(latLong)) {
                out["GPS"] = String.format(Locale.US, "%.5f, %.5f", latLong[0], latLong[1])
            }
        } catch (e: Exception) {
            // no EXIF available
        }
        return out
    }

    fun audioMetadata(file: File): AudioMeta {
        val retriever = android.media.MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            fun str(key: Int): String? =
                retriever.extractMetadata(key)?.takeIf { it.isNotBlank() }
            val duration = str(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val bitrate = (str(android.media.MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull() ?: 0) / 1000
            AudioMeta(
                title = str(android.media.MediaMetadataRetriever.METADATA_KEY_TITLE),
                artist = str(android.media.MediaMetadataRetriever.METADATA_KEY_ARTIST),
                album = str(android.media.MediaMetadataRetriever.METADATA_KEY_ALBUM),
                durationMs = duration,
                bitrateKbps = bitrate,
            )
        } catch (e: Exception) {
            AudioMeta()
        } finally {
            retriever.release()
        }
    }
}
