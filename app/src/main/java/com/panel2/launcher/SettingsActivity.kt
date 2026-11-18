@file:OptIn(ExperimentalMaterial3Api::class)

package com.panel2.launcher

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Smartphone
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
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class SettingsActivity : ComponentActivity() {
    private var resumeTick by mutableIntStateOf(0)

    private val pickImage = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            Prefs.setWallpaper("custom", uri.toString())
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
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isDefault = remember(resumeTick) { isDefaultLauncher(context) }
    val serviceOn = remember(resumeTick) { isServiceEnabled(context) }
    val usage = remember(resumeTick) { UsageAccess.granted(context) }
    val apps by AppRepository.apps.collectAsState()

    fun open(vararg intents: Intent) = SystemActions.start(context, *intents)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Panel2 Preferences") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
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
                    if (isDefault) "Panel2 is your home screen" else "Tap to choose Panel2 as your home app",
                    isDefault,
                ) { open(Intent(Settings.ACTION_HOME_SETTINGS), Intent(Settings.ACTION_SETTINGS)) }
            }
            item {
                SetupRow(
                    "Taskbar tracking",
                    if (serviceOn) "On: panels show over apps and the window list works"
                    else "Settings › Accessibility › Installed apps › Panel2",
                    serviceOn,
                ) { open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            }
            item {
                SetupRow(
                    "Usage access (optional)",
                    "Fills the window list with recent apps if tracking is off",
                    usage,
                ) { open(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
            }
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text("Samsung tips", fontWeight = FontWeight.Bold)
                        Spacer(Modifier.size(4.dp))
                        Text(
                            "If the Panel2 switch in Accessibility is greyed out, open App info, " +
                                "tap ⋮ in the top corner and choose \"Allow restricted settings\", then try again.\n\n" +
                                "Set Battery to \"Unrestricted\" in App info so One UI doesn't stop the panels.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        TextButton(onClick = {
                            open(
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", context.packageName, null)
                                )
                            )
                        }) { Text("Open Panel2 App info") }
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
                    Label("Highlight colour")
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Accent.entries.forEach { accent ->
                            val selected = settings.accent == accent
                            Box(
                                Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color(accent.argb))
                                    .border(
                                        if (selected) 3.dp else 0.dp,
                                        MaterialTheme.colorScheme.onSurface,
                                        CircleShape
                                    )
                                    .clickable { Prefs.setAccent(accent) },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (selected) Icon(Icons.Filled.Check, accent.label, tint = Color.White)
                            }
                        }
                    }
                }
            }
            item {
                Column {
                    Label("Panel opacity: ${(settings.panelOpacity * 100).roundToInt()}%")
                    Slider(
                        value = settings.panelOpacity,
                        onValueChange = { Prefs.setOpacity(it) },
                        valueRange = 0.4f..1f,
                    )
                }
            }
            item {
                Column {
                    Label("Wallpaper")
                    WallpaperPicker(settings, onPickPhoto)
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
                                if (ok) "Wallpaper set for home and lock screen" else "Couldn't set the wallpaper",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                ) { Text("Also use as phone and lock screen wallpaper") }
            }

            // ---------------- Panels ----------------
            item { SectionTitle("Panels") }
            item {
                SwitchRow(
                    "Show panels over other apps",
                    "Needs taskbar tracking turned on",
                    settings.overlayEnabled
                ) { Prefs.setFlag(Keys.OVERLAY, it) }
            }
            item { SwitchRow("Show app names in window list", null, settings.taskbarLabels) { Prefs.setFlag(Keys.TASKBAR_LABELS, it) } }
            item { SwitchRow("24-hour clock", null, settings.use24h) { Prefs.setFlag(Keys.USE_24H, it) } }
            item { SwitchRow("Show seconds", null, settings.showSeconds) { Prefs.setFlag(Keys.SHOW_SECONDS, it) } }
            item { SwitchRow("Show date in clock", "Takes more room on narrow screens", settings.showDate) { Prefs.setFlag(Keys.SHOW_DATE, it) } }
            item { SwitchRow("Show battery", null, settings.showBattery) { Prefs.setFlag(Keys.SHOW_BATTERY, it) } }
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

            item { HorizontalDivider(Modifier.padding(vertical = 8.dp)) }
            item {
                Text(
                    "Panel2 1.0 — a GNOME 2 style home screen.\n" +
                        "Tip: long-press a window list button for more options, and use the pin " +
                        "next to any app in the Applications menu to add it to the top panel.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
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
private fun WallpaperPicker(settings: PanelSettings, onPickPhoto: () -> Unit) {
    val custom = settings.customWallpaper
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        WallThumb("Phone's", settings.wallpaper == "system", { Prefs.setWallpaper("system") }) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Smartphone, null) }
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
        WallThumb(
            "Your photo",
            settings.wallpaper == "custom",
            {
                if (custom != null && settings.wallpaper != "custom") Prefs.setWallpaper("custom")
                else onPickPhoto()
            },
        ) {
            if (custom != null) {
                CustomWallpaper(custom)
            } else {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.Add, "Choose a photo") }
            }
        }
    }
    if (custom != null) {
        TextButton(onClick = onPickPhoto) { Text("Choose a different photo…") }
    }
}

@Composable
private fun WallThumb(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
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
        }
        Text(label, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 4.dp))
    }
}
