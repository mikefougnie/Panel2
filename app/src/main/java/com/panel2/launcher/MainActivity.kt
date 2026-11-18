@file:OptIn(ExperimentalFoundationApi::class)

package com.panel2.launcher

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The home screen: wallpaper, desktop icons, and the panels (when the overlay isn't running). */
class MainActivity : ComponentActivity() {
    companion object {
        const val EXTRA_DRAWER = "open_drawer"
    }

    private var drawerOpen by mutableStateOf(false)
    private var resumeTick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        drawerOpen = intent?.getBooleanExtra(EXTRA_DRAWER, false) == true
        val controller = PanelController(this)
        setContent {
            val settings by Prefs.state.collectAsState()
            Panel2Theme(settings) {
                LauncherScreen(settings, controller, drawerOpen, resumeTick) { drawerOpen = it }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Pressing Home while already home closes the app drawer.
        drawerOpen = intent.getBooleanExtra(EXTRA_DRAWER, false)
    }

    override fun onResume() {
        super.onResume()
        resumeTick++
        if (PanelState.service == null && UsageAccess.granted(this)) {
            PanelState.running.value = UsageAccess.recentApps(this, Prefs.state.value.maxTasks)
        }
    }
}

@Composable
private fun LauncherScreen(
    settings: PanelSettings,
    controller: PanelController,
    drawerOpen: Boolean,
    resumeTick: Int,
    onDrawer: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val serviceOn by PanelState.serviceConnected.collectAsState()
    val needsSetup = remember(resumeTick, serviceOn) {
        !isDefaultLauncher(context) || !isServiceEnabled(context)
    }
    // A launcher should never close on Back.
    BackHandler { if (drawerOpen) onDrawer(false) }

    Box(Modifier.fillMaxSize()) {
        WallpaperBackground(settings)

        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
        ) {
            Spacer(Modifier.height(PanelHeight))
            Desktop(settings, controller, needsSetup, Modifier.weight(1f))
            Spacer(Modifier.height(PanelHeight))
        }

        // When the accessibility overlay is running it draws the panels everywhere,
        // including here, so the home screen doesn't draw its own copy.
        val ownPanels = !(serviceOn && settings.overlayEnabled)
        if (ownPanels) {
            Box(
                Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
            ) {
                BottomPanelHost(controller, {}, Modifier.align(Alignment.BottomCenter))
                TopPanelHost(controller, {}, Modifier.align(Alignment.TopCenter))
            }
        }

        if (drawerOpen) AppDrawer(settings, controller) { onDrawer(false) }
    }
}

@Composable
private fun Desktop(
    settings: PanelSettings,
    controller: PanelController,
    needsSetup: Boolean,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val apps by AppRepository.apps.collectAsState()
    val byPkg = remember(apps) { apps.associateBy { it.pkg } }
    var menuFor by remember { mutableStateOf<AppEntry?>(null) }
    val desktopApps = remember(byPkg, settings.desktop) { settings.desktop.mapNotNull { byPkg[it] } }

    Column(
        modifier
            .fillMaxWidth()
            .padding(8.dp)
    ) {
        if (needsSetup) SetupCard { controller.openSettings() }
        LazyVerticalGrid(columns = GridCells.Adaptive(84.dp), modifier = Modifier.fillMaxSize()) {
            item(key = "home") {
                DesktopIcon("Home Folder", icon = Icons.Filled.Folder) {
                    controller.start(*SystemActions.files(context))
                }
            }
            item(key = "computer") {
                DesktopIcon("Computer", icon = Icons.Filled.Computer) {
                    controller.settings(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)
                }
            }
            items(desktopApps, key = { it.pkg }) { app ->
                DesktopIcon(app.label, image = app.icon, onLongClick = { menuFor = app }) {
                    controller.launch(app.pkg)
                }
            }
        }
    }

    menuFor?.let { app -> AppOptionsDialog(app, settings, controller) { menuFor = null } }
}

@Composable
private fun SetupCard(onClick: () -> Unit) {
    val c = LocalPanelColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(c.menu.copy(alpha = 0.94f))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Info, null, tint = c.highlight)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("Finish setting up Panel2", color = c.menuText, fontWeight = FontWeight.Bold)
            Text(
                "Make it your home screen and turn on taskbar tracking.",
                color = c.dimText, fontSize = 12.sp
            )
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = c.menuText)
    }
}

@Composable
fun DesktopIcon(
    label: String,
    icon: ImageVector? = null,
    image: ImageBitmap? = null,
    textColor: Color = Color.White,
    shadow: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    Column(
        Modifier
            .padding(4.dp)
            .clip(RoundedCornerShape(6.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (image != null) {
            Image(image, null, Modifier.size(48.dp))
        } else if (icon != null) {
            Icon(icon, null, Modifier.size(48.dp), tint = Color(0xFFE6E6E3))
        }
        Spacer(Modifier.height(4.dp))
        Text(
            label,
            color = textColor,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            style = if (shadow) {
                TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.85f), Offset(1f, 1f), 4f))
            } else {
                TextStyle.Default
            },
        )
    }
}

@Composable
private fun AppDrawer(settings: PanelSettings, controller: PanelController, onClose: () -> Unit) {
    val apps by AppRepository.apps.collectAsState()
    var query by remember { mutableStateOf("") }
    var menuFor by remember { mutableStateOf<AppEntry?>(null) }
    val filtered = remember(apps, query) {
        if (query.isBlank()) apps else apps.filter { it.label.contains(query.trim(), ignoreCase = true) }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f)) {
        Column(
            Modifier
                .systemBarsPadding()
                .imePadding()
                .padding(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Search applications") },
                    leadingIcon = { Icon(Icons.Filled.Search, null) },
                    singleLine = true,
                )
                IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Close") }
            }
            Text(
                "Long-press an app to add it to the desktop or panel.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(vertical = 8.dp),
            )
            LazyVerticalGrid(columns = GridCells.Adaptive(80.dp), modifier = Modifier.fillMaxSize()) {
                items(filtered, key = { it.pkg }) { app ->
                    DesktopIcon(
                        app.label,
                        image = app.icon,
                        textColor = MaterialTheme.colorScheme.onSurface,
                        shadow = false,
                        onLongClick = { menuFor = app },
                    ) {
                        controller.launch(app.pkg)
                        onClose()
                    }
                }
            }
        }
    }

    menuFor?.let { app -> AppOptionsDialog(app, settings, controller) { menuFor = null } }
}

@Composable
fun AppOptionsDialog(
    app: AppEntry,
    settings: PanelSettings,
    controller: PanelController,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Image(app.icon, null, Modifier.size(40.dp)) },
        title = { Text(app.label) },
        text = {
            Column {
                DialogOption(if (app.pkg in settings.desktop) "Remove from desktop" else "Add to desktop") {
                    Prefs.toggleDesktop(app.pkg)
                    onDismiss()
                }
                DialogOption(if (app.pkg in settings.pinned) "Remove from top panel" else "Add to top panel") {
                    Prefs.togglePinned(app.pkg)
                    onDismiss()
                }
                DialogOption("App info") {
                    controller.appInfo(app.pkg)
                    onDismiss()
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
private fun DialogOption(text: String, onClick: () -> Unit) {
    Text(
        text,
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        style = MaterialTheme.typography.bodyLarge,
    )
}
