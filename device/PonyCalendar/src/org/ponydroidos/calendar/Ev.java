// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.calendar;

import static org.ponydroidos.t.Tr.tr;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract;
import android.provider.CalendarContract.Calendars;
import android.provider.CalendarContract.Events;
import android.provider.CalendarContract.Reminders;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Locale;

/** One event as the editor and the event screen see it. Times are local; all-day events are stored at UTC midnight as Android wants. */
final class Ev {
    long id = -1, cal = -1, origId = -1;
    String title = "", where = "", notes = "", rrule, tz, calName, account, accountType;
    boolean allDay, writable = true;
    LocalDateTime start, end;          // for all-day events: midnight of the first day and midnight after the last
    ArrayList<Integer> reminders = new ArrayList<>();
    int color;

    /** Reads an appointment with its reminders. */
    static Ev load(Context c, long id) {
        String[] p = {Events.TITLE, Events.DTSTART, Events.DTEND, Events.DURATION, Events.ALL_DAY, Events.RRULE, Events.EVENT_LOCATION, Events.DESCRIPTION,
                Events.CALENDAR_ID, Events.EVENT_TIMEZONE, Events.ORIGINAL_ID, Events.CALENDAR_DISPLAY_NAME, Events.ACCOUNT_NAME, Events.ACCOUNT_TYPE,
                Events.CALENDAR_ACCESS_LEVEL, Events.DISPLAY_COLOR};
        try (Cursor q = c.getContentResolver().query(ContentUris.withAppendedId(Events.CONTENT_URI, id), p, null, null, null)) {
            if (q == null || !q.moveToFirst()) return null;
            Ev e = new Ev(); e.id = id;
            e.title = s(q.getString(0)); e.allDay = q.getInt(4) != 0; e.rrule = q.getString(5); e.where = s(q.getString(6)); e.notes = s(q.getString(7));
            e.cal = q.getLong(8); e.tz = q.getString(9); e.origId = q.isNull(10) ? -1 : q.getLong(10); e.calName = q.getString(11); e.account = q.getString(12);
            e.accountType = q.getString(13); e.writable = q.getInt(14) >= Calendars.CAL_ACCESS_CONTRIBUTOR; e.color = q.getInt(15) | 0xFF000000;
            long s = q.getLong(1), end = q.isNull(2) ? s + durationMillis(q.getString(3)) : q.getLong(2);
            e.setTimes(s, Math.max(end, s));
            try (Cursor r = c.getContentResolver().query(Reminders.CONTENT_URI, new String[]{Reminders.MINUTES}, Reminders.EVENT_ID + "=?",
                    new String[]{String.valueOf(id)}, Reminders.MINUTES)) {
                while (r != null && r.moveToNext()) e.reminders.add(r.getInt(0));
            }
            return e;
        }
    }
    /** "" instead of nothing. */
    private static String s(String x) { return x == null ? "" : x; }

    /** Whole days are kept in world time, or they would shift when travelling. */
    ZoneId zone() { return allDay ? ZoneOffset.UTC : Cal.zone(); }
    /** Sets begin and end from the times Android stores. */
    void setTimes(long s, long e) {
        start = LocalDateTime.ofInstant(Instant.ofEpochMilli(s), zone());
        end = LocalDateTime.ofInstant(Instant.ofEpochMilli(e), zone());
    }
    /** The begin, the way Android stores it. */
    long startMillis() { return start.atZone(zone()).toInstant().toEpochMilli(); }
    /** The end, the way Android stores it. */
    long endMillis() { return end.atZone(zone()).toInstant().toEpochMilli(); }
    /** The last day it touches. */
    LocalDate lastDay() { return allDay || (end.toLocalTime().equals(java.time.LocalTime.MIDNIGHT) && end.isAfter(start)) ? end.toLocalDate().minusDays(1) : end.toLocalDate(); }

    /** RFC 5545 durations as the provider stores them: P1D, PT1H, P3600S, -P1W... */
    static long durationMillis(String d) {
        if (d == null) return 3600_000L;
        long sign = d.startsWith("-") ? -1 : 1, total = 0, n = 0; boolean time = false;
        for (char ch : d.toCharArray()) {
            if (Character.isDigit(ch)) { n = n * 10 + (ch - '0'); continue; }
            switch (ch) {
                case 'T': time = true; break;
                case 'W': total += n * 7 * 86400_000L; break;
                case 'D': total += n * 86400_000L; break;
                case 'H': total += n * 3600_000L; break;
                case 'M': if (time) total += n * 60_000L; break;
                case 'S': total += n * 1000L; break;
            }
            n = 0;
        }
        return sign * total;
    }

    // ---- repeats

    static final int R_NONE = 0, R_DAILY = 1, R_WEEKDAYS = 2, R_WEEKLY = 3, R_2WEEKS = 4, R_MONTHLY = 5, R_YEARLY = 6, R_CUSTOM = 7;

    /** A weekday in two letters, as the rules want it. */
    static String day2(DayOfWeek d) { return d.name().substring(0, 2); }
    /** Writes one of our kinds of repeating as a rule. */
    static String rule(int kind, LocalDate start) {
        switch (kind) {
            case R_DAILY: return "FREQ=DAILY";
            case R_WEEKDAYS: return "FREQ=WEEKLY;BYDAY=MO,TU,WE,TH,FR";
            case R_WEEKLY: return "FREQ=WEEKLY;BYDAY=" + day2(start.getDayOfWeek());
            case R_2WEEKS: return "FREQ=WEEKLY;INTERVAL=2;BYDAY=" + day2(start.getDayOfWeek());
            case R_MONTHLY: return "FREQ=MONTHLY;BYMONTHDAY=" + start.getDayOfMonth();
            case R_YEARLY: return "FREQ=YEARLY";
        }
        return null;
    }
    /** Which of our kinds a rule is, if any. */
    static int kind(String rrule, LocalDate start) {
        if (rrule == null || rrule.isEmpty()) return R_NONE;
        String r = norm(rrule);
        for (int k = R_DAILY; k <= R_YEARLY; k++) if (norm(rule(k, start)).equals(r)) return k;
        if (r.equals("FREQ=WEEKLY")) return R_WEEKLY;
        if (r.equals("FREQ=MONTHLY")) return R_MONTHLY;
        if (r.equals("FREQ=WEEKLY;INTERVAL=2")) return R_2WEEKS;
        return R_CUSTOM;
    }
    /** Parts sorted and WKST dropped, so equal rules compare equal. */
    private static String norm(String r) {
        ArrayList<String> l = new ArrayList<>();
        for (String p : r.toUpperCase(Locale.ROOT).split(";")) if (!p.isEmpty() && !p.startsWith("WKST=") && !p.equals("INTERVAL=1")) l.add(p);
        java.util.Collections.sort(l); return String.join(";", l);
    }
    /** The kinds of repeating in words, for this day. */
    static String[] kinds(LocalDate start) {
        String day = start.getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.getDefault());
        return new String[]{tr(R.string.r_none), tr(R.string.r_daily), tr(R.string.r_weekdays), tr(R.string.r_weekly, day), tr(R.string.r_2weeks, day),
                tr(R.string.r_monthly, start.getDayOfMonth()), tr(R.string.r_yearly)};
    }

    /** A rule in words, for any rule: "Every 2 weeks on Mon, Wed, 5 times". */
    static String describe(Context c, String rrule) {
        if (rrule == null || rrule.isEmpty()) return tr(R.string.r_none);
        String freq = "", by = "", count = null, until = null; int n = 1;
        for (String p : rrule.split(";")) {
            String[] kv = p.split("=", 2); if (kv.length < 2) continue;
            switch (kv[0].toUpperCase(Locale.ROOT)) {
                case "FREQ": freq = kv[1].toUpperCase(Locale.ROOT); break;
                case "INTERVAL": try { n = Integer.parseInt(kv[1]); } catch (NumberFormatException ignored) {} break;
                case "BYDAY": by = kv[1]; break;
                case "COUNT": count = kv[1]; break;
                case "UNTIL": until = kv[1]; break;
            }
        }
        String unit;
        switch (freq) {
            case "DAILY": unit = n == 1 ? tr(R.string.u_day) : tr(R.string.u_days, n); break;
            case "WEEKLY": unit = n == 1 ? tr(R.string.u_week) : tr(R.string.u_weeks, n); break;
            case "MONTHLY": unit = n == 1 ? tr(R.string.u_month) : tr(R.string.u_months, n); break;
            case "YEARLY": unit = n == 1 ? tr(R.string.u_year) : tr(R.string.u_years, n); break;
            default: return tr(R.string.r_custom);
        }
        StringBuilder s = new StringBuilder(tr(R.string.every, unit));
        if (!by.isEmpty()) {
            ArrayList<String> days = new ArrayList<>();
            for (String d : by.split(",")) {
                String code = d.replaceAll("[^A-Za-z]", "").toUpperCase(Locale.ROOT), num = d.replaceAll("[A-Za-z]", "");
                for (DayOfWeek w : DayOfWeek.values()) if (day2(w).equals(code))
                    days.add((num.isEmpty() ? "" : num + " ") + w.getDisplayName(TextStyle.SHORT, Locale.getDefault()));
            }
            if (!days.isEmpty()) s.append(' ').append(tr(R.string.on_days, String.join(", ", days)));
        }
        if (count != null) s.append(", ").append(tr(R.string.times, count));
        if (until != null && until.length() >= 8) {
            try { s.append(", ").append(tr(R.string.until_date, Cal.dayTitle(c, LocalDate.of(Integer.parseInt(until.substring(0, 4)),
                    Integer.parseInt(until.substring(4, 6)), Integer.parseInt(until.substring(6, 8)))))); } catch (Exception ignored) {}
        }
        return s.toString();
    }

    // ---- reminders

    static final int[] TIMED = {-1, 0, 1, 5, 10, 15, 30, 60, 120, 1440, 2880, 10080};
    static final int[] ALLDAY = {-1, 0, 360, 900, 2340, 9540};
    /** A reminder in words. */
    static String reminder(int m, boolean allDay) {
        if (m < 0) return tr(R.string.rem_none);
        if (allDay) {
            if (m == 0) return tr(R.string.rem_day_midnight);
            int days = (m + 1439) / 1440, at = days * 1440 - m;   // minutes after midnight on that day
            String t = String.format(Locale.ROOT, "%d:%02d", at / 60, at % 60);
            return days == 1 ? tr(R.string.rem_day_before, t) : tr(R.string.rem_days_before, days, t);
        }
        if (m == 0) return tr(R.string.rem_at_start);
        if (m % 10080 == 0) return m == 10080 ? tr(R.string.rem_week) : tr(R.string.rem_weeks, m / 10080);
        if (m % 1440 == 0) return m == 1440 ? tr(R.string.rem_day) : tr(R.string.rem_days, m / 1440);
        if (m % 60 == 0) return m == 60 ? tr(R.string.rem_hour) : tr(R.string.rem_hours, m / 60);
        return m == 1 ? tr(R.string.rem_minute) : tr(R.string.rem_minutes, m);
    }

    // ---- saving

    /** Whether it is only on this phone. */
    boolean local() { return CalendarContract.ACCOUNT_TYPE_LOCAL.equals(accountType); }

    /** What goes into Android's calendar. */
    private ContentValues values() {
        ContentValues v = new ContentValues();
        v.put(Events.TITLE, title); v.put(Events.EVENT_LOCATION, where); v.put(Events.DESCRIPTION, notes);
        v.put(Events.ALL_DAY, allDay ? 1 : 0);
        v.put(Events.EVENT_TIMEZONE, allDay ? "UTC" : tz != null && !"UTC".equals(tz) ? tz : Cal.zone().getId());
        v.put(Events.DTSTART, startMillis());
        v.put(Events.HAS_ALARM, reminders.isEmpty() ? 0 : 1);
        return v;
    }

    /** New or changed event (all of a repeating one). Returns the id. */
    long save(Context c, boolean remindersChanged) {
        ContentValues v = values();
        v.put(Events.CALENDAR_ID, cal);
        long ms = Math.max(endMillis() - startMillis(), 0);
        if (rrule != null && !rrule.isEmpty()) {
            v.put(Events.RRULE, rrule);
            v.put(Events.DURATION, allDay ? "P" + Math.max(1, ms / 86400_000L) + "D" : "P" + ms / 1000 + "S");
            v.putNull(Events.DTEND);
        } else {
            v.putNull(Events.RRULE); v.putNull(Events.DURATION); v.put(Events.DTEND, endMillis());
        }
        ContentResolver r = c.getContentResolver();
        if (id < 0) {
            Uri u = r.insert(Events.CONTENT_URI, v);
            if (u == null) return -1;
            id = ContentUris.parseId(u); remindersChanged = true;
        } else {
            r.update(ContentUris.withAppendedId(Events.CONTENT_URI, id), v, null, null);
        }
        if (remindersChanged) writeReminders(c, id);
        return id;
    }

    /** Only one day of a repeating event changes: Android keeps it as an exception to the series. */
    long saveOne(Context c, long seriesId, long instanceBegin, boolean remindersChanged) {
        ContentValues v = values();
        v.put(Events.ORIGINAL_INSTANCE_TIME, instanceBegin);
        v.put(Events.DTEND, endMillis());
        Uri u = c.getContentResolver().insert(ContentUris.withAppendedId(Events.CONTENT_EXCEPTION_URI, seriesId), v);
        if (u == null) return -1;
        long nid = ContentUris.parseId(u);
        if (remindersChanged) writeReminders(c, nid);
        return nid;
    }

    /** Stores the reminders anew. */
    private void writeReminders(Context c, long ev) {
        ContentResolver r = c.getContentResolver();
        r.delete(Reminders.CONTENT_URI, Reminders.EVENT_ID + "=?", new String[]{String.valueOf(ev)});
        for (int m : reminders) {
            ContentValues v = new ContentValues();
            v.put(Reminders.EVENT_ID, ev); v.put(Reminders.MINUTES, m); v.put(Reminders.METHOD, Reminders.METHOD_ALERT);
            r.insert(Reminders.CONTENT_URI, v);
        }
    }

    /** Delete the whole event. Phone calendars have no sync to finish a delete, so it goes through their sync door (as Etar does). */
    static void delete(Context c, long id, boolean local, String account) {
        Uri u = ContentUris.withAppendedId(Events.CONTENT_URI, id);
        c.getContentResolver().delete(local ? Cal.asSync(u, account) : u, null, null);
    }

    /** Take one day out of a repeating event. */
    static void cancelOne(Context c, long seriesId, long instanceBegin) {
        ContentValues v = new ContentValues();
        v.put(Events.ORIGINAL_INSTANCE_TIME, instanceBegin); v.put(Events.STATUS, Events.STATUS_CANCELED);
        c.getContentResolver().insert(ContentUris.withAppendedId(Events.CONTENT_EXCEPTION_URI, seriesId), v);
    }
}
