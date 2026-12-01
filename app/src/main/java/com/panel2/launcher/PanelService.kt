package com.panel2.launcher

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Rect
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import androidx.core.content.ContextCompat
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Tracks which app is on screen (to build the window list), runs Back/Home/Recents, and draws
 * the two panels over everything. Nothing on screen is read beyond package names and window types.
 */
class PanelService : AccessibilityService() {
    private val scope = MainScope()
    private var top: PanelOverlay? = null
    private var bottom: PanelOverlay? = null
    private var probe: InsetsProbe? = null
    private var homePackages: Set<String> = emptySet()
    private var imeFromWindows = false
    private var imeFromInsets = false
    private var barsHidden = false
    private var shadeOpen = false
    private var locked = false
    private var registered = false
    private val keyguard by lazy { getSystemService(KeyguardManager::class.java) }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            locked = intent.action == Intent.ACTION_SCREEN_OFF || keyguard?.isKeyguardLocked == true
            updateVisibility()
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        PanelState.service = this
        PanelState.serviceConnected.value = true

        homePackages = packageManager.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0
        ).map { it.activityInfo.packageName }.toSet()

        top = PanelOverlay(this, isTop = true)
        bottom = PanelOverlay(this, isTop = false)
        probe = InsetsProbe(this) { barsVisible, ime ->
            barsHidden = !barsVisible
            imeFromInsets = ime
            updateVisibility()
        }.also { it.attach() }

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(this, screenReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        registered = true

        locked = keyguard?.isKeyguardLocked == true
        scope.launch {
            Prefs.state.collect {
                top?.refresh()
                bottom?.refresh()
                updateVisibility()
            }
        }
        updateVisibility()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        top?.refresh()
        bottom?.refresh()
        updateVisibility()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                val pkg = event.packageName?.toString()
                if (pkg != null) onWindowState(pkg, event.className?.toString())
            }
            AccessibilityEvent.TYPE_WINDOWS_CHANGED -> checkWindows()
        }
        val nowLocked = keyguard?.isKeyguardLocked == true
        if (nowLocked != locked) {
            locked = nowLocked
            updateVisibility()
        }
    }

    private fun onWindowState(pkg: String, className: String?) {
        when {
            pkg == packageName -> {
                when (className) {
                    MainActivity::class.java.name -> setForeground(null)
                    SettingsActivity::class.java.name -> setForeground(packageName)
                }
            }
            pkg in homePackages -> setForeground(null)
            AppRepository.isLaunchable(pkg) -> {
                setForeground(pkg)
                PanelState.noteOpened(pkg, Prefs.state.value.maxTasks)
            }
        }
    }

    private fun setForeground(pkg: String?) {
        if (PanelState.foreground.value != pkg) {
            PanelState.foreground.value = pkg
            updateVisibility()
        }
    }

    /** Keyboard showing, or notification shade pulled down? */
    private fun checkWindows() {
        val list = try { windows } catch (e: Exception) { emptyList<AccessibilityWindowInfo>() }
        val screenHeight = resources.displayMetrics.heightPixels
        val bounds = Rect()
        val ime = list.any { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD }
        val shade = list.any { w ->
            if (w.type != AccessibilityWindowInfo.TYPE_SYSTEM) {
                false
            } else {
                w.getBoundsInScreen(bounds)
                bounds.height() > screenHeight / 2
            }
        }
        if (ime != imeFromWindows || shade != shadeOpen) {
            imeFromWindows = ime
            shadeOpen = shade
            updateVisibility()
        }
    }

    private fun updateVisibility() {
        val s = Prefs.state.value
        val fg = PanelState.foreground.value
        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val fullscreenApp = s.autoHideFullscreen && fg != null && barsHidden
        val show = s.overlayEnabled && !locked && !shadeOpen && !fullscreenApp &&
            !(landscape && s.hideInLandscape) &&
            (fg == null || fg !in s.hiddenIn)

        // The keyboard sits above the navigation bar, so the bottom panel only needs to get out
        // of the way when it is taller than the bar it covers.
        val h = computePanelHeights(this, s)
        val bottomOverlapsKeyboard = !s.coverSystemBars || h.bottom.value > h.navBar.value + 4f
        val ime = imeFromWindows || imeFromInsets
        top?.setShown(show)
        bottom?.setShown(show && !(ime && bottomOverlapsKeyboard))
    }

    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent?): Boolean {
        teardown()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        teardown()
        super.onDestroy()
    }

    private fun teardown() {
        scope.cancel()
        if (registered) {
            runCatching { unregisterReceiver(screenReceiver) }
            registered = false
        }
        top?.destroy()
        bottom?.destroy()
        probe?.detach()
        top = null
        bottom = null
        probe = null
        if (PanelState.service === this) PanelState.service = null
        PanelState.serviceConnected.value = false
        PanelState.foreground.value = null
    }
}
