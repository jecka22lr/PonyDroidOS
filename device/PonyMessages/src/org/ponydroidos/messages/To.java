// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.messages;

import org.ponydroidos.look.T9;
import static org.ponydroidos.t.Tr.tr;

import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.telephony.PhoneNumberUtils;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Who the message goes to: type a name or a number. Also what other apps share to. */
public class To extends Page {
    /** Somebody to write to: name, number and the keys that spell the name. */
    private static final class One { String name, kana, number, digits, pic, kind; }
    private List<One> all = new ArrayList<>(); private List<Object> items = new ArrayList<>(); private final List<One> to = new ArrayList<>(); private final StringBuilder typed = new StringBuilder(); private final Rows rows = new Rows();

    /** Shows everybody with a number; opened with a number, it goes straight on. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); build(rows); List<String> n = getIntent().getData() == null ? new ArrayList<>() : numbers(getIntent().getData()); if (!n.isEmpty()) { talk(n); return; }
        head(); keys(); bg(() -> {
            List<One> l = new ArrayList<>(); try (Cursor q = getContentResolver().query(Phone.CONTENT_URI, new String[]{Phone.DISPLAY_NAME_PRIMARY, Phone.PHONETIC_NAME, Phone.NUMBER, Phone.PHOTO_THUMBNAIL_URI, Phone.TYPE, Phone.LABEL}, null, null, Phone.SORT_KEY_PRIMARY)) {
                while (q != null && q.moveToNext()) { One o = new One(); o.name = q.getString(0); o.kana = q.getString(1); o.number = q.getString(2); if (o.number == null) continue; if (o.name == null) o.name = o.number; o.digits = T9.digits(o.number); o.pic = q.getString(3); o.kind = String.valueOf(Phone.getTypeLabel(getResources(), q.getInt(4), q.getString(5))); boolean twice = false; for (int i = l.size() - 1; i >= 0 && l.get(i).name.equals(o.name); i--) twice |= PhoneNumberUtils.compare(l.get(i).number, o.number); if (!twice) l.add(o); }
            } catch (RuntimeException e) { android.util.Log.w("PonyMessages", "to", e); }
            ui(() -> { all = l; show(); });
        });
    }
    /** smsto:123,456?body=... */
    static List<String> numbers(Uri u) {
        List<String> l = new ArrayList<>(); String s = u.getSchemeSpecificPart(); if (s == null) return l; int q = s.indexOf('?'); if (q >= 0) s = s.substring(0, q); for (String n : s.replace("//", "").split("[,;]")) { String x = n.trim(); if (!x.contains("@")) x = PhoneNumberUtils.stripSeparators(PhoneNumberUtils.replaceUnicodeDigits(x)); if (!x.isEmpty() && !l.contains(x)) l.add(x); } return l;
    }
    /** The text another app wants to send. */
    static String body(Intent i) {
        for (String e : new String[]{"sms_body", Intent.EXTRA_TEXT}) { CharSequence s = i.getCharSequenceExtra(e); if (!TextUtils.isEmpty(s)) return s.toString(); }
        String q = i.getData() == null ? null : i.getData().getEncodedSchemeSpecificPart(); int at = q == null ? -1 : q.indexOf('?'); if (at >= 0) for (String p : q.substring(at + 1).split("&")) if (p.toLowerCase().startsWith("body=")) return Uri.decode(p.substring(5).replace("+", "%20")); return null;
    }
    /** On to the message itself. */
    private void talk(List<String> n) {
        Intent i = getIntent(), x = new Intent(this, Talk.class).putStringArrayListExtra("to", new ArrayList<>(n)); String b = body(i); if (b != null) x.putExtra("body", b); ArrayList<Uri> f = new ArrayList<>();
        if (Intent.ACTION_SEND_MULTIPLE.equals(i.getAction())) { ArrayList<Uri> l = i.getParcelableArrayListExtra(Intent.EXTRA_STREAM); if (l != null) f.addAll(l); } else { Uri u = i.getParcelableExtra(Intent.EXTRA_STREAM); if (u != null) f.add(u); }
        if (!f.isEmpty()) { x.putParcelableArrayListExtra("files", f).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION); android.content.ClipData c = null; for (Uri u : f) if (c == null) c = android.content.ClipData.newRawUri(null, u); else c.addItem(new android.content.ClipData.Item(u)); x.setClipData(c); } startActivity(x); finish();
    }
    /** Shows who fits the typed keys, best ones first. */
    private void show() {
        List<Object> l = new ArrayList<>(), later = new ArrayList<>(), last = new ArrayList<>(); String t = typed.toString();
        for (One o : all) { if (t.isEmpty()) { l.add(o); continue; } int[] at = T9.find(o.name, t); if (at == null && o.kana != null) at = T9.find(o.kana, t); if (at != null) (at[0] == 0 ? l : later).add(o); else if (T9.inNumber(o.digits, t)) last.add(o); }
        l.addAll(later); l.addAll(last); if (t.length() > 1) l.add(t); items = l; rows.notifyDataSetChanged(); say(l.isEmpty() ? tr(t.isEmpty() ? R.string.type_number : R.string.nobody) : ""); if (!l.isEmpty()) { lv.setSelection(0); lv.requestFocus(); } head(); keys(); ui(this::keys);
    }
    /** The title: what was typed, and who is picked already. */
    private void head() { List<String> n = new ArrayList<>(); for (One o : to) n.add(o.name); title.setText(typed.length() > 0 ? typed : tr(R.string.to)); sub.setVisibility(View.VISIBLE); sub.setText(n.isEmpty() ? tr(R.string.type_to_find) : TextUtils.join(", ", n)); }
    /** Turns people into rows. */
    private final class Rows extends BaseAdapter {
        @Override public int getCount() { return items.size(); }
        @Override public Object getItem(int i) { return items.get(i); }
        @Override public long getItemId(int i) { return i; }
        /** Fills a row, with a tick when picked. */
        @Override public View getView(int i, View v, ViewGroup g) {
            LinearLayout l = (LinearLayout) v; if (l == null) { l = new LinearLayout(To.this); l.setGravity(Gravity.CENTER_VERTICAL); l.setPadding(dp(10), dp(5), dp(10), dp(5)); l.setMinimumHeight(dp(52)); l.addView(new ImageView(To.this), new LinearLayout.LayoutParams(dp(36), dp(36))); LinearLayout t = new LinearLayout(To.this); t.setOrientation(LinearLayout.VERTICAL); t.setPadding(dp(10), 0, 0, 0); for (int n = 0; n < 2; n++) { TextView x = new TextView(To.this); x.setTextSize(n == 0 ? 17.5f : 13); if (n == 0) x.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); x.setTextColor(n == 0 ? k.text : k.dim); x.setSingleLine(); x.setEllipsize(TextUtils.TruncateAt.END); t.addView(x); } l.addView(t, new LinearLayout.LayoutParams(0, -2, 1)); }
            LinearLayout t = (LinearLayout) l.getChildAt(1); TextView a = (TextView) t.getChildAt(0), b = (TextView) t.getChildAt(1); Object o = items.get(i);
            if (o instanceof String) { a.setText(tr(R.string.send_to, o)); b.setVisibility(View.GONE); ((ImageView) l.getChildAt(0)).setImageBitmap(face("", null, null)); }
            else { One x = (One) o; a.setText((to.contains(x) ? "✓ " : "") + x.name); b.setVisibility(View.VISIBLE); b.setText(x.number + " · " + x.kind); ((ImageView) l.getChildAt(0)).setImageBitmap(face(x.name, x.pic, rows::notifyDataSetChanged)); } return l;
        }
    }
    /** The person on a row; a typed number counts as one. */
    private One at(int i) { if (i < 0 || i >= items.size()) return null; Object o = items.get(i); if (o instanceof One) return (One) o; One x = new One(); x.name = x.number = (String) o; return x; }
    /** Says at the bottom what the keys do. */
    @Override void keys() { boolean s = lv.getSelectedItemPosition() >= 0 && !items.isEmpty(); bar.set(typed.length() > 0 ? "CLR" : "✱", tr(typed.length() > 0 ? R.string.erase : R.string.menu), s ? "OK" : null, tr(to.isEmpty() ? R.string.write : R.string.done), s ? "#" : null, tr(R.string.add_more)); }
    /** OK: this one (and those picked before), on to the message. */
    @Override void open(int i) { One o = at(i); if (o != null && (to.isEmpty() || typed.length() > 0) && !to.contains(o)) to.add(o); List<String> n = new ArrayList<>(); for (One x : to) n.add(x.number); if (!n.isEmpty()) talk(n); }
    /** Hash picks several. */
    @Override void hash() { One o = at(lv.getSelectedItemPosition()); if (o == null) return; if (!to.remove(o)) to.add(o); typed.setLength(0); show(); }
    /** Typing searches right away. */
    @Override boolean digit(char c) { typed.append(c); show(); return true; }
    /** Back takes off the last digit, then the last person, then leaves. */
    @Override public void onBackPressed() { if (typed.length() > 0) { typed.setLength(typed.length() - 1); show(); } else if (!to.isEmpty()) { to.remove(to.size() - 1); show(); } else super.onBackPressed(); }
    /** The menu: write a number, for those who aren't in the contacts. */
    @Override void menu() {
        new Menu().add(R.string.write_number, () -> { EditText t = new EditText(this); t.setInputType(android.text.InputType.TYPE_CLASS_PHONE); t.setText(typed); t.setSelection(t.length()); android.app.AlertDialog x = new android.app.AlertDialog.Builder(this).setTitle(tr(R.string.write_number)).setView(t).setPositiveButton(tr(R.string.write), (y, i) -> { List<String> n = new ArrayList<>(); for (One o : to) n.add(o.number); String s = PhoneNumberUtils.stripSeparators(t.getText().toString()); if (!s.isEmpty()) n.add(s); if (!n.isEmpty()) talk(n); }).setNegativeButton(android.R.string.cancel, null).create(); x.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE); x.show(); t.requestFocus(); }).show(tr(R.string.to));
    }
}
