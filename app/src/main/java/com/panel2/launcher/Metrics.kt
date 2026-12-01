package com.panel2.launcher

import android.content.Context
import android.content.res.Configuration
import android.graphics.Rect
import android.os.Build
import android.provider.Settings
import android.view.WindowInsets
import android.view.WindowManager
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.max

/** Heights of the two panels and of the system bars they sit on. */
data class PanelHeights(
    val top: Dp,
    val bottom: Dp,
    val statusBar: Dp,
    val navBar: Dp,
)

val LocalPanelHeights = staticCompositionLocalOf { PanelHeights(30.dp, 44.dp, 0.dp, 0.dp) }

object SystemBars {
    private fun insetPx(context: Context, statusBar: Boolean): Int? {
        if (Build.VERSION.SDK_INT < 30) return null
        return try {
            val wm = context.getSystemService(WindowManager::class.java) ?: return null
            val type = if (statusBar) WindowInsets.Type.statusBars() else WindowInsets.Type.navigationBars()
            val insets = wm.currentWindowMetrics.windowInsets.getInsetsIgnoringVisibility(type)
            if (statusBar) insets.top else insets.bottom
        } catch (e: Exception) {
            null
        }
    }

    private fun dimenPx(context: Context, name: String): Int {
        val id = context.resources.getIdentifier(name, "dimen", "android")
        return if (id > 0) context.resources.getDimensionPixelSize(id) else 0
    }

    fun statusBarPx(context: Context): Int =
        insetPx(context, true) ?: dimenPx(context, "status_bar_height")

    fun navBarPx(context: Context): Int {
        val landscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        return insetPx(context, false) ?: if (landscape) 0 else dimenPx(context, "navigation_bar_height")
    }

    fun screenBounds(context: Context): Rect {
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                val wm = context.getSystemService(WindowManager::class.java)
                if (wm != null) return wm.currentWindowMetrics.bounds
            } catch (e: Exception) {
                // fall through
            }
        }
        val dm = context.resources.displayMetrics
        return Rect(0, 0, dm.widthPixels, dm.heightPixels)
    }

    /** 0 = 3-button, 1 = 2-button, 2 = gestures, null = unknown. */
    fun navigationMode(context: Context): Int? = try {
        Settings.Secure.getInt(context.contentResolver, "navigation_mode")
    } catch (e: Exception) {
        null
    }
}

fun computePanelHeights(context: Context, s: PanelSettings): PanelHeights {
    val density = context.resources.displayMetrics.density
    val status = SystemBars.statusBarPx(context) / density
    val nav = SystemBars.navBarPx(context) / density
    val match = s.matchBarHeights && s.coverSystemBars
    val bottom = if (match) max(nav, 36f) else s.bottomHeight.toFloat()
    val top = when {
        s.tallTopPanel -> max(bottom, if (match) status else 24f)
        match -> max(status, 24f)
        else -> s.topHeight.toFloat()
    }
    return PanelHeights(top.dp, bottom.dp, status.dp, nav.dp)
}

/** The screen area between the two panels, in pixels. */
fun workArea(context: Context): Rect {
    val bounds = SystemBars.screenBounds(context)
    val h = computePanelHeights(context, Prefs.state.value)
    val density = context.resources.displayMetrics.density
    return Rect(
        bounds.left,
        bounds.top + (h.top.value * density).toInt(),
        bounds.right,
        bounds.bottom - (h.bottom.value * density).toInt(),
    )
}
