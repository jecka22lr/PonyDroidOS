package com.android.launcher2;

import com.android.launcher.R;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;

/** PonyDroidOS: the keypad on the era home screens. * = the app drawer, # = the menu (no Menu key on the KYF42),
 *  0-9 = the dialer with that digit typed (like a feature phone's standby screen), and when nothing has the d-pad
 *  focus, the first press of the d-pad gives it to the first icon. */
final class PonyKeys {
    /** Only functions, nothing to make. */
    private PonyKeys() { }

    private static boolean sHeld;

    /** What the keys do on the home screen. True when a key was used. */
    static boolean handle(Activity a, KeyEvent e, boolean drawerOpen, Runnable toggleDrawer) {
        int k = e.getKeyCode();
        if (sMove != null) return moveKey(a, e);
        if ((k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER) && e.getAction() == KeyEvent.ACTION_DOWN
                && e.getRepeatCount() == 0) sHeld = false;   // the UP of the last hold may have gone to a dialog
        if (k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER) {   // hold centre = the focused item's long press
            if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() > 0) {
                if (!sHeld && (e.isLongPress() || e.getRepeatCount() >= 1)) {
                    sHeld = true;
                    View f = a.getCurrentFocus();
                    if (f instanceof android.widget.AdapterView) {   // a grid / list: the selected item's long press
                        android.widget.AdapterView<?> av = (android.widget.AdapterView<?>) f;
                        int pos = av.getSelectedItemPosition(); View item = av.getSelectedView();
                        if (pos >= 0 && item != null && av.getOnItemLongClickListener() != null)
                            av.getOnItemLongClickListener().onItemLongClick(av, item, pos, av.getItemIdAtPosition(pos));
                        f.setPressed(false); if (item != null) item.setPressed(false);
                    }
                    else if (f != null) {
                        f.setPressed(false);
                        if (!f.performLongClick()) {   // a button inside a widget: the widget itself
                            boolean done = false;
                            for (android.view.ViewParent p = f.getParent(); p instanceof View; p = p.getParent())
                                if (((View) p).getLayoutParams() instanceof CellLayout.LayoutParams) { ((View) p).performLongClick(); done = true; break; }
                            if (!done) f.performClick();   // no hold action (drawer widget tiles are touch-drag only): OK's action
                        }
                    }
                }
                return true;
            }
            if (e.getAction() == KeyEvent.ACTION_UP && sHeld) { sHeld = false; View f = a.getCurrentFocus(); if (f != null) f.setPressed(false); return true; }
        }
        boolean up = e.getAction() == KeyEvent.ACTION_UP, down = e.getAction() == KeyEvent.ACTION_DOWN;
        if (leaveWidget(a, k, e, down)) return true;
        switch (k) {
            case KeyEvent.KEYCODE_STAR:
                if (up) toggleDrawer.run();
                return true;
            case KeyEvent.KEYCODE_POUND:
                if (up) { if (sMenu != null) sMenu.run(); else a.openOptionsMenu(); }   // Launcher3 has no menu: its own overview
                return true;
            case KeyEvent.KEYCODE_DPAD_UP: case KeyEvent.KEYCODE_DPAD_DOWN: case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_DPAD_RIGHT: case KeyEvent.KEYCODE_DPAD_CENTER:
                View cf = a.getCurrentFocus();
                if (down && (cf == null || !cf.isShown() || cf.getWidth() == 0)) {   // nothing (visible, K9y) focused yet: start on the first icon
                    View f = first(a.getWindow().getDecorView());
                    if (f != null) { f.requestFocus(); return true; }
                }
                return false;
        }
        if (!drawerOpen && k >= KeyEvent.KEYCODE_0 && k <= KeyEvent.KEYCODE_9) {
            if (down && e.getRepeatCount() == 0) dial(a, (char) ('0' + k - KeyEvent.KEYCODE_0));
            return true;
        }
        return false;
    }

    // K10v: digits typed while the keypad is still opening arrive here too: they add up
    private static final StringBuilder sDigits = new StringBuilder(); private static View sWatched;
    /** Digits that are typed quickly go to the phone together. */
    private static void dial(Activity a, char digit) {
        View v = a.getWindow().getDecorView();
        if (sWatched != v) { sWatched = v; sDigits.setLength(0); v.getViewTreeObserver().addOnWindowFocusChangeListener(has -> { if (has) sDigits.setLength(0); }); }
        sDigits.append(digit);
        try { a.startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + sDigits)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (Throwable ignored) { }
    }

    /** The first visible, focusable view, depth first (a home screen icon, or the dock). */
    static View first(View v) {
        if (v == null || v.getVisibility() != View.VISIBLE || !v.getGlobalVisibleRect(new android.graphics.Rect())) return null;
        if (v.isFocusable() && !(v instanceof ViewGroup && ((ViewGroup) v).getChildCount() > 0 && !v.isClickable())) return v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) { View f = first(g.getChildAt(i)); if (f != null) return f; }
        }
        return null;
    }

    /** Keypad "hold centre on an app in the drawer": put it on the home screen through the launcher's own
     *  install-shortcut code (first free spot), the way apps add their shortcuts. */
    static void addToHome(android.content.Context c, android.content.BroadcastReceiver installer, String action,
                          Intent launch, CharSequence title, android.graphics.Bitmap icon) {
        Intent data = new Intent(action).putExtra(Intent.EXTRA_SHORTCUT_INTENT, launch)
                .putExtra(Intent.EXTRA_SHORTCUT_NAME, title == null ? "" : title.toString()).putExtra("duplicate", false);
        if (icon != null) data.putExtra(Intent.EXTRA_SHORTCUT_ICON, icon);
        installer.onReceive(c, data);
        android.widget.Toast.makeText(c, c.getString(R.string.pony_added, title == null ? c.getString(R.string.pony_app) : title), android.widget.Toast.LENGTH_SHORT).show();
    }

    /** A drawing as a picture. */
    static android.graphics.Bitmap bitmap(android.graphics.drawable.Drawable d) {
        if (d == null) return null;
        if (d instanceof android.graphics.drawable.BitmapDrawable) return ((android.graphics.drawable.BitmapDrawable) d).getBitmap();
        int w = Math.max(1, d.getIntrinsicWidth()), h = Math.max(1, d.getIntrinsicHeight());
        android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas cv = new android.graphics.Canvas(b); d.setBounds(0, 0, w, h); d.draw(cv);
        return b;
    }

    /** Keypad "hold centre on a home screen icon": Remove from the Home screen? (a system dialog). */
    static void confirmRemove(Activity a, View v, Runnable remove) {
        CharSequence name = v instanceof android.widget.TextView ? ((android.widget.TextView) v).getText() : null;
        new android.app.AlertDialog.Builder(a).setTitle(name == null || name.length() == 0 ? a.getString(R.string.pony_home_screen) : name)
                .setItems(new String[]{a.getString(R.string.pony_remove), a.getString(android.R.string.cancel)}, (d, w) -> { if (w == 0) remove.run(); })
                .show();
    }

    // ---- keypad move mode: hold an item > Move, then the d-pad moves it cell by cell (past the edge = next page) ----

    /** What the move mode needs from a launcher's home screen. */
    interface Board {
        int pages(); int page(); void show(int page);
        ViewGroup items(int page);                    // the views of that page (the CellLayout's children)
        int cols(int page); int rows(int page);
        int pageOf(View v);                           // -1 = not on the home screen pages (dock, folder)
        void place(View v, int page, int x, int y);   // the view only (keeps its spans)
        void save(View v, int page, int x, int y);    // the database
        void span(View v, int page, int x, int y, int sx, int sy);   // K9y: resize, the view only (same page)
        void saveSpan(View v, int page, int x, int y, int sx, int sy);
        default boolean newPage() { return false; }   // K10x: only homes that can add pages
    }
    static Board sBoard;
    static Runnable sMenu;   // # when the launcher has no options menu (Launcher3: overview)
    /** What is being moved or resized, and where it was. */
    private static final class Move { View v; int page0, x0, y0, page, x, y, sx, sy, sx0, sy0; boolean centreDown, size; }
    private static Move sMove;
    private static long sArmed;

    /** The next item the launcher adds (from Add, a widget, a shortcut) goes straight into the move mode. */
    static void arm() { sArmed = android.os.SystemClock.uptimeMillis(); }

    /** Called where the launcher adds a view to a home screen page. */
    static void added(final View child) {
        if (child instanceof android.appwidget.AppWidgetHostView) widget(child);
        if (sArmed == 0 || android.os.SystemClock.uptimeMillis() - sArmed > 180000 || sMove != null) return;
        sArmed = 0;
        child.post(() -> startMove(child, true));
    }

    /** Widgets can take the d-pad focus (so a hold reaches them) and show it with a frame. */
    static void widget(final View host) {
        android.widget.PonyBoard.sHost = PonyKeys::share;   // K10x
        host.setFocusable(true);
        if (host instanceof ViewGroup) {   // K9i: the widget takes the d-pad as one item (inner views drew no highlight)
            final ViewGroup g0 = (ViewGroup) host;
            g0.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
            host.setOnClickListener(v -> {   // OK: one button = press it, several = step inside
                java.util.ArrayList<View> c = new java.util.ArrayList<>();
                clickables(g0, c);
                if (c.size() == 1) c.get(0).performClick();
                else if (c.size() > 1) {
                    g0.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
                    host.setActivated(true);
                    c.get(0).requestFocus();
                }
            });
            host.getViewTreeObserver().addOnGlobalFocusChangeListener((o, n) -> {   // left the widget: one item again
                boolean in = false;
                for (android.view.ViewParent p = n == null ? null : n.getParent(); p != null; p = p.getParent()) if (p == host) { in = true; break; }
                if (!in && g0.getDescendantFocusability() != ViewGroup.FOCUS_BLOCK_DESCENDANTS) {
                    g0.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
                    host.setActivated(false);
                }
            });
        }
        if (host instanceof android.widget.FrameLayout) {
            android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
            float d = host.getResources().getDisplayMetrics().density;
            g.setStroke(Math.round(3 * d), accent(host)); g.setCornerRadius(4 * d); g.setColor(0);
            android.graphics.drawable.StateListDrawable sl = new android.graphics.drawable.StateListDrawable();
            sl.addState(new int[]{android.R.attr.state_focused}, g);
            sl.addState(new int[]{android.R.attr.state_activated}, g);   // stepped inside: the frame stays
            ((android.widget.FrameLayout) host).setForeground(sl);
        }
    }

    private static boolean sLeft;

    /** K9y: Android keeps the d-pad inside a widget, so once stepped in there was no way out. Back leaves it, and so does going past
     *  its edge (then the key moves on from the widget as usual). */
    private static boolean leaveWidget(Activity a, int k, KeyEvent e, boolean down) {
        boolean back = k == KeyEvent.KEYCODE_BACK || k == KeyEvent.KEYCODE_DEL || k == KeyEvent.KEYCODE_CLEAR;
        if (back && !down && sLeft) { sLeft = false; return true; }   // the same press must not do anything else
        if (!down) return false;
        sLeft = false;
        int dir = k == KeyEvent.KEYCODE_DPAD_UP ? View.FOCUS_UP : k == KeyEvent.KEYCODE_DPAD_DOWN ? View.FOCUS_DOWN
                : k == KeyEvent.KEYCODE_DPAD_LEFT ? View.FOCUS_LEFT : k == KeyEvent.KEYCODE_DPAD_RIGHT ? View.FOCUS_RIGHT : 0;
        if (!back && dir == 0) return false;
        View f = a.getCurrentFocus();
        ViewGroup host = null;
        for (android.view.ViewParent p = f == null ? null : f.getParent(); p != null; p = p.getParent())
            if (p instanceof android.appwidget.AppWidgetHostView) { host = (ViewGroup) p; break; }
        if (host == null || !host.isActivated() && !host.isSelected()) return false;   // selected: how the 7.1 home marks it
        if (!back && android.view.FocusFinder.getInstance().findNextFocus(host, f, dir) != null) return false;
        host.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        host.setActivated(false);
        host.requestFocus();
        sLeft = back;
        return back;
    }

    /** Everything inside that can be pressed. */
    private static void clickables(ViewGroup g, java.util.List<View> out) {
        for (int i = 0; i < g.getChildCount(); i++) {
            View v = g.getChildAt(i);
            if (v.getVisibility() != View.VISIBLE) continue;
            if (v.isClickable()) out.add(v);
            else if (v instanceof ViewGroup) clickables((ViewGroup) v, out);
        }
    }
    static int FOCUS = 0xffff9900;   // the era's focus colour (Donut orange; KitKat sets Holo blue)

    /** K10x: Pony Conky asks for a part of the page, in percent. Its own page first, then the others, then a new one. */
    static void share(View v, int w, int h, boolean any) {
        Board b = sBoard; if (b == null || !(v.getLayoutParams() instanceof CellLayout.LayoutParams)) return;
        int from = b.pageOf(v); if (from < 0) return;
        CellLayout.LayoutParams lp = (CellLayout.LayoutParams) v.getLayoutParams();
        if (sMove != null) { if (sMove.v != v) return; end(sMove); }
        int x0 = lp.cellX, y0 = lp.cellY, sx0 = Math.max(1, lp.cellHSpan), sy0 = Math.max(1, lp.cellVSpan), n = b.pages();
        int[] to = null; int page = from;
        for (int i = 0; i < n && to == null; i++) { page = (from + i) % n; to = room(b, page, x0, y0, part(b.cols(page), w), part(b.rows(page), h), v); }
        if (to == null && b.newPage()) { page = b.pages() - 1; to = room(b, page, 0, 0, part(b.cols(page), w), part(b.rows(page), h), v); }
        if (to == null && any) {   // the biggest free place on its own page
            page = from; int best = sx0 * sy0;
            for (int sx = 1; sx <= part(b.cols(page), w); sx++) for (int sy = 1; sy <= part(b.rows(page), h); sy++) if (sx * sy > best) { int[] t = room(b, page, x0, y0, sx, sy, v); if (t != null) { to = t; best = sx * sy; } }
            if (to == null) return;
        }
        if (to == null) { say(v, "No page has room for this size"); return; }
        if (page != from) { b.span(v, from, x0, y0, 1, 1); b.place(v, page, to[0], to[1]); }
        b.span(v, page, to[0], to[1], to[2], to[3]);
        Move m = new Move(); m.v = v; m.page = page; m.x = to[0]; m.y = to[1]; m.sx = to[2]; m.sy = to[3]; sized(b, m); b.show(page);
    }
    /** So many cells of a row or column, at least one. */
    private static int part(int cells, int percent) { return Math.max(1, Math.min(cells, Math.round(cells * percent / 100f))); }
    /** x, y, width, height of a free place, as near to x0, y0 as the page allows. */
    private static int[] room(Board b, int page, int x0, int y0, int sx, int sy, View v) {
        int cols = b.cols(page), rows = b.rows(page), nx = Math.max(0, Math.min(x0, cols - sx)), ny = Math.max(0, Math.min(y0, rows - sy));
        if (free(b, page, nx, ny, sx, sy, v)) return new int[]{nx, ny, sx, sy};
        for (int y = 0; y + sy <= rows; y++) for (int x = 0; x + sx <= cols; x++) if (free(b, page, x, y, sx, sy, v)) return new int[]{x, y, sx, sy};
        return null;
    }

    /** Starts moving something with the d-pad. */
    static void startMove(View v, boolean fresh) {
        Board b = sBoard; if (b == null || !(v.getLayoutParams() instanceof CellLayout.LayoutParams)) return;
        int pg = b.pageOf(v); if (pg < 0) return;
        CellLayout.LayoutParams lp = (CellLayout.LayoutParams) v.getLayoutParams();
        Move m = new Move(); m.v = v; m.page0 = m.page = pg; m.x0 = m.x = lp.cellX; m.y0 = m.y = lp.cellY;
        m.sx = Math.max(1, lp.cellHSpan); m.sy = Math.max(1, lp.cellVSpan);
        sMove = m; lift(v, true); b.show(pg);
        android.widget.Toast.makeText(v.getContext(), fresh ? v.getContext().getString(R.string.pony_place)
                : v.getContext().getString(R.string.pony_moving), android.widget.Toast.LENGTH_SHORT).show();
    }

    /** K9y: resize a widget with the d-pad. Any widget, also the ones that never asked for it. */
    static void startResize(View v) {
        Board b = sBoard; if (b == null || !(v.getLayoutParams() instanceof CellLayout.LayoutParams)) return;
        int pg = b.pageOf(v); if (pg < 0) return;
        CellLayout.LayoutParams lp = (CellLayout.LayoutParams) v.getLayoutParams();
        Move m = new Move(); m.v = v; m.size = true; m.page0 = m.page = pg; m.x0 = m.x = lp.cellX; m.y0 = m.y = lp.cellY;
        m.sx0 = m.sx = Math.max(1, lp.cellHSpan); m.sy0 = m.sy = Math.max(1, lp.cellVSpan);
        sMove = m; b.show(pg); v.requestFocus(); v.setAlpha(0.8f);
        say(v, v.getContext().getString(R.string.pony_resizing));
    }

    private static android.widget.Toast sSay;
    /** A short message in place of the last one. */
    private static void say(View v, String t) {
        if (sSay != null) sSay.cancel();
        sSay = android.widget.Toast.makeText(v.getContext(), t, android.widget.Toast.LENGTH_SHORT); sSay.show();
    }

    /** Tries to make something this big here. */
    private static boolean fit(Board b, Move m, int x, int y, int sx, int sy) {
        if (sx < 1 || sy < 1 || !free(b, m.page, x, y, sx, sy, m.v)) return false;
        b.span(m.v, m.page, x, y, sx, sy); m.x = x; m.y = y; m.sx = sx; m.sy = sy;
        return true;
    }

    /** Grows to the right / down, or to the other side when that one is taken; shrinks from the right / bottom. */
    private static void size(Board b, Move m, int dx, int dy) {
        boolean ok = fit(b, m, m.x, m.y, m.sx + dx, m.sy + dy) || (dx > 0 || dy > 0) && fit(b, m, m.x - dx, m.y - dy, m.sx + dx, m.sy + dy);
        say(m.v, ok ? m.sx + " x " + m.sy : dx > 0 || dy > 0 ? m.v.getContext().getString(R.string.pony_no_room) : m.v.getContext().getString(R.string.pony_smallest));
    }

    /** Stores the new size and tells the widget. */
    private static void sized(Board b, Move m) {
        b.save(m.v, m.page, m.x, m.y);
        b.saveSpan(m.v, m.page, m.x, m.y, m.sx, m.sy);
        final View v = m.v;
        v.post(() -> {   // widgets with several layouts pick one by this
            float d = v.getResources().getDisplayMetrics().density; int w = Math.round(v.getWidth() / d), h = Math.round(v.getHeight() / d);
            if (v instanceof android.appwidget.AppWidgetHostView && w > 0 && h > 0) ((android.appwidget.AppWidgetHostView) v).updateAppWidgetSize(null, w, h, w, h);
        });
    }

    /** The keys while resizing. */
    private static boolean sizeKey(Board b, Move m, KeyEvent e, boolean down) {
        switch (e.getKeyCode()) {
            case KeyEvent.KEYCODE_DPAD_UP: if (down) size(b, m, 0, -1); return true;
            case KeyEvent.KEYCODE_DPAD_DOWN: if (down) size(b, m, 0, 1); return true;
            case KeyEvent.KEYCODE_DPAD_LEFT: if (down) size(b, m, -1, 0); return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT: if (down) size(b, m, 1, 0); return true;
            case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER:
                if (down && e.getRepeatCount() == 0) m.centreDown = true;
                if (!down && m.centreDown) { sized(b, m); end(m); }
                return true;
            case KeyEvent.KEYCODE_BACK: case KeyEvent.KEYCODE_DEL: case KeyEvent.KEYCODE_CLEAR:
                if (!down) { b.span(m.v, m.page0, m.x0, m.y0, m.sx0, m.sy0); end(m); }
                return true;
            case KeyEvent.KEYCODE_HOME: case KeyEvent.KEYCODE_ENDCALL:   // leaving: keep it as it is now
                sized(b, m); end(m); return false;
        }
        return true;
    }

    /** Shows that something is lifted, or put down. */
    private static void lift(View v, boolean on) {
        v.setAlpha(on ? 0.6f : 1f); v.setScaleX(on ? 1.1f : 1f); v.setScaleY(on ? 1.1f : 1f);
    }

    /** The keys while moving. */
    private static boolean moveKey(Activity a, KeyEvent e) {
        Move m = sMove; Board b = sBoard; boolean down = e.getAction() == KeyEvent.ACTION_DOWN, up = !down;
        if (b == null || m.v.getParent() == null) { sMove = null; lift(m.v, false); return false; }
        if (m.size) return sizeKey(b, m, e, down);
        switch (e.getKeyCode()) {
            case KeyEvent.KEYCODE_DPAD_UP: if (down) step(b, m, 0, -1); return true;
            case KeyEvent.KEYCODE_DPAD_DOWN: if (down) step(b, m, 0, 1); return true;
            case KeyEvent.KEYCODE_DPAD_LEFT: if (down) step(b, m, -1, 0); return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT: if (down) step(b, m, 1, 0); return true;
            case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER:
                if (down && e.getRepeatCount() == 0) m.centreDown = true;
                if (up && m.centreDown) { b.save(m.v, m.page, m.x, m.y); end(m); }
                return true;
            case KeyEvent.KEYCODE_BACK: case KeyEvent.KEYCODE_DEL: case KeyEvent.KEYCODE_CLEAR:
                if (up) {
                    if (m.page != m.page0 || m.x != m.x0 || m.y != m.y0) b.place(m.v, m.page0, m.x0, m.y0);
                    b.show(m.page0); end(m);
                }
                return true;
            case KeyEvent.KEYCODE_HOME: case KeyEvent.KEYCODE_ENDCALL:   // leaving: keep it where it is now
                b.save(m.v, m.page, m.x, m.y); end(m); return false;
        }
        return true;   // nothing else while an item is in the air
    }

    /** Done moving. */
    private static void end(Move m) { sMove = null; lift(m.v, false); m.v.requestFocus(); }

    /** Whether these cells are free. */
    private static boolean free(Board b, int page, int x, int y, int sx, int sy, View ignore) {
        if (x < 0 || y < 0 || x + sx > b.cols(page) || y + sy > b.rows(page)) return false;
        ViewGroup g = b.items(page); if (g == null) return false;
        for (int i = 0; i < g.getChildCount(); i++) {
            View c = g.getChildAt(i);
            if (c == ignore || c.getVisibility() == View.GONE || !(c.getLayoutParams() instanceof CellLayout.LayoutParams)) continue;
            CellLayout.LayoutParams l = (CellLayout.LayoutParams) c.getLayoutParams();
            if (x < l.cellX + Math.max(1, l.cellHSpan) && l.cellX < x + sx && y < l.cellY + Math.max(1, l.cellVSpan) && l.cellY < y + sy) return false;
        }
        return true;
    }

    /** Moves it to this place. */
    private static void go(Board b, Move m, int page, int x, int y) {
        b.place(m.v, page, x, y); m.page = page; m.x = x; m.y = y;
        b.show(page); lift(m.v, true); m.v.requestFocus();
    }

    /** One step: skips over taken cells; off the left / right edge goes to the next page with room. */
    private static void step(Board b, Move m, int dx, int dy) {
        if (dy != 0) {
            for (int y = m.y + dy; y >= 0 && y + m.sy <= b.rows(m.page); y += dy)
                if (free(b, m.page, m.x, y, m.sx, m.sy, m.v)) { go(b, m, m.page, m.x, y); return; }
            return;
        }
        for (int x = m.x + dx; x >= 0 && x + m.sx <= b.cols(m.page); x += dx)
            if (free(b, m.page, x, m.y, m.sx, m.sy, m.v)) { go(b, m, m.page, x, m.y); return; }
        for (int p = m.page + dx; p >= 0 && p < b.pages(); p += dx) {
            int cols = b.cols(p), rows = b.rows(p);
            for (int i = 0; i + m.sx <= cols; i++) {   // the same row first, from the side we came in
                int x = dx > 0 ? i : cols - m.sx - i;
                if (free(b, p, x, m.y, m.sx, m.sy, m.v)) { go(b, m, p, x, m.y); return; }
            }
            for (int y = 0; y + m.sy <= rows; y++) for (int i = 0; i + m.sx <= cols; i++) {
                int x = dx > 0 ? i : cols - m.sx - i;
                if (free(b, p, x, y, m.sx, m.sy, m.v)) { go(b, m, p, x, y); return; }
            }
        }
    }

    /** Keypad "hold centre on a home screen item": Move / Put in a folder / New folder / Remove (a system dialog). */
    static void itemMenu(Activity a, View v, Runnable newFolder, java.util.List<String> folders,
                         java.util.function.IntConsumer intoFolder, Runnable remove) {
        CharSequence name = v instanceof android.widget.TextView ? ((android.widget.TextView) v).getText() : null;
        if (v instanceof android.appwidget.AppWidgetHostView && ((android.appwidget.AppWidgetHostView) v).getAppWidgetInfo() != null)
            name = ((android.appwidget.AppWidgetHostView) v).getAppWidgetInfo().label;
        final java.util.ArrayList<String> items = new java.util.ArrayList<>();
        final java.util.ArrayList<Runnable> acts = new java.util.ArrayList<>();
        items.add(a.getString(R.string.pony_move)); acts.add(() -> startMove(v, false));
        if (v instanceof android.appwidget.AppWidgetHostView) { items.add(a.getString(R.string.pony_resize)); acts.add(() -> startResize(v)); }
        if (folders != null && intoFolder != null) for (int i = 0; i < folders.size(); i++) {
            final int fi = i; items.add(a.getString(R.string.pony_put_in, folders.get(i))); acts.add(() -> intoFolder.accept(fi));
        }
        if (newFolder != null) { items.add(a.getString(R.string.pony_new_folder)); acts.add(newFolder); }
        if (remove != null) { items.add(a.getString(R.string.pony_remove)); acts.add(remove); }
        items.add(a.getString(android.R.string.cancel)); acts.add(() -> { });
        new android.app.AlertDialog.Builder(a).setTitle(name == null || name.length() == 0 ? a.getString(R.string.pony_home_screen) : name)
                .setItems(items.toArray(new String[0]), (d, w) -> acts.get(w).run()).show();
    }

    /** First start of each era home: the keys that aren't on screen, once (Jecka: show them before anything else). */
    /** A search box for the era search bars (no Google search on this phone): the browser searches the web. */
    public static void webSearch(final Activity a) {
        final android.widget.EditText q = new android.widget.EditText(a);
        q.setSingleLine(true); q.setHint(a.getString(R.string.pony_search_web));
        q.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        final android.app.AlertDialog d = new android.app.AlertDialog.Builder(a).setTitle(a.getString(R.string.pony_search)).setView(q)
                .setPositiveButton(a.getString(R.string.pony_search), (di, w) -> go(a, q.getText().toString()))
                .setNegativeButton(android.R.string.cancel, null).create();
        q.setOnEditorActionListener((v, act, e) -> { d.dismiss(); go(a, q.getText().toString()); return true; });
        d.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        d.show();
    }
    /** Searches the web. */
    private static void go(Activity a, String words) {
        words = words.trim();
        if (words.isEmpty()) return;
        try { a.startActivity(new Intent(Intent.ACTION_WEB_SEARCH).putExtra(android.app.SearchManager.QUERY, words)); }
        catch (android.content.ActivityNotFoundException e) {
            a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://duckduckgo.com/?q=" + Uri.encode(words))));
        }
    }

    /** The phone's accent colour, or the era's own focus colour if there is none. */
    static int accent(View v) {
        android.content.res.TypedArray t = new android.view.ContextThemeWrapper(v.getContext(), android.R.style.Theme_DeviceDefault)
                .obtainStyledAttributes(new int[]{android.R.attr.colorAccent});
        int c = t.getColor(0, FOCUS); t.recycle(); return c;
    }

    /** The era focus frame drawn over a view while it has the d-pad. */
    public static void frame(View v) {
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        float d = v.getResources().getDisplayMetrics().density;
        g.setStroke(Math.round(3 * d), accent(v)); g.setCornerRadius(4 * d); g.setColor(0);
        android.graphics.drawable.StateListDrawable sl = new android.graphics.drawable.StateListDrawable();
        sl.addState(new int[]{android.R.attr.state_focused}, g);
        v.setForeground(sl);
    }

    // K10a: only the home in use listens for app changes, boot and wallpaper changes. Every era home used to be
    // started (~60 MB each time) on each of these broadcasts, whichever home was in use.
    private static final String[] HOMES = {"donut", "gingerbread", "ics", "kitkat", "lollipop", "nougat"};
    private static boolean sOwn;
    /** Our homes each have receivers that start with the phone. Only those of the home in use stay on. */
    static void ownReceivers(Activity a) {
        if (sOwn) return;
        sOwn = true;
        final android.content.Context c = a.getApplicationContext();
        new Thread(() -> {
            android.content.pm.PackageManager pm = c.getPackageManager();
            for (String h : HOMES) {
                String p = "org.ponydroidos.launcher." + h;
                boolean me = p.equals(c.getPackageName());
                try {
                    android.content.pm.PackageInfo pi = pm.getPackageInfo(p, android.content.pm.PackageManager.GET_RECEIVERS
                            | android.content.pm.PackageManager.MATCH_DISABLED_COMPONENTS);
                    if (pi.receivers == null) continue;
                    for (android.content.pm.ActivityInfo r : pi.receivers) {
                        if (!r.name.endsWith("PackageChangedReceiver") && !r.name.endsWith("StartupReceiver")
                                && !r.name.endsWith("WallpaperChangedReceiver")) continue;
                        android.content.ComponentName cn = new android.content.ComponentName(p, r.name);
                        int want = me ? android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
                                : android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED;
                        if (pm.getComponentEnabledSetting(cn) != want)
                            pm.setComponentEnabledSetting(cn, want, android.content.pm.PackageManager.DONT_KILL_APP);
                    }
                } catch (Exception e) {
                    android.util.Log.w("PonyKeys", "receivers of " + p + ": " + e);
                }
            }
        }, "PonyReceivers").start();
    }

    /** Shows the keys once, the first time. */
    static void helpOnce(Activity a, String era, String text) {
        ownReceivers(a);   // K10a
        android.content.SharedPreferences p = a.getSharedPreferences("pony_keys", 0);
        if (p.getBoolean("help_shown", false)) return;
        p.edit().putBoolean("help_shown", true).apply();
        new android.app.AlertDialog.Builder(a).setTitle(a.getString(R.string.pony_help_title, era)).setMessage(text + "\n\n" + a.getString(R.string.pony_help_widget))   // K9y: resize help
                .setPositiveButton(android.R.string.ok, null).show();
    }
}
