package uk.family.physio

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * A short exercise clip that loops silently with no controls, like a moving picture.
 * The player is created for this [uri], paused while the app is in the background,
 * and released when the composable leaves the screen.
 */
@OptIn(UnstableApi::class)
@Composable
fun LoopingVideo(uri: Uri, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val player = remember(uri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(uri))
            repeatMode = Player.REPEAT_MODE_ALL
            volume = 0f
            playWhenReady = true
            prepare()
        }
    }
    DisposableEffect(player) {
        onDispose { player.release() }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, player) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> player.pause()
                Lifecycle.Event.ON_RESUME -> player.play()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT,
                )
                useController = false
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                this.player = player
            }
        },
        update = { view -> if (view.player !== player) view.player = player },
        onRelease = { view -> view.player = null },
        modifier = modifier,
    )
}

/** One still frame from the video, for the Today tiles. Read off the main thread and cached. */
@Composable
fun rememberVideoFrame(uri: Uri?): ImageBitmap? {
    val context = LocalContext.current
    val frame by produceState<ImageBitmap?>(initialValue = uri?.let { frameCache[cacheKey(it)] }, uri) {
        if (uri == null) { value = null; return@produceState }
        val key = cacheKey(uri)
        val cached = frameCache[key]
        value = cached ?: withContext(Dispatchers.IO) { extractFrame(context.applicationContext, uri) }
            ?.also { frameCache[key] = it }
    }
    return frame
}

private val frameCache = ConcurrentHashMap<String, ImageBitmap>()

/** A replaced video keeps its file name, so the file's time is part of the key. */
private fun cacheKey(uri: Uri): String {
    val stamp = if (uri.scheme == "file") uri.path?.let { File(it).lastModified() } ?: 0L else 0L
    return "$uri@$stamp"
}

private fun extractFrame(context: Context, uri: Uri): ImageBitmap? {
    val r = MediaMetadataRetriever()
    return try {
        r.setDataSource(context, uri)
        val bmp: Bitmap = r.getFrameAtTime(500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            ?: r.frameAtTime
            ?: return null
        val scale = 360f / maxOf(bmp.width, bmp.height)
        val small = if (scale < 1f) Bitmap.createScaledBitmap(
            bmp,
            (bmp.width * scale).toInt().coerceAtLeast(1),
            (bmp.height * scale).toInt().coerceAtLeast(1),
            true,
        ) else bmp
        small.asImageBitmap()
    } catch (_: Exception) {
        null
    } finally {
        runCatching { r.release() }
    }
}
