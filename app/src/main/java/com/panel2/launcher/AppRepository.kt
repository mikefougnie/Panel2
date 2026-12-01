package com.panel2.launcher

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class AppEntry(
    val pkg: String,
    val label: String,
    val component: ComponentName,
    val icon: ImageBitmap,
    val category: String,
)

/** Installed, launchable apps with icons and GNOME-style menu categories. */
object AppRepository {
    private lateinit var appContext: Context
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _apps = MutableStateFlow<List<AppEntry>>(emptyList())
    val apps: StateFlow<List<AppEntry>> get() = _apps

    @Volatile
    private var byPackage: Map<String, AppEntry> = emptyMap()

    fun init(context: Context) {
        appContext = context.applicationContext
        refresh()
    }

    fun refresh() {
        scope.launch {
            val list = runCatching { loadApps() }.getOrDefault(_apps.value)
            byPackage = list.associateBy { it.pkg }
            _apps.value = list
        }
    }

    fun get(pkg: String): AppEntry? = byPackage[pkg]

    fun isLaunchable(pkg: String): Boolean =
        byPackage.containsKey(pkg) ||
            (byPackage.isEmpty() && pkg != appContext.packageName &&
                appContext.packageManager.getLaunchIntentForPackage(pkg) != null)

    /** windowed: true = open in a window, false = fullscreen, null = use the Preferences default. */
    fun launch(context: Context, pkg: String, windowed: Boolean? = null) {
        val entry = byPackage[pkg]
        val found: Intent? = if (entry != null) {
            Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(entry.component)
        } else {
            context.packageManager.getLaunchIntentForPackage(pkg)
        }
        val intent = found ?: return
        // RESET_TASK_IF_NEEDED brings an already-running app back instead of restarting it.
        intent.addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        val mode = windowed ?: if (Prefs.state.value.windowedApps) true else null
        Windowing.start(context, intent, mode)
    }

    private fun loadApps(): List<AppEntry> {
        val pm = appContext.packageManager
        val browsers = pm.queryIntentActivities(
            Intent(Intent.ACTION_VIEW, Uri.parse("http://example.com")), 0
        ).map { it.activityInfo.packageName }.toSet()
        val px = (48 * appContext.resources.displayMetrics.density).toInt()
        val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)

        return pm.queryIntentActivities(main, 0)
            .filter { it.activityInfo.packageName != appContext.packageName }
            .distinctBy { it.activityInfo.packageName }
            .mapNotNull { ri ->
                runCatching {
                    val ai = ri.activityInfo
                    val label = ri.loadLabel(pm).toString()
                    AppEntry(
                        pkg = ai.packageName,
                        label = label,
                        component = ComponentName(ai.packageName, ai.name),
                        icon = ri.loadIcon(pm).toBitmap(px, px).asImageBitmap(),
                        category = categoryFor(ai.applicationInfo, label, browsers),
                    )
                }.getOrNull()
            }
            .sortedBy { it.label.lowercase() }
    }

    private val accessoryWords = listOf(
        "calc", "clock", "note", "calendar", "camera", "file", "weather",
        "recorder", "translate", "keep", "reminder", "contacts", "compass", "flashlight"
    )
    private val internetWords = listOf(
        "phone", "message", "mail", "chat", "browser", "internet", "chrome", "drive", "meet"
    )

    private fun categoryFor(ai: ApplicationInfo, label: String, browsers: Set<String>): String {
        val l = label.lowercase()
        if (ai.packageName in browsers) return "Internet"
        val byManifest = when (ai.category) {
            ApplicationInfo.CATEGORY_GAME -> "Games"
            ApplicationInfo.CATEGORY_AUDIO, ApplicationInfo.CATEGORY_VIDEO -> "Sound & Video"
            ApplicationInfo.CATEGORY_IMAGE -> "Graphics"
            ApplicationInfo.CATEGORY_SOCIAL, ApplicationInfo.CATEGORY_NEWS -> "Internet"
            ApplicationInfo.CATEGORY_MAPS -> "Accessories"
            ApplicationInfo.CATEGORY_PRODUCTIVITY -> "Office"
            8 /* CATEGORY_ACCESSIBILITY, API 31 */ -> "Universal Access"
            else -> null
        }
        if (byManifest != null) return byManifest
        if (internetWords.any { it in l }) return "Internet"
        if (accessoryWords.any { it in l }) return "Accessories"
        if (l.contains("gallery") || l.contains("photo")) return "Graphics"
        if (l.contains("music") || l.contains("video") || l.contains("podcast")) return "Sound & Video"
        if (l.contains("setting") || l.contains("store") || l.contains("device care")) return "System Tools"
        return if (ai.flags and ApplicationInfo.FLAG_SYSTEM != 0) "System Tools" else "Other"
    }
}
