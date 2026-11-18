package com.panel2.launcher

import android.graphics.PixelFormat
import android.os.Build
import android.util.Log
import android.view.Gravity
import android.view.WindowInsets
import android.view.WindowManager
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlin.math.roundToInt

/** Compose needs a lifecycle to run outside an Activity; this is a minimal always-resumed one. */
class OverlayOwner : SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val savedState = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = savedState.savedStateRegistry

    fun start() {
        savedState.performRestore(null)
        registry.currentState = Lifecycle.State.RESUMED
    }

    fun destroy() {
        registry.currentState = Lifecycle.State.DESTROYED
    }
}

/**
 * One panel (top or bottom) drawn as an accessibility overlay window so it stays on screen
 * over other apps. While a menu is open the window grows to full screen; otherwise it is
 * exactly one panel tall so the rest of the screen stays touchable.
 */
class PanelOverlay(private val service: PanelService, private val isTop: Boolean) {
    private val windowManager = service.getSystemService(WindowManager::class.java)
    private val owner = OverlayOwner().also { it.start() }
    private val collapsedHeight =
        (PanelHeight.value * service.resources.displayMetrics.density).roundToInt()
    private var shown = false

    private val params = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        collapsedHeight,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = if (isTop) Gravity.TOP else Gravity.BOTTOM
        title = if (isTop) "Panel2 top panel" else "Panel2 bottom panel"
        // Sit below the status bar and above the navigation bar.
        if (Build.VERSION.SDK_INT >= 30) fitInsetsTypes = WindowInsets.Type.systemBars()
    }

    private val view: ComposeView = ComposeView(service).also { v ->
        v.setViewTreeLifecycleOwner(owner)
        v.setViewTreeSavedStateRegistryOwner(owner)
        val controller = PanelController(service)
        val top = isTop
        val expand: (Boolean) -> Unit = { setExpanded(it) }
        v.setContent {
            val settings by Prefs.state.collectAsState()
            Panel2Theme(settings) {
                if (top) TopPanelHost(controller, expand) else BottomPanelHost(controller, expand)
            }
        }
    }

    fun setShown(show: Boolean) {
        if (show == shown) return
        try {
            if (show) {
                params.height = collapsedHeight
                windowManager.addView(view, params)
            } else {
                windowManager.removeViewImmediate(view)
            }
            shown = show
        } catch (e: Exception) {
            Log.w("Panel2", "Could not ${if (show) "show" else "hide"} panel", e)
        }
    }

    private fun setExpanded(expanded: Boolean) {
        val height = if (expanded) WindowManager.LayoutParams.MATCH_PARENT else collapsedHeight
        if (params.height == height) return
        params.height = height
        if (shown) runCatching { windowManager.updateViewLayout(view, params) }
    }

    fun destroy() {
        setShown(false)
        owner.destroy()
    }
}
