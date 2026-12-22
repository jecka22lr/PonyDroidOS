/*
 * Copyright (C) 2026 PonyDroidOS
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * PonyDroidOS: added December 2026. Not part of upstream AudioRecorder.
 */

package com.dimowner.audiorecorder.pony

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.dimowner.audiorecorder.ARApplication
import com.dimowner.audiorecorder.audio.AudioDecoder
import com.dimowner.audiorecorder.v2.data.model.Record
import timber.log.Timber
import java.io.File

/**
 * Keeps the list in step with the recordings folders, so recordings made on the outer screen
 * (Outer Lab) or copied in show up here, and ones deleted elsewhere go away.
 */
object PonySync {

    private val AUDIO = setOf("m4a", "mp4", "aac", "wav", "3gp", "amr", "mp3", "ogg", "opus", "flac")

    @Volatile private var busy = false

    /** Runs on a background thread. Returns true when the list changed. */
    suspend fun sync(context: Context, deps: PonyDeps): Boolean {
        if (busy) return false
        busy = true
        try {
            val records = deps.records()
            val all = records.getAllRecords() + records.getMovedToRecycleRecords()
            val known = HashSet<String>(all.size * 2)
            for (r in all) known.add(r.path)
            var changed = false

            val dirs = PonyStorage.allDirs(context)
            for (dir in dirs) {
                val files = dir.listFiles() ?: continue
                for (f in files) {
                    if (!f.isFile || f.name.startsWith(".")) continue
                    if (f.extension.lowercase() !in AUDIO) continue
                    if (f.length() == 0L) continue
                    // Still being written by someone (a recording in progress).
                    if (System.currentTimeMillis() - f.lastModified() < 3000) continue
                    if (f.absolutePath in known) continue
                    if (add(records, f)) changed = true
                }
            }

            // Rows whose file was deleted elsewhere, on a volume that is still there.
            val mounted = PonyStorage.cardRoots(context) + PonyStorage.primaryRoot()
            val dirPaths = dirs.map { it.absolutePath + "/" }
            val recording = deps.prefs().recordedRecordId
            for (r in all) {
                if (r.isMovedToRecycle || r.id == recording) continue
                if (dirPaths.none { r.path.startsWith(it) }) continue
                if (mounted.none { r.path.startsWith(it.absolutePath + "/") }) continue
                if (!File(r.path).exists()) {
                    records.deleteLostRecord(r.id)
                    changed = true
                }
            }
            return changed
        } catch (e: Throwable) {
            Timber.w(e, "Sync failed")
            return false
        } finally {
            busy = false
        }
    }

    /** Adds a recording that was put in the folder by something else. */
    private suspend fun add(records: com.dimowner.audiorecorder.v2.data.RecordsDataSource, f: File): Boolean {
        return try {
            val info = AudioDecoder.readRecordInfo(f)
            val record = Record(
                id = 0,
                name = f.nameWithoutExtension,
                durationMills = if (info.duration >= 0) info.duration / 1000 else 0,
                created = f.lastModified(),
                added = System.currentTimeMillis(),
                removed = Long.MAX_VALUE,
                path = f.absolutePath,
                format = info.format,
                size = info.size,
                sampleRate = info.sampleRate,
                channelCount = info.channelCount,
                bitrate = info.bitrate,
                isBookmarked = false,
                isWaveformProcessed = false,
                isMovedToRecycle = false,
                amps = IntArray(ARApplication.longWaveformSampleCount),
                description = "",
            )
            records.insertRecord(record) > 0
        } catch (e: Throwable) {
            Timber.w(e, "Can't add %s", f)
            false
        }
    }

    /** The MediaStore row of a file, for sharing and for deleting files other apps own. */
    fun mediaUri(context: Context, path: String): Uri? {
        val files = MediaStore.Files.getContentUri("external")
        try {
            context.contentResolver.query(
                files, arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.VOLUME_NAME),
                MediaStore.MediaColumns.DATA + "=?", arrayOf(path), null
            )?.use { c ->
                if (c.moveToFirst()) {
                    val id = c.getLong(0)
                    val vol = c.getString(1) ?: "external"
                    return ContentUris.withAppendedId(MediaStore.Audio.Media.getContentUri(vol), id)
                }
            }
        } catch (e: Throwable) {
            Timber.w(e, "No MediaStore row for %s", path)
        }
        return null
    }
}
