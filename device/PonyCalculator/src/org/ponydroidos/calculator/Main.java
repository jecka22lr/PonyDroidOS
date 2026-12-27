/*
 * Copyright (C) 2026 PonyDroidOS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.ponydroidos.calculator;

import static org.ponydroidos.t.Tr.tr;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.TypedArray;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.ponydroidos.calculator.engine.UnifiedReal;
import org.ponydroidos.look.KeyPlate;
import org.ponydroidos.look.PonyLook;

import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** The calculator. The phone's keys do everything: digits, + − × ÷ on the d-pad, = in its centre, * and # for the rest. The
 *  buttons at the bottom only show which key does what (and can be touched by the pointer). */
public class Main extends Activity {
    private static final int KEYS = 0, FUN = 1, FUN2 = 2, MORE = 3;
    /** What each number key does on a page: label, tokens put in (separated by blanks). 1 to 9, then 0. */
    private static final String[][] FUN_KEYS = {{"sin", "sin("}, {"cos", "cos("}, {"tan", "tan("}, {"sin⁻¹", "sin⁻¹("}, {"cos⁻¹", "cos⁻¹("}, {"tan⁻¹", "tan⁻¹("},
            {"ln", "ln("}, {"log", "log("}, {"√", "√("}, {"xʸ", "^"}};
    private static final String[][] FUN2_KEYS = {{"x²", "²"}, {"x³", "³"}, {"x⁻¹", "⁻¹"}, {"³√", "³√("}, {"|x|", "abs("}, {"n!", "!"},
            {"sinh", "sinh("}, {"cosh", "cosh("}, {"tanh", "tanh("}, {"10ˣ", "1 0 ^"}};
    private static final String[][] MORE_KEYS = {{"(", "("}, {")", ")"}, {"%", "%"}, {"π", "π"}, {"e", "e"}, {"Ans", "Ans"}, {"MR", "M"}, {"M+", null}, {"MC", null}, {"±", null}};
    private static final int HISTORY = 30;

    private final ArrayList<String> line = new ArrayList<>();
    private int cur, page;
    private boolean degrees = true, done;      // done: the big number is the finished result of the line
    private UnifiedReal ans = UnifiedReal.ZERO, mem = UnifiedReal.ZERO, value;
    private final ArrayList<String> history = new ArrayList<>();   // "tokens = result", newest last
    private TextView state, past, expr, result, same;   // same: the exact value, 1/3 or 2π
    private LinearLayout pad;
    private int accent, dim, strong;
    private PonyLook look;
    private char point, group;
    private final Handler main = new Handler(Looper.getMainLooper());
    private ExecutorService worker; private Future<?> job; private int turn;
    private SharedPreferences sp;

    // ---- the screen

    /** The calculator. The number keys type, the d-pad and the other keys do the rest. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        TypedArray a = obtainStyledAttributes(new int[]{android.R.attr.colorAccent, android.R.attr.textColorSecondary, android.R.attr.textColorPrimary});
        accent = a.getColor(0, 0xFF888888); dim = a.getColor(1, 0xFF888888); strong = a.getColor(2, dim); a.recycle();
        look = new PonyLook(this);
        DecimalFormatSymbols f = DecimalFormatSymbols.getInstance(); point = f.getDecimalSeparator(); group = f.getGroupingSeparator();
        if (Character.isWhitespace(group) || Character.isSpaceChar(group)) group = '\u2009';
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setPadding(dp(12), dp(6), dp(12), dp(6));
        l.setFocusable(true); l.setFocusableInTouchMode(true); l.setDefaultFocusHighlightEnabled(false);
        LinearLayout keys = l; l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setPadding(dp(10), dp(6), dp(10), dp(6)); l.setBackground(look.display()); LinearLayout.LayoutParams room = new LinearLayout.LayoutParams(-1, 0, 1); room.bottomMargin = dp(6); keys.addView(l, room);
        accent = strong = look.barText; dim = look.barText & 0xFFFFFF | 0xB0000000;
        past = text(l, 16, 1); past.setTextColor(dim); past.setGravity(Gravity.BOTTOM | Gravity.END); past.setLineSpacing(dp(4), 1);
        LinearLayout top = new LinearLayout(this); l.addView(top, new LinearLayout.LayoutParams(-1, -2));
        state = text(top, 13, 0); state.setTextColor(accent); state.getLayoutParams().width = -2;
        same = text(top, 18, 0); same.setTextColor(accent); same.setSingleLine();
        expr = text(l, 24, 0); expr.setMaxLines(4); expr.setEllipsize(android.text.TextUtils.TruncateAt.START);
        result = text(l, 38, 0); result.setMaxLines(1); result.setAutoSizeTextTypeUniformWithConfiguration(16, 38, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        result.getLayoutParams().height = dp(56); result.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        pad = new LinearLayout(this); pad.setOrientation(LinearLayout.VERTICAL); keys.addView(pad, new LinearLayout.LayoutParams(-1, dp(212)));
        setContentView(keys); keys.requestFocus();
        sp = getSharedPreferences("calculator", 0);
        degrees = sp.getBoolean("degrees", true); ans = Engine.load(sp.getString("ans", null)); mem = Engine.load(sp.getString("mem", null));
        for (String s : sp.getString("history", "").split("\n")) if (!s.isEmpty()) history.add(s);
        for (String s : sp.getString("line", "").split(" ")) if (!s.isEmpty()) line.add(s);
        cur = line.size();
        worker = worker();
        page(KEYS); changed();
    }
    /** A line of text on the display. */
    private TextView text(LinearLayout l, int sp, int weight) {
        TextView t = new TextView(this); t.setTextSize(sp); t.setGravity(Gravity.END); t.setTextDirection(View.TEXT_DIRECTION_LTR);
        l.addView(t, new LinearLayout.LayoutParams(-1, weight > 0 ? 0 : -2, weight)); return t;
    }
    /** Screen pixels for a size that is the same on every screen. */
    private int dp(int x) { return Math.round(x * getResources().getDisplayMetrics().density); }

    /** Keeps memory, last result and history. */
    @Override protected void onStop() {
        super.onStop();
        SharedPreferences.Editor e = sp.edit().putBoolean("degrees", degrees).putString("history", String.join("\n", history)).putString("line", done ? "" : String.join(" ", line));
        String s = Engine.save(ans); if (s != null) e.putString("ans", s);
        s = Engine.save(mem); if (s != null) e.putString("mem", s);
        e.apply();
    }
    @Override protected void onDestroy() { super.onDestroy(); worker.shutdownNow(); }

    /** The buttons: the phone's own keys, or the page that * or # opened. */
    private void page(int p) {
        page = p; pad.removeAllViews();
        if (p == KEYS) {
            row(b(tr(R.string.functions), "✱", () -> page(FUN)), b("×", "▲", () -> put("×")), b(tr(R.string.more), "#", () -> page(MORE)));
            row(b("−", "◀", () -> put("−")), b("=", "OK", this::equals), b("+", "▶", () -> put("+")));
            row(b(String.valueOf(point), tr(R.string.hold_0), () -> put(".")), b("÷", "▼", () -> put("÷")), b(tr(R.string.delete), "CLR", this::back));
            return;
        }
        String[][] k = p == FUN ? FUN_KEYS : p == FUN2 ? FUN2_KEYS : MORE_KEYS;
        for (int r = 0; r < 3; r++) row(pick(k, r * 3), pick(k, r * 3 + 1), pick(k, r * 3 + 2));
        if (p == MORE) row(b("×10ˣ", "✱", () -> pick("E")), pick(k, 9), b(String.valueOf(point), "#", () -> pick(".")));
        else row(b(tr(p == FUN ? R.string.next_page : R.string.first_page), "✱", () -> page(p == FUN ? FUN2 : FUN)), pick(k, 9), b(tr(degrees ? R.string.rad : R.string.deg), "#", this::angle));
    }
    /** A button for something on this page. */
    private View pick(String[][] k, int i) { return b(k[i][0], String.valueOf((i + 1) % 10), () -> choose(k, i)); }
    /** What a key on this page does: type a function, change the sign, clear the memory or add to it. */
    private void choose(String[][] k, int i) {
        if (k[i][1] != null) { pick(k[i][1]); return; }
        page(KEYS);
        if (i == 9) sign();
        else if (i == 8) { mem = UnifiedReal.ZERO; changed(); }
        else if (value != null) { mem = mem.add(value); state(); }
    }
    /** Types it and goes back to the numbers. */
    private void pick(String tokens) { page(KEYS); put(tokens.split(" ")); }
    /** A row of buttons. */
    private void row(View... v) {
        LinearLayout r = new LinearLayout(this);
        for (View x : v) r.addView(x, new LinearLayout.LayoutParams(0, -1, 1));
        pad.addView(r, new LinearLayout.LayoutParams(-1, 0, 1));
    }
    /** A button of the theme: what it does, with its key in the accent colour. */
    private Button b(String what, String key, Runnable r) {
        Button b = new Button(this); b.setFocusable(false); b.setAllCaps(false); b.setPadding(dp(2), 0, dp(2), 0); b.setMinHeight(0); b.setMinimumHeight(0);
        SpannableStringBuilder s = new SpannableStringBuilder(key).append(" ").append(what);
        s.setSpan(new KeyPlate(look, key.length() > 3 ? 11 : 14, getResources()), 0, key.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        { b.setStateListAnimator(null); b.setBackground(new android.graphics.drawable.InsetDrawable(look.plates(PonyLook.BUTTON), dp(2))); b.setTextColor(look.plateText(PonyLook.BUTTON)); }
        b.setText(s); b.setMaxLines(2); b.setTextSize(what.length() > 8 ? 13 : what.length() > 5 ? 15 : what.length() == 1 ? 26 : 18); b.setOnClickListener(v -> r.run());
        return b;
    }

    // ---- the keys

    private boolean held;   // this key already did its hold action
    /** The keys. */
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode(), n = e.getRepeatCount(); boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        boolean lr = k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT, ok = k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER;
        if (down) {
            if (n == 0) held = false;
            if (n > 0 && page == KEYS) {
                if (lr) { if (!done) { held = true; cur = Math.max(0, Math.min(line.size(), cur + (k == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1))); expression(); } return true; }
                if (k == KeyEvent.KEYCODE_0 && !held) { held = true; put("."); return true; }
                if (ok && !held) { held = true; menu(); return true; }
                if (k == KeyEvent.KEYCODE_BACK) { if (!line.isEmpty()) { held = true; back(); } return true; }
            }
            if (k >= KeyEvent.KEYCODE_0 && k <= KeyEvent.KEYCODE_9 && k != KeyEvent.KEYCODE_0 && n == 0 && page == KEYS) { put(String.valueOf(k - KeyEvent.KEYCODE_0)); return true; }
            if (k == KeyEvent.KEYCODE_DPAD_UP || k == KeyEvent.KEYCODE_DPAD_DOWN || lr || ok || k == KeyEvent.KEYCODE_BACK || k == KeyEvent.KEYCODE_STAR || k == KeyEvent.KEYCODE_POUND
                    || k >= KeyEvent.KEYCODE_0 && k <= KeyEvent.KEYCODE_9) return true;
            return super.dispatchKeyEvent(e);
        }
        if (e.isCanceled()) return true;
        if (held) { held = false; return true; }
        if (k == KeyEvent.KEYCODE_STAR) { if (page == MORE) pick("E"); else page(page == FUN ? FUN2 : FUN); return true; }
        if (k == KeyEvent.KEYCODE_POUND) { if (page == MORE) pick("."); else if (page == KEYS) page(MORE); else angle(); return true; }
        if (k == KeyEvent.KEYCODE_BACK) { if (page != KEYS) page(KEYS); else if (line.isEmpty()) finish(); else back(); return true; }
        if (k >= KeyEvent.KEYCODE_0 && k <= KeyEvent.KEYCODE_9) {
            int d = k - KeyEvent.KEYCODE_0;
            if (page != KEYS) choose(page == FUN ? FUN_KEYS : page == FUN2 ? FUN2_KEYS : MORE_KEYS, (d + 9) % 10); else if (d == 0) put("0");
            return true;
        }
        if (page != KEYS && (lr || ok || k == KeyEvent.KEYCODE_DPAD_UP || k == KeyEvent.KEYCODE_DPAD_DOWN)) page(KEYS);   // an operator closes the page
        switch (k) {
            case KeyEvent.KEYCODE_DPAD_UP: put("×"); return true;
            case KeyEvent.KEYCODE_DPAD_DOWN: put("÷"); return true;
            case KeyEvent.KEYCODE_DPAD_LEFT: put("−"); return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT: put("+"); return true;
            case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: equals(); return true;
        }
        return super.dispatchKeyEvent(e);
    }

    // ---- the line

    /** Whether something goes between two numbers. */
    private static boolean operator(String s) { return s.equals("+") || s.equals("−") || s.equals("×") || s.equals("÷") || s.equals("^"); }
    /** Whether something goes behind a number. */
    private static boolean behind(String s) { return operator(s) || s.equals("!") || s.equals("²") || s.equals("³") || s.equals("⁻¹") || s.equals("%"); }

    /** Types something at the cursor. */
    private void put(String... tokens) {
        if (done) {   // after a result: an operator goes on with it, anything else starts over
            done = false; line.clear(); cur = 0;
            if (behind(tokens[0])) { line.add("Ans"); cur = 1; }
        }
        for (String s : tokens) {
            if (cur > 0 && operator(s) && !s.equals("−") && operator(line.get(cur - 1))) {   // a second operator replaces the first
                line.remove(--cur);
                if (cur > 0 && operator(line.get(cur - 1))) line.remove(--cur);
            } else if (s.equals("−") && cur > 0 && (line.get(cur - 1).equals("−") || line.get(cur - 1).equals("+"))) line.remove(--cur);
            if (cur == 0 && behind(s) && !s.equals("−")) { line.add(cur++, "Ans"); }
            line.add(cur++, s);
        }
        changed();
    }
    /** Takes away what is before the cursor. */
    private void back() {
        if (done) { done = false; cur = line.size(); }
        else if (cur > 0) line.remove(--cur);
        else if (!line.isEmpty()) line.remove(0);
        changed();
    }
    /** ± turns the number at the cursor round. */
    private void sign() {
        if (done) { done = false; line.clear(); line.addAll(Arrays.asList("−", "Ans")); cur = 2; changed(); return; }
        int i = cur;
        while (i > 0 && (line.get(i - 1).matches("[0-9.]") || line.get(i - 1).matches("Ans|M|π|e"))) i--;
        if (i > 0 && line.get(i - 1).equals("−") && (i == 1 || operator(line.get(i - 2)) || line.get(i - 2).endsWith("("))) { line.remove(i - 1); cur--; }
        else if (i > 0 && line.get(i - 1).equals("−")) line.set(i - 1, "+");
        else if (i > 0 && line.get(i - 1).equals("+")) line.set(i - 1, "−");
        else { line.add(i, "−"); cur++; }
        changed();
    }
    /** Degrees or radians. */
    private void angle() { degrees = !degrees; page(KEYS); done = false; changed(); }

    /** A line as it is shown. */
    private String nice(List<String> t) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < t.size(); i++) b.append(nice(t, i));
        return b.toString();
    }
    /** One piece as it is shown. */
    private String nice(List<String> t, int i) {
        String s = t.get(i);
        if (s.equals(".")) return String.valueOf(point);
        if (s.equals("E")) return "×10^";
        if (s.equals("abs(")) return "|x|(";
        return operator(s) && !s.equals("^") && i > 0 && !operator(t.get(i - 1)) && !t.get(i - 1).endsWith("(") && !t.get(i - 1).equals("E") ? " " + s + " " : s;
    }
    /** Shows the line with the cursor. */
    private void expression() {
        SpannableStringBuilder b = new SpannableStringBuilder();
        for (int i = 0; i <= line.size(); i++) {
            if (i == cur && !done) { int n = b.length(); b.append("|"); b.setSpan(new ForegroundColorSpan(accent), n, n + 1, 0); }
            if (i < line.size()) b.append(nice(line, i));
        }
        expr.setText(b);
    }
    /** Shows degrees or radians, and the memory. */
    private void state() {
        state.setText(tr(degrees ? R.string.deg : R.string.rad) + (mem.definitelyZero() ? "" : "   M " + Engine.show(mem, point, group)));
    }
    /** The line changed: show it and work it out. */
    private void changed() {
        state(); expression(); value = null; same.setText("");
        StringBuilder h = new StringBuilder();
        for (int i = Math.max(0, history.size() - 6); i < history.size(); i++) h.append(h.length() > 0 ? "\n" : "").append(shown(history.get(i)));
        past.setText(h);
        if (line.isEmpty()) { stop(); result.setTextColor(strong); result.setText("0"); return; }
        run(false);
    }
    /** A line of the history as it is shown. */
    private String shown(String h) { int k = h.indexOf(" = "); return nice(Arrays.asList(h.substring(0, k).split(" "))) + h.substring(k); }
    private void equals() { if (done || line.isEmpty()) return; result.setText(tr(R.string.calculating)); run(true); }
    /** A thread with a lot of room, as deep brackets need it, that never slows the screen down. */
    private static ExecutorService worker() {
        return Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(null, r, "calc", 1 << 20); t.setPriority(Thread.NORM_PRIORITY - 1); return t; });
    }
    /** Drops what is still being worked out. */
    private void stop() { turn++; if (job != null) job.cancel(true); job = null; }

    /** Calculates away from the screen's thread. While typing the number shows dimmed, = makes it the result. */
    private void run(boolean equals) {
        stop();
        final int my = turn; final List<String> t = new ArrayList<>(line); final boolean deg = degrees; final UnifiedReal a = ans, m = mem;
        job = worker.submit(() -> {
            UnifiedReal v = null; String s = null, x = null; int bad = 0;
            try { v = Engine.eval(t, deg, a, m); s = Engine.show(v, point, group); x = Engine.exact(v); }
            catch (UnifiedReal.ZeroDivisionException e) { bad = R.string.divide_by_zero; }
            catch (Engine.Syntax e) { bad = R.string.bad_expression; }
            catch (ArithmeticException e) { bad = R.string.undefined; }
            catch (Throwable e) { bad = R.string.too_big; }   // stopped, out of memory, more digits than the numbers can hold
            final UnifiedReal v1 = v; final String s1 = s, x1 = x; final int bad1 = s == null && bad == 0 ? R.string.too_big : bad;
            main.post(() -> { if (my == turn && !isDestroyed()) finished(equals, v1, s1, x1, bad1); });
        });
        main.postDelayed(() -> {   // 99999! and friends: nobody waits longer than this
            if (my != turn || job == null || job.isDone()) return;
            stop(); worker.shutdownNow(); worker = worker();   // it may take a while to notice, the next sum doesn't wait for it
            value = null; result.setTextColor(dim); result.setText(equals ? tr(R.string.too_big) : "");
        }, 5000);
    }
    /** Shows the result, or why there is none. */
    private void finished(boolean equals, UnifiedReal v, String s, String exact, int bad) {
        value = v;
        if (bad != 0) { value = null; result.setTextColor(dim); result.setText(equals ? tr(bad) : ""); return; }
        same.setText(exact == null ? "" : "= " + exact);
        if (!equals) { result.setTextColor(dim); result.setText(s); return; }
        ans = v; done = true;
        int open = 0; for (String x : line) { if (x.endsWith("(")) open++; else if (x.equals(")")) open--; }
        while (open-- > 0) line.add(")");   // the brackets that were left out
        if (line.size() > 1) {
            String h = String.join(" ", line) + " = " + s;
            history.remove(h); history.add(h); while (history.size() > HISTORY) history.remove(0);
        }
        expression(); result.setTextColor(strong); result.setText(s);
    }

    // ---- hold OK

    /** The menu. */
    private void menu() {
        List<String> n = new ArrayList<>(); List<Runnable> r = new ArrayList<>();
        ClipboardManager c = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (value != null) { n.add(tr(R.string.copy_result)); r.add(() -> { c.setPrimaryClip(ClipData.newPlainText("", plain(value))); toast(R.string.copied); }); }
        n.add(tr(R.string.paste_number)); r.add(() -> paste(c));
        if (!history.isEmpty()) { n.add(tr(R.string.history)); r.add(this::history); }
        n.add(tr(degrees ? R.string.use_radians : R.string.use_degrees)); r.add(this::angle);
        if (!line.isEmpty()) { n.add(tr(R.string.clear_all)); r.add(() -> { done = false; line.clear(); cur = 0; changed(); }); }
        n.add(tr(R.string.help)); r.add(() -> new AlertDialog.Builder(this).setTitle(tr(R.string.help)).setMessage(tr(R.string.help_text)).setPositiveButton(android.R.string.ok, null).show());
        new AlertDialog.Builder(this).setTitle(tr(R.string.app_name)).setItems(n.toArray(new String[0]), (d, i) -> r.get(i).run()).show();
    }
    /** The result without group marks, for copying. */
    private String plain(UnifiedReal v) { return Engine.show(v, point, '\0').replace("\0", "").replace('−', '-'); }
    /** A short message. */
    private void toast(int id) { Toast.makeText(this, tr(id), Toast.LENGTH_SHORT).show(); }
    /** Types what was copied, if it is something to calculate. */
    private void paste(ClipboardManager c) {
        ClipData d = c.getPrimaryClip(); CharSequence s = d == null || d.getItemCount() == 0 ? null : d.getItemAt(0).coerceToText(this);
        String x = s == null ? "" : s.toString().trim().replace(String.valueOf(group), "").replace(point, '.').replace('-', '−');
        if (x.length() > 60 || !x.matches("−?[0-9]*\\.?[0-9]+")) { toast(R.string.nothing_to_paste); return; }
        put(x.split(""));
    }
    /** The history, to use something from it again. */
    private void history() {
        String[] n = new String[history.size() + 1];
        for (int i = 0; i < history.size(); i++) n[i] = shown(history.get(history.size() - 1 - i));
        n[history.size()] = tr(R.string.clear_history);
        new AlertDialog.Builder(this).setTitle(tr(R.string.history)).setItems(n, (d, i) -> {
            if (i == history.size()) { history.clear(); changed(); return; }
            String h = history.get(history.size() - 1 - i);
            done = false; line.clear(); line.addAll(Arrays.asList(h.substring(0, h.indexOf(" = ")).split(" "))); cur = line.size(); changed();
        }).show();
    }
}
