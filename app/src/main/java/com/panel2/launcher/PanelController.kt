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

    fun launch(pkg: String) = AppRepository.launch(context, pkg)

    /** GNOME 2 behaviour: clicking the active window's button minimises it. */
    fun taskClicked(pkg: String) {
        if (hasService && PanelState.foreground.value == pkg) showDesktop() else launch(pkg)
    }

    fun showDesktop() {
        val done = PanelState.service?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME) == true
        if (!done) start(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME))
    }

    /** Runs after a short delay so the menu has closed first (matters for screenshots). */
    fun global(action: Int) {
        handler.postDelayed({ PanelState.service?.performGlobalAction(action) }, 300)
    }

    fun openDrawer() = start(
        Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_DRAWER, true)
    )

    fun openSettings() = start(Intent(context, SettingsActivity::class.java))

    fun appInfo(pkg: String) = start(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", pkg, null))
    )

    fun settings(action: String) = start(Intent(action), Intent(Settings.ACTION_SETTINGS))
}
