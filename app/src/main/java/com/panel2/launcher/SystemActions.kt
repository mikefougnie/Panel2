package com.panel2.launcher

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.os.Environment
import java.io.File
import android.widget.Toast

/** Intents for the Places menu, desktop icons and calendar, using the chosen file manager. */
object SystemActions {
    private const val STORAGE_AUTHORITY = "com.android.externalstorage.documents"
    const val FILE_MANAGER_PLUS = "com.alphainventor.filemanager"

    /** File managers tried in order when none is chosen in Preferences. */
    val knownFileManagers = listOf(
        FILE_MANAGER_PLUS,                      // File Manager +
        "com.sec.android.app.myfiles",          // Samsung My Files
        "com.google.android.apps.nbu.files",    // Files by Google
        "com.mi.android.globalFileexplorer",
        "com.ghisler.android.TotalCommander",
        "com.lonelycatgames.Xplore",
    )

    /** Tries each intent in turn until one opens. */
    fun start(context: Context, vararg intents: Intent): Boolean {
        for (intent in intents) {
            try {
                context.startActivity(Intent(intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return true
            } catch (e: Exception) {
                // try the next one
            }
        }
        Toast.makeText(context, "No app available for that", Toast.LENGTH_SHORT).show()
        return false
    }

    private fun app(context: Context, pkg: String): Intent? =
        context.packageManager.getLaunchIntentForPackage(pkg)

    fun isInstalled(context: Context, pkg: String): Boolean = app(context, pkg) != null

    /** The file manager to use: the one chosen in Preferences, else the first known one installed. */
    fun fileManager(context: Context): String? {
        val chosen = Prefs.state.value.fileManager
        if (chosen != null && isInstalled(context, chosen)) return chosen
        return knownFileManagers.firstOrNull { isInstalled(context, it) }
    }

    fun files(context: Context): Array<Intent> {
        val fm = fileManager(context)
        return listOfNotNull(
            fm?.let { app(context, it) },
            Intent(Intent.ACTION_VIEW).setDataAndType(
                Uri.parse("content://$STORAGE_AUTHORITY/root/primary"),
                "vnd.android.document/root"
            ),
        ).toTypedArray()
    }

    /**
     * Opens a folder such as "Download" in the chosen file manager. There's no standard way to do
     * this on Android, so the common methods are tried in turn, using only ones the file manager
     * says it understands. Falls back to opening the file manager itself.
     */
    fun openFolder(context: Context, name: String) {
        val path = if (name.isEmpty()) Environment.getExternalStorageDirectory()
        else File(Environment.getExternalStorageDirectory(), name)
        val fm = fileManager(context)
        val pm = context.packageManager
        val folderIntents = mutableListOf<Intent>()
        if (fm == "com.sec.android.app.myfiles") {
            folderIntents += Intent("samsung.myfiles.intent.action.LAUNCH_MY_FILES")
                .setPackage(fm)
                .putExtra("samsung.myfiles.intent.extra.START_PATH", path.absolutePath)
        }
        val fileUri = Uri.fromFile(path)
        val docUri = DocumentsContract.buildDocumentUri(STORAGE_AUTHORITY, "primary:$name")
        val attempts = listOf(
            fileUri to "resource/folder",
            fileUri to "inode/directory",
            fileUri to "vnd.android.document/directory",
            docUri to DocumentsContract.Document.MIME_TYPE_DIR,
        )
        if (fm != null) {
            attempts.forEach { (uri, type) ->
                val i = Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, type)
                    .setPackage(fm)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                val handles = runCatching { pm.queryIntentActivities(i, 0).isNotEmpty() }.getOrDefault(false)
                if (handles) folderIntents += i
            }
        } else {
            // No file manager: Android's own Files screen can show a folder.
            folderIntents += Intent(Intent.ACTION_VIEW).setDataAndType(docUri, DocumentsContract.Document.MIME_TYPE_DIR)
        }
        for (i in folderIntents) {
            try {
                context.startActivity(Intent(i).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return
            } catch (e: Exception) {
                // try the next method
            }
        }
        val label = fm?.let { AppRepository.get(it)?.label } ?: "Your file manager"
        if (name.isNotEmpty()) {
            Toast.makeText(context, "$label can't be opened at a folder, so it opened normally", Toast.LENGTH_LONG).show()
        }
        start(context, *files(context))
    }

    fun gallery(context: Context): Array<Intent> = listOfNotNull(
        app(context, "com.sec.android.gallery3d"),
        Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_GALLERY),
        app(context, "com.google.android.apps.photos"),
    ).toTypedArray()

    fun music(context: Context): Array<Intent> = listOfNotNull(
        Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC),
        app(context, "com.sec.android.app.music"),
        app(context, "com.google.android.apps.youtube.music"),
    ).toTypedArray()

    fun calendar(context: Context): Array<Intent> = listOfNotNull(
        app(context, "com.samsung.android.calendar"),
        Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR),
        app(context, "com.google.android.calendar"),
    ).toTypedArray()

    fun alarms(context: Context): Array<Intent> = listOfNotNull(
        Intent(AlarmClock.ACTION_SHOW_ALARMS),
        app(context, "com.sec.android.app.clockpackage"),
        app(context, "com.google.android.deskclock"),
    ).toTypedArray()

    fun timers(context: Context): Array<Intent> =
        arrayOf(Intent(AlarmClock.ACTION_SHOW_TIMERS), *alarms(context))

    fun phone(context: Context): Array<Intent> = listOfNotNull(
        Intent(Intent.ACTION_DIAL),
        app(context, "com.samsung.android.dialer"),
        app(context, "com.google.android.dialer"),
    ).toTypedArray()

    fun messages(context: Context): Array<Intent> = listOfNotNull(
        app(context, "com.samsung.android.messaging"),
        Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING),
        app(context, "com.google.android.apps.messaging"),
    ).toTypedArray()

    fun contacts(context: Context): Array<Intent> = listOfNotNull(
        app(context, "com.samsung.android.app.contacts"),
        Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CONTACTS),
        app(context, "com.google.android.contacts"),
    ).toTypedArray()

    /** Package names for the starter desktop icons: phone, messages, contacts, browser, camera. */
    fun defaultLaunchers(context: Context): List<String> {
        val pm = context.packageManager
        fun resolve(intent: Intent): String? = runCatching {
            pm.resolveActivity(intent, 0)?.activityInfo?.packageName
        }.getOrNull()?.takeIf { it != "android" && isInstalled(context, it) }
        fun pick(intent: Intent?, vararg known: String): String? =
            intent?.let { resolve(it) } ?: known.firstOrNull { isInstalled(context, it) }
        return listOfNotNull(
            pick(Intent(Intent.ACTION_DIAL), "com.samsung.android.dialer", "com.google.android.dialer"),
            messagesPackage(context),
            pick(null, "com.samsung.android.app.contacts", "com.google.android.contacts"),
            pick(
                Intent(Intent.ACTION_VIEW, Uri.parse("https://www.example.com")),
                "com.sec.android.app.sbrowser", "com.android.chrome"
            ),
            pick(
                Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
                "com.sec.android.app.camera", "com.google.android.GoogleCamera"
            ),
        ).distinct()
    }

    /** The default SMS app, else Samsung Messages or Google Messages. */
    fun messagesPackage(context: Context): String? {
        val sms = runCatching { android.provider.Telephony.Sms.getDefaultSmsPackage(context) }.getOrNull()
        return listOfNotNull(sms, "com.samsung.android.messaging", "com.google.android.apps.messaging")
            .firstOrNull { isInstalled(context, it) }
    }
}
