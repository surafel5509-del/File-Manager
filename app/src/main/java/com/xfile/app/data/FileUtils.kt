package com.xfile.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

object FileKinds {
    private val image = setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif", "svg", "ico", "avif")
    private val video = setOf("mp4", "mkv", "avi", "mov", "webm", "3gp", "flv", "wmv", "m4v", "ts")
    private val audio = setOf("mp3", "wav", "ogg", "oga", "flac", "aac", "m4a", "opus", "amr", "wma", "aiff")
    private val doc = setOf("doc", "docx", "odt", "rtf", "epub", "mobi")
    private val sheet = setOf("xls", "xlsx", "ods", "csv")
    private val slides = setOf("ppt", "pptx", "odp")
    private val archive = setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz", "jar", "war", "tgz")
    private val text = setOf("txt", "log", "md", "json", "xml", "ini", "cfg", "yaml", "yml", "html", "htm", "css", "readme")
    private val code = setOf("kt", "java", "py", "js", "ts", "c", "cpp", "h", "cs", "go", "rs", "php", "rb", "swift", "sh", "sql", "pl", "lua")
    private val font = setOf("ttf", "otf", "woff", "woff2", "eot")

    fun fromExtension(extRaw: String, mimeType: String?): FileKind {
        val ext = extRaw.lowercase(Locale.US).trimStart('.')
        return when {
            ext == "pdf" || mimeType == "application/pdf" -> FileKind.PDF
            ext == "apk" || mimeType == "application/vnd.android.package-archive" -> FileKind.APK
            ext in image || mimeType?.startsWith("image/") == true -> FileKind.IMAGE
            ext in video || mimeType?.startsWith("video/") == true -> FileKind.VIDEO
            ext in audio || mimeType?.startsWith("audio/") == true -> FileKind.AUDIO
            ext in archive -> FileKind.ARCHIVE
            ext in doc -> FileKind.DOCUMENT
            ext in sheet -> FileKind.SPREADSHEET
            ext in slides -> FileKind.PRESENTATION
            ext in code -> FileKind.CODE
            ext in font -> FileKind.FONT
            ext in text || mimeType?.startsWith("text/") == true -> FileKind.TEXT
            mimeType != null && (
                mimeType.startsWith("application/vnd.openxmlformats") ||
                    mimeType.startsWith("application/msword") ||
                    mimeType == "application/vnd.ms-excel" ||
                    mimeType == "application/vnd.ms-powerpoint"
                ) -> FileKind.DOCUMENT
            else -> FileKind.UNKNOWN
        }
    }

    fun isArchiveExtension(ext: String): Boolean = ext.lowercase(Locale.US).trimStart('.') in archive
}

object FileFormatters {
    private val dateFormat = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
    private val dateOnly = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())

    fun size(bytes: Long): String {
        if (bytes < 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var i = 0
        while (value >= 1024 && i < units.lastIndex) {
            value /= 1024.0
            i++
        }
        return if (i == 0) "$bytes B" else String.format(Locale.US, "%.1f %s", value, units[i])
    }

    fun date(timeMillis: Long): String =
        if (timeMillis <= 0) "—" else dateFormat.format(Date(timeMillis))

    fun dateOnly(timeMillis: Long): String =
        if (timeMillis <= 0) "—" else dateOnly.format(Date(timeMillis))

    fun duration(ms: Long): String {
        if (ms <= 0) return "0:00"
        val h = TimeUnit.MILLISECONDS.toHours(ms)
        val m = TimeUnit.MILLISECONDS.toMinutes(ms) % 60
        val s = TimeUnit.MILLISECONDS.toSeconds(ms) % 60
        return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        else String.format(Locale.US, "%d:%02d", m, s)
    }

    fun extensionOf(name: String): String =
        name.substringAfterLast('.', "").lowercase(Locale.US)

    fun mimeFor(file: File): String {
        val ext = extensionOf(file.name)
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
    }

    fun mimeForName(name: String): String {
        val ext = extensionOf(name)
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
    }

    fun humanType(item: FileItem): String {
        if (item.isDirectory) return "Folder"
        val ext = item.extension.ifEmpty { extensionOf(item.name) }
        if (ext.isNotEmpty()) return ext.uppercase(Locale.US) + " file"
        return item.mimeType ?: "File"
    }
}

object FileIntents {
    fun uriFor(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

fun File.toFileItem(): FileItem = FileItem(
    name = name,
    path = absolutePath,
    isDirectory = isDirectory,
    size = if (isDirectory) 0L else length(),
    modified = lastModified(),
    mimeType = if (isDirectory) null else FileFormatters.mimeFor(this),
    extension = FileFormatters.extensionOf(name),
)

/** In-memory LRU thumbnail cache: images, video frames and PDF first pages. */
object ThumbnailLoader {
    private const val MAX_ENTRIES = 240
    private val cache = object : android.util.LruCache<String, Bitmap>(MAX_ENTRIES) {
        override fun sizeOf(key: String, value: Bitmap): Int = 1
    }

    fun get(path: String, kind: FileKind): Bitmap? = cache.get("$path|$kind")

    fun put(path: String, kind: FileKind, bmp: Bitmap) {
        cache.put("$path|$kind", bmp)
    }

    fun clear() = cache.evictAll()

    /** Loads a small thumbnail synchronously — call from Dispatchers.IO. */
    fun load(file: File, kind: FileKind, targetPx: Int = 256): Bitmap? {
        get(file.absolutePath, kind)?.let { return it }
        val bmp: Bitmap? = try {
            when (kind) {
                FileKind.IMAGE -> decodeSampled(file, targetPx)
                FileKind.VIDEO -> videoFrame(file, targetPx)
                FileKind.PDF -> pdfPage(file, targetPx)
                else -> null
            }
        } catch (e: Exception) {
            null
        }
        if (bmp != null) put(file.absolutePath, kind, bmp)
        return bmp
    }

    private fun decodeSampled(file: File, targetPx: Int): Bitmap? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, opts)
        var sample = 1
        while (opts.outWidth / sample > targetPx * 2 || opts.outHeight / sample > targetPx * 2) sample *= 2
        val o2 = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeFile(file.absolutePath, o2)
    }

    private fun videoFrame(file: File, targetPx: Int): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val bmp = retriever.getFrameAtTime(1_000_000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            bmp?.let { scaleDown(it, targetPx) }
        } catch (e: Exception) {
            null
        } finally {
            retriever.release()
        }
    }

    private fun pdfPage(file: File, targetPx: Int): Bitmap? {
        val fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        val renderer = PdfRenderer(fd)
        return try {
            if (renderer.pageCount == 0) return null
            val page = renderer.openPage(0)
            val w = targetPx
            val h = (targetPx * page.height / page.width.coerceAtLeast(1)).coerceIn(1, targetPx * 2)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            bmp.eraseColor(android.graphics.Color.WHITE)
            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            page.close()
            bmp
        } catch (e: Exception) {
            null
        } finally {
            renderer.close()
            fd.close()
        }
    }

    private fun scaleDown(bmp: Bitmap, targetPx: Int): Bitmap {
        val maxSide = maxOf(bmp.width, bmp.height)
        if (maxSide <= targetPx) return bmp
        val scale = targetPx.toFloat() / maxSide.toFloat()
        return Bitmap.createScaledBitmap(
            bmp,
            (bmp.width * scale).toInt().coerceAtLeast(1),
            (bmp.height * scale).toInt().coerceAtLeast(1),
            true,
        )
    }
}
