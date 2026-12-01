@file:OptIn(ExperimentalFoundationApi::class)

package com.panel2.launcher

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.filled.Edit
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.PictureInPicture
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

// ---------------------------------------------------------------------------
// Desktop icons
// ---------------------------------------------------------------------------

@Composable
fun DesktopIcon(
    label: String,
    image: ImageBitmap? = null,
    iconRes: Int? = null,
    showLabel: Boolean = true,
    textColor: Color = Color.White,
    shadow: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    Column(
        Modifier
            .padding(2.dp)
            .clip(RoundedCornerShape(6.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        when {
            image != null -> Image(image, label, Modifier.size(48.dp))
            iconRes != null -> Image(painterResource(iconRes), label, Modifier.size(48.dp))
        }
        if (showLabel) {
            Spacer(Modifier.height(3.dp))
            Text(
                label,
                color = textColor,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = if (shadow) {
                    TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.9f), Offset(1f, 1f), 3f))
                } else {
                    TextStyle.Default
                },
            )
        }
    }
}

private fun specialLabel(type: ItemType) = when (type) {
    ItemType.COMPUTER -> "Computer"
    ItemType.HOME -> "Home Folder"
    ItemType.TRASH -> "Trash"
    else -> ""
}

private fun specialIcon(type: ItemType) = when (type) {
    ItemType.COMPUTER -> R.drawable.ic_tango_computer
    ItemType.HOME -> R.drawable.ic_tango_home
    else -> R.drawable.ic_tango_trash
}

// ---------------------------------------------------------------------------
// The desktop grid
// ---------------------------------------------------------------------------

private sealed class DesktopPopup {
    data class ForItem(val item: DesktopItem, val at: Offset) : DesktopPopup()
    data class ForDesktop(val cell: Pair<Int, Int>, val at: Offset) : DesktopPopup()
}

@Composable
fun DesktopGrid(
    settings: PanelSettings,
    controller: PanelController,
    needsSetup: Boolean,
    onPickApp: (Pair<Int, Int>?) -> Unit,
    onPickWidget: (Pair<Int, Int>?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val c = LocalPanelColors.current
    val items by DesktopStore.items.collectAsState()
    val apps by AppRepository.apps.collectAsState()
    val byPkg = remember(apps) { apps.associateBy { it.pkg } }
    val cols = settings.gridColumns.coerceIn(2, 10)
    val rows = settings.gridRows.coerceIn(2, 14)

    var popup by remember { mutableStateOf<DesktopPopup?>(null) }
    var moving by remember { mutableStateOf<DesktopItem?>(null) }
    var resizing by remember { mutableStateOf<DesktopItem?>(null) }
    var gridDialog by remember { mutableStateOf(false) }
    var recategorize by remember { mutableStateOf<AppEntry?>(null) }
    var openFolder by remember { mutableStateOf<Long?>(null) }
    var newFolderAt by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var renaming by remember { mutableStateOf<DesktopItem?>(null) }
    var editingFolder by remember { mutableStateOf<Long?>(null) }
    var addToFolderPkg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(cols, rows) { DesktopStore.reflow(cols, rows) }

    Column(modifier) {
        if (needsSetup) SetupCard { controller.openSettings() }
        val m = moving
        if (m != null) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(c.menu.copy(alpha = 0.95f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Tap a spot on the desktop to move it there", Modifier.weight(1f), color = c.menuText, fontSize = 13.sp)
                TextButton(onClick = { moving = null }) { Text("Cancel") }
            }
        }

        BoxWithConstraints(Modifier.fillMaxSize()) {
            val density = LocalDensity.current
            val cellW = maxWidth / cols
            val cellH = maxHeight / rows
            val cellWpx = with(density) { cellW.toPx() }
            val cellHpx = with(density) { cellH.toPx() }
            val boxHpx = with(density) { maxHeight.toPx() }
            val boxWpx = with(density) { maxWidth.toPx() }
            LaunchedEffect(cellWpx, cellHpx) {
                DesktopStore.cellWidthPx = cellWpx.roundToInt()
                DesktopStore.cellHeightPx = cellHpx.roundToInt()
            }
            fun cellAt(p: Offset) = (p.x / cellWpx).toInt().coerceIn(0, cols - 1) to
                (p.y / cellHpx).toInt().coerceIn(0, rows - 1)

            // Empty desktop: long-press for the desktop menu (GNOME's right-click menu).
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(cols, rows) {
                        detectTapGestures(
                            onLongPress = { p -> popup = DesktopPopup.ForDesktop(cellAt(p), p) },
                        )
                    }
            )

            items.forEach { item ->
                key(item.id) {
                    Box(
                        Modifier
                            .offset(x = cellW * item.col, y = cellH * item.row)
                            .size(cellW * item.spanX, cellH * item.spanY)
                            .then(
                                if (moving?.id == item.id) Modifier.border(2.dp, c.highlight, RoundedCornerShape(6.dp))
                                else Modifier
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        val center = Offset(
                            cellWpx * (item.col + item.spanX / 2f),
                            cellHpx * (item.row + item.spanY / 2f),
                        )
                        val openMenu = { popup = DesktopPopup.ForItem(item, center) }
                        when (item.type) {
                            ItemType.APP -> {
                                val app = item.pkg?.let { byPkg[it] }
                                if (app != null) {
                                    DesktopIcon(
                                        app.label, image = app.icon, showLabel = settings.iconLabels,
                                        onLongClick = openMenu,
                                    ) { controller.launch(app.pkg) }
                                }
                            }
                            ItemType.FOLDER -> FolderIcon(item, byPkg, settings.iconLabels, onLongClick = openMenu) {
                                openFolder = item.id
                            }
                            ItemType.WIDGET -> WidgetCell(
                                item,
                                cellW.value * item.spanX,
                                cellH.value * item.spanY,
                                openMenu,
                            )
                            else -> DesktopIcon(
                                specialLabel(item.type), iconRes = specialIcon(item.type),
                                showLabel = settings.iconLabels, onLongClick = openMenu,
                            ) { openSpecial(item.type, controller, context) }
                        }
                    }
                }
            }

            // Move mode: grid lines plus a layer that catches the tap for the new spot.
            val mv = moving
            if (mv != null) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .drawBehind {
                            for (i in 1 until cols) {
                                val x = cellWpx * i
                                drawLine(Color.White.copy(alpha = 0.35f), Offset(x, 0f), Offset(x, size.height), 1f)
                            }
                            for (j in 1 until rows) {
                                val y = cellHpx * j
                                drawLine(Color.White.copy(alpha = 0.35f), Offset(0f, y), Offset(size.width, y), 1f)
                            }
                        }
                        .pointerInput(mv.id, cols, rows) {
                            detectTapGestures { p ->
                                val (col, row) = cellAt(p)
                                if (DesktopStore.isFree(col, row, mv.spanX, mv.spanY, cols, rows, ignoreId = mv.id)) {
                                    DesktopStore.move(mv.id, col, row)
                                    moving = null
                                } else {
                                    Toast.makeText(context, "There isn't room there", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                )
            }

            val p = popup
            if (p != null) {
                val menuWidth = 230.dp
                val menuWpx = with(density) { menuWidth.toPx() }
                val at = when (p) {
                    is DesktopPopup.ForItem -> p.at
                    is DesktopPopup.ForDesktop -> p.at
                }
                val x = at.x.coerceAtMost(boxWpx - menuWpx).coerceAtLeast(0f).roundToInt()
                val openUp = at.y > boxHpx / 2
                Box(
                    Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) { detectTapGestures { popup = null } }
                ) {
                    MenuBox(
                        menuWidth,
                        if (openUp) {
                            Modifier
                                .align(Alignment.BottomStart)
                                .offset { IntOffset(x, -(boxHpx - at.y).roundToInt()) }
                        } else {
                            Modifier.offset { IntOffset(x, at.y.roundToInt()) }
                        }
                    ) {
                        val close = { popup = null }
                        when (p) {
                            is DesktopPopup.ForItem -> ItemMenu(
                                p.item, byPkg, settings, controller, close,
                                onMove = { moving = p.item },
                                onResize = { resizing = p.item },
                                onCategory = { recategorize = p.item.pkg?.let { byPkg[it] } },
                                onOpenFolder = { openFolder = p.item.id },
                                onRename = { renaming = p.item },
                                onEditFolder = { editingFolder = p.item.id },
                                onAddToFolder = { addToFolderPkg = p.item.pkg },
                            )
                            is DesktopPopup.ForDesktop -> {
                                MenuItem("Add Application to Desktop…", icon = Icons.Filled.Add) {
                                    close()
                                    onPickApp(p.cell)
                                }
                                MenuItem("Add Widget…", icon = Icons.Filled.Widgets) {
                                    close()
                                    onPickWidget(p.cell)
                                }
                                MenuItem("New Folder…", iconRes = R.drawable.ic_tango_folder) {
                                    close()
                                    newFolderAt = p.cell
                                }
                                MenuSeparator()
                                MenuItem("Desktop Grid…", icon = Icons.Filled.GridOn) {
                                    close()
                                    gridDialog = true
                                }
                                MenuItem("Change Desktop Background…", icon = Icons.Filled.Wallpaper) {
                                    close()
                                    controller.openSettings()
                                }
                                MenuItem("Panel2 Preferences", icon = Icons.Filled.Tune) {
                                    close()
                                    controller.openSettings()
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    resizing?.let { item ->
        val current = items.firstOrNull { it.id == item.id } ?: item
        ResizeDialog(current, cols, rows) { resizing = null }
    }
    if (gridDialog) GridDialog(settings) { gridDialog = false }
    recategorize?.let { app -> CategoryDialog(app, settings) { recategorize = null } }
    openFolder?.let { id ->
        val folder = items.firstOrNull { it.id == id }
        if (folder == null) openFolder = null
        else FolderPopup(folder, byPkg, controller, onEdit = { editingFolder = id }) { openFolder = null }
    }
    newFolderAt?.let { cell ->
        NameDialog("New Folder", "New Folder") { name ->
            newFolderAt = null
            if (name != null) {
                val id = DesktopStore.addFolder(name, cols, rows, cell)
                if (id == null) Toast.makeText(context, "The desktop is full", Toast.LENGTH_SHORT).show()
                else editingFolder = id
            }
        }
    }
    renaming?.let { f ->
        NameDialog("Rename Folder", f.name ?: "Folder") { name ->
            renaming = null
            if (name != null) DesktopStore.renameFolder(f.id, name)
        }
    }
    editingFolder?.let { id ->
        val folder = items.firstOrNull { it.id == id }
        if (folder == null) editingFolder = null
        else FolderAppsDialog(folder, settings) { editingFolder = null }
    }
    addToFolderPkg?.let { pkg ->
        AlertDialog(
            onDismissRequest = { addToFolderPkg = null },
            title = { Text("Add to Folder") },
            text = {
                Column {
                    items.filter { it.type == ItemType.FOLDER }.forEach { f ->
                        DialogOption(f.name ?: "Folder") {
                            DesktopStore.addToFolder(f.id, pkg)
                            addToFolderPkg = null
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { addToFolderPkg = null }) { Text("Cancel") } },
        )
    }
}

private fun openSpecial(type: ItemType, controller: PanelController, context: android.content.Context) {
    when (type) {
        ItemType.COMPUTER -> controller.settings(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)
        ItemType.HOME -> controller.openFolder("")
        ItemType.TRASH -> {
            Toast.makeText(context, "Opening your file manager — its recycle bin holds deleted files", Toast.LENGTH_SHORT).show()
            controller.start(*SystemActions.files(context))
        }
        else -> Unit
    }
}

@Composable
private fun ItemMenu(
    item: DesktopItem,
    byPkg: Map<String, AppEntry>,
    settings: PanelSettings,
    controller: PanelController,
    close: () -> Unit,
    onMove: () -> Unit,
    onResize: () -> Unit,
    onCategory: () -> Unit,
    onOpenFolder: () -> Unit,
    onRename: () -> Unit,
    onEditFolder: () -> Unit,
    onAddToFolder: () -> Unit,
) {
    val context = LocalContext.current
    when (item.type) {
        ItemType.FOLDER -> {
            MenuHeader(item.name ?: "Folder")
            MenuSeparator()
            MenuItem("Open", icon = Icons.Filled.OpenInNew) {
                close()
                onOpenFolder()
            }
            MenuItem("Choose Apps…", icon = Icons.Filled.Add) {
                close()
                onEditFolder()
            }
            MenuItem("Rename…", icon = Icons.Filled.Edit) {
                close()
                onRename()
            }
            MenuItem("Move", icon = Icons.Filled.OpenWith) {
                close()
                onMove()
            }
            MenuSeparator()
            MenuItem("Remove Folder", icon = Icons.Filled.Delete) {
                close()
                DesktopStore.remove(item.id)
            }
        }
        ItemType.APP -> {
            val pkg = item.pkg ?: return
            MenuHeader(byPkg[pkg]?.label ?: pkg)
            MenuSeparator()
            MenuItem("Open", icon = Icons.Filled.OpenInNew) {
                close()
                controller.launch(pkg)
            }
            MenuItem("Open in a Window", icon = Icons.Filled.PictureInPicture) {
                close()
                controller.launch(pkg, windowed = true)
            }
            MenuSeparator()
            MenuItem("Move", icon = Icons.Filled.OpenWith) {
                close()
                onMove()
            }
            MenuItem(
                if (pkg in settings.pinned) "Unpin from Menu" else "Pin to Top of Menu",
                icon = Icons.Filled.PushPin
            ) {
                close()
                Prefs.togglePinned(pkg)
            }
            if (DesktopStore.folders().isNotEmpty()) {
                MenuItem("Add to Folder…", iconRes = R.drawable.ic_tango_folder) {
                    close()
                    onAddToFolder()
                }
            }
            MenuItem("Change Category…", icon = Icons.Filled.Category) {
                close()
                onCategory()
            }
            MenuItem("App Info", icon = Icons.Filled.Info) {
                close()
                controller.appInfo(pkg)
            }
            MenuSeparator()
            MenuItem("Remove from Desktop", icon = Icons.Filled.Delete) {
                close()
                DesktopStore.remove(item.id)
            }
        }
        ItemType.WIDGET -> {
            MenuHeader("Widget")
            MenuSeparator()
            MenuItem("Move", icon = Icons.Filled.OpenWith) {
                close()
                onMove()
            }
            MenuItem("Resize…", icon = Icons.Filled.AspectRatio) {
                close()
                onResize()
            }
            MenuSeparator()
            MenuItem("Remove from Desktop", icon = Icons.Filled.Delete) {
                close()
                runCatching { Widgets.host(context).deleteAppWidgetId(item.widgetId) }
                DesktopStore.remove(item.id)
            }
        }
        else -> {
            MenuHeader(specialLabel(item.type))
            MenuSeparator()
            MenuItem("Open", icon = Icons.Filled.OpenInNew) {
                close()
                openSpecial(item.type, controller, context)
            }
            MenuItem("Move", icon = Icons.Filled.OpenWith) {
                close()
                onMove()
            }
            MenuSeparator()
            MenuItem("Remove from Desktop", icon = Icons.Filled.Delete) {
                close()
                DesktopStore.remove(item.id)
            }
        }
    }
}

/** A Tango folder with up to four of its apps peeking out. */
@Composable
private fun FolderIcon(
    item: DesktopItem,
    byPkg: Map<String, AppEntry>,
    showLabel: Boolean,
    onLongClick: () -> Unit,
    onClick: () -> Unit,
) {
    val apps = item.pkgs.mapNotNull { byPkg[it] }.take(4)
    Column(
        Modifier
            .padding(2.dp)
            .clip(RoundedCornerShape(6.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(48.dp)) {
            Image(painterResource(R.drawable.ic_tango_folder), null, Modifier.size(48.dp))
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 6.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                apps.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                        row.forEach { Image(it.icon, null, Modifier.size(13.dp)) }
                    }
                }
            }
        }
        if (showLabel) {
            Spacer(Modifier.height(3.dp))
            Text(
                item.name ?: "Folder",
                color = Color.White,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.9f), Offset(1f, 1f), 3f)),
            )
        }
    }
}

/** An open folder: its apps in a grid. */
@Composable
private fun FolderPopup(
    folder: DesktopItem,
    byPkg: Map<String, AppEntry>,
    controller: PanelController,
    onEdit: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = LocalPanelColors.current
    val apps = folder.pkgs.mapNotNull { byPkg[it] }
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(c.menu)
                .border(1.dp, c.menuBorder, RoundedCornerShape(6.dp))
                .padding(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.ic_tango_folder), null, Modifier.size(24.dp))
                Spacer(Modifier.width(8.dp))
                Text(folder.name ?: "Folder", Modifier.weight(1f), color = c.menuText, fontWeight = FontWeight.Bold)
                TextButton(onClick = onEdit) { Text("Choose Apps") }
            }
            if (apps.isEmpty()) {
                Text("This folder is empty. Tap Choose Apps to fill it.", color = c.dimText, modifier = Modifier.padding(16.dp))
            } else {
                LazyVerticalGrid(columns = GridCells.Adaptive(76.dp), modifier = Modifier.heightIn(max = 420.dp)) {
                    items(apps, key = { it.pkg }) { app ->
                        DesktopIcon(app.label, image = app.icon, textColor = c.menuText, shadow = false) {
                            onDismiss()
                            controller.launch(app.pkg)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NameDialog(title: String, initial: String, onDone: (String?) -> Unit) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = { onDone(null) },
        title = { Text(title) },
        text = {
            OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true, modifier = Modifier.fillMaxWidth())
        },
        confirmButton = { TextButton(onClick = { onDone(name.trim()) }) { Text("OK") } },
        dismissButton = { TextButton(onClick = { onDone(null) }) { Text("Cancel") } },
    )
}

/** Tick the apps that belong in a folder. */
@Composable
private fun FolderAppsDialog(folder: DesktopItem, settings: PanelSettings, onDismiss: () -> Unit) {
    val apps by AppRepository.apps.collectAsState()
    var chosen by remember(folder.id) { mutableStateOf(folder.pkgs.toSet()) }
    var query by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Apps in ${folder.name ?: "Folder"}") },
        text = {
            Column {
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    placeholder = { Text("Search apps") }, modifier = Modifier.fillMaxWidth(),
                )
                val shown = apps.filter { query.isBlank() || it.label.contains(query.trim(), true) }
                    .sortedByDescending { it.pkg in chosen }
                LazyColumn {
                    items(shown, key = { it.pkg }) { app ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { chosen = if (app.pkg in chosen) chosen - app.pkg else chosen + app.pkg }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            androidx.compose.material3.Checkbox(
                                checked = app.pkg in chosen,
                                onCheckedChange = { on -> chosen = if (on) chosen + app.pkg else chosen - app.pkg },
                            )
                            Image(app.icon, null, Modifier.size(28.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(app.label, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val ordered = folder.pkgs.filter { it in chosen } + chosen.filterNot { it in folder.pkgs }
                DesktopStore.setFolderApps(folder.id, ordered)
                onDismiss()
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun WidgetCell(item: DesktopItem, widthDp: Float, heightDp: Float, onLongPress: () -> Unit) {
    val context = LocalContext.current
    val info = remember(item.widgetId) {
        runCatching { AppWidgetManager.getInstance(context).getAppWidgetInfo(item.widgetId) }.getOrNull()
    }
    if (info == null) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(4.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.Black.copy(alpha = 0.35f))
                .combinedClickable(onClick = {}, onLongClick = onLongPress),
            contentAlignment = Alignment.Center,
        ) {
            Text("Widget unavailable", color = Color.White, fontSize = 12.sp)
        }
        return
    }
    val sizeKey = "${widthDp.roundToInt()}x${heightDp.roundToInt()}"
    AndroidView(
        factory = { ctx ->
            Widgets.host(ctx).createView(ctx, item.widgetId, info)
        },
        modifier = Modifier.fillMaxSize(),
        update = { view ->
            (view as? LongPressWidgetView)?.onLongPress = onLongPress
            if (view.tag != sizeKey) {
                view.tag = sizeKey
                @Suppress("DEPRECATION")
                view.updateAppWidgetSize(
                    null, widthDp.roundToInt(), heightDp.roundToInt(), widthDp.roundToInt(), heightDp.roundToInt()
                )
            }
        },
    )
}

// ---------------------------------------------------------------------------
// Dialogs
// ---------------------------------------------------------------------------

@Composable
private fun Stepper(label: String, value: Int, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        IconButton(onClick = onMinus) { Icon(Icons.Filled.Remove, "Less") }
        Text("$value", Modifier.width(32.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
        IconButton(onClick = onPlus) { Icon(Icons.Filled.Add, "More") }
    }
}

@Composable
private fun ResizeDialog(item: DesktopItem, cols: Int, rows: Int, onDismiss: () -> Unit) {
    val context = LocalContext.current
    fun tryResize(w: Int, h: Int) {
        if (w < 1 || h < 1) return
        if (DesktopStore.isFree(item.col, item.row, w, h, cols, rows, ignoreId = item.id)) {
            DesktopStore.resize(item.id, w, h)
        } else {
            Toast.makeText(context, "Not enough room — move it or clear space first", Toast.LENGTH_SHORT).show()
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Resize Widget") },
        text = {
            Column {
                Stepper("Width (cells)", item.spanX, { tryResize(item.spanX - 1, item.spanY) }, { tryResize(item.spanX + 1, item.spanY) })
                Stepper("Height (cells)", item.spanY, { tryResize(item.spanX, item.spanY - 1) }, { tryResize(item.spanX, item.spanY + 1) })
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

@Composable
fun GridDialog(settings: PanelSettings, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Desktop Grid") },
        text = {
            Column {
                Stepper("Columns", settings.gridColumns,
                    { Prefs.setInt("gridColumns", (settings.gridColumns - 1).coerceAtLeast(2)) },
                    { Prefs.setInt("gridColumns", (settings.gridColumns + 1).coerceAtMost(10)) })
                Stepper("Rows", settings.gridRows,
                    { Prefs.setInt("gridRows", (settings.gridRows - 1).coerceAtLeast(2)) },
                    { Prefs.setInt("gridRows", (settings.gridRows + 1).coerceAtMost(14)) })
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Show icon names", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = settings.iconLabels, onCheckedChange = { Prefs.setFlag(Keys.ICON_LABELS, it) })
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

@Composable
fun SetupCard(onClick: () -> Unit) {
    val c = LocalPanelColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(8.dp)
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
                "Home screen, taskbar tracking and notification icons.",
                color = c.dimText, fontSize = 12.sp
            )
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = c.menuText)
    }
}

// ---------------------------------------------------------------------------
// App drawer (also used to pick an app for the desktop)
// ---------------------------------------------------------------------------

@Composable
fun AppDrawer(
    settings: PanelSettings,
    controller: PanelController,
    pickTarget: Pair<Int, Int>?,
    pickMode: Boolean,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val apps by AppRepository.apps.collectAsState()
    val desktop by DesktopStore.items.collectAsState()
    var query by remember { mutableStateOf("") }
    var menuFor by remember { mutableStateOf<AppEntry?>(null) }
    val filtered = remember(apps, query, settings.hiddenApps) {
        val visible = apps.filterNot { it.pkg in settings.hiddenApps }
        if (query.isBlank()) visible else visible.filter { it.label.contains(query.trim(), ignoreCase = true) }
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
                    placeholder = { Text(if (pickMode) "Add which application?" else "Search applications") },
                    leadingIcon = { Icon(Icons.Filled.Search, null) },
                    singleLine = true,
                )
                IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Close") }
            }
            Text(
                if (pickMode) "Tap an application to put it on the desktop."
                else "Long-press an app to add it to the desktop or panel.",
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
                        if (pickMode) {
                            val ok = DesktopStore.addApp(app.pkg, settings.gridColumns, settings.gridRows, pickTarget)
                            if (!ok) Toast.makeText(context, "The desktop is full", Toast.LENGTH_SHORT).show()
                        } else {
                            controller.launch(app.pkg)
                        }
                        onClose()
                    }
                }
            }
        }
    }

    menuFor?.let { app ->
        AppOptionsDialog(app, settings, controller, onDismiss = { menuFor = null }, onLaunched = onClose)
    }
}

/** Options for one app: desktop, menu pin, window, category, app info. */
@Composable
fun AppOptionsDialog(
    app: AppEntry,
    settings: PanelSettings,
    controller: PanelController,
    onDismiss: () -> Unit,
    onLaunched: () -> Unit = {},
) {
    val desktop by DesktopStore.items.collectAsState()
    var pickCategory by remember { mutableStateOf(false) }
    val onDesktop = desktop.any { it.type == ItemType.APP && it.pkg == app.pkg }
    if (pickCategory) {
        CategoryDialog(app, settings) {
            pickCategory = false
            onDismiss()
        }
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Image(app.icon, null, Modifier.size(40.dp)) },
        title = { Text(app.label) },
        text = {
            Column {
                DialogOption(if (onDesktop) "Remove from desktop" else "Add to desktop") {
                    if (onDesktop) DesktopStore.removeApp(app.pkg)
                    else DesktopStore.addApp(app.pkg, settings.gridColumns, settings.gridRows)
                    onDismiss()
                }
                DialogOption(if (app.pkg in settings.pinned) "Unpin from menu" else "Pin to top of its menu") {
                    Prefs.togglePinned(app.pkg)
                    onDismiss()
                }
                DialogOption("Change category (now: ${settings.categoryOf(app)})") { pickCategory = true }
                DialogOption(if (app.pkg in settings.hiddenApps) "Unhide app" else "Hide app") {
                    Prefs.toggleHiddenApp(app.pkg)
                    onDismiss()
                }
                DialogOption("Open in a window") {
                    controller.launch(app.pkg, windowed = true)
                    onDismiss()
                    onLaunched()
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

/** Moves an app to another Applications menu category, or a new one. */
@Composable
fun CategoryDialog(app: AppEntry, settings: PanelSettings, onDismiss: () -> Unit) {
    var custom by remember { mutableStateOf("") }
    val current = settings.categoryOf(app)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Category for ${app.label}") },
        text = {
            LazyColumn {
                items(settings.allCategories()) { cat ->
                    Text(
                        cat,
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                Prefs.setCategory(app.pkg, cat)
                                onDismiss()
                            }
                            .padding(vertical = 10.dp),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (cat == current) FontWeight.Bold else FontWeight.Normal,
                    )
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = custom,
                            onValueChange = { custom = it },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text("New category") },
                            singleLine = true,
                        )
                        TextButton(
                            enabled = custom.isNotBlank(),
                            onClick = {
                                Prefs.setCategory(app.pkg, custom)
                                onDismiss()
                            },
                        ) { Text("Add") }
                    }
                }
                if (settings.categoryOverrides.containsKey(app.pkg)) {
                    item {
                        TextButton(onClick = {
                            Prefs.setCategory(app.pkg, null)
                            onDismiss()
                        }) { Text("Reset to automatic (${app.category})") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Lists every app with its category, for recategorising in bulk. */
@Composable
fun CategoriesListDialog(settings: PanelSettings, onDismiss: () -> Unit) {
    val apps by AppRepository.apps.collectAsState()
    var editing by remember { mutableStateOf<AppEntry?>(null) }
    var query by remember { mutableStateOf("") }
    val e = editing
    if (e != null) {
        CategoryDialog(e, settings) { editing = null }
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("App Categories") },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Search apps") },
                    singleLine = true,
                )
                val shown = apps.filter { query.isBlank() || it.label.contains(query.trim(), true) }
                LazyColumn {
                    items(shown, key = { it.pkg }) { app ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { editing = app }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Image(app.icon, null, Modifier.size(28.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(app.label, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    settings.categoryOf(app) +
                                        if (settings.categoryOverrides.containsKey(app.pkg)) " (changed)" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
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

// ---------------------------------------------------------------------------
// Widget picker
// ---------------------------------------------------------------------------

private class WidgetChoice(
    val info: AppWidgetProviderInfo,
    val label: String,
    val appLabel: String,
    val preview: ImageBitmap?,
    val cells: Pair<Int, Int>,
)

fun widgetSpan(info: AppWidgetProviderInfo): Pair<Int, Int> {
    if (Build.VERSION.SDK_INT >= 31 && info.targetCellWidth > 0 && info.targetCellHeight > 0) {
        return info.targetCellWidth to info.targetCellHeight
    }
    val w = ceil(info.minWidth.toDouble() / max(1, DesktopStore.cellWidthPx)).toInt().coerceAtLeast(1)
    val h = ceil(info.minHeight.toDouble() / max(1, DesktopStore.cellHeightPx)).toInt().coerceAtLeast(1)
    return w to h
}

@Composable
fun WidgetPicker(onPick: (AppWidgetProviderInfo) -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    val choices by produceState<List<WidgetChoice>?>(null) {
        value = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val density = context.resources.displayMetrics.densityDpi
            val px = (120 * context.resources.displayMetrics.density).toInt()
            AppWidgetManager.getInstance(context).installedProviders.mapNotNull { info ->
                runCatching {
                    val pkg = info.provider.packageName
                    val appLabel = runCatching {
                        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                    }.getOrDefault(pkg)
                    val drawable = info.loadPreviewImage(context, density) ?: info.loadIcon(context, density)
                    val preview = drawable?.let { d ->
                        val iw = d.intrinsicWidth.coerceAtLeast(1)
                        val ih = d.intrinsicHeight.coerceAtLeast(1)
                        val scale = px.toFloat() / max(iw, ih)
                        d.toBitmap((iw * scale).toInt().coerceAtLeast(1), (ih * scale).toInt().coerceAtLeast(1)).asImageBitmap()
                    }
                    WidgetChoice(info, info.loadLabel(pm), appLabel, preview, widgetSpan(info))
                }.getOrNull()
            }.sortedWith(compareBy({ it.appLabel.lowercase() }, { it.label.lowercase() }))
        }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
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
                    placeholder = { Text("Search widgets") },
                    leadingIcon = { Icon(Icons.Filled.Search, null) },
                    singleLine = true,
                )
                IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Close") }
            }
            val list = choices
            if (list == null) {
                Text("Loading widgets…", Modifier.padding(16.dp))
            } else {
                val shown = if (query.isBlank()) list else list.filter {
                    it.label.contains(query.trim(), true) || it.appLabel.contains(query.trim(), true)
                }
                LazyColumn(Modifier.fillMaxSize()) {
                    var lastApp = ""
                    shown.forEach { choice ->
                        if (choice.appLabel != lastApp) {
                            lastApp = choice.appLabel
                            item(key = "h-${choice.appLabel}-${choice.info.provider.flattenToString()}") {
                                Text(
                                    choice.appLabel,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
                                )
                            }
                        }
                        item(key = choice.info.provider.flattenToString()) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onPick(choice.info) }
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(Modifier.size(96.dp), contentAlignment = Alignment.Center) {
                                    choice.preview?.let { Image(it, null) }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(choice.label, style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        "${choice.cells.first} × ${choice.cells.second}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
        }
    }
}
