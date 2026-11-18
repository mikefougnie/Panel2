package com.panel2.launcher

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class ThemeMode(val label: String) {
    SYSTEM("System"), LIGHT("Light"), DARK("Dark")
}

enum class Accent(val label: String, val argb: Long) {
    BLUE("Blue", 0xFF3465A4),
    GREEN("Green", 0xFF4E9A06),
    ORANGE("Orange", 0xFFCE5C00),
    PURPLE("Purple", 0xFF75507B),
    RED("Red", 0xFFCC0000),
    GRAPHITE("Graphite", 0xFF555753),
}

data class PanelSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accent: Accent = Accent.BLUE,
    val panelOpacity: Float = 1f,
    /** "system", "custom" or "builtin:N" */
    val wallpaper: String = "builtin:0",
    val customWallpaper: String? = null,
    val use24h: Boolean = false,
    val showSeconds: Boolean = false,
    val showDate: Boolean = false,
    val showBattery: Boolean = true,
    val taskbarLabels: Boolean = true,
    val overlayEnabled: Boolean = true,
    val maxTasks: Int = 15,
    val pinned: List<String> = emptyList(),
    val desktop: List<String> = emptyList(),
    val hiddenIn: Set<String> = emptySet(),
)

object Keys {
    const val USE_24H = "use24h"
    const val SHOW_SECONDS = "showSeconds"
    const val SHOW_DATE = "showDate"
    const val SHOW_BATTERY = "showBattery"
    const val TASKBAR_LABELS = "taskbarLabels"
    const val OVERLAY = "overlayEnabled"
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

    private fun load() = PanelSettings(
        themeMode = ThemeMode.entries.firstOrNull { it.name == sp.getString("theme", null) }
            ?: ThemeMode.SYSTEM,
        accent = Accent.entries.firstOrNull { it.name == sp.getString("accent", null) }
            ?: Accent.BLUE,
        panelOpacity = sp.getFloat("opacity", 1f),
        wallpaper = sp.getString("wallpaper", null) ?: "builtin:0",
        customWallpaper = sp.getString("customWallpaper", null),
        use24h = sp.getBoolean(Keys.USE_24H, false),
        showSeconds = sp.getBoolean(Keys.SHOW_SECONDS, false),
        showDate = sp.getBoolean(Keys.SHOW_DATE, false),
        showBattery = sp.getBoolean(Keys.SHOW_BATTERY, true),
        taskbarLabels = sp.getBoolean(Keys.TASKBAR_LABELS, true),
        overlayEnabled = sp.getBoolean(Keys.OVERLAY, true),
        maxTasks = sp.getInt("maxTasks", 15),
        pinned = list("pinned"),
        desktop = list("desktop"),
        hiddenIn = list("hiddenIn").toSet(),
    )

    private fun edit(block: SharedPreferences.Editor.() -> Unit) {
        val editor = sp.edit()
        editor.block()
        editor.apply()
    }

    fun setTheme(mode: ThemeMode) = edit { putString("theme", mode.name) }
    fun setAccent(accent: Accent) = edit { putString("accent", accent.name) }
    fun setOpacity(value: Float) = edit { putFloat("opacity", value) }
    fun setMaxTasks(value: Int) = edit { putInt("maxTasks", value) }
    fun setFlag(key: String, value: Boolean) = edit { putBoolean(key, value) }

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
    fun toggleDesktop(pkg: String) = toggle("desktop", pkg)
    fun toggleHidden(pkg: String) = toggle("hiddenIn", pkg)
}
