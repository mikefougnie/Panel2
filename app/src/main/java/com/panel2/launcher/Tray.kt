package com.panel2.launcher

import android.app.ActivityOptions
import android.app.Notification
import android.app.PendingIntent
import android.bluetooth.BluetoothManager
import android.content.ComponentName
import android.content.Context
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.telephony.TelephonyManager
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.flow.MutableStateFlow

data class TrayNotification(
    val key: String,
    val pkg: String,
    val appLabel: String,
    val icon: ImageBitmap?,
    /** true when [icon] is a monochrome status-bar icon that should be tinted. */
    val iconIsMask: Boolean,
    val title: String,
    val text: String,
    val time: Long,
    val intent: PendingIntent?,
    val clearable: Boolean,
    val autoCancel: Boolean,
)

/** The notification area ("system tray") next to the clock. */
object Tray {
    val notifications = MutableStateFlow<List<TrayNotification>>(emptyList())
    val connected = MutableStateFlow(false)

    @Volatile
    var service: TrayService? = null

    fun open(context: Context, n: TrayNotification) {
        try {
            val options = if (Build.VERSION.SDK_INT >= 34) {
                ActivityOptions.makeBasic()
                    .setPendingIntentBackgroundActivityStartMode(
                        ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                    )
                    .toBundle()
            } else {
                null
            }
            if (n.intent != null) {
                n.intent.send(context, 0, null, null, null, null, options)
            } else {
                AppRepository.launch(context, n.pkg)
            }
        } catch (e: Exception) {
            AppRepository.launch(context, n.pkg)
        }
        if (n.autoCancel) dismiss(n)
    }

    fun dismiss(n: TrayNotification) {
        runCatching { service?.cancelNotification(n.key) }
    }

    fun clearAll() {
        runCatching { service?.cancelAllNotifications() }
    }

    fun isAccessGranted(context: Context): Boolean {
        val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
            ?: return false
        val me = ComponentName(context, TrayService::class.java)
        return flat.split(':').any { ComponentName.unflattenFromString(it) == me }
    }
}

class TrayService : NotificationListenerService() {
    private val iconCache = HashMap<String, Pair<ImageBitmap?, Boolean>>()

    override fun onListenerConnected() {
        super.onListenerConnected()
        Tray.service = this
        Tray.connected.value = true
        refresh()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        if (Tray.service === this) Tray.service = null
        Tray.connected.value = false
        Tray.notifications.value = emptyList()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) = refresh()

    override fun onNotificationRemoved(sbn: StatusBarNotification?) = refresh()

    private fun isSummary(sbn: StatusBarNotification) =
        sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0

    private fun refresh() {
        val active: Array<StatusBarNotification> = try {
            activeNotifications ?: emptyArray()
        } catch (e: Exception) {
            emptyArray()
        }
        val groupsWithChildren = active.filter { !isSummary(it) }.map { it.groupKey }.toSet()
        val px = (24 * resources.displayMetrics.density).toInt()
        val liveKeys = HashSet<String>()

        val list = active
            .filter { !(isSummary(it) && it.groupKey in groupsWithChildren) }
            .filter { it.packageName != packageName }
            .sortedByDescending { it.postTime }
            .map { sbn ->
                val n = sbn.notification
                val extras = n.extras
                val cacheKey = "${sbn.key}:${n.smallIcon?.resId}"
                liveKeys += cacheKey
                val (icon, mask) = iconCache.getOrPut(cacheKey) { loadIcon(sbn, px) }
                TrayNotification(
                    key = sbn.key,
                    pkg = sbn.packageName,
                    appLabel = AppRepository.get(sbn.packageName)?.label ?: appLabel(sbn.packageName),
                    icon = icon,
                    iconIsMask = mask,
                    title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty(),
                    text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
                        ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString().orEmpty(),
                    time = sbn.postTime,
                    intent = n.contentIntent,
                    clearable = sbn.isClearable,
                    autoCancel = n.flags and Notification.FLAG_AUTO_CANCEL != 0,
                )
            }
        iconCache.keys.retainAll(liveKeys)
        Tray.notifications.value = list
    }

    private fun appLabel(pkg: String): String = try {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    } catch (e: Exception) {
        pkg
    }

    private fun loadIcon(sbn: StatusBarNotification, px: Int): Pair<ImageBitmap?, Boolean> {
        val small = try {
            sbn.notification.smallIcon?.loadDrawable(this)
        } catch (e: Exception) {
            null
        }
        if (small != null) {
            return runCatching { small.toBitmap(px, px).asImageBitmap() to true }
                .getOrDefault(null to false)
        }
        val app = AppRepository.get(sbn.packageName)?.icon
        return app to false
    }
}

/** Wi-Fi, mobile signal, Bluetooth and ringer state for the top panel. */
data class SysStatus(
    val wifiConnected: Boolean = false,
    val wifiEnabled: Boolean = false,
    val wifiLevel: Int = 0,
    val cellLevel: Int = -1,
    val airplane: Boolean = false,
    val bluetooth: Boolean = false,
    val ringerMode: Int = AudioManager.RINGER_MODE_NORMAL,
)

@Suppress("DEPRECATION")
fun readSysStatus(context: Context): SysStatus {
    var status = SysStatus()
    runCatching {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
        val onWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val wm = context.applicationContext.getSystemService(WifiManager::class.java)
        var level = 0
        if (onWifi && caps != null) {
            val rssi = if (Build.VERSION.SDK_INT >= 29) caps.signalStrength else wm?.connectionInfo?.rssi ?: -100
            level = if (rssi == Int.MIN_VALUE) {
                4
            } else if (Build.VERSION.SDK_INT >= 30 && wm != null) {
                val max = wm.maxSignalLevel.coerceAtLeast(1)
                (wm.calculateSignalLevel(rssi) * 4) / max
            } else {
                WifiManager.calculateSignalLevel(rssi, 5)
            }
        }
        status = status.copy(wifiConnected = onWifi, wifiEnabled = wm?.isWifiEnabled == true, wifiLevel = level)
    }
    runCatching {
        val tm = context.getSystemService(TelephonyManager::class.java)
        val hasSim = tm?.simState == TelephonyManager.SIM_STATE_READY
        val level = if (hasSim && Build.VERSION.SDK_INT >= 28) tm?.signalStrength?.level ?: 0 else -1
        status = status.copy(cellLevel = level)
    }
    runCatching {
        status = status.copy(
            airplane = Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1
        )
    }
    runCatching {
        val bt = context.getSystemService(BluetoothManager::class.java)?.adapter
        status = status.copy(bluetooth = bt?.isEnabled == true)
    }
    runCatching {
        val am = context.getSystemService(AudioManager::class.java)
        status = status.copy(ringerMode = am?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL)
    }
    return status
}
