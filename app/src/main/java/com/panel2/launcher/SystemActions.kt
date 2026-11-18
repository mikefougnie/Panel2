package com.panel2.launcher

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.widget.Toast

/** Intents for the Places menu, desktop icons and calendar, with Samsung-friendly fallbacks. */
object SystemActions {
    private const val STORAGE_AUTHORITY = "com.android.externalstorage.documents"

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

    fun files(context: Context): Array<Intent> = listOfNotNull(
        app(context, "com.sec.android.app.myfiles"),          // Samsung My Files
        app(context, "com.google.android.apps.nbu.files"),    // Files by Google
        Intent(Intent.ACTION_VIEW).setDataAndType(
            Uri.parse("content://$STORAGE_AUTHORITY/root/primary"),
            "vnd.android.document/root"
        ),
    ).toTypedArray()

    fun folder(context: Context, name: String): Array<Intent> = arrayOf(
        Intent(Intent.ACTION_VIEW).setDataAndType(
            DocumentsContract.buildDocumentUri(STORAGE_AUTHORITY, "primary:$name"),
            DocumentsContract.Document.MIME_TYPE_DIR
        ),
        *files(context),
    )

    fun downloads(context: Context): Array<Intent> =
        arrayOf(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS), *files(context))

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
}
