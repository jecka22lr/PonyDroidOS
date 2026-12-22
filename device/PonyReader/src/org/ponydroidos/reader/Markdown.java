// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.reader;

import android.graphics.Typeface;
import android.text.SpannableStringBuilder;

import java.io.IOException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Markdown as people write it in notes and READMEs. */
final class Markdown {
    private static final Pattern LIST = Pattern.compile("^(\\s*)([-*+]|\\d{1,9}[.)])\\s+(.*)$"), HEAD = Pattern.compile("^ {0,3}(#{1,6})\\s+(.*?)\\s*#*\\s*$");
    /** Goes through the lines and collects them into paragraphs, lists, tables and code. */
    static void read(String s, Load.Out out) throws IOException {
        String[] l = s.split("\r\n|\n|\r", -1); StringBuilder p = new StringBuilder(); Block now = null; int i = 0;
        if (l.length > 0 && l[0].equals("---")) for (int j = 1; j < l.length; j++) if (l[j].equals("---")) { i = j + 1; break; }   // the notes some programs put on top
        for (; i < l.length; i++) {
            String t = l[i], w = t.trim(); Matcher m;
            if (w.startsWith("```") || w.startsWith("~~~")) {
                now = end(p, now, out); String f = w.substring(0, 3); StringBuilder c = new StringBuilder(); while (++i < l.length && !l[i].trim().startsWith(f)) c.append(c.length() == 0 ? "" : "\n").append(l[i]);
                Block b = new Block(c); b.code = true; out.add(b); continue;
            }
            if (w.isEmpty()) { now = end(p, now, out); continue; }
            if (p.length() > 0 && now != null && now.bullet == null && !now.quote && w.matches("=+|-{2,}")) { now.head = w.charAt(0) == '=' ? 1 : 2; now = end(p, now, out); continue; }
            if (w.matches("([-*_])(\\s*\\1){2,}")) { now = end(p, now, out); Block b = new Block(); b.line = true; out.add(b); continue; }
            if ((m = HEAD.matcher(t)).matches()) { now = end(p, now, out); out.add(Block.head(inline(m.group(2)), m.group(1).length())); continue; }
            if (w.startsWith("|") || w.contains("|") && i + 1 < l.length && l[i + 1].trim().matches("\\|?\\s*:?-+:?\\s*(\\|\\s*:?-+:?\\s*)+\\|?")) {
                now = end(p, now, out); boolean first = true;
                for (; i < l.length && l[i].contains("|"); i++) {
                    String r = l[i].trim(); if (r.matches("[|:\\-\\s]+")) continue; if (r.startsWith("|")) r = r.substring(1); if (r.endsWith("|") && !r.endsWith("\\|")) r = r.substring(0, r.length() - 1);
                    String[] c = r.split("(?<!\\\\)\\|", -1); Block b = new Block(); b.cells = new CharSequence[c.length]; for (int k = 0; k < c.length; k++) { String x = c[k].trim().replace("\\|", "|"); b.cells[k] = inline(first && !x.isEmpty() ? "**" + x.replace("**", "") + "**" : x); } out.add(b); first = false;
                }
                i--; continue;
            }
            if ((m = LIST.matcher(t)).matches()) {
                now = end(p, now, out); now = new Block(); now.indent = Math.min(6, m.group(1).replace("\t", "    ").length() / 2 + 1); String x = m.group(3); now.bullet = Character.isDigit(m.group(2).charAt(0)) ? m.group(2) : "•";
                if (x.matches("\\[[ xX]\\] .*")) { now.bullet = x.charAt(1) == ' ' ? "☐" : "☑"; x = x.substring(4); } p.append(x); continue;
            }
            if (w.startsWith(">")) { if (now == null || !now.quote) { now = end(p, now, out); now = new Block(); now.quote = true; } String x = w.replaceAll("^(>\\s?)+", ""); if (p.length() > 0) p.append(' '); p.append(x); continue; }
            if (now == null) { now = new Block(); if (t.startsWith("    ") || t.startsWith("\t")) { now.code = true; StringBuilder c = new StringBuilder(); for (; i < l.length && (l[i].startsWith("    ") || l[i].startsWith("\t")); i++) c.append(c.length() == 0 ? "" : "\n").append(l[i].replaceFirst("^(    |\t)", "")); i--; now.text = c; out.add(now); now = null; continue; } }
            if (p.length() > 0) p.append(p.toString().endsWith("  ") || p.toString().endsWith("\\") ? "\n" : " "); p.append(t.replaceFirst("^\\s+", ""));
        }
        end(p, now, out);
    }
    /** The paragraph is complete. */
    private static Block end(StringBuilder p, Block b, Load.Out out) throws IOException { if (b != null && p.length() > 0) { b.text = inline(p.toString()); if (!b.empty()) out.add(b); } p.setLength(0); return null; }

    private static final Pattern IN = Pattern.compile("\\\\([\\\\`*_{}\\[\\]()#+\\-.!|~<>])|(`+)(.+?)\\2|!\\[([^\\]]*)\\]\\([^)]*\\)|\\[((?:[^\\[\\]]|\\[[^\\]]*\\])+)\\](?:\\([^)]*\\)|\\[[^\\]]*\\])|<(https?://[^>\\s]+)>|\\*\\*\\*(.+?)\\*\\*\\*|\\*\\*(.+?)\\*\\*|(?<!\\w)__(.+?)__(?!\\w)|\\*(\\S.*?)\\*|(?<!\\w)_(\\S.*?)_(?!\\w)|~~(.+?)~~|</?[a-zA-Z][^>]*>", Pattern.DOTALL);
    /** Text with its bold, italic, code and links. */
    static CharSequence inline(String s) { SpannableStringBuilder b = new SpannableStringBuilder(); in(s, 0, b, 0); return b; }
    /** One layer of that; marks can be inside each other, up to eight deep. */
    private static void in(String s, int f, SpannableStringBuilder b, int deep) {
        Matcher m = IN.matcher(s); int a = 0;
        while (deep < 8 && m.find()) {
            Load.put(b, plain(s.substring(a, m.start())), f); a = m.end();
            if (m.group(1) != null) Load.put(b, m.group(1), f); else if (m.group(3) != null) Load.put(b, m.group(3), f | Load.M); else if (m.group(4) != null) { if (!m.group(4).isEmpty()) Load.put(b, "[" + m.group(4) + "]", f | Load.I); }
            else if (m.group(5) != null) in(m.group(5), f | Load.U, b, deep + 1); else if (m.group(6) != null) Load.put(b, m.group(6), f | Load.U); else if (m.group(7) != null) in(m.group(7), f | Load.B | Load.I, b, deep + 1);
            else if (m.group(8) != null) in(m.group(8), f | Load.B, b, deep + 1); else if (m.group(9) != null) in(m.group(9), f | Load.B, b, deep + 1); else if (m.group(10) != null) in(m.group(10), f | Load.I, b, deep + 1); else if (m.group(11) != null) in(m.group(11), f | Load.I, b, deep + 1); else if (m.group(12) != null) in(m.group(12), f | Load.S, b, deep + 1);
            else if (m.group().matches("(?i)<br\\s*/?>")) b.append("\n");
        }
        Load.put(b, plain(s.substring(a)), f);
    }
    /** The few codes that stand for signs. */
    private static String plain(String s) { return s.indexOf('&') < 0 ? s : s.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&nbsp;", " ").replace("&amp;", "&"); }
}
