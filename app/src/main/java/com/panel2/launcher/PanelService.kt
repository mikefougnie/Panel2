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

    // ----- Parrot-style window title bars -----
    private var chrome: ChromeManager? = null
    private var topExpanded = false
    private var bottomExpanded = false
    private var lastChrome = 0L
    private var chromeJob: kotlinx.coroutines.Job? = null
    private var panelsShown = true

    fun onPanelExpanded(isTop: Boolean, value: Boolean) {
        if (isTop) topExpanded = value else bottomExpanded = value
        chrome?.setSuppressed(!panelsShown || topExpanded || bottomExpanded)
    }

    private fun refreshChrome() {
        if (!Prefs.state.value.windowChrome) {
            chrome?.clear()
            return
        }
        val now = System.currentTimeMillis()
        if (now - lastChrome < 120) {
            if (chromeJob?.isActive != true) {
                chromeJob = scope.launch {
                    delay(130)
                    refreshChrome()
                }
            }
            return
        }
        lastChrome = now
        val list = try { windows } catch (e: Exception) { emptyList<AccessibilityWindowInfo>() }
        val manager = chrome ?: ChromeManager(this).also { chrome = it }
        manager.update(manager.findCaptions(list))
    }

    fun pressChrome(cap: Caption, kind: ChromeButton) {
        val list = try { windows } catch (e: Exception) { emptyList<AccessibilityWindowInfo>() }
        val pressed = chrome?.press(cap, kind, list) == true
        if (kind == ChromeButton.CLOSE) {
            if (pressed) {
                scope.launch {
                    delay(700)
                    checkWindows()
                    if (cap.pkg !in appWindowPkgs) PanelState.remove(cap.pkg)
                    refreshChrome()
                }
            } else {
                closeViaRecents(cap.pkg)
            }
        } else {
            scope.launch {
                delay(400)
                refreshChrome()
            }
        }
    }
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
        if (stopTarget != null && isSettingsPackage(event.packageName?.toString())) stepForceStop()
        if (event.eventType == AccessibilityEvent.TYPE_VIEW_CLICKED) onPossibleWindowClose(event)
        if (closeTarget != null && event.packageName?.toString() in homePackages) tryDismissInRecents()
        val evPkg = event.packageName?.toString()
        if (recentsPkg != null && evPkg == recentsPkg) {
            when (event.eventType) {
                AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED, AccessibilityEvent.TYPE_VIEW_SCROLLED -> scanRecents()
                AccessibilityEvent.TYPE_VIEW_CLICKED -> onRecentsClick(event)
            }
        }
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

    // ----- Close App: taps "Force stop" on the app's App info screen -----

    private var stopTarget: String? = null
    private var stopStage = 0
    private var stopStarted = 0L
    private var stopWasForeground = false

    fun forceStop(pkg: String) {
        stopTarget = pkg
        stopStage = 1
        stopStarted = System.currentTimeMillis()
        stopWasForeground = PanelState.foreground.value == pkg
        PanelState.remove(pkg)
        val intent = Intent(
            android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            android.net.Uri.fromParts("package", pkg, null)
        ).addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_HISTORY or
                Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
        )
        runCatching { startActivity(intent) }.onFailure { stopTarget = null }
        scope.launch {
            // Give up after a few seconds if the buttons never show up.
            delay(7_000)
            if (stopTarget == pkg) finishForceStop(success = false)
        }
    }

    private fun isSettingsPackage(pkg: String?) =
        pkg == "com.android.settings" || pkg == "com.samsung.android.settings"

    private fun clickable(node: android.view.accessibility.AccessibilityNodeInfo?): android.view.accessibility.AccessibilityNodeInfo? {
        var n = node
        while (n != null && !n.isClickable) n = n.parent
        return n
    }

    private fun stepForceStop() {
        val target = stopTarget ?: return
        val root = rootInActiveWindow ?: return
        if (!isSettingsPackage(root.packageName?.toString())) return
        when (stopStage) {
            1 -> {
                val button = root.findAccessibilityNodeInfosByText("Force stop")
                    .firstOrNull { it.text?.toString()?.equals("Force stop", ignoreCase = true) == true }
                    ?: root.findAccessibilityNodeInfosByViewId("com.android.settings:id/force_stop_button").firstOrNull()
                    ?: return
                val target2 = clickable(button) ?: return
                if (!target2.isEnabled || !button.isEnabled) {
                    finishForceStop(success = true) // already stopped
                    return
                }
                if (target2.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK)) stopStage = 2
            }
            2 -> {
                val confirm = root.findAccessibilityNodeInfosByViewId("android:id/button1").firstOrNull()
                    ?: root.findAccessibilityNodeInfosByText("OK").firstOrNull { it.isClickable }
                    ?: root.findAccessibilityNodeInfosByText("Force stop")
                        .firstOrNull { it.isClickable && it.className?.toString()?.contains("Button") == true }
                    ?: return
                if (clickable(confirm)?.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK) == true) {
                    stopStage = 3
                    scope.launch {
                        delay(350)
                        if (stopTarget == target) finishForceStop(success = true)
                    }
                }
            }
        }
    }

    private fun finishForceStop(success: Boolean) {
        val pkg = stopTarget ?: return
        stopTarget = null
        stopStage = 0
        if (success) {
            PanelState.remove(pkg)
            // Leave App info. If the closed app was on screen, go home so it isn't restarted.
            performGlobalAction(if (stopWasForeground) GLOBAL_ACTION_HOME else GLOBAL_ACTION_BACK)
        } else {
            android.widget.Toast.makeText(this, "Couldn't close the app automatically. Tap Force stop.", android.widget.Toast.LENGTH_LONG).show()
        }
    }

    // ----- Recents: notice apps swiped away or "Close all" -----

    private var recentsPkg: String? = null
    private var recentsSeen: Set<String> = emptySet()
    private var recentsFirstScan = true
    private var lastRecentsScan = 0L
    private var pendingRemoval: kotlinx.coroutines.Job? = null

    private fun startRecents(pkg: String) {
        if (recentsPkg == pkg) return
        recentsPkg = pkg
        recentsSeen = emptySet()
        recentsFirstScan = true
        scope.launch {
            delay(400)
            scanRecents()
        }
    }

    private fun endRecents() {
        recentsPkg = null
        pendingRemoval?.cancel()
        pendingRemoval = null
    }

    private fun collectTexts(root: android.view.accessibility.AccessibilityNodeInfo): List<String> {
        val out = ArrayList<String>()
        val queue = ArrayDeque<android.view.accessibility.AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0
        while (queue.isNotEmpty() && visited < 800) {
            val n = queue.removeFirst()
            visited++
            n.text?.toString()?.takeIf { it.isNotBlank() }?.let { out += it }
            n.contentDescription?.toString()?.takeIf { it.isNotBlank() }?.let { out += it }
            for (i in 0 until n.childCount) n.getChild(i)?.let { queue.add(it) }
        }
        return out
    }

    private fun scheduleRemoval(pkgs: Set<String>) {
        if (pkgs.isEmpty()) return
        pendingRemoval?.cancel()
        // Wait a moment: if an app opens instead (you tapped a card), nothing is removed.
        pendingRemoval = scope.launch {
            delay(700)
            if (recentsPkg != null) pkgs.forEach { PanelState.remove(it) }
        }
    }

    private fun scanRecents() {
        val pkg = recentsPkg ?: return
        val now = System.currentTimeMillis()
        if (now - lastRecentsScan < 250) return
        lastRecentsScan = now
        val root = rootInActiveWindow ?: return
        if (root.packageName?.toString() != pkg) return
        val texts = collectTexts(root)
        val running = PanelState.running.value
        val present = running.filter { p ->
            val label = AppRepository.get(p)?.label ?: return@filter false
            texts.any { it.contains(label, ignoreCase = true) }
        }.toSet()
        val emptyRecents = texts.any { it.contains("no recent", ignoreCase = true) }
        if (recentsFirstScan) {
            recentsFirstScan = false
            recentsSeen = present
            // Apps already gone from Recents when it opens were closed some other way.
            if (present.size >= 2 || emptyRecents) scheduleRemoval(running.toSet() - present)
            return
        }
        val gone = recentsSeen - present
        if (gone.isNotEmpty() && (present.isNotEmpty() || emptyRecents)) scheduleRemoval(gone)
        if (present.isNotEmpty()) recentsSeen = present
    }

    // ----- Close App: dismiss its card in Recents, like swiping it away -----

    private var closeTarget: String? = null
    private var closeWasForeground = false
    private var closeTries = 0

    fun closeViaRecents(pkg: String) {
        closeTarget = pkg
        closeWasForeground = PanelState.foreground.value == pkg
        closeTries = 0
        PanelState.remove(pkg)
        performGlobalAction(GLOBAL_ACTION_RECENTS)
        scope.launch {
            // Keep trying while Recents animates in, then give up.
            repeat(12) {
                delay(250)
                if (closeTarget != pkg) return@launch
                tryDismissInRecents()
            }
            if (closeTarget == pkg) {
                closeTarget = null
                performGlobalAction(GLOBAL_ACTION_HOME)
                android.widget.Toast.makeText(
                    this@PanelService, "Couldn't find it in Recents. It may already be closed.",
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun tryDismissInRecents() {
        val pkg = closeTarget ?: return
        val label = AppRepository.get(pkg)?.label ?: return
        val root = rootInActiveWindow ?: return
        if (root.packageName?.toString() !in homePackages) return
        val screen = Rect(0, 0, resources.displayMetrics.widthPixels, resources.displayMetrics.heightPixels)

        // Find the node naming the app, then the card around it.
        val queue = ArrayDeque<android.view.accessibility.AccessibilityNodeInfo>()
        queue.add(root)
        var match: android.view.accessibility.AccessibilityNodeInfo? = null
        var visited = 0
        while (queue.isNotEmpty() && visited < 800 && match == null) {
            val n = queue.removeFirst()
            visited++
            val words = (n.text?.toString().orEmpty() + " " + n.contentDescription?.toString().orEmpty())
            if (words.contains(label, ignoreCase = true)) match = n
            for (i in 0 until n.childCount) n.getChild(i)?.let { queue.add(it) }
        }
        val found = match ?: return

        // 1) The card's own "Close"/"Dismiss" accessibility action.
        var node: android.view.accessibility.AccessibilityNodeInfo? = found
        var depth = 0
        while (node != null && depth < 6) {
            val action = node.actionList.firstOrNull { a ->
                val l = a.label?.toString()?.lowercase().orEmpty()
                a.id == android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction.ACTION_DISMISS.id ||
                    "close" in l || "dismiss" in l || "remove" in l
            }
            if (action != null && node.performAction(action.id)) {
                finishClose()
                return
            }
            node = node.parent
            depth++
        }

        // 2) Otherwise swipe the card up, exactly as you would.
        var card: android.view.accessibility.AccessibilityNodeInfo? = found
        val b = Rect()
        while (card != null) {
            card.getBoundsInScreen(b)
            if (b.width() > screen.width() / 3 && b.height() > screen.height() / 4) break
            card = card.parent
        }
        if (card == null || !Rect.intersects(b, screen) || closeTries > 2) return
        closeTries++
        val cx = b.exactCenterX().coerceIn(10f, screen.width() - 10f)
        val cy = b.exactCenterY().coerceIn(screen.height() * 0.3f, screen.height() * 0.7f)
        val path = android.graphics.Path().apply {
            moveTo(cx, cy)
            lineTo(cx, (cy - screen.height() * 0.55f).coerceAtLeast(5f))
        }
        val gesture = android.accessibilityservice.GestureDescription.Builder()
            .addStroke(android.accessibilityservice.GestureDescription.StrokeDescription(path, 0, 220))
            .build()
        dispatchGesture(gesture, object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: android.accessibilityservice.GestureDescription?) {
                finishClose()
            }
        }, null)
    }

    private fun finishClose() {
        if (closeTarget == null) return
        closeTarget = null
        scope.launch {
            delay(450)
            // Leave Recents: back to the app you were using, or home if you closed that one.
            performGlobalAction(if (closeWasForeground) GLOBAL_ACTION_HOME else GLOBAL_ACTION_BACK)
        }
    }

    // ----- Closing a window with its X: drop it from the window list -----

    private var appWindowPkgs: Set<String> = emptySet()

    private fun onPossibleWindowClose(event: AccessibilityEvent) {
        val words = (event.text.joinToString(" ") + " " + (event.contentDescription ?: "")).trim().lowercase()
        if (words != "close" && words != "close window" && words != "close app") return
        val before = appWindowPkgs
        val clickedPkg = event.packageName?.toString()
        scope.launch {
            delay(700)
            checkWindows()
            val gone = (before - appWindowPkgs).toMutableSet()
            if (clickedPkg != null && clickedPkg in before && clickedPkg !in appWindowPkgs) gone += clickedPkg
            gone.forEach { PanelState.remove(it) }
        }
    }

    private fun onRecentsClick(event: AccessibilityEvent) {
        val words = (event.text.joinToString(" ") + " " + (event.contentDescription ?: "")).lowercase()
        if ("close all" in words || "clear all" in words) {
            PanelState.running.value = emptyList()
        }
    }

    private fun onWindowState(pkg: String, className: String?) {
        if (stopTarget != null && isSettingsPackage(pkg)) return // our own Close App trip
        if (pkg in homePackages && pkg != packageName) startRecents(pkg)
        else if (pkg != "com.android.systemui") endRecents()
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
        refreshChrome()
        appWindowPkgs = list.filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
            .mapNotNull { w -> runCatching { w.root?.packageName?.toString() }.getOrNull() }
            .toSet()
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
        panelsShown = show
        chrome?.setSuppressed(!show || topExpanded || bottomExpanded)
        if (!s.windowChrome) chrome?.clear()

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
        chrome?.destroy()
        chrome = null
        top = null
        bottom = null
        probe = null
        if (PanelState.service === this) PanelState.service = null
        PanelState.serviceConnected.value = false
        PanelState.foreground.value = null
    }
}
