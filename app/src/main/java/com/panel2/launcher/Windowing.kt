package com.panel2.launcher

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Rect
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast

/**
 * Opens apps in free-floating windows. Android only allows this when freeform windows are
 * enabled (Developer options › "Enable freeform windows" and "Force activities to be resizable").
 */
object Windowing {
    private const val MODE_FULLSCREEN = 1
    private const val MODE_FREEFORM = 5
    private var cascade = 0

    fun freeformEnabled(context: Context): Boolean {
        val feature = context.packageManager.hasSystemFeature(PackageManager.FEATURE_FREEFORM_WINDOW_MANAGEMENT)
        val setting = try {
            Settings.Global.getInt(context.contentResolver, "enable_freeform_support", 0) == 1
        } catch (e: Exception) {
            false
        }
        return feature || setting
    }

    private fun setMode(options: ActivityOptions, mode: Int) {
        try {
            ActivityOptions::class.java
                .getMethod("setLaunchWindowingMode", Int::class.javaPrimitiveType)
                .invoke(options, mode)
        } catch (e: Throwable) {
            // Not available on this build; launch bounds alone still request a window.
        }
    }

    private fun windowBounds(context: Context): Rect {
        val area = workArea(context)
        // "Maximised": exactly the space between the two panels, so nothing hides under them.
        if (Prefs.state.value.fillWorkArea) return Rect(area)
        val density = context.resources.displayMetrics.density
        val step = (28 * density).toInt()
        val w = (area.width() * 0.86f).toInt()
        val h = (area.height() * 0.62f).toInt()
        val offset = (cascade++ % 5) * step
        val left = (area.left + (area.width() - w) / 2 - step * 2 + offset)
            .coerceIn(area.left, area.right - w)
        val top = (area.top + step + offset).coerceIn(area.top, area.bottom - h)
        return Rect(left, top, left + w, top + h)
    }

    fun windowedOptions(context: Context): Bundle {
        val options = ActivityOptions.makeBasic()
        setMode(options, MODE_FREEFORM)
        options.setLaunchBounds(windowBounds(context))
        return options.toBundle()
    }

    fun fullscreenOptions(): Bundle {
        val options = ActivityOptions.makeBasic()
        setMode(options, MODE_FULLSCREEN)
        return options.toBundle()
    }

    /** windowed: true = window, false = fullscreen, null = no preference. */
    fun start(context: Context, intent: Intent, windowed: Boolean?) {
        val i = Intent(intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            when (windowed) {
                true -> {
                    if (!freeformEnabled(context)) {
                        Toast.makeText(
                            context,
                            "Turn on freeform windows in Developer options to open apps in windows",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                    context.startActivity(i, windowedOptions(context))
                }
                false -> context.startActivity(i, fullscreenOptions())
                null -> context.startActivity(i)
            }
        } catch (e: Exception) {
            SystemActions.start(context, intent)
        }
    }
}
