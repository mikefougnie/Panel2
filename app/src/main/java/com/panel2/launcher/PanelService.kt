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
import kotlinx.coroutines.delay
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
    private var lastReason: String? = null
    private val keyguard by lazy { getSystemService(KeyguardManager::class.java) }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            locked = when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> true
                Intent.ACTION_USER_PRESENT -> false
                else -> keyguard?.isKeyguardLocked == true
            }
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
        probe = InsetsProbe(this) { statusVisible, navVisible, ime ->
            // Only a true fullscreen app (videos, games) hides both bars.
            barsHidden = !statusVisible && !navVisible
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

        // Watchdog: catches the end of the unlock animation (which sends no event) and puts the
        // panels back if Android removed them. Checks quickly while locked, slowly otherwise.
        scope.launch {
            while (true) {
                delay(if (locked) 400L else 2_000L)
                val power = getSystemService(android.os.PowerManager::class.java)
                val screenOn = power?.isInteractive != false
                locked = !screenOn || keyguard?.isKeyguardLocked == true
                top?.ensure()
                bottom?.ensure()
                updateVisibility()
                // Take closed apps off the window list.
                CloseTracker.poll(this@PanelService).forEach { pkg ->
                    if (pkg != PanelState.foreground.value) PanelState.remove(pkg)
                }
            }
        }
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

    /**
     * Keyboard showing, or notification shade pulled down? The shade is matched by its window
     * title so that other big system windows (Samsung pop-up view, edge panels, app windows in
     * freeform mode) don't hide the panels.
     */
    private fun checkWindows() {
        val list = try { windows } catch (e: Exception) { emptyList<AccessibilityWindowInfo>() }
        val screenHeight = resources.displayMetrics.heightPixels
        val bounds = Rect()
        val ime = list.any { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD }
        var shadeTitle: String? = null
        val summary = StringBuilder()
        list.forEach { w ->
            w.getBoundsInScreen(bounds)
            val title = w.title?.toString().orEmpty()
            summary.append(typeName(w.type)).append(" \"").append(title).append("\" ")
                .append(bounds.width()).append('×').append(bounds.height()).append('\n')
            val t = title.lowercase()
            val looksLikeShade = "notification" in t || "shade" in t || "quick" in t || "statusbar" in t
            if (w.type == AccessibilityWindowInfo.TYPE_SYSTEM && bounds.height() > screenHeight / 2 && looksLikeShade) {
                shadeTitle = title
            }
        }
        PanelState.windowsDebug.value = summary.toString().trim()
        val shade = shadeTitle != null
        if (ime != imeFromWindows || shade != shadeOpen) {
            imeFromWindows = ime
            shadeOpen = shade
            updateVisibility()
        }
    }

    private fun typeName(type: Int) = when (type) {
        AccessibilityWindowInfo.TYPE_APPLICATION -> "app"
        AccessibilityWindowInfo.TYPE_INPUT_METHOD -> "keyboard"
        AccessibilityWindowInfo.TYPE_SYSTEM -> "system"
        AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY -> "overlay"
        AccessibilityWindowInfo.TYPE_SPLIT_SCREEN_DIVIDER -> "divider"
        else -> "type$type"
    }

    private fun updateVisibility() {
        val s = Prefs.state.value
        val fg = PanelState.foreground.value
        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val fullscreenApp = s.autoHideFullscreen && fg != null && barsHidden
        val reason = when {
            !s.overlayEnabled -> "\"Show panels over other apps\" is off"
            locked -> "the phone was locked"
            shadeOpen -> "the notification shade was open"
            fullscreenApp -> "a fullscreen app hid the system bars"
            landscape && s.hideInLandscape -> "landscape (hidden by your setting)"
            fg != null && fg in s.hiddenIn -> "you chose to hide panels in this app"
            else -> null
        }
        val show = reason == null

        // The keyboard sits above the navigation bar, so the bottom panel only needs to get out
        // of the way when it is taller than the bar it covers.
        val h = computePanelHeights(this, s)
        val bottomOverlapsKeyboard = !s.coverSystemBars || h.bottom.value > h.navBar.value + 4f
        val ime = imeFromWindows || imeFromInsets
        top?.setShown(show)
        bottom?.setShown(show && !(ime && bottomOverlapsKeyboard))

        if (reason != null && reason != lastReason) {
            val app = fg?.let { AppRepository.get(it)?.label ?: it } ?: "home screen"
            val time = java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date())
            PanelState.hideLog.value = (listOf("$time — $app: $reason") + PanelState.hideLog.value).take(8)
        }
        lastReason = reason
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
