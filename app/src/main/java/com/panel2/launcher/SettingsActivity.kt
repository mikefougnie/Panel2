@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.panel2.launcher

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

class SettingsActivity : ComponentActivity() {
    private var resumeTick by mutableIntStateOf(0)

    private val pickImage = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            lifecycleScope.launch {
                val f = WallpaperGallery.add(this@SettingsActivity, uri)
                if (f != null) {
                    Prefs.setWallpaper("image:${f.name}")
                    resumeTick++
                } else {
                    Toast.makeText(this@SettingsActivity, "Couldn't open that picture", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by Prefs.state.collectAsState()
            Panel2Theme(settings) {
                SettingsScreen(
                    settings = settings,
                    resumeTick = resumeTick,
                    onPickPhoto = { pickImage.launch(arrayOf("image/*")) },
                    onGalleryChanged = { resumeTick++ },
                    onBack = { finish() },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeTick++
    }
}

@Composable
private fun SettingsScreen(
    settings: PanelSettings,
    resumeTick: Int,
    onPickPhoto: () -> Unit,
    onGalleryChanged: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isDefault = remember(resumeTick) { isDefaultLauncher(context) }
    val serviceOn = remember(resumeTick) { isServiceEnabled(context) }
    val trayOn = remember(resumeTick) { Tray.isAccessGranted(context) }
    val usage = remember(resumeTick) { UsageAccess.granted(context) }
    val navMode = remember(resumeTick) { SystemBars.navigationMode(context) }
    val freeform = remember(resumeTick) { Windowing.freeformEnabled(context) }
    val gallery = remember(resumeTick) { WallpaperGallery.list(context) }
    val apps by AppRepository.apps.collectAsState()
    var fmDialog by remember { mutableStateOf(false) }
    var categoriesDialog by remember { mutableStateOf(false) }

    fun open(vararg intents: Intent) = SystemActions.start(context, *intents)
    fun appInfoIntent() = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Panel2 Preferences") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier
                .padding(padding)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // ---------------- Setup ----------------
            item { SectionTitle("Setup") }
            item {
                SetupRow(
                    "Default home app",
                    if (isDefault) "Panel2 is your home screen" else "Choose Panel2 as your home app",
                    isDefault,
                ) { open(Intent(Settings.ACTION_HOME_SETTINGS), Intent(Settings.ACTION_SETTINGS)) }
            }
            item {
                SetupRow(
                    "Taskbar tracking",
                    if (serviceOn) "On: panels stay on screen, window list and Back/Home/Recents work"
                    else "Accessibility › Installed apps › Panel2",
                    serviceOn,
                ) { open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            }
            item {
                SetupRow(
                    "Notification icons",
                    if (trayOn) "On: notifications show in the tray next to the clock"
                    else "Allow Panel2 to read notifications for the tray",
                    trayOn,
                ) { open(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
            }
            item {
                val threeButton = navMode == 0
                SetupRow(
                    "3-button navigation (recommended)",
                    when (navMode) {
                        0 -> "On: apps leave room for the bottom panel"
                        null -> "Settings › Display › Navigation bar › Buttons"
                        else -> "You're using gestures. Switch to Buttons so apps don't go under the bottom panel"
                    },
                    threeButton,
                ) { open(Intent(Settings.ACTION_DISPLAY_SETTINGS)) }
            }
            item {
                val h = computePanelHeights(context, settings)
                val roomy = h.statusBar.value >= h.top.value - 2f
                SetupRow(
                    "Room for the tall top panel",
                    if (roomy) "Done: apps start below the top panel"
                    else "Developer options › Drawing › Simulate a display with a cutout › Tall cutout. " +
                        "This makes Android's status bar taller so apps leave room for the panel",
                    roomy,
                ) { open(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS), Intent(Settings.ACTION_DEVICE_INFO_SETTINGS)) }
            }
            item {
                SetupRow(
                    "Windowed apps (optional)",
                    if (freeform) "Freeform windows are on"
                    else "Developer options › turn on \"Enable freeform windows\" and \"Force activities to be resizable\", then restart the phone",
                    freeform,
                ) { open(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS), Intent(Settings.ACTION_DEVICE_INFO_SETTINGS)) }
            }
            item {
                SetupRow(
                    "Clear closed apps from the window list",
                    if (usage) "On: apps disappear from the window list when you close them"
                    else "Allow Usage access for Panel2 so it can tell when an app is closed",
                    usage,
                ) { open(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
            }
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text("Samsung tips", fontWeight = FontWeight.Bold)
                        Spacer(Modifier.size(4.dp))
                        Text(
                            "• If a Panel2 switch is greyed out, open App info, tap ⋮ and choose \"Allow restricted settings\".\n" +
                                "• Set Battery to \"Unrestricted\" in App info so One UI doesn't stop the panels.\n" +
                                "• Developer options: Settings › About phone › Software information › tap Build number 7 times.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        TextButton(onClick = { open(appInfoIntent()) }) { Text("Open Panel2 App info") }
                    }
                }
            }

            // ---------------- Appearance ----------------
            item { SectionTitle("Appearance") }
            item {
                Column {
                    Label("Theme")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { Prefs.setTheme(mode) },
                                label = { Text(mode.label) },
                            )
                        }
                    }
                }
            }
            item {
                Column {
                    Label("Light theme")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LightStyle.entries.forEach { style ->
                            FilterChip(
                                selected = settings.lightStyle == style,
                                onClick = { Prefs.setLightStyle(style) },
                                label = { Text(style.label) },
                            )
                        }
                    }
                    Label("Dark theme")
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DarkStyle.entries.forEach { style ->
                            FilterChip(
                                selected = settings.darkStyle == style,
                                onClick = { Prefs.setDarkStyle(style) },
                                label = { Text(style.label) },
                            )
                        }
                    }
                }
            }
            item {
                Column {
                    Label("Highlight colour")
                    FilterChip(
                        selected = settings.accent == Accent.AUTO,
                        onClick = { Prefs.setAccent(Accent.AUTO) },
                        label = { Text("Theme default") },
                    )
                    val choices = Accent.entries.filter { it != Accent.AUTO }
                    ColorRow(choices.map { it.argb }, settings.accent.argb) { argb ->
                        choices.firstOrNull { it.argb == argb }?.let { Prefs.setAccent(it) }
                    }
                }
            }
            item {
                Column {
                    Label("Panel opacity: ${(settings.panelOpacity * 100).roundToInt()}%")
                    Slider(value = settings.panelOpacity, onValueChange = { Prefs.setOpacity(it) }, valueRange = 0.4f..1f)
                }
            }

            // ---------------- Desktop Background ----------------
            item { SectionTitle("Desktop Background") }
            item {
                Column {
                    Label("Background")
                    WallpaperPicker(settings, gallery, onPickPhoto, onGalleryChanged)
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onPickPhoto) {
                        Icon(Icons.Filled.Add, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Add Picture…")
                    }
                    OutlinedButton(onClick = {
                        if (!WallpaperGallery.canReadSystemWallpaper()) {
                            Toast.makeText(
                                context,
                                "Allow \"All files access\" for Panel2, then tap Import again",
                                Toast.LENGTH_LONG
                            ).show()
                            if (Build.VERSION.SDK_INT >= 30) {
                                open(
                                    Intent(
                                        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                        Uri.fromParts("package", context.packageName, null)
                                    ),
                                    Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION),
                                )
                            }
                        } else {
                            scope.launch {
                                val added = WallpaperGallery.importSystem(context)
                                if (added.isEmpty()) {
                                    Toast.makeText(context, "Couldn't read the phone's wallpaper", Toast.LENGTH_LONG).show()
                                } else {
                                    Prefs.setWallpaper("image:${added.first().name}")
                                    onGalleryChanged()
                                    Toast.makeText(
                                        context,
                                        "Imported ${added.size} wallpaper${if (added.size > 1) "s (home and lock screen)" else ""}",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        }
                    }) {
                        Icon(Icons.Filled.Download, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Import One UI Wallpaper")
                    }
                }
            }
            item {
                Column {
                    Label("Style (for pictures)")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WallpaperStyle.entries.forEach { style ->
                            FilterChip(
                                selected = settings.wallpaperStyle == style,
                                onClick = { Prefs.setWallpaperStyle(style) },
                                label = { Text(style.label) },
                            )
                        }
                    }
                }
            }
            item {
                Column {
                    Label("Colours (shown behind pictures, or on their own)")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Shading.entries.forEach { sh ->
                            FilterChip(
                                selected = settings.shading == sh,
                                onClick = { Prefs.setShading(sh) },
                                label = { Text(sh.label) },
                            )
                        }
                    }
                    Spacer(Modifier.size(6.dp))
                    Text("First colour", style = MaterialTheme.typography.bodySmall)
                    ColorRow(TangoColors, settings.colorPrimary) { Prefs.setColors(it, settings.colorSecondary) }
                    if (settings.shading != Shading.SOLID) {
                        Spacer(Modifier.size(6.dp))
                        Text("Second colour", style = MaterialTheme.typography.bodySmall)
                        ColorRow(TangoColors, settings.colorSecondary) { Prefs.setColors(settings.colorPrimary, it) }
                    }
                }
            }
            item {
                OutlinedButton(
                    enabled = settings.wallpaper != "system",
                    onClick = {
                        scope.launch {
                            val ok = applyWallpaperToSystem(context, settings)
                            Toast.makeText(
                                context,
                                if (ok) "Set as phone and lock screen wallpaper" else "Couldn't set the wallpaper",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                ) { Text("Also use as phone and lock screen wallpaper") }
            }

            // ---------------- Panels ----------------
            item { SectionTitle("Panels") }
            item {
                SwitchRow("Show panels over other apps", "Needs taskbar tracking", settings.overlayEnabled) {
                    Prefs.setFlag(Keys.OVERLAY, it)
                }
            }
            item {
                SwitchRow(
                    "Replace Android's status and navigation bars",
                    "Panels sit at the very top and bottom of the screen",
                    settings.coverSystemBars
                ) { Prefs.setFlag(Keys.COVER_BARS, it) }
            }
            item {
                SwitchRow(
                    "Match the system bar sizes",
                    "Recommended: apps then fit exactly between the panels",
                    settings.matchBarHeights
                ) { Prefs.setFlag(Keys.MATCH_HEIGHTS, it) }
            }
            item {
                SwitchRow(
                    "Top panel as tall as the bottom panel",
                    "Easier to tap. Turn on the \"Tall cutout\" developer option (see Setup) so apps start below it",
                    settings.tallTopPanel
                ) { Prefs.setFlag(Keys.TALL_TOP, it) }
            }
            if (!settings.matchBarHeights || !settings.coverSystemBars) {
                item {
                    Column {
                        Label("Top panel height: ${settings.topHeight} dp")
                        Slider(
                            value = settings.topHeight.toFloat(),
                            onValueChange = { Prefs.setInt("topHeight", it.roundToInt()) },
                            valueRange = 24f..48f,
                        )
                        Label("Bottom panel height: ${settings.bottomHeight} dp")
                        Slider(
                            value = settings.bottomHeight.toFloat(),
                            onValueChange = { Prefs.setInt("bottomHeight", it.roundToInt()) },
                            valueRange = 32f..64f,
                        )
                    }
                }
            }
            item {
                SwitchRow(
                    "Hide panels when an app goes fullscreen",
                    "Off: panels always stay up. On: they step aside for videos and games",
                    settings.autoHideFullscreen
                ) { Prefs.setFlag(Keys.AUTO_HIDE, it) }
            }
            item { SwitchRow("Hide panels in landscape", null, settings.hideInLandscape) { Prefs.setFlag(Keys.HIDE_LANDSCAPE, it) } }
            item { SwitchRow("Notification icons in the tray", null, settings.showTray) { Prefs.setFlag(Keys.SHOW_TRAY, it) } }
            item { SwitchRow("Wi-Fi, signal, Bluetooth and sound icons", null, settings.showNetwork) { Prefs.setFlag(Keys.SHOW_NETWORK, it) } }
            item { SwitchRow("Battery", null, settings.showBattery) { Prefs.setFlag(Keys.SHOW_BATTERY, it) } }
            item { SwitchRow("Show app names in the window list", "Off: icons only", settings.taskbarLabels) { Prefs.setFlag(Keys.TASKBAR_LABELS, it) } }
            item { SwitchRow("24-hour clock", null, settings.use24h) { Prefs.setFlag(Keys.USE_24H, it) } }
            item { SwitchRow("Show seconds", null, settings.showSeconds) { Prefs.setFlag(Keys.SHOW_SECONDS, it) } }
            item { SwitchRow("Show date in clock", "Takes more room on narrow screens", settings.showDate) { Prefs.setFlag(Keys.SHOW_DATE, it) } }
            item {
                Column {
                    Label("Apps kept in the window list: ${settings.maxTasks}")
                    Slider(
                        value = settings.maxTasks.toFloat(),
                        onValueChange = { Prefs.setMaxTasks(it.roundToInt()) },
                        valueRange = 5f..30f,
                        steps = 24,
                    )
                }
            }

            // ---------------- Desktop ----------------
            item { SectionTitle("Desktop") }
            item {
                Column {
                    Label("Grid: ${settings.gridColumns} columns × ${settings.gridRows} rows")
                    Slider(
                        value = settings.gridColumns.toFloat(),
                        onValueChange = { Prefs.setInt("gridColumns", it.roundToInt()) },
                        valueRange = 2f..10f, steps = 7,
                    )
                    Slider(
                        value = settings.gridRows.toFloat(),
                        onValueChange = { Prefs.setInt("gridRows", it.roundToInt()) },
                        valueRange = 2f..14f, steps = 11,
                    )
                }
            }
            item {
                SwitchRow("Computer, Home Folder and Trash icons", null, settings.showSpecialIcons) { on ->
                    Prefs.setFlag(Keys.SPECIAL_ICONS, on)
                    if (on) {
                        listOf(ItemType.COMPUTER, ItemType.HOME, ItemType.TRASH).forEach {
                            DesktopStore.addSpecial(it, settings.gridColumns, settings.gridRows)
                        }
                    } else {
                        DesktopStore.items.value
                            .filter { it.type == ItemType.COMPUTER || it.type == ItemType.HOME || it.type == ItemType.TRASH }
                            .forEach { DesktopStore.remove(it.id) }
                    }
                }
            }
            item { SwitchRow("Show icon names", null, settings.iconLabels) { Prefs.setFlag(Keys.ICON_LABELS, it) } }
            item {
                Text(
                    "Long-press an empty part of the desktop to add apps or widgets. Long-press an icon or widget to move, resize or remove it.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            // ---------------- Apps & windows ----------------
            item { SectionTitle("Apps and Windows") }
            item {
                SwitchRow(
                    "Open apps in windows",
                    if (freeform) "Like a desktop: apps open in movable windows between the panels"
                    else "Needs freeform windows turned on in Developer options (see Setup)",
                    settings.windowedApps
                ) { Prefs.setFlag(Keys.WINDOWED, it) }
            }
            item {
                SwitchRow(
                    "Panel2 window title bars",
                    "Experimental: Parrot-style coloured close, minimise and maximise on the left of app windows",
                    settings.windowChrome
                ) { Prefs.setFlag(Keys.CHROME, it) }
            }
            item {
                SwitchRow(
                    "Windows fill the space between the panels",
                    "Off: windows open smaller and cascade, like a desktop",
                    settings.fillWorkArea
                ) { Prefs.setFlag(Keys.FILL_AREA, it) }
            }
            item {
                val fm = SystemActions.fileManager(context)
                val fmLabel = fm?.let { p -> apps.firstOrNull { it.pkg == p }?.label ?: p } ?: "None found"
                Card(
                    Modifier
                        .fillMaxWidth()
                        .clickable { fmDialog = true }
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text("File manager", fontWeight = FontWeight.SemiBold)
                        Text(
                            (if (settings.fileManager == null) "Automatic: " else "") + fmLabel,
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (!SystemActions.isInstalled(context, SystemActions.FILE_MANAGER_PLUS)) {
                            Text(
                                "File Manager + isn't installed. Get it from the Play Store to use it here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
            item {
                Card(
                    Modifier
                        .fillMaxWidth()
                        .clickable { categoriesDialog = true }
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text("App categories", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Move apps between Applications menu categories, or make your own",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
            if (settings.hiddenApps.isNotEmpty()) {
                item { Label("Hidden apps (hold a category for 2 seconds to see them in the menu)") }
                items(settings.hiddenApps.toList()) { pkg ->
                    val label = apps.firstOrNull { it.pkg == pkg }?.label ?: pkg
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(label, Modifier.weight(1f))
                        TextButton(onClick = { Prefs.toggleHiddenApp(pkg) }) { Text("Unhide") }
                    }
                }
            }
            if (settings.hiddenIn.isNotEmpty()) {
                item { Label("Panels are hidden in these apps") }
                items(settings.hiddenIn.toList()) { pkg ->
                    val label = apps.firstOrNull { it.pkg == pkg }?.label ?: pkg
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(label, Modifier.weight(1f))
                        TextButton(onClick = { Prefs.toggleHidden(pkg) }) { Text("Show panels") }
                    }
                }
            }

            item { SectionTitle("Troubleshooting") }
            item {
                val log by PanelState.hideLog.collectAsState()
                val windowsInfo by PanelState.windowsDebug.collectAsState()
                var showWindows by remember { mutableStateOf(false) }
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text("Why the panels last hid", fontWeight = FontWeight.SemiBold)
                        Text(
                            if (log.isEmpty()) "Nothing yet. If the panels disappear, come back here and send a screenshot."
                            else log.joinToString("\n"),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        TextButton(onClick = { showWindows = !showWindows }) {
                            Text(if (showWindows) "Hide window details" else "Show window details")
                        }
                        if (showWindows) {
                            Text(
                                windowsInfo.ifBlank { "No window information yet (needs taskbar tracking)." },
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }

            item { HorizontalDivider(Modifier.padding(vertical = 8.dp)) }
            item {
                Text(
                    "Panel2 2.0 — a GNOME 2 style desktop for Android.\n" +
                        "To get Android's own bars back, turn off \"Replace Android's status and navigation bars\" above, " +
                        "or turn off taskbar tracking in Accessibility.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }

    if (categoriesDialog) {
        CategoriesListDialog(settings) { categoriesDialog = false }
    }
    if (fmDialog) {
        FileManagerDialog(settings, apps) { fmDialog = false }
    }
}

@Composable
private fun FileManagerDialog(settings: PanelSettings, apps: List<AppEntry>, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val known = SystemActions.knownFileManagers.toSet()
    val candidates = remember(apps) {
        val fileLike = apps.filter { a ->
            a.pkg in known || a.label.contains("file", true) || a.label.contains("explorer", true)
        }
        fileLike + apps.filterNot { it in fileLike }
    }
    var showAll by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose a File Manager") },
        text = {
            LazyColumn {
                item {
                    Text(
                        "Automatic (File Manager + if installed)",
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                Prefs.setFileManager(null)
                                onDismiss()
                            }
                            .padding(vertical = 10.dp),
                        fontWeight = if (settings.fileManager == null) FontWeight.Bold else FontWeight.Normal,
                    )
                }
                val shown = if (showAll) candidates else candidates.filter {
                    it.pkg in known || it.label.contains("file", true) || it.label.contains("explorer", true)
                }
                items(shown, key = { it.pkg }) { app ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                Prefs.setFileManager(app.pkg)
                                onDismiss()
                            }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Image(app.icon, null, Modifier.size(32.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(
                            app.label,
                            Modifier.weight(1f),
                            fontWeight = if (settings.fileManager == app.pkg) FontWeight.Bold else FontWeight.Normal,
                        )
                    }
                }
                if (!showAll) {
                    item {
                        TextButton(onClick = { showAll = true }) { Text("Show all apps") }
                    }
                }
                if (!SystemActions.isInstalled(context, SystemActions.FILE_MANAGER_PLUS)) {
                    item {
                        TextButton(onClick = {
                            SystemActions.start(
                                context,
                                Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${SystemActions.FILE_MANAGER_PLUS}")),
                                Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("https://play.google.com/store/apps/details?id=${SystemActions.FILE_MANAGER_PLUS}")
                                ),
                            )
                        }) { Text("Get File Manager + from the Play Store") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 8.dp),
    )
}

@Composable
private fun Label(text: String) {
    Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = 6.dp))
}

@Composable
private fun ColorRow(colors: List<Long>, selected: Long, onPick: (Long) -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        colors.forEach { argb ->
            val isSel = argb == selected
            Box(
                Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color(argb))
                    .border(if (isSel) 3.dp else 1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = if (isSel) 1f else 0.3f), CircleShape)
                    .clickable { onPick(argb) },
                contentAlignment = Alignment.Center,
            ) {
                if (isSel) {
                    val light = Color(argb).let { (it.red + it.green + it.blue) / 3f > 0.6f }
                    Icon(Icons.Filled.Check, null, tint = if (light) Color.Black else Color.White)
                }
            }
        }
    }
}

@Composable
private fun SetupRow(title: String, subtitle: String, done: Boolean, onClick: () -> Unit) {
    Card(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (done) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                null,
                tint = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall)
            }
            if (!done) {
                Button(onClick = onClick) { Text("Set up") }
            }
        }
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun WallpaperPicker(
    settings: PanelSettings,
    gallery: List<File>,
    onPickPhoto: () -> Unit,
    onGalleryChanged: () -> Unit,
) {
    val context = LocalContext.current
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        WallThumb("Phone's (live)", settings.wallpaper == "system", { Prefs.setWallpaper("system") }) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Smartphone, null) }
        }
        WallThumb("Colours", settings.wallpaper == "colors", { Prefs.setWallpaper("colors") }) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(colorsBrush(settings)),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Palette, null, tint = Color.White) }
        }
        gallery.forEach { file ->
            val key = "image:${file.name}"
            WallThumb(
                if (file.name.startsWith("phone")) "One UI" else "Picture",
                settings.wallpaper == key,
                { Prefs.setWallpaper(key) },
                onRemove = {
                    WallpaperGallery.remove(context, file.name)
                    if (settings.wallpaper == key) Prefs.setWallpaper("builtin:0")
                    onGalleryChanged()
                },
            ) { PictureThumb(file) }
        }
        BuiltinWallpapers.forEachIndexed { i, w ->
            WallThumb(w.name, settings.wallpaper == "builtin:$i", { Prefs.setWallpaper("builtin:$i") }) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(wallpaperBrush(w))
                )
            }
        }
        WallThumb("Add…", false, onPickPhoto) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Add, "Add a picture") }
        }
    }
}

@Composable
private fun WallThumb(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    onRemove: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(8.dp)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(width = 64.dp, height = 112.dp)
                .clip(shape)
                .border(
                    if (selected) 3.dp else 1.dp,
                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    shape
                )
                .clickable(onClick = onClick)
        ) {
            content()
            if (onRemove != null) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(3.dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .clickable(onClick = onRemove),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.Close, "Remove", Modifier.size(14.dp), tint = Color.White) }
            }
        }
        Text(label, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 4.dp))
    }
}
