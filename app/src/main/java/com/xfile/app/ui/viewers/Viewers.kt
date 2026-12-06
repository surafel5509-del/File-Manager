package com.xfile.app.ui.viewers

import android.app.WallpaperManager
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.MediaScannerConnection
import android.graphics.pdf.PdfRenderer
import android.media.MediaPlayer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.xfile.app.data.FileFormatters
import com.xfile.app.data.FileItem
import com.xfile.app.ui.components.FileThumbnail
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

@Composable
private fun ViewerTopBar(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    actions: @Composable () -> Unit = {},
) {
    Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle != null) {
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            actions()
        }
    }
}

// ------------------------------------------------------------------ images

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ImageViewerScreen(
    images: List<FileItem>,
    initialIndex: Int,
    onBack: () -> Unit,
    onShare: (FileItem) -> Unit,
    onDelete: (FileItem) -> Unit,
) {
    val context = LocalContext.current
    if (images.isEmpty()) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    val pagerState = rememberPagerState(initialPage = initialIndex.coerceIn(0, images.lastIndex)) { images.size }
    val current = images[pagerState.currentPage]
    var rotation by remember(pagerState.currentPage) { mutableFloatStateOf(0f) }

    Column(Modifier.fillMaxSize().background(Color.Black)) {
        Surface(color = Color.Black) {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Column(Modifier.weight(1f)) {
                    Text(current.name, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${pagerState.currentPage + 1} of ${images.size} • ${FileFormatters.size(current.size)}",
                        color = Color.White.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                IconButton(onClick = { rotation += 90f }) {
                    Icon(Icons.Filled.RotateRight, contentDescription = "Rotate", tint = Color.White)
                }
                IconButton(onClick = {
                    saveRotatedCopy(context, current.file, ((rotation % 360f) + 360f) % 360f)
                }) {
                    Icon(Icons.Filled.Save, contentDescription = "Save rotated copy", tint = Color.White)
                }
                IconButton(onClick = { onShare(current) }) {
                    Icon(Icons.Filled.Share, contentDescription = "Share", tint = Color.White)
                }
                IconButton(onClick = {
                    setAsWallpaper(context, current.file)
                }) {
                    Icon(Icons.Filled.Wallpaper, contentDescription = "Set as wallpaper", tint = Color.White)
                }
                IconButton(onClick = { onDelete(current) }) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = Color(0xFFFF8A8A))
                }
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f),
        ) { page ->
            val item = images[page]
            var scale by remember(page) { mutableFloatStateOf(1f) }
            var offset by remember(page) { mutableStateOf(Offset.Zero) }
            val transformState = rememberTransformableState { zoomChange, panChange, _ ->
                scale = (scale * zoomChange).coerceIn(1f, 6f)
                offset += panChange
                if (scale <= 1.01f) offset = Offset.Zero
            }
            val bmp by produceState<android.graphics.Bitmap?>(initialValue = null, item.path) {
                value = withContext(Dispatchers.IO) { decodeSampled(item.file, 2048) }
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .transformable(transformState),
                contentAlignment = Alignment.Center,
            ) {
                if (bmp != null) {
                    Image(
                        bitmap = bmp!!.asImageBitmap(),
                        contentDescription = item.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = offset.x
                                translationY = offset.y
                                rotationZ = if (page == pagerState.currentPage) rotation else 0f
                            },
                    )
                } else {
                    CircularProgressIndicator(color = Color.White)
                }
            }
        }
    }
}

private fun decodeSampled(file: File, targetPx: Int): android.graphics.Bitmap? {
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, opts)
    var sample = 1
    while (opts.outWidth / sample > targetPx || opts.outHeight / sample > targetPx) sample *= 2
    val o2 = BitmapFactory.Options().apply { inSampleSize = sample }
    return BitmapFactory.decodeFile(file.absolutePath, o2)
}

private fun saveRotatedCopy(context: android.content.Context, file: File, degrees: Float) {
    if (degrees == 0f) {
        Toast.makeText(context, "Rotate the image first (⟳), then save", Toast.LENGTH_SHORT).show()
        return
    }
    Thread {
        try {
            val bmp = decodeSampled(file, 2048) ?: throw IllegalStateException("decode failed")
            val matrix = Matrix().apply { postRotate(degrees) }
            val rotated = android.graphics.Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)
            val outDir = File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_PICTURES), "XFile")
            outDir.mkdirs()
            val base = file.name.substringBeforeLast('.', file.name)
            var outFile = File(outDir, "${base}_rotated.jpg")
            var i = 1
            while (outFile.exists()) {
                outFile = File(outDir, "${base}_rotated ($i).jpg")
                i++
            }
            java.io.FileOutputStream(outFile).use { out ->
                rotated.compress(android.graphics.Bitmap.CompressFormat.JPEG, 92, out)
            }
            MediaScannerConnection.scanFile(context, arrayOf(outFile.absolutePath), arrayOf("image/jpeg"), null)
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                Toast.makeText(context, "Saved to Pictures/XFile", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                Toast.makeText(context, "Could not save rotated copy", Toast.LENGTH_SHORT).show()
            }
        }
    }.start()
}

private fun setAsWallpaper(context: android.content.Context, file: File) {
    Thread {
        try {
            val bmp = decodeSampled(file, 2048)
            if (bmp != null) {
                WallpaperManager.getInstance(context).setBitmap(bmp)
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    Toast.makeText(context, "Wallpaper set", Toast.LENGTH_SHORT).show()
                }
            }
        } catch (e: Exception) {
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                Toast.makeText(context, "Could not set wallpaper", Toast.LENGTH_SHORT).show()
            }
        }
    }.start()
}

// --------------------------------------------------------------------- text

@Composable
fun TextViewerScreen(item: FileItem, onBack: () -> Unit, onShare: (FileItem) -> Unit) {
    val text by produceState<String?>(initialValue = null, item.path) {
        value = withContext(Dispatchers.IO) {
            try {
                val maxBytes = 2 * 1024 * 1024
                val bytes = item.file.inputStream().use { input ->
                    val buf = ByteArray(maxBytes)
                    val read = input.read(buf)
                    if (read < 0) ByteArray(0) else buf.copyOf(read)
                }
                val decoded = bytes.toString(Charsets.UTF_8)
                if (item.file.length() > maxBytes) "$decoded\n\n… (file truncated at 2 MB)" else decoded
            } catch (e: Exception) {
                null
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        ViewerTopBar(
            title = item.name,
            subtitle = "${FileFormatters.size(item.size)} • ${FileFormatters.date(item.modified)}",
            onBack = onBack,
        ) {
            IconButton(onClick = { onShare(item) }) {
                Icon(Icons.Filled.Share, contentDescription = "Share")
            }
        }
        Box(Modifier.weight(1f)) {
            when (val t = text) {
                null -> Column(
                    Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(12.dp))
                    Text("Reading file…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                else -> SelectionContainer {
                    Text(
                        text = t.ifEmpty { "(empty file)" },
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace, fontSize = MaterialTheme.typography.bodyMedium.fontSize),
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp),
                    )
                }
            }
        }
    }
}

// -------------------------------------------------------------------- audio

@Composable
fun AudioPlayerScreen(
    playlist: List<FileItem>,
    initialIndex: Int,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var index by remember { mutableIntStateOf(initialIndex.coerceIn(0, (playlist.size - 1).coerceAtLeast(0))) }
    var isPlaying by remember { mutableStateOf(false) }
    var positionMs by remember { mutableIntStateOf(0) }
    var durationMs by remember { mutableIntStateOf(0) }

    val player = remember { MediaPlayer() }

    DisposableEffect(Unit) {
        onDispose { player.release() }
    }

    fun loadAndPlay(i: Int, autoplay: Boolean) {
        val item = playlist.getOrNull(i) ?: return
        try {
            player.reset()
            player.setDataSource(context, Uri.fromFile(item.file))
            player.setOnPreparedListener {
                durationMs = player.duration.coerceAtLeast(0)
                if (autoplay) {
                    player.start()
                    isPlaying = true
                }
            }
            player.setOnCompletionListener {
                isPlaying = false
                positionMs = durationMs
                if (index < playlist.lastIndex) {
                    index++
                }
            }
            player.prepareAsync()
        } catch (e: Exception) {
            isPlaying = false
        }
    }

    LaunchedEffect(index) {
        loadAndPlay(index, autoplay = true)
    }

    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            delay(300)
            try {
                positionMs = player.currentPosition
                if (player.duration > 0) durationMs = player.duration
            } catch (e: Exception) {
                // player may be resetting
            }
        }
    }

    val current = playlist.getOrNull(index)
    Column(Modifier.fillMaxSize()) {
        ViewerTopBar(title = "Now playing", subtitle = current?.name, onBack = onBack)

        Column(
            Modifier.weight(1f).padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                Modifier
                    .size(220.dp)
                    .clip(RoundedCornerShape(32.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                if (current != null) {
                    FileThumbnail(current, Modifier.fillMaxSize(), corner = 32.dp, iconSize = 80.dp)
                } else {
                    Icon(Icons.Filled.MusicNote, null, Modifier.size(80.dp), tint = MaterialTheme.colorScheme.primary)
                }
            }
            Spacer(Modifier.height(28.dp))
            Text(
                current?.name ?: "No audio",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                if (current != null) FileFormatters.size(current.size) else "",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(20.dp))

            Slider(
                value = if (durationMs > 0) positionMs.toFloat() / durationMs.toFloat() else 0f,
                onValueChange = { fraction ->
                    val target = (fraction * durationMs).toInt()
                    try {
                        player.seekTo(target)
                        positionMs = target
                    } catch (e: Exception) {
                        // ignore
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(Modifier.fillMaxWidth()) {
                Text(FileFormatters.duration(positionMs.toLong()), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                Text(FileFormatters.duration(durationMs.toLong()), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Spacer(Modifier.height(18.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                IconButton(
                    onClick = {
                        if (index > 0) index-- else index = playlist.lastIndex
                    },
                    modifier = Modifier.size(56.dp),
                ) {
                    Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous", modifier = Modifier.size(34.dp))
                }
                Spacer(Modifier.width(16.dp))
                Box(
                    Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .clickable {
                            try {
                                if (isPlaying) {
                                    player.pause()
                                    isPlaying = false
                                } else {
                                    player.start()
                                    isPlaying = true
                                }
                            } catch (e: Exception) {
                                loadAndPlay(index, autoplay = true)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(40.dp),
                    )
                }
                Spacer(Modifier.width(16.dp))
                IconButton(
                    onClick = {
                        if (index < playlist.lastIndex) index++ else index = 0
                    },
                    modifier = Modifier.size(56.dp),
                ) {
                    Icon(Icons.Filled.SkipNext, contentDescription = "Next", modifier = Modifier.size(34.dp))
                }
            }

            if (playlist.size > 1) {
                Spacer(Modifier.height(14.dp))
                Text(
                    "Track ${index + 1} of ${playlist.size}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

// --------------------------------------------------------------------- video

@Composable
fun VideoPlayerScreen(item: FileItem, onBack: () -> Unit) {
    val context = LocalContext.current
    val player = remember {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(item.file)))
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(Unit) {
        onDispose { player.release() }
    }

    Column(Modifier.fillMaxSize().background(Color.Black)) {
        Surface(color = Color.Black) {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Column(Modifier.weight(1f)) {
                    Text(item.name, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(FileFormatters.size(item.size), color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        this.player = player
                        useController = true
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

// ----------------------------------------------------------------------- pdf

@Composable
fun PdfViewerScreen(item: FileItem, onBack: () -> Unit, onShare: (FileItem) -> Unit) {
    val pages by produceState<List<android.graphics.Bitmap>>(initialValue = emptyList(), item.path) {
        value = withContext(Dispatchers.IO) {
            val out = mutableListOf<android.graphics.Bitmap>()
            try {
                val fd = ParcelFileDescriptor.open(item.file, ParcelFileDescriptor.MODE_READ_ONLY)
                val renderer = PdfRenderer(fd)
                val maxPages = minOf(renderer.pageCount, 40)
                for (i in 0 until maxPages) {
                    val page = renderer.openPage(i)
                    val width = 1000
                    val height = (width * page.height / page.width.coerceAtLeast(1)).coerceIn(1, 1600)
                    val bmp = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(android.graphics.Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    page.close()
                    out += bmp
                }
                renderer.close()
                fd.close()
            } catch (e: Exception) {
                // partial list is fine
            }
            out
        }
    }
    var loaded by remember(item.path) { mutableStateOf(false) }
    LaunchedEffect(pages) { if (pages.isNotEmpty()) loaded = true }

    Column(Modifier.fillMaxSize()) {
        ViewerTopBar(
            title = item.name,
            subtitle = "${FileFormatters.size(item.size)} • ${FileFormatters.dateOnly(item.modified)}",
            onBack = onBack,
        ) {
            IconButton(onClick = { onShare(item) }) {
                Icon(Icons.Filled.Share, contentDescription = "Share")
            }
        }
        Box(Modifier.weight(1f)) {
            if (pages.isEmpty()) {
                Column(
                    Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(12.dp))
                    Text("Rendering PDF…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                ) {
                    itemsIndexed(pages) { pageIndex, bmp ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Page ${pageIndex + 1}",
                                contentScale = ContentScale.FillWidth,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(8.dp)),
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Page ${pageIndex + 1}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
