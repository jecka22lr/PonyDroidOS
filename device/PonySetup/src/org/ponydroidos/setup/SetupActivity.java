package org.ponydroidos.setup;

import static org.ponydroidos.t.Tr.*;


import android.app.ActionBar;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Fragment;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.preference.Preference;
import android.preference.PreferenceCategory;
import android.preference.PreferenceFragment;
import android.preference.PreferenceScreen;
import android.provider.Settings;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.RadioButton;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/**
 * PonyDroidOS Kisekae: every look on the phone, in Android 11's own Settings style. Home and pages are framework
 * preference lists; pickers are native single-choice lists with a preview per option. First run walks through mode,
 * accent, font and status bar icons. Fragments keep their place when an accent or dark mode change recreates us.
 */
public class SetupActivity extends Activity {
    static final String TAG = "Kisekae";
    static final String DONE = "pony_setup_done";   // Settings.Global
    static final String[] FIRST_RUN = {tr(R.string.mode), tr(R.string.accent_colour), tr(R.string.system_font), tr(R.string.icon_pack)};

    Looks looks;
    String bootFont;
    final Handler h = new Handler(Looper.getMainLooper());

    /** Shows the first page, or the welcome after installing. */
    @Override
    protected void onCreate(Bundle b) {
        try {
            looks = new Looks(this);
            bootFont = Sys.prop(Looks.P_FONT, "roboto");
        } catch (Throwable e) { Log.e(TAG, "model", e); }
        super.onCreate(b);
        fitBelowStatusBar();
        if (looks == null) { finishSetup(); return; }
        if (b == null) {
            Fragment f = firstRun() ? PickerFragment.of(-1, FIRST_RUN[0], 0) : getIntent().getBooleanExtra("themes", false)   // K11c: from the first setup
                    ? PageFragment.of(0) : new HomeFragment();
            getFragmentManager().beginTransaction().replace(android.R.id.content, f).commit();
        }
        getFragmentManager().addOnBackStackChangedListener(this::upButton);
        upButton();
    }

    /** Always laid out below a visible status bar (K8e), re-checked whenever the bar may have changed (K8h). */
    void fitBelowStatusBar() {
        try {
            android.view.Window w = getWindow();
            w.clearFlags(android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN
                    | android.view.WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS
                    | android.view.WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS);
            w.addFlags(android.view.WindowManager.LayoutParams.FLAG_FORCE_NOT_FULLSCREEN);
            w.setDecorFitsSystemWindows(true);
            w.getDecorView().setSystemUiVisibility(0);
            w.getDecorView().requestApplyInsets();
        } catch (Throwable ignored) { }
    }

    /** Back on the screen. */
    @Override
    protected void onResume() {
        super.onResume();
        fitBelowStatusBar();
        looks.askPending();   // K9z: a wallpaper question the old screen could not finish
    }

    /** The height of the status bar is only known once the window is there. */
    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) fitBelowStatusBar();
    }

    /** Whether this is the first start of the phone. */
    boolean firstRun() { return Settings.Global.getInt(getContentResolver(), DONE, 0) == 0; }

    /** Shows the arrow in the title bar when there is a page to go back to. */
    void upButton() {
        ActionBar ab = getActionBar();
        if (ab != null) ab.setDisplayHomeAsUpEnabled(getFragmentManager().getBackStackEntryCount() > 0);
    }

    /** Opens another page. */
    void push(Fragment f) {
        getFragmentManager().beginTransaction().replace(android.R.id.content, f).addToBackStack(null).commit();
    }

    /** The arrow in the title bar. */
    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) { onBackPressed(); return true; }
        return super.onOptionsItemSelected(item);
    }

    /** There is nothing to go back to during the first start. */
    @Override
    public boolean onKeyDown(int code, KeyEvent e) {
        if (code == KeyEvent.KEYCODE_BACK && firstRun() && getFragmentManager().getBackStackEntryCount() == 0) return true;
        return super.onKeyDown(code, e);
    }

    /** After a status bar icon change: restart SystemUI once things settle, so the new icons load. */
    final Runnable sysuiRestart = () -> {
        Sys.restartSystemUI(this);
        h.postDelayed(this::fitBelowStatusBar, 1500);   // the bar comes back a moment later
        h.postDelayed(this::fitBelowStatusBar, 4000);
    };
    /** Restarts the status bar a little later, as it has to happen after the overlays were switched. */
    void restartStatusBarSoon() {
        h.removeCallbacks(sysuiRestart);
        h.postDelayed(sysuiRestart, 2000);   // let the overlay switch reach every app first
        Toast.makeText(this, tr(R.string.restarting_the_status_bar_to_load_the), Toast.LENGTH_SHORT).show();
    }

    // ---------------------------------------------------------------- K10i: Kyocera files
    void pickStock() {
        try {
            startActivityForResult(new android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT)
                    .addCategory(android.content.Intent.CATEGORY_OPENABLE).setType("*/*")
                    .putExtra(android.provider.DocumentsContract.EXTRA_INITIAL_URI,
                            android.net.Uri.parse("content://com.android.externalstorage.documents/document/primary%3ADownload")), 71);
        } catch (Throwable e) { Log.e(TAG, "pick", e); }
    }

    /** The Kyocera file that was picked: reads it away from the screen. */
    @Override
    protected void onActivityResult(int req, int res, android.content.Intent data) {
        super.onActivityResult(req, res, data);
        if (req != 71 || res != RESULT_OK || data == null || data.getData() == null) return;
        final android.net.Uri from = data.getData();
        final AlertDialog box = new AlertDialog.Builder(this).setTitle(tr(R.string.stock_working)).setMessage(tr(R.string.stock_files, 0)).setCancelable(false).create();
        box.show();
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        final int before = getRequestedOrientation();
        setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LOCKED);
        final Context app = getApplicationContext();
        new Thread(() -> {
            final long[] last = {0};
            final Stock s = new Stock(app, n -> {
                long now = android.os.SystemClock.uptimeMillis();
                if (now - last[0] < 200) return;
                last[0] = now;
                h.post(() -> { if (box.isShowing()) box.setMessage(tr(R.string.stock_files, n)); });
            });
            String why = null;
            try { s.run(from); }
            catch (Stock.Bad e) { why = tr(e.text); }
            catch (Throwable e) { Log.e(TAG, "import", e); why = tr(R.string.stock_couldnt_read); }
            final String bad = why;
            if (s.icons > 0) Sys.setProp("sys.pony.icons.import", "1");   // ponyicons.sh puts them where the framework looks
            h.post(() -> {
                getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                setRequestedOrientation(before);
                if (isDestroyed()) return;
                box.dismiss();
                StringBuilder t = new StringBuilder();
                if (bad != null) t.append(bad);
                else t.append(tr(R.string.stock_result, s.sounds, s.pictures, s.icons, s.stickers));
                if (s.failed > 0) t.append("\n").append(tr(R.string.stock_failed_some, s.failed));
                if (bad == null) t.append("\n\n").append(tr(R.string.stock_where));
                new AlertDialog.Builder(this).setTitle(tr(bad == null ? R.string.stock_done : R.string.stock_failed)).setMessage(t)
                        .setPositiveButton(android.R.string.ok, null).show();
            });
        }, "kisekae-stock").start();
    }

    /** Asks, then removes everything that came from the Kyocera file. */
    void removeStock() {
        if (!Stock.imported()) { Toast.makeText(this, tr(R.string.stock_none_yet), Toast.LENGTH_SHORT).show(); return; }
        final Context app = getApplicationContext();
        new AlertDialog.Builder(this).setMessage(tr(R.string.stock_remove_ask)).setNegativeButton(tr(R.string.cancel), null)
                .setPositiveButton(tr(R.string.remove), (d, w) -> new Thread(() -> {
                    Stock.remove(app);
                    Sys.setProp("sys.pony.icons.import", "1");
                    h.post(() -> Toast.makeText(app, tr(R.string.stock_removed), Toast.LENGTH_SHORT).show());
                }, "kisekae-stock").start()).show();
    }

    /** Whether a new font waits for a restart. */
    boolean fontPending() { return !Sys.prop(Looks.P_FONT, "roboto").equals(bootFont); }

    /** Ends the first start. */
    void finishSetup() {
        try { Settings.Global.putInt(getContentResolver(), DONE, 1); } catch (Throwable e) { Log.w(TAG, "done flag", e); }
        disableFirstRun(this);
        finish();
    }

    /** Switches off the welcome, so it doesn't come again. */
    static void disableFirstRun(Context c) {
        try {
            c.getPackageManager().setComponentEnabledSetting(new ComponentName(c, "org.ponydroidos.setup.FirstRun"),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP);
        } catch (Throwable e) { Log.w(TAG, "disable first run", e); }
    }

    /** Restarts the phone. */
    void reboot() {
        try { ((PowerManager) getSystemService(POWER_SERVICE)).reboot(null); }
        catch (Throwable e) { Log.e(TAG, "reboot", e); }
    }

    /** Asks whether to restart now. */
    void askRestart() {
        new AlertDialog.Builder(this)
                .setTitle(tr(R.string.restart_now))
                .setMessage(tr(R.string.the_new_system_font_takes_over_after))
                .setPositiveButton(tr(R.string.restart), (d, w) -> reboot())
                .setNegativeButton(tr(R.string.later), null)
                .show();
    }

    // ================================================================ home
    public static class HomeFragment extends PreferenceFragment {
        /** Shows the list of pages. */
        @Override
        public void onResume() {
            super.onResume();
            SetupActivity a = (SetupActivity) getActivity();
            a.setTitle(tr(R.string.kisekae));
            a.looks.refresh();
            PreferenceScreen s = getPreferenceManager().createPreferenceScreen(a);
            if (a.fontPending()) {
                Preference r = new Preference(a);
                r.setTitle(tr(R.string.restart_to_apply_the_font));
                String cur = Sys.prop(Looks.P_FONT, "roboto"), name = cur;
                for (String[] f : Looks.FONTS) if (f[0].equals(cur)) name = f[1];
                r.setSummary(tr(R.string.takes_over_after_a_restart, name));
                r.setOnPreferenceClickListener(p -> { a.askRestart(); return true; });
                s.addPreference(r);
            }
            for (int i = 0; i < a.looks.pages.size(); i++) {
                Looks.Page pg = a.looks.pages.get(i);
                Preference p = new Preference(a);
                p.setTitle(pg.title);
                p.setSummary(pg.desc);
                final int idx = i;
                p.setOnPreferenceClickListener(x -> { a.push(PageFragment.of(idx)); return true; });
                s.addPreference(p);
            }
            setPreferenceScreen(s);
        }
    }

    // ================================================================ page
    public static class PageFragment extends PreferenceFragment {
        /** A page by its number. */
        static PageFragment of(int page) {
            PageFragment f = new PageFragment();
            Bundle b = new Bundle(); b.putInt("page", page); f.setArguments(b);
            return f;
        }

        /** Shows the rows of a page. */
        @Override
        public void onResume() {
            super.onResume();
            SetupActivity a = (SetupActivity) getActivity();
            Looks.Page pg = a.looks.pages.get(getArguments().getInt("page"));
            a.setTitle(pg.title);
            a.looks.refresh();
            PreferenceScreen s = getPreferenceManager().createPreferenceScreen(a);
            PreferenceCategory cat = null;
            for (Looks.Choice ch : pg.items) {
                Preference p = new Preference(a);
                p.setTitle(ch.title);
                p.setSummary(ch.summary());
                p.setOnPreferenceClickListener(x -> {
                    if (ch.action != null) ch.action.run();
                    else a.push(PickerFragment.of(getArguments().getInt("page"), ch.title, -1));
                    return true;
                });
                s.addPreference(p);
            }
            setPreferenceScreen(s);
        }
    }

    // ================================================================ picker
    public static class PickerFragment extends Fragment {
        /** A list of choices; step is its place in the first start, if it is part of that. */
        static PickerFragment of(int page, String choice, int step) {
            PickerFragment f = new PickerFragment();
            Bundle b = new Bundle(); b.putInt("page", page); b.putString("choice", choice); b.putInt("step", step); f.setArguments(b);
            return f;
        }

        Looks.Choice ch;
        List<Looks.Opt> opts;
        int cur;
        BaseAdapter ad;
        ListView list;

        /** Builds the list of choices. */
        @Override
        public View onCreateView(LayoutInflater inf, ViewGroup parent, Bundle b) {
            SetupActivity a = (SetupActivity) getActivity();
            int step = getArguments().getInt("step");
            ch = a.looks.find(getArguments().getString("choice"));
            a.setTitle(ch == null ? tr(R.string.kisekae) : ch.title);
            if (a.getActionBar() != null) a.getActionBar().setSubtitle(step >= 0 ? tr(R.string.step_of, step + 1, FIRST_RUN.length + 1) : null);

            LinearLayout root = new LinearLayout(a);
            root.setOrientation(LinearLayout.VERTICAL);
            if (ch == null) return root;
            if (ch.note != null) {
                TextView n = new TextView(a);
                n.setText(ch.note);
                n.setTextAppearance(attr(a, android.R.attr.textAppearanceSmall));
                int pad = dimAttr(a, android.R.attr.listPreferredItemPaddingStart, 16);
                n.setPadding(pad, pad / 2, pad, pad / 2);
                root.addView(n);
            }
            list = new ListView(a);
            list.setItemsCanFocus(false);
            opts = ch.opts.get();
            cur = ch.cur.of(opts);
            ad = new Adapter(a);
            list.setAdapter(ad);
            list.setOnItemClickListener((av, v, pos, id) -> pick(pos));
            root.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
            if (cur >= 0) list.setSelectionFromTop(cur, cur == 0 ? 0 : Math.round(40 * a.getResources().getDisplayMetrics().density));   // K11h: a bit of the row above stays in sight

            if (step >= 0) {   // first run: Back / Next bar
                LinearLayout bar = new LinearLayout(a);
                bar.setGravity(Gravity.END);
                int pad = dimAttr(a, android.R.attr.listPreferredItemPaddingStart, 16);
                bar.setPadding(pad / 2, 0, pad / 2, pad / 2);
                if (step > 0) bar.addView(barButton(a, tr(R.string.back), () -> a.onBackPressed()));
                bar.addView(barButton(a, tr(R.string.next), () -> {
                    if (step + 1 < FIRST_RUN.length) a.push(PickerFragment.of(-1, FIRST_RUN[step + 1], step + 1));
                    else a.push(new DoneFragment());
                }));
                root.addView(bar);
            }
            return root;
        }

        boolean busy;

        /** Overlay switches and preview reloads are slow binder work, so they run off the UI thread. */
        void pick(int pos) {
            final SetupActivity a = (SetupActivity) getActivity();
            if (busy || a == null) return;
            busy = true;
            cur = pos;
            ad.notifyDataSetChanged();
            final Looks.Opt chosen = opts.get(pos);
            a.setProgressBarIndeterminateVisibility(true);
            new Thread(() -> {
                try { ch.apply.to(chosen); } catch (Throwable e) { Log.e(TAG, "apply " + ch.title, e); }
                a.looks.refresh();
                final List<Looks.Opt> fresh = ch.opts.get();
                a.runOnUiThread(() -> {
                    busy = false;
                    if (!isAdded()) return;
                    opts = fresh;
                    cur = ch.cur.of(opts);
                    if (cur < 0) cur = pos;
                    ad.notifyDataSetChanged();
                    if (ch.restartsStatusBar) a.restartStatusBarSoon();
                    if (ch.title.equals(tr(R.string.system_font)) && a.fontPending() && getArguments().getInt("step") < 0) a.askRestart();
                });
            }, "kisekae-apply").start();
        }

        /** Turns the choices into rows. */
        final class Adapter extends BaseAdapter {
            final Context cx;
            /** The rows are drawn with the look of this screen. */
            Adapter(Context c) { cx = c; }
            @Override public int getCount() { return opts.size(); }
            @Override public Object getItem(int i) { return opts.get(i); }
            @Override public long getItemId(int i) { return i; }

            /** Fills a row: the name and its preview. */
            @Override
            public View getView(int i, View old, ViewGroup parent) {
                Looks.Opt o = opts.get(i);
                int padS = dimAttr(cx, android.R.attr.listPreferredItemPaddingStart, 16);
                int padE = dimAttr(cx, android.R.attr.listPreferredItemPaddingEnd, 16);
                LinearLayout row = new LinearLayout(cx);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setMinimumHeight(dimAttr(cx, android.R.attr.listPreferredItemHeightSmall, 48));
                row.setPadding(padS, padS / 2, padE, padS / 2);

                LinearLayout col = new LinearLayout(cx);
                col.setOrientation(LinearLayout.VERTICAL);
                if (o.swatch != null) {
                    LinearLayout line = new LinearLayout(cx);
                    line.setGravity(Gravity.CENTER_VERTICAL);
                    View sw = new View(cx);
                    GradientDrawable g = new GradientDrawable();
                    g.setShape(GradientDrawable.OVAL);
                    g.setColor(o.swatch);
                    g.setStroke(px(cx, 1), 0x33888888);
                    sw.setBackground(g);
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(px(cx, 24), px(cx, 24));
                    lp.setMarginEnd(padS);
                    line.addView(sw, lp);
                    line.addView(title(cx, o));
                    col.addView(line);
                } else col.addView(title(cx, o));
                if (o.tf != null) {
                    TextView s = new TextView(cx);
                    s.setText(tr(R.string.aa_bb_0123_caf_a_o));
                    s.setTypeface(o.tf);
                    s.setTextAppearance(attr(cx, android.R.attr.textAppearanceMedium));
                    col.addView(s);
                }
                if (o.icons != null && !o.icons.isEmpty()) {
                    LinearLayout strip = new LinearLayout(cx);
                    strip.setGravity(Gravity.CENTER_VERTICAL);
                    strip.setPadding(0, px(cx, 6), 0, px(cx, 4));
                    ColorStateList tint = ink(cx, android.R.attr.textColorPrimary);
                    for (Drawable d : o.icons) {
                        ImageView iv = new ImageView(cx);
                        Drawable dd = d.getConstantState() != null ? d.getConstantState().newDrawable().mutate() : d;
                        if (o.tintIcons) dd.setTintList(tint);
                        iv.setImageDrawable(dd);
                        iv.setAdjustViewBounds(true);
                        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, px(cx, o.tintIcons ? 22 : 36));
                        lp.setMarginEnd(px(cx, o.tintIcons ? 14 : 6));   // six app icons fit next to the round button
                        strip.addView(iv, lp);
                    }
                    col.addView(strip);
                }
                if (o.view != null) { try { col.addView(o.view.make(cx)); } catch (Throwable ignored) { } }
                if (o.desc != null) {
                    TextView d = new TextView(cx);
                    d.setText(o.desc);
                    d.setTextAppearance(attr(cx, android.R.attr.textAppearanceListItemSecondary));
                    d.setTextColor(ink(cx, android.R.attr.textColorSecondary));
                    col.addView(d);
                }
                row.addView(col, new LinearLayout.LayoutParams(0, -2, 1));

                RadioButton rb = new RadioButton(cx);
                rb.setChecked(i == cur);
                rb.setFocusable(false);
                rb.setClickable(false);
                row.addView(rb);
                return row;
            }

            /** The name of a choice. */
            TextView title(Context cx, Looks.Opt o) {
                TextView t = new TextView(cx);
                t.setText(o.label);
                t.setTextAppearance(attr(cx, android.R.attr.textAppearanceListItem));
                return t;
            }
        }
    }

    // ================================================================ first run done
    public static class DoneFragment extends PreferenceFragment {
        /** Shows the last page of the first start. */
        @Override
        public void onResume() {
            super.onResume();
            SetupActivity a = (SetupActivity) getActivity();
            a.setTitle(tr(R.string.all_set));
            if (a.getActionBar() != null) a.getActionBar().setSubtitle(tr(R.string.step_of, FIRST_RUN.length + 1, FIRST_RUN.length + 1));
            PreferenceScreen s = getPreferenceManager().createPreferenceScreen(a);
            Preference info = new Preference(a);
            info.setSelectable(false);
            info.setSummary(a.fontPending() ? tr(R.string.the_new_font_takes_over_after_a)
                    : tr(R.string.kisekae_stays_in_your_apps_for_the));
            s.addPreference(info);
            if (a.fontPending()) {
                Preference r = new Preference(a);
                r.setTitle(tr(R.string.restart_now_2));
                r.setOnPreferenceClickListener(p -> { a.finishSetup(); a.reboot(); return true; });
                s.addPreference(r);
                Preference l = new Preference(a);
                l.setTitle(tr(R.string.later));
                l.setOnPreferenceClickListener(p -> { a.finishSetup(); return true; });
                s.addPreference(l);
            } else {
                Preference f = new Preference(a);
                f.setTitle(tr(R.string.finish));
                f.setOnPreferenceClickListener(p -> { a.finishSetup(); return true; });
                s.addPreference(f);
            }
            setPreferenceScreen(s);
        }
    }

    // ================================================================ helpers
    static Button barButton(Context c, String label, Runnable r) {
        Button b = new Button(c, null, android.R.attr.buttonBarButtonStyle);
        b.setText(label);
        b.setOnClickListener(v -> r.run());
        return b;
    }

    /** K11a: a text colour of the theme. A look may give it as a plain number (PonyLook does), which has no resource to ask for. */
    static ColorStateList ink(Context c, int a) {
        android.content.res.TypedArray t = c.obtainStyledAttributes(new int[]{a});
        ColorStateList l = t.getColorStateList(0);
        t.recycle();
        return l != null ? l : ColorStateList.valueOf(0xFF808080);
    }

    /** A look of the theme. */
    static int attr(Context c, int a) {
        TypedValue tv = new TypedValue();
        c.getTheme().resolveAttribute(a, tv, true);
        return tv.resourceId;
    }

    /** A size of the theme. */
    static int dimAttr(Context c, int a, int defDp) {
        TypedValue tv = new TypedValue();
        if (c.getTheme().resolveAttribute(a, tv, true)) return (int) tv.getDimension(c.getResources().getDisplayMetrics());
        return px(c, defDp);
    }

    /** Screen pixels for a size that is the same on every screen. */
    static int px(Context c, int dp) { return Math.round(dp * c.getResources().getDisplayMetrics().density); }
}
