package com.panel2.launcher

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Rect
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import androidx.core.content.ContextCompat
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Tracks which app is on screen (to build the window list) and draws the two panels over
 * other apps. Nothing on screen is read beyond app package names and window types.
 */
class PanelService : AccessibilityService() {
    private val scope = MainScope()
    private var top: PanelOverlay? = null
    private var bottom: PanelOverlay? = null
    private var homePackages: Set<String> = emptySet()
    private var imeVisible = false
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

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(this, screenReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        registered = true

        locked = keyguard?.isKeyguardLocked == true
        scope.launch { Prefs.state.collect { updateVisibility() } }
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
                // Ignore our own overlay windows; only react to our activities.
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
            // Anything else (system UI, keyboards, permission dialogs) leaves state alone.
        }
    }

    private fun setForeground(pkg: String?) {
        if (PanelState.foreground.value != pkg) {
            PanelState.foreground.value = pkg
            updateVisibility()
        }
    }

    /** Hide the bottom panel when the keyboard is up, and both when the shade is pulled down. */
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
        if (ime != imeVisible || shade != shadeOpen) {
            imeVisible = ime
            shadeOpen = shade
            updateVisibility()
        }
    }

    private fun updateVisibility() {
        val settings = Prefs.state.value
        val fg = PanelState.foreground.value
        val show = settings.overlayEnabled && !locked && !shadeOpen &&
            (fg == null || fg !in settings.hiddenIn)
        top?.setShown(show)
        bottom?.setShown(show && !imeVisible)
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
        top = null
        bottom = null
        if (PanelState.service === this) PanelState.service = null
        PanelState.serviceConnected.value = false
        PanelState.foreground.value = null
    }
}
