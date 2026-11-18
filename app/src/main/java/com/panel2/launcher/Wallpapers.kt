package com.panel2.launcher

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

data class BuiltinWallpaper(val name: String, val colors: List<Long>)

val BuiltinWallpapers = listOf(
    BuiltinWallpaper("Classic", listOf(0xFF5C8BC9, 0xFF3465A4, 0xFF1A3A6B)),
    BuiltinWallpaper("Dawn", listOf(0xFFF6D365, 0xFFF0907A, 0xFF9C4F7A)),
    BuiltinWallpaper("Forest", listOf(0xFF8AE234, 0xFF4E9A06, 0xFF1B3A08)),
    BuiltinWallpaper("Twilight", listOf(0xFF8F5E9C, 0xFF4A2D63, 0xFF140C22)),
    BuiltinWallpaper("Slate", listOf(0xFFBABDB6, 0xFF6E7270, 0xFF2E3436)),
    BuiltinWallpaper("Sea", listOf(0xFF6FD3D9, 0xFF2A8C9A, 0xFF0E3B4A)),
)

fun builtinFor(key: String): BuiltinWallpaper {
    val index = key.removePrefix("builtin:").toIntOrNull() ?: 0
    return BuiltinWallpapers.getOrElse(index) { BuiltinWallpapers[0] }
}

fun wallpaperBrush(w: BuiltinWallpaper): Brush = Brush.linearGradient(w.colors.map { Color(it) })

/** Draws the chosen wallpaper. "system" draws nothing so the real wallpaper shows through. */
@Composable
fun WallpaperBackground(settings: PanelSettings, modifier: Modifier = Modifier) {
    val custom = settings.customWallpaper
    when {
        settings.wallpaper == "system" -> Unit
        settings.wallpaper == "custom" && custom != null -> CustomWallpaper(custom, modifier)
        else -> Box(modifier.fillMaxSize().background(wallpaperBrush(builtinFor(settings.wallpaper))))
    }
}

private object WallpaperCache {
    var uri: String? = null
    var bitmap: ImageBitmap? = null
}

@Composable
fun CustomWallpaper(uri: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val cached = if (WallpaperCache.uri == uri) WallpaperCache.bitmap else null
    val bitmap by produceState(cached, uri) {
        if (value == null) {
            val loaded = withContext(Dispatchers.IO) {
                val dm = context.resources.displayMetrics
                loadScaledBitmap(context, Uri.parse(uri), max(dm.widthPixels, dm.heightPixels))
                    ?.asImageBitmap()
            }
            if (loaded != null) {
                WallpaperCache.uri = uri
                WallpaperCache.bitmap = loaded
            }
            value = loaded
        }
    }
    val b = bitmap
    if (b != null) {
        Image(b, null, modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    } else {
        Box(modifier.fillMaxSize().background(wallpaperBrush(BuiltinWallpapers[0])))
    }
}

fun loadScaledBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? = try {
    if (Build.VERSION.SDK_INT >= 28) {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            val w = info.size.width
            val h = info.size.height
            val largest = max(w, h)
            if (largest > maxDim) {
                val scale = maxDim.toFloat() / largest
                decoder.setTargetSize(
                    (w * scale).toInt().coerceAtLeast(1),
                    (h * scale).toInt().coerceAtLeast(1)
                )
            }
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    } else {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxDim) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    }
} catch (e: Exception) {
    null
}

fun renderBuiltin(w: BuiltinWallpaper, width: Int, height: Int): Bitmap {
    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val paint = Paint().apply {
        shader = LinearGradient(
            0f, 0f, width.toFloat(), height.toFloat(),
            w.colors.map { it.toInt() }.toIntArray(), null, Shader.TileMode.CLAMP
        )
    }
    Canvas(bmp).drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
    return bmp
}

/** Sets the current Panel2 wallpaper as the phone's home and lock screen wallpaper. */
suspend fun applyWallpaperToSystem(context: Context, settings: PanelSettings): Boolean =
    withContext(Dispatchers.IO) {
        try {
            val dm = context.resources.displayMetrics
            val w = dm.widthPixels
            val h = dm.heightPixels
            val custom = settings.customWallpaper
            val bmp: Bitmap? = when {
                settings.wallpaper == "system" -> null
                settings.wallpaper == "custom" && custom != null ->
                    loadScaledBitmap(context, Uri.parse(custom), max(w, h))
                else -> renderBuiltin(builtinFor(settings.wallpaper), w, h)
            }
            if (bmp == null) {
                false
            } else {
                WallpaperManager.getInstance(context).setBitmap(
                    bmp, null, true, WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
                )
                true
            }
        } catch (e: Exception) {
            false
        }
    }
