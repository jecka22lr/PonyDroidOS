// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.calendar;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Locale;

/** A small iCalendar (RFC 5545) reader: VEVENTs with summary, times (UTC, local with TZID, floating, all-day), duration,
 *  RRULE, EXDATE, location, description, UID and VALARM triggers before the start. Enough for files from other calendars. */
final class Ics {
    /** One appointment from a calendar file. */
    static final class Item {
        String uid, title = "", where = "", notes = "", rrule, tz, exdate;
        boolean allDay;
        long start, end;
        ArrayList<Integer> alarms = new ArrayList<>();
    }

    /** Reads all appointments from the file. */
    static ArrayList<Item> read(Reader in) throws IOException {
        ArrayList<String> lines = unfold(new BufferedReader(in));
        ArrayList<Item> out = new ArrayList<>();
        Item cur = null; boolean alarm = false; String duration = null; boolean hasEnd = false;
        for (String l : lines) {
            int colon = colon(l); if (colon < 0) continue;
            String head = l.substring(0, colon), value = l.substring(colon + 1);
            String[] parts = head.split(";");
            String name = parts[0].toUpperCase(Locale.ROOT);
            if (name.equals("BEGIN")) {
                if (value.equalsIgnoreCase("VEVENT")) { cur = new Item(); duration = null; hasEnd = false; }
                else if (value.equalsIgnoreCase("VALARM")) alarm = true;
                continue;
            }
            if (name.equals("END")) {
                if (value.equalsIgnoreCase("VALARM")) alarm = false;
                else if (value.equalsIgnoreCase("VEVENT") && cur != null) {
                    if (cur.start != 0) {
                        if (!hasEnd) cur.end = cur.start + (duration != null ? Ev.durationMillis(duration) : cur.allDay ? 86400_000L : 0);
                        if (cur.end < cur.start) cur.end = cur.start;
                        out.add(cur);
                    }
                    cur = null;
                }
                continue;
            }
            if (cur == null) continue;
            String tzid = param(parts, "TZID");
            boolean date = "DATE".equalsIgnoreCase(param(parts, "VALUE")) || value.trim().length() == 8;
            if (alarm) {
                if (name.equals("TRIGGER") && !"DATE-TIME".equalsIgnoreCase(param(parts, "VALUE")) && !"END".equalsIgnoreCase(param(parts, "RELATED"))) {
                    long ms = Ev.durationMillis(value.trim());
                    if (ms <= 0 && !cur.alarms.contains((int) (-ms / 60000))) cur.alarms.add((int) (-ms / 60000));
                }
                continue;
            }
            switch (name) {
                case "UID": cur.uid = value.trim(); break;
                case "SUMMARY": cur.title = text(value); break;
                case "LOCATION": cur.where = text(value); break;
                case "DESCRIPTION": cur.notes = text(value); break;
                case "RRULE": cur.rrule = value.trim(); break;
                case "DURATION": duration = value.trim(); break;
                case "DTSTART":
                    cur.allDay = date;
                    cur.tz = date ? "UTC" : value.trim().endsWith("Z") ? "UTC" : zone(tzid).getId();
                    cur.start = time(value.trim(), date, tzid); break;
                case "DTEND": cur.end = time(value.trim(), date, tzid); hasEnd = true; break;
                case "EXDATE":
                    StringBuilder ex = new StringBuilder(cur.exdate == null ? "" : cur.exdate + ",");
                    for (String v : value.split(",")) {
                        long t = time(v.trim(), date || v.trim().length() == 8, tzid);
                        if (ex.length() > 0 && ex.charAt(ex.length() - 1) != ',') ex.append(',');
                        ex.append(date || v.trim().length() == 8 ? DateTimeFormatter.BASIC_ISO_DATE.format(LocalDate.ofEpochDay(t / 86400_000L))
                                : DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").format(LocalDateTime.ofEpochSecond(t / 1000, 0, ZoneOffset.UTC)));
                    }
                    cur.exdate = ex.toString(); break;
            }
        }
        return out;
    }

    /** Long lines continue on lines starting with a blank. */
    private static ArrayList<String> unfold(BufferedReader r) throws IOException {
        ArrayList<String> out = new ArrayList<>(); String l; StringBuilder cur = null;
        while ((l = r.readLine()) != null) {
            if (l.startsWith("\uFEFF")) l = l.substring(1);
            if ((l.startsWith(" ") || l.startsWith("\t")) && cur != null) { cur.append(l, 1, l.length()); continue; }
            if (cur != null) out.add(cur.toString());
            cur = new StringBuilder(l);
            if (out.size() > 200_000) break;
        }
        if (cur != null) out.add(cur.toString());
        return out;
    }
    /** The colon after the property name and its parameters (quoted parameter values may hold colons). */
    private static int colon(String l) {
        boolean q = false;
        for (int i = 0; i < l.length(); i++) { char ch = l.charAt(i); if (ch == '"') q = !q; else if (ch == ':' && !q) return i; }
        return -1;
    }
    /** An extra on a line, for example the time zone. */
    private static String param(String[] parts, String key) {
        for (int i = 1; i < parts.length; i++) {
            int e = parts[i].indexOf('=');
            if (e > 0 && parts[i].substring(0, e).equalsIgnoreCase(key)) return parts[i].substring(e + 1).replace("\"", "");
        }
        return null;
    }
    /** Takes out the backslashes these files put before commas and line ends. */
    private static String text(String v) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < v.length(); i++) {
            char ch = v.charAt(i);
            if (ch == '\\' && i + 1 < v.length()) { char n = v.charAt(++i); s.append(n == 'n' || n == 'N' ? '\n' : n); }
            else s.append(ch);
        }
        return s.toString().trim();
    }
    /** The time zone, or ours when the file names one nobody knows. */
    private static ZoneId zone(String tzid) {
        if (tzid != null) {
            String t = tzid.startsWith("/") ? tzid.substring(1) : tzid;
            try { return ZoneId.of(t); } catch (Exception ignored) {}
        }
        return Cal.zone();
    }
    /** All-day dates are UTC midnight, as Android stores them. */
    static long time(String v, boolean date, String tzid) {
        try {
            if (date || v.length() == 8) return LocalDate.parse(v.substring(0, 8), DateTimeFormatter.BASIC_ISO_DATE).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
            LocalDateTime t = LocalDateTime.parse(v.substring(0, 15), DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss"));
            return (v.endsWith("Z") ? t.atZone(ZoneOffset.UTC) : t.atZone(zone(tzid))).toInstant().toEpochMilli();
        } catch (Exception e) { return 0; }
    }
}
