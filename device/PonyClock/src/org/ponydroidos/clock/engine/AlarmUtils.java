/*
 * Copyright (C) 2012 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License
 */

// PonyDroidOS, Dec 2026: changed for PonyClock (no androidx, no DataModel, own package).
package org.ponydroidos.clock.engine;

import android.content.Context;
import android.text.format.DateFormat;
import android.text.format.DateUtils;
import android.widget.Toast;


import org.ponydroidos.clock.R;
import static org.ponydroidos.t.Tr.tr;

import java.util.Calendar;
import java.util.Locale;

/**
 * Static utility methods for Alarms.
 */
public class AlarmUtils {

    public static String getFormattedTime(Context context, Calendar time) {
        final String skeleton = DateFormat.is24HourFormat(context) ? "EHm" : "Ehma";
        final String pattern = DateFormat.getBestDateTimePattern(Locale.getDefault(), skeleton);
        return (String) DateFormat.format(pattern, time);
    }

    public static String getFormattedTime(Context context, long timeInMillis) {
        final Calendar c = Calendar.getInstance();
        c.setTimeInMillis(timeInMillis);
        return getFormattedTime(context, c);
    }

    public static String getAlarmText(Context context, AlarmInstance instance,
            boolean includeLabel) {
        String alarmTimeStr = getFormattedTime(context, instance.getAlarmTime());
        return (instance.mLabel.isEmpty() || !includeLabel)
                ? alarmTimeStr
                : alarmTimeStr + " - " + instance.mLabel;
    }

    /** PonyDroidOS: "Rings in 2 d 7 h 53 min". */
    public static String formatElapsedTimeUntilAlarm(Context context, long delta) {
        if (delta < DateUtils.MINUTE_IN_MILLIS) return tr(R.string.rings_soon);
        final long remainder = delta % DateUtils.MINUTE_IN_MILLIS;
        delta += remainder == 0 ? 0 : (DateUtils.MINUTE_IN_MILLIS - remainder);
        long hours = delta / (1000 * 60 * 60);
        final long minutes = delta / (1000 * 60) % 60;
        final long days = hours / 24;
        hours = hours % 24;
        StringBuilder b = new StringBuilder();
        if (days > 0) b.append(tr(R.string.n_days, days)).append(' ');
        if (hours > 0) b.append(tr(R.string.n_hours, hours)).append(' ');
        if (minutes > 0) b.append(tr(R.string.n_minutes, minutes));
        return tr(R.string.rings_in, b.toString().trim());
    }

    public static void popAlarmSetToast(Context context, long alarmTime) {
        Toast.makeText(context, formatElapsedTimeUntilAlarm(context,
                alarmTime - System.currentTimeMillis()), Toast.LENGTH_LONG).show();
    }
}
