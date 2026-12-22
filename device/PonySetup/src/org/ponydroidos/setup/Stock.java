// SPDX-License-Identifier: GPL-3.0-or-later
package org.ponydroidos.setup;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.MediaStore;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;

/** K10i: Kyocera's own sounds, pictures, icons, pointers and boot animations, out of the user's own dump. PonyDroidOS
 *  can't ship them. Takes a whole dump, a system.img (raw or sparse), or the zip ripper/kyf42_resources.py makes; the
 *  names in that zip are the names used here. Keep the two in step. Only listed names are ever written. */
final class Stock {
    static final String DIR = "/data/ponystock/", BOOT = "/cache/ponystock/";   // the boot animation starts before /data is there
    private static final String UI = "/system/media/audio/ui/", LIST = DIR + "media.txt";
    private static final int MAX = 4 << 20;
    private static final String[][] KC = {{"open.mp3", "kc_lid_open.mp3"}, {"close.mp3", "kc_lid_close.mp3"}, {"charge_on.mp3", "kc_charge_on.mp3"},
            {"charge_off.mp3", "kc_charge_off.mp3"}, {"Effect_Tick.ogg", "kc_tick.ogg"}, {"camera_click.ogg", "kyocera_shutter.ogg"}};
    private static final String PTR = "Android/data/org.ponydroidos.c9/files/pointers/";
    private static final Pattern MEDIA = Pattern.compile("(Ringtones|Notifications|Alarms|Pictures/KYF42|Pictures/Stickers/[a-z0-9_]{1,30})/([A-Za-z0-9_-]{1,60}\\.(mp3|gif|png))");
    private static final Pattern ICON = Pattern.compile("PonyDroidOS/icons/kyf42/([A-Za-z0-9_.]{1,100}\\.png)");
    private static final Pattern POINTER = Pattern.compile(Pattern.quote(PTR) + "([a-z0-9_]{1,40}\\.png|skins\\.txt)");
    private static final Pattern BOOTZIP = Pattern.compile("PonyDroidOS/boot/(kyocera(?:-shutdown)?\\.zip)");
    /** Kisekae's app -> the stock main menu's icon, as in kyf42_resources.py */
    private static final String[][] ICONS = {{"org.ponydroidos.calculator", "calculator"}, {"org.ponydroidos.contacts", "profile"}, {"org.ponydroidos.clock", "alarm"},
            {"org.ponydroidos.phone", "phone_2"}, {"com.android.gallery3d", "datafolder"}, {"net.sourceforge.opencamera.PonyGalleryHome", "datafolder"},
            {"org.ponydroidos.messages", "mail"}, {"com.android.stk", "service"}, {"org.ponydroidos.calendar", "calendar"}, {"org.lineageos.jelly", "browser"},
            {"org.ponydroidos.recorder", "voicememo"}, {"org.ponydroidos.tweaks", "tool"}, {"org.ponydroidos.setup", "custom"},
            {"org.ponydroidos.equestrian", "appservice"}, {"org.ponydroidos.camera", "camera"}, {"com.android.settings", "settings"}};
    private static final String FRAMEWORK = "framework/framework-res.apk", HOME = "priv-app/AfpHome/AfpHome.apk", BROWSER = "priv-app/Browser/Browser.apk";
    private static final String SKINS = "# id|name|group|made by|x|y|hand x|hand y|flags\n"
            + "kyocera|KYF42|Kyocera|The phone's own large pointer|18|14|37.5|10.5|\nkyocera_web|KYF42 browser|Kyocera|From the phone's own browser|1|1|13.5|6|pixel\n";

    /** Where a Kyocera sound is: the user's import first, then the ROM's own copy (private builds). */
    static String sound(String kc) { String f = DIR + "ui/" + kc; return new File(f).exists() ? f : UI + kc; }
    /** Whether Kyocera's sounds are there. */
    static boolean hasSounds() { return new File(sound("kc_lid_open.mp3")).exists(); }
    /** Whether something was imported. */
    static boolean imported() { return new File(LIST).exists(); }

    /** Tells how far it is. */
    interface Progress { void at(int done); }
    /** Something is wrong with the file, with a text that says what. */
    static final class Bad extends IOException { final int text; Bad(int t) { super("import"); text = t; } }

    private final Context c; private final ContentResolver cr; private final Progress p;
    private final Set<String> there = new HashSet<>(); private final StringBuilder made = new StringBuilder();
    int icons, sounds, pictures, stickers, other, failed;

    /** Gets sounds, pictures and icons from a file made of somebody's own phone. */
    Stock(Context c, Progress p) { this.c = c; cr = c.getContentResolver(); this.p = p; }

    // ------------------------------------------------------------------ import
    void run(Uri from) throws IOException {
        dir(DIR); dir(BOOT);
        try (InputStream old = new FileInputStream(LIST)) { made.append(new String(all(old, MAX), StandardCharsets.UTF_8)); } catch (IOException first) { }
        for (Uri u : new Uri[]{MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, MediaStore.Images.Media.EXTERNAL_CONTENT_URI})
            try (Cursor q = cr.query(u, new String[]{"relative_path", "_display_name"}, null, null, null)) {
                while (q != null && q.moveToNext()) there.add(q.getString(0) + q.getString(1));
            }
        try (ParcelFileDescriptor fd = cr.openFileDescriptor(from, "r"); FileInputStream in = new FileInputStream(fd.getFileDescriptor())) {
            FileChannel ch = in.getChannel();
            ByteBuffer h = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN);
            if (ch.read(h) < 4) throw new Bad(R.string.stock_not_a_dump);
            ch.position(0);
            if (h.getInt(0) == 0x04034b50) zip(in); else image(ch);
        } catch (IllegalArgumentException | IndexOutOfBoundsException | java.nio.BufferUnderflowException e) {   // a damaged image points anywhere
            Log.e(Looks.TAG, "import", e); throw new Bad(R.string.stock_not_a_dump);
        } finally { if (count() > 0) write(new File(LIST), made.toString().getBytes(StandardCharsets.UTF_8)); }   // K10n: nothing came in = nothing to remove
        if (count() == 0) throw new Bad(R.string.stock_nothing);
    }

    /** How many files were added. */
    int count() { return icons + sounds + pictures + stickers + other; }

    /** Reads a zip made by our dump script. */
    private void zip(InputStream in) throws IOException {
        ZipInputStream z = new ZipInputStream(in);
        for (ZipEntry e; (e = z.getNextEntry()) != null; ) if (!e.isDirectory() && known(e.getName())) put(e.getName(), all(z, MAX));
    }

    /** Whether we have a use for this file. Anything else is left out. */
    private static boolean known(String n) {
        if (n.startsWith("PonyDroidOS/sounds/")) { for (String[] k : KC) if (n.endsWith("/" + k[0])) return true; return false; }
        return MEDIA.matcher(n).matches() || ICON.matcher(n).matches() || POINTER.matcher(n).matches() || BOOTZIP.matcher(n).matches();
    }

    /** Puts one file where it belongs. */
    private void put(String n, byte[] b) {
        if (b == null || b.length == 0 || !known(n)) return;
        try {
            Matcher m;
            if ((m = MEDIA.matcher(n)).matches()) {
                media(m.group(1) + "/", m.group(2), m.group(3), b);
                if (n.startsWith("Pictures/Stickers")) stickers++; else if (n.startsWith("Pictures")) pictures++; else sounds++;
            } else if ((m = ICON.matcher(n)).matches()) { file(DIR + "icons/kyf42/", m.group(1), b); icons++;
            } else if ((m = POINTER.matcher(n)).matches()) { file(DIR + "pointers/", m.group(1), b); other++;
            } else if ((m = BOOTZIP.matcher(n)).matches()) { file(BOOT, m.group(1), b); other++;
            } else for (String[] k : KC) if (n.equals("PonyDroidOS/sounds/" + k[0])) { file(DIR + "ui/", k[1], b); sounds++; }
        } catch (Exception e) { failed++; Log.e(Looks.TAG, "import " + n, e); }
        if (p != null) p.at(count());
    }

    /** Adds a sound or picture to the phone's own collection. */
    private void media(String path, String name, String ext, byte[] b) throws IOException {
        if (there.contains(path + name)) return;
        boolean audio = ext.equals("mp3");
        ContentValues v = new ContentValues();
        v.put("_display_name", name); v.put("relative_path", path); v.put("mime_type", audio ? "audio/mpeg" : "image/" + ext); v.put("is_pending", 1);
        if (audio) { v.put("is_ringtone", path.startsWith("R")); v.put("is_notification", path.startsWith("N")); v.put("is_alarm", path.startsWith("A")); }
        Uri u = cr.insert(audio ? MediaStore.Audio.Media.EXTERNAL_CONTENT_URI : MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
        if (u == null) throw new IOException("no row");
        try (OutputStream o = cr.openOutputStream(u)) { o.write(b); } catch (IOException | RuntimeException e) { cr.delete(u, null, null); throw e; }
        v = new ContentValues(); v.put("is_pending", 0); cr.update(u, v, null, null);
        made.append(u).append('\n');
    }

    // ------------------------------------------------------------------ remove
    static void remove(Context c) {
        ContentResolver cr = c.getContentResolver();
        try (InputStream in = new FileInputStream(LIST)) {
            for (String l : new String(all(in, MAX), StandardCharsets.UTF_8).split("\n"))
                if (l.startsWith("content://media/")) try { cr.delete(Uri.parse(l), null, null); } catch (RuntimeException gone) { }
        } catch (IOException none) { }
        wipe(new File(DIR)); wipe(new File(BOOT));
    }

    /** Deletes what is in a folder. */
    private static void wipe(File d) { File[] l = d.listFiles(); if (l != null) for (File f : l) { if (f.isDirectory()) wipe(f); f.delete(); } }

    // ------------------------------------------------------------------ files
    private static void dir(String d) { File f = new File(d); f.mkdirs(); f.setReadable(true, false); f.setExecutable(true, false); }
    /** Writes a file, making its folder if needed. */
    private static void file(String d, String name, byte[] b) throws IOException {
        dir(new File(d).getParent()); dir(d); write(new File(d, name), b);
    }
    /** Writes a file next to its place first, so a broken one never ends up there. */
    private static void write(File f, byte[] b) throws IOException {
        File t = new File(f.getPath() + ".part");
        try (FileOutputStream o = new FileOutputStream(t)) { o.write(b); o.getFD().sync(); }
        t.setReadable(true, false);
        if (!t.renameTo(f)) throw new IOException("rename " + f);
    }
    /** Reads everything, but not more than a limit. */
    private static byte[] all(InputStream in, int max) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[16384];
        for (int n; (n = in.read(b)) > 0; ) { o.write(b, 0, n); if (o.size() > max) throw new IOException("too big"); }
        return o.toByteArray();
    }

    // ------------------------------------------------------------------ a dump: find the system partition, read files out of it
    private void image(FileChannel ch) throws IOException {
        Fs fs = null;
        ByteBuffer h = at(ch, 0, 28);
        if (h.getInt(0) == 0xED26FF3A) fs = new Fs(new Sparse(ch, h));
        else {
            for (int s : new int[]{512, 4096}) {
                ByteBuffer g = at(ch, s, 92);
                if (g.getLong(0) != 0x5452415020494645L) continue;   // "EFI PART"
                long lba = g.getLong(72); int n = Math.min(g.getInt(80), 256), size = g.getInt(84);
                for (int i = 0; i < n && fs == null; i++) {
                    ByteBuffer e = at(ch, lba * s + (long) i * size, 128); byte[] name = new byte[72]; e.position(56); e.get(name);
                    String t = new String(name, StandardCharsets.UTF_16LE).replace("\0", "");
                    if (t.equals("system") || t.equals("system_a")) { final long off = e.getLong(32) * s; fs = new Fs((pos, len) -> at(ch, off + pos, len)); }
                }
                if (fs == null) throw new Bad(R.string.stock_not_a_dump);
                break;
            }
            if (fs == null) fs = new Fs((pos, len) -> at(ch, pos, len));
        }
        if (fs.find("media/audio") == 0) fs.root = "system/";
        if (fs.find("media/audio") == 0) throw new Bad(R.string.stock_not_kyocera);
        rip(fs);
    }

    /** Takes what we use out of a system image. */
    private void rip(Fs fs) throws IOException {
        for (String[] d : new String[][]{{"Ringtones", "ringtones", "rt"}, {"Notifications", "notifications", "nt"}, {"Alarms", "alarms", "al_alarm\\d+"}})
            for (String n : fs.names("media/audio/" + d[1])) if (n.matches("\\d\\d_" + d[2] + "\\.mp3")) put(d[0] + "/" + n, fs.read("media/audio/" + d[1] + "/" + n));
        for (String[] k : KC) put("PonyDroidOS/sounds/" + k[0], fs.read("media/audio/ui/" + k[0]));
        put("PonyDroidOS/boot/kyocera.zip", fs.read("media/bootanimation.zip")); put("PonyDroidOS/boot/kyocera-shutdown.zip", fs.read("media/shutdownanimation.zip"));
        try (Apk f = new Apk(fs, FRAMEWORK); Apk h = new Apk(fs, HOME); Apk b = new Apk(fs, BROWSER)) {
            for (int i = 1; i <= 20; i++) put(String.format(java.util.Locale.ROOT, "Pictures/KYF42/kyf42_%02d.png", i), f.picture("drawable-nodpi", String.format(java.util.Locale.ROOT, "k_la_wallpaper_%02d", i)));
            for (String[] i : ICONS) put("PonyDroidOS/icons/kyf42/" + i[0] + ".png", h.picture("drawable-hdpi", "k_c_co_mainmenu_" + i[1]));
            byte[] arrow = f.picture("drawable-hdpi", "pointer_arrow_large");
            put(PTR + "kyocera.png", arrow); put(PTR + "kyocera_hand.png", f.picture("drawable-hdpi", "pointer_hand_large"));
            put(PTR + "kyocera_web.png", b.picture("drawable-ldpi", "browser_cursor_default")); put(PTR + "kyocera_web_hand.png", f.picture("drawable-hdpi", "pointer_hand"));
            if (arrow != null) put(PTR + "skins.txt", SKINS.getBytes(StandardCharsets.UTF_8));
        }
        for (String d : fs.names("media/demoji")) for (String n : fs.names("media/demoji/" + d))
            if (n.endsWith(".gif")) put("Pictures/Stickers/" + d + "/" + n, fs.read("media/demoji/" + d + "/" + n));
    }

    /** An APK of the stock system, unpacked to our cache while it's read. */
    private final class Apk implements AutoCloseable {
        final File f; ZipFile z;
        /** Takes an app out of the image for a moment. */
        Apk(Fs fs, String path) throws IOException {
            f = File.createTempFile("stock", ".apk", c.getCacheDir()); int n = fs.find(path); if (n == 0) return;
            try (OutputStream o = new FileOutputStream(f)) { fs.copy(n, o); }
            z = new ZipFile(f);
        }
        /** A picture from that app. */
        byte[] picture(String folder, String name) throws IOException {
            if (z != null) for (String v : new String[]{"-v4", "", "-v11", "-v21"}) {
                ZipEntry e = z.getEntry("res/" + folder + v + "/" + name + ".png");
                if (e != null) try (InputStream in = z.getInputStream(e)) { return all(in, MAX); }
            }
            return null;
        }
        /** Closes and deletes it. */
        @Override public void close() throws IOException { if (z != null) z.close(); f.delete(); }
    }

    /** Reads a piece of an image. */
    private interface Dev { ByteBuffer read(long pos, int len) throws IOException; }

    /** Reads a piece of a file. */
    private static ByteBuffer at(FileChannel ch, long pos, int len) throws IOException {
        if (pos < 0 || len < 0) throw new Bad(R.string.stock_incomplete);
        ByteBuffer b = ByteBuffer.allocate(len).order(ByteOrder.LITTLE_ENDIAN);
        while (b.hasRemaining()) { int n = ch.read(b, pos + b.position()); if (n <= 0) throw new Bad(R.string.stock_incomplete); }
        b.flip(); return b;
    }

    /** Android sparse image (what fastboot flashes): start in the image -> length, start in the file or -1, fill */
    private static final class Sparse implements Dev {
        final TreeMap<Long, long[]> map = new TreeMap<>(); final FileChannel ch;
        /** Reads the table of a packed ("sparse") image, which leaves out empty parts. */
        Sparse(FileChannel ch, ByteBuffer h) throws IOException {
            this.ch = ch; long bs = h.getInt(12), pos = h.getShort(8), out = 0; int skip = h.getShort(10), n = h.getInt(20);
            for (int i = 0; i < n; i++) {
                ByteBuffer k = at(ch, pos, 12); int kind = k.getShort(0) & 0xffff; long len = (k.getInt(4) & 0xffffffffL) * bs;
                if (kind == 0xCAC1) map.put(out, new long[]{len, pos + skip, 0});
                else if (kind == 0xCAC2) map.put(out, new long[]{len, -1, at(ch, pos + skip, 4).getInt(0)});
                else if (kind == 0xCAC3) map.put(out, new long[]{len, -1, 0});
                if (kind != 0xCAC4) out += len;
                pos += k.getInt(8) & 0xffffffffL;
            }
        }
        /** Reads a piece, putting the empty parts back. */
        @Override public ByteBuffer read(long pos, int len) throws IOException {
            ByteBuffer o = ByteBuffer.allocate(len).order(ByteOrder.LITTLE_ENDIAN);
            while (o.hasRemaining()) {
                java.util.Map.Entry<Long, long[]> e = map.floorEntry(pos);
                if (e == null || pos >= e.getKey() + e.getValue()[0]) throw new Bad(R.string.stock_incomplete);
                long in = pos - e.getKey(); int k = (int) Math.min(o.remaining(), e.getValue()[0] - in);
                if (e.getValue()[1] >= 0) o.put(at(ch, e.getValue()[1] + in, k));
                else for (int i = 0; i < k; i++) o.put((byte) (e.getValue()[2] >> (int) ((in + i) % 4 * 8)));
                pos += k;
            }
            o.flip(); return o;
        }
    }

    /** Just enough ext4 to read files. */
    private static final class Fs {
        final Dev d; final int bs, per, isize, dsize; final long first; String root = "";
        /** Opens a Linux file system (ext4) without needing the system's help. */
        Fs(Dev d) throws IOException {
            this.d = d; ByteBuffer s = d.read(1024, 1024);
            if ((s.getShort(56) & 0xffff) != 0xEF53) throw new Bad(R.string.stock_not_a_dump);
            bs = 1024 << s.getInt(24); first = s.getInt(20); per = s.getInt(40); isize = s.getShort(88) & 0xffff;
            int ds = (s.getInt(96) & 0x80) != 0 ? s.getShort(254) & 0xffff : 32; dsize = ds == 0 ? 32 : ds;
            if (bs < 1024 || bs > 65536 || per <= 0 || isize < 128) throw new Bad(R.string.stock_not_a_dump);
        }
        /** The entry of a file: how big it is and where its pieces are. */
        ByteBuffer inode(int n) throws IOException {
            ByteBuffer g = d.read((first + 1) * bs + (long) ((n - 1) / per) * dsize, dsize);
            long t = (g.getInt(8) & 0xffffffffL) | (dsize >= 64 ? (long) g.getInt(40) << 32 : 0);
            return d.read(t * bs + (long) ((n - 1) % per) * isize, 128);
        }
        /** The size of a file. */
        static long size(ByteBuffer i) { return (i.getInt(4) & 0xffffffffL) | (long) i.getInt(108) << 32; }
        /** Collects where the pieces of a file are. */
        void extents(ByteBuffer n, int base, List<long[]> out, int deep) throws IOException {
            if ((n.getShort(base) & 0xffff) != 0xF30A || deep > 5) throw new Bad(R.string.stock_incomplete);
            int count = n.getShort(base + 2), depth = n.getShort(base + 6);
            for (int i = 0; i < count; i++) {
                int e = base + 12 + 12 * i;
                if (depth > 0) extents(d.read(((n.getInt(e + 4) & 0xffffffffL) | (long) (n.getShort(e + 8) & 0xffff) << 32) * bs, bs), 0, out, deep + 1);
                else if ((n.getShort(e + 4) & 0xffff) <= 32768)
                    out.add(new long[]{n.getInt(e) & 0xffffffffL, n.getShort(e + 4) & 0xffff, (n.getInt(e + 8) & 0xffffffffL) | (long) (n.getShort(e + 6) & 0xffff) << 32});
            }
        }
        /** Copies a file out of the image. */
        void copy(int ino, OutputStream o) throws IOException {
            ByteBuffer i = inode(ino); long size = size(i), done = 0; List<long[]> l = new ArrayList<>(); extents(i, 40, l, 0);
            for (long[] e : l) {
                for (long gap = e[0] * bs; done < gap && done < size; done++) o.write(0);
                for (long k = 0, len = Math.min(e[1] * bs, size - done); k < len; ) {
                    int n = (int) Math.min(65536, len - k); o.write(d.read(e[2] * bs + k, n).array(), 0, n); k += n; done += n;
                }
            }
            for (; done < size; done++) o.write(0);
        }
        /** Reads a whole small file. */
        byte[] content(int ino) throws IOException {
            if (size(inode(ino)) > MAX) throw new IOException("too big");
            ByteArrayOutputStream o = new ByteArrayOutputStream(); copy(ino, o); return o.toByteArray();
        }
        /** What is in a folder. */
        TreeMap<String, Integer> folder(int ino) throws IOException {
            TreeMap<String, Integer> out = new TreeMap<>(); if ((inode(ino).getShort(0) & 0xf000) != 0x4000) return out;
            byte[] b = content(ino); ByteBuffer d = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN);
            for (int p = 0; p + 8 <= b.length; ) {
                int i = d.getInt(p), len = d.getShort(p + 4) & 0xffff, nl = b[p + 6] & 0xff; if (len < 8) break;
                String n = new String(b, p + 8, nl, StandardCharsets.UTF_8); if (i != 0 && !n.equals(".") && !n.equals("..")) out.put(n, i); p += len;
            }
            return out;
        }
        private final java.util.HashMap<String, TreeMap<String, Integer>> seen = new java.util.HashMap<>();
        /** Finds a file by its path, 0 when it isn't there. */
        int find(String path) throws IOException {
            path = root + path; int n = 2; String at = "";
            for (String part : path.split("/")) {
                TreeMap<String, Integer> f = seen.get(at); if (f == null) seen.put(at, f = folder(n));
                Integer i = f.get(part); if (i == null) return 0; n = i; at += part + "/";
            }
            return n;
        }
        /** The names in a folder. */
        List<String> names(String path) throws IOException { int n = find(path); return n == 0 ? new ArrayList<>() : new ArrayList<>(folder(n).keySet()); }
        /** Reads a file by its path, null when it isn't there. */
        byte[] read(String path) throws IOException { int n = find(path); return n == 0 ? null : content(n); }
    }
}
