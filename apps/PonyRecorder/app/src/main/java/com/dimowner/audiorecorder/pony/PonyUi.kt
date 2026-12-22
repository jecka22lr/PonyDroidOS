/*
 * Copyright (C) 2026 PonyDroidOS
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * PonyDroidOS: added December 2026. Not part of upstream AudioRecorder.
 */

package com.dimowner.audiorecorder.pony

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.util.TypedValue
import android.view.KeyEvent
import com.dimowner.audiorecorder.R
import java.util.Locale

/** Small helpers shared by the keypad screens. */
object PonyUi {

    /** A colour of the theme. */
    fun attrColor(context: Context, attr: Int): Int {
        val a = context.obtainStyledAttributes(intArrayOf(attr))
        try {
            return a.getColor(0, Color.GRAY)
        } finally {
            a.recycle()
        }
    }

    /** The accent colour. */
    fun accent(context: Context): Int = attrColor(context, android.R.attr.colorAccent)

    /** 0:07, 12:34, 1:02:03 */
    fun time(ms: Long): String {
        val s = (ms.coerceAtLeast(0) / 1000)
        val h = s / 3600; val m = (s % 3600) / 60; val sec = s % 60
        return if (h > 0) String.format(Locale.ROOT, "%d:%02d:%02d", h, m, sec)
        else String.format(Locale.ROOT, "%d:%02d", m, sec)
    }

    /** 00:07 on the big timer. */
    fun bigTime(ms: Long): String {
        val s = (ms.coerceAtLeast(0) / 1000)
        val h = s / 3600; val m = (s % 3600) / 60; val sec = s % 60
        return if (h > 0) String.format(Locale.ROOT, "%d:%02d:%02d", h, m, sec)
        else String.format(Locale.ROOT, "%02d:%02d", m, sec)
    }

    /** A size in words. */
    fun size(bytes: Long): String = when {
        bytes >= 1024L * 1024 -> String.format(Locale.ROOT, "%.1f MB", bytes / 1048576.0)
        bytes >= 1024 -> String.format(Locale.ROOT, "%d KB", bytes / 1024)
        else -> "$bytes B"
    }

    /**
     * A numbered menu: "1  Rename" and so on. The digit keys pick an item straight away,
     * the d-pad and OK work as in any list.
     */
    fun menu(activity: Activity, title: CharSequence?, items: List<String>, pick: (Int) -> Unit): AlertDialog {
        val labels = items.mapIndexed { i, s -> if (i < 9) "${i + 1}   $s" else s }.toTypedArray()
        val d = AlertDialog.Builder(activity, R.style.PonyTheme_Dialog)
            .setTitle(title)
            .setItems(labels) { _, which -> pick(which) }
            .create()
        d.setOnKeyListener { dlg, code, ev ->
            if (ev.action == KeyEvent.ACTION_UP && code >= KeyEvent.KEYCODE_1 && code <= KeyEvent.KEYCODE_9) {
                val i = code - KeyEvent.KEYCODE_1
                if (i < items.size) { dlg.dismiss(); pick(i) }
                true
            } else code >= KeyEvent.KEYCODE_1 && code <= KeyEvent.KEYCODE_9
        }
        d.show()
        return d
    }

    /** Shows whose work this is and under which licence. */
    fun about(activity: Activity) {
        val version = try {
            activity.packageManager.getPackageInfo(activity.packageName, 0).versionName
        } catch (e: Exception) { "" }
        val msg = activity.getString(R.string.pony_version) + " " + version + "\n\n" +
            activity.getString(R.string.pony_about_text) + "\n\n" +
            activity.getString(R.string.pony_licence_text)
        AlertDialog.Builder(activity, R.style.PonyTheme_Dialog)
            .setTitle(R.string.app_name)
            .setMessage(msg)
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }
}
