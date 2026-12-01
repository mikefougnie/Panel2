package com.panel2.launcher

import android.annotation.SuppressLint
import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import android.os.Environment
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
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

/** Tango palette, used for the background colour choices. */
val TangoColors = listOf(
    0xFF204A87, 0xFF3465A4, 0xFF729FCF, 0xFF4E9A06, 0xFF73D216, 0xFFC4A000,
    0xFFEDD400, 0xFFCE5C00, 0xFFF57900, 0xFF8F5902, 0xFFC17D11, 0xFF5C3566,
    0xFF75507B, 0xFFA40000, 0xFFCC0000, 0xFF2E3436, 0xFF555753, 0xFF888A85,
    0xFFBABDB6, 0xFFD3D7CF, 0xFFEEEEEC, 0xFF000000, 0xFFFFFFFF,
)

fun builtinFor(key: String): BuiltinWallpaper {
    val index = key.removePrefix("builtin:").toIntOrNull() ?: 0
    return BuiltinWallpapers.getOrElse(index) { BuiltinWallpapers[0] }
}

fun wallpaperBrush(w: BuiltinWallpaper): Brush = Brush.linearGradient(w.colors.map { Color(it) })

fun colorsBrush(s: PanelSettings): Brush {
    val a = Color(s.colorPrimary)
    val b = Color(s.colorSecondary)
    return when (s.shading) {
        Shading.SOLID -> Brush.linearGradient(listOf(a, a))
        Shading.HORIZONTAL -> Brush.horizontalGradient(listOf(a, b))
        Shading.VERTICAL -> Brush.verticalGradient(listOf(a, b))
    }
}

// ---------------------------------------------------------------------------
// Picture gallery stored in the app's own files, so pictures never go missing
// ---------------------------------------------------------------------------

object WallpaperGallery {
    fun dir(context: Context): File = File(context.filesDir, "wallpapers").apply { mkdirs() }

    fun list(context: Context): List<File> =
        dir(context).listFiles()?.filter { it.isFile }?.sortedBy { it.lastModified() } ?: emptyList()

    fun file(context: Context, name: String): File = File(dir(context), name)

    private fun save(context: Context, bitmap: Bitmap, prefix: String): File {
        val f = File(dir(context), "$prefix-${System.currentTimeMillis()}.jpg")
        FileOutputStream(f).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        return f
    }

    /** Copies a picked picture into the gallery (scaled to screen size). */
    suspend fun add(context: Context, uri: Uri): File? = withContext(Dispatchers.IO) {
        val bounds = SystemBars.screenBounds(context)
        val bmp = loadScaledBitmap(context, uri, max(bounds.width(), bounds.height()) * 2)
        bmp?.let { save(context, it, "picture") }
    }

    fun remove(context: Context, name: String) {
        file(context, name).delete()
    }

    /** True when Android will let us read the current phone wallpaper. */
    fun canReadSystemWallpaper(): Boolean =
        Build.VERSION.SDK_INT < 33 || Environment.isExternalStorageManager()

    /**
     * Copies the phone's (One UI) home and lock screen wallpapers into the gallery.
     * Returns the files added. Live wallpapers come through as a still picture, if at all.
     */
    @SuppressLint("MissingPermission")
    suspend fun importSystem(context: Context): List<File> = withContext(Dispatchers.IO) {
        val wm = WallpaperManager.getInstance(context)
        val out = mutableListOf<File>()
        runCatching {
            wm.drawable?.let { d ->
                val bmp = d.toBitmap(d.intrinsicWidth.coerceAtLeast(1), d.intrinsicHeight.coerceAtLeast(1))
                out += save(context, bmp, "phone-home")
            }
        }
        if (Build.VERSION.SDK_INT >= 24) {
            runCatching {
                wm.getWallpaperFile(WallpaperManager.FLAG_LOCK)?.use { pfd ->
                    BitmapFactory.decodeFileDescriptor(pfd.fileDescriptor)?.let { out += save(context, it, "phone-lock") }
                }
            }
        }
        out
    }
}

// ---------------------------------------------------------------------------
// Drawing
// ---------------------------------------------------------------------------

/** Draws the chosen background. "system" draws nothing so the real wallpaper shows through. */
@Composable
fun WallpaperBackground(settings: PanelSettings, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val key = settings.wallpaper
    val custom = settings.customWallpaper
    when {
        key == "system" -> Unit
        key == "colors" -> Box(modifier.fillMaxSize().background(colorsBrush(settings)))
        key.startsWith("image:") -> PictureWallpaper(
            Uri.fromFile(WallpaperGallery.file(context, key.removePrefix("image:"))).toString(),
            settings, modifier
        )
        key == "custom" && custom != null -> PictureWallpaper(custom, settings, modifier)
        else -> Box(modifier.fillMaxSize().background(wallpaperBrush(builtinFor(key))))
    }
}

private object WallpaperCache {
    var uri: String? = null
    var bitmap: ImageBitmap? = null
}

@Composable
fun rememberWallpaperBitmap(uri: String): ImageBitmap? {
    val context = LocalContext.current
    val cached = if (WallpaperCache.uri == uri) WallpaperCache.bitmap else null
    val bitmap by produceState(cached, uri) {
        if (value == null) {
            val loaded = withContext(Dispatchers.IO) {
                val b = SystemBars.screenBounds(context)
                loadScaledBitmap(context, Uri.parse(uri), max(b.width(), b.height()))?.asImageBitmap()
            }
            if (loaded != null) {
                WallpaperCache.uri = uri
                WallpaperCache.bitmap = loaded
            }
            value = loaded
        }
    }
    return bitmap
}

@Composable
fun PictureWallpaper(uri: String, settings: PanelSettings, modifier: Modifier = Modifier) {
    val bmp = rememberWallpaperBitmap(uri)
    Box(modifier.fillMaxSize().background(colorsBrush(settings))) {
        if (bmp != null) {
            when (settings.wallpaperStyle) {
                WallpaperStyle.ZOOM -> Image(bmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                WallpaperStyle.FIT -> Image(bmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                WallpaperStyle.STRETCH -> Image(bmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
                WallpaperStyle.CENTER -> Image(
                    bmp, null, Modifier.fillMaxSize(),
                    contentScale = ContentScale.None, alignment = Alignment.Center
                )
                WallpaperStyle.TILE -> {
                    val brush = ShaderBrush(ImageShader(bmp, TileMode.Repeated, TileMode.Repeated))
                    Canvas(Modifier.fillMaxSize()) { drawRect(brush) }
                }
            }
        }
    }
}

/** Small preview of a gallery picture. */
@Composable
fun PictureThumb(file: File, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val bmp by produceState<ImageBitmap?>(null, file.path) {
        value = withContext(Dispatchers.IO) {
            loadScaledBitmap(context, Uri.fromFile(file), 300)?.asImageBitmap()
        }
    }
    val b = bmp
    if (b != null) Image(b, null, modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    else Box(modifier.fillMaxSize().background(Color.Gray))
}

fun loadScaledBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? = try {
    if (Build.VERSION.SDK_INT >= 28) {
        val source = if (uri.scheme == "file") {
            ImageDecoder.createSource(File(uri.path ?: ""))
        } else {
            ImageDecoder.createSource(context.contentResolver, uri)
        }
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

private fun renderGradient(colors: IntArray, width: Int, height: Int, x1: Float, y1: Float): Bitmap {
    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val paint = Paint().apply {
        shader = LinearGradient(0f, 0f, x1, y1, colors, null, Shader.TileMode.CLAMP)
    }
    android.graphics.Canvas(bmp).drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
    return bmp
}

/** Sets the current Panel2 background as the phone's home and lock screen wallpaper. */
suspend fun applyWallpaperToSystem(context: Context, s: PanelSettings): Boolean =
    withContext(Dispatchers.IO) {
        try {
            val b = SystemBars.screenBounds(context)
            val w = b.width()
            val h = b.height()
            val custom = s.customWallpaper
            val a = s.colorPrimary.toInt()
            val c = s.colorSecondary.toInt()
            val bmp: Bitmap? = when {
                s.wallpaper == "system" -> null
                s.wallpaper == "colors" -> when (s.shading) {
                    Shading.SOLID -> renderGradient(intArrayOf(a, a), w, h, 0f, h.toFloat())
                    Shading.HORIZONTAL -> renderGradient(intArrayOf(a, c), w, h, w.toFloat(), 0f)
                    Shading.VERTICAL -> renderGradient(intArrayOf(a, c), w, h, 0f, h.toFloat())
                }
                s.wallpaper.startsWith("image:") -> loadScaledBitmap(
                    context, Uri.fromFile(WallpaperGallery.file(context, s.wallpaper.removePrefix("image:"))), max(w, h)
                )
                s.wallpaper == "custom" && custom != null -> loadScaledBitmap(context, Uri.parse(custom), max(w, h))
                else -> renderGradient(
                    builtinFor(s.wallpaper).colors.map { it.toInt() }.toIntArray(), w, h, w.toFloat(), h.toFloat()
                )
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
