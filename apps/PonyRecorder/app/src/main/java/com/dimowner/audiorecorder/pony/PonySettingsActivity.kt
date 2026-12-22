/*
 * Copyright (C) 2026 PonyDroidOS
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * PonyDroidOS: added December 2026. Not part of upstream AudioRecorder.
 */

@file:Suppress("DEPRECATION")

package com.dimowner.audiorecorder.pony

import android.app.Activity
import android.os.Bundle
import android.preference.ListPreference
import android.preference.Preference
import android.preference.PreferenceCategory
import android.preference.PreferenceFragment
import android.preference.SwitchPreference
import com.dimowner.audiorecorder.R
import com.dimowner.audiorecorder.v2.data.PrefsV2
import com.dimowner.audiorecorder.v2.data.model.ChannelCount
import com.dimowner.audiorecorder.v2.data.model.NameFormat
import com.dimowner.audiorecorder.v2.data.model.RecordingFormat
import java.util.Locale

/** Native Settings screen (DeviceDefault), writing straight into upstream's PrefsV2. */
class PonySettingsActivity : Activity() {

    /** Shows the one page there is. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        actionBar?.setDisplayHomeAsUpEnabled(false)
        if (savedInstanceState == null) {
            fragmentManager.beginTransaction().replace(android.R.id.content, Fragment()).commit()
        }
    }

    /** The list of settings. */
    class Fragment : PreferenceFragment() {
        private lateinit var prefs: PrefsV2
        private lateinit var rate: ListPreference
        private lateinit var bitrate: ListPreference
        private lateinit var channels: ListPreference
        private lateinit var format: ListPreference
        private lateinit var where: Preference

        /** Adds the rows. */
        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
            val ctx = activity
            prefs = PonyDeps.get(ctx).prefs()
            val screen = preferenceManager.createPreferenceScreen(ctx)
            preferenceScreen = screen

            val files = PreferenceCategory(ctx); files.setTitle(R.string.pony_s_files); screen.addPreference(files)
            val sd = SwitchPreference(ctx)
            sd.isPersistent = false
            sd.setTitle(R.string.pony_s_sd)
            sd.setSummaryOn(R.string.pony_s_sd_on)
            sd.setSummaryOff(R.string.pony_s_sd_off)
            sd.isChecked = PonyStorage.useSd(ctx)
            sd.setOnPreferenceChangeListener { _, v ->
                PonyStorage.prefs(ctx).edit().putBoolean(PonyStorage.KEY_SD, v as Boolean).apply()
                PonyDeps.get(ctx).files().invalidateRecordingDir()
                updateWhere(); true
            }
            files.addPreference(sd)
            where = Preference(ctx); where.setTitle(R.string.pony_s_where); where.isSelectable = false
            files.addPreference(where)
            val naming = list(files, R.string.pony_s_naming,
                listOf(NameFormat.Record, NameFormat.Date, NameFormat.DateUs, NameFormat.DateIso8601, NameFormat.Timestamp)
                    .map { it.name },
                listOf(R.string.pony_n_record, R.string.pony_n_date, R.string.pony_n_date_us, R.string.pony_n_iso, R.string.pony_n_ts)
                    .map { getString(it) },
                prefs.settingNamingFormat.name) { v -> prefs.settingNamingFormat = NameFormat.valueOf(v) }

            val rec = PreferenceCategory(ctx); rec.setTitle(R.string.pony_s_rec); screen.addPreference(rec)
            format = list(rec, R.string.pony_s_format, RecordingFormat.entries.map { it.name },
                RecordingFormat.entries.map { it.value.uppercase(Locale.ROOT) }, prefs.settingRecordingFormat.name) { v ->
                prefs.settingRecordingFormat = RecordingFormat.valueOf(v)
                fixCombos(); rebuildChoices()
            }
            rate = list(rec, R.string.pony_s_rate, emptyList(), emptyList(), "") { v ->
                prefs.settingSampleRate = prefs.settingRecordingFormat.config.supportedSampleRates.first { it.name == v }
            }
            bitrate = list(rec, R.string.pony_s_bitrate, emptyList(), emptyList(), "") { v ->
                prefs.settingBitrate = prefs.settingRecordingFormat.config.supportedBitRates.first { it.name == v }
            }
            channels = list(rec, R.string.pony_s_channels, emptyList(), emptyList(), "") { v ->
                prefs.settingChannelCount = ChannelCount.valueOf(v)
            }
            fixCombos(); rebuildChoices()

            val about = PreferenceCategory(ctx); about.setTitle(R.string.pony_s_about); screen.addPreference(about)
            val ver = Preference(ctx)
            ver.title = getString(R.string.app_name) + " " +
                ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName
            ver.setSummary(R.string.pony_about_text)
            ver.setOnPreferenceClickListener { PonyUi.about(ctx); true }
            about.addPreference(ver)
            updateWhere()
            naming.hashCode()
        }

        /** Shows where recordings go. */
        private fun updateWhere() {
            val ctx = activity ?: return
            Thread {
                val dir = PonyStorage.recordsDir(ctx)
                ctx.runOnUiThread {
                    where.summary = if (dir == null) getString(R.string.pony_saves_nowhere)
                    else PonyStorage.volumeLabel(ctx, dir) + ": " + PonyStorage.relative(ctx, dir)
                }
            }.start()
        }

        /** Keeps rate, bitrate and channels valid for the chosen format. */
        private fun fixCombos() {
            val cfg = prefs.settingRecordingFormat.config
            if (prefs.settingSampleRate !in cfg.supportedSampleRates) {
                prefs.settingSampleRate = cfg.supportedSampleRates.lastOrNull { it.value <= 44100 } ?: cfg.supportedSampleRates.first()
            }
            if (cfg.supportedBitRates.isNotEmpty() && prefs.settingBitrate !in cfg.supportedBitRates) {
                prefs.settingBitrate = cfg.supportedBitRates.lastOrNull { it.value <= 128000 } ?: cfg.supportedBitRates.first()
            }
            if (prefs.settingChannelCount !in cfg.supportedChannelCounts && cfg.supportedChannelCounts.isNotEmpty()) {
                prefs.settingChannelCount = cfg.supportedChannelCounts.first()
            }
        }

        /** Offers only what fits the chosen format. */
        private fun rebuildChoices() {
            val cfg = prefs.settingRecordingFormat.config
            fill(rate, cfg.supportedSampleRates.map { it.name },
                cfg.supportedSampleRates.map { (it.value / 1000f).toString().removeSuffix(".0") + " kHz" }, prefs.settingSampleRate.name)
            fill(bitrate, cfg.supportedBitRates.map { it.name },
                cfg.supportedBitRates.map { "${it.value / 1000} kbps" }, prefs.settingBitrate.name)
            bitrate.isEnabled = cfg.supportedBitRates.size > 1
            fill(channels, cfg.supportedChannelCounts.map { it.name },
                cfg.supportedChannelCounts.map { getString(if (it == ChannelCount.Stereo) R.string.pony_stereo else R.string.pony_mono) },
                prefs.settingChannelCount.name)
            channels.isEnabled = cfg.supportedChannelCounts.size > 1
            format.summary = prefs.settingRecordingFormat.value.uppercase(Locale.ROOT)
        }

        /** Puts choices in a setting. */
        private fun fill(p: ListPreference, values: List<String>, labels: List<String>, current: String) {
            p.entryValues = values.toTypedArray()
            p.entries = labels.toTypedArray()
            p.value = current
            val i = values.indexOf(current)
            p.summary = if (i >= 0) labels[i] else ""
        }

        /** A setting with a list of choices. */
        private fun list(
            cat: PreferenceCategory, title: Int, values: List<String>, labels: List<String>, current: String,
            set: (String) -> Unit,
        ): ListPreference {
            val p = ListPreference(activity)
            p.isPersistent = false
            p.key = "pony_l_$title"
            p.setTitle(title)
            p.dialogTitle = getString(title)
            cat.addPreference(p)
            fill(p, values, labels, current)
            p.setOnPreferenceChangeListener { pref, v ->
                set(v as String)
                val lp = pref as ListPreference
                val i = lp.entryValues.indexOf(v)
                lp.value = v
                lp.summary = if (i >= 0) lp.entries[i] else ""
                true
            }
            return p
        }
    }
}
