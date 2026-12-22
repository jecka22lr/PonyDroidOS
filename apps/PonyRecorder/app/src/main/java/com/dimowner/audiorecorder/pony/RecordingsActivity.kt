/*
 * Copyright (C) 2026 PonyDroidOS
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * PonyDroidOS: added December 2026. Not part of upstream AudioRecorder.
 */

package com.dimowner.audiorecorder.pony

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.text.format.DateFormat
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.ImageView
import android.widget.ListView
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import com.dimowner.audiorecorder.R
import com.dimowner.audiorecorder.audio.player.AudioPlaybackService
import com.dimowner.audiorecorder.audio.player.PlayerContractNew
import com.dimowner.audiorecorder.exception.AppException
import com.dimowner.audiorecorder.v2.data.model.Record
import com.dimowner.audiorecorder.v2.data.model.SortOrder
import org.ponydroidos.look.KeyBar
import org.ponydroidos.look.PonyLook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Date
import java.util.Locale

/**
 * Recordings, newest first. OK plays or pauses the selected one, left and right seek 5 s,
 * # stops, * opens the actions, 1 to 5 run them directly.
 */
class RecordingsActivity : Activity() {

    companion object {
        /** The file the shared player has loaded, kept across screens. */
        @Volatile var playingPath: String? = null
        private const val SEEK_MS = 5000L
        private const val REQ_DELETE = 7
    }

    private val scope = MainScope()
    private lateinit var deps: PonyDeps
    private lateinit var list: ListView
    private lateinit var keys: KeyBar
    private val adapter = Adapter()
    private var items: List<Record> = emptyList()
    private var position = 0L
    private var pendingDelete: Record? = null
    private val dateFmt by lazy { DateFormat.getMediumDateFormat(this) }
    private val timeFmt by lazy { DateFormat.getTimeFormat(this) }

    private val callback = object : PlayerContractNew.PlayerCallback {
        override fun onStartPlay() = runOnUiThread { refreshRows() }
        override fun onPlayProgress(mills: Long) = runOnUiThread { position = mills; refreshRows() }
        override fun onPausePlay() = runOnUiThread { refreshRows() }
        override fun onSeek(mills: Long) = runOnUiThread { position = mills; refreshRows() }
        override fun onStopPlay() = runOnUiThread { position = 0; playingPath = null; refreshRows() }
        override fun onError(throwable: AppException) = runOnUiThread {
            playingPath = null; refreshRows()
            Toast.makeText(this@RecordingsActivity, R.string.pony_cant_play, Toast.LENGTH_SHORT).show()
        }
    }

    /** Shows the recordings. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.pony_recordings)
        deps = PonyDeps.get(this)
        list = findViewById(android.R.id.list)
        keys = findViewById(R.id.pony_keys)
        val empty = findViewById<TextView>(android.R.id.empty)
        empty.setText(R.string.pony_empty)
        list.emptyView = empty
        list.adapter = adapter
        list.itemsCanFocus = false
        list.selector = PonyLook(this).selector()
        list.setOnItemClickListener { _, _, pos, _ -> playPause(pos) }
        refreshRows()
    }

    /** On the screen: read them again. */
    override fun onStart() {
        super.onStart()
        deps.player().addPlayerCallback(callback)
        load(sync = true)
    }

    /** Off the screen: stop playing. */
    override fun onStop() {
        super.onStop()
        deps.player().removePlayerCallback(callback)
    }

    /** Lets go of everything. */
    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
    }

    /** Reads the recordings, first looking for new files if asked. */
    private fun load(sync: Boolean, select: Long = -1) {
        scope.launch {
            val first = withContext(Dispatchers.IO) { read() }
            show(first, select)
            if (sync) {
                val changed = withContext(Dispatchers.IO) { PonySync.sync(this@RecordingsActivity, deps) }
                if (changed) show(withContext(Dispatchers.IO) { read() }, select)
            }
        }
    }

    /** Existing files only, and never the one being recorded right now. */
    private suspend fun read(): List<Record> {
        val recording = deps.prefs().recordedRecordId
        return deps.records().getRecords(1, 2000, SortOrder.DateDesc)
            .filter { it.id != recording && File(it.path).exists() }
    }

    /** Shows them and goes to one of them. */
    private fun show(records: List<Record>, select: Long) {
        val keepId = if (select >= 0) select else items.getOrNull(list.selectedItemPosition)?.id ?: -1
        items = records
        adapter.notifyDataSetChanged()
        val i = items.indexOfFirst { it.id == keepId }
        if (items.isNotEmpty()) {
            list.requestFocus()
            list.setSelection(if (i >= 0) i else list.selectedItemPosition.coerceIn(0, items.size - 1))
        }
    }

    private var keysPlaying: Boolean? = null

    /** Shows again how far it has played. */
    private fun refreshRows() {
        val playing = deps.player().isPlaying()
        if (keysPlaying != playing) {
            keysPlaying = playing
            keys.set(
                getString(R.string.pony_key_star), getString(R.string.pony_k_menu),
                getString(R.string.pony_key_ok), getString(if (playing) R.string.pony_k_pause else R.string.pony_k_play),
                getString(R.string.pony_key_lr), getString(R.string.pony_k_seek),
            )
        }
        for (i in 0 until list.childCount) {
            val pos = list.firstVisiblePosition + i
            items.getOrNull(pos)?.let { bind(list.getChildAt(i), it) }
        }
    }

    /** The highlighted recording. */
    private fun selected(): Record? = items.getOrNull(list.selectedItemPosition)

    /** Plays or pauses. */
    private fun playPause(pos: Int) {
        val r = items.getOrNull(pos) ?: return
        val player = deps.player()
        if (r.path == playingPath && (player.isPlaying() || player.isPaused())) {
            if (player.isPlaying()) player.pause() else player.unpause()
            return
        }
        if (player.isPlaying() || player.isPaused()) player.stop()
        playingPath = r.path
        position = 0
        AudioPlaybackService.startServiceForeground(this, r.name, r.path, r.durationMills)
        refreshRows()
    }

    /** Goes back or on. */
    private fun seek(delta: Long) {
        val player = deps.player()
        if (playingPath == null || !(player.isPlaying() || player.isPaused())) return
        val r = items.firstOrNull { it.path == playingPath }
        val max = r?.durationMills ?: Long.MAX_VALUE
        val now = if (player.isPaused()) player.getPauseTime() else position
        player.seek((now + delta).coerceIn(0, (max - 500).coerceAtLeast(0)))
    }

    /** Stops playing. */
    private fun stopPlayback() {
        deps.player().stop()
    }

    private val actions get() = listOf(
        getString(R.string.pony_m_rename), getString(R.string.pony_m_share), getString(R.string.pony_m_details),
        getString(R.string.pony_m_delete), getString(R.string.pony_m_open)
    )

    /** The star menu. */
    private fun menu() {
        val r = selected() ?: return
        PonyUi.menu(this, r.name, actions) { act(it, r) }
    }

    /** Does what was picked in it. */
    private fun act(i: Int, r: Record) {
        when (i) {
            0 -> rename(r)
            1 -> share(r)
            2 -> details(r)
            3 -> confirmDelete(r)
            4 -> openWith(r)
        }
    }

    /** Gets an address other apps can read. */
    private fun uriFor(r: Record, then: (Uri?) -> Unit) {
        scope.launch { then(withContext(Dispatchers.IO) { PonySync.mediaUri(this@RecordingsActivity, r.path) }) }
    }

    /** What kind of sound the file is. */
    private fun mime(r: Record): String = when (File(r.path).extension.lowercase(Locale.ROOT)) {
        "wav" -> "audio/x-wav"
        "3gp" -> "audio/3gpp"
        "mp3" -> "audio/mpeg"
        "ogg", "opus" -> "audio/ogg"
        "flac" -> "audio/flac"
        "amr" -> "audio/amr"
        else -> "audio/mp4"
    }

    /** Shares it. */
    private fun share(r: Record) = uriFor(r) { uri ->
        if (uri == null) { Toast.makeText(this, R.string.pony_cant_play, Toast.LENGTH_SHORT).show(); return@uriFor }
        val send = Intent(Intent.ACTION_SEND).setType(mime(r)).putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        startActivity(Intent.createChooser(send, r.name))
    }

    /** Opens it in another app. */
    private fun openWith(r: Record) = uriFor(r) { uri ->
        if (uri == null) return@uriFor
        val view = Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime(r)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try { startActivity(Intent.createChooser(view, r.name)) } catch (e: Exception) {
            Toast.makeText(this, R.string.pony_cant_play, Toast.LENGTH_SHORT).show()
        }
    }

    /** Shows how long, how big and where it is. */
    private fun details(r: Record) {
        val f = File(r.path)
        val ch = if (r.channelCount == 2) getString(R.string.pony_stereo) else getString(R.string.pony_mono)
        val lines = listOf(
            r.name,
            PonyStorage.volumeLabel(this, f.parentFile) + ": " + PonyStorage.relative(this, f.parentFile),
            dateFmt.format(Date(r.created)) + " " + timeFmt.format(Date(r.created)),
            PonyUi.time(r.durationMills) + " · " + PonyUi.size(f.length()),
            r.format.uppercase(Locale.ROOT) + " · " + (r.sampleRate / 1000f).toString().removeSuffix(".0") + " kHz" +
                (if (r.bitrate > 0) " · ${r.bitrate / 1000} kbps" else "") + " · " + ch,
        )
        AlertDialog.Builder(this, R.style.PonyTheme_Dialog)
            .setTitle(R.string.pony_m_details)
            .setMessage(lines.joinToString("\n"))
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    /** Asks for a new name. */
    private fun rename(r: Record) {
        val edit = EditText(this)
        edit.setText(r.name)
        edit.setSingleLine()
        edit.imeOptions = EditorInfo.IME_ACTION_DONE
        edit.setSelectAllOnFocus(true)
        val pad = (20 * resources.displayMetrics.density).toInt()
        val box = android.widget.FrameLayout(this)
        box.setPadding(pad, pad / 2, pad, 0)
        box.addView(edit)
        val d = AlertDialog.Builder(this, R.style.PonyTheme_Dialog)
            .setTitle(R.string.pony_m_rename)
            .setView(box)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(android.R.string.ok) { _, _ -> doRename(r, edit.text.toString().trim()) }
            .create()
        edit.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_DONE) {
                d.dismiss(); doRename(r, edit.text.toString().trim()); true
            } else false
        }
        d.show()
        edit.requestFocus()
    }

    /** Renames it. */
    private fun doRename(r: Record, name: String) {
        if (name.isEmpty() || name == r.name) return
        if (r.path == playingPath) stopPlayback()
        scope.launch {
            val ok = withContext(Dispatchers.IO) { deps.records().renameRecord(r, name) }
            if (!ok) Toast.makeText(this@RecordingsActivity, R.string.pony_cant_rename, Toast.LENGTH_LONG).show()
            load(sync = false, select = r.id)
        }
    }

    /** Asks before deleting. */
    private fun confirmDelete(r: Record) {
        AlertDialog.Builder(this, R.style.PonyTheme_Dialog)
            .setTitle(R.string.pony_m_delete)
            .setMessage(getString(R.string.pony_delete_q, r.name))
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.pony_m_delete) { _, _ -> delete(r) }
            .show().getButton(AlertDialog.BUTTON_NEGATIVE).requestFocus()   // no deleting by a double press
    }

    /** Deletes it. */
    private fun delete(r: Record) {
        if (r.path == playingPath) stopPlayback()
        scope.launch {
            val gone = withContext(Dispatchers.IO) {
                val f = File(r.path)
                (f.delete() || !f.exists()).also { if (it) deps.records().deleteLostRecord(r.id) }
            }
            if (gone) {
                Toast.makeText(this@RecordingsActivity, R.string.pony_deleted, Toast.LENGTH_SHORT).show()
                load(sync = false)
                return@launch
            }
            // Made by another app (Outer Lab, a file manager): the system asks first.
            val uri = withContext(Dispatchers.IO) { PonySync.mediaUri(this@RecordingsActivity, r.path) }
            if (uri != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                try {
                    pendingDelete = r
                    val pi = MediaStore.createDeleteRequest(contentResolver, listOf(uri))
                    startIntentSenderForResult(pi.intentSender, REQ_DELETE, null, 0, 0, 0)
                    return@launch
                } catch (e: Exception) {
                    pendingDelete = null
                }
            }
            Toast.makeText(this@RecordingsActivity, R.string.pony_cant_delete, Toast.LENGTH_SHORT).show()
        }
    }

    @Deprecated("Deprecated in Java")
    /** Android's answer about a file that isn't ours. */
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_DELETE) return
        val r = pendingDelete ?: return
        pendingDelete = null
        scope.launch {
            val gone = withContext(Dispatchers.IO) {
                !File(r.path).exists() && deps.records().deleteLostRecord(r.id)
            }
            if (gone) Toast.makeText(this@RecordingsActivity, R.string.pony_deleted, Toast.LENGTH_SHORT).show()
            load(sync = false)
        }
    }

    /** The keys we handle ourselves. */
    private fun mine(keyCode: Int) = when (keyCode) {
        KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_POUND,
        KeyEvent.KEYCODE_STAR, KeyEvent.KEYCODE_MENU,
        KeyEvent.KEYCODE_1, KeyEvent.KEYCODE_2, KeyEvent.KEYCODE_3, KeyEvent.KEYCODE_4, KeyEvent.KEYCODE_5 -> true
        else -> false
    }

    /** All keys come by here first. */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val code = event.keyCode
        if (!mine(code)) return super.dispatchKeyEvent(event)
        if (code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT) {
            // Seek on every press and while held (key repeat).
            if (event.action == KeyEvent.ACTION_DOWN) seek(if (code == KeyEvent.KEYCODE_DPAD_LEFT) -SEEK_MS else SEEK_MS)
            return true
        }
        if (event.action != KeyEvent.ACTION_UP || event.isCanceled) return true
        when (code) {
            KeyEvent.KEYCODE_POUND -> stopPlayback()
            KeyEvent.KEYCODE_STAR, KeyEvent.KEYCODE_MENU -> menu()
            else -> selected()?.let { act(code - KeyEvent.KEYCODE_1, it) }
        }
        return true
    }

    /** Fills a row. */
    private fun bind(v: View, r: Record) {
        val name = v.findViewById<TextView>(R.id.pony_row_name)
        val sub = v.findViewById<TextView>(R.id.pony_row_sub)
        val icon = v.findViewById<ImageView>(R.id.pony_row_icon)
        val bar = v.findViewById<ProgressBar>(R.id.pony_row_progress)
        name.text = r.name
        val player = deps.player()
        val current = r.path == playingPath && (player.isPlaying() || player.isPaused())
        if (current) {
            val pos = if (player.isPaused()) player.getPauseTime() else position
            sub.text = PonyUi.time(pos) + " / " + PonyUi.time(r.durationMills)
            bar.visibility = View.VISIBLE
            bar.progress = if (r.durationMills > 0) (1000 * pos / r.durationMills).toInt() else 0
            icon.setImageResource(if (player.isPlaying()) R.drawable.pony_ic_pause else R.drawable.pony_ic_play)
        } else {
            val d = Date(r.created)
            sub.text = dateFmt.format(d) + " " + timeFmt.format(d) + " · " + PonyUi.time(r.durationMills) +
                (if (r.path.startsWith(PonyStorage.primaryRoot().absolutePath + "/")) "" else " · microSD")
            bar.visibility = View.GONE
            icon.setImageResource(R.drawable.pony_ic_wave)
        }
    }

    private inner class Adapter : BaseAdapter() {
        override fun getCount() = items.size
        override fun getItem(position: Int) = items[position]
        override fun getItemId(position: Int) = items[position].id
        override fun hasStableIds() = true
        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val v = convertView ?: layoutInflater.inflate(R.layout.pony_row, parent, false)
            bind(v, items[position])
            return v
        }
    }
}
