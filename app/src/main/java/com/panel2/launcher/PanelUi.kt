@file:OptIn(ExperimentalFoundationApi::class)

package com.panel2.launcher

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.os.BatteryManager
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Accessibility
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Screenshot
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

val PanelHeight = 34.dp

// ---------------------------------------------------------------------------
// Shared building blocks
// ---------------------------------------------------------------------------

fun Modifier.panelSurface(c: PanelColors, top: Boolean): Modifier =
    this
        .background(Brush.verticalGradient(listOf(c.panelTop, c.panelBottom)))
        .drawBehind {
            val y = if (top) size.height - 0.5f else 0.5f
            drawLine(c.panelEdge, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
        }

/** Tapping empty space around an open menu closes it. */
private fun Modifier.dismissOnTap(onDismiss: () -> Unit): Modifier =
    this.pointerInput(Unit) { detectTapGestures(onTap = { onDismiss() }) }

@Composable
fun MenuBox(
    width: Dp,
    modifier: Modifier = Modifier,
    maxHeight: Dp = 560.dp,
    scroll: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = LocalPanelColors.current
    val shape = RoundedCornerShape(4.dp)
    Column(
        modifier
            .width(width)
            .heightIn(max = maxHeight)
            .shadow(10.dp, shape)
            .background(c.menu, shape)
            .border(1.dp, c.menuBorder, shape)
            .clip(shape)
            // swallow taps on the menu itself so they don't close it
            .pointerInput(Unit) { detectTapGestures(onTap = { }) }
            .then(if (scroll) Modifier.verticalScroll(rememberScrollState()) else Modifier)
            .padding(vertical = 4.dp),
        content = content,
    )
}

@Composable
fun MenuItem(
    text: String,
    icon: ImageVector? = null,
    image: ImageBitmap? = null,
    highlighted: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val c = LocalPanelColors.current
    val fg = if (highlighted) c.highlightText else c.menuText
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (highlighted) c.highlight else Color.Transparent)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            image != null -> Image(image, null, Modifier.size(20.dp))
            icon != null -> Icon(
                icon, null, Modifier.size(20.dp),
                tint = if (highlighted) c.highlightText else c.iconTint
            )
            else -> Spacer(Modifier.size(20.dp))
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text,
            color = fg,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (trailing != null) {
            Spacer(Modifier.width(6.dp))
            trailing()
        }
    }
}

@Composable
fun MenuSeparator() {
    val c = LocalPanelColors.current
    Box(
        Modifier
            .padding(vertical = 4.dp, horizontal = 6.dp)
            .fillMaxWidth()
            .height(1.dp)
            .background(c.menuBorder.copy(alpha = 0.5f))
    )
}

@Composable
private fun MenuHeader(text: String) {
    val c = LocalPanelColors.current
    Text(
        text,
        color = c.menuText,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

data class MenuEntry(val label: String, val icon: ImageVector, val action: () -> Unit)

/** A list of entries; null means a separator. */
@Composable
fun MenuList(entries: List<MenuEntry?>, onDone: () -> Unit) {
    entries.forEach { e ->
        if (e == null) {
            MenuSeparator()
        } else {
            MenuItem(e.label, icon = e.icon) {
                onDone()
                e.action()
            }
        }
    }
}

@Composable
private fun PanelMenuButton(
    text: String,
    active: Boolean,
    icon: ImageVector?,
    onClick: () -> Unit,
    onAnchor: (Float) -> Unit,
) {
    val c = LocalPanelColors.current
    Row(
        Modifier
            .fillMaxHeight()
            .onGloballyPositioned { onAnchor(it.positionInRoot().x) }
            .background(if (active) c.highlight else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                icon, null, Modifier.size(18.dp),
                tint = if (active) c.highlightText else c.iconTint
            )
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text,
            color = if (active) c.highlightText else c.text,
            fontSize = 13.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun PanelIconButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    val c = LocalPanelColors.current
    Box(
        Modifier
            .fillMaxHeight()
            .width(40.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, Modifier.size(20.dp), tint = c.text)
    }
}

@Composable
private fun PanelDivider() {
    val c = LocalPanelColors.current
    Box(
        Modifier
            .padding(vertical = 7.dp)
            .fillMaxHeight()
            .width(1.dp)
            .background(c.panelEdge.copy(alpha = 0.6f))
    )
}

// ---------------------------------------------------------------------------
// Top panel: Applications / Places / System, launchers, battery, clock
// ---------------------------------------------------------------------------

enum class TopMenu { APPS, PLACES, SYSTEM, CLOCK }

/**
 * The top panel plus whichever menu is open. When a menu opens it asks its host to grow to
 * full screen (onExpandedChange) so the menu has room and taps outside it can close it.
 */
@Composable
fun TopPanelHost(
    controller: PanelController,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings by Prefs.state.collectAsState()
    val foreground by PanelState.foreground.collectAsState()
    var open by remember { mutableStateOf<TopMenu?>(null) }
    val anchors = remember { mutableStateMapOf<TopMenu, Float>() }
    val context = LocalContext.current

    LaunchedEffect(open) { onExpandedChange(open != null) }
    LaunchedEffect(foreground) { open = null }
    val close: () -> Unit = { open = null }

    Column(
        modifier
            .fillMaxWidth()
            .then(if (open != null) Modifier.fillMaxHeight() else Modifier)
    ) {
        TopBar(
            settings = settings,
            controller = controller,
            open = open,
            onToggle = { m -> open = if (open == m) null else m },
            onAnchor = { m, x -> if (anchors[m] != x) anchors[m] = x },
        )
        val current = open
        if (current != null) {
            BoxWithConstraints(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .dismissOnTap(close)
            ) {
                val density = LocalDensity.current
                val containerPx = constraints.maxWidth.toFloat()
                fun offsetFor(menuWidth: Dp): IntOffset {
                    val w = with(density) { menuWidth.toPx() }
                    val x = (anchors[current] ?: 0f)
                        .coerceAtMost(containerPx - w)
                        .coerceAtLeast(0f)
                    return IntOffset(x.roundToInt(), 0)
                }
                when (current) {
                    TopMenu.APPS -> ApplicationsMenu(
                        settings, controller, close,
                        Modifier.offset { offsetFor(382.dp) }
                    )
                    TopMenu.PLACES -> MenuBox(230.dp, Modifier.offset { offsetFor(230.dp) }) {
                        MenuList(placesEntries(context, controller), close)
                    }
                    TopMenu.SYSTEM -> MenuBox(250.dp, Modifier.offset { offsetFor(250.dp) }) {
                        MenuList(systemEntries(controller), close)
                    }
                    TopMenu.CLOCK -> ClockMenu(
                        controller, close,
                        Modifier.align(Alignment.TopEnd)
                    )
                }
            }
        }
    }
}

@Composable
private fun TopBar(
    settings: PanelSettings,
    controller: PanelController,
    open: TopMenu?,
    onToggle: (TopMenu) -> Unit,
    onAnchor: (TopMenu, Float) -> Unit,
) {
    val c = LocalPanelColors.current
    val context = LocalContext.current
    val apps by AppRepository.apps.collectAsState()
    val pinned = remember(apps, settings.pinned) {
        val byPkg = apps.associateBy { it.pkg }
        settings.pinned.mapNotNull { byPkg[it] }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .height(PanelHeight)
            .panelSurface(c, top = true),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PanelMenuButton("Applications", open == TopMenu.APPS, Icons.Filled.Apps,
            { onToggle(TopMenu.APPS) }, { onAnchor(TopMenu.APPS, it) })
        PanelMenuButton("Places", open == TopMenu.PLACES, null,
            { onToggle(TopMenu.PLACES) }, { onAnchor(TopMenu.PLACES, it) })
        PanelMenuButton("System", open == TopMenu.SYSTEM, null,
            { onToggle(TopMenu.SYSTEM) }, { onAnchor(TopMenu.SYSTEM, it) })

        // Launcher icons, like GNOME 2's panel launchers. Long-press to remove.
        LazyRow(
            Modifier
                .weight(1f)
                .fillMaxHeight(),
            verticalAlignment = Alignment.CenterVertically,
            contentPadding = PaddingValues(horizontal = 4.dp),
        ) {
            items(pinned, key = { it.pkg }) { app ->
                Box(
                    Modifier
                        .fillMaxHeight()
                        .combinedClickable(
                            onClick = { controller.launch(app.pkg) },
                            onLongClick = {
                                Prefs.togglePinned(app.pkg)
                                Toast.makeText(context, "Removed ${app.label} from the panel", Toast.LENGTH_SHORT).show()
                            },
                        )
                        .padding(horizontal = 5.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(app.icon, app.label, Modifier.size(22.dp))
                }
            }
        }

        if (settings.showBattery) BatteryIndicator()
        PanelMenuButton(clockText(settings), open == TopMenu.CLOCK, null,
            { onToggle(TopMenu.CLOCK) }, { onAnchor(TopMenu.CLOCK, it) })
    }
}

@Composable
private fun clockText(settings: PanelSettings): String {
    val now by produceState(LocalDateTime.now()) {
        while (true) {
            value = LocalDateTime.now()
            delay(1000L - System.currentTimeMillis() % 1000L)
        }
    }
    val pattern = buildString {
        if (settings.showDate) append("EEE MMM d  ")
        append(if (settings.use24h) "HH:mm" else "h:mm")
        if (settings.showSeconds) append(":ss")
        if (!settings.use24h) append(" a")
    }
    val formatter = remember(pattern) { DateTimeFormatter.ofPattern(pattern) }
    return now.format(formatter)
}

@Composable
private fun BatteryIndicator() {
    val c = LocalPanelColors.current
    val context = LocalContext.current
    val battery by produceState(Pair(-1, false)) {
        val bm = context.getSystemService(BatteryManager::class.java)
        while (true) {
            if (bm != null) {
                value = Pair(bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY), bm.isCharging)
            }
            delay(30_000)
        }
    }
    if (battery.first < 0) return
    Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (battery.second) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryFull,
            null, Modifier.size(16.dp), tint = c.text
        )
        Text("${battery.first}%", color = c.text, fontSize = 12.sp)
    }
}

private fun categoryIcon(category: String): ImageVector = when (category) {
    "Accessories" -> Icons.Filled.Build
    "Games" -> Icons.Filled.SportsEsports
    "Graphics" -> Icons.Filled.Image
    "Internet" -> Icons.Filled.Public
    "Office" -> Icons.Filled.Description
    "Sound & Video" -> Icons.Filled.Movie
    "System Tools" -> Icons.Filled.Settings
    "Universal Access" -> Icons.Filled.Accessibility
    else -> Icons.Filled.Apps
}

@Composable
private fun ApplicationsMenu(
    settings: PanelSettings,
    controller: PanelController,
    close: () -> Unit,
    modifier: Modifier,
) {
    val c = LocalPanelColors.current
    val apps by AppRepository.apps.collectAsState()
    val groups = remember(apps) { apps.groupBy { it.category }.toSortedMap() }
    var selected by remember { mutableStateOf<String?>(null) }

    Row(modifier, verticalAlignment = Alignment.Top) {
        MenuBox(170.dp) {
            if (groups.isEmpty()) MenuItem("Loading…") {}
            groups.keys.forEach { category ->
                val isSel = selected == category
                MenuItem(
                    category,
                    icon = categoryIcon(category),
                    highlighted = isSel,
                    trailing = {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight, null,
                            Modifier.size(16.dp),
                            tint = if (isSel) c.highlightText else c.menuText
                        )
                    },
                ) { selected = if (isSel) null else category }
            }
            MenuSeparator()
            MenuItem("All Applications…", icon = Icons.Filled.Search) {
                close()
                controller.openDrawer()
            }
        }

        val list = selected?.let { groups[it] }
        if (list != null) {
            MenuBox(210.dp, Modifier.padding(start = 2.dp), maxHeight = 470.dp, scroll = false) {
                LazyColumn {
                    items(list, key = { it.pkg }) { app ->
                        val isPinned = app.pkg in settings.pinned
                        MenuItem(
                            app.label,
                            image = app.icon,
                            trailing = {
                                Box(
                                    Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .clickable { Prefs.togglePinned(app.pkg) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Filled.PushPin,
                                        if (isPinned) "Unpin from panel" else "Pin to panel",
                                        Modifier.size(16.dp),
                                        tint = if (isPinned) c.highlight else c.menuText.copy(alpha = 0.3f)
                                    )
                                }
                            },
                        ) {
                            close()
                            controller.launch(app.pkg)
                        }
                    }
                }
            }
        }
    }
}

private fun placesEntries(context: Context, controller: PanelController): List<MenuEntry?> = listOf(
    MenuEntry("Home Folder", Icons.Filled.Folder) { controller.start(*SystemActions.files(context)) },
    MenuEntry("Desktop", Icons.Filled.DesktopWindows) { controller.showDesktop() },
    MenuEntry("Documents", Icons.Filled.Description) { controller.start(*SystemActions.folder(context, "Documents")) },
    MenuEntry("Downloads", Icons.Filled.Download) { controller.start(*SystemActions.downloads(context)) },
    MenuEntry("Pictures", Icons.Filled.Image) { controller.start(*SystemActions.gallery(context)) },
    MenuEntry("Music", Icons.Filled.MusicNote) { controller.start(*SystemActions.music(context)) },
    null,
    MenuEntry("Computer", Icons.Filled.Computer) { controller.settings(Settings.ACTION_INTERNAL_STORAGE_SETTINGS) },
    MenuEntry("Network", Icons.Filled.Wifi) { controller.settings(Settings.ACTION_WIRELESS_SETTINGS) },
    null,
    MenuEntry("Search for Apps…", Icons.Filled.Search) { controller.openDrawer() },
)

private fun systemEntries(controller: PanelController): List<MenuEntry?> {
    val list = mutableListOf<MenuEntry?>(
        MenuEntry("Panel Preferences", Icons.Filled.Tune) { controller.openSettings() },
        MenuEntry("Appearance", Icons.Filled.Palette) { controller.openSettings() },
        null,
        MenuEntry("Settings", Icons.Filled.Settings) { controller.settings(Settings.ACTION_SETTINGS) },
        MenuEntry("Wi-Fi", Icons.Filled.Wifi) { controller.settings(Settings.ACTION_WIFI_SETTINGS) },
        MenuEntry("Bluetooth", Icons.Filled.Bluetooth) { controller.settings(Settings.ACTION_BLUETOOTH_SETTINGS) },
        MenuEntry("Display", Icons.Filled.Brightness6) { controller.settings(Settings.ACTION_DISPLAY_SETTINGS) },
        MenuEntry("Sound", Icons.AutoMirrored.Filled.VolumeUp) { controller.settings(Settings.ACTION_SOUND_SETTINGS) },
        MenuEntry("Battery", Icons.Filled.BatteryFull) { controller.settings(Intent.ACTION_POWER_USAGE_SUMMARY) },
        MenuEntry("Storage", Icons.Filled.Storage) { controller.settings(Settings.ACTION_INTERNAL_STORAGE_SETTINGS) },
        MenuEntry("Apps", Icons.Filled.Apps) { controller.settings(Settings.ACTION_APPLICATION_SETTINGS) },
        MenuEntry("About Phone", Icons.Filled.PhoneAndroid) { controller.settings(Settings.ACTION_DEVICE_INFO_SETTINGS) },
    )
    if (controller.hasService) {
        list.add(null)
        list.add(MenuEntry("Notifications", Icons.Filled.Notifications) {
            controller.global(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
        })
        list.add(MenuEntry("Quick Settings", Icons.Filled.Tune) {
            controller.global(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS)
        })
        if (Build.VERSION.SDK_INT >= 28) {
            list.add(MenuEntry("Take Screenshot", Icons.Filled.Screenshot) {
                controller.global(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT)
            })
            list.add(MenuEntry("Lock Screen", Icons.Filled.Lock) {
                controller.global(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
            })
        }
        list.add(MenuEntry("Shut Down…", Icons.Filled.PowerSettingsNew) {
            controller.global(AccessibilityService.GLOBAL_ACTION_POWER_DIALOG)
        })
    }
    return list
}

@Composable
private fun ClockMenu(controller: PanelController, close: () -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    MenuBox(270.dp, modifier) {
        CalendarView()
        MenuSeparator()
        MenuItem("Open Calendar", icon = Icons.Filled.Event) {
            close()
            controller.start(*SystemActions.calendar(context))
        }
        MenuItem("Date & Time Settings", icon = Icons.Filled.Schedule) {
            close()
            controller.settings(Settings.ACTION_DATE_SETTINGS)
        }
    }
}

@Composable
private fun CalendarView() {
    val c = LocalPanelColors.current
    val today = remember { LocalDate.now() }
    var month by remember { mutableStateOf(YearMonth.from(today)) }
    val titleFormat = remember { DateTimeFormatter.ofPattern("MMMM yyyy") }
    val todayFormat = remember { DateTimeFormatter.ofPattern("EEEE, MMMM d") }

    Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
        Text(today.format(todayFormat), color = c.menuText, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous month",
                Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .clickable { month = month.minusMonths(1) },
                tint = c.menuText
            )
            Text(
                month.format(titleFormat),
                Modifier.weight(1f),
                color = c.menuText,
                textAlign = TextAlign.Center,
                fontSize = 13.sp,
            )
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next month",
                Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .clickable { month = month.plusMonths(1) },
                tint = c.menuText
            )
        }
        Row {
            listOf("S", "M", "T", "W", "T", "F", "S").forEach {
                Text(
                    it, Modifier.weight(1f), color = c.dimText,
                    textAlign = TextAlign.Center, fontSize = 11.sp
                )
            }
        }
        val offset = month.atDay(1).dayOfWeek.value % 7 // Sunday first
        val days = month.lengthOfMonth()
        val rows = (offset + days + 6) / 7
        for (r in 0 until rows) {
            Row {
                for (col in 0 until 7) {
                    val day = r * 7 + col - offset + 1
                    Box(
                        Modifier
                            .weight(1f)
                            .height(30.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (day in 1..days) {
                            val isToday = month.atDay(day) == today
                            Box(
                                Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(if (isToday) c.highlight else Color.Transparent),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "$day",
                                    color = if (isToday) c.highlightText else c.menuText,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Bottom panel: show desktop, scrollable window list, all apps
// ---------------------------------------------------------------------------

@Composable
fun BottomPanelHost(
    controller: PanelController,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings by Prefs.state.collectAsState()
    val running by PanelState.running.collectAsState()
    val foreground by PanelState.foreground.collectAsState()
    val serviceOn by PanelState.serviceConnected.collectAsState()
    val apps by AppRepository.apps.collectAsState()
    val byPkg = remember(apps) { apps.associateBy { it.pkg } }
    var menuFor by remember { mutableStateOf<String?>(null) }
    val anchors = remember { mutableStateMapOf<String, Float>() }

    LaunchedEffect(menuFor) { onExpandedChange(menuFor != null) }
    LaunchedEffect(foreground) { menuFor = null }
    val close: () -> Unit = { menuFor = null }

    Column(
        modifier
            .fillMaxWidth()
            .then(if (menuFor != null) Modifier.fillMaxHeight() else Modifier)
    ) {
        val target = menuFor
        if (target != null) {
            BoxWithConstraints(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .dismissOnTap(close)
            ) {
                val density = LocalDensity.current
                val menuWidth = 240.dp
                val w = with(density) { menuWidth.toPx() }
                val x = (anchors[target] ?: 0f)
                    .coerceAtMost(constraints.maxWidth - w)
                    .coerceAtLeast(0f)
                MenuBox(
                    menuWidth,
                    Modifier
                        .align(Alignment.BottomStart)
                        .offset { IntOffset(x.roundToInt(), 0) }
                ) {
                    TaskMenu(target, byPkg[target], settings, foreground, controller, close)
                }
            }
        }
        BottomBar(
            settings = settings,
            running = running,
            foreground = foreground,
            serviceOn = serviceOn,
            byPkg = byPkg,
            controller = controller,
            onLongPress = { menuFor = it },
            onAnchor = { pkg, x -> if (anchors[pkg] != x) anchors[pkg] = x },
        )
    }
}

@Composable
private fun TaskMenu(
    pkg: String,
    app: AppEntry?,
    settings: PanelSettings,
    foreground: String?,
    controller: PanelController,
    close: () -> Unit,
) {
    val hidden = pkg in settings.hiddenIn
    MenuHeader(app?.label ?: pkg)
    MenuSeparator()
    MenuItem(
        if (foreground == pkg && controller.hasService) "Minimize" else "Switch To",
        icon = Icons.Filled.DesktopWindows
    ) {
        close()
        controller.taskClicked(pkg)
    }
    MenuItem(
        if (pkg in settings.pinned) "Remove Launcher from Panel" else "Add Launcher to Panel",
        icon = Icons.Filled.PushPin
    ) {
        close()
        Prefs.togglePinned(pkg)
    }
    MenuItem(
        if (hidden) "Show Panels in This App" else "Hide Panels in This App",
        icon = if (hidden) Icons.Filled.Visibility else Icons.Filled.VisibilityOff
    ) {
        close()
        Prefs.toggleHidden(pkg)
    }
    MenuItem("App Info", icon = Icons.Filled.Info) {
        close()
        controller.appInfo(pkg)
    }
    MenuSeparator()
    MenuItem("Remove from Window List", icon = Icons.Filled.Close) {
        close()
        PanelState.remove(pkg)
    }
}

@Composable
private fun BottomBar(
    settings: PanelSettings,
    running: List<String>,
    foreground: String?,
    serviceOn: Boolean,
    byPkg: Map<String, AppEntry>,
    controller: PanelController,
    onLongPress: (String) -> Unit,
    onAnchor: (String, Float) -> Unit,
) {
    val c = LocalPanelColors.current
    val listState = rememberLazyListState()
    val visible = running.filter { byPkg.containsKey(it) }

    // Keep the active app's button in view.
    LaunchedEffect(foreground, visible.size) {
        val i = visible.indexOf(foreground)
        if (i >= 0) listState.animateScrollToItem(i)
    }

    Row(
        Modifier
            .fillMaxWidth()
            .height(PanelHeight)
            .panelSurface(c, top = false),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PanelIconButton(Icons.Filled.DesktopWindows, "Show desktop") { controller.showDesktop() }
        PanelDivider()
        if (visible.isEmpty()) {
            Text(
                if (serviceOn) "No open apps" else "Turn on taskbar tracking in Panel Preferences",
                Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp),
                color = c.dimText,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        } else {
            LazyRow(
                Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                state = listState,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically,
                contentPadding = PaddingValues(horizontal = 4.dp),
            ) {
                items(visible, key = { it }) { pkg ->
                    val app = byPkg.getValue(pkg)
                    TaskButton(
                        app = app,
                        active = pkg == foreground,
                        showLabel = settings.taskbarLabels,
                        onClick = { controller.taskClicked(pkg) },
                        onLongClick = { onLongPress(pkg) },
                        onAnchor = { onAnchor(pkg, it) },
                    )
                }
            }
        }
        PanelDivider()
        PanelIconButton(Icons.Filled.Apps, "All applications") { controller.openDrawer() }
    }
}

@Composable
private fun TaskButton(
    app: AppEntry,
    active: Boolean,
    showLabel: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onAnchor: (Float) -> Unit,
) {
    val c = LocalPanelColors.current
    val shape = RoundedCornerShape(3.dp)
    Row(
        Modifier
            .height(PanelHeight - 6.dp)
            .then(if (showLabel) Modifier.widthIn(min = 44.dp, max = 160.dp) else Modifier.width(42.dp))
            .onGloballyPositioned { onAnchor(it.positionInRoot().x) }
            .clip(shape)
            .background(if (active) c.buttonActive else c.button)
            .border(1.dp, c.buttonBorder, shape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (showLabel) Arrangement.Start else Arrangement.Center,
    ) {
        Image(app.icon, app.label, Modifier.size(20.dp))
        if (showLabel) {
            Spacer(Modifier.width(6.dp))
            Text(
                app.label,
                color = c.text,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
            )
        }
    }
}
