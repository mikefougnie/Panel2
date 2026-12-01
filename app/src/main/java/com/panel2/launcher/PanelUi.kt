@file:OptIn(ExperimentalFoundationApi::class)

package com.panel2.launcher

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Build
import android.provider.Settings
import android.text.format.DateUtils
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AirplanemodeActive
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.DeveloperMode
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PictureInPicture
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Screenshot
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.ViewStream
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

// ---------------------------------------------------------------------------
// Clearlooks-style building blocks
// ---------------------------------------------------------------------------

fun Modifier.panelSurface(c: PanelColors, top: Boolean): Modifier =
    this
        .background(Brush.verticalGradient(listOf(c.panelTop, c.panelBottom)))
        .drawBehind {
            val px = 1.dp.toPx()
            // bevel highlight along the inner edge, dark line along the outer edge
            val hlY = if (top) px / 2 else px * 1.5f
            drawLine(c.panelHighlight, Offset(0f, hlY), Offset(size.width, hlY), px)
            val edgeY = if (top) size.height - px / 2 else px / 2
            drawLine(c.panelEdge, Offset(0f, edgeY), Offset(size.width, edgeY), px)
        }

fun Modifier.gnomeButton(c: PanelColors, pressed: Boolean, shape: Shape = RoundedCornerShape(3.dp)): Modifier =
    this
        .clip(shape)
        .background(
            Brush.verticalGradient(
                if (pressed) listOf(c.buttonActiveTop, c.buttonActiveBottom) else listOf(c.buttonTop, c.buttonBottom)
            ),
            shape
        )
        .border(1.dp, c.buttonBorder, shape)

fun Modifier.gnomeHighlight(c: PanelColors, shape: Shape = RoundedCornerShape(2.dp)): Modifier =
    this
        .clip(shape)
        .background(Brush.verticalGradient(listOf(c.highlightTop, c.highlight)), shape)
        .border(1.dp, c.highlightBorder, shape)

/** Tapping empty space around an open menu closes it. */
private fun Modifier.dismissOnTap(onDismiss: () -> Unit): Modifier =
    this.pointerInput(Unit) { detectTapGestures(onTap = { onDismiss() }) }

@Composable
private fun panelFontSize(height: Dp): TextUnit {
    val narrow = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 420
    // Text stays at its normal size even when the panel is made taller.
    return (height.value * if (narrow) 0.39f else 0.42f).coerceIn(11f, if (narrow) 12.5f else 13f).sp
}

// ---------------------------------------------------------------------------
// Menus
// ---------------------------------------------------------------------------

sealed class MenuNode

class MenuAction(
    val label: String,
    val icon: ImageVector? = null,
    val iconRes: Int? = null,
    val image: ImageBitmap? = null,
    val pinPkg: String? = null,
    /** Set for apps: long-press opens the app's options inside the menu. */
    val appPkg: String? = null,
    val dimmed: Boolean = false,
    val onLongClick: (() -> Unit)? = null,
    val action: () -> Unit,
) : MenuNode()

class SubMenu(
    val label: String,
    val icon: ImageVector? = null,
    val iconRes: Int? = null,
    val children: List<MenuNode>,
    /** Shown only after holding the category for 2 seconds. */
    val hiddenChildren: List<MenuNode> = emptyList(),
) : MenuNode()

object MenuSep : MenuNode()

/** How tall a menu may grow: the space between the two panels, set by the panel hosts. */
val LocalMenuMaxHeight = androidx.compose.runtime.staticCompositionLocalOf { 560.dp }

/** GNOME-style scroll arrow at the top or bottom of a long menu. Tap or hold to scroll. */
@Composable
fun MenuScrollArrow(up: Boolean, state: androidx.compose.foundation.gestures.ScrollableState) {
    val c = LocalPanelColors.current
    val scope = rememberCoroutineScope()
    Box(
        Modifier
            .fillMaxWidth()
            .height(24.dp)
            .background(c.menuBorder.copy(alpha = 0.15f))
            .pointerInput(up) {
                detectTapGestures(onPress = {
                    val job = scope.launch {
                        state.animateScrollBy(if (up) -size.height * 4f else size.height * 4f)
                        while (true) {
                            state.scrollBy(if (up) -18f else 18f)
                            delay(16)
                        }
                    }
                    tryAwaitRelease()
                    job.cancel()
                })
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (up) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
            if (up) "Scroll up" else "Scroll down",
            Modifier.size(20.dp),
            tint = c.menuText,
        )
    }
}

@Composable
fun MenuBox(
    width: Dp,
    modifier: Modifier = Modifier,
    maxHeight: Dp = LocalMenuMaxHeight.current,
    scroll: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = LocalPanelColors.current
    val shape = RoundedCornerShape(3.dp)
    Column(
        modifier
            .width(width)
            .heightIn(max = maxHeight)
            .shadow(10.dp, shape)
            .background(c.menu, shape)
            .border(1.dp, c.menuBorder, shape)
            .clip(shape)
            .pointerInput(Unit) { detectTapGestures(onTap = { }) },
    ) {
        if (scroll) {
            val state = rememberScrollState()
            if (state.canScrollBackward) MenuScrollArrow(up = true, state = state)
            Column(
                Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(state)
                    .padding(3.dp),
                content = content,
            )
            if (state.canScrollForward) MenuScrollArrow(up = false, state = state)
        } else {
            Column(Modifier.padding(3.dp), content = content)
        }
    }
}

/** A long list inside a menu, with scroll arrows when it doesn't fit. */
@Composable
fun ColumnScope.ScrollingMenuList(content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    val state = rememberLazyListState()
    if (state.canScrollBackward) MenuScrollArrow(up = true, state = state)
    LazyColumn(Modifier.weight(1f, fill = false), state = state, content = content)
    if (state.canScrollForward) MenuScrollArrow(up = false, state = state)
}

@Composable
fun MenuItem(
    text: String,
    icon: ImageVector? = null,
    iconRes: Int? = null,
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
            .then(if (highlighted) Modifier.gnomeHighlight(c) else Modifier)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            image != null -> Image(image, null, Modifier.size(20.dp))
            iconRes != null -> Image(painterResource(iconRes), null, Modifier.size(20.dp))
            icon != null -> Icon(icon, null, Modifier.size(20.dp), tint = if (highlighted) c.highlightText else c.iconTint)
            else -> Spacer(Modifier.size(20.dp))
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text,
            color = fg,
            fontSize = 13.sp,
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
            .padding(vertical = 3.dp, horizontal = 4.dp)
            .fillMaxWidth()
            .height(1.dp)
            .background(c.menuBorder.copy(alpha = 0.45f))
    )
}

@Composable
fun MenuHeader(text: String) {
    val c = LocalPanelColors.current
    Text(
        text,
        color = c.menuText,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
    )
}

@Composable
private fun PinToggle(pkg: String) {
    val c = LocalPanelColors.current
    val s by Prefs.state.collectAsState()
    val pinned = pkg in s.pinned
    Box(
        Modifier
            .size(26.dp)
            .clip(CircleShape)
            .clickable { Prefs.togglePinned(pkg) },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Filled.PushPin,
            if (pinned) "Unpin from menu" else "Pin to top of menu",
            Modifier.size(15.dp),
            tint = if (pinned) c.highlight else c.menuText.copy(alpha = 0.28f)
        )
    }
}

@Composable
private fun MenuNodeRow(
    node: MenuNode,
    highlighted: Boolean,
    onSub: (SubMenu, Boolean) -> Unit,
    onAppOptions: (MenuAction) -> Unit,
    close: () -> Unit,
) {
    val c = LocalPanelColors.current
    when (node) {
        is MenuSep -> MenuSeparator()
        is SubMenu -> {
            val fg = if (highlighted) c.highlightText else c.menuText
            val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
            Row(
                Modifier
                    .fillMaxWidth()
                    .then(if (highlighted) Modifier.gnomeHighlight(c) else Modifier)
                    .pointerInput(node) {
                        coroutineScope {
                            detectTapGestures(
                                onPress = {
                                    // Hold for 2 seconds to reveal hidden apps in this category.
                                    val reveal = launch {
                                        delay(2_000)
                                        haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                        onSub(node, true)
                                    }
                                    val released = tryAwaitRelease()
                                    if (reveal.isActive) {
                                        reveal.cancel()
                                        if (released) onSub(node, false)
                                    }
                                },
                            )
                        }
                    }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                when {
                    node.iconRes != null -> Image(painterResource(node.iconRes), null, Modifier.size(20.dp))
                    node.icon != null -> Icon(node.icon, null, Modifier.size(20.dp), tint = if (highlighted) c.highlightText else c.iconTint)
                    else -> Spacer(Modifier.size(20.dp))
                }
                Spacer(Modifier.width(10.dp))
                Text(node.label, color = fg, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(16.dp), tint = fg)
            }
        }
        is MenuAction -> {
            val pkg = node.pinPkg
            val trailing: (@Composable () -> Unit)? = if (pkg != null) {
                { PinToggle(pkg) }
            } else {
                null
            }
            val longClick = node.onLongClick
            Box(Modifier.then(if (node.dimmed) Modifier.background(c.menuBorder.copy(alpha = 0.12f)) else Modifier)) {
                MenuItem(
                    node.label,
                    icon = node.icon,
                    iconRes = node.iconRes,
                    image = node.image,
                    trailing = trailing,
                    onLongClick = when {
                        node.appPkg != null -> { { onAppOptions(node) } }
                        longClick != null -> {
                            {
                                close()
                                longClick()
                            }
                        }
                        else -> null
                    },
                ) {
                    close()
                    node.action()
                }
            }
        }
    }
}

/** Options for an app, shown inside the Applications menu after a long-press. */
@Composable
private fun AppContextMenu(
    pkg: String,
    controller: PanelController,
    onBack: () -> Unit,
    close: () -> Unit,
) {
    val context = LocalContext.current
    val s by Prefs.state.collectAsState()
    val desktop by DesktopStore.items.collectAsState()
    val app = AppRepository.get(pkg)
    var mode by remember(pkg) { mutableStateOf(0) } // 0 options, 1 categories, 2 folders
    val onDesktop = desktop.any { it.type == ItemType.APP && it.pkg == pkg }
    val folders = desktop.filter { it.type == ItemType.FOLDER }

    MenuItem("‹ Back", icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft) { if (mode == 0) onBack() else mode = 0 }
    MenuHeader(app?.label ?: pkg)
    MenuSeparator()
    when (mode) {
        0 -> {
            MenuItem("Open", icon = Icons.Filled.Apps) {
                close()
                controller.launch(pkg)
            }
            MenuItem("Open in a Window", icon = Icons.Filled.PictureInPicture) {
                close()
                controller.launch(pkg, windowed = true)
            }
            MenuSeparator()
            MenuItem(if (onDesktop) "Remove from Desktop" else "Add to Desktop", icon = Icons.Filled.DesktopWindows) {
                if (onDesktop) DesktopStore.removeApp(pkg)
                else if (!DesktopStore.addApp(pkg, s.gridColumns, s.gridRows)) {
                    Toast.makeText(context, "The desktop is full", Toast.LENGTH_SHORT).show()
                }
                close()
            }
            if (folders.isNotEmpty()) {
                MenuItem("Add to Folder ›", iconRes = R.drawable.ic_tango_folder) { mode = 2 }
            }
            MenuItem("Move to Category ›", icon = Icons.Filled.Category) { mode = 1 }
            MenuItem(if (pkg in s.pinned) "Unpin from Menu" else "Pin to Top of Menu", icon = Icons.Filled.PushPin) {
                Prefs.togglePinned(pkg)
                close()
            }
            MenuItem(
                if (pkg in s.hiddenApps) "Unhide App" else "Hide App",
                icon = if (pkg in s.hiddenApps) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
            ) {
                val hiding = pkg !in s.hiddenApps
                Prefs.toggleHiddenApp(pkg)
                if (hiding) {
                    Toast.makeText(context, "Hidden. Hold its category for 2 seconds to see it.", Toast.LENGTH_LONG).show()
                }
                close()
            }
            MenuItem("App Info", icon = Icons.Filled.Info) {
                close()
                controller.appInfo(pkg)
            }
        }
        1 -> {
            val current = app?.let { s.categoryOf(it) }
            s.allCategories().forEach { cat ->
                MenuItem(cat, icon = categoryIcon(cat), highlighted = cat == current) {
                    Prefs.setCategory(pkg, cat)
                    close()
                }
            }
            MenuSeparator()
            MenuItem("New Category…", icon = Icons.Filled.Category) {
                close()
                controller.openAppOptions(pkg)
            }
            if (s.categoryOverrides.containsKey(pkg)) {
                MenuItem("Reset to Automatic", icon = Icons.Filled.Close) {
                    Prefs.setCategory(pkg, null)
                    close()
                }
            }
        }
        2 -> {
            folders.forEach { f ->
                MenuItem(f.name ?: "Folder", iconRes = R.drawable.ic_tango_folder) {
                    DesktopStore.addToFolder(f.id, pkg)
                    Toast.makeText(context, "Added to ${f.name ?: "folder"}", Toast.LENGTH_SHORT).show()
                    close()
                }
            }
        }
    }
}

/** A GNOME-style menu: the first column, plus one level of submenu opening to the right. */
@Composable
fun CascadeMenu(
    nodes: List<MenuNode>,
    close: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 185.dp,
    subWidth: Dp = 215.dp,
    controller: PanelController? = null,
) {
    var open by remember { mutableStateOf<SubMenu?>(null) }
    var showHidden by remember { mutableStateOf(false) }
    var optionsFor by remember { mutableStateOf<String?>(null) }
    val onSub: (SubMenu, Boolean) -> Unit = { sub, reveal ->
        optionsFor = null
        if (reveal) {
            open = sub
            showHidden = true
        } else {
            open = if (open === sub && !showHidden) null else sub
            showHidden = false
        }
    }
    val onAppOptions: (MenuAction) -> Unit = { a -> optionsFor = a.appPkg }
    Row(modifier, verticalAlignment = Alignment.Top) {
        MenuBox(width) {
            nodes.forEach { node -> MenuNodeRow(node, node === open, onSub, onAppOptions, close) }
        }
        val sub = open
        val optPkg = optionsFor
        if (optPkg != null && controller != null) {
            MenuBox(subWidth, Modifier.padding(start = 2.dp)) {
                AppContextMenu(optPkg, controller, onBack = { optionsFor = null }, close = close)
            }
        } else if (sub != null) {
            MenuBox(subWidth, Modifier.padding(start = 2.dp), scroll = false) {
                ScrollingMenuList {
                    if (showHidden) {
                        item { MenuHeader(if (sub.hiddenChildren.isEmpty()) "No hidden apps here" else "Hidden apps") }
                        items(sub.hiddenChildren) { child -> MenuNodeRow(child, false, onSub, onAppOptions, close) }
                        item { MenuSeparator() }
                    }
                    items(sub.children) { child -> MenuNodeRow(child, false, onSub, onAppOptions, close) }
                }
            }
        }
    }
}

@Composable
private fun PanelMenuButton(
    text: String?,
    active: Boolean,
    height: Dp,
    iconRes: Int? = null,
    onClick: () -> Unit,
    onAnchor: (Float) -> Unit,
) {
    val c = LocalPanelColors.current
    Row(
        Modifier
            .fillMaxHeight()
            .onGloballyPositioned { onAnchor(it.positionInRoot().x) }
            .padding(vertical = 2.dp)
            .then(if (active) Modifier.gnomeHighlight(c, RoundedCornerShape(3.dp)) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (iconRes != null) {
            Image(painterResource(iconRes), null, Modifier.size((height.value * 0.62f).coerceIn(16f, 24f).dp))
            if (text != null) Spacer(Modifier.width(4.dp))
        }
        if (text != null) {
            Text(
                text,
                color = if (active) c.highlightText else c.text,
                fontSize = panelFontSize(height),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun PanelDivider() {
    val c = LocalPanelColors.current
    Row(Modifier.padding(vertical = 6.dp, horizontal = 2.dp).fillMaxHeight()) {
        Box(Modifier.fillMaxHeight().width(1.dp).background(c.panelEdge.copy(alpha = 0.55f)))
        Box(Modifier.fillMaxHeight().width(1.dp).background(c.panelHighlight))
    }
}

// ---------------------------------------------------------------------------
// Top panel
// ---------------------------------------------------------------------------

enum class TopMenu { APPS, PLACES, SYSTEM, TRAY, CLOCK }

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
            onSwipeDown = {
                open = null
                if (!controller.quickSettings()) open = TopMenu.TRAY
            },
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
                val usable = (maxHeight - LocalPanelHeights.current.bottom - 4.dp).coerceAtLeast(160.dp)
                fun offsetFor(menuWidth: Dp): IntOffset {
                    val w = with(density) { menuWidth.toPx() }
                    val x = (anchors[current] ?: 0f).coerceAtMost(containerPx - w).coerceAtLeast(0f)
                    return IntOffset(x.roundToInt(), 0)
                }
                CompositionLocalProvider(LocalMenuMaxHeight provides usable) {
                when (current) {
                    TopMenu.APPS -> CascadeMenu(
                        applicationsNodes(context, controller), close,
                        Modifier.offset { offsetFor(402.dp) },
                        controller = controller,
                    )
                    TopMenu.PLACES -> CascadeMenu(
                        placesNodes(context, controller), close,
                        Modifier.offset { offsetFor(200.dp) }, width = 200.dp
                    )
                    TopMenu.SYSTEM -> CascadeMenu(
                        systemNodes(controller), close,
                        Modifier.offset { offsetFor(402.dp) }
                    )
                    TopMenu.TRAY -> if (maxWidth < 600.dp) {
                        // Phones: a full-width notification list, like pulling down the shade.
                        TrayMenu(controller, close, Modifier, maxWidth)
                    } else {
                        TrayMenu(controller, close, Modifier.offset { offsetFor(340.dp) }, 340.dp)
                    }
                    TopMenu.CLOCK -> ClockMenu(controller, close, Modifier.align(Alignment.TopEnd))
                }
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
    onSwipeDown: () -> Unit,
    onToggle: (TopMenu) -> Unit,
    onAnchor: (TopMenu, Float) -> Unit,
) {
    val c = LocalPanelColors.current
    val h = LocalPanelHeights.current
    val context = LocalContext.current
    val density = LocalDensity.current
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(h.top)
            .panelSurface(c, top = true)
            .pointerInput(Unit) {
                // Swipe down on the panel = pull down Android's quick settings.
                val threshold = with(density) { 18.dp.toPx() }
                var dragged = 0f
                detectVerticalDragGestures(
                    onDragStart = { dragged = 0f },
                    onVerticalDrag = { _, dy ->
                        dragged += dy
                        if (dragged > threshold) {
                            dragged = Float.NEGATIVE_INFINITY
                            onSwipeDown()
                        }
                    },
                )
            }
    ) {
        val compact = maxWidth < 480.dp
        // Clock and status icons are measured first so they always fit. Menus go left of any
        // camera notch (moving to just right of it if there isn't room); notification icons get
        // whatever space is left.
        val notchStart = h.notchStartPx
        val notchEnd = h.notchEndPx
        androidx.compose.ui.layout.Layout(
            modifier = Modifier.fillMaxSize(),
            content = {
                PanelMenuButton(
                    "Applications", open == TopMenu.APPS, h.top,
                    onClick = { onToggle(TopMenu.APPS) }, onAnchor = { onAnchor(TopMenu.APPS, it) },
                )
                PanelMenuButton(
                    "Places", open == TopMenu.PLACES, h.top,
                    onClick = { onToggle(TopMenu.PLACES) }, onAnchor = { onAnchor(TopMenu.PLACES, it) },
                )
                PanelMenuButton(
                    "System", open == TopMenu.SYSTEM, h.top,
                    onClick = { onToggle(TopMenu.SYSTEM) }, onAnchor = { onAnchor(TopMenu.SYSTEM, it) },
                )
                BoxWithConstraints(Modifier.fillMaxHeight(), contentAlignment = Alignment.CenterEnd) {
                    if (settings.showTray) {
                        val room = ((maxWidth - 30.dp) / 19.dp).toInt().coerceIn(0, 8)
                        if (maxWidth > 24.dp) {
                            TrayIcons(room, open == TopMenu.TRAY, { onToggle(TopMenu.TRAY) }, { onAnchor(TopMenu.TRAY, it) })
                        }
                    }
                }
                Row(Modifier.fillMaxHeight(), verticalAlignment = Alignment.CenterVertically) {
                    if (settings.showNetwork) NetworkIndicators(controller)
                    if (settings.showBattery) BatteryIndicator(compact)
                    PanelMenuButton(
                        clockText(settings), open == TopMenu.CLOCK, h.top,
                        onClick = { onToggle(TopMenu.CLOCK) }, onAnchor = { onAnchor(TopMenu.CLOCK, it) },
                    )
                }
            },
        ) { measurables, constraints ->
            val width = constraints.maxWidth
            val height = constraints.maxHeight
            val loose = constraints.copy(minWidth = 0)
            val hasNotch = notchStart in 1 until width && notchEnd > notchStart
            val gapStart = if (hasNotch) notchStart else width
            val gapEnd = if (hasNotch) notchEnd.coerceAtMost(width) else width

            val right = measurables[4].measure(loose)
            val rightX = width - right.width
            val menus = (0..2).map { measurables[it].measure(loose) }
            val menuX = IntArray(3)
            var x = 0
            var crossed = false
            menus.forEachIndexed { i, m ->
                if (hasNotch && !crossed && x + m.width > gapStart) {
                    crossed = true
                    x = gapEnd
                }
                menuX[i] = x
                x += m.width
            }
            // Tray: right of the notch (or after the menus if they went there) up to the clock.
            val trayStart = if (hasNotch && !crossed) maxOf(x, gapEnd) else x
            val trayWidth = (rightX - trayStart).coerceAtLeast(0)
            val tray = measurables[3].measure(loose.copy(minWidth = trayWidth, maxWidth = trayWidth))
            layout(width, height) {
                menus.forEachIndexed { i, m -> m.place(menuX[i], (height - m.height) / 2) }
                tray.place(trayStart, (height - tray.height) / 2)
                right.place(rightX, (height - right.height) / 2)
            }
        }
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
        if (settings.showDate) append("EEE MMM d, ")
        append(if (settings.use24h) "HH:mm" else "h:mm")
        if (settings.showSeconds) append(":ss")
        if (!settings.use24h) append(" a")
    }
    val formatter = remember(pattern) { DateTimeFormatter.ofPattern(pattern) }
    return now.format(formatter)
}

// ----- notification area -----

@Composable
private fun TrayIcon(n: TrayNotification, size: Dp) {
    val c = LocalPanelColors.current
    val bmp = n.icon
    if (bmp != null) {
        Image(
            bmp, n.appLabel, Modifier.size(size),
            colorFilter = if (n.iconIsMask) ColorFilter.tint(c.text) else null
        )
    } else {
        Icon(Icons.Filled.Notifications, n.appLabel, Modifier.size(size), tint = c.text)
    }
}

@Composable
private fun TrayIcons(maxIcons: Int, active: Boolean, onClick: () -> Unit, onAnchor: (Float) -> Unit) {
    val c = LocalPanelColors.current
    val h = LocalPanelHeights.current
    val notes by Tray.notifications.collectAsState()
    val connected by Tray.connected.collectAsState()
    val iconSize = (h.top.value * 0.55f).coerceIn(14f, 20f).dp
    val byApp = remember(notes) { notes.distinctBy { it.pkg } }
    if (connected && byApp.isEmpty()) return
    Row(
        Modifier
            .fillMaxHeight()
            .onGloballyPositioned { onAnchor(it.positionInRoot().x) }
            .padding(vertical = 2.dp)
            .then(if (active) Modifier.gnomeHighlight(c, RoundedCornerShape(3.dp)) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        if (!connected) {
            Icon(Icons.Filled.NotificationsOff, "Notifications off", Modifier.size(iconSize), tint = c.dimText)
        } else {
            byApp.take(maxIcons).forEach { TrayIcon(it, iconSize) }
            if (maxIcons == 0 && byApp.isNotEmpty()) {
                Icon(Icons.Filled.Notifications, "Notifications", Modifier.size(iconSize), tint = c.text)
            }
            if (byApp.size > maxIcons) {
                Text("+${byApp.size - maxIcons}", color = c.text, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun TrayMenu(controller: PanelController, close: () -> Unit, modifier: Modifier, width: Dp) {
    val context = LocalContext.current
    val notes by Tray.notifications.collectAsState()
    val connected by Tray.connected.collectAsState()
    MenuBox(width, modifier, scroll = false) {
        if (!connected) {
            MenuHeader("Notification icons are off")
            MenuItem("Turn On Notification Access", icon = Icons.Filled.Notifications) {
                close()
                controller.start(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
        } else if (notes.isEmpty()) {
            MenuHeader("No notifications")
        } else {
            ScrollingMenuList {
                items(notes, key = { it.key }) { n ->
                    NotificationRow(
                        n,
                        onOpen = {
                            close()
                            Tray.open(context, n)
                        },
                        onDismiss = { Tray.dismiss(n) },
                    )
                }
            }
        }
        MenuSeparator()
        if (notes.any { it.clearable }) {
            MenuItem("Clear All", icon = Icons.Filled.ClearAll) { Tray.clearAll() }
        }
        if (controller.hasService) {
            MenuItem("Open Notification Shade", icon = Icons.Filled.Notifications) {
                close()
                controller.global(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
            }
        }
    }
}

@Composable
private fun NotificationRow(n: TrayNotification, onOpen: () -> Unit, onDismiss: () -> Unit) {
    val c = LocalPanelColors.current
    val time = remember(n.time) {
        DateUtils.getRelativeTimeSpanString(n.time, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString()
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(Modifier.padding(top = 2.dp)) {
            val bmp = n.icon
            if (bmp != null) {
                Image(
                    bmp, null, Modifier.size(20.dp),
                    colorFilter = if (n.iconIsMask) ColorFilter.tint(c.iconTint) else null
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("${n.appLabel} · $time", color = c.dimText, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (n.title.isNotBlank()) {
                Text(n.title, color = c.menuText, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (n.text.isNotBlank()) {
                Text(n.text, color = c.menuText, fontSize = 12.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        }
        if (n.clearable) {
            Box(
                Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Close, "Dismiss", Modifier.size(16.dp), tint = c.dimText)
            }
        }
    }
}

// ----- network, Bluetooth, sound, battery -----

@Composable
private fun WifiGlyph(level: Int, color: Color, modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width
        val cx = w / 2
        val cy = size.height * 0.9f
        val lit = if (level < 0) 0 else ((level * 3 + 3) / 4).coerceIn(1, 3)
        val stroke = Stroke(width = w * 0.12f, cap = StrokeCap.Round)
        for (i in 1..3) {
            val r = w * 0.24f * i
            drawArc(
                color = if (i <= lit) color else color.copy(alpha = 0.3f),
                startAngle = 225f, sweepAngle = 90f, useCenter = false,
                topLeft = Offset(cx - r, cy - r), size = Size(r * 2, r * 2), style = stroke,
            )
        }
        drawCircle(if (lit > 0) color else color.copy(alpha = 0.3f), radius = w * 0.08f, center = Offset(cx, cy - w * 0.04f))
    }
}

@Composable
private fun SignalBars(level: Int, color: Color, modifier: Modifier) {
    Canvas(modifier) {
        val gap = size.width * 0.08f
        val barW = (size.width - gap * 3) / 4
        for (i in 0 until 4) {
            val bh = size.height * (i + 1) / 4f
            drawRoundRect(
                color = if (i < level) color else color.copy(alpha = 0.3f),
                topLeft = Offset(i * (barW + gap), size.height - bh),
                size = Size(barW, bh),
                cornerRadius = CornerRadius(barW * 0.25f),
            )
        }
    }
}

@Composable
private fun NetworkIndicators(controller: PanelController) {
    val c = LocalPanelColors.current
    val h = LocalPanelHeights.current
    val context = LocalContext.current
    val st by produceState(SysStatus()) {
        while (true) {
            value = readSysStatus(context)
            delay(5_000)
        }
    }
    val s = (h.top.value * 0.5f).coerceIn(13f, 18f).dp
    Row(
        Modifier
            .fillMaxHeight()
            .clickable {
                if (Build.VERSION.SDK_INT >= 29) {
                    controller.start(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY), Intent(Settings.ACTION_WIRELESS_SETTINGS))
                } else {
                    controller.settings(Settings.ACTION_WIRELESS_SETTINGS)
                }
            }
            .padding(horizontal = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        if (st.airplane) {
            Icon(Icons.Filled.AirplanemodeActive, "Airplane mode", Modifier.size(s), tint = c.text)
        } else {
            if (st.wifiConnected || st.wifiEnabled) {
                WifiGlyph(if (st.wifiConnected) st.wifiLevel else -1, c.text, Modifier.size(s))
            }
            if (st.cellLevel >= 0) SignalBars(st.cellLevel, c.text, Modifier.size(s * 0.85f))
        }
        if (st.bluetooth) Icon(Icons.Filled.Bluetooth, "Bluetooth on", Modifier.size(s), tint = c.text)
        when (st.ringerMode) {
            AudioManager.RINGER_MODE_SILENT -> Icon(Icons.Filled.VolumeOff, "Silent", Modifier.size(s), tint = c.text)
            AudioManager.RINGER_MODE_VIBRATE -> Icon(Icons.Filled.Vibration, "Vibrate", Modifier.size(s), tint = c.text)
        }
    }
}

@Composable
private fun BatteryIndicator(compact: Boolean) {
    val c = LocalPanelColors.current
    val h = LocalPanelHeights.current
    val context = LocalContext.current
    val battery by produceState(Pair(-1, false)) {
        val bm = context.getSystemService(BatteryManager::class.java)
        while (true) {
            if (bm != null) value = Pair(bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY), bm.isCharging)
            delay(30_000)
        }
    }
    if (battery.first < 0) return
    Row(
        Modifier
            .fillMaxHeight()
            .clickable {
                SystemActions.start(context, Intent(Intent.ACTION_POWER_USAGE_SUMMARY), Intent(Settings.ACTION_SETTINGS))
            }
            .padding(horizontal = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (battery.second) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryFull,
            null, Modifier.size((h.top.value * 0.5f).coerceIn(13f, 18f).dp), tint = c.text
        )
        Text("${battery.first}%", color = c.text, fontSize = if (compact) 9.sp else 11.sp)
    }
}

// ----- menu contents -----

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

private fun applicationsNodes(context: Context, controller: PanelController): List<MenuNode> {
    val s = Prefs.state.value
    val groups = AppRepository.apps.value.groupBy { s.categoryOf(it) }.toSortedMap()
    val nodes = mutableListOf<MenuNode>()
    fun appNode(app: AppEntry, hidden: Boolean = false) = MenuAction(
        app.label,
        image = app.icon,
        pinPkg = if (hidden) null else app.pkg,
        appPkg = app.pkg,
        dimmed = hidden,
    ) { controller.launch(app.pkg) }
    groups.forEach { (category, apps) ->
        val visible = apps.filterNot { it.pkg in s.hiddenApps }
        val hidden = apps.filter { it.pkg in s.hiddenApps }
        val pinnedFirst = visible.filter { it.pkg in s.pinned }
        val rest = visible.filterNot { it.pkg in s.pinned }
        val children = mutableListOf<MenuNode>()
        pinnedFirst.forEach { children += appNode(it) }
        if (pinnedFirst.isNotEmpty() && rest.isNotEmpty()) children += MenuSep
        rest.forEach { children += appNode(it) }
        nodes += SubMenu(
            category, icon = categoryIcon(category), children = children,
            hiddenChildren = hidden.map { appNode(it, hidden = true) },
        )
    }
    if (groups.isEmpty()) nodes += MenuAction("Loading…") {}
    nodes += MenuSep
    nodes += MenuAction("All Applications…", icon = Icons.Filled.Search) { controller.openDrawer() }
    nodes += MenuAction("Add Widget to Desktop…", icon = Icons.Filled.Widgets) { controller.openWidgetPicker() }
    return nodes
}

private fun placesNodes(context: Context, controller: PanelController): List<MenuNode> {
    val folder = R.drawable.ic_tango_folder
    fun open(name: String) = MenuAction(
        when (name) { "Download" -> "Downloads"; "Movies" -> "Videos"; else -> name },
        iconRes = folder,
    ) { controller.openFolder(name) }
    return listOf(
        MenuAction("Home Folder", iconRes = R.drawable.ic_tango_home) { controller.openFolder("") },
        MenuAction("Desktop", iconRes = folder) { controller.showDesktop() },
        open("Documents"),
        open("Download"),
        open("Music"),
        open("Pictures"),
        open("Movies"),
        open("DCIM"),
        MenuSep,
        MenuAction("Computer", iconRes = R.drawable.ic_tango_computer) {
            controller.settings(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)
        },
        MenuAction("Network", iconRes = R.drawable.ic_tango_network) {
            controller.settings(Settings.ACTION_WIRELESS_SETTINGS)
        },
        MenuSep,
        MenuAction("Search for Apps…", icon = Icons.Filled.Search) { controller.openDrawer() },
    )
}

private fun systemNodes(controller: PanelController): List<MenuNode> {
    val preferences = SubMenu("Preferences", icon = Icons.Filled.Tune, children = listOf(
        MenuAction("Appearance", icon = Icons.Filled.Palette) { controller.openSettings() },
        MenuAction("Desktop Background", icon = Icons.Filled.Wallpaper) { controller.openSettings() },
        MenuAction("Panels", icon = Icons.Filled.ViewStream) { controller.openSettings() },
        MenuSep,
        MenuAction("Display", icon = Icons.Filled.Brightness6) { controller.settings(Settings.ACTION_DISPLAY_SETTINGS) },
        MenuAction("Sound", icon = Icons.AutoMirrored.Filled.VolumeUp) { controller.settings(Settings.ACTION_SOUND_SETTINGS) },
        MenuAction("Wi-Fi", icon = Icons.Filled.Wifi) { controller.settings(Settings.ACTION_WIFI_SETTINGS) },
        MenuAction("Bluetooth", icon = Icons.Filled.Bluetooth) { controller.settings(Settings.ACTION_BLUETOOTH_SETTINGS) },
        MenuAction("Keyboard", icon = Icons.Filled.Keyboard) { controller.settings(Settings.ACTION_INPUT_METHOD_SETTINGS) },
        MenuAction("Date & Time", icon = Icons.Filled.Schedule) { controller.settings(Settings.ACTION_DATE_SETTINGS) },
        MenuAction("Accessibility", icon = Icons.Filled.Accessibility) { controller.settings(Settings.ACTION_ACCESSIBILITY_SETTINGS) },
    ))
    val administration = SubMenu("Administration", icon = Icons.Filled.AdminPanelSettings, children = listOf(
        MenuAction("Apps", icon = Icons.Filled.Apps) { controller.settings(Settings.ACTION_APPLICATION_SETTINGS) },
        MenuAction("Storage", icon = Icons.Filled.Storage) { controller.settings(Settings.ACTION_INTERNAL_STORAGE_SETTINGS) },
        MenuAction("Battery", icon = Icons.Filled.BatteryFull) { controller.settings(Intent.ACTION_POWER_USAGE_SUMMARY) },
        MenuAction("Security", icon = Icons.Filled.Security) { controller.settings(Settings.ACTION_SECURITY_SETTINGS) },
        MenuAction("Developer Options", icon = Icons.Filled.DeveloperMode) {
            controller.settings(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
        },
        MenuAction("About Phone", icon = Icons.Filled.PhoneAndroid) { controller.settings(Settings.ACTION_DEVICE_INFO_SETTINGS) },
    ))
    val nodes = mutableListOf<MenuNode>(
        preferences,
        administration,
        MenuSep,
        MenuAction("Android Settings", icon = Icons.Filled.Settings) { controller.settings(Settings.ACTION_SETTINGS) },
        MenuAction("Panel2 Preferences", icon = Icons.Filled.Tune) { controller.openSettings() },
    )
    if (controller.hasService) {
        nodes += MenuSep
        nodes += MenuAction("Notifications", icon = Icons.Filled.Notifications) {
            controller.global(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
        }
        nodes += MenuAction("Quick Settings", icon = Icons.Filled.Tune) {
            controller.global(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS)
        }
        if (Build.VERSION.SDK_INT >= 28) {
            nodes += MenuAction("Take Screenshot", icon = Icons.Filled.Screenshot) {
                controller.global(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT)
            }
            nodes += MenuSep
            nodes += MenuAction("Lock Screen", icon = Icons.Filled.Lock) {
                controller.global(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
            }
        }
        nodes += MenuAction("Shut Down…", icon = Icons.Filled.PowerSettingsNew) {
            controller.global(AccessibilityService.GLOBAL_ACTION_POWER_DIALOG)
        }
    }
    return nodes
}

@Composable
private fun ClockMenu(controller: PanelController, close: () -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    MenuBox(270.dp, modifier) {
        CalendarView()
        MenuSeparator()
        MenuItem("Alarms", icon = Icons.Filled.Alarm) {
            close()
            controller.start(*SystemActions.alarms(context))
        }
        MenuItem("Timers", icon = Icons.Filled.Timer) {
            close()
            controller.start(*SystemActions.timers(context))
        }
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

    Column(Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
        Text(today.format(todayFormat), color = c.menuText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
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
                month.format(titleFormat), Modifier.weight(1f),
                color = c.menuText, textAlign = TextAlign.Center, fontSize = 13.sp,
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
                Text(it, Modifier.weight(1f), color = c.dimText, textAlign = TextAlign.Center, fontSize = 11.sp)
            }
        }
        val offset = month.atDay(1).dayOfWeek.value % 7
        val days = month.lengthOfMonth()
        val rows = (offset + days + 6) / 7
        for (r in 0 until rows) {
            Row {
                for (col in 0 until 7) {
                    val day = r * 7 + col - offset + 1
                    Box(Modifier.weight(1f).height(30.dp), contentAlignment = Alignment.Center) {
                        if (day in 1..days) {
                            val isToday = month.atDay(day) == today
                            Box(
                                Modifier
                                    .size(26.dp)
                                    .then(if (isToday) Modifier.gnomeHighlight(c, CircleShape) else Modifier),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("$day", color = if (isToday) c.highlightText else c.menuText, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Bottom panel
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
    val desktop by DesktopStore.items.collectAsState()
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
                val menuWidth = 250.dp
                val w = with(density) { menuWidth.toPx() }
                val usable = (maxHeight - LocalPanelHeights.current.top - 4.dp).coerceAtLeast(160.dp)
                val x = (anchors[target] ?: 0f).coerceAtMost(constraints.maxWidth - w).coerceAtLeast(0f)
                MenuBox(
                    menuWidth,
                    maxHeight = usable,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .offset { IntOffset(x.roundToInt(), 0) }
                ) {
                    TaskMenu(target, byPkg[target], settings, desktop.any { it.pkg == target }, foreground, controller, close)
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
    onDesktop: Boolean,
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
    MenuItem("Close App", icon = Icons.Filled.PowerSettingsNew) {
        close()
        controller.closeApp(pkg)
    }
    MenuItem("Open in a Window", icon = Icons.Filled.PictureInPicture) {
        close()
        controller.launch(pkg, windowed = true)
    }
    MenuItem("Open Fullscreen", icon = Icons.Filled.Fullscreen) {
        close()
        controller.launch(pkg, windowed = false)
    }
    MenuSeparator()
    MenuItem(
        if (pkg in settings.pinned) "Unpin from Menu" else "Pin to Top of Menu",
        icon = Icons.Filled.PushPin
    ) {
        close()
        Prefs.togglePinned(pkg)
    }
    MenuItem(if (onDesktop) "Remove from Desktop" else "Add to Desktop", icon = Icons.Filled.DesktopWindows) {
        close()
        if (onDesktop) DesktopStore.removeApp(pkg) else DesktopStore.addApp(pkg, settings.gridColumns, settings.gridRows)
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
    MenuItem("Change Category…", icon = Icons.Filled.Category) {
        close()
        controller.openAppOptions(pkg)
    }
    MenuSeparator()
    MenuItem("Force Stop", icon = Icons.Filled.PowerSettingsNew) {
        close()
        controller.forceStop(pkg)
    }
    MenuItem("Remove from Window List", icon = Icons.Filled.Close) {
        close()
        PanelState.remove(pkg)
    }
}

private enum class NavKey { BACK, HOME, RECENTS }

@Composable
private fun NavButton(key: NavKey, controller: PanelController) {
    val c = LocalPanelColors.current
    val h = LocalPanelHeights.current
    val description = when (key) {
        NavKey.BACK -> "Back"
        NavKey.HOME -> "Home"
        NavKey.RECENTS -> "Recent apps"
    }
    Box(
        Modifier
            .fillMaxHeight()
            .width((h.bottom.value * 1.05f).coerceIn(38f, 54f).dp)
            .semantics { contentDescription = description }
            .clickable {
                when (key) {
                    NavKey.BACK -> controller.back()
                    NavKey.HOME -> controller.home()
                    NavKey.RECENTS -> controller.recents()
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val glyph = (h.bottom.value * 0.36f).coerceIn(14f, 20f).dp
        Canvas(Modifier.size(glyph)) {
            val stroke = Stroke(width = size.width * 0.12f, cap = StrokeCap.Round)
            when (key) {
                NavKey.BACK -> {
                    val p = Path().apply {
                        moveTo(size.width * 0.85f, size.height * 0.1f)
                        lineTo(size.width * 0.15f, size.height * 0.5f)
                        lineTo(size.width * 0.85f, size.height * 0.9f)
                        close()
                    }
                    drawPath(p, c.text, style = stroke)
                }
                NavKey.HOME -> drawCircle(c.text, radius = size.width * 0.42f, style = stroke)
                NavKey.RECENTS -> drawRoundRect(
                    c.text,
                    topLeft = Offset(size.width * 0.12f, size.height * 0.12f),
                    size = Size(size.width * 0.76f, size.height * 0.76f),
                    cornerRadius = CornerRadius(size.width * 0.1f),
                    style = stroke,
                )
            }
        }
    }
}

@Composable
private fun ScrollArrow(left: Boolean, onClick: () -> Unit) {
    val c = LocalPanelColors.current
    Box(
        Modifier
            .fillMaxHeight()
            .padding(vertical = 5.dp)
            .width(22.dp)
            .gnomeButton(c, pressed = false)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (left) Icons.AutoMirrored.Filled.KeyboardArrowLeft else Icons.AutoMirrored.Filled.KeyboardArrowRight,
            if (left) "Scroll left" else "Scroll right",
            Modifier.size(18.dp), tint = c.text
        )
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
    val h = LocalPanelHeights.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val visible = running.filter { byPkg.containsKey(it) }

    LaunchedEffect(foreground, visible.size) {
        val i = visible.indexOf(foreground)
        if (i >= 0) listState.animateScrollToItem(i)
    }

    Row(
        Modifier
            .fillMaxWidth()
            .height(h.bottom)
            .panelSurface(c, top = false),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .width((h.bottom.value * 0.95f).coerceIn(34f, 48f).dp)
                .clickable { controller.showDesktop() },
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painterResource(R.drawable.ic_tango_computer), "Show desktop",
                Modifier.size((h.bottom.value * 0.55f).coerceIn(20f, 28f).dp)
            )
        }
        PanelDivider()
        if (visible.isEmpty()) {
            Text(
                if (serviceOn) "No open windows" else "Turn on taskbar tracking in Panel2 Preferences",
                Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp),
                color = c.dimText,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        } else {
            if (listState.canScrollBackward) {
                ScrollArrow(left = true) {
                    scope.launch { listState.animateScrollBy(-listState.layoutInfo.viewportSize.width * 0.8f) }
                }
            }
            LazyRow(
                Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                state = listState,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically,
                contentPadding = PaddingValues(horizontal = 3.dp),
            ) {
                items(visible, key = { it }) { pkg ->
                    TaskButton(
                        app = byPkg.getValue(pkg),
                        active = pkg == foreground,
                        showLabel = settings.taskbarLabels,
                        onClick = { controller.taskClicked(pkg) },
                        onLongClick = { onLongPress(pkg) },
                        onAnchor = { onAnchor(pkg, it) },
                    )
                }
            }
            if (listState.canScrollForward) {
                ScrollArrow(left = false) {
                    scope.launch { listState.animateScrollBy(listState.layoutInfo.viewportSize.width * 0.8f) }
                }
            }
        }
        PanelDivider()
        NavButton(NavKey.BACK, controller)
        NavButton(NavKey.HOME, controller)
        NavButton(NavKey.RECENTS, controller)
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
    val h = LocalPanelHeights.current
    val buttonHeight = (h.bottom - 8.dp).coerceAtLeast(26.dp)
    Row(
        Modifier
            .height(buttonHeight)
            .then(if (showLabel) Modifier.widthIn(min = 44.dp, max = 170.dp) else Modifier.width(buttonHeight + 6.dp))
            .onGloballyPositioned { onAnchor(it.positionInRoot().x) }
            .gnomeButton(c, pressed = active)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (showLabel) Arrangement.Start else Arrangement.Center,
    ) {
        Image(app.icon, app.label, Modifier.size((buttonHeight.value * 0.62f).coerceIn(18f, 26f).dp))
        if (showLabel) {
            Spacer(Modifier.width(6.dp))
            Text(
                app.label,
                color = c.text,
                fontSize = panelFontSize(h.bottom * 0.75f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
            )
        }
    }
}
