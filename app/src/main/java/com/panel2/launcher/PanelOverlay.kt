package com.panel2.launcher

import android.graphics.PixelFormat
import android.os.Build
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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

private fun overlayParams(width: Int, height: Int, flags: Int): WindowManager.LayoutParams =
    WindowManager.LayoutParams(
        width, height,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        flags,
        PixelFormat.TRANSLUCENT,
    )

/**
 * One panel (top or bottom) drawn as an accessibility overlay window. With "cover system bars"
 * on it sits right on top of the status bar or navigation bar. While a menu is open the window
 * grows to full screen; otherwise it is exactly one panel tall.
 */
class PanelOverlay(private val service: PanelService, private val isTop: Boolean) {
    private val windowManager = service.getSystemService(WindowManager::class.java)
    private val owner = OverlayOwner().also { it.start() }
    private val heights = mutableStateOf(computePanelHeights(service, Prefs.state.value))
    private var shown = false
    private var shownAt = 0L
    private var expanded = false

    private val params = overlayParams(
        WindowManager.LayoutParams.MATCH_PARENT, 1, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
    ).apply {
        gravity = if (isTop) Gravity.TOP else Gravity.BOTTOM
        title = if (isTop) "Panel2 top panel" else "Panel2 bottom panel"
    }

    private val view: ComposeView = ComposeView(service).also { v ->
        v.setViewTreeLifecycleOwner(owner)
        v.setViewTreeSavedStateRegistryOwner(owner)
        val controller = PanelController(service)
        val top = isTop
        val heightState = heights
        val expand: (Boolean) -> Unit = { setExpanded(it) }
        v.setContent {
            val settings by Prefs.state.collectAsState()
            Panel2Theme(settings) {
                CompositionLocalProvider(LocalPanelHeights provides heightState.value) {
                    if (top) TopPanelHost(controller, expand) else BottomPanelHost(controller, expand)
                }
            }
        }
    }

    init {
        refresh()
    }

    private fun collapsedHeightPx(): Int {
        val h = heights.value
        val dp = if (isTop) h.top else h.bottom
        return (dp.value * service.resources.displayMetrics.density).roundToInt()
    }

    /** Re-reads sizes and settings (after rotation or a Preferences change). */
    fun refresh() {
        val s = Prefs.state.value
        heights.value = computePanelHeights(service, s)
        val cover = s.coverSystemBars
        params.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            (if (cover) WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN else 0)
        if (Build.VERSION.SDK_INT >= 30) {
            params.fitInsetsTypes = if (cover) 0 else WindowInsets.Type.systemBars()
            params.layoutInDisplayCutoutMode = if (cover) {
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else {
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT
            }
        } else if (Build.VERSION.SDK_INT >= 28) {
            params.layoutInDisplayCutoutMode = if (cover) {
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            } else {
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT
            }
        }
        params.height = if (expanded) WindowManager.LayoutParams.MATCH_PARENT else collapsedHeightPx()
        if (shown) runCatching { windowManager.updateViewLayout(view, params) }
    }

    fun setShown(show: Boolean) {
        if (show == shown) return
        try {
            if (show) {
                expanded = false
                params.height = collapsedHeightPx()
                windowManager.addView(view, params)
                shownAt = System.currentTimeMillis()
            } else {
                windowManager.removeViewImmediate(view)
            }
            shown = show
        } catch (e: Exception) {
            Log.w("Panel2", "Could not ${if (show) "show" else "hide"} panel", e)
        }
    }

    /** If Android dropped our window without telling us, put it back. */
    fun ensure() {
        if (shown && !view.isAttachedToWindow && System.currentTimeMillis() - shownAt > 1500) {
            runCatching { windowManager.removeViewImmediate(view) }
            shown = false
            setShown(true)
        }
    }

    private fun setExpanded(value: Boolean) {
        if (expanded == value) return
        expanded = value
        service.onPanelExpanded(isTop, value)
        params.height = if (value) WindowManager.LayoutParams.MATCH_PARENT else collapsedHeightPx()
        if (shown) runCatching { windowManager.updateViewLayout(view, params) }
    }

    fun destroy() {
        setShown(false)
        owner.destroy()
    }
}

/**
 * An invisible 1×1 window that listens for system bar visibility. When an app hides the
 * status bar (videos, games) the panels hide too; when the bars come back, so do the panels.
 */
class InsetsProbe(
    private val service: PanelService,
    private val onChange: (statusVisible: Boolean, navVisible: Boolean, imeVisible: Boolean) -> Unit,
) {
    private val windowManager = service.getSystemService(WindowManager::class.java)
    private val view = View(service)
    private var attached = false

    fun attach() {
        if (attached || Build.VERSION.SDK_INT < 30) return
        val params = overlayParams(
            1, 1,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            fitInsetsTypes = 0
            title = "Panel2 insets probe"
        }
        view.setOnApplyWindowInsetsListener { _, insets ->
            onChange(
                insets.isVisible(WindowInsets.Type.statusBars()),
                insets.isVisible(WindowInsets.Type.navigationBars()),
                insets.isVisible(WindowInsets.Type.ime()),
            )
            insets
        }
        try {
            windowManager.addView(view, params)
            attached = true
        } catch (e: Exception) {
            Log.w("Panel2", "Insets probe failed", e)
        }
    }

    fun detach() {
        if (!attached) return
        runCatching { windowManager.removeViewImmediate(view) }
        attached = false
    }
}
