package com.panel2.launcher

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat

class Panel2App : Application() {
    override fun onCreate() {
        super.onCreate()
        // Lets file managers be handed a plain folder path (file://), which many of them need.
        android.os.StrictMode.setVmPolicy(android.os.StrictMode.VmPolicy.Builder().build())
        Prefs.init(this)
        AppRepository.init(this)
        DesktopStore.init(this)
        val s = Prefs.state.value
        Prefs.placeStarterApps(SystemActions.defaultLaunchers(this)) { pkg ->
            DesktopStore.addApp(pkg, s.gridColumns, s.gridRows)
        }
        // The tall top panel covers the top of fullscreen apps, so go back to the slim one once.
        Prefs.once("slimTopPanel") { Prefs.setFlag(Keys.TALL_TOP, false) }
        // ...and back to the tall one now that Setup explains the "tall cutout" trick.
        Prefs.once("tallTopWithCutout") { Prefs.setFlag(Keys.TALL_TOP, true) }
        // Window title bars were too rough; turn them off for anyone who got them on by default.
        Prefs.once("chromeOff") { Prefs.setFlag(Keys.CHROME, false) }
        // Earlier builds could miss Messages; make sure it's on the desktop once.
        Prefs.once("messagesOnDesktop") {
            SystemActions.messagesPackage(this)?.let { DesktopStore.addApp(it, s.gridColumns, s.gridRows) }
        }

        // Keep the app list fresh when apps are installed, updated or removed.
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(this, object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                AppRepository.refresh()
                val replacing = intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)
                if (intent.action == Intent.ACTION_PACKAGE_REMOVED && !replacing) {
                    intent.data?.schemeSpecificPart?.let {
                        PanelState.remove(it)
                        DesktopStore.removeApp(it)
                    }
                }
            }
        }, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }
}
