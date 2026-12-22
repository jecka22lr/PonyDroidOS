/*
 * Copyright (C) 2026 PonyDroidOS
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * PonyDroidOS: added December 2026. Not part of upstream AudioRecorder.
 */

package com.dimowner.audiorecorder.pony

import android.Manifest
import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.IBinder
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.TextView
import android.widget.Toast
import com.dimowner.audiorecorder.R
import com.dimowner.audiorecorder.v2.audio.AudioRecordingService
import com.dimowner.audiorecorder.v2.audio.AudioRecordingServiceEvent
import com.dimowner.audiorecorder.v2.audio.RecordingServiceState
import com.dimowner.audiorecorder.v2.audio.RecordingState
import com.dimowner.audiorecorder.v2.data.model.ChannelCount
import com.dimowner.audiorecorder.v2.data.model.Record
import com.dimowner.audiorecorder.v2.data.model.RecordingFormat
import com.dimowner.audiorecorder.v2.data.model.SortOrder
import com.dimowner.audiorecorder.v2.data.model.StorageLocation
import org.ponydroidos.look.KeyBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/**
 * The keypad recorder: OK records and stops, # pauses, * opens the menu, down or 1 opens the
 * recordings. Recording runs in upstream's AudioRecordingService, so it goes on with the
 * screen off or the app in the background.
 */
class RecorderActivity : Activity() {

    private val scope = MainScope()
    private lateinit var deps: PonyDeps
    private lateinit var stateView: TextView
    private lateinit var timeView: TextView
    private lateinit var level: LevelView
    private lateinit var infoView: TextView
    private lateinit var destView: TextView
    private lateinit var lastView: TextView
    private lateinit var listHint: TextView
    private lateinit var keys: KeyBar

    private var service: AudioRecordingService? = null
    private var bound = false
    private var stateJob: Job? = null
    private var eventJob: Job? = null
    private var state = RecordingServiceState()
    private var startPending = false
    private var asked = false
    private var keysShown = false

    private val connection = object : ServiceConnection {
        /** Connected to the part that records. */
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            val svc = (binder as? AudioRecordingService.ServiceBinder)?.getService() ?: return
            service = svc
            stateJob?.cancel()
            stateJob = scope.launch { svc.recordingState.collect { show(it) } }
            eventJob?.cancel()
            eventJob = scope.launch { svc.event.collect { it?.let { e -> onEvent(e) } } }
        }

        /** That part is gone. */
        override fun onServiceDisconnected(name: ComponentName?) {
            service = null
            stateJob?.cancel(); eventJob?.cancel()
        }
    }

    /** Builds the screen. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.pony_recorder)
        deps = PonyDeps.get(this)
        stateView = findViewById(R.id.pony_state)
        timeView = findViewById(R.id.pony_time)
        level = findViewById(R.id.pony_level)
        infoView = findViewById(R.id.pony_info)
        destView = findViewById(R.id.pony_dest)
        lastView = findViewById(R.id.pony_last)
        listHint = findViewById(R.id.pony_list_hint)
        keys = findViewById(R.id.pony_keys)

        val prefs = deps.prefs()
        if (!prefs.isStorageLocationChosen || prefs.storageLocation != StorageLocation.PublicRecordings) {
            prefs.confirmStorageLocation(StorageLocation.PublicRecordings)
        }
        if (prefs.isFirstRun) prefs.confirmFirstRunExecuted()
        show(state)
    }

    /** On the screen: connect. */
    override fun onStart() {
        super.onStart()
        bound = bindService(Intent(this, AudioRecordingService::class.java), connection, Context.BIND_AUTO_CREATE)
        askPermissions()
    }

    /** Back on the screen: read again. */
    override fun onResume() {
        super.onResume()
        refreshInfo()
    }

    /** Off the screen: disconnect. A recording goes on. */
    override fun onStop() {
        super.onStop()
        stateJob?.cancel(); eventJob?.cancel()
        if (bound) { unbindService(connection); bound = false }
        service = null
    }

    /** Lets go of everything. */
    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
    }

    /** Asks for what recording needs. */
    private fun askPermissions() {
        if (asked) return
        val need = arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.READ_EXTERNAL_STORAGE)
            .filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (need.isNotEmpty()) {
            asked = true
            requestPermissions(need.toTypedArray(), 1)
        }
    }

    /** Allowed or not. */
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (startPending && checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            startPending = false
            startRecording()
        }
        refreshInfo()
    }

    /** Where recordings go, and the last one. */
    private class Info(val dir: File?, val fallback: Boolean, val last: Record?, val count: Int)

    /** Format line, destination, last recording and the count, read off the main thread. */
    private fun refreshInfo() {
        val prefs = deps.prefs()
        val fmt = prefs.settingRecordingFormat
        val khz = prefs.settingSampleRate.value / 1000f
        val rate = if (khz == khz.toInt().toFloat()) "${khz.toInt()} kHz" else String.format(Locale.ROOT, "%.1f kHz", khz)
        val third = if (fmt == RecordingFormat.Wav || fmt == RecordingFormat.ThreeGp) {
            getString(if (prefs.settingChannelCount == ChannelCount.Stereo) R.string.pony_stereo else R.string.pony_mono)
        } else {
            "${prefs.settingBitrate.value / 1000} kbps"
        }
        infoView.text = getString(R.string.pony_info_fmt, fmt.value.uppercase(Locale.ROOT), rate, third)
        scope.launch {
            val r = withContext(Dispatchers.IO) {
                val files = deps.files()
                if (!state.isRecording()) files.invalidateRecordingDir()
                val dir = files.getRecordingDir()
                val fallback = files.isUsingFallbackDirectory()
                if (!state.isRecording()) PonySync.sync(this@RecorderActivity, deps)
                val last = deps.records().getRecords(1, 1, SortOrder.DateDesc).firstOrNull()
                val count = deps.records().getRecordsCount()
                Info(dir, fallback, last, count)
            }
            destView.text = if (r.dir == null || r.fallback) getString(R.string.pony_saves_nowhere)
            else getString(R.string.pony_saves_to, PonyStorage.volumeLabel(this@RecorderActivity, r.dir),
                PonyStorage.relative(this@RecorderActivity, r.dir))
            lastView.text = if (state.isRecording()) "" else r.last?.let { getString(R.string.pony_last, it.name, PonyUi.time(it.durationMills)) } ?: ""
            listHint.text = getString(R.string.pony_open_list, r.count)
        }
    }

    /** Shows the time, the level and what the keys do. */
    private fun show(s: RecordingServiceState) {
        val was = state
        state = s
        val rec = s.isRecording()
        val paused = s.isPaused()
        stateView.setText(when {
            paused -> R.string.pony_paused
            rec -> R.string.pony_recording
            else -> R.string.pony_ready
        })
        stateView.setTextColor(if (rec) PonyUi.accent(this) else PonyUi.attrColor(this, android.R.attr.textColorSecondary))
        timeView.text = PonyUi.bigTime(if (rec) s.durationMills else 0)
        timeView.alpha = if (paused) 0.5f else 1f
        level.active = rec && !paused
        if (rec && !paused && s.recordingState == RecordingState.PROGRESS) level.push(s.amplitude)
        if (!rec && was.isRecording()) level.clear()
        if (rec) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (rec != was.isRecording() || paused != was.isPaused() || !keysShown) {
            keysShown = true
            keys.set(
                getString(R.string.pony_key_star), getString(R.string.pony_k_menu),
                getString(R.string.pony_key_ok), getString(if (rec) R.string.pony_k_stop else R.string.pony_k_record),
                if (rec) getString(R.string.pony_key_hash) else null, getString(if (paused) R.string.pony_k_resume else R.string.pony_k_pause),
            )
        }
    }

    /** Something went wrong or was finished. */
    private fun onEvent(e: AudioRecordingServiceEvent) {
        when (e) {
            is AudioRecordingServiceEvent.RecordingStopped -> {
                e.recordName?.let { Toast.makeText(this, getString(R.string.pony_saved, it), Toast.LENGTH_SHORT).show() }
                refreshInfo()
            }
            is AudioRecordingServiceEvent.ShowErrorSnack -> Toast.makeText(this, e.message, Toast.LENGTH_LONG).show()
            is AudioRecordingServiceEvent.ShowInfoSnack -> Toast.makeText(this, e.message, Toast.LENGTH_SHORT).show()
            else -> {}
        }
    }

    /** Starts or stops. */
    private fun toggleRecording() {
        if (state.isRecording()) service?.stopRecording() else startRecording()
    }

    /** Starts recording. */
    private fun startRecording() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            startPending = true
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.READ_EXTERNAL_STORAGE), 1)
            Toast.makeText(this, R.string.pony_need_mic, Toast.LENGTH_SHORT).show()
            return
        }
        deps.player().stop()
        AudioRecordingService.startServiceForeground(this)
    }

    /** Pauses or goes on. */
    private fun togglePause() {
        val svc = service ?: return
        if (!state.isRecording()) return
        if (state.isPaused()) svc.resumeRecording() else svc.pauseRecording()
    }

    /** Opens the recordings. */
    private fun openList() = startActivity(Intent(this, RecordingsActivity::class.java))

    /** Opens the settings. */
    private fun openSettings() = startActivity(Intent(this, PonySettingsActivity::class.java))

    /** The star menu. */
    private fun menu() {
        PonyUi.menu(this, getString(R.string.app_name), listOf(
            getString(R.string.pony_recordings), getString(R.string.pony_settings), getString(R.string.pony_about)
        )) { i ->
            when (i) {
                0 -> openList()
                1 -> openSettings()
                2 -> PonyUi.about(this)
            }
        }
    }

    /** The keys we handle ourselves. */
    private fun mine(keyCode: Int) = when (keyCode) {
        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
        KeyEvent.KEYCODE_POUND, KeyEvent.KEYCODE_STAR, KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_DPAD_DOWN,
        KeyEvent.KEYCODE_1, KeyEvent.KEYCODE_2 -> true
        else -> false
    }

    /** Our keys count when they are let go. */
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (mine(keyCode)) { event.startTracking(); return true }
        return super.onKeyDown(keyCode, event)
    }

    /** What the keys do. */
    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        if (!mine(keyCode) || event.isCanceled) return super.onKeyUp(keyCode, event)
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> toggleRecording()
            KeyEvent.KEYCODE_POUND -> togglePause()
            KeyEvent.KEYCODE_STAR, KeyEvent.KEYCODE_MENU -> menu()
            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_1 -> openList()
            KeyEvent.KEYCODE_2 -> openSettings()
        }
        return true
    }
}
