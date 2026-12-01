package com.panel2.launcher

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class ThemeMode(val label: String) {
    SYSTEM("System"), LIGHT("Light"), DARK("Dark")
}

/** The light look; dark mode always uses Breeze Dark. */
enum class LightStyle(val label: String) {
    CLEARLOOKS("Clearlooks"), BREEZE("Breeze")
}

/** The dark look. */
enum class DarkStyle(val label: String) {
    KALI("Kali dark"), PARROT("Parrot dark"), BREEZE_DARK("Breeze Dark")
}

enum class Accent(val label: String, val argb: Long) {
    AUTO("Theme default", 0),
    BREEZE_BLUE("Breeze blue", 0xFF3DAEE9),
    BLUE("Blue", 0xFF3465A4),
    GREEN("Green", 0xFF4E9A06),
    ORANGE("Orange", 0xFFCE5C00),
    PURPLE("Purple", 0xFF75507B),
    RED("Red", 0xFFCC0000),
    GRAPHITE("Graphite", 0xFF555753),
}

/** GNOME 2 "Desktop Background" styles. */
enum class WallpaperStyle(val label: String) {
    ZOOM("Zoom"), FIT("Scale"), STRETCH("Stretch"), CENTER("Center"), TILE("Tile")
}

enum class Shading(val label: String) {
    SOLID("Solid"), HORIZONTAL("Horizontal gradient"), VERTICAL("Vertical gradient")
}

data class PanelSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accent: Accent = Accent.AUTO,
    val lightStyle: LightStyle = LightStyle.CLEARLOOKS,
    val darkStyle: DarkStyle = DarkStyle.KALI,
    val panelOpacity: Float = 1f,

    /** "system", "builtin:N", "colors", "image:<file name>" or legacy "custom". */
    val wallpaper: String = "builtin:0",
    val customWallpaper: String? = null,
    val wallpaperStyle: WallpaperStyle = WallpaperStyle.ZOOM,
    val colorPrimary: Long = 0xFF3465A4,
    val colorSecondary: Long = 0xFF204A87,
    val shading: Shading = Shading.VERTICAL,

    val use24h: Boolean = false,
    val showSeconds: Boolean = false,
    val showDate: Boolean = false,
    val showBattery: Boolean = true,
    val showNetwork: Boolean = true,
    val showTray: Boolean = true,
    val taskbarLabels: Boolean = false,
    val overlayEnabled: Boolean = true,
    val coverSystemBars: Boolean = true,
    val matchBarHeights: Boolean = true,
    val tallTopPanel: Boolean = true,
    val topHeight: Int = 30,
    val bottomHeight: Int = 44,
    val autoHideFullscreen: Boolean = false,
    val hideInLandscape: Boolean = false,
    val maxTasks: Int = 15,

    val windowedApps: Boolean = false,
    /** New windows fill the space between the panels (true) or float in a cascade (false). */
    val fillWorkArea: Boolean = true,
    /** Parrot-style title bars on app windows. */
    val windowChrome: Boolean = false,
    val fileManager: String? = null,

    val gridColumns: Int = 5,
    val gridRows: Int = 6,
    val showSpecialIcons: Boolean = true,
    val iconLabels: Boolean = true,

    val pinned: List<String> = emptyList(),
    val desktop: List<String> = emptyList(), // legacy, migrated into DesktopStore
    val hiddenIn: Set<String> = emptySet(),
    /** Apps hidden from the menus (hold a category for 2 seconds to see them). */
    val hiddenApps: Set<String> = emptySet(),
    /** App package -> menu category chosen by the user. */
    val categoryOverrides: Map<String, String> = emptyMap(),
)

/** GNOME 2's Applications menu categories. */
val StandardCategories = listOf(
    "Accessories", "Games", "Graphics", "Internet", "Office", "Programming",
    "Sound & Video", "System Tools", "Universal Access", "Other",
)

fun PanelSettings.categoryOf(app: AppEntry): String = categoryOverrides[app.pkg] ?: app.category

fun PanelSettings.allCategories(): List<String> =
    (StandardCategories + categoryOverrides.values).distinct()

object Keys {
    const val USE_24H = "use24h"
    const val SHOW_SECONDS = "showSeconds"
    const val SHOW_DATE = "showDate"
    const val SHOW_BATTERY = "showBattery"
    const val SHOW_NETWORK = "showNetwork"
    const val SHOW_TRAY = "showTray"
    const val TASKBAR_LABELS = "taskbarLabels"
    const val OVERLAY = "overlayEnabled"
    const val COVER_BARS = "coverSystemBars"
    const val MATCH_HEIGHTS = "matchBarHeights"
    const val TALL_TOP = "tallTopPanel"
    const val AUTO_HIDE = "autoHideFullscreen"
    const val HIDE_LANDSCAPE = "hideInLandscape"
    const val WINDOWED = "windowedApps"
    const val FILL_AREA = "fillWorkArea"
    const val CHROME = "windowChrome"
    const val SPECIAL_ICONS = "showSpecialIcons"
    const val ICON_LABELS = "iconLabels"
}

/** Settings shared by the home screen, the settings screen and the overlay service. */
object Prefs {
    private lateinit var sp: SharedPreferences
    private val _state = MutableStateFlow(PanelSettings())
    val state: StateFlow<PanelSettings> get() = _state

    private val listener =
        SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> _state.value = load() }

    fun init(context: Context) {
        if (::sp.isInitialized) return
        sp = context.applicationContext.getSharedPreferences("panel2", Context.MODE_PRIVATE)
        _state.value = load()
        sp.registerOnSharedPreferenceChangeListener(listener)
    }

    private fun list(key: String): List<String> =
        (sp.getString(key, "") ?: "").split(',').filter { it.isNotBlank() }

    private inline fun <reified T : Enum<T>> enumPref(key: String, default: T): T {
        val name = sp.getString(key, null) ?: return default
        return enumValues<T>().firstOrNull { it.name == name } ?: default
    }

    private fun load(): PanelSettings {
        val d = PanelSettings()
        return PanelSettings(
            themeMode = enumPref("theme", d.themeMode),
            accent = enumPref("accent", d.accent),
            lightStyle = enumPref("lightStyle", d.lightStyle),
            darkStyle = enumPref("darkStyle", d.darkStyle),
            panelOpacity = sp.getFloat("opacity", d.panelOpacity),
            wallpaper = sp.getString("wallpaper", null) ?: d.wallpaper,
            customWallpaper = sp.getString("customWallpaper", null),
            wallpaperStyle = enumPref("wallpaperStyle", d.wallpaperStyle),
            colorPrimary = sp.getLong("colorPrimary", d.colorPrimary),
            colorSecondary = sp.getLong("colorSecondary", d.colorSecondary),
            shading = enumPref("shading", d.shading),
            use24h = sp.getBoolean(Keys.USE_24H, d.use24h),
            showSeconds = sp.getBoolean(Keys.SHOW_SECONDS, d.showSeconds),
            showDate = sp.getBoolean(Keys.SHOW_DATE, d.showDate),
            showBattery = sp.getBoolean(Keys.SHOW_BATTERY, d.showBattery),
            showNetwork = sp.getBoolean(Keys.SHOW_NETWORK, d.showNetwork),
            showTray = sp.getBoolean(Keys.SHOW_TRAY, d.showTray),
            taskbarLabels = sp.getBoolean(Keys.TASKBAR_LABELS, d.taskbarLabels),
            overlayEnabled = sp.getBoolean(Keys.OVERLAY, d.overlayEnabled),
            coverSystemBars = sp.getBoolean(Keys.COVER_BARS, d.coverSystemBars),
            matchBarHeights = sp.getBoolean(Keys.MATCH_HEIGHTS, d.matchBarHeights),
            tallTopPanel = sp.getBoolean(Keys.TALL_TOP, d.tallTopPanel),
            topHeight = sp.getInt("topHeight", d.topHeight),
            bottomHeight = sp.getInt("bottomHeight", d.bottomHeight),
            autoHideFullscreen = sp.getBoolean(Keys.AUTO_HIDE, d.autoHideFullscreen),
            hideInLandscape = sp.getBoolean(Keys.HIDE_LANDSCAPE, d.hideInLandscape),
            maxTasks = sp.getInt("maxTasks", d.maxTasks),
            windowedApps = sp.getBoolean(Keys.WINDOWED, d.windowedApps),
            fillWorkArea = sp.getBoolean(Keys.FILL_AREA, d.fillWorkArea),
            windowChrome = sp.getBoolean(Keys.CHROME, d.windowChrome),
            fileManager = sp.getString("fileManager", null),
            gridColumns = sp.getInt("gridColumns", d.gridColumns),
            gridRows = sp.getInt("gridRows", d.gridRows),
            showSpecialIcons = sp.getBoolean(Keys.SPECIAL_ICONS, d.showSpecialIcons),
            iconLabels = sp.getBoolean(Keys.ICON_LABELS, d.iconLabels),
            pinned = list("pinned"),
            desktop = list("desktop"),
            hiddenIn = list("hiddenIn").toSet(),
            categoryOverrides = loadCategories(),
            hiddenApps = list("hiddenApps").toSet(),
        )
    }

    private fun loadCategories(): Map<String, String> = runCatching {
        val o = org.json.JSONObject(sp.getString("categories", null) ?: "{}")
        o.keys().asSequence().associateWith { o.getString(it) }
    }.getOrDefault(emptyMap())

    /** null resets the app to its automatic category. */
    fun setCategory(pkg: String, category: String?) {
        val map = loadCategories().toMutableMap()
        if (category.isNullOrBlank()) map.remove(pkg) else map[pkg] = category.trim()
        val o = org.json.JSONObject()
        map.forEach { (k, v) -> o.put(k, v) }
        edit { putString("categories", o.toString()) }
    }

    private fun edit(block: SharedPreferences.Editor.() -> Unit) {
        val editor = sp.edit()
        editor.block()
        editor.apply()
    }

    fun setTheme(mode: ThemeMode) = edit { putString("theme", mode.name) }
    fun setAccent(accent: Accent) = edit { putString("accent", accent.name) }
    fun setLightStyle(style: LightStyle) = edit { putString("lightStyle", style.name) }
    fun setDarkStyle(style: DarkStyle) = edit { putString("darkStyle", style.name) }
    fun setOpacity(value: Float) = edit { putFloat("opacity", value) }
    fun setMaxTasks(value: Int) = edit { putInt("maxTasks", value) }
    fun setFlag(key: String, value: Boolean) = edit { putBoolean(key, value) }
    fun setInt(key: String, value: Int) = edit { putInt(key, value) }
    fun setWallpaperStyle(style: WallpaperStyle) = edit { putString("wallpaperStyle", style.name) }
    fun setShading(shading: Shading) = edit { putString("shading", shading.name) }
    fun setColors(primary: Long, secondary: Long) = edit {
        putLong("colorPrimary", primary)
        putLong("colorSecondary", secondary)
    }
    fun setFileManager(pkg: String?) = edit {
        if (pkg == null) remove("fileManager") else putString("fileManager", pkg)
    }

    fun setWallpaper(key: String, customUri: String? = null) = edit {
        putString("wallpaper", key)
        if (customUri != null) putString("customWallpaper", customUri)
    }

    private fun toggle(key: String, pkg: String) {
        val current = list(key)
        val next = if (pkg in current) current - pkg else current + pkg
        edit { putString(key, next.joinToString(",")) }
    }

    fun togglePinned(pkg: String) = toggle("pinned", pkg)
    fun toggleHidden(pkg: String) = toggle("hiddenIn", pkg)
    fun toggleHiddenApp(pkg: String) = toggle("hiddenApps", pkg)
    fun clearLegacyDesktop() = edit { remove("desktop") }

    /**
     * Puts phone, messages, contacts, browser and camera on the desktop (once). Earlier builds
     * pinned them to the top panel, so they are taken off the panel here.
     */
    fun placeStarterApps(pkgs: List<String>, addToDesktop: (String) -> Unit) {
        if (sp.getBoolean("starterAppsOnDesktop", false)) return
        if (sp.getBoolean("seededLaunchers", false)) {
            val remaining = list("pinned").filterNot { it in pkgs }
            edit { putString("pinned", remaining.joinToString(",")) }
        }
        pkgs.forEach(addToDesktop)
        edit {
            putBoolean("starterAppsOnDesktop", true)
            putBoolean("seededLaunchers", true)
        }
    }

    /** Runs [block] the first time only. */
    fun once(key: String, block: () -> Unit) {
        if (sp.getBoolean("once_$key", false)) return
        block()
        edit { putBoolean("once_$key", true) }
    }
}
