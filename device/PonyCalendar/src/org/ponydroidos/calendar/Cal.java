// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.calendar;

import static org.ponydroidos.t.Tr.tr;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.TypedArray;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.provider.CalendarContract;
import android.provider.CalendarContract.Calendars;
import android.provider.CalendarContract.Events;
import android.provider.CalendarContract.Instances;
import android.text.format.DateUtils;
import android.view.KeyEvent;
import android.widget.Toast;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.WeekFields;
import java.util.ArrayList;
import java.util.Formatter;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** Shared bits: the provider queries, days as Julian numbers (as the provider counts them), theme colours, small dialogs. */
final class Cal {
    /** Only functions, nothing to make. */
    private Cal() {}

    static final int JULIAN_EPOCH = 2440588;   // Julian day of 1 Jan 1970
    static final String LOCAL_ACCOUNT = "Phone";

    /** A day as the number Android's calendar uses. */
    static int julian(LocalDate d) { return (int) (d.toEpochDay() + JULIAN_EPOCH); }
    /** Back from that number to a day. */
    static LocalDate date(int julian) { return LocalDate.ofEpochDay(julian - (long) JULIAN_EPOCH); }
    /** The time zone of the phone. */
    static ZoneId zone() { return ZoneId.systemDefault(); }
    /** When a day starts. */
    static long startOf(LocalDate d) { return d.atStartOfDay(zone()).toInstant().toEpochMilli(); }

    /** Our settings. */
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("calendar", 0); }
    /** Number settings are kept as text (the settings screen's lists store text). */
    static int num(Context c, String key, int def) {
        try { return Integer.parseInt(prefs(c).getString(key, String.valueOf(def))); } catch (RuntimeException e) { return def; }
    }

    /** The first day of the week: chosen, or as the language has it. */
    static DayOfWeek firstDay(Context c) {
        String s = prefs(c).getString("week_start", "auto");
        switch (s) {
            case "sat": return DayOfWeek.SATURDAY;
            case "sun": return DayOfWeek.SUNDAY;
            case "mon": return DayOfWeek.MONDAY;
            default: return WeekFields.of(Locale.getDefault()).getFirstDayOfWeek();
        }
    }

    // ---- theme

    /** A colour of the theme. */
    static int attr(Context c, int attr, int fallback) {
        TypedArray a = c.obtainStyledAttributes(new int[]{attr});
        int v = a.getColor(0, fallback); a.recycle(); return v;
    }
    /** The accent colour. */
    static int accent(Context c) { return attr(c, android.R.attr.colorAccent, 0xFF888888); }
    /** The colour of text. */
    static int primary(Context c) { return attr(c, android.R.attr.textColorPrimary, 0xFF888888); }
    /** The colour of small text. */
    static int secondary(Context c) { return attr(c, android.R.attr.textColorSecondary, 0xFF888888); }
    /** The colour behind everything. */
    static int background(Context c) { return attr(c, android.R.attr.colorBackground, 0xFF000000); }
    /** Black or white, whichever reads better on this colour. */
    static int on(int color) {
        double l = 0.2126 * Color.red(color) + 0.7152 * Color.green(color) + 0.0722 * Color.blue(color);
        return l > 150 ? 0xFF000000 : 0xFFFFFFFF;
    }
    /** A colour made see-through. */
    static int alpha(int color, int a) { return (color & 0xFFFFFF) | (a << 24); }
    /** Screen pixels for a size that is the same on every screen. */
    static int dp(Context c, float x) { return Math.round(x * c.getResources().getDisplayMetrics().density); }

    /** The d-pad focus: an accent tint with an accent bar on the left. Pressed looks the same. */
    static Drawable focusBg(Context c) { return new org.ponydroidos.look.PonyLook(c).selector(); }
    /** The key bar at the bottom of a screen: * on the left, OK in the middle, one more key on the right. */
    static org.ponydroidos.look.KeyBar keys(android.widget.LinearLayout root, CharSequence... keys) {
        org.ponydroidos.look.KeyBar b = new org.ponydroidos.look.KeyBar(root.getContext()); b.set(keys);
        root.addView(b, new android.widget.LinearLayout.LayoutParams(-1, -2)); return b;
    }

    /** A short message. */
    static void toast(Context c, String s) { Toast.makeText(c, s, Toast.LENGTH_SHORT).show(); }

    /** A list dialog. Items are numbered, and the number keys pick them. */
    static AlertDialog menu(Activity a, String title, String[] items, java.util.function.IntConsumer pick) {
        String[] shown = new String[items.length];
        for (int i = 0; i < items.length; i++) shown[i] = i < 9 ? (i + 1) + "   " + items[i] : items[i];
        AlertDialog d = new AlertDialog.Builder(a).setTitle(title).setItems(shown, (x, i) -> pick.accept(i)).create();
        d.setOnKeyListener((x, k, e) -> {
            if (k >= KeyEvent.KEYCODE_1 && k <= KeyEvent.KEYCODE_9 && k - KeyEvent.KEYCODE_1 < items.length) {
                if (e.getAction() == KeyEvent.ACTION_UP) { x.dismiss(); pick.accept(k - KeyEvent.KEYCODE_1); }
                return true;
            }
            return false;
        });
        d.show(); return d;
    }

    /** Asks before doing something. */
    static void confirm(Activity a, String title, String msg, String yes, Runnable r) {
        new AlertDialog.Builder(a).setTitle(title).setMessage(msg).setPositiveButton(yes, (d, i) -> r.run())
                .setNegativeButton(android.R.string.cancel, null).show();
    }

    // ---- time text

    /** When something is, in words. */
    static String when(Context c, long begin, long end, boolean allDay, boolean withDate) {
        int f = withDate ? DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_WEEKDAY | DateUtils.FORMAT_ABBREV_ALL : 0;
        if (!allDay) f |= DateUtils.FORMAT_SHOW_TIME;
        else if (!withDate) return tr(R.string.all_day);
        Formatter fm = new Formatter(new StringBuilder(50), Locale.getDefault());
        String s = DateUtils.formatDateRange(c, fm, begin, end, f, allDay ? "UTC" : zone().getId()).toString();
        return s.replace(" – ", " to ").replace("–", " to ");
    }
    /** A time, with 12 or 24 hours as set in Android. */
    static String time(Context c, long t) {
        return android.text.format.DateFormat.getTimeFormat(c).format(new java.util.Date(t));
    }
    /** A day in words; the year only when it isn't this one. */
    static String dayTitle(Context c, LocalDate d) {
        long t = startOf(d) + 12 * 3600_000L;
        return DateUtils.formatDateTime(c, t, DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_WEEKDAY
                | (d.getYear() == LocalDate.now().getYear() ? DateUtils.FORMAT_NO_YEAR : DateUtils.FORMAT_SHOW_YEAR));
    }

    // ---- calendars

    /** One calendar. */
    static final class CalInfo {
        long id; String name, account, type; int color, access; boolean shown;
        /** Whether we may change what is in it. */
        boolean writable() { return access >= Calendars.CAL_ACCESS_CONTRIBUTOR; }
        /** Whether it is only on this phone. */
        boolean local() { return CalendarContract.ACCOUNT_TYPE_LOCAL.equals(type); }
        /** What lists show. */
        @Override public String toString() { return name; }
    }

    /** The calendars that are switched off here. */
    static Set<String> hidden(Context c) {
        SharedPreferences p = prefs(c);
        if (!p.contains("hidden")) {   // first start: what was hidden before stays hidden
            Set<String> h = new HashSet<>();
            try (Cursor q = c.getContentResolver().query(Calendars.CONTENT_URI, new String[]{Calendars._ID}, Calendars.VISIBLE + "=0", null, null)) {
                while (q != null && q.moveToNext()) h.add(String.valueOf(q.getLong(0)));
            } catch (SecurityException e) { return h; }
            p.edit().putStringSet("hidden", h).apply();
        }
        return new HashSet<>(p.getStringSet("hidden", new HashSet<>()));
    }

    /** All calendars, or those we may write in. */
    static ArrayList<CalInfo> calendars(Context c, boolean writableOnly) {
        ArrayList<CalInfo> l = new ArrayList<>(); Set<String> h = hidden(c);
        String[] p = {Calendars._ID, Calendars.CALENDAR_DISPLAY_NAME, Calendars.ACCOUNT_NAME, Calendars.ACCOUNT_TYPE, Calendars.CALENDAR_COLOR, Calendars.CALENDAR_ACCESS_LEVEL};
        try (Cursor q = c.getContentResolver().query(Calendars.CONTENT_URI, p, writableOnly ? Calendars.CALENDAR_ACCESS_LEVEL + ">=" + Calendars.CAL_ACCESS_CONTRIBUTOR : null,
                null, Calendars.ACCOUNT_NAME + "," + Calendars.CALENDAR_DISPLAY_NAME)) {
            while (q != null && q.moveToNext()) {
                CalInfo i = new CalInfo(); i.id = q.getLong(0); i.name = q.getString(1); i.account = q.getString(2); i.type = q.getString(3);
                i.color = q.getInt(4) | 0xFF000000; i.access = q.getInt(5); i.shown = !h.contains(String.valueOf(i.id));
                if (i.name == null) i.name = i.account;
                l.add(i);
            }
        }
        return l;
    }

    /** The calendar new events go to: the one picked last time, else the first that can be written, else a new phone calendar. */
    static long defaultCalendar(Context c) {
        long want = prefs(c).getLong("default_cal", -1);
        ArrayList<CalInfo> l = calendars(c, true);
        for (CalInfo i : l) if (i.id == want) return want;
        for (CalInfo i : l) if (i.shown) return i.id;
        if (!l.isEmpty()) return l.get(0).id;
        return addLocal(c, tr(R.string.phone_calendar), accent(c));
    }

    /** Android only lets an account itself make and delete calendars; this says that we are the phone's own account. */
    static Uri asSync(Uri u, String account) {
        return u.buildUpon().appendQueryParameter(CalendarContract.CALLER_IS_SYNCADAPTER, "true")
                .appendQueryParameter(Calendars.ACCOUNT_NAME, account).appendQueryParameter(Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL).build();
    }

    /** A calendar that lives only on the phone (the way Etar makes them). */
    static long addLocal(Context c, String name, int color) {
        ContentValues v = new ContentValues();
        v.put(Calendars.ACCOUNT_NAME, LOCAL_ACCOUNT);
        v.put(Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL);
        v.put(Calendars.OWNER_ACCOUNT, LOCAL_ACCOUNT);
        v.put(Calendars.NAME, "pony_" + System.currentTimeMillis());
        v.put(Calendars.CALENDAR_DISPLAY_NAME, name);
        v.put(Calendars.CALENDAR_COLOR, color);
        v.put(Calendars.CALENDAR_ACCESS_LEVEL, Calendars.CAL_ACCESS_OWNER);
        v.put(Calendars.VISIBLE, 1);
        v.put(Calendars.SYNC_EVENTS, 1);
        v.put(Calendars.CALENDAR_TIME_ZONE, zone().getId());
        v.put(Calendars.CAN_ORGANIZER_RESPOND, 0);
        v.put(Calendars.CAN_MODIFY_TIME_ZONE, 1);
        v.put(Calendars.ALLOWED_REMINDERS, String.valueOf(CalendarContract.Reminders.METHOD_ALERT));
        Uri u = c.getContentResolver().insert(asSync(Calendars.CONTENT_URI, LOCAL_ACCOUNT), v);
        return u == null ? -1 : ContentUris.parseId(u);
    }

    /** Renames a calendar on this phone. */
    static void renameLocal(Context c, CalInfo i, String name) {
        ContentValues v = new ContentValues(); v.put(Calendars.CALENDAR_DISPLAY_NAME, name);
        c.getContentResolver().update(asSync(ContentUris.withAppendedId(Calendars.CONTENT_URI, i.id), i.account), v, null, null);
    }
    /** Deletes a calendar on this phone with all that is in it. */
    static void deleteLocal(Context c, CalInfo i) {
        c.getContentResolver().delete(asSync(ContentUris.withAppendedId(Calendars.CONTENT_URI, i.id), i.account), null, null);
        Upcoming.refresh(c);
    }
    /** How many appointments are in a calendar, to say so before it is deleted. */
    static int eventCount(Context c, long cal) {
        try (Cursor q = c.getContentResolver().query(Events.CONTENT_URI, new String[]{Events._ID}, Events.CALENDAR_ID + "=? AND " + Events.DELETED + "=0",
                new String[]{String.valueOf(cal)}, null)) { return q == null ? 0 : q.getCount(); }
    }

    // ---- instances

    /** One appointment on one day. */
    static final class Inst {
        long id, begin, end, cal; String title, where; boolean allDay, repeats; int color, startDay, endDay, startMin, endMin;
        /** The title, or that it has none. */
        String title() { return title == null || title.isEmpty() ? tr(R.string.no_title) : title; }
    }

    private static final String[] INST = {Instances.EVENT_ID, Instances.BEGIN, Instances.END, Instances.TITLE, Instances.ALL_DAY, Instances.DISPLAY_COLOR,
            Instances.CALENDAR_ID, Instances.EVENT_LOCATION, Instances.START_DAY, Instances.END_DAY, Instances.START_MINUTE, Instances.END_MINUTE,
            Instances.RRULE, Instances.ORIGINAL_ID};

    /** Every shown instance touching the Julian days from..to, ordered by day, all-day first, then time. */
    static ArrayList<Inst> load(Context c, int from, int to) {
        ArrayList<Inst> l = new ArrayList<>();
        Uri u = Instances.CONTENT_BY_DAY_URI.buildUpon().appendPath(String.valueOf(from)).appendPath(String.valueOf(to)).build();
        Set<String> h = hidden(c);
        String sel = h.isEmpty() ? null : Instances.CALENDAR_ID + " NOT IN (" + String.join(",", h) + ")";
        ContentResolver r = c.getContentResolver();
        try (Cursor q = r.query(u, INST, sel, null, Instances.START_DAY + "," + Instances.ALL_DAY + " DESC," + Instances.START_MINUTE + "," + Instances.TITLE)) {
            while (q != null && q.moveToNext()) {
                Inst i = new Inst(); i.id = q.getLong(0); i.begin = q.getLong(1); i.end = q.getLong(2); i.title = q.getString(3); i.allDay = q.getInt(4) != 0;
                i.color = q.getInt(5) | 0xFF000000; i.cal = q.getLong(6); i.where = q.getString(7); i.startDay = q.getInt(8); i.endDay = q.getInt(9);
                i.startMin = q.getInt(10); i.endMin = q.getInt(11); i.repeats = q.getString(12) != null || !q.isNull(13);
                l.add(i);
            }
        } catch (SecurityException e) { /* no permission yet */ }
        return l;
    }
}
