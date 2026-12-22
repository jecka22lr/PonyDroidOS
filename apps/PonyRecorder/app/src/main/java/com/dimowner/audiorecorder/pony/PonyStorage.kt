/*
 * Copyright (C) 2026 PonyDroidOS
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * PonyDroidOS: added December 2026. Not part of upstream AudioRecorder.
 */

package com.dimowner.audiorecorder.pony

import com.dimowner.audiorecorder.R
import android.content.ContentValues
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import android.provider.MediaStore
import timber.log.Timber
import java.io.File

/**
 * Where recordings live, the same place the outer screen recorder (Outer Lab, RecScene.place) puts
 * them: the microSD card first when one is in and "Save to microSD" is on, internal storage
 * otherwise. On each volume Recordings/ is tried first and Music/Recordings/ after it (Android 11
 * only takes audio under Music/ and the like), with a probe file like Outer Lab's MediaStore insert.
 */
object PonyStorage {

    const val PREFS = "pony"
    const val KEY_SD = "pony_rec_sd"

    private val DIRS = arrayOf("Recordings", "Music/Recordings")

    /** Our settings. */
    fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Whether recordings go to the memory card when there is one. */
    fun useSd(context: Context): Boolean = prefs(context).getBoolean(KEY_SD, true)

    /** A mounted volume: its root folder and its MediaStore volume name. */
    class Vol(val root: File, val name: String)

    /** Mounted removable volumes (microSD), in the system's order. */
    fun cards(context: Context): List<Vol> {
        val out = ArrayList<Vol>()
        try {
            val sm = context.getSystemService(StorageManager::class.java)
            for (sv in sm.storageVolumes) {
                if (!sv.isRemovable || Environment.MEDIA_MOUNTED != sv.state) continue
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) continue
                val dir = sv.directory ?: continue
                val name = sv.mediaStoreVolumeName ?: continue
                out.add(Vol(dir, name))
            }
        } catch (e: Throwable) {
            Timber.w(e, "No card list")
        }
        return out
    }

    /** The memory cards. */
    fun cardRoots(context: Context): List<File> = cards(context).map { it.root }

    @Suppress("DEPRECATION")
    /** The phone's own storage. */
    fun primaryRoot(): File = Environment.getExternalStorageDirectory()

    /** Volumes in the order a recording tries them, like Outer Lab: card first (if on), then internal. */
    fun vols(context: Context): List<Vol> {
        val out = ArrayList<Vol>()
        if (useSd(context)) out.addAll(cards(context))
        out.add(Vol(primaryRoot(), MediaStore.VOLUME_EXTERNAL_PRIMARY))
        return out
    }

    /**
     * The folder new recordings go to, or null when nothing can be written. Each candidate is
     * probed the way Outer Lab saves: a pending audio/mp4 row with that RELATIVE_PATH in the
     * volume's audio collection (then deleted), so both apps land in the same folder.
     */
    fun recordsDir(context: Context): File? {
        val cr = context.contentResolver
        for (vol in vols(context)) {
            for (rel in DIRS) {
                try {
                    val v = ContentValues()
                    v.put(MediaStore.MediaColumns.DISPLAY_NAME, "pony-probe-" + System.nanoTime() + ".m4a")
                    v.put(MediaStore.MediaColumns.MIME_TYPE, "audio/mp4")
                    v.put(MediaStore.MediaColumns.IS_PENDING, 1)
                    v.put(MediaStore.MediaColumns.RELATIVE_PATH, "$rel/")
                    val u = cr.insert(MediaStore.Audio.Media.getContentUri(vol.name), v) ?: continue
                    try { cr.delete(u, null, null) } catch (ignored: Throwable) { }
                    val dir = File(vol.root, rel)
                    if (!dir.isDirectory) dir.mkdirs()
                    if (dir.isDirectory) return dir
                } catch (e: Throwable) {
                    Timber.d("Not %s/%s: %s", vol.name, rel, e.message)
                }
            }
        }
        return null
    }

    /** Next to [audioDir] on the same volume, for files the audio folders refuse (.3gp). */
    fun nonAudioDir(audioDir: File): File {
        var root = audioDir.parentFile
        if (audioDir.parentFile?.name == "Music") root = audioDir.parentFile?.parentFile
        return File(File(root, Environment.DIRECTORY_DOCUMENTS), "Recordings")
    }

    /** Every folder that can hold recordings, on every mounted volume (for the shared list). */
    fun allDirs(context: Context): List<File> {
        val out = ArrayList<File>()
        val vols = ArrayList<File>(cardRoots(context))
        vols.add(primaryRoot())
        for (root in vols) {
            for (rel in DIRS) out.add(File(root, rel))
            out.add(File(File(root, Environment.DIRECTORY_DOCUMENTS), "Recordings"))
        }
        return out
    }

    /** "microSD" or "Phone", for the destination line. */
    fun volumeLabel(context: Context, dir: File?): String {
        if (dir == null) return "?"
        val path = dir.absolutePath
        return if (cardRoots(context).any { path.startsWith(it.absolutePath + "/") }) "microSD" else context.getString(R.string.pony_phone)
    }

    /** The folder relative to its volume, e.g. Music/Recordings. */
    fun relative(context: Context, dir: File?): String {
        if (dir == null) return ""
        val path = dir.absolutePath
        for (root in cardRoots(context) + primaryRoot()) {
            val r = root.absolutePath + "/"
            if (path.startsWith(r)) return path.substring(r.length)
        }
        return path
    }
}
