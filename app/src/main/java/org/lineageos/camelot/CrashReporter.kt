/*
 * SPDX-FileCopyrightText: LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.camelot

import android.app.Activity
import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.os.Build
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.io.File

/**
 * LightningOS: saves the stack trace of a crash and shows it the next time the app opens,
 * so it can be copied without adb.
 */
object CrashReporter {
    private const val FILE = "last_crash.txt"

    fun install(app: Application) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                File(app.filesDir, FILE).writeText(
                    "Camelot ${runCatching {
                        app.packageManager.getPackageInfo(app.packageName, 0).versionName
                    }.getOrNull()} on ${Build.MANUFACTURER} ${Build.MODEL}, " +
                            "Android ${Build.VERSION.RELEASE}\n" +
                            "Thread: ${thread.name}\n\n" +
                            error.stackTraceToString()
                )
            }
            previous?.uncaughtException(thread, error)
        }
    }

    fun showIfAny(activity: Activity) {
        val file = File(activity.filesDir, FILE)
        if (!file.exists()) return
        val trace = runCatching { file.readText() }.getOrDefault("")
        file.delete()
        if (trace.isBlank()) return

        val padding = (20 * activity.resources.displayMetrics.density).toInt()
        val text = TextView(activity).apply {
            this.text = trace
            setTextIsSelectable(true)
            textSize = 11f
            typeface = android.graphics.Typeface.MONOSPACE
            setPadding(padding, padding / 2, padding, 0)
        }
        MaterialAlertDialogBuilder(activity)
            .setTitle("Camelot crashed last time")
            .setView(ScrollView(activity).apply { addView(text) })
            .setPositiveButton("Copy") { _, _ ->
                activity.getSystemService(ClipboardManager::class.java)
                    .setPrimaryClip(ClipData.newPlainText("Camelot crash", trace))
                Toast.makeText(activity, "Copied", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}
