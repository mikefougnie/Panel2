package com.panel2.launcher

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.SharedPreferences
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.ViewConfiguration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

enum class ItemType { APP, WIDGET, COMPUTER, HOME, TRASH, FOLDER }

data class DesktopItem(
    val id: Long,
    val type: ItemType,
    val pkg: String? = null,
    val widgetId: Int = -1,
    val col: Int = 0,
    val row: Int = 0,
    val spanX: Int = 1,
    val spanY: Int = 1,
    /** Folders only. */
    val name: String? = null,
    val pkgs: List<String> = emptyList(),
) {
    fun overlaps(c: Int, r: Int, w: Int, h: Int): Boolean =
        c < col + spanX && col < c + w && r < row + spanY && row < r + h
}

/** Everything placed on the desktop grid, saved between launches. */
object DesktopStore {
    private lateinit var sp: SharedPreferences
    private val _items = MutableStateFlow<List<DesktopItem>>(emptyList())
    val items: StateFlow<List<DesktopItem>> get() = _items

    /** Last measured cell size in pixels, used to size new widgets. */
    @Volatile var cellWidthPx = 200
    @Volatile var cellHeightPx = 220

    fun init(context: Context) {
        if (::sp.isInitialized) return
        sp = context.applicationContext.getSharedPreferences("panel2_desktop", Context.MODE_PRIVATE)
        val raw = sp.getString("items", null)
        if (raw == null) {
            // First run: GNOME's Computer / Home / Trash, plus anything from the old desktop list.
            val s = Prefs.state.value
            val start = mutableListOf(
                DesktopItem(1, ItemType.COMPUTER, col = 0, row = 0),
                DesktopItem(2, ItemType.HOME, col = 0, row = 1),
                DesktopItem(3, ItemType.TRASH, col = 0, row = 2),
            )
            _items.value = start
            s.desktop.forEach { addApp(it, s.gridColumns, s.gridRows) }
            Prefs.clearLegacyDesktop()
            save()
        } else {
            _items.value = parse(raw)
        }
    }

    private fun parse(raw: String): List<DesktopItem> = runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.getJSONObject(i)
            val type = ItemType.entries.firstOrNull { it.name == o.optString("type") } ?: return@mapNotNull null
            DesktopItem(
                id = o.getLong("id"),
                type = type,
                pkg = if (o.has("pkg")) o.getString("pkg") else null,
                widgetId = o.optInt("widgetId", -1),
                col = o.optInt("col"),
                row = o.optInt("row"),
                spanX = o.optInt("spanX", 1).coerceAtLeast(1),
                spanY = o.optInt("spanY", 1).coerceAtLeast(1),
                name = if (o.has("name")) o.getString("name") else null,
                pkgs = o.optJSONArray("pkgs")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList(),
            )
        }
    }.getOrDefault(emptyList())

    private fun save() {
        val arr = JSONArray()
        _items.value.forEach { item ->
            arr.put(JSONObject().apply {
                put("id", item.id)
                put("type", item.type.name)
                if (item.pkg != null) put("pkg", item.pkg)
                put("widgetId", item.widgetId)
                put("col", item.col)
                put("row", item.row)
                put("spanX", item.spanX)
                put("spanY", item.spanY)
                if (item.name != null) put("name", item.name)
                if (item.pkgs.isNotEmpty()) put("pkgs", JSONArray(item.pkgs))
            })
        }
        sp.edit().putString("items", arr.toString()).apply()
    }

    private fun nextId(): Long = (_items.value.maxOfOrNull { it.id } ?: 0L) + 1

    fun isFree(c: Int, r: Int, w: Int, h: Int, cols: Int, rows: Int, ignoreId: Long = -1): Boolean {
        if (c < 0 || r < 0 || c + w > cols || r + h > rows) return false
        return _items.value.none { it.id != ignoreId && it.overlaps(c, r, w, h) }
    }

    /** First free spot, filling columns top to bottom like GNOME's desktop. */
    fun findFree(w: Int, h: Int, cols: Int, rows: Int, near: Pair<Int, Int>? = null): Pair<Int, Int>? {
        if (near != null && isFree(near.first, near.second, w, h, cols, rows)) return near
        for (c in 0..cols - w) for (r in 0..rows - h) {
            if (isFree(c, r, w, h, cols, rows)) return c to r
        }
        return null
    }

    fun contains(pkg: String) = _items.value.any { it.type == ItemType.APP && it.pkg == pkg }

    fun addApp(pkg: String, cols: Int, rows: Int, near: Pair<Int, Int>? = null): Boolean {
        if (contains(pkg)) return true
        val spot = findFree(1, 1, cols, rows, near) ?: return false
        _items.value = _items.value + DesktopItem(nextId(), ItemType.APP, pkg = pkg, col = spot.first, row = spot.second)
        save()
        return true
    }

    fun addWidget(widgetId: Int, spanX: Int, spanY: Int, cols: Int, rows: Int, near: Pair<Int, Int>?): Boolean {
        var w = spanX.coerceIn(1, cols)
        var h = spanY.coerceIn(1, rows)
        var spot = findFree(w, h, cols, rows, near)
        while (spot == null && (w > 1 || h > 1)) {
            if (w >= h && w > 1) w-- else h--
            spot = findFree(w, h, cols, rows, near)
        }
        if (spot == null) return false
        _items.value = _items.value + DesktopItem(
            nextId(), ItemType.WIDGET, widgetId = widgetId,
            col = spot.first, row = spot.second, spanX = w, spanY = h
        )
        save()
        return true
    }

    fun addSpecial(type: ItemType, cols: Int, rows: Int) {
        if (_items.value.any { it.type == type }) return
        val spot = findFree(1, 1, cols, rows) ?: return
        _items.value = _items.value + DesktopItem(nextId(), type, col = spot.first, row = spot.second)
        save()
    }

    // ----- folders -----

    fun folders(): List<DesktopItem> = _items.value.filter { it.type == ItemType.FOLDER }

    fun addFolder(name: String, cols: Int, rows: Int, near: Pair<Int, Int>?): Long? {
        val spot = findFree(1, 1, cols, rows, near) ?: return null
        val id = nextId()
        _items.value = _items.value + DesktopItem(
            id, ItemType.FOLDER, col = spot.first, row = spot.second, name = name.ifBlank { "Folder" }
        )
        save()
        return id
    }

    fun renameFolder(id: Long, name: String) = update(id) { it.copy(name = name.ifBlank { "Folder" }) }

    fun setFolderApps(id: Long, pkgs: List<String>) {
        update(id) { it.copy(pkgs = pkgs.distinct()) }
        // An app in a folder doesn't also need its own desktop icon.
        _items.value = _items.value.filterNot { it.type == ItemType.APP && it.pkg in pkgs }
        save()
    }

    fun addToFolder(id: Long, pkg: String) {
        val folder = _items.value.firstOrNull { it.id == id } ?: return
        setFolderApps(id, folder.pkgs + pkg)
    }

    fun removeFromFolder(id: Long, pkg: String) = update(id) { it.copy(pkgs = it.pkgs - pkg) }

    fun move(id: Long, c: Int, r: Int) = update(id) { it.copy(col = c, row = r) }

    fun resize(id: Long, w: Int, h: Int) = update(id) { it.copy(spanX = w, spanY = h) }

    private fun update(id: Long, f: (DesktopItem) -> DesktopItem) {
        _items.value = _items.value.map { if (it.id == id) f(it) else it }
        save()
    }

    fun remove(id: Long) {
        _items.value = _items.value.filterNot { it.id == id }
        save()
    }

    fun removeApp(pkg: String) {
        _items.value = _items.value
            .filterNot { it.type == ItemType.APP && it.pkg == pkg }
            .map { if (it.type == ItemType.FOLDER && pkg in it.pkgs) it.copy(pkgs = it.pkgs - pkg) else it }
        save()
    }

    /** After the grid shrinks, move anything that no longer fits. */
    fun reflow(cols: Int, rows: Int) {
        val misplaced = _items.value.filter { it.col + it.spanX > cols || it.row + it.spanY > rows }
        if (misplaced.isEmpty()) return
        _items.value = _items.value - misplaced.toSet()
        misplaced.forEach { item ->
            val w = item.spanX.coerceAtMost(cols)
            val h = item.spanY.coerceAtMost(rows)
            val spot = findFree(w, h, cols, rows) ?: findFree(1, 1, cols, rows)
            if (spot != null) {
                val fits = isFree(spot.first, spot.second, w, h, cols, rows)
                _items.value = _items.value + item.copy(
                    col = spot.first, row = spot.second,
                    spanX = if (fits) w else 1, spanY = if (fits) h else 1
                )
            }
        }
        save()
    }
}

// ---------------------------------------------------------------------------
// Widget hosting
// ---------------------------------------------------------------------------

object Widgets {
    private const val HOST_ID = 0x9A2E
    private var hostInstance: LauncherWidgetHost? = null

    fun host(context: Context): LauncherWidgetHost =
        hostInstance ?: LauncherWidgetHost(context.applicationContext, HOST_ID).also { hostInstance = it }
}

class LauncherWidgetHost(context: Context, id: Int) : AppWidgetHost(context, id) {
    override fun onCreateView(
        context: Context,
        appWidgetId: Int,
        appWidget: AppWidgetProviderInfo?,
    ): AppWidgetHostView = LongPressWidgetView(context)
}

/** A widget view that reports long-presses so widgets can be moved, resized and removed. */
class LongPressWidgetView(context: Context) : AppWidgetHostView(context) {
    var onLongPress: (() -> Unit)? = null
    private var longPressed = false
    private var downX = 0f
    private var downY = 0f
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private val trigger = Runnable {
        longPressed = true
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        onLongPress?.invoke()
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                longPressed = false
                downX = ev.x
                downY = ev.y
                postDelayed(trigger, ViewConfiguration.getLongPressTimeout().toLong())
            }
            MotionEvent.ACTION_MOVE ->
                if (abs(ev.x - downX) > slop || abs(ev.y - downY) > slop) removeCallbacks(trigger)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> removeCallbacks(trigger)
        }
        return longPressed
    }

    override fun requestDisallowInterceptTouchEvent(disallowIntercept: Boolean) {
        if (disallowIntercept) removeCallbacks(trigger)
        super.requestDisallowInterceptTouchEvent(disallowIntercept)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (longPressed) {
            if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
                longPressed = false
            }
            return true
        }
        return super.onTouchEvent(event)
    }
}
