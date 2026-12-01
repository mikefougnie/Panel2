package com.panel2.launcher

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.provider.Settings
import kotlinx.coroutines.flow.MutableStateFlow

/** Live state shared between the overlay service and the home screen (same process). */
object PanelState {
    /** Apps in the taskbar, in the order they were opened. */
    val running = MutableStateFlow<List<String>>(emptyList())

    /** The app currently on screen, or null for the home screen. */
    val foreground = MutableStateFlow<String?>(null)

    val serviceConnected = MutableStateFlow(false)

    /** Troubleshooting: why the panels last hid, and the windows Android last reported. */
    val hideLog = MutableStateFlow<List<String>>(emptyList())
    val windowsDebug = MutableStateFlow("")

    @Volatile
    var service: PanelService? = null

    fun noteOpened(pkg: String, max: Int) {
        val current = running.value
        if (pkg in current) return
        var next = current + pkg
        while (next.size > max.coerceAtLeast(1)) {
            val oldest = next.firstOrNull { it != pkg } ?: break
            next = next - oldest
        }
        running.value = next
    }

    fun remove(pkg: String) {
        running.value = running.value - pkg
    }
}

/**
 * Notices when apps are closed (swiped away in Recents, "Close all", or finished) by watching
 * Android's activity events, which needs Usage access. Android gives no other way to know.
 */
object CloseTracker {
    private const val RESUMED = 1
    private const val PAUSED = 2
    private const val STOPPED = 23
    private const val DESTROYED = 24

    private var lastQuery = System.currentTimeMillis()
    private val alive = HashMap<String, MutableSet<String>>()

    /** Returns apps whose last open screen was closed since the previous call. */
    fun poll(context: Context): List<String> = runCatching {
        if (!UsageAccess.granted(context)) return@runCatching emptyList<String>()
        val usm = context.getSystemService(UsageStatsManager::class.java) ?: return@runCatching emptyList<String>()
        val now = System.currentTimeMillis()
        val events = usm.queryEvents(lastQuery - 1_000, now)
        lastQuery = now
        val closed = LinkedHashSet<String>()
        val e = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            val pkg = e.packageName ?: continue
            val cls = e.className ?: continue
            when (e.eventType) {
                RESUMED, PAUSED, STOPPED -> {
                    alive.getOrPut(pkg) { mutableSetOf() }.add(cls)
                    closed.remove(pkg)
                }
                DESTROYED -> {
                    val set = alive.getOrPut(pkg) { mutableSetOf() }
                    set.remove(cls)
                    if (set.isEmpty()) closed.add(pkg)
                }
            }
        }
        closed.toList()
    }.getOrDefault(emptyList())
}

/** Optional fallback: recent apps from Usage Access when the accessibility service is off. */
object UsageAccess {
    @Suppress("DEPRECATION")
    fun granted(context: Context): Boolean {
        val aom = context.getSystemService(AppOpsManager::class.java) ?: return false
        val mode = if (Build.VERSION.SDK_INT >= 29) {
            aom.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName
            )
        } else {
            aom.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    @Suppress("DEPRECATION")
    fun recentApps(context: Context, max: Int): List<String> = runCatching {
        val usm = context.getSystemService(UsageStatsManager::class.java)
        val end = System.currentTimeMillis()
        val events = usm.queryEvents(end - 4 * 60 * 60 * 1000L, end)
        val lastSeen = LinkedHashMap<String, Long>()
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND) {
                lastSeen[event.packageName] = event.timeStamp
            }
        }
        lastSeen.entries
            .filter { AppRepository.isLaunchable(it.key) }
            .sortedBy { it.value }
            .takeLast(max)
            .map { it.key }
    }.getOrDefault(emptyList())
}

fun isDefaultLauncher(context: Context): Boolean {
    val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
    return context.packageManager
        .resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)
        ?.activityInfo?.packageName == context.packageName
}

fun isServiceEnabled(context: Context): Boolean {
    val enabled = Settings.Secure.getString(
        context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    ) ?: return false
    val me = ComponentName(context, PanelService::class.java)
    return enabled.split(':').any { ComponentName.unflattenFromString(it) == me }
}
