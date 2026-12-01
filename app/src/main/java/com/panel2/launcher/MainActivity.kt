package com.panel2.launcher

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** The home screen: wallpaper, desktop grid, and the panels (when the overlay isn't running). */
class MainActivity : ComponentActivity() {
    companion object {
        const val EXTRA_DRAWER = "open_drawer"
        const val EXTRA_WIDGETS = "open_widgets"
        const val EXTRA_APP_OPTIONS = "app_options"
        private const val REQUEST_CONFIGURE = 4101
    }

    private var drawerOpen by mutableStateOf(false)
    private var pickApp by mutableStateOf(false)
    private var widgetPickerOpen by mutableStateOf(false)
    private var optionsFor by mutableStateOf<String?>(null)
    private var target: Pair<Int, Int>? = null
    private var resumeTick by mutableIntStateOf(0)

    private class PendingWidget(val id: Int, val info: AppWidgetProviderInfo, val near: Pair<Int, Int>?)
    private var pending: PendingWidget? = null

    private val bindLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val p = pending ?: return@registerForActivityResult
        if (result.resultCode == Activity.RESULT_OK) configureOrPlace(p) else cancelPending()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntent(intent)
        val controller = PanelController(this)
        setContent {
            val settings by Prefs.state.collectAsState()
            val config = LocalConfiguration.current
            val heights = remember(settings, config.orientation, config.screenWidthDp) {
                computePanelHeights(this, settings)
            }
            Panel2Theme(settings) {
                CompositionLocalProvider(LocalPanelHeights provides heights) {
                    LauncherScreen(
                        settings = settings,
                        controller = controller,
                        resumeTick = resumeTick,
                        drawerOpen = drawerOpen,
                        pickApp = pickApp,
                        widgetPickerOpen = widgetPickerOpen,
                        target = target,
                        onCloseDrawer = {
                            drawerOpen = false
                            pickApp = false
                        },
                        onCloseWidgets = { widgetPickerOpen = false },
                        onPickApp = { cell ->
                            target = cell
                            pickApp = true
                            drawerOpen = true
                        },
                        onPickWidget = { cell ->
                            target = cell
                            widgetPickerOpen = true
                        },
                        onWidgetChosen = { info ->
                            widgetPickerOpen = false
                            addWidget(info, target)
                        },
                    )
                    val apps by AppRepository.apps.collectAsState()
                    val optionsApp = optionsFor?.let { pkg -> apps.firstOrNull { it.pkg == pkg } }
                    if (optionsApp != null) {
                        AppOptionsDialog(optionsApp, settings, controller, onDismiss = { optionsFor = null })
                    }
                }
            }
        }
        lifecycleScope.launch {
            combine(Prefs.state, PanelState.serviceConnected) { s, on -> s to on }
                .collect { applyBarVisibility() }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        // Pressing Home while already home closes any open drawer.
        drawerOpen = intent?.getBooleanExtra(EXTRA_DRAWER, false) == true
        pickApp = false
        widgetPickerOpen = intent?.getBooleanExtra(EXTRA_WIDGETS, false) == true
        if (widgetPickerOpen) target = null
        optionsFor = intent?.getStringExtra(EXTRA_APP_OPTIONS)
    }

    override fun onStart() {
        super.onStart()
        runCatching { Widgets.host(this).startListening() }
    }

    override fun onStop() {
        super.onStop()
        runCatching { Widgets.host(this).stopListening() }
    }

    override fun onResume() {
        super.onResume()
        resumeTick++
        applyBarVisibility()
        if (PanelState.service == null && UsageAccess.granted(this)) {
            PanelState.running.value = UsageAccess.recentApps(this, Prefs.state.value.maxTasks)
        }
    }

    /** With no overlay running, the home screen hides Android's bars and shows its own panels. */
    private fun applyBarVisibility() {
        val s = Prefs.state.value
        val ownPanels = !(PanelState.service != null && s.overlayEnabled)
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        if (ownPanels && s.coverSystemBars) {
            bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            bars.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            bars.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    // ----- adding widgets -----

    private fun addWidget(info: AppWidgetProviderInfo, near: Pair<Int, Int>?) {
        val host = Widgets.host(this)
        val id = host.allocateAppWidgetId()
        val p = PendingWidget(id, info, near)
        pending = p
        val manager = AppWidgetManager.getInstance(this)
        val bound = runCatching {
            if (Build.VERSION.SDK_INT >= 21) manager.bindAppWidgetIdIfAllowed(id, info.profile, info.provider, null)
            else manager.bindAppWidgetIdIfAllowed(id, info.provider)
        }.getOrDefault(false)
        if (bound) {
            configureOrPlace(p)
        } else {
            val ask = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile)
            try {
                bindLauncher.launch(ask)
            } catch (e: Exception) {
                cancelPending()
            }
        }
    }

    private fun configureOrPlace(p: PendingWidget) {
        if (p.info.configure != null) {
            try {
                Widgets.host(this).startAppWidgetConfigureActivityForResult(this, p.id, 0, REQUEST_CONFIGURE, null)
                return
            } catch (e: Exception) {
                // Some widgets don't let launchers open their setup screen; place it anyway.
            }
        }
        place(p)
    }

    @Deprecated("Needed for widget configuration results")
    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_CONFIGURE) {
            val p = pending ?: return
            if (resultCode == Activity.RESULT_OK) place(p) else cancelPending()
        }
    }

    private fun place(p: PendingWidget) {
        val s = Prefs.state.value
        val (w, h) = widgetSpan(p.info)
        val ok = DesktopStore.addWidget(p.id, w, h, s.gridColumns, s.gridRows, p.near)
        if (!ok) {
            Toast.makeText(this, "There's no room on the desktop for that widget", Toast.LENGTH_LONG).show()
            runCatching { Widgets.host(this).deleteAppWidgetId(p.id) }
        }
        pending = null
    }

    private fun cancelPending() {
        pending?.let { runCatching { Widgets.host(this).deleteAppWidgetId(it.id) } }
        pending = null
    }
}

@Composable
private fun LauncherScreen(
    settings: PanelSettings,
    controller: PanelController,
    resumeTick: Int,
    drawerOpen: Boolean,
    pickApp: Boolean,
    widgetPickerOpen: Boolean,
    target: Pair<Int, Int>?,
    onCloseDrawer: () -> Unit,
    onCloseWidgets: () -> Unit,
    onPickApp: (Pair<Int, Int>?) -> Unit,
    onPickWidget: (Pair<Int, Int>?) -> Unit,
    onWidgetChosen: (AppWidgetProviderInfo) -> Unit,
) {
    val context = LocalContext.current
    val heights = LocalPanelHeights.current
    val serviceOn by PanelState.serviceConnected.collectAsState()
    val trayOn by Tray.connected.collectAsState()
    val needsSetup = remember(resumeTick, serviceOn, trayOn) {
        !isDefaultLauncher(context) || !isServiceEnabled(context) || !Tray.isAccessGranted(context)
    }
    BackHandler {
        when {
            widgetPickerOpen -> onCloseWidgets()
            drawerOpen -> onCloseDrawer()
        }
    }

    val edge = if (settings.coverSystemBars) Modifier else Modifier.systemBarsPadding()
    Box(Modifier.fillMaxSize()) {
        WallpaperBackground(settings)

        Column(
            Modifier
                .fillMaxSize()
                .then(edge)
                .padding(top = heights.top, bottom = heights.bottom)
        ) {
            DesktopGrid(settings, controller, needsSetup, onPickApp, onPickWidget, Modifier.fillMaxSize())
        }

        // When the overlay is running it draws the panels everywhere, including here.
        val ownPanels = !(serviceOn && settings.overlayEnabled)
        if (ownPanels) {
            Box(
                Modifier
                    .fillMaxSize()
                    .then(edge)
            ) {
                BottomPanelHost(controller, {}, Modifier.align(Alignment.BottomCenter))
                TopPanelHost(controller, {}, Modifier.align(Alignment.TopCenter))
            }
        }

        if (drawerOpen) AppDrawer(settings, controller, target, pickApp, onCloseDrawer)
        if (widgetPickerOpen) WidgetPicker(onWidgetChosen, onCloseWidgets)
    }
}
