// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.reader;

import android.graphics.Typeface;
import android.text.Html;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.StrikethroughSpan;
import android.text.style.StyleSpan;
import android.text.style.TypefaceSpan;
import android.text.style.UnderlineSpan;
import android.util.Xml;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Turns documents into blocks. Reads only what it shows and gives up cleanly on anything odd: these files come from strangers. */
final class Load {
    /** Gets the pieces one by one, so the first page shows while the rest is still being read. */
    interface Out { void add(Block b) throws IOException; }
    static final long MOST = 24L << 20;
    private final Out out; private final File f; private ZipFile z;
    /** Reads a file and hands its pieces to "out". */
    Load(File f, Out out) { this.f = f; this.out = out; }

    static final String PDF = "pdf", MD = "md", TXT = "txt", HTML = "html", CSV = "csv", RTF = "rtf", DOC = "doc", ZIP = "zip";
    /** By its first bytes, then by its name. Names lie. */
    static String kind(File f, String name, String mime) throws IOException {
        byte[] b = new byte[8]; int n; try (InputStream i = new FileInputStream(f)) { n = i.read(b); }
        String h = new String(b, 0, Math.max(0, n), "ISO-8859-1"), x = name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        if (h.startsWith("%PDF")) return PDF;
        if (h.startsWith("PK")) return ZIP;
        if (h.startsWith("{\\rtf")) return RTF;
        if (h.startsWith("\u00D0\u00CF\u0011\u00E0")) return DOC;
        if (x.equals("md") || x.equals("markdown") || "text/markdown".equals(mime)) return MD;
        if (x.matches("html?|xhtml") || "text/html".equals(mime)) return HTML;
        if (x.matches("csv|tsv") || "text/csv".equals(mime) || "text/comma-separated-values".equals(mime)) return CSV;
        return TXT;
    }
    void run(String kind) throws IOException {
        try {
            switch (kind) {
                case MD: Markdown.read(text(all(new FileInputStream(f))), out); break;
                case HTML: html(text(all(new FileInputStream(f)))); break;
                case CSV: csv(text(all(new FileInputStream(f)))); break;
                case RTF: Rtf.read(all(new FileInputStream(f)), out); break;
                case DOC: OldWord.read(all(new FileInputStream(f)), out); break;
                case ZIP: zip(); break;
                default: for (String s : text(all(new FileInputStream(f))).split("\r\n|\n|\r", -1)) { Block b = new Block(s); b.code = true; out.add(b); }
            }
        } catch (XmlPullParserException | RuntimeException e) { throw new IOException("BROKEN", e); }
    }

    // ---- bytes and letters

    /** Reads everything, up to 24 MB: more doesn't fit in this phone. */
    static byte[] all(InputStream in) throws IOException {
        try (InputStream i = in) {
            ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[32768]; int n;
            while ((n = i.read(b)) > 0) { if (o.size() + n > MOST) throw new IOException("TOO_BIG"); o.write(b, 0, n); }
            return o.toByteArray();
        }
    }
    /** Finds out how a text is written: UTF-16 by its first bytes, else the first one of the list that fits. */
    static String text(byte[] d) {
        if (d.length > 1 && (d[0] == -1 && d[1] == -2 || d[0] == -2 && d[1] == -1)) return new String(d, Charset.forName("UTF-16"));
        for (String c : new String[]{"UTF-8", "Shift_JIS", "windows-1252"}) try { String s = Charset.forName(c).newDecoder().decode(ByteBuffer.wrap(d)).toString(); return s.startsWith("\uFEFF") ? s.substring(1) : s; } catch (CharacterCodingException ignored) { }
        return new String(d, Charset.forName("ISO-8859-1"));
    }

    // ---- zips: Word, OpenDocument, Excel, PowerPoint, EPUB

    /** Opens a file inside the zip, with a limit on what may come out of it. */
    private InputStream entry(String n) throws IOException {
        ZipEntry e = z.getEntry(n); if (e == null) return null;
        if (e.getSize() > MOST * 4) throw new IOException("TOO_BIG");
        InputStream i = z.getInputStream(e);
        return new java.io.FilterInputStream(i) {     // the size a zip claims can be a lie too
            long left = MOST * 4;
            /** One byte, counted. */
            @Override public int read() throws IOException { if (--left < 0) throw new IOException("TOO_BIG"); return super.read(); }
            /** A block, counted: a small zip can unpack to gigabytes, and this stops it. */
            @Override public int read(byte[] b, int o, int l) throws IOException { int n = super.read(b, o, l); if ((left -= Math.max(0, n)) < 0) throw new IOException("TOO_BIG"); return n; }
        };
    }
    /** Office files and e-books are all zips. What is inside tells which one it is. */
    private void zip() throws IOException, XmlPullParserException {
        try (ZipFile q = new ZipFile(f)) {
            z = q;
            if (z.getEntry("word/document.xml") != null) word();
            else if (z.getEntry("xl/workbook.xml") != null) excel();
            else if (z.getEntry("ppt/presentation.xml") != null) slides();
            else if (z.getEntry("META-INF/container.xml") != null && z.getEntry("content.xml") == null) epub();
            else if (z.getEntry("content.xml") != null) open();
            else throw new IOException("UNKNOWN");
        }
    }
    /** A picture out of the document, read only when it comes on the screen. */
    static byte[] picture(File f, String name) { try (ZipFile z = new ZipFile(f)) { ZipEntry e = z.getEntry(name); return e == null || e.getSize() > MOST ? null : all(z.getInputStream(e)); } catch (IOException | RuntimeException e) { return null; } }
    /** Opens an XML file inside the document, or null when it isn't there. */
    private XmlPullParser xml(String n) throws IOException, XmlPullParserException { InputStream i = entry(n); if (i == null) return null; XmlPullParser p = Xml.newPullParser(); p.setInput(i, null); return p; }
    /** An attribute by its name without the prefix. */
    static String at(XmlPullParser p, String n) { for (int i = 0; i < p.getAttributeCount(); i++) { String a = p.getAttributeName(i); if (a.equals(n) || a.endsWith(":" + n)) return p.getAttributeValue(i); } return null; }
    /** The name of a tag without its prefix, as programs use different ones. */
    static String tag(XmlPullParser p) { String s = p.getName(); int i = s.indexOf(':'); return i < 0 ? s : s.substring(i + 1); }
    /** Jumps over a tag and everything in it. */
    static void skip(XmlPullParser p) throws IOException, XmlPullParserException { int d = p.getDepth(); while (p.next() != XmlPullParser.END_DOCUMENT) if (p.getEventType() == XmlPullParser.END_TAG && p.getDepth() == d) return; }
    /** A number, or "def" when it isn't one. */
    static int num(String s, int def) { try { return s == null ? def : Integer.parseInt(s.trim()); } catch (NumberFormatException e) { return def; } }
    /** Switches like bold count as on when they are there without a value. */
    private static boolean on(XmlPullParser p) { String v = at(p, "val"); return v == null || !v.equals("0") && !v.equals("false") && !v.equals("none"); }
    static final int B = 1, I = 2, U = 4, S = 8, M = 16;
    /** Adds text with its look: bold, italic, underlined, crossed out, fixed width. */
    static void put(SpannableStringBuilder s, String t, int f) {
        int a = s.length(); s.append(t); int e = s.length(), x = Spanned.SPAN_EXCLUSIVE_EXCLUSIVE; if (a == e) return;
        if ((f & (B | I)) != 0) s.setSpan(new StyleSpan((f & (B | I)) == 3 ? Typeface.BOLD_ITALIC : (f & B) != 0 ? Typeface.BOLD : Typeface.ITALIC), a, e, x);
        if ((f & U) != 0) s.setSpan(new UnderlineSpan(), a, e, x); if ((f & S) != 0) s.setSpan(new StrikethroughSpan(), a, e, x); if ((f & M) != 0) s.setSpan(new TypefaceSpan("monospace"), a, e, x);
    }
    /** Which short name in the document stands for which file. */
    private Map<String, String> links(String rels, String base) throws IOException, XmlPullParserException {
        Map<String, String> m = new HashMap<>(); XmlPullParser p = xml(rels); if (p == null) return m;
        while (p.next() != XmlPullParser.END_DOCUMENT) if (p.getEventType() == XmlPullParser.START_TAG && tag(p).equals("Relationship") && !"External".equals(at(p, "TargetMode"))) m.put(at(p, "Id"), path(base, at(p, "Target")));
        return m;
    }
    /** "ppt/slides" and "../media/a.png" make "ppt/media/a.png". */
    static String path(String base, String t) {
        if (t == null) return ""; if (t.startsWith("/")) return t.substring(1);
        List<String> l = new ArrayList<>(); if (!base.isEmpty()) for (String s : base.split("/")) l.add(s);
        for (String s : t.split("/")) { if (s.equals("..")) { if (!l.isEmpty()) l.remove(l.size() - 1); } else if (!s.equals(".") && !s.isEmpty()) l.add(s); }
        return String.join("/", l);
    }

    /** Cells being collected: paragraphs inside a table row end up in here. */
    private static final class Table { final List<CharSequence> row = new ArrayList<>(); SpannableStringBuilder cell; }

    /** Reads a Word document. */
    private void word() throws IOException, XmlPullParserException {
        Map<String, String> rel = links("word/_rels/document.xml.rels", "word"); Map<String, Integer> heads = new HashMap<>(); String id = null; XmlPullParser p = xml("word/styles.xml");
        if (p != null) while (p.next() != XmlPullParser.END_DOCUMENT) if (p.getEventType() == XmlPullParser.START_TAG) {
            String t = tag(p);
            if (t.equals("style")) id = at(p, "styleId");
            else if (t.equals("name") && id != null) { String n = String.valueOf(at(p, "val")).toLowerCase(Locale.ROOT); if (n.equals("title")) heads.put(id, 1); else if (n.matches("heading [1-9]")) heads.put(id, Math.min(6, n.charAt(8) - '0')); }
            else if (t.equals("outlineLvl") && id != null && !heads.containsKey(id)) { int n = num(at(p, "val"), 9); if (n < 9) heads.put(id, Math.min(6, n + 1)); }
        }
        p = xml("word/document.xml"); SpannableStringBuilder s = new SpannableStringBuilder(); int f = 0; Block b = new Block(); List<String> pics = new ArrayList<>(); List<Table> tables = new ArrayList<>(); boolean run = false; java.util.ArrayDeque<Object[]> outer = new java.util.ArrayDeque<>();
        while (p.next() != XmlPullParser.END_DOCUMENT) {
            int e = p.getEventType();
            if (e == XmlPullParser.START_TAG) switch (tag(p)) {
                case "Fallback": case "del": case "moveFrom": case "instrText": skip(p); break;
                case "p": outer.push(new Object[]{s, b, f, run}); s = new SpannableStringBuilder(); b = new Block(); f = 0; run = false; break;      // text boxes: paragraphs inside a paragraph
                case "pStyle": Integer h = heads.get(at(p, "val")); if (h != null) b.head = h; break;
                case "ilvl": b.indent = num(at(p, "val"), 0) + 1; b.bullet = "•"; break;
                case "numId": if ("0".equals(at(p, "val"))) { b.indent = 0; b.bullet = null; } else if (b.bullet == null) { b.bullet = "•"; b.indent = 1; } break;
                case "r": run = true; f = 0; break;
                case "b": if (run && on(p)) f |= B; break; case "i": if (run && on(p)) f |= I; break; case "u": if (run && on(p)) f |= U; break; case "strike": if (run && on(p)) f |= S; break;
                case "t": put(s, p.nextText(), f); break; case "tab": if (run) s.append("\t"); break; case "br": case "cr": s.append("\n"); break; case "noBreakHyphen": s.append("-"); break;
                case "blip": String r = rel.get(at(p, "embed")); if (r != null) pics.add(r); break; case "imagedata": r = rel.get(at(p, "id")); if (r != null) pics.add(r); break;
                case "tbl": tables.add(new Table()); break; case "tc": if (!tables.isEmpty()) tables.get(tables.size() - 1).cell = new SpannableStringBuilder(); break;
            } else if (e == XmlPullParser.END_TAG) switch (tag(p)) {
                case "r": run = false; f = 0; break;
                case "p": b.text = s; para(b, tables); for (String x : pics) pic(x); pics.clear(); if (!outer.isEmpty()) { Object[] o = outer.pop(); s = (SpannableStringBuilder) o[0]; b = (Block) o[1]; f = (Integer) o[2]; run = (Boolean) o[3]; } break;
                case "tc": cell(tables); break; case "tr": row(tables); break; case "tbl": if (!tables.isEmpty()) tables.remove(tables.size() - 1); break;
            }
        }
    }
    /** A finished paragraph: into the table cell it is in, else out. */
    private void para(Block b, List<Table> tables) throws IOException {
        Table t = tables.isEmpty() ? null : tables.get(tables.size() - 1);
        if (t != null && t.cell != null) { if (t.cell.length() > 0) t.cell.append("\n"); if (b.bullet != null) t.cell.append(b.bullet).append(" "); t.cell.append(b.text); } else out.add(b);
    }
    /** Closes a table cell. */
    private static void cell(List<Table> l) { if (l.isEmpty()) return; Table t = l.get(l.size() - 1); if (t.cell != null) t.row.add(t.cell); t.cell = null; }
    /** Closes a table row. A table in a table becomes text in the outer cell. */
    private void row(List<Table> l) throws IOException {
        if (l.isEmpty()) return; Table t = l.get(l.size() - 1); if (t.row.isEmpty()) return;
        if (l.size() > 1 && l.get(l.size() - 2).cell != null) { SpannableStringBuilder c = l.get(l.size() - 2).cell; for (CharSequence x : t.row) { if (c.length() > 0) c.append("\n"); c.append(x); } }   // a table in a cell
        else { Block b = new Block(); b.cells = t.row.toArray(new CharSequence[0]); out.add(b); }
        t.row.clear();
    }
    /** Puts a picture where it belongs, by name only. */
    private void pic(String n) throws IOException { if (z.getEntry(n) == null) return; Block b = new Block(); b.image = n; out.add(b); }

    /** OpenDocument: texts, sheets and slides share one format. */
    private void open() throws IOException, XmlPullParserException {
        XmlPullParser p = xml("content.xml"); Map<String, Integer> style = new HashMap<>(); String id = null; SpannableStringBuilder s = null; Block b = null; int list = 0; List<Table> tables = new ArrayList<>(); List<Integer> fs = new ArrayList<>(); List<String> pics = new ArrayList<>(); boolean sheet = false; int times = 1, rows = 0; String bullet = null;
        while (p.next() != XmlPullParser.END_DOCUMENT) {
            int e = p.getEventType();
            if (e == XmlPullParser.TEXT) { if (s != null) put(s, p.getText().replaceAll("\\s+", " "), fs.isEmpty() ? 0 : fs.get(fs.size() - 1)); }
            else if (e == XmlPullParser.START_TAG) switch (tag(p)) {
                case "style": id = at(p, "name"); break;
                case "text-properties": if (id != null) { int f = 0; if ("bold".equals(at(p, "font-weight"))) f |= B; if ("italic".equals(at(p, "font-style"))) f |= I; String u = at(p, "text-underline-style"), t = at(p, "text-line-through-style"); if (u != null && !u.equals("none")) f |= U; if (t != null && !t.equals("none")) f |= S; style.put(id, f); } break;
                case "automatic-styles": break; case "body": id = null; break;
                case "annotation": case "tracked-changes": case "forms": case "notes": case "note": skip(p); break;
                case "spreadsheet": sheet = true; break;
                case "page": if (at(p, "name") != null) out.add(Block.head(at(p, "name"), 2)); break;
                case "h": case "p": s = new SpannableStringBuilder(); b = new Block(); if (tag(p).equals("h")) b.head = Math.max(1, Math.min(6, num(at(p, "outline-level"), 1))); if (list > 0) { b.indent = list; b.bullet = bullet; bullet = null; } fs.clear(); Integer q = style.get(at(p, "style-name")); fs.add(q == null ? 0 : q); break;
                case "span": q = style.get(at(p, "style-name")); fs.add((fs.isEmpty() ? 0 : fs.get(fs.size() - 1)) | (q == null ? 0 : q)); break;
                case "s": if (s != null) for (int i = Math.min(200, num(at(p, "c"), 1)); i > 0; i--) s.append(" "); break; case "tab": if (s != null) s.append("\t"); break; case "line-break": if (s != null) s.append("\n"); break;
                case "list": list++; break; case "list-item": bullet = "•"; break;
                case "image": String h = at(p, "href"); if (h != null && !h.contains("://")) pics.add(path("", h)); break;
                case "table": if (sheet && at(p, "name") != null) out.add(Block.head(at(p, "name"), 2)); tables.add(new Table()); rows = 0; break;
                case "table-cell": case "covered-table-cell": if (!tables.isEmpty()) { tables.get(tables.size() - 1).cell = new SpannableStringBuilder(); times = num(at(p, "number-columns-repeated"), 1); } break;
            } else if (e == XmlPullParser.END_TAG) switch (tag(p)) {
                case "h": case "p": if (b != null) { b.text = s; if (tables.isEmpty() || tables.get(tables.size() - 1).cell == null || b.text.length() > 0) para(b, tables); } s = null; b = null; for (String x : pics) pic(x); pics.clear(); break;
                case "span": if (fs.size() > 1) fs.remove(fs.size() - 1); break; case "list": list--; break;
                case "table-cell": case "covered-table-cell": if (!tables.isEmpty()) { Table t = tables.get(tables.size() - 1); CharSequence c = t.cell; cell(tables); if (c != null) for (int i = 1; i < times && t.row.size() < 256; i++) t.row.add(c); times = 1; } break;
                case "table-row": if (sheet && !tables.isEmpty()) { Table t = tables.get(tables.size() - 1); sheetRow(t.row.toArray(new CharSequence[0]), ++rows); t.row.clear(); } else row(tables); break;
                case "table": if (!tables.isEmpty()) tables.remove(tables.size() - 1); break;
            }
        }
    }
    /** One row of a sheet with its number in front, without the empty cells at the end. */
    private void sheetRow(CharSequence[] c, int n) throws IOException {
        int l = c.length; while (l > 0 && (c[l - 1] == null || c[l - 1].length() == 0)) l--; if (l == 0) return;
        Block b = new Block(); b.sheet = true; b.cells = new CharSequence[l + 1]; b.cells[0] = String.valueOf(n); for (int i = 0; i < l; i++) b.cells[i + 1] = c[i] == null ? "" : c[i].toString().replace('\n', ' '); out.add(b);
    }

    /** Reads an Excel file, sheet by sheet. */
    private void excel() throws IOException, XmlPullParserException {
        List<String> words = new ArrayList<>(); XmlPullParser p = xml("xl/sharedStrings.xml"); StringBuilder s = new StringBuilder();
        if (p != null) while (p.next() != XmlPullParser.END_DOCUMENT) { if (p.getEventType() == XmlPullParser.START_TAG) { if (tag(p).equals("si")) s.setLength(0); else if (tag(p).equals("rPh")) skip(p); else if (tag(p).equals("t")) s.append(p.nextText()); } else if (p.getEventType() == XmlPullParser.END_TAG && tag(p).equals("si")) words.add(s.toString()); }
        // which cell looks hold dates: 1 = date, 2 = time, 3 = both, 4 = percent
        List<Integer> looks = new ArrayList<>(); Map<Integer, String> formats = new HashMap<>(); boolean xfs = false, y1904 = false; p = xml("xl/styles.xml");
        if (p != null) while (p.next() != XmlPullParser.END_DOCUMENT) { int e = p.getEventType(); if (e == XmlPullParser.START_TAG) { String t = tag(p); if (t.equals("numFmt")) formats.put(num(at(p, "numFmtId"), -1), at(p, "formatCode")); else if (t.equals("cellXfs")) xfs = true; else if (t.equals("xf") && xfs) looks.add(look(num(at(p, "numFmtId"), 0), formats)); } else if (e == XmlPullParser.END_TAG && tag(p).equals("cellXfs")) xfs = false; }
        Map<String, String> rel = links("xl/_rels/workbook.xml.rels", "xl"); List<String[]> sheets = new ArrayList<>(); p = xml("xl/workbook.xml");
        while (p.next() != XmlPullParser.END_DOCUMENT) if (p.getEventType() == XmlPullParser.START_TAG) { if (tag(p).equals("sheet") && !"hidden".equals(at(p, "state"))) sheets.add(new String[]{at(p, "name"), rel.get(p.getAttributeValue(null, "r:id") != null ? p.getAttributeValue(null, "r:id") : rid(p))}); else if (tag(p).equals("workbookPr")) y1904 = "1".equals(at(p, "date1904")) || "true".equals(at(p, "date1904")); }
        for (String[] h : sheets) {
            if (h[1] == null || (p = xml(h[1])) == null) continue;
            out.add(Block.head(h[0], 2)); List<CharSequence> row = new ArrayList<>(); int n = 0, col = 0, look = 0; String type = null;
            while (p.next() != XmlPullParser.END_DOCUMENT) {
                int e = p.getEventType();
                if (e == XmlPullParser.START_TAG) switch (tag(p)) {
                    case "row": n = num(at(p, "r"), n + 1); row.clear(); col = 0; break;
                    case "c": col = column(at(p, "r"), col); type = at(p, "t"); int k = num(at(p, "s"), 0); look = k >= 0 && k < looks.size() ? looks.get(k) : 0; break;
                    case "f": case "rPh": skip(p); break;
                    case "v": case "t": String v = p.nextText(); if (col > 255) break; while (row.size() <= col) row.add("");
                        if ("s".equals(type)) { int w = num(v, -1); v = w >= 0 && w < words.size() ? words.get(w) : ""; } else if ("b".equals(type)) v = v.equals("1") ? "TRUE" : "FALSE"; else if (type == null || type.equals("n")) v = number(v, look, y1904);
                        row.set(col, row.get(col) + v); break;
                } else if (e == XmlPullParser.END_TAG) { if (tag(p).equals("c")) col++; else if (tag(p).equals("row")) sheetRow(row.toArray(new CharSequence[0]), n); }
            }
        }
    }
    /** The id that links to another file. */
    private static String rid(XmlPullParser p) { for (int i = 0; i < p.getAttributeCount(); i++) if (p.getAttributeName(i).equals("id") || p.getAttributeName(i).equals("r:id")) return p.getAttributeValue(i); return null; }
    /** Turns the letters of a cell (AB12) into a column number. */
    static int column(String ref, int next) { if (ref == null) return next; int c = 0; for (int i = 0; i < ref.length() && ref.charAt(i) >= 'A' && ref.charAt(i) <= 'Z' && c < 100000; i++) c = c * 26 + ref.charAt(i) - 'A' + 1; return c == 0 ? next : c - 1; }
    /** How a number should look: 1 date, 2 time, 3 both, 4 percent, 0 as it is. Excel stores dates as plain numbers. */
    private static int look(int id, Map<Integer, String> f) {
        if (id >= 14 && id <= 17) return 1; if (id >= 18 && id <= 21 || id >= 45 && id <= 47) return 2; if (id == 22) return 3; if (id == 9 || id == 10) return 4;
        String s = f.get(id); if (s == null) return 0; s = s.toLowerCase(Locale.ROOT).replaceAll("\"[^\"]*\"|\\\\.|\\[[^\\]]*\\]", ""); if (s.contains("%")) return 4;
        boolean d = s.contains("y") || s.contains("d"), t = s.contains("h") || s.contains("s") && !s.contains("general"); return d && t ? 3 : d ? 1 : t ? 2 : 0;
    }
    /** Writes a number the way its cell asks for. */
    static String number(String v, int look, boolean y1904) {
        double x; try { x = Double.parseDouble(v); } catch (NumberFormatException e) { return v; }
        if (look == 4) return trim(x * 100) + " %"; if (look == 0 || x < 0 || x > 2958466) return trim(x);
        long ms = Math.round((x - (y1904 ? 24107 : x < 60 ? 25568 : 25569)) * 86400) * 1000; java.text.DateFormat d = look == 1 ? java.text.DateFormat.getDateInstance(java.text.DateFormat.SHORT) : look == 2 ? java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT) : java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT);
        d.setTimeZone(java.util.TimeZone.getTimeZone("UTC")); return d.format(new java.util.Date(ms));
    }
    /** A number without the rounding dust computers leave behind (0.30000000000000004). */
    private static String trim(double x) { if (x == Math.rint(x) && Math.abs(x) < 1e15) return String.valueOf((long) x); return new java.math.BigDecimal(x).round(new java.math.MathContext(12)).stripTrailingZeros().toPlainString(); }

    /** Reads a PowerPoint file, slide by slide in the right order. */
    private void slides() throws IOException, XmlPullParserException {
        Map<String, String> rel = links("ppt/_rels/presentation.xml.rels", "ppt"); XmlPullParser p = xml("ppt/presentation.xml"); List<String> l = new ArrayList<>();
        while (p.next() != XmlPullParser.END_DOCUMENT) if (p.getEventType() == XmlPullParser.START_TAG && tag(p).equals("sldId")) { String r = null; for (int i = 0; i < p.getAttributeCount(); i++) if (rel.containsKey(p.getAttributeValue(i))) r = rel.get(p.getAttributeValue(i)); if (r != null) l.add(r); }
        int n = 0;
        for (String f : l) {
            if ((p = xml(f)) == null) continue;
            Block line = new Block(); line.line = n++ > 0; if (line.line) out.add(line);
            Map<String, String> pics = links(f.replace("slides/", "slides/_rels/") + ".rels", "ppt/slides"); SpannableStringBuilder s = null; Block b = null; int st = 0; boolean title = false; List<Table> tables = new ArrayList<>();
            while (p.next() != XmlPullParser.END_DOCUMENT) {
                int e = p.getEventType();
                if (e == XmlPullParser.START_TAG) switch (tag(p)) {
                    case "Fallback": skip(p); break; case "sp": title = false; break; case "ph": String t = at(p, "type"); title = "title".equals(t) || "ctrTitle".equals(t); if ("sldNum".equals(t) || "dt".equals(t) || "ftr".equals(t)) { while (p.next() != XmlPullParser.END_DOCUMENT) if (p.getEventType() == XmlPullParser.END_TAG && tag(p).equals("sp")) break; } break;
                    case "p": s = new SpannableStringBuilder(); b = new Block(); if (title) b.head = 1; break; case "pPr": if (b != null && !title) b.indent = num(at(p, "lvl"), 0); break;
                    case "rPr": st = ("1".equals(at(p, "b")) ? B : 0) | ("1".equals(at(p, "i")) ? I : 0); break; case "r": st = 0; break; case "t": if (s != null) put(s, p.nextText(), st); break; case "br": if (s != null) s.append("\n"); break;
                    case "blip": String x = pics.get(at(p, "embed")); if (x != null) pic(x); break; case "tbl": tables.add(new Table()); break; case "tc": if (!tables.isEmpty()) tables.get(tables.size() - 1).cell = new SpannableStringBuilder(); break;
                } else if (e == XmlPullParser.END_TAG) switch (tag(p)) { case "p": if (b != null) { b.text = s; if (!b.empty()) para(b, tables); } b = null; s = null; break; case "tc": cell(tables); break; case "tr": row(tables); break; case "tbl": if (!tables.isEmpty()) tables.remove(tables.size() - 1); break; }
            }
        }
    }

    /** Reads an e-book, chapter by chapter in the order it gives. */
    private void epub() throws IOException, XmlPullParserException {
        XmlPullParser p = xml("META-INF/container.xml"); String opf = null; while (p.next() != XmlPullParser.END_DOCUMENT) if (p.getEventType() == XmlPullParser.START_TAG && tag(p).equals("rootfile") && opf == null) opf = at(p, "full-path");
        if (opf == null || (p = xml(opf)) == null) throw new IOException("BROKEN");
        String base = opf.contains("/") ? opf.substring(0, opf.lastIndexOf('/')) : ""; Map<String, String> m = new HashMap<>(); List<String> l = new ArrayList<>();
        while (p.next() != XmlPullParser.END_DOCUMENT) if (p.getEventType() == XmlPullParser.START_TAG) { if (tag(p).equals("item")) m.put(at(p, "id"), path(base, android.net.Uri.decode(at(p, "href")))); else if (tag(p).equals("itemref")) l.add(m.get(at(p, "idref"))); }
        if (z.getEntry("META-INF/encryption.xml") != null && z.getEntry("META-INF/rights.xml") != null) throw new IOException("LOCKED");
        for (String c : l) { InputStream i = c == null ? null : entry(c); if (i != null) html(text(all(i)), c.contains("/") ? c.substring(0, c.lastIndexOf('/')) : ""); }
    }

    // ---- web pages

    /** A web page on its own, without pictures. */
    private void html(String s) throws IOException { html(s, null); }
    private static final Pattern PARTS = Pattern.compile("(?is)<img\\b[^>]*?\\bsrc\\s*=\\s*[\"']([^\"']+)[\"'][^>]*>|<image\\b[^>]*?href\\s*=\\s*[\"']([^\"']+)[\"'][^>]*>|<h([1-6])\\b[^>]*>(.*?)</h\\3\\s*>|<pre\\b[^>]*>(.*?)</pre\\s*>");
    /** Cuts a web page into headings, pictures and text. "base" is the folder its pictures are named from. */
    private void html(String s, String base) throws IOException {
        s = s.replaceAll("(?is)<!--.*?-->|<(script|style|head|noscript)\\b.*?</\\1\\s*>|<(script|style)\\b[^>]*/>", ""); Matcher m = PARTS.matcher(s); int a = 0;
        while (m.find()) {
            flow(s.substring(a, m.start())); a = m.end(); String i = m.group(1) != null ? m.group(1) : m.group(2);
            if (i != null) { if (base != null && !i.contains(":")) pic(path(base, android.net.Uri.decode(i))); }
            else if (m.group(3) != null) { Block b = Block.head(trimmed(Html.fromHtml(m.group(4).replaceAll("(?i)<br[^>]*>", " "), 0)), m.group(3).charAt(0) - '0'); if (!b.empty()) out.add(b); }
            else { Block b = new Block(Html.fromHtml(m.group(5).replace(" ", "&nbsp;").replace("\n", "<br>"), 0)); b.code = true; out.add(b); }
        }
        flow(s.substring(a));
    }
    /** Cuts running text into paragraphs and list items. */
    private void flow(String s) throws IOException {
        for (String t : s.split("(?i)(?=<(?:p|div|li|tr|blockquote|hr|section|article)\\b)")) {
            if (t.matches("(?is)<hr\\b.*")) { Block b = new Block(); b.line = true; out.add(b); }
            boolean li = t.matches("(?is)<li\\b.*"), tr = t.matches("(?is)<tr\\b.*");
            if (tr) { List<CharSequence> c = new ArrayList<>(); Matcher m = Pattern.compile("(?is)<t[dh]\\b[^>]*>(.*?)(?=<t[dh]\\b|</tr|$)").matcher(t); while (m.find()) c.add(trimmed(Html.fromHtml(m.group(1), 0))); if (!c.isEmpty()) { Block b = new Block(); b.cells = c.toArray(new CharSequence[0]); out.add(b); continue; } }
            CharSequence x = trimmed(Html.fromHtml(t.replaceAll("(?i)</?(li|ul|ol)\\b[^>]*>", " "), Html.FROM_HTML_MODE_COMPACT)); if (x.length() == 0) continue;
            Block b = new Block(x); if (li) { b.bullet = "•"; b.indent = 1; } b.quote = t.matches("(?is)<blockquote\\b.*"); out.add(b);
        }
    }
    /** Without the empty space and lost picture marks around it. */
    static CharSequence trimmed(CharSequence s) { int a = 0, e = s.length(); while (a < e && (s.charAt(a) <= ' ' || s.charAt(a) == 0xFFFC)) a++; while (e > a && (s.charAt(e - 1) <= ' ' || s.charAt(e - 1) == 0xFFFC)) e--; return s.subSequence(a, e); }

    // ---- tables as text

    /** Reads a CSV file. Which sign separates the cells is guessed from the first line. */
    private void csv(String s) throws IOException {
        String first = s.substring(0, s.indexOf('\n') < 0 ? s.length() : s.indexOf('\n')); char sep = ','; int most = 0; for (char c : new char[]{',', ';', '\t'}) { int n = 0; for (int i = 0; i < first.length(); i++) if (first.charAt(i) == c) n++; if (n > most) { most = n; sep = c; } }
        List<CharSequence> row = new ArrayList<>(); StringBuilder b = new StringBuilder(); boolean q = false; int n = 0;
        for (int i = 0; i <= s.length(); i++) {
            char c = i == s.length() ? '\n' : s.charAt(i);
            if (q && i < s.length()) { if (c == '"') { if (i + 1 < s.length() && s.charAt(i + 1) == '"') { b.append('"'); i++; } else q = false; } else b.append(c); continue; }
            if (c == '"' && b.length() == 0) q = true; else if (c == sep) { row.add(b.toString()); b.setLength(0); } else if (c == '\n') { row.add(b.toString()); b.setLength(0); sheetRow(row.toArray(new CharSequence[0]), ++n); row.clear(); } else if (c != '\r') b.append(c);
        }
    }
}
