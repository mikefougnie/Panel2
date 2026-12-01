package com.panel2.launcher

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings

/** Actions the panels can perform, from either the home screen or the overlay service. */
class PanelController(private val context: Context) {
    private val handler = Handler(Looper.getMainLooper())

    val hasService: Boolean get() = PanelState.service != null

    fun start(vararg intents: Intent) = SystemActions.start(context, *intents)

    fun launch(pkg: String, windowed: Boolean? = null) = AppRepository.launch(context, pkg, windowed)

    /** GNOME 2 behaviour: clicking the active window's button minimises it. */
    fun taskClicked(pkg: String) {
        if (hasService && PanelState.foreground.value == pkg) showDesktop() else launch(pkg)
    }

    fun showDesktop() = home()

    fun home() {
        val done = PanelState.service?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME) == true
        if (!done) start(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME))
    }

    fun back() {
        if (PanelState.service?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK) != true) {
            needsService()
        }
    }

    fun recents() {
        if (PanelState.service?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_RECENTS) != true) {
            needsService()
        }
    }

    private fun needsService() {
        android.widget.Toast.makeText(
            context, "Turn on taskbar tracking in Panel2 Preferences for this button",
            android.widget.Toast.LENGTH_SHORT
        ).show()
    }

    /** Opens Android's quick settings shade. False if taskbar tracking is off. */
    fun quickSettings(): Boolean =
        PanelState.service?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS) == true

    /** Runs after a short delay so the menu has closed first (matters for screenshots). */
    fun global(action: Int) {
        handler.postDelayed({ PanelState.service?.performGlobalAction(action) }, 300)
    }

    fun openDrawer() = start(
        Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_DRAWER, true)
    )

    fun openWidgetPicker() = start(
        Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_WIDGETS, true)
    )

    fun openFolder(name: String) = SystemActions.openFolder(context, name)

    fun openAppOptions(pkg: String) = start(
        Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_APP_OPTIONS, pkg)
    )

    /** Closes an app the normal way: dismisses it from Recents, like swiping it away. */
    fun closeApp(pkg: String) {
        val service = PanelState.service
        if (service != null) service.closeViaRecents(pkg) else PanelState.remove(pkg)
    }

    /** Force-stops an app (through its App info screen) and takes it off the window list. */
    fun forceStop(pkg: String) {
        val service = PanelState.service
        if (service != null) service.forceStop(pkg) else appInfo(pkg)
    }

    fun openSettings() = start(Intent(context, SettingsActivity::class.java))

    fun appInfo(pkg: String) = start(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", pkg, null))
    )

    fun settings(action: String) = start(Intent(action), Intent(Settings.ACTION_SETTINGS))
}
