// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.contacts;

import org.ponydroidos.look.T9;
import static org.ponydroidos.t.Tr.tr;
import static org.ponydroidos.t.Tr.trn;

import android.accounts.Account;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ContentProviderOperation;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.provider.ContactsContract.CommonDataKinds.StructuredName;
import android.provider.ContactsContract.Contacts;
import android.provider.ContactsContract.Data;
import android.text.TextUtils;
import android.widget.Toast;

import com.android.vcard.*;
import com.android.vcard.exception.VCardException;
import com.android.vcard.exception.VCardNestedException;
import com.android.vcard.exception.VCardVersionException;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Contact files (.vcf) in and out, and contacts from the SIM card. */
public class Cards extends Activity {
    static final String SIM = "sim", FILE = "file", SAVE = "save"; private static final int OPEN = 1, CREATE = 2;
    private final Handler main = new Handler(Looper.getMainLooper()); private AlertDialog wait; private volatile boolean stop;

    /** Works out what is wanted: read cards, save them, or fetch from the SIM card. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); if (checkSelfPermission(android.Manifest.permission.WRITE_CONTACTS) != 0) { end(tr(R.string.needs_permission)); return; }
        if (b != null) return; String a = getIntent().getAction(); Uri u = getIntent().getData(); if (u == null) u = getIntent().getParcelableExtra(Intent.EXTRA_STREAM);
        try {
            if (SIM.equals(a)) sim(); else if (FILE.equals(a)) startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"text/x-vcard", "text/vcard", "text/directory"}).addCategory(Intent.CATEGORY_OPENABLE), OPEN);
            else if (SAVE.equals(a)) startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("text/x-vcard").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE, "contacts.vcf"), CREATE);
            else if (u != null) look(u); else finish();
        } catch (ActivityNotFoundException e) { end(tr(R.string.no_app)); }
    }
    /** The file that was picked. */
    @Override protected void onActivityResult(int q, int r, Intent x) { super.onActivityResult(q, r, x); if (r != RESULT_OK || x == null || x.getData() == null) { finish(); return; } if (q == OPEN) look(x.getData()); else save(x.getData()); }
    /** Leaving stops the work. */
    @Override protected void onDestroy() { stop = true; if (wait != null) wait.dismiss(); super.onDestroy(); }

    private void ui(Runnable r) { main.post(() -> { if (!isDestroyed()) r.run(); }); }
    /** Says how it went and closes. */
    private void end(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); finish(); }
    /** The window that shows how far it is. */
    private void busy(String s) { if (wait == null) { wait = new AlertDialog.Builder(this).setMessage(s).setNegativeButton(android.R.string.cancel, (x, i) -> { stop = true; finish(); }).setCancelable(false).create(); wait.show(); } else wait.setMessage(s); }
    /** Closes that window. */
    private void quiet() { if (wait != null) { wait.dismiss(); wait = null; } }
    /** Asks before adding, and says where the contacts will go. */
    private void ask(int n, Runnable yes) {
        quiet(); new Thread(() -> {
            List<Account> l = Book.accounts(this); Account h = Book.home(this);
            ui(() -> new AlertDialog.Builder(this).setTitle(trn(R.plurals.import_q, n, n)).setMessage(l.isEmpty() ? null : tr(R.string.goes_to, h == null ? tr(R.string.this_phone) : h.name)).setPositiveButton(tr(R.string.add), (x, i) -> yes.run()).setNegativeButton(android.R.string.cancel, (x, i) -> finish()).setOnCancelListener(x -> finish()).show());
        }).start();
    }

    // ---- files

    /** Looks through the file first: how many, and which kind of cards. */
    private void look(Uri u) {
        busy(tr(R.string.reading)); new Thread(() -> {
            int[] found = {0, 0}; String set = null; String bad = null;
            try {
                for (int v = 0; v < 3; v++) {
                    VCardEntryCounter n = new VCardEntryCounter(); VCardSourceDetector s = new VCardSourceDetector(); VCardParser p = v == 0 ? new VCardParser_V21() : v == 1 ? new VCardParser_V30() : new VCardParser_V40(); p.addInterpreter(n); p.addInterpreter(s);
                    try (InputStream i = getContentResolver().openInputStream(u)) { if (i == null) throw new IOException("nothing there"); try { p.parse(i); } catch (VCardNestedException ignored) { } found[0] = n.getCount(); found[1] = s.getEstimatedType(); set = s.getEstimatedCharset(); break; } catch (VCardVersionException e) { if (v == 2) throw e; }
                }
            } catch (IOException | VCardException | RuntimeException e) { android.util.Log.w("PonyContacts", "look", e); bad = tr(R.string.bad_file); }
            String b = bad, cs = set; ui(() -> { if (b != null || found[0] == 0) end(b != null ? b : tr(R.string.empty_file)); else ask(found[0], () -> read(u, found[0], found[1], cs)); });
        }).start();
    }
    /** Adds the contacts from the file. */
    private void read(Uri u, int count, int type, String set) {
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); busy(tr(R.string.adding, 0, count)); new Thread(() -> {
            int[] done = {0}; boolean ok = false;
            try {
                Account home = Book.home(this); int t = type == VCardConfig.VCARD_TYPE_UNKNOWN ? VCardConfig.getVCardTypeFromString("default") : type;
                for (int v = 0; v < 3 && !ok; v++) {
                    VCardParser p = v == 0 ? new VCardParser_V21(t) : v == 1 ? new VCardParser_V30(t) : new VCardParser_V40(t); VCardEntryConstructor c = new VCardEntryConstructor(t, home, set); c.addEntryHandler(new VCardEntryCommitter(getContentResolver()));
                    c.addEntryHandler(new VCardEntryHandler() { @Override public void onStart() { } @Override public void onEnd() { } @Override public void onEntryCreated(VCardEntry e) { if (stop) p.cancel(); if (++done[0] % 5 == 0) { int n = done[0]; ui(() -> busy(tr(R.string.adding, n, count))); } } }); p.addInterpreter(c);
                    try (InputStream i = getContentResolver().openInputStream(u)) { try { p.parse(i); } catch (VCardNestedException ignored) { } ok = true; } catch (VCardVersionException e) { if (v == 2) throw e; }
                }
            } catch (IOException | VCardException | RuntimeException e) { android.util.Log.w("PonyContacts", "read", e); ok = false; }
            boolean good = ok; ui(() -> end(good ? trn(R.plurals.added, done[0], done[0]) : tr(R.string.partly, done[0], count)));
        }).start();
    }
    /** Writes all contacts to a file. */
    private void save(Uri u) {
        busy(tr(R.string.saving)); new Thread(() -> {
            List<String> l = new ArrayList<>(); String bad = null;
            try (Cursor q = getContentResolver().query(Contacts.CONTENT_URI, new String[]{Contacts.LOOKUP_KEY}, null, null, null); OutputStream o = getContentResolver().openOutputStream(u, "wt")) {
                while (q != null && q.moveToNext()) l.add(q.getString(0)); if (o == null) throw new IOException("no file");
                for (int i = 0; i < l.size() && !stop; i += 40) {
                    try (InputStream in = getContentResolver().openInputStream(Uri.withAppendedPath(Contacts.CONTENT_MULTI_VCARD_URI, Uri.encode(TextUtils.join(":", l.subList(i, Math.min(l.size(), i + 40))))))) { if (in == null) throw new IOException("no cards"); byte[] b = new byte[16384]; int n; while ((n = in.read(b)) > 0) o.write(b, 0, n); }
                }
            } catch (IOException | RuntimeException e) { android.util.Log.w("PonyContacts", "save", e); bad = tr(R.string.not_written); }
            String b = bad; ui(() -> end(b != null ? b : trn(R.plurals.written, l.size(), l.size())));
        }).start();
    }

    // ---- the SIM card

    /** Finds the contacts on the SIM card that aren't in the phone yet. */
    private void sim() {
        busy(tr(R.string.reading)); new Thread(() -> {
            List<String[]> l = new ArrayList<>(); Set<String> had = new HashSet<>(); String bad = null;
            try {
                for (List<String> x : Book.numbers(this).values()) had.addAll(x);
                try (Cursor q = getContentResolver().query(Uri.parse("content://icc/adn"), null, null, null, null)) { if (q == null) bad = tr(R.string.no_sim); else { int n = q.getColumnIndex("name"), t = q.getColumnIndex("number"); while (q.moveToNext()) { String a = q.getString(n), b = q.getString(t); if (!TextUtils.isEmpty(b)) l.add(new String[]{TextUtils.isEmpty(a) ? b : a, b}); } } }
            } catch (RuntimeException e) { android.util.Log.w("PonyContacts", "sim", e); bad = tr(R.string.no_sim); }
            String b = bad; ui(() -> {
                quiet(); if (b != null || l.isEmpty()) { end(b != null ? b : tr(R.string.empty_sim)); return; }
                String[] n = new String[l.size()]; boolean[] on = new boolean[n.length]; for (int i = 0; i < n.length; i++) { n[i] = l.get(i)[0] + "\n" + l.get(i)[1]; on[i] = !had.contains(T9.digits(l.get(i)[1])); }
                new AlertDialog.Builder(this).setTitle(tr(R.string.from_sim)).setMultiChoiceItems(n, on, (x, i, c) -> on[i] = c).setPositiveButton(tr(R.string.add), (x, i) -> { List<String[]> w = new ArrayList<>(); for (int j = 0; j < on.length; j++) if (on[j]) w.add(l.get(j)); if (w.isEmpty()) finish(); else take(w); }).setNegativeButton(android.R.string.cancel, (x, i) -> finish()).setOnCancelListener(x -> finish()).show();
            });
        }).start();
    }
    /** Adds those. */
    private void take(List<String[]> l) {
        busy(tr(R.string.adding, 0, l.size())); new Thread(() -> {
            String bad = null; Account home = Book.home(this); ArrayList<ContentProviderOperation> o = new ArrayList<>();
            try {
                for (int i = 0; i < l.size(); i++) {
                    int r = o.size(); o.add(Book.raw(home)); o.add(ContentProviderOperation.newInsert(Data.CONTENT_URI).withValueBackReference(Data.RAW_CONTACT_ID, r).withValue(Data.MIMETYPE, StructuredName.CONTENT_ITEM_TYPE).withValue(StructuredName.DISPLAY_NAME, l.get(i)[0]).build()); o.add(ContentProviderOperation.newInsert(Data.CONTENT_URI).withValueBackReference(Data.RAW_CONTACT_ID, r).withValue(Data.MIMETYPE, Phone.CONTENT_ITEM_TYPE).withValue(Phone.NUMBER, l.get(i)[1]).withValue(Phone.TYPE, Phone.TYPE_MOBILE).build());
                    if (o.size() > 90 || i == l.size() - 1) { Book.run(this, o); o.clear(); }
                }
            } catch (IOException e) { android.util.Log.w("PonyContacts", "take", e); bad = tr(R.string.not_saved); }
            String b = bad; ui(() -> end(b != null ? b : trn(R.plurals.added, l.size(), l.size())));
        }).start();
    }
}
