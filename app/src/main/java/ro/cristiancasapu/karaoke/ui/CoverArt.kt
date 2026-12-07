package ro.cristiancasapu.karaoke.ui

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import ro.cristiancasapu.karaoke.meta.Covers
import java.io.File

/** Decoded covers, shared by the list, the mini player and the player; [version] moves when a cover arrives. */
object CoverCache {
    val version = MutableStateFlow(0)
    private val cache = LruCache<String, ImageBitmap>(48)

    fun changed() { version.value++ }

    fun load(audio: File, maxPx: Int): ImageBitmap? {
        val f = Covers.of(audio)
        if (!f.isFile) return null
        val key = "${f.path}|${f.lastModified()}|$maxPx"
        cache.get(key)?.let { return it }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= maxPx && bounds.outHeight / (sample * 2) >= maxPx) sample *= 2
        val bmp = BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        return bmp.asImageBitmap().also { cache.put(key, it) }
    }
}

/** The song's cover when one was found, else the app's gradient with [icon]; [overlay] (e.g. "selected") on top. */
@Composable
fun CoverArt(
    audio: File?,
    modifier: Modifier,
    corner: Dp,
    iconSize: Dp,
    maxPx: Int = 192,
    overlay: ImageVector? = null,
    overlayLabel: String? = null,
    accent: Color = Color(0xFFFF6F4B),
) {
    val version by CoverCache.version.collectAsState()
    var bmp by remember(audio?.path) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(audio?.path, version) {
        bmp = if (audio == null) null else withContext(Dispatchers.IO) { runCatching { CoverCache.load(audio, maxPx) }.getOrNull() }
    }
    Box(
        modifier.clip(RoundedCornerShape(corner)).background(Brush.linearGradient(listOf(Color(0xFF9A2554), accent))),
        contentAlignment = Alignment.Center,
    ) {
        val image = bmp
        if (image != null) {
            Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            if (overlay != null) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)))
                Icon(overlay, overlayLabel, Modifier.size(iconSize), tint = Color.White)
            }
        } else {
            Icon(overlay ?: Icons.Filled.MusicNote, if (overlay != null) overlayLabel else null, Modifier.size(iconSize), tint = Color.White.copy(alpha = 0.92f))
        }
    }
}
