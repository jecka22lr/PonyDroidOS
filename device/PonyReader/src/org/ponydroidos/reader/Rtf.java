// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.reader;

import android.text.SpannableStringBuilder;

import java.io.IOException;
import java.nio.charset.Charset;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** RTF: the letters, bold, italic and underline. */
final class Rtf {
    private static final Set<String> HIDE = new HashSet<>(Arrays.asList("fonttbl", "colortbl", "stylesheet", "info", "pict", "header", "footer", "headerl", "headerr", "footerl", "footerr", "object", "themedata", "listtable", "listoverridetable", "generator", "xmlnstbl", "fldinst", "datastore", "latentstyles", "rsidtbl", "pntext", "listtext", "footnote"));
    /** Goes through the file once. Every { remembers the look of the text, every } brings it back. */
    static void read(byte[] d, Load.Out out) throws IOException {
        String s = new String(d, "ISO-8859-1"); int n = s.length(), i = 0, f = 0, uc = 1, eat = 0; boolean hide = false; Charset cs = Charset.forName("windows-1252"); ArrayDeque<int[]> st = new ArrayDeque<>(); SpannableStringBuilder b = new SpannableStringBuilder(); java.io.ByteArrayOutputStream hex = new java.io.ByteArrayOutputStream();
        while (i < n) {
            char c = s.charAt(i);
            if (!(c == '\\' && i + 1 < n && s.charAt(i + 1) == '\'') && hex.size() > 0) { Load.put(b, new String(hex.toByteArray(), cs), f); hex.reset(); }
            if (c == '{') { st.push(new int[]{f, hide ? 1 : 0, uc}); i++; continue; }
            if (c == '}') { if (!st.isEmpty()) { int[] o = st.pop(); f = o[0]; hide = o[1] == 1; uc = o[2]; } i++; continue; }
            if (c == '\r' || c == '\n') { i++; continue; }
            if (c != '\\') { int j = i; while (j < n && "\\{}\r\n".indexOf(s.charAt(j)) < 0) j++; int from = Math.min(j, i + eat); eat = 0; if (!hide) Load.put(b, s.substring(from, j), f); i = j; continue; }
            if (++i >= n) break; c = s.charAt(i);
            if (c == '\'') { if (i + 2 < n) { int x = Character.digit(s.charAt(i + 1), 16) * 16 + Character.digit(s.charAt(i + 2), 16); if (eat > 0) eat--; else if (!hide && x >= 0) hex.write(x); } i += 3; continue; }
            if (!Character.isLetter(c)) { i++; if (c == '*') hide = true; else if (hide) continue; else if (c == '~') b.append(' '); else if (c == '_') b.append('-'); else if ("\\{}".indexOf(c) >= 0) Load.put(b, String.valueOf(c), f); continue; }
            int j = i; while (j < n && Character.isLetter(s.charAt(j))) j++; String w = s.substring(i, j); int k = j; if (k < n && s.charAt(k) == '-') k++; while (k < n && s.charAt(k) >= '0' && s.charAt(k) <= '9') k++;
            Integer v = null; if (k > j) try { v = Integer.parseInt(s.substring(j, k)); } catch (NumberFormatException ignored) { } i = k < n && s.charAt(k) == ' ' ? k + 1 : k;
            if (HIDE.contains(w)) { hide = true; continue; }
            if (w.equals("bin")) { i = Math.min(n, i + Math.max(0, v == null ? 0 : v)); continue; }
            if (w.equals("ansicpg") && v != null) { try { cs = Charset.forName(v == 932 ? "Shift_JIS" : "windows-" + v); } catch (RuntimeException ignored) { } continue; }
            if (hide) continue; boolean on = v == null || v != 0;
            switch (w) {
                case "par": case "row": case "sect": case "page": out.add(new Block(b)); b = new SpannableStringBuilder(); break; case "line": b.append("\n"); break; case "tab": case "cell": b.append("\t"); break;
                case "pard": break; case "plain": f = 0; break; case "b": f = on ? f | Load.B : f & ~Load.B; break; case "i": f = on ? f | Load.I : f & ~Load.I; break; case "ul": f = on ? f | Load.U : f & ~Load.U; break; case "ulnone": f &= ~Load.U; break; case "strike": f = on ? f | Load.S : f & ~Load.S; break;
                case "uc": uc = v == null ? 1 : v; break; case "u": if (v != null) { Load.put(b, String.valueOf((char) (v & 0xFFFF)), f); eat = uc; } break;
                case "emdash": b.append('\u2014'); break; case "endash": b.append('\u2013'); break; case "bullet": b.append('•'); break; case "lquote": b.append('\u2018'); break; case "rquote": b.append('\u2019'); break; case "ldblquote": b.append('\u201C'); break; case "rdblquote": b.append('\u201D'); break;
            }
        }
        if (hex.size() > 0) Load.put(b, new String(hex.toByteArray(), cs), f);
        if (b.length() > 0) out.add(new Block(b));
    }
}
