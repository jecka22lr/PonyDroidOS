/*
 * Copyright (C) 2026 PonyDroidOS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.ponydroidos.tweaks;

import static org.ponydroidos.t.Tr.*;


import android.app.Activity;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.content.ContentResolver;
import android.media.AudioManager;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Toast;

/**
 * K8m: sound profiles, like old phones. Loud, Normal, Vibrate, Silent and Muted (total silence, media and alarms
 * too). Opened from a key: Tweaks > Keys > any key > Sound profiles. A plain system dialog, so it follows the theme.
 */
public class SoundProfiles extends Activity {
    static final String KEY = "pony_sound_profile", SAVED_RING = "pony_sp_ring", SAVED_NOTIF = "pony_sp_notif";
    static final String[] NAMES = {tr(R.string.loud), tr(R.string.normal), tr(R.string.vibrate), tr(R.string.silent), tr(R.string.muted)};
    static final String[] DESC = {tr(R.string.ringtone_and_notifications_at_full_volume), tr(R.string.your_usual_volumes), tr(R.string.vibrate_only),
            tr(R.string.no_ringtone_or_notification_sounds), tr(R.string.nothing_at_all_media_and_alarms_too)};

    /** Shows the list. */
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        String[] items = new String[NAMES.length];
        for (int i = 0; i < items.length; i++) items[i] = NAMES[i] + "\n" + DESC[i];
        new AlertDialog.Builder(this)
                .setTitle(tr(R.string.sound_profile))
                .setSingleChoiceItems(items, current(), (d, which) -> { apply(which); d.dismiss(); })
                .setNegativeButton(android.R.string.cancel, null)
                .setOnDismissListener(d -> finish())
                .show();
    }

    /** Which profile fits how the phone is set now. */
    int current() {
        ContentResolver r = getContentResolver();
        NotificationManager nm = getSystemService(NotificationManager.class);
        AudioManager am = getSystemService(AudioManager.class);
        if (nm.getCurrentInterruptionFilter() == NotificationManager.INTERRUPTION_FILTER_NONE) return 4;
        switch (am.getRingerMode()) {
            case AudioManager.RINGER_MODE_VIBRATE: return 2;
            case AudioManager.RINGER_MODE_SILENT: return 3;
            default: return Settings.Global.getInt(r, KEY, 1) == 0 ? 0 : 1;
        }
    }

    /** Uses a profile. */
    void apply(int to) {
        ContentResolver r = getContentResolver();
        AudioManager am = getSystemService(AudioManager.class);
        NotificationManager nm = getSystemService(NotificationManager.class);
        int from = current();
        try {
            if (from == 4 && to != 4) {   // leaving Muted: sound comes back
                nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL);
                am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0);
            }
            if (from == 0 && to != 0) {   // leaving Loud: the volumes from before
                int ring = Settings.Global.getInt(r, SAVED_RING, -1), notif = Settings.Global.getInt(r, SAVED_NOTIF, -1);
                if (ring >= 0) am.setStreamVolume(AudioManager.STREAM_RING, ring, 0);
                if (notif >= 0) am.setStreamVolume(AudioManager.STREAM_NOTIFICATION, notif, 0);
            }
            switch (to) {
                case 0:
                    if (from != 0) {
                        Settings.Global.putInt(r, SAVED_RING, am.getStreamVolume(AudioManager.STREAM_RING));
                        Settings.Global.putInt(r, SAVED_NOTIF, am.getStreamVolume(AudioManager.STREAM_NOTIFICATION));
                    }
                    am.setRingerMode(AudioManager.RINGER_MODE_NORMAL);
                    am.setStreamVolume(AudioManager.STREAM_RING, am.getStreamMaxVolume(AudioManager.STREAM_RING), 0);
                    am.setStreamVolume(AudioManager.STREAM_NOTIFICATION, am.getStreamMaxVolume(AudioManager.STREAM_NOTIFICATION), 0);
                    break;
                case 1: am.setRingerMode(AudioManager.RINGER_MODE_NORMAL); break;
                case 2: am.setRingerMode(AudioManager.RINGER_MODE_VIBRATE); break;
                case 3: am.setRingerMode(AudioManager.RINGER_MODE_SILENT); break;
                default:
                    am.setRingerMode(AudioManager.RINGER_MODE_SILENT);
                    nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_NONE);
                    am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, 0);
            }
            Settings.Global.putInt(r, KEY, to);
            // K9o: the boot animation plays its sound by the profile (it can't read Settings that early)
            Toast.makeText(this, NAMES[to], Toast.LENGTH_SHORT).show();
        } catch (Throwable e) {
            Toast.makeText(this, tr(R.string.couldnt_switch_to, NAMES[to]), Toast.LENGTH_SHORT).show();
        }
    }
}
