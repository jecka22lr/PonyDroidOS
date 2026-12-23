package org.ponydroidos.outerlab;

import static org.ponydroidos.t.Tr.*;


import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * PonyDroidOS Outer Lab: remote control for OuterService. Every control writes
 * straight to prefs and pokes the service, so closing this changes nothing outside.
 */
public class LabActivity extends Activity {
    private final Handler mH = new Handler(Looper.getMainLooper());
    private SharedPreferences mP;
    private LinearLayout mRoot, mRotBox;
    private ImageView mPreview;
    private TextView mStatus, mKeyLog;
    private Spinner mScene, mLedSlot;
    private SeekBar mR, mG, mB;
    private View mSwatch;
    private final List<EditText> mEdits = new ArrayList<>();
    private final List<String> mEditKeys = new ArrayList<>();
    private boolean mLoadingSlot, mBuilding;

    /** Does something with the service, if it runs. */
    private static void with(Consumer<OuterService> f) {
        OuterService s = OuterService.instance;
        if (s != null) f.accept(s);
    }

    /** Starts the service if needed and builds the screen. */
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        mP = Lib.prefs(this);
        OuterService.start(this);
        Lib.loadFonts();
        mBuilding = true;
        buildUi();
        mBuilding = false;
        ponyCategories();   // K9e: Kisekae-style categories
        Dress.up(mRoot);   // K11h: the theme's buttons, fields and rows
    }

    /** Keeps the preview up to date while on the screen. */
    @Override protected void onResume() { super.onResume(); mH.removeCallbacks(mTick); mH.post(mTick); }
    /** Off the screen: stops that. */
    @Override protected void onPause() { mH.removeCallbacks(mTick); super.onPause(); }

    /** Lets go of the log. */
    @Override
    protected void onDestroy() {
        with(s -> s.onLog = null);
        mH.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    // ------------------------------------------------------------------ UI helpers

    /** Screen pixels for a size that is the same on every screen. */
    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    /** Opens the gallery for one kind of thing. */
    private void gallery(int cat) {   // K7a
        saveEdits();
        startActivity(new android.content.Intent(this, Gallery.class).putExtra(Gallery.EXTRA, cat));
    }

    /** Adds a heading. */
    private void header(String t) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(16);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setPadding(0, dp(14), 0, dp(4));
        v.setTextColor(ponyAccent());   // K9e: the theme's accent (was a fixed red)
        v.setTag("pony_header");
        mRoot.addView(v);
    }

    // ------------------------------------------------------------------ K9e: categories, like Kisekae
    private static final String[][] PONY_CATS = {
            {tr(R.string.screens), tr(R.string.outer_screen), tr(R.string.my_screens), tr(R.string.screen_changes), tr(R.string.resting_screen), tr(R.string.galleries), tr(R.string.bouncing_ball), tr(R.string.starfield),
                    tr(R.string.now_playing), tr(R.string.lyrics), tr(R.string.notifications_mode), tr(R.string.blinker)},
            {tr(R.string.launcher_and_apps), tr(R.string.launcher), tr(R.string.games), tr(R.string.recorder), tr(R.string.find_my_phone)},
            {tr(R.string.side_key_and_lid), tr(R.string.side_key), tr(R.string.lid_closed_and_battery)},
            {tr(R.string.calls_and_notifications), tr(R.string.calls), tr(R.string.ringing_led), tr(R.string.main_call_screen), tr(R.string.notifications)},
            {tr(R.string.lights), tr(R.string.brightness), tr(R.string.side_led), tr(R.string.stealth)},
            {tr(R.string.battery_and_charging), tr(R.string.power_use), tr(R.string.charging), tr(R.string.headphones)},
            {tr(R.string.experimental), tr(R.string.experimental)},   // K10o
            {tr(R.string.about), tr(R.string.log), tr(R.string.info)}};
    private final java.util.LinkedHashMap<String, java.util.List<View>> mCatViews = new java.util.LinkedHashMap<>();
    private final java.util.List<View> mCatRows = new java.util.ArrayList<>();
    private final java.util.LinkedHashMap<String, LinearLayout> mCatBoxes = new java.util.LinkedHashMap<>();
    private String mCatOpen;

    /** The accent colour. */
    private int ponyAccent() {
        android.content.res.TypedArray a = getTheme().obtainStyledAttributes(new int[]{android.R.attr.colorAccent});
        int c = a.getColor(0, 0xffB3263A); a.recycle(); return c;
    }

    /** Splits the long page into categories: every section (a header and what follows it) goes to its category;
     *  a list of the categories is shown first. Unknown sections land in "More". */
    private void ponyCategories() {
        java.util.Map<String, String> catOf = new java.util.HashMap<>();
        for (String[] c : PONY_CATS) for (int i = 1; i < c.length; i++) catOf.put(c[i], c[0]);
        for (String[] c : PONY_CATS) mCatViews.put(c[0], new java.util.ArrayList<>());
        java.util.List<View> cur = null; int firstSection = -1;
        for (int i = 0; i < mRoot.getChildCount(); i++) {
            View v = mRoot.getChildAt(i);
            if ("pony_header".equals(v.getTag())) {
                if (firstSection < 0) firstSection = i;
                String title = ((TextView) v).getText().toString();
                String cat = catOf.containsKey(title) ? catOf.get(title) : tr(R.string.more);
                cur = mCatViews.computeIfAbsent(cat, k -> new java.util.ArrayList<>());
            }
            if (cur != null) cur.add(v);
        }
        if (firstSection < 0) return;
        mCatViews.values().removeIf(java.util.List::isEmpty);
        // each category's sections move into one container; only containers are shown / hidden (sections keep
        // hiding their own rows as before)
        for (java.util.Map.Entry<String, java.util.List<View>> e : mCatViews.entrySet()) {
            LinearLayout box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL);
            for (View v : e.getValue()) {
                ViewGroup.LayoutParams lp = v.getLayoutParams();
                mRoot.removeView(v);
                if (lp != null) box.addView(v, lp); else box.addView(v);
            }
            mCatBoxes.put(e.getKey(), box);
        }
        int at = firstSection;
        android.util.TypedValue bg = new android.util.TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackground, bg, true);
        for (java.util.Map.Entry<String, java.util.List<View>> e : mCatViews.entrySet()) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(dp(8), dp(12), dp(8), dp(12));
            row.setBackgroundResource(bg.resourceId); row.setTag("pony_row");
            row.setFocusable(true); row.setClickable(true);
            TextView t = new TextView(this); t.setText(e.getKey());
            t.setTextAppearance(android.R.style.TextAppearance_DeviceDefault_Medium);
            StringBuilder sum = new StringBuilder();
            for (View v : e.getValue()) if ("pony_header".equals(v.getTag())) sum.append(sum.length() == 0 ? "" : ", ").append(((TextView) v).getText());
            TextView s2 = new TextView(this); s2.setText(sum); s2.setTextAppearance(android.R.style.TextAppearance_DeviceDefault_Small);
            row.addView(t); row.addView(s2);
            final String cat = e.getKey();
            row.setOnClickListener(v -> ponyOpenCat(cat));
            mRoot.addView(row, at++);
            mCatRows.add(row);
        }
        for (LinearLayout box : mCatBoxes.values()) mRoot.addView(box, at++);
        ponyOpenCat(null);
    }

    /** null = the list of categories; otherwise only that category's sections. */
    private void ponyOpenCat(String cat) {
        mCatOpen = cat;
        for (View r : mCatRows) r.setVisibility(cat == null ? View.VISIBLE : View.GONE);
        for (java.util.Map.Entry<String, LinearLayout> e : mCatBoxes.entrySet())
            e.getValue().setVisibility(e.getKey().equals(cat) ? View.VISIBLE : View.GONE);
        setTitle(cat == null ? tr(R.string.outer_lab) : cat);
        View sv = (View) mRoot.getParent();
        if (sv instanceof ScrollView) sv.post(() -> ((ScrollView) sv).scrollTo(0, 0));
        if (cat == null && !mCatRows.isEmpty()) mCatRows.get(0).requestFocus();
    }

    /** Back closes a category first. */
    @Override public void onBackPressed() {
        if (mCatOpen != null) { ponyOpenCat(null); return; }   // K9e: back to the categories first
        super.onBackPressed();
    }

    /** Adds a small text. */
    private TextView small(String t) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(12);
        mRoot.addView(v);
        return v;
    }

    /** Adds a button. */
    private Button button(String t, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(t);
        b.setAllCaps(false);
        b.setOnClickListener(l);
        mRoot.addView(b);
        return b;
    }

    /** K10v: which applets are on the launcher's first menu, in the order they are ticked. */
    private void firstMenu() {
        Launcher.Item[] all = Applets.every(); java.util.List<String> on = new java.util.ArrayList<>(java.util.Arrays.asList(mP.getString("ln_first", Applets.FIRST).split(","))); on.removeIf(String::isEmpty);
        ArrayAdapter<Launcher.Item> a = new ArrayAdapter<Launcher.Item>(this, android.R.layout.simple_list_item_1, all) {
            @Override public View getView(int i, View v, ViewGroup g) { TextView t = (TextView) super.getView(i, v, g); int n = on.indexOf(all[i].id); t.setText((n < 0 ? "–  " : n + 1 + "  ") + all[i].label); return t; }
        };
        android.app.AlertDialog d = new android.app.AlertDialog.Builder(this).setTitle(tr(R.string.ln_first)).setAdapter(a, null).setPositiveButton(android.R.string.ok, null).create();
        d.getListView().setOnItemClickListener((l, v, i, id) -> {
            if (!on.remove(all[i].id)) { if (on.size() >= Applets.MOST) { android.widget.Toast.makeText(this, tr(R.string.ln_full, Applets.MOST), android.widget.Toast.LENGTH_SHORT).show(); return; } on.add(all[i].id); }
            mP.edit().putString("ln_first", android.text.TextUtils.join(",", on)).apply(); a.notifyDataSetChanged();
        });
        d.show();
    }

    /** Puts things beside each other. */
    private void row(View... vs) {
        LinearLayout r = new LinearLayout(this);
        for (View v : vs) {
            ((ViewGroup) v.getParent()).removeView(v);
            r.addView(v, new LinearLayout.LayoutParams(0, -2, 1));
        }
        mRoot.addView(r);
    }

    /** Adds a list to choose from. */
    private Spinner spinner(String label, String[] items, int sel, Consumer<Integer> onSel) {
        small(label);
        Spinner s = new Spinner(this, Spinner.MODE_DIALOG);
        ArrayAdapter<String> a = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, items) {
            @Override public View getView(int i, View v, ViewGroup g) { View r = super.getView(i, v, g); Dress.choice((TextView) r); return r; }
        };
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        s.setAdapter(a);
        s.setSelection(Math.max(0, Math.min(items.length - 1, sel)));
        s.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            boolean first = true;
            @Override public void onItemSelected(AdapterView<?> av, View v, int p, long id) {
                if (first) { first = false; return; }   // ignore the initial callback from setSelection
                onSel.accept(p);
            }
            @Override public void onNothingSelected(AdapterView<?> av) { }
        });
        mRoot.addView(s);
        return s;
    }

    /** PonyDroidOS K5b: anything but "Panel off" costs battery with the lid closed; say so once per change. */
    private void idleWarn(Spinner sp) {
        int m = mP.getInt("idle_mode", 3);
        if (m == 3) return;
        String msg = m == 0
                ? tr(R.string.while_the_outer_screen_animates_with_the)
                : tr(R.string.the_panel_stays_lit_and_the_phone, m == 2 ? " " + tr(R.string.if_your_text_is_long_enough_to) : "");
        new android.app.AlertDialog.Builder(this)
                .setTitle(tr(R.string.battery_drain))
                .setMessage(msg)
                .setPositiveButton(tr(R.string.use_it_anyway), null)
                .setNegativeButton(tr(R.string.keep_panel_off), (d, w) -> {
                    mP.edit().putInt("idle_mode", 3).apply();
                    sp.setSelection(3);
                    with(OuterService::touch);
                })
                .show();
    }

    /** Adds such a list for a setting. */
    private Spinner spinnerPref(String label, String key, String[] items, int def, Runnable after) {
        return spinner(label, items, mP.getInt(key, def), p -> { mP.edit().putInt(key, p).apply(); after.run(); });
    }

    /** Adds a text field for a setting. */
    private void editPref(String label, String key, String def) {
        small(label);
        EditText e = new EditText(this);
        e.setText(mP.getString(key, def));
        e.setTextSize(14);
        mRoot.addView(e);
        mEdits.add(e);
        mEditKeys.add(key);
        if (PONY_FILE_KEYS.contains(key)) button(tr(R.string.pick_a_file), v -> ponyBrowse(key, e));   // K5f
    }

    // PonyDroidOS K5f: pick images / GIFs with the file browser instead of typing paths
    private static final java.util.Set<String> PONY_FILE_KEYS = new java.util.HashSet<>(java.util.Arrays.asList(
            "ball_img", "star_img", "chg_in_custom", "chg_out_custom", "ce_custom"));
    private String mBrowseKey;
    private EditText mBrowseField;

    /** Asks for a file for a field. */
    private void ponyBrowse(String key, EditText field) {
        mBrowseKey = key;
        mBrowseField = field;
        android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_GET_CONTENT)
                .setType("image/*").addCategory(android.content.Intent.CATEGORY_OPENABLE);
        try { startActivityForResult(i, 4242); }
        catch (android.content.ActivityNotFoundException x) { android.widget.Toast.makeText(this, tr(R.string.no_file_browser), android.widget.Toast.LENGTH_SHORT).show(); }
    }

    /** The file or contact that was picked. */
    @Override protected void onActivityResult(int req, int res, android.content.Intent data) {
        super.onActivityResult(req, res, data);
        if (req == 4343) { ponyContactPicked(res, data); return; }   // K5h
        if (req != 4242 || res != RESULT_OK || data == null || data.getData() == null || mBrowseKey == null) return;
        android.net.Uri u = data.getData();
        String mime = getContentResolver().getType(u);
        ponyDropCopies(mBrowseKey);   // K5f2: one copy per option, the old one goes
        File out = new File(getFilesDir(), mBrowseKey + ("image/gif".equals(mime) ? ".gif" : ".png"));
        try (java.io.InputStream in = getContentResolver().openInputStream(u);
             java.io.FileOutputStream os = new java.io.FileOutputStream(out)) {
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
        } catch (Exception x) {
            android.widget.Toast.makeText(this, tr(R.string.cant_read_that_file, x.getMessage()), android.widget.Toast.LENGTH_LONG).show();
            return;
        }
        out.setReadable(true, false);
        mBrowseField.setText(out.getAbsolutePath());
        mP.edit().putString(mBrowseKey, out.getAbsolutePath()).apply();
    }

    /** PonyDroidOS K5f2: delete the copied file(s) of an option. */
    private void ponyDropCopies(String key) {
        for (String ext : new String[] {".gif", ".png"}) new File(getFilesDir(), key + ext).delete();
    }

    // ------------------------------------------------------------ PonyDroidOS K5h
    private static final String[] PONY_COLOUR_NAMES = {tr(R.string.white), tr(R.string.red), tr(R.string.green), tr(R.string.blue), tr(R.string.yellow), tr(R.string.cyan), tr(R.string.magenta),
            tr(R.string.orange), tr(R.string.pink), tr(R.string.purple), tr(R.string.red_velvet)};
    private static final int[] PONY_COLOURS = {0xFFFFFF, 0xFF0000, 0x00FF00, 0x0000FF, 0xFFCC00, 0x00FFFF, 0xFF00FF,
            0xFF6000, 0xFF4080, 0x8020FF, 0xB3263A};
    private LinearLayout mCledBox;

    /** The place of a colour in our list. */
    private static int ponyColourIndex(int c) {
        for (int i = 0; i < PONY_COLOURS.length; i++) if (PONY_COLOURS[i] == c) return i;
        return 0;
    }

    /** The name of a colour. */
    private static String ponyColourName(int c) { return PONY_COLOUR_NAMES[ponyColourIndex(c)]; }

    /** Adds a tick for one of Android's settings. */
    private void sysCheck(String label, String key, int def) {
        CheckBox c = new CheckBox(this);
        c.setText(label);
        c.setChecked(android.provider.Settings.System.getInt(getContentResolver(), key, def) == 1);
        c.setOnCheckedChangeListener((b, on) -> android.provider.Settings.System.putInt(getContentResolver(), key, on ? 1 : 0));
        mRoot.addView(c);
    }

    /** Shows the contacts that have a colour of their own. */
    private void buildCled() {
        if (mCledBox == null) return;
        mCledBox.removeAllViews();
        for (String k : new java.util.TreeSet<>(mP.getAll().keySet())) {
            if (!k.startsWith("cled_")) continue;
            String d9 = k.substring(5);
            String name = mP.getString("cledn_" + d9, d9);
            LinearLayout row = new LinearLayout(this);
            TextView t = new TextView(this);
            t.setText(name + ": " + ponyColourName(mP.getInt(k, 0xFFFFFF)));
            t.setTextSize(14);
            row.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            Button rm = new Button(this);
            rm.setText(tr(R.string.remove));
            rm.setAllCaps(false);
            rm.setOnClickListener(v -> { mP.edit().remove(k).remove("cledn_" + d9).apply(); buildCled(); });
            row.addView(rm);
            mCledBox.addView(row);
        }
        Dress.up(mCledBox);
    }

    /** Adds a picked contact to those. */
    private void ponyContactPicked(int res, android.content.Intent data) {
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        String number = null, name = null;
        try (android.database.Cursor c = getContentResolver().query(data.getData(), new String[] {
                android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER,
                android.provider.ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) { number = c.getString(0); name = c.getString(1); }
        } catch (RuntimeException e) { return; }
        if (number == null) return;
        final String d9 = OuterService.digits9(number), who = name == null ? number : name;
        new android.app.AlertDialog.Builder(this)
                .setTitle(tr(R.string.led_colour_for, who))
                .setItems(PONY_COLOUR_NAMES, (dl, i) -> {
                    mP.edit().putInt("cled_" + d9, PONY_COLOURS[i]).putString("cledn_" + d9, who).apply();
                    buildCled();
                })
                .show();
    }

    /** Stores what was typed. */
    private void saveEdits() {
        SharedPreferences.Editor ed = mP.edit();
        for (int i = 0; i < mEdits.size(); i++) ed.putString(mEditKeys.get(i), mEdits.get(i).getText().toString());
        for (int i = 0; i < mEdits.size(); i++) {   // K5f2: an option no longer pointing at its copy drops it
            String k = mEditKeys.get(i);
            if (PONY_FILE_KEYS.contains(k) && !mEdits.get(i).getText().toString().startsWith(getFilesDir().getAbsolutePath()))
                ponyDropCopies(k);
        }
        ed.apply();
    }

    /** Adds a slider. */
    private SeekBar seek(String label, int min, int max, int value, Consumer<Integer> onChange) {
        TextView l = small(label + ": " + value);
        SeekBar s = new SeekBar(this);
        s.setMin(min);
        s.setMax(max);
        s.setProgress(value);
        s.setKeyProgressIncrement(Math.max(1, (max - min) / 50));
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int p, boolean u) {
                l.setText(label + ": " + p);
                if (!mBuilding) onChange.accept(p);
            }
            @Override public void onStartTrackingTouch(SeekBar sb) { }
            @Override public void onStopTrackingTouch(SeekBar sb) { }
        });
        mRoot.addView(s);
        return s;
    }

    /** PonyDroidOS K5c: typed numbers for times instead of fiddly sliders. */
    private EditText numPref(String label, String key, int min, int max, int def, Runnable after) {
        small(tr(R.string.label_from_to, label, min, max));
        EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER
                | (min < 0 ? android.text.InputType.TYPE_NUMBER_FLAG_SIGNED : 0));
        e.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        e.setText(String.valueOf(mP.getInt(key, def)));
        e.setTextSize(14);
        Runnable save = () -> {
            int v;
            try { v = Integer.parseInt(e.getText().toString().trim()); } catch (NumberFormatException x) { v = mP.getInt(key, def); }
            v = Math.max(min, Math.min(max, v));
            if (!String.valueOf(v).equals(e.getText().toString())) e.setText(String.valueOf(v));
            if (v != mP.getInt(key, def)) { mP.edit().putInt(key, v).apply(); after.run(); }
        };
        e.setOnEditorActionListener((tv, a, ev) -> { save.run(); return false; });
        e.setOnFocusChangeListener((v, has) -> { if (!has) save.run(); });
        mRoot.addView(e);
        return e;
    }

    /** Adds a slider for a setting. */
    private SeekBar seekPref(String label, String key, int min, int max, int def, Runnable after) {
        return seek(label, min, max, mP.getInt(key, def), p -> { mP.edit().putInt(key, p).apply(); after.run(); });
    }

    /** Adds a tick for a setting. */
    private CheckBox checkPref(String label, String key, boolean def, Runnable after) {
        CheckBox c = new CheckBox(this);
        c.setText(label);
        c.setChecked(mP.getBoolean(key, def));
        c.setOnCheckedChangeListener((x, on) -> { mP.edit().putBoolean(key, on).apply(); after.run(); });
        mRoot.addView(c);
        return c;
    }

    // ------------------------------------------------------------------ "this pushes the hardware" notes

    private final java.util.Set<String> mWarned = new java.util.HashSet<>();

    /** One-time heads-up for settings that work the hardware harder; "Don't show again" sticks. */
    private void warn(String id, String title, String msg) {
        if (mBuilding || mWarned.contains(id) || mP.getBoolean("nowarn_" + id, false)) return;
        mWarned.add(id);
        CheckBox never = new CheckBox(this);
        never.setText(tr(R.string.dont_show_again));
        LinearLayout box = new LinearLayout(this);
        box.setPadding(dp(20), dp(4), dp(20), 0);
        box.addView(never);
        new android.app.AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(msg)
                .setView(box)
                .setPositiveButton("OK", (d, w) -> { if (never.isChecked()) mP.edit().putBoolean("nowarn_" + id, true).apply(); })
                .show();
    }

    private static final String BRIGHT_MSG = tr(R.string.above_86_the_outer_panel_runs_brighter);
    private static final String FPS_MSG = tr(R.string.t_50_fps_and_up_or_flat_out);

    /** Long-text controls for one place; a place that was never set starts from the general style. */
    private void styleUi(String prefix, String where, Runnable after) {
        Scenes.TextStyle cur = Lib.style(mP, prefix);
        small(tr(R.string.long_text_here, where));
        spinner(tr(R.string.long_text), new String[] {tr(R.string.slide_past_the_edges), tr(R.string.fade_in_and_out_in_place), tr(R.string.slide_faded_at_the_edges),
                        tr(R.string.blink_one_word_at_a_time)},
                cur.mode, p -> { mP.edit().putInt(prefix + "text_mode", p).apply(); after.run(); });
        seek(tr(R.string.blink_ms_per_word), 100, 1500, cur.blinkMs,
                v -> { mP.edit().putInt(prefix + "blink_ms", v).apply(); after.run(); });
        seek(tr(R.string.blink_black_between_words_ms_0_none), 0, 1000, cur.gapMs,
                v -> { mP.edit().putInt(prefix + "blink_gap", v).apply(); after.run(); });
        CheckBox c = new CheckBox(this);
        c.setText(tr(R.string.blink_short_text_too_blinkie_style));
        c.setChecked(cur.blinkAll);
        c.setOnCheckedChangeListener((x, on) -> { mP.edit().putBoolean(prefix + "blink_all", on).apply(); after.run(); });
        mRoot.addView(c);
    }

    /** The names of a kind of choice. */
    private static String[] names(Enum<?>[] es) {
        String[] r = new String[es.length];
        for (int i = 0; i < es.length; i++) r[i] = es[i].name();
        return r;
    }

    private static final Runnable NOTHING = () -> { };
    private final Runnable mFlags = () -> with(OuterService::applyFlags);
    private final Runnable mSceneR = () -> with(OuterService::applyScene);
    private final Runnable mLedR = () -> with(OuterService::applyLed);

    /** Re-apply only if that scene is the one on screen. */
    private Runnable ifScene(int id) {
        return () -> with(s -> { if (s.scene() == id) s.applyScene(); });
    }

    // ------------------------------------------------------------------ UI

    /** Builds all settings. */
    private void buildUi() {
        ScrollView sv = new ScrollView(this);
        mRoot = new LinearLayout(this);
        mRoot.setOrientation(LinearLayout.VERTICAL);
        mRoot.setPadding(dp(8), dp(6), dp(8), dp(24));
        sv.addView(mRoot);
        setContentView(sv);

        mPreview = new ImageView(this);
        mPreview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        mPreview.setAdjustViewBounds(true);
        Dress.screen(mPreview);
        mRoot.addView(mPreview, new LinearLayout.LayoutParams(-1, dp(64)));
        mStatus = small("");

        row(button(tr(R.string.start_outer), v -> with(OuterService::startOuter)),
                button(tr(R.string.stop), v -> with(OuterService::stopOuter)));
        row(button(tr(R.string.panel_on), v -> with(s -> s.setPanel(true))),
                button(tr(R.string.panel_off), v -> with(s -> s.setPanel(false))));

        header(tr(R.string.galleries));   // PonyDroidOS K7a
        row(button(tr(R.string.clock_faces), v -> gallery(Gallery.CLOCK)), button(tr(R.string.fonts), v -> gallery(Gallery.FONT)));
        row(button(tr(R.string.charging), v -> gallery(Gallery.CHARGE)), button(tr(R.string.screen_changes), v -> gallery(Gallery.TRANSITION)));
        row(button(tr(R.string.plug_in), v -> gallery(Gallery.PLUG_IN)), button(tr(R.string.unplug), v -> gallery(Gallery.PLUG_OUT)));
        checkPref(tr(R.string.seconds_hand_on_analog_faces), "face_seconds", false, () -> with(OuterService::applyScene));   // K7c
        small(tr(R.string.kaomoji_face_one_per_mood_empty_default));   // K7d
        for (int i = 0; i < Faces2.KAO_MOODS.length; i++)
            editPref(tr(R.string.t_default, Faces2.KAO_LABELS[i], Faces2.KAO_DEF[i]), "kao_" + Faces2.KAO_MOODS[i], Faces2.KAO_DEF[i]);
        editPref(tr(R.string.countdown_face_date_yyyy_mm_dd_empty), "countdown_date", "");
        editPref(tr(R.string.countdown_face_label), "countdown_label", "DAYS TO GO");

        spinnerPref(tr(R.string.animation_speed_scrolling_text_starfield_ball), "anim_speed",
                new String[]{"0.25x", "0.5x", tr(R.string.normal), "2x", "4x", "8x"}, 2, () -> with(OuterService::applyScene));   // K7h

        header(tr(R.string.lid_closed_and_battery));   // PonyDroidOS K7e (K10o: the motion switches moved to Experimental)
        checkPref(tr(R.string.deep_standby_radios_off_after_the_lid), "ds_on", false, () -> with(OuterService::pmRefresh));
        numPref(tr(R.string.deep_standby_after_minutes), "ds_after", 5, 240, 30, () -> { });
        checkPref("  " + tr(R.string.wi_fi_off), "ds_wifi", true, () -> { });
        checkPref("  " + tr(R.string.bluetooth_off_never_with_bt_audio_connected), "ds_bt", true, () -> { });
        checkPref("  " + tr(R.string.mobile_data_off_calls_and_sms_still), "ds_data", false, () -> { });
        small(tr(R.string.never_while_music_plays_or_a_call));

        header(tr(R.string.outer_screen));
        mScene = spinner(tr(R.string.show_now), Lib.labels(Lib.SCENES), mP.getInt("scene", 0), p -> {
            saveEdits();
            with(s -> { if (s.scene() != p) s.gotoScene(p); });   // ignore our own sync from the service
        });
        editPref(tr(R.string.text_n_new_line), "text", "PonyDroidOS\\nOuter Lab");
        int fi = Math.max(0, Lib.index(mP.getString("font", "Default")));
        spinner(tr(R.string.font), Lib.fontNames.toArray(new String[0]), fi,
                p -> { mP.edit().putString("font", Lib.fontNames.get(p)).apply(); mSceneR.run(); });
        seekPref(tr(R.string.font_size), "size", 6, 36, 14, mSceneR);
        seekPref(tr(R.string.scroll_speed_px_s), "speed", 5, 200, 40, mSceneR);
        styleUi("", tr(R.string.text_marquee_resting_screen_end_cards), mSceneR);
        seek(tr(R.string.target_fps_0_flat_out), 0, 60, mP.getInt("fps", 30), v -> {
            mP.edit().putInt("fps", v).apply();
            mFlags.run();
            if (v == 0 || v >= 50) warn("fps", tr(R.string.high_frame_rate), FPS_MSG);
        });
        seekPref(tr(R.string.threshold), "threshold", 1, 254, 110, mFlags);
        checkPref(tr(R.string.flip_180), "flip", false, mFlags);
        checkPref(tr(R.string.auto_flip_while_main_screen_is_on), "autoflip", true, mFlags);
        checkPref(tr(R.string.invert), "invert", false, mFlags);
        checkPref(tr(R.string.dither_for_icons_images), "dither", false, mFlags);
        button(tr(R.string.apply_text), v -> { saveEdits(); mSceneR.run(); });

        header(tr(R.string.power_use));
        checkPref(tr(R.string.pause_the_outer_screen_while_the_lid), "pause_lid_open", true,   // K8l: on by default
                () -> with(OuterService::applyPower));
        checkPref(tr(R.string.turn_the_outer_screen_off_while_the), "panel_off_lid_open", false,   // K5c
                () -> with(OuterService::applyPower));
        checkPref(tr(R.string.still_screens_clock_plain_text_at_1), "slow_still", true,
                () -> with(OuterService::applyPower));
        small(tr(R.string.both_save_cpu_and_battery_untick_the));
        numPref(tr(R.string.turn_bluetooth_off_after_minutes_with_nothing), "bt_auto_min", 0, 720, 10,   // K5e
                () -> with(OuterService::btCheck));

        header(tr(R.string.screen_changes));
        spinnerPref(tr(R.string.transition), "tr_mode", Lib.labels(PonyScenes.TRANSITIONS), 1, () -> with(OuterService::applyTransition));
        numPref(tr(R.string.transition_length_ms), "tr_ms", 50, 2000, 250, () -> with(OuterService::applyTransition));
        checkPref(tr(R.string.also_animate_into_and_out_of_the), "tr_charge", false,   // K5f
                () -> with(OuterService::applyTransition));

        header(tr(R.string.charging));
        spinnerPref(tr(R.string.when_you_plug_in), "chg_in_mode", new String[] {tr(R.string.fluid_battery), tr(R.string.my_text_image_or_gif), tr(R.string.nothing)}, 0, NOTHING);
        spinnerPref(tr(R.string.when_you_unplug), "chg_out_mode", new String[] {tr(R.string.fluid_draining), tr(R.string.my_text_image_or_gif), tr(R.string.nothing)}, 0, NOTHING);
        checkPref(tr(R.string.charging_screen_while_plugged_in), "chg_screen", true, () -> with(OuterService::applyCharging));
        spinnerPref(tr(R.string.liquid_fills), "chg_dir", new String[] {tr(R.string.left_to_right), tr(R.string.right_to_left)}, 0, () -> with(OuterService::applyCharging));
        checkPref(tr(R.string.battery_outline), "chg_outline", true, () -> with(OuterService::applyCharging));
        checkPref(tr(R.string.dithered_liquid_edge), "chg_fade", false, () -> with(OuterService::applyCharging));
        numPref(tr(R.string.seconds_to_show_plug_in_unplug), "chg_sec", 1, 30, 4, NOTHING);
        editPref(tr(R.string.plug_in_your_text_or_a_file), "chg_in_custom", "Charging!");
        editPref(tr(R.string.unplug_your_text_or_a_file), "chg_out_custom", "Unplugged");
        row(button(tr(R.string.test_plug_in), v -> { saveEdits(); with(ponySvc -> ponySvc.testPlug(true)); }),
                button(tr(R.string.test_unplug), v -> { saveEdits(); with(ponySvc -> ponySvc.testPlug(false)); }));
        small(tr(R.string.side_key_or_the_next_screen_leaves));

        header(tr(R.string.headphones));   // PonyDroidOS K6d
        checkPref(tr(R.string.show_what_got_plugged_in), "hp_toast", true, NOTHING);
        checkPref(tr(R.string.plug_sound_same_as_the_charger), "hp_sound", true, NOTHING);
        checkPref(tr(R.string.blip_the_led), "hp_led", true, NOTHING);
        checkPref(tr(R.string.key_tones_off_while_headphones_are_in), "hp_mute_keys", true, NOTHING);
        checkPref(tr(R.string.resume_music_when_plugged_in), "hp_resume", false, NOTHING);
        checkPref(tr(R.string.bit_perfect_volume_for_usb_dacs), "dac_hwvol", true, () -> with(OuterService::dacApply));   // K6g
        small(tr(R.string.the_dacs_own_volume_does_the_work));
        small(tr(R.string.quick_settings_tile_media_output_sends_music));

        header(tr(R.string.stealth));
        checkPref(tr(R.string.stealth_outer_screen_and_side_led_off), "stealth", false,
                () -> with(OuterService::applyStealth));
        checkPref(tr(R.string.still_show_incoming_calls_in_stealth), "stealth_calls", false,
                () -> with(OuterService::applyStealth));
        checkPref(tr(R.string.still_show_incoming_notifications_in_stealth), "stealth_notifs", false,   // K5c
                () -> with(OuterService::applyStealth));
        small(tr(R.string.also_a_quick_settings_tile_open_the));

        header(tr(R.string.brightness));
        Runnable bright = () -> with(OuterService::forceBrightness);
        small(OuterDisplay.brightnessAvailable() ? tr(R.string.t_86_is_stock_higher_than_that_is)
                : tr(R.string.this_kernel_has_no_brightness_node_yet));
        seek(tr(R.string.panel_brightness), 1, 127, mP.getInt("panel_bright", 86), v -> {
            mP.edit().putInt("panel_bright", v).apply();
            bright.run();
            if (v > 86) warn("bright", tr(R.string.brighter_than_stock), BRIGHT_MSG);
        });
        checkPref(tr(R.string.dim_at_night), "night_dim", false, bright);
        seek(tr(R.string.night_brightness), 1, 127, mP.getInt("night_bright", 20), v -> {
            mP.edit().putInt("night_bright", v).apply();
            bright.run();
            if (v > 86) warn("bright", tr(R.string.brighter_than_stock), BRIGHT_MSG);
        });
        numPref(tr(R.string.night_from_hour), "night_from", 0, 23, 22, bright);
        numPref(tr(R.string.night_until_hour), "night_to", 0, 23, 7, bright);

        header(tr(R.string.my_screens));
        small(tr(R.string.your_outer_screen_is_this_list_tick));
        mRotBox = new LinearLayout(this);
        mRotBox.setOrientation(LinearLayout.VERTICAL);
        mRoot.addView(mRotBox);
        buildRotation(-1, null);
        button(tr(R.string.add_a_screen), v -> addScreen());
        numPref(tr(R.string.auto_advance_every_n_s_0_only), "auto_sec", 0, 120, 0,
                () -> with(OuterService::scheduleAuto));

        header(tr(R.string.launcher));   // K8l: the launcher
        spinnerPref(tr(R.string.style), "ln_style", Lib.labels(Launcher.STYLES), 0,
                () -> with(s -> { if (s.mNav != null && s.mNav.active()) s.mNav.open(); }));
        Lib.loadFonts();
        String[] lnFonts = new String[Lib.fontNames.size() + 1];
        lnFonts[0] = tr(R.string.the_styles_own);
        for (int i = 0; i < Lib.fontNames.size(); i++) lnFonts[i + 1] = Lib.fontNames.get(i);
        String lnCur = mP.getString("ln_font", "");
        spinner(tr(R.string.font), lnFonts, lnCur.isEmpty() ? 0 : Math.max(0, Lib.index(lnCur) + 1), i -> {
            mP.edit().putString("ln_font", i == 0 ? "" : Lib.fontNames.get(i - 1)).apply();
            with(s -> { if (s.mNav != null && s.mNav.active()) s.mNav.open(); });
        });
        button(tr(R.string.ln_first), v -> firstMenu());   // K10v
        spinnerPref(tr(R.string.ln_hold), "ln_hold", new String[]{tr(R.string.ln_elastic), tr(R.string.ln_smooth), tr(R.string.ln_blocks), tr(R.string.ln_plain)}, 0, NOTHING);
        checkPref(tr(R.string.ln_back), "ln_back", false, NOTHING);
        numPref(tr(R.string.back_to_the_normal_screen_after_n), "ln_timeout", 3, 30, 8, NOTHING);
        checkPref(tr(R.string.click_sounds_only_with_the_ringer_on), "ln_sounds", true, NOTHING);   // K8r: launcher clicks
        button(tr(R.string.open_the_launcher_now), v -> with(s -> s.nav().open()));
        small(tr(R.string.side_key_tap_next_hold_open_hold));
        header(tr(R.string.games));   // K8r: game sounds
        checkPref(tr(R.string.game_sounds_only_with_the_ringer_on), "game_sounds", true, NOTHING);
        header(tr(R.string.experimental));   // K10o: everything that uses the motion sensor, off by default
        small(tr(R.string.experimental_motion_note));
        checkPref(tr(R.string.ln_tilt), "ln_tilt", false, NOTHING);   // K10v
        checkPref(tr(R.string.raise_to_peek_picking_the_phone_up), "peek", false, () -> with(OuterService::pmRefresh));
        spinnerPref(tr(R.string.shake), "shake", PonyMotion.SHAKE, 0, () -> with(OuterService::pmRefresh));
        spinnerPref(tr(R.string.double_tap_the_lid_to_wake), "tapwake", PonyMotion.TAPWAKE, 0, () -> with(OuterService::pmRefresh));
        numPref("  " + tr(R.string.for_a_while_minutes_after_the_outer), "tapwake_min", 1, 120, 2, () -> with(OuterService::pmRefresh));
        checkPref("  " + tr(R.string.always_while_charging), "tapwake_chg", true, () -> with(OuterService::pmRefresh));
        spinnerPref(tr(R.string.tap_strength), "tap_sens", PonyMotion.TAPSENS, 1, () -> with(OuterService::pmRefresh));
        checkPref(tr(R.string.face_down_silences_a_ringing_call), "gest_flip", false, NOTHING);   // K9c
        checkPref(tr(R.string.picking_the_phone_up_makes_the_ring), "gest_pickup", false, NOTHING);
        small(tr(R.string.torch_give_a_key_torch_gesture_chop));
        header(tr(R.string.recorder));   // K8q: recorder and find my phone
        checkPref(tr(R.string.privacy_mode_recording_once_then_the_panel), "rec_privacy", false, NOTHING);
        checkPref(tr(R.string.save_to_the_microsd_card_when_one), "rec_sd", true, NOTHING);   // K8r: microSD first
        small(tr(R.string.recordings_go_to_recordings_music_recordings_whe));
        header(tr(R.string.find_my_phone));
        editPref(tr(R.string.your_name), "fmp_name", "");
        editPref(tr(R.string.a_number_to_call), "fmp_number", "");
        editPref(tr(R.string.secret_word_for_ring_by_text_4), "fmp_word", "");
        button(tr(R.string.save), v -> { saveEdits(); with(OuterService::fmpRefresh); });
        small(tr(R.string.arm_ring_by_text_on_the_find));
        header(tr(R.string.side_key));
        spinnerPref(tr(R.string.tap), "tap_action",
                new String[] {tr(R.string.change_speed), tr(R.string.nothing), tr(R.string.next_screen), tr(R.string.previous_screen)}, 0, NOTHING);
        spinnerPref(tr(R.string.hold), "hold_action",
                new String[] {tr(R.string.next_screen), tr(R.string.toggle_flip), tr(R.string.led_on_off), tr(R.string.blank_panel_on_off), tr(R.string.open_the_launcher)}, 4, NOTHING);   // K8l
        spinnerPref(tr(R.string.double_tap), "dtap_action",
                new String[] {tr(R.string.previous_screen), tr(R.string.next_screen), tr(R.string.toggle_flip), tr(R.string.led_on_off), tr(R.string.blank_panel_on_off)}, 1, NOTHING);   // K8q: next screen
        small(tr(R.string.change_speed_cycles_x2_x4_x8_x0));
        spinnerPref(tr(R.string.with_the_lid_open_a_tap), "sk_open_tap", new String[] {tr(R.string.does_nothing), tr(R.string.same_as_with_the_lid_closed),   // K5c
                tr(R.string.outer_screen_on_off), tr(R.string.stealth_on_off), tr(R.string.led_on_off), tr(R.string.flashlight_on_off)}, 0, NOTHING);
        small(tr(R.string.with_the_lid_open_double_tap_and));
        Runnable skT = () -> with(OuterService::applySideKeyTiming);
        numPref(tr(R.string.double_tap_window_ms), "sk_double_ms", 200, 600, 350, skT);
        numPref(tr(R.string.hold_after_ms), "sk_hold_ms", 400, 1500, 600, skT);

        header(tr(R.string.calls));
        checkPref(tr(R.string.show_incoming_and_ongoing_calls), "call_card", true, NOTHING);
        checkPref(tr(R.string.opening_the_lid_answers_after_you_saw), "lid_answer", true, NOTHING);
        checkPref(tr(R.string.closing_the_lid_ends_the_call_not), "lid_end_call", true, NOTHING);   // K5d3
        checkPref(tr(R.string.side_key_tap_silences_the_ringer), "sk_tap_silence", true, NOTHING);   // K5c: swapped
        checkPref(tr(R.string.side_key_hold_declines), "sk_hold_decline", true, NOTHING);
        numPref(tr(R.string.ignore_the_side_key_for_the_first), "call_deadzone", 0, 5000, 1500, NOTHING);
        small(tr(R.string.the_pause_keeps_a_tap_you_were));
        spinnerPref(tr(R.string.when_a_call_ends), "ce_mode",   // K5e
                new String[] {tr(R.string.call_ended_time_missed_declined_who), tr(R.string.my_text_image_or_gif), tr(R.string.nothing)}, 0, NOTHING);
        numPref(tr(R.string.seconds_to_show_it), "ce_sec", 1, 30, 3, NOTHING);
        editPref(tr(R.string.call_ended_your_text_or_a_file), "ce_custom", "Bye!");
        button(tr(R.string.test_call_ended), v -> { saveEdits(); with(OuterService::testCallEnded); });

        header(tr(R.string.ringing_led));   // K5h
        checkPref(tr(R.string.blink_the_led_while_a_call_rings), "call_led", true, NOTHING);
        spinner(tr(R.string.colour_for_everyone_else), PONY_COLOUR_NAMES, ponyColourIndex(mP.getInt("call_led_c", 0xFFFFFF)),
                p -> mP.edit().putInt("call_led_c", PONY_COLOURS[p]).apply());
        mCledBox = new LinearLayout(this);
        mCledBox.setOrientation(LinearLayout.VERTICAL);
        mRoot.addView(mCledBox);
        buildCled();
        button(tr(R.string.add_a_contact_colour), v -> {
            try { startActivityForResult(new android.content.Intent(android.content.Intent.ACTION_PICK,
                    android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_URI), 4343); }
            catch (android.content.ActivityNotFoundException x) { }
        });

        header(tr(R.string.main_call_screen));   // K5h: these are Dialer options
        sysCheck(tr(R.string.open_the_full_call_screen_not_a), "pony_call_fullscreen", 1);
        sysCheck(tr(R.string.say_the_callers_name_while_it_rings), "pony_call_speak", 0);
        sysCheck(tr(R.string.always_show_the_in_call_key_hints), "pony_call_hint_always", 0);
        spinner(tr(R.string.background), new String[] {tr(R.string.black_over_the_wallpaper), tr(R.string.accent_colour)},
                android.provider.Settings.System.getInt(getContentResolver(), "pony_call_bg", 0),
                p -> android.provider.Settings.System.putInt(getContentResolver(), "pony_call_bg", p));
        small(tr(R.string.saying_names_needs_a_text_to_speech));

        header(tr(R.string.bouncing_ball));
        spinnerPref(tr(R.string.shape), "ball_shape", Scenes.SHAPES, 0, ifScene(3));
        seekPref(tr(R.string.size_radius_px_max, Scenes.Ball.MAX_R), "ball_size", 1, Scenes.Ball.MAX_R, 3, ifScene(3));
        checkPref(tr(R.string.border_around_the_panel), "ball_box", true, ifScene(3));
        editPref(tr(R.string.image_file_for_image_file), "ball_img", "/sdcard/Pictures/Blinker/ball.png");
        button(tr(R.string.apply_ball), v -> { saveEdits(); ifScene(3).run(); });

        header(tr(R.string.starfield));
        spinnerPref(tr(R.string.star_shape), "star_shape", Scenes.SHAPES, 0, ifScene(4));
        seekPref(tr(R.string.biggest_star_px_max, Scenes.Stars.MAX_SIZE), "star_size", 1, Scenes.Stars.MAX_SIZE, 2, ifScene(4));
        seekPref(tr(R.string.how_many), "star_count", 5, 200, 60, ifScene(4));
        seekPref(tr(R.string.speed), "star_speed", 10, 200, 60, ifScene(4));
        editPref(tr(R.string.image_file_for_image_file), "star_img", "/sdcard/Pictures/Blinker/star.png");
        button(tr(R.string.apply_stars), v -> { saveEdits(); ifScene(4).run(); });
        small(tr(R.string.images_are_shrunk_to_fit_white_backgrounds));

        header(tr(R.string.resting_screen));
        final Spinner[] idleSp = new Spinner[1];   // PonyDroidOS K5b: panel off by default, warn otherwise
        idleSp[0] = spinnerPref(tr(R.string.when_idle_show), "idle_mode",
                new String[] {tr(R.string.nothing_stay_animated), tr(R.string.clock), tr(R.string.my_text), tr(R.string.panel_off)}, 3, () -> {
                    with(OuterService::touch);
                    idleWarn(idleSp[0]);
                });
        numPref(tr(R.string.idle_after_s_0_straight_away), "idle_after", 0, 600, 10, () -> with(OuterService::touch));
        spinnerPref(tr(R.string.only_when), "idle_when", new String[] {tr(R.string.lid_closed), tr(R.string.lid_open), tr(R.string.always)}, 2,   // K8q
                () -> with(OuterService::touch));
        small(tr(R.string.side_key_notifications_and_music_wake_it));

        header(tr(R.string.now_playing));
        seekPref(tr(R.string.lines), "np_lines", 1, 3, 2, ifScene(Lib.NOW_PLAYING));
        editPref(tr(R.string.line_1), "np_tpl0", "{albumartist} · {album}");
        editPref(tr(R.string.line_2), "np_tpl1", "{title}");
        editPref(tr(R.string.line_3), "np_tpl2", "{artist}");
        small("Tags: {title} {artist} {album} {albumartist} {app}");
        checkPref(tr(R.string.jump_to_now_playing_when_music_starts), "np_jump", true, NOTHING);
        spinnerPref(tr(R.string.hide_paused_music_after), "np_hide_min", new String[]{tr(R.string.never), tr(R.string.right_away), tr(R.string.t_1_minute), tr(R.string.t_5_minutes),
                tr(R.string.t_15_minutes), tr(R.string.t_30_minutes)}, mP.getBoolean("np_hide", false) ? 1 : 3, () -> with(OuterService::npHideRefresh));   // K8d
        styleUi("np_", tr(R.string.now_playing_lines), ifScene(Lib.NOW_PLAYING));
        button(tr(R.string.apply_now_playing), v -> {
            saveEdits();
            with(s -> {
                if (!s.engine.running()) s.startOuter();
                s.gotoScene(Lib.NOW_PLAYING);
                s.log("now playing: " + (NowPlaying.title.isEmpty() ? tr(R.string.no_track_seen_yet) : NowPlaying.title)
                        + (NowPlaying.playing ? " " + tr(R.string.playing) : " " + tr(R.string.paused_stopped)));
            });
            mScene.setSelection(Lib.NOW_PLAYING);
        });

        header(tr(R.string.lyrics));
        checkPref(tr(R.string.jump_to_lyrics_instead_when_the_track), "lyr_jump", true, NOTHING);
        checkPref(tr(R.string.show_the_next_line_underneath), "lyr_next", true, ifScene(Lib.LYRICS));
        seekPref(tr(R.string.current_line_size), "lyr_size1", 6, 30, 16, ifScene(Lib.LYRICS));
        seekPref(tr(R.string.next_line_size), "lyr_size2", 6, 30, 12, ifScene(Lib.LYRICS));
        seekPref(tr(R.string.size_without_the_next_line), "lyr_size_one", 6, 36, 22, ifScene(Lib.LYRICS));
        checkPref(tr(R.string.skip_lyrics_in_rotation_when_the_track), "lyr_hide", true, NOTHING);
        numPref(tr(R.string.timing_offset_ms_earlier_lines), "lyr_offset", -3000, 3000, 0, ifScene(Lib.LYRICS));
        styleUi("lyr_", tr(R.string.lyric_lines), ifScene(Lib.LYRICS));
        small(tr(R.string.synced_lrc_lyrics_follow_the_song_plain));
        button(tr(R.string.play_test_track_40_s_fake_lyrics), v -> with(OuterService::testTrack));
        button(tr(R.string.show_lyrics_now), v -> with(s -> {
            if (!s.engine.running()) s.startOuter();
            s.gotoScene(Lib.LYRICS);
            s.log("lyrics: " + (NowPlaying.lyricsLrc.isEmpty() ? (NowPlaying.lyricsPlain.isEmpty() ? "none" : "plain")
                    : "synced") + ", offset " + NowPlaying.lyricsOffset + " ms");
        }));

        header(tr(R.string.notifications_mode));
        small(tr(R.string.a_mode_in_the_rotation_that_walks));
        editPref(tr(R.string.when_there_are_none), "nl_empty", "No notifications");
        spinnerPref(tr(R.string.end_card), "nl_end", new String[] {tr(R.string.t_none), tr(R.string.text), tr(R.string.image_or_gif)}, 1, NOTHING);
        editPref(tr(R.string.end_card_text_n_new_line), "nl_end_text", "That's all!");
        editPref(tr(R.string.end_card_image_or_gif_full_path), "nl_end_img", "/sdcard/Pictures/Blinker/end.gif");
        numPref(tr(R.string.end_card_seconds), "nl_end_sec", 1, 30, 3, NOTHING);
        spinnerPref(tr(R.string.after_the_last_one), "nl_after", new String[] {tr(R.string.start_over), tr(R.string.next_mode_in_rotation)}, 1, NOTHING);   // K8q
        checkPref(tr(R.string.skip_in_rotation_when_there_are_none), "nl_hide", false, NOTHING);
        button(tr(R.string.apply_and_show), v -> {
            saveEdits();
            with(s -> { if (!s.engine.running()) s.startOuter(); s.gotoScene(Lib.NOTIFS); });
        });

        header(tr(R.string.blinker));
        List<String> gNames = new ArrayList<>(), gPaths = new ArrayList<>();
        Lib.gifFolders(gNames, gPaths);
        spinner(tr(R.string.gif_folder), gNames.toArray(new String[0]), Math.max(0, gPaths.indexOf(mP.getString("gif_folder", "*"))),
                p -> { mP.edit().putString("gif_folder", gPaths.get(p)).apply(); ifScene(Lib.BLINKER).run(); });
        seekPref(tr(R.string.gifs_side_by_side), "gif_tiles", 1, 3, 1, ifScene(Lib.BLINKER));
        numPref(tr(R.string.seconds_per_gif_0_until_tap), "gif_hold", 0, 30, 4, ifScene(Lib.BLINKER));
        checkPref(tr(R.string.random_order), "gif_random", true, ifScene(Lib.BLINKER));
        small(tr(R.string.in_blinker_tap_next_double_tap_random));

        header(tr(R.string.notifications));
        editPref(tr(R.string.test_app_name), "n_app", "Messages");
        editPref(tr(R.string.test_title), "n_title", "Rarity");
        editPref(tr(R.string.test_body), "n_body",
                "Darling, the outer screen scrolls text now. Tap the side key to speed it up, double tap to skip!");
        spinnerPref(tr(R.string.intro_animation), "intro", names(Scenes.Intro.values()), 0, NOTHING);
        spinnerPref(tr(R.string.layout), "layout",
                new String[] {tr(R.string.two_lines_title_body), tr(R.string.one_big_scrolling_line), tr(R.string.small_card_3_rows)}, 0, NOTHING);
        checkPref(tr(R.string.show_app_name), "show_app", true, NOTHING);
        styleUi("n_", tr(R.string.notifications_and_the_notifications_mode), ifScene(Lib.NOTIFS));
        row(button(tr(R.string.test_1), v -> { saveEdits(); with(s -> s.testNotification(1)); }),
                button(tr(R.string.queue_3), v -> { saveEdits(); with(s -> s.testNotification(3)); }));
        checkPref(tr(R.string.show_real_notifications_needs_listener_grant), "real_notifs", true, NOTHING);
        checkPref(tr(R.string.led_effect_on_notification_5_s), "led_on_notif", true, NOTHING);
        button(tr(R.string.clear_queue), v -> with(s -> s.engine.clearQueue()));

        header(tr(R.string.side_led));
        spinnerPref(tr(R.string.mode), "led_mode", names(Led.Mode.values()), 0, mLedR);
        mLedSlot = spinner(tr(R.string.editing_colour), new String[] {tr(R.string.colour_1), tr(R.string.colour_2), tr(R.string.colour_3)}, 0, p -> loadSlot());
        mSwatch = new View(this);
        mRoot.addView(mSwatch, new LinearLayout.LayoutParams(-1, dp(18)));
        int c1 = mP.getInt("c1", 0xB3263A);
        mR = seek(tr(R.string.red), 0, 255, (c1 >> 16) & 0xff, p -> storeSlot());
        mG = seek(tr(R.string.green), 0, 255, (c1 >> 8) & 0xff, p -> storeSlot());
        mB = seek(tr(R.string.blue), 0, 255, c1 & 0xff, p -> storeSlot());
        seekPref(tr(R.string.brightness), "bright", 0, 255, 255, mLedR);
        numPref(tr(R.string.cycle_period_ms_fade_breathe_rainbow_phase), "period", 100, 6000, 1500, mLedR);
        numPref(tr(R.string.blink_on_ms), "on", 20, 3000, 300, mLedR);
        numPref(tr(R.string.blink_off_ms), "off", 20, 3000, 700, mLedR);
        checkPref(tr(R.string.turn_the_led_off_with_the_outer), "led_follow_panel", true, NOTHING);   // K5c
        numPref(tr(R.string.turn_the_led_off_after_minutes_0), "led_auto_min", 0, 1440, 0,
                () -> with(OuterService::scheduleLedOff));
        small(tr(R.string.blink_strobe_fade_breathe_rainbow_and_phase));
        row(button(tr(R.string.led_start), v -> with(OuterService::ledStart)), button(tr(R.string.led_off), v -> with(OuterService::ledOff)));
        row(button(tr(R.string.red), v -> with(s -> s.quickLed(0xff0000))), button(tr(R.string.green), v -> with(s -> s.quickLed(0x00ff00))),
                button(tr(R.string.blue), v -> with(s -> s.quickLed(0x0000ff))), button(tr(R.string.white), v -> with(s -> s.quickLed(0xffffff))));
        updateSwatch();

        header(tr(R.string.log));
        mKeyLog = small("");
        mKeyLog.setTypeface(Typeface.MONOSPACE);

        header(tr(R.string.info));
        small(tr(R.string.fb2_led_node_side_key, new File("/dev/graphics/fb2").canWrite() ? "writable" : tr(R.string.not_writable), Led.available() ? (new File(Led.NODE).canWrite() ? "writable" : tr(R.string.not_writable)) : "missing", SideKey.findNode()));
        small(tr(R.string.panel_brightness_node, OuterDisplay.brightnessAvailable()
                ? (new File(OuterDisplay.BRIGHT).canWrite() ? "writable" : tr(R.string.not_writable)) : "missing"));
        small(tr(R.string.listener_grant_adb_shell_cmd_notification_allow));
        small(tr(R.string.fonts_ttf_otf_in_sdcard_fonts_or));
    }

    // ------------------------------------------------------------------ rotation

    /** Shows the order of the screens and keeps the highlight in its place. */
    private void buildRotation(int focusId, String focusWhich) {
        mRotBox.removeAllViews();
        List<Integer> order = Lib.screens(mP);
        List<Integer> on = Lib.ints(mP.getString("rot_on", Lib.DEFAULT_ROT));
        if (order.isEmpty()) {
            TextView t = new TextView(this);
            t.setText(tr(R.string.no_screens_the_outer_screen_shows_the));
            mRotBox.addView(t);
        }
        View toFocus = null;
        for (int pos = 0; pos < order.size(); pos++) {
            final int id = order.get(pos), at = pos;
            LinearLayout r = new LinearLayout(this);
            CheckBox c = new CheckBox(this);
            c.setText((pos + 1) + ". " + Lib.label(Lib.SCENES[id]));
            c.setChecked(on.contains(id));
            c.setOnCheckedChangeListener((x, checked) -> {
                List<Integer> cur = Lib.ints(mP.getString("rot_on", Lib.DEFAULT_ROT));
                cur.remove(Integer.valueOf(id));
                if (checked) cur.add(id);
                mP.edit().putString("rot_on", Lib.csv(cur)).apply();
            });
            Button up = new Button(this), down = new Button(this), del = new Button(this);
            up.setText("\u25B2");
            down.setText("\u25BC");
            del.setText("\u00D7");
            up.setOnClickListener(v -> move(order, at, -1, id, "up"));
            down.setOnClickListener(v -> move(order, at, 1, id, "down"));
            del.setOnClickListener(v -> removeScreen(order, at, id));
            r.addView(c, new LinearLayout.LayoutParams(0, -2, 1));
            for (Button bt : new Button[] {up, down, del}) {
                bt.setMinWidth(0);
                bt.setMinimumWidth(dp(40));
                r.addView(bt, new LinearLayout.LayoutParams(dp(44), -2));
            }
            mRotBox.addView(r);
            if (id == focusId) toFocus = "up".equals(focusWhich) ? up : "down".equals(focusWhich) ? down : del;
        }
        Dress.up(mRotBox);
        if (toFocus != null) toFocus.requestFocus();
    }

    /** Takes a screen out of the order. */
    private void removeScreen(List<Integer> order, int at, int id) {
        order.remove(at);
        List<Integer> on = Lib.ints(mP.getString("rot_on", Lib.DEFAULT_ROT));
        on.remove(Integer.valueOf(id));
        mP.edit().putString("rot_order", Lib.csv(order)).putString("rot_on", Lib.csv(on)).apply();
        int next = order.isEmpty() ? -1 : order.get(Math.min(at, order.size() - 1));
        buildRotation(next, "del");
        with(s -> { if (s.scene() == id) s.nextInRotation(); });
    }

    /** Asks which screen to add. */
    private void addScreen() {
        List<Integer> order = Lib.screens(mP);
        List<Integer> ids = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        for (int i = 0; i < Lib.SCENES.length; i++) if (!order.contains(i)) { ids.add(i); labels.add(Lib.label(Lib.SCENES[i])); }
        if (ids.isEmpty()) {
            new android.app.AlertDialog.Builder(this).setMessage(tr(R.string.every_screen_is_already_in_your_list))
                    .setPositiveButton("OK", null).show();
            return;
        }
        new android.app.AlertDialog.Builder(this)
                .setTitle(tr(R.string.add_a_screen))
                .setItems(labels.toArray(new String[0]), (d, w) -> {
                    int id = ids.get(w);
                    order.add(id);
                    List<Integer> on = Lib.ints(mP.getString("rot_on", Lib.DEFAULT_ROT));
                    if (!on.contains(id)) on.add(id);
                    mP.edit().putString("rot_order", Lib.csv(order)).putString("rot_on", Lib.csv(on)).apply();
                    buildRotation(id, "del");
                })
                .show();
    }

    /** Moves a screen up or down. */
    private void move(List<Integer> order, int at, int dir, int id, String which) {
        int to = at + dir;
        if (to < 0 || to >= order.size()) return;
        order.remove(at);
        order.add(to, id);
        mP.edit().putString("rot_order", Lib.csv(order)).apply();
        buildRotation(id, which);
    }

    // ------------------------------------------------------------------ LED colour slots

    /** The setting of the chosen LED colour. */
    private String slotKey() { return "c" + (mLedSlot.getSelectedItemPosition() + 1); }

    /** What that colour is at first. */
    private int slotDefault() {
        return new int[] {0xB3263A, 0x2040FF, 0x20FF60}[mLedSlot.getSelectedItemPosition()];
    }

    /** Puts the colour on the sliders. */
    private void loadSlot() {
        int c = mP.getInt(slotKey(), slotDefault());
        mLoadingSlot = true;
        mR.setProgress((c >> 16) & 0xff);
        mG.setProgress((c >> 8) & 0xff);
        mB.setProgress(c & 0xff);
        mLoadingSlot = false;
        updateSwatch();
    }

    /** Stores the colour on the sliders. */
    private void storeSlot() {
        if (mLoadingSlot || mLedSlot == null) return;
        mP.edit().putInt(slotKey(), (mR.getProgress() << 16) | (mG.getProgress() << 8) | mB.getProgress()).apply();
        updateSwatch();
        mLedR.run();
    }

    /** Shows the colour. */
    private void updateSwatch() {
        if (mSwatch != null && mLedSlot != null) mSwatch.setBackgroundColor(0xff000000 | mP.getInt(slotKey(), slotDefault()));
    }

    // ------------------------------------------------------------------ status

    private final Runnable mTick = new Runnable() {
        @Override public void run() {
            OuterService s = OuterService.instance;
            if (s == null) {
                mStatus.setText(tr(R.string.service_starting));
            } else {
                if (s.onLog == null) s.onLog = () -> mH.post(LabActivity.this::showLog);
                Bitmap copy;
                synchronized (s.engine.frame) { copy = s.engine.frame.copy(Bitmap.Config.ARGB_8888, false); }
                BitmapDrawable bd = new BitmapDrawable(getResources(), copy);
                bd.setFilterBitmap(false);
                mPreview.setImageDrawable(bd);
                OuterDisplay d = s.engine.display;
                mStatus.setText(String.format(Locale.ROOT, "%s · %.1f fps · %s · queued %d%s%s",
                        s.engine.running() ? "running" : "stopped", d.fps, s.engine.current().name(), s.engine.queued(),
                        OuterNotifListener.connected ? " " + tr(R.string.listener_ok) : " " + tr(R.string.listener_off),
                        d.lastError.isEmpty() ? "" : " · " + d.lastError));
                if (mScene.getSelectedItemPosition() != s.scene()) mScene.setSelection(s.scene());
                showLog();
            }
            mH.postDelayed(this, 150);
        }
    };

    /** Shows the last lines of the log. */
    private void showLog() {
        OuterService s = OuterService.instance;
        if (s == null || mKeyLog == null) return;
        synchronized (s.log) { mKeyLog.setText(TextUtils.join("\n", s.log)); }
    }
}
