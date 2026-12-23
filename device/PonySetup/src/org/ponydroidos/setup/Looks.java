package org.ponydroidos.setup;

import static org.ponydroidos.t.Tr.*;


import android.content.Context;
import android.content.Intent;
import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.ShapeDrawable;
import android.graphics.drawable.shapes.PathShape;
import android.util.Log;
import android.util.TypedValue;
import android.view.View;
import android.widget.Switch;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Kisekae's model: pages of choices, their options with previews, and how each one is applied. */
final class Looks {
    static final String TAG = "Kisekae";
    static final String P_FONT = "persist.sys.pony.font";      // roboto | mincho
    static final String P_ICONS = "persist.sys.pony.icons";    // system | pack id
    static final String P_APPICONS = "persist.sys.pony.appicons";   // K8k: system | app icon pack (android22, ...)
    static final String APPICONS = "/product/media/ponyicons/";
    static final String P_ROLES = "persist.sys.pony.appicons.roles";   // K8k2: 1 = other apps get their role's icon
    static final String P_LABELS = "persist.sys.pony.appicons.labels";   // K8l: 0 = apps keep their own names
    static final String[] NAME_PREVIEW = {"org.ponydroidos.clock", "org.ponydroidos.phone", "org.ponydroidos.contacts",
            "org.ponydroidos.recorder", "com.android.gallery3d", "org.ponydroidos.calculator"};
    static final String[] APPICON_PREVIEW = {"org.ponydroidos.phone", "org.ponydroidos.messages", "org.ponydroidos.contacts",
            "org.lineageos.jelly", "com.android.gallery3d", "org.ponydroidos.music"};

    static final String[][] PACKS = {
            {"org.ponydroidos.icons.kyf42", "KYF42", tr(R.string.the_phones_own_kyocera_icons)},
            {"org.ponydroidos.icons.garakei2005", tr(R.string.garakei_2005), tr(R.string.chunky_pixel_art_boxed_4g_blocky_battery)},
            {"org.ponydroidos.icons.garakei2010", tr(R.string.garakei_2010), tr(R.string.rounded_bars_4g_badge_for_vibrate)},
            {"org.ponydroidos.icons.android16", tr(R.string.android_1_6_donut), tr(R.string.from_aosp)},
            {"org.ponydroidos.icons.android22", tr(R.string.android_2_2_froyo), tr(R.string.from_aosp)},
            {"org.ponydroidos.icons.android23", tr(R.string.android_2_3_gingerbread), tr(R.string.from_aosp)},
            {"org.ponydroidos.icons.android32", tr(R.string.android_3_2_honeycomb), tr(R.string.from_aosp)},
            {"org.ponydroidos.icons.android40", tr(R.string.android_4_0_ice_cream_sandwich), tr(R.string.from_aosp)},
            {"org.ponydroidos.icons.android44", tr(R.string.android_4_4_kitkat), tr(R.string.from_aosp)},
            {"org.ponydroidos.icons.android51", tr(R.string.android_5_1_lollipop), tr(R.string.from_aosp)},
            {"org.ponydroidos.icons.android71", tr(R.string.android_7_1_nougat), tr(R.string.from_aosp)},
            {"org.ponydroidos.icons.android90", tr(R.string.android_9_pie), tr(R.string.from_aosp)},
            {"org.ponydroidos.icons.android10", tr(R.string.android_10), tr(R.string.from_aosp)},
            {"org.ponydroidos.icons.android13", tr(R.string.android_13), tr(R.string.from_aosp)},
            {"org.ponydroidos.icons.android16b", tr(R.string.android_16), tr(R.string.from_aosp)},
    };

    /** Fonts that can be the whole-system font (swapped in at boot by init, see ponydroidos-fonts.rc). */
    static final String[][] FONTS = {
            {"roboto", "Roboto", tr(R.string.default_clean_and_modern), "/system/fonts/Roboto-Regular.ttf"},
            {"mincho", "PonyMincho", tr(R.string.garakei_mincho_with_mincho_kana_and_kanji), "/system/fonts/PonyMincho-Regular.ttf"},
            {"droid", tr(R.string.droid_sans), tr(R.string.android_1_0_to_3_2), "/system/fonts/DroidSans.ttf"},
            {"roboto2011", tr(R.string.roboto_2011), tr(R.string.the_original_roboto_of_android_4_0), "/system/fonts/Roboto2011-Regular.ttf"},
    };

    /** Whole-phone themes: label, description, font, status bar pack, accent, clock (0 right, 1 centre, 2 left),
     *  mode (1 light, 2 dark, -1 keep), wallpaper file, screen-off animation, switch style, QS tile style. */
    static final Object[][] THEMES = {
            {"flipped", tr(R.string.flipped), tr(R.string.flipped_sum), "droid", "system", "flipyellow", 0, 2, FlipLook.ID, 0, 0, 0},   // K11a: icons and wallpaper are drawn by FlipLook  K11h-first: what new phones start with
            {"default", tr(R.string.android_11), tr(R.string.roboto_android_icons_crdroid_styles), "roboto", "system", null, 2, -1, null, 0, 0, 0},
            {"kyf42", tr(R.string.kyf42_classic), tr(R.string.kyoceras_own_icons_pony_red_clock_on), "roboto", "org.ponydroidos.icons.kyf42", "ponyred", 2, -1, null, 0, 0, 0},
            {"g2005", tr(R.string.garakei_2005), tr(R.string.ponymincho_pixel_icons_centred_clock_crt_screen), "mincho", "org.ponydroidos.icons.garakei2005", "ponyred", 1, -1, null, 1, 5, 15},
            {"g2010", tr(R.string.garakei_2010), tr(R.string.ponymincho_rounded_icons_centred_clock_crimson), "mincho", "org.ponydroidos.icons.garakei2010", "crimson", 1, -1, null, 1, 4, 16},
            {"a16", tr(R.string.android_1_6_donut), tr(R.string.droid_sans_g1_icons_mono_lake_wallpaper), "droid", "org.ponydroidos.icons.android16", "gborange", 0, 2, "android-1x.jpg", 0, 0, 0},
            {"a22", tr(R.string.android_2_2_froyo), tr(R.string.droid_sans_froyo_icons_mono_lake_wallpaper), "droid", "org.ponydroidos.icons.android22", "gborange", 0, 2, "android-1x.jpg", 0, 0, 0},
            {"a23", tr(R.string.android_2_3_gingerbread), tr(R.string.droid_sans_green_bars_orange_highlights), "droid", "org.ponydroidos.icons.android23", "gborange", 0, 2, "android-1x.jpg", 1, 0, 0},
            {"a32", tr(R.string.android_3_2_honeycomb), tr(R.string.droid_sans_honeycomb_blue_hexagon_wallpaper), "droid", "org.ponydroidos.icons.android32", "holoblue", 0, 2, "android-3x.jpg", 1, 0, 0},
            {"a40", tr(R.string.android_4_0_ice_cream_sandwich), tr(R.string.roboto_2011_holo_blue_phase_beam_wallpaper), "roboto2011", "org.ponydroidos.icons.android40", "holoblue", 0, 2, "android-40.jpg", 1, 0, 0},
            {"a44", tr(R.string.android_4_4_kitkat), tr(R.string.roboto_2011_white_icons_kitkat_wallpaper), "roboto2011", "org.ponydroidos.icons.android44", "holoblue", 0, 2, "android-44.jpg", 1, 0, 0},
            {"a51", tr(R.string.android_5_1_lollipop), tr(R.string.roboto_material_triangles_teal), "roboto", "org.ponydroidos.icons.android51", "lpteal", 0, 1, "android-44.jpg", 0, 0, 0},
            {"a71", tr(R.string.android_7_1_nougat), tr(R.string.roboto_nougat_icons_teal), "roboto", "org.ponydroidos.icons.android71", "lpteal", 0, 1, "android-7.png", 0, 0, 0},
            {"a90", tr(R.string.android_9_pie), tr(R.string.roboto_pie_icons_google_blue_clock_on), "roboto", "org.ponydroidos.icons.android90", "googleblue", 2, 1, "android-7.png", 0, 0, 0},
            {"a10", tr(R.string.android_10), tr(R.string.roboto_android_10_icons_google_blue), "roboto", "org.ponydroidos.icons.android10", "googleblue", 2, 1, "android-7.png", 0, 0, 0},
            {"a13", tr(R.string.android_13), tr(R.string.roboto_android_13_icons_material_you_purple), "roboto", "org.ponydroidos.icons.android13", "youpurple", 2, 1, "android-12.png", 0, 0, 0},
            {"a16b", tr(R.string.android_16), tr(R.string.roboto_android_16_icons_material_you_purple), "roboto", "org.ponydroidos.icons.android16b", "youpurple", 2, 1, "android-12.png", 0, 0, 0},
    };
    static final String WALLS = "/product/media/wallpapers/pony/";
    /** Gives the choices of a setting. */
    interface Opts { List<Opt> get(); }
    /** Says which choice is in use. */
    interface Cur { int of(List<Opt> o); }
    /** Uses a choice. */
    interface Apply { void to(Opt o); }
    interface Act { void run(); }
    /** Makes a preview. */
    interface ViewMaker { View make(Context c); }

    /** One choice, with whatever shows best what it looks like. */
    static final class Opt {
        final String label, desc; final Object v;
        Typeface tf; Integer swatch; List<Drawable> icons; ViewMaker view; boolean tintIcons = true;
        /** A choice with a name, a line below it and its value. */
        Opt(String l, String d, Object v) { label = l; desc = d; this.v = v; }
    }

    /** One row on a page: something to choose, or something to do. */
    static final class Choice {
        final String title, note; final Opts opts; final Cur cur; final Apply apply; final Act action;
        boolean restartsStatusBar;
        /** A row to choose from. */
        Choice(String t, String n, Opts o, Cur c, Apply a) { title = t; note = n; opts = o; cur = c; apply = a; action = null; }
        /** A row that does something. */
        Choice(String t, String n, Act act) { title = t; note = n; opts = null; cur = null; apply = null; action = act; }
        /** The present choice in words. */
        String summary() {
            if (action != null) return note;
            try { List<Opt> o = opts.get(); int i = cur.of(o); return i >= 0 && i < o.size() ? o.get(i).label : tr(R.string.custom); }
            catch (Throwable e) { return ""; }
        }
    }

    /** One page of Kisekae. */
    static final class Page { final String title, desc; final List<Choice> items = new ArrayList<>(); Page(String t, String d) { title = t; desc = d; } }

    final Context c;
    final List<Page> pages = new ArrayList<>();
    List<Sys.Ov> ovs = new ArrayList<>();

    /** Reads the overlays and builds all pages. */
    Looks(Context c) { this.c = c; refresh(); build(); }

    /** Reads the overlays again. */
    void refresh() { ovs = Sys.overlays(); }

    /** Finds a row by its title. */
    Choice find(String title) {
        for (Page p : pages) for (Choice ch : p.items) if (ch.title.equals(title)) return ch;
        return null;
    }

    // ------------------------------------------------------------ pages
    void build() {
        Page p;

        p = new Page(tr(R.string.themes), tr(R.string.whole_phone_looks_in_one_go));
        p.items.add(new Choice(tr(R.string.apply_a_theme), tr(R.string.font_icons_accent_wallpaper_clock_and_styles), () -> {
            List<Opt> l = new ArrayList<>();
            for (Object[] t : THEMES) {
                if (t[4] instanceof String && ((String) t[4]).startsWith("org.ponydroidos.icons.") && !packInstalled((String) t[4])) continue;   // K10h: public builds have no Kyocera pack
                Opt o = new Opt((String) t[1], (String) t[2], t[0]);
                o.view = themePreview(t);   // K8m: status bar, app icons over its wallpaper, accent
                l.add(o);
            }
            return l;
        }, o -> idx(o, Sys.sysStr(c, "pony_theme")), o -> applyTheme((String) o.v)));   // K9g: marks the theme in use
        p.items.get(0).restartsStatusBar = true;
        p.items.add(new Choice(tr(R.string.home_screen), tr(R.string.which_home_app_the_phone_uses), () -> {
            List<Opt> l = new ArrayList<>();
            for (String[] h : HOMES) {
                if (!h[0].isEmpty() && !Sys.installed(c, h[0])) continue;
                Opt o = new Opt(h[1], h[2], h[0]);
                try { if (!h[0].isEmpty()) { o.icons = Arrays.asList(c.getPackageManager().getApplicationIcon(h[0])); o.tintIcons = false; } }
                catch (Throwable ignored) { }
                l.add(o);
            }
            return l;
        }, o -> idx(o, nz(Sys.sysStr(c, "pony_home"))), o -> { Sys.sysStrPut(c, "pony_home", (String) o.v); homeForTheme(nz(Sys.sysStr(c, "pony_theme"))); }));
        pages.add(p);

        p = new Page(tr(R.string.colour_and_mode), tr(R.string.light_or_dark_and_the_accent_colour));
        p.items.add(new Choice(tr(R.string.mode), null,
                () -> { Opt li = new Opt(tr(R.string.light), null, 1); li.swatch = 0xFFF5F5F5; Opt dk = new Opt(tr(R.string.dark), null, 2); dk.swatch = 0xFF202124;
                        return Arrays.asList(li, dk, new Opt(tr(R.string.automatic), tr(R.string.dark_after_sunset), 0)); },
                o -> idx(o, Sys.nightMode(c)), o -> Sys.nightMode(c, (Integer) o.v)));
        p.items.add(new Choice(tr(R.string.dark_style), tr(R.string.how_black_dark_mode_gets), () -> {
            Opt a = new Opt(tr(R.string.deep_grey), null, 0); a.swatch = color("android", "material_grey_900", 0xFF212121);
            Opt b = new Opt(tr(R.string.charcoal_black), null, 1); b.swatch = color("com.android.system.theme.charcoalblack", "material_grey_900", 0xFF0F1012);
            Opt d = new Opt(tr(R.string.amoled_black), null, 2); d.swatch = color("com.android.system.theme.amoledblack", "material_grey_900", 0xFF000000);
            return Arrays.asList(a, b, d);
        }, o -> idx(o, Sys.sys(c, "berry_dark_style", 0)),
                o -> { int v = (Integer) o.v; Sys.sysPut(c, "berry_dark_style", v);
                       Sys.pick(Arrays.asList("com.android.system.theme.charcoalblack", "com.android.system.theme.amoledblack"),
                               v == 1 ? "com.android.system.theme.charcoalblack" : v == 2 ? "com.android.system.theme.amoledblack" : null); }));
        p.items.add(new Choice(tr(R.string.accent_colour), null, this::accentOpts, o -> curOverlay(o, Sys.CAT_ACCENT),
                o -> { Sys.pickManaged(c, Sys.byCategory(ovs, Sys.CAT_ACCENT), Sys.CAT_ACCENT, (String) o.v); applyControls(c); refresh(); focusFollowAccent(); flipFollowAccent(false); freshApps(); }));
        pages.add(p);

        p = new Page(tr(R.string.text), tr(R.string.the_font_for_the_whole_phone));
        p.items.add(new Choice(tr(R.string.system_font), tr(R.string.applies_after_a_restart), () -> {
            List<Opt> l = new ArrayList<>();
            for (String[] f : allFonts()) {
                if (!new File(f[3]).exists()) continue;
                Opt o = new Opt(f[1], f[2], f[0]); o.tf = face(f[3]); l.add(o);
            }
            return l;
        }, o -> idx(o, Sys.prop(P_FONT, "roboto")), o -> setFont((String) o.v)));
        p.items.add(new Choice(tr(R.string.headline_font), tr(R.string.titles_and_headers_with_roboto_only), () -> {
            List<Opt> l = new ArrayList<>();
            l.add(new Opt(tr(R.string.t_default), null, null));
            if ("roboto".equals(Sys.prop(P_FONT, "roboto"))) for (String s : Sys.byCategory(ovs, Sys.CAT_FONT)) {
                Opt o = new Opt(Sys.label(c, s), null, s);
                String fam = string(s, "config_headlineFontFamily");
                if (fam != null && !fam.isEmpty()) o.tf = Typeface.create(fam, Typeface.NORMAL);
                l.add(o);
            }
            return l;
        }, o -> curOverlay(o, Sys.CAT_FONT), o -> { Sys.pickManaged(c, Sys.byCategory(ovs, Sys.CAT_FONT), Sys.CAT_FONT, (String) o.v); refresh(); }));
        pages.add(p);

        p = new Page(tr(R.string.status_bar), tr(R.string.icons_battery_and_clock));
        Choice pack = new Choice(tr(R.string.icon_pack), null, this::packOpts, o -> idx(o, Sys.prop(P_ICONS, "system")), o -> applyPack((String) o.v));
        pack.restartsStatusBar = true;
        p.items.add(pack);
        Choice sig = new Choice(tr(R.string.signal_bars), tr(R.string.used_with_system_icons), () -> variantOpts(Sys.CAT_SIGNAL, "ic_signal_cellular_4_4_bar", "ic_signal_cellular_2_4_bar"),
                o -> curOverlay(o, Sys.CAT_SIGNAL),
                o -> { if (o.v != null) applyPack("system"); Sys.pickManaged(c, Sys.byCategory(ovs, Sys.CAT_SIGNAL), Sys.CAT_SIGNAL, (String) o.v); refresh(); });
        sig.restartsStatusBar = true;
        p.items.add(sig);
        Choice wifi = new Choice(tr(R.string.wi_fi_bars), tr(R.string.used_with_system_icons), () -> variantOpts(Sys.CAT_WIFI, "ic_wifi_signal_4", "ic_wifi_signal_2"),
                o -> curOverlay(o, Sys.CAT_WIFI),
                o -> { if (o.v != null) applyPack("system"); Sys.pickManaged(c, Sys.byCategory(ovs, Sys.CAT_WIFI), Sys.CAT_WIFI, (String) o.v); refresh(); });
        wifi.restartsStatusBar = true;
        p.items.add(wifi);
        p.items.add(sysInt(tr(R.string.battery_style), "status_bar_battery_style", 0,
                new String[]{tr(R.string.portrait), tr(R.string.landscape_right), tr(R.string.landscape_left), tr(R.string.circle), tr(R.string.dotted_circle), tr(R.string.filled_circle), tr(R.string.text), tr(R.string.hidden)},
                new int[]{0, 6, 7, 1, 2, 3, 4, 5}));
        p.items.add(sysInt(tr(R.string.battery_percentage), "status_bar_show_battery_percent", 0,
                new String[]{tr(R.string.hidden), tr(R.string.inside_the_icon), tr(R.string.right_of_the_icon), tr(R.string.left_of_the_icon)}, new int[]{0, 1, 2, 3}));
        p.items.add(sysInt(tr(R.string.percentage_while_charging), "status_bar_battery_text_charging", 1, new String[]{tr(R.string.t_off), tr(R.string.t_on)}, new int[]{0, 1}));
        p.items.add(sysInt(tr(R.string.battery_bar), "statusbar_battery_bar", 0, new String[]{tr(R.string.t_off), tr(R.string.t_on)}, new int[]{0, 1}));
        p.items.add(lineageInt(tr(R.string.clock_position), "status_bar_clock", 2, new String[]{tr(R.string.right), tr(R.string.centre), tr(R.string.left), tr(R.string.hidden)}, new int[]{0, 1, 2, 3}));
        p.items.add(sysInt(tr(R.string.hide_clock_on_the_home_screen), "status_bar_clock_auto_hide", 0, new String[]{tr(R.string.t_off), tr(R.string.t_on)}, new int[]{0, 1}));
        p.items.add(sysInt(tr(R.string.clock_hidden_for), "status_bar_clock_auto_hide_hduration", 60,
                new String[]{tr(R.string.t_10_seconds), tr(R.string.t_30_seconds), tr(R.string.t_1_minute), tr(R.string.t_2_minutes), tr(R.string.t_5_minutes)}, new int[]{10, 30, 60, 120, 300}));
        p.items.add(sysInt(tr(R.string.clock_shown_first_for), "status_bar_clock_auto_hide_sduration", 5,
                new String[]{tr(R.string.t_3_seconds), tr(R.string.t_5_seconds), tr(R.string.t_10_seconds), tr(R.string.t_30_seconds)}, new int[]{3, 5, 10, 30}));
        p.items.add(sysInt(tr(R.string.clock_seconds), "status_bar_clock_seconds", 0, new String[]{tr(R.string.t_off), tr(R.string.t_on)}, new int[]{0, 1}));
        p.items.add(lineageInt("AM/PM", "status_bar_am_pm", 2, new String[]{tr(R.string.hidden), tr(R.string.normal), tr(R.string.small)}, new int[]{2, 0, 1}));
        p.items.add(sysInt(tr(R.string.date), "status_bar_clock_date_display", 0, new String[]{tr(R.string.hidden), tr(R.string.small), tr(R.string.normal)}, new int[]{0, 1, 2}));
        p.items.add(sysInt(tr(R.string.date_position), "status_bar_clock_date_position", 0, new String[]{tr(R.string.left_of_the_time), tr(R.string.right_of_the_time)}, new int[]{0, 1}));
        p.items.add(sysInt(tr(R.string.date_case), "status_bar_clock_date_style", 0, new String[]{tr(R.string.normal), "lowercase", "UPPERCASE"}, new int[]{0, 1, 2}));
        p.items.add(new Choice(tr(R.string.date_format), null, () -> {
            List<Opt> l = new ArrayList<>();
            for (String f : new String[]{"EEE dd", "EEE dd/MM", "EEE dd MMM", "dd/MM", "dd/MM/yy", "MMM dd", "yyyy-MM-dd", "EEEE dd/MM"})
                l.add(new Opt(new java.text.SimpleDateFormat(f, java.util.Locale.getDefault()).format(new java.util.Date()), f, f));
            Bar base = new Bar();
            for (Opt o : l) o.view = barPreview(base.with("status_bar_clock_date_format", o.v));
            return l;
        }, o -> idx(o, Sys.sysStr(c, "status_bar_clock_date_format")), o -> Sys.sysStrPut(c, "status_bar_clock_date_format", (String) o.v)));
        pages.add(p);

        p = new Page(tr(R.string.icons_and_shapes), tr(R.string.quick_settings_settings_and_launcher_icons));
        p.items.add(new Choice(tr(R.string.system_icons), null, this::iconPackOpts, o -> {
            String cur = Sys.enabledOf(ovs, Sys.byCategory(ovs, Sys.ICON_PACK_CAT + "android"));
            return cur == null ? 0 : idx(o, cur.replace("com.android.theme.icon_pack.", "").replace(".android", ""));
        }, o -> applyIconPack((String) o.v)));
        Choice apps = new Choice(tr(R.string.app_icons), tr(R.string.built_in_apps_in_the_look_of), this::appIconOpts,
                o -> idx(o, Sys.prop(P_APPICONS, "system")), o -> applyAppIcons((String) o.v));
        apps.restartsStatusBar = true;   // recents keeps its own copy of the icons
        p.items.add(apps);
        Choice roles = new Choice(tr(R.string.icons_for_other_apps), tr(R.string.browsers_music_players_galleries_and_the_like),
                this::roleOpts, o -> idx(o, Sys.prop(P_ROLES, "0")), o -> { Sys.setProp(P_ROLES, (String) o.v); refreshIcons(); });
        roles.restartsStatusBar = true;
        p.items.add(roles);
        Choice names = new Choice(tr(R.string.era_app_names), tr(R.string.apps_take_the_names_they_had_in), this::nameOpts,
                o -> idx(o, Sys.prop(P_LABELS, "1")), o -> { Sys.setProp(P_LABELS, (String) o.v); refreshIcons(); });
        names.restartsStatusBar = true;   // recents keeps its own copy of the names
        p.items.add(names);
        p.items.add(new Choice(tr(R.string.load_my_icons), tr(R.string.pngs_from_ponydroidos_icons_on_your_storage),
                this::loadMyIcons));
        p.items.add(new Choice(tr(R.string.app_icon_shape), null, this::shapeOpts, o -> curOverlay(o, Sys.CAT_SHAPE),
                o -> { Sys.pickManaged(c, Sys.byCategory(ovs, Sys.CAT_SHAPE), Sys.CAT_SHAPE, (String) o.v); refresh(); }));
        p.items.add(sysInt(tr(R.string.settings_icons), "theming_settings_dashboard_icons", 0,
                new String[]{tr(R.string.t_default), tr(R.string.white_symbols), tr(R.string.accent_background), tr(R.string.plain_symbols), tr(R.string.accent_symbols)}, new int[]{0, 1, 2, 3, 4}));
        pages.add(p);

        p = new Page(tr(R.string.controls), tr(R.string.switches_tiles_and_dialogs));
        p.items.add(new Choice(tr(R.string.buttons_and_dialogs), tr(R.string.from_android_1_6_to_11_in), this::controlStyleOpts,   // K9z
                o -> idx(o, nz(Sys.sysStr(c, CONTROLS))), o -> { Sys.sysStrPut(c, CONTROLS, (String) o.v); applyControls(c); refresh(); }));
        p.items.add(berry(tr(R.string.switch_style), "berry_switch_style", "com.android.system.switch.",
                new String[]{tr(R.string.t_default), tr(R.string.material_2), tr(R.string.oneplus), tr(R.string.narrow), tr(R.string.contained), tr(R.string.retro), tr(R.string.telegram)},
                new int[]{0, 1, 2, 3, 4, 5, 6}, new String[]{null, "md2", "oneplus", "narrow", "contained", "retro", "telegram"}, this::switchPreview));
        p.items.add(berry(tr(R.string.quick_settings_tiles), "berry_qs_tile_style", "com.android.systemui.qstile.",
                new String[]{tr(R.string.t_default), tr(R.string.circle_gradient), tr(R.string.circle_trim), tr(R.string.cookie), tr(R.string.cosmos), tr(R.string.divided_circle), tr(R.string.dotted_circle), tr(R.string.dual_tone_circle),
                        tr(R.string.dual_tone_circle_trim), tr(R.string.ink), tr(R.string.inkdrop), tr(R.string.just_icons), tr(R.string.mountain), tr(R.string.neon), tr(R.string.ninja), tr(R.string.oreo), tr(R.string.oreo_circle_trim),
                        tr(R.string.oreo_squircle_trim), tr(R.string.oxygenos), tr(R.string.pokesign), tr(R.string.squaremedo), tr(R.string.squircle), tr(R.string.squircle_trim), tr(R.string.teardrop), tr(R.string.triangle), tr(R.string.wavey)},
                new int[]{0, 1, 2, 19, 20, 21, 3, 4, 5, 6, 7, 22, 8, 23, 9, 10, 11, 12, 25, 13, 14, 15, 16, 17, 24, 18},
                new String[]{null, "circlegradient", "circletrim", "cookie", "cosmos", "dividedcircle", "dottedcircle", "dualtonecircle",
                        "dualtonecircletrim", "ink", "inkdrop", "justicons", "mountain", "neonlike", "ninja", "oreo", "oreocircletrim",
                        "oreosquircletrim", "oos", "pokesign", "squaremedo", "squircle", "squircletrim", "teardrop", "triangle", "wavey"}, this::tilePreview));
        p.items.add(sysInt(tr(R.string.tile_colour), "qs_panel_bg_use_new_tint", 1, new String[]{tr(R.string.plain), tr(R.string.accent_tinted)}, new int[]{0, 1}));
        p.items.add(sysInt(tr(R.string.tile_icon_colour), "qs_panel_icons_primary_color", 0, new String[]{tr(R.string.accent), tr(R.string.primary)}, new int[]{0, 1}));
        p.items.add(berry(tr(R.string.dialog_corners), "berry_rounded_style", "com.android.system.rounded.",
                new String[]{tr(R.string.t_default), tr(R.string.square), tr(R.string.slight), tr(R.string.medium), tr(R.string.high), tr(R.string.extreme)}, new int[]{0, 1, 2, 3, 4, 5},
                new String[]{null, "none", "slight", "medium", "high", "extreme"}, this::cornerPreview));
        p.items.add(new Choice(tr(R.string.focus_highlight), tr(R.string.the_mark_on_whatever_the_d_pad),
                () -> Arrays.asList(new Opt(tr(R.string.t_on), null, "true"), new Opt(tr(R.string.t_off), null, "false")),
                o -> idx(o, focusProp("highlight", "true")), o -> setFocusProp("highlight", (String) o.v)));
        p.items.add(new Choice(tr(R.string.highlight_colour), tr(R.string.themes_set_this_too), this::focusOpts, o -> {
            if (Sys.sys(c, FOCUS_FOLLOW, 1) == 1) return 0;
            return idx(o, focusProp("color", "B3263A").replace("#", "").toUpperCase());
        }, o -> {
            if (o.v == null) { Sys.sysPut(c, FOCUS_FOLLOW, 1); focusFollowAccent(); }
            else { Sys.sysPut(c, FOCUS_FOLLOW, 0); setFocusProp("color", (String) o.v); }
        }));
        pages.add(p);

        p = new Page(tr(R.string.motion), tr(R.string.animations_that_are_part_of_the_look));
        p.items.add(sysInt(tr(R.string.screen_off_animation), "screen_off_animation", 0, new String[]{tr(R.string.fade), "CRT", tr(R.string.scale)}, new int[]{0, 1, 2}));
        p.items.add(sysInt(tr(R.string.charging_animation), "charging_animation", 1, new String[]{tr(R.string.t_off), tr(R.string.t_on)}, new int[]{0, 1}));
        p.items.add(sysInt(tr(R.string.lock_screen_charging), "lockscreen_charging_animation_style", 1,
                new String[]{tr(R.string.t_off), tr(R.string.flash), tr(R.string.battery), tr(R.string.drop), tr(R.string.explosion), tr(R.string.water)}, new int[]{0, 1, 2, 3, 4, 5}));
        pages.add(p);

        p = new Page(tr(R.string.size), tr(R.string.how_big_everything_is_on_the_screen));
        p.items.add(new Choice(tr(R.string.display_size), tr(R.string.everything_on_screen_like_settings_display_size), this::densityOpts,
                o -> idx(o, Sys.density()), o -> Sys.setDensity((Integer) o.v)));
        p.items.add(new Choice(tr(R.string.font_size), tr(R.string.text_only_on_top_of_the_display), () -> {
            List<Opt> l = new ArrayList<>();
            String[] n = {tr(R.string.small), tr(R.string.t_default), tr(R.string.large), tr(R.string.larger), tr(R.string.largest)};
            float[] v = {0.85f, 1f, 1.15f, 1.3f, 1.45f};
            for (int i = 0; i < n.length; i++) {
                Opt o = new Opt(n[i], Math.round(v[i] * 100) + "%", v[i]);
                o.view = sizeSample(v[i], 1f);   // dip text: the phone's font scale isn't in it
                l.add(o);
            }
            return l;
        }, o -> { float f = Sys.fontScale(c); for (int i = 0; i < o.size(); i++) if (Math.abs((Float) o.get(i).v - f) < 0.02f) return i; return -1; },
                o -> Sys.fontScale(c, (Float) o.v)));
        Choice sbs = new Choice(tr(R.string.status_bar_size), tr(R.string.the_bars_height_its_icons_and_clock), () -> {
            List<Opt> l = new ArrayList<>();
            int[] dp = {24, 28, 32, 36};
            Bar base = new Bar();
            for (int i = 0; i < SB_SIZES.length; i++) {
                Opt o = new Opt(SB_SIZES[i][1], SB_SIZES[i][2], SB_SIZES[i][0]);
                o.view = barPreview(base.with("size", dp[i]));
                l.add(o);
            }
            return l;
        }, o -> idx(o, sbSize()), o -> applySbSize((String) o.v));
        sbs.restartsStatusBar = true;
        p.items.add(sbs);
        p.items.add(new Choice(tr(R.string.reset_sizes), tr(R.string.back_to_the_phones_own_display_font), () -> {
            Sys.setDensity(0); Sys.fontScale(c, 1f); applySbSize("standard");
        }));
        pages.add(p);

        p = new Page(tr(R.string.shade_title), tr(R.string.shade_pony_note));   // K10j
        p.items.add(new Choice(tr(R.string.style), tr(R.string.shade_title), () -> {
            List<Opt> l = new ArrayList<>();
            Opt a = new Opt(tr(R.string.shade_pony), tr(R.string.shade_pony_note), "1"), b = new Opt(tr(R.string.android_11), tr(R.string.shade_android_note), "0");
            a.view = cx -> shot(cx, R.drawable.shadeshot_pony); b.view = cx -> shot(cx, R.drawable.shadeshot_android);
            l.add(a); l.add(b); return l;
        }, o -> "0".equals(Sys.sysStr(c, "pony_shade")) ? 1 : 0, o -> Sys.sysStrPut(c, "pony_shade", (String) o.v)));
        pages.add(p);

        p = new Page(tr(R.string.settings_app), tr(R.string.settings_app_sum));   // K10k
        p.items.add(new Choice(tr(R.string.style), tr(R.string.settings_app_sum), this::settingsStyleOpts,
                o -> idx(o, nz(Sys.sysStr(c, "pony_settings_style"))), o -> Sys.sysStrPut(c, "pony_settings_style", (String) o.v)));
        pages.add(p);

        p = new Page(tr(R.string.power_menu_and_volume), tr(R.string.the_menus_of_each_android_version));   // K9y
        p.items.add(new Choice(tr(R.string.style), tr(R.string.power_menu_and_volume_window), this::panelStyleOpts,
                o -> idx(o, nz(Sys.sysStr(c, "pony_panel_style"))), o -> Sys.sysStrPut(c, "pony_panel_style", (String) o.v)));
        pages.add(p);

        p = new Page(tr(R.string.lock_screen), tr(R.string.clock_and_what_else_shows_when_locked));
        p.items.add(new Choice(tr(R.string.lock_screen_style), tr(R.string.unlock_screen_and_pin_box_of_each), this::lockStyleOpts,
                o -> idx(o, nz(Sys.sysStr(c, "pony_lock_style"))), o -> Sys.sysStrPut(c, "pony_lock_style", (String) o.v)));   // K9w
        p.items.add(new Choice(tr(R.string.lock_screen_clock), tr(R.string.for_the_android_11_style_21_from), this::lockClockOpts, o -> idx(o, lockClock()),
                o -> setLockClock((String) o.v)));
        p.items.add(sysInt(tr(R.string.status_bar_on_the_lock_screen), "lockscreen_status_bar", 1, new String[]{tr(R.string.hidden), tr(R.string.shown)}, new int[]{0, 1}));
        p.items.add(sysInt(tr(R.string.lock_icon), "lockscreen_lock_icon", 0, new String[]{tr(R.string.hidden), tr(R.string.shown)}, new int[]{0, 1}));
        p.items.add(sysInt(tr(R.string.battery_info_while_charging), "lockscreen_battery_info", 1, new String[]{tr(R.string.hidden), tr(R.string.shown)}, new int[]{0, 1}));
        p.items.add(sysInt(tr(R.string.cover_art_filter), "lockscreen_albumart_filter", 0,
                new String[]{tr(R.string.t_none), tr(R.string.grayscale), tr(R.string.accent_tinted), tr(R.string.blur), tr(R.string.grayscale_and_blurred)}, new int[]{0, 1, 2, 3, 4}));
        pages.add(p);

        p = new Page(tr(R.string.sounds), tr(R.string.ringtone_notification_and_alarm));
        p.items.add(new Choice(tr(R.string.sound_set), tr(R.string.a_ringtone_notification_and_alarm_that_go), () -> {
            List<Opt> l = new ArrayList<>();
            for (String[] st : SOUND_SETS) if (soundUri(st[3]) != null) l.add(new Opt(st[1], st[2], st[0]));   // K10i
            return l;
        }, o -> -1, o -> applySoundSet((String) o.v)));
        p.items.add(new Choice(tr(R.string.ringtone), null, () -> soundOpts(android.media.RingtoneManager.TYPE_RINGTONE),
                o -> idx(o, soundNow(android.media.RingtoneManager.TYPE_RINGTONE)), o -> setSound(android.media.RingtoneManager.TYPE_RINGTONE, (String) o.v)));
        p.items.add(new Choice(tr(R.string.notification_sound), null, () -> soundOpts(android.media.RingtoneManager.TYPE_NOTIFICATION),
                o -> idx(o, soundNow(android.media.RingtoneManager.TYPE_NOTIFICATION)), o -> setSound(android.media.RingtoneManager.TYPE_NOTIFICATION, (String) o.v)));
        p.items.add(new Choice(tr(R.string.alarm_sound), null, () -> soundOpts(android.media.RingtoneManager.TYPE_ALARM),
                o -> idx(o, soundNow(android.media.RingtoneManager.TYPE_ALARM)), o -> setSound(android.media.RingtoneManager.TYPE_ALARM, (String) o.v)));
        Choice uis = new Choice(tr(R.string.system_sounds), tr(R.string.lock_unlock_charger_low_battery_dock_and), () -> {
            List<Opt> l = new ArrayList<>();
            for (String[] u : UI_SETS) if (!u[0].equals("kyocera") || Stock.hasSounds()) l.add(new Opt(u[1], u[2], u[0]));   // K10i
            return l;
        }, o -> idx(o, Sys.sysStr(c, "pony_ui_sounds")), o -> applyUiSounds((String) o.v));
        uis.restartsStatusBar = true;   // the lock screen reads its sounds when SystemUI starts
        p.items.add(uis);
        Choice lidc = new Choice(tr(R.string.lid_or_lock_sounds), tr(R.string.which_one_makes_the_sound_so_closing), () -> Arrays.asList(
                new Opt(tr(R.string.locking_and_unlocking), tr(R.string.the_sets_lock_and_unlock_sounds_the), "lock"),
                new Opt(tr(R.string.opening_and_closing_the_lid), tr(R.string.the_same_sounds_on_the_lid_locking), "lid")),
                o -> idx(o, lidMode()), o -> { Sys.sysStrPut(c, "pony_lid_mode", (String) o.v);
                    String set = Sys.sysStr(c, "pony_ui_sounds"); applyUiSounds(set == null ? "modern" : set); });
        lidc.restartsStatusBar = true;
        p.items.add(lidc);
        p.items.add(new Choice(tr(R.string.key_tones_and_single_sounds), tr(R.string.key_tones_and_changing_one_sound_of), () -> open("org.ponydroidos.tweaks")));
        pages.add(p);

        // K10i: Kyocera's own files, from the user's dump
        p = new Page(tr(R.string.kyocera_files), tr(R.string.stock_page_note));
        p.items.add(new Choice(tr(R.string.stock_import), tr(R.string.stock_import_note), () -> { if (c instanceof SetupActivity) ((SetupActivity) c).pickStock(); }));
        p.items.add(new Choice(tr(R.string.stock_remove), tr(R.string.stock_remove_note), () -> { if (c instanceof SetupActivity) ((SetupActivity) c).removeStock(); }));
        pages.add(p);

        // K9g: boot animation page
        p = new Page(tr(R.string.boot_and_shutdown), tr(R.string.what_the_phone_shows_and_plays_when));
        p.items.add(new Choice(tr(R.string.boot_animation), tr(R.string.next_time_the_phone_starts), () -> bootOpts(false),
                o -> idx(o, Sys.prop("persist.sys.ponydroid.bootanim", "ponydroid")), o -> Sys.setProp("persist.sys.ponydroid.bootanim", (String) o.v)));
        p.items.add(new Choice(tr(R.string.shutdown_animation), tr(R.string.when_the_phone_turns_off_or_restarts), () -> bootOpts(true),
                o -> idx(o, Sys.prop("persist.sys.ponydroid.shutdownanim", "ponydroid")), o -> Sys.setProp("persist.sys.ponydroid.shutdownanim", (String) o.v)));
        p.items.add(new Choice(tr(R.string.boot_and_shutdown_sound), tr(R.string.for_animations_that_have_one_ponydroidos_chime) /* K9l: the chime */, () -> Arrays.asList(
                new Opt(tr(R.string.t_on), null, "1"), new Opt(tr(R.string.t_off), tr(R.string.silent_starts_and_shutdowns), "0")),
                o -> idx(o, "0".equals(Sys.prop("persist.sys.bootanim.play_sound", "1")) ? "0" : "1"),
                o -> Sys.setProp("persist.sys.bootanim.play_sound", (String) o.v)));
        // K9k: the boot log on top of whichever animation, see-through or on black
        p.items.add(new Choice(tr(R.string.boot_log_on_top), tr(R.string.what_the_phone_does_while_it_starts), () -> Arrays.asList(
                new Opt(tr(R.string.t_off), null, "0"), new Opt(tr(R.string.t_on), tr(R.string.kernel_messages_and_logcat_scroll_over_the), "1")   /* K9y: logcat */),
                o -> idx(o, Sys.prop("persist.sys.ponydroid.bootlog", "0").equals("1") || "verbose".equals(Sys.prop("persist.sys.ponydroid.bootanim", "")) ? "1" : "0"),
                o -> { Sys.setProp("persist.sys.ponydroid.bootlog", (String) o.v);
                       if ("verbose".equals(Sys.prop("persist.sys.ponydroid.bootanim", ""))) Sys.setProp("persist.sys.ponydroid.bootanim", "ponydroid"); }));
        p.items.add(new Choice(tr(R.string.boot_log_background), tr(R.string.when_the_boot_log_is_on), () -> Arrays.asList(
                new Opt(tr(R.string.see_through), tr(R.string.the_animation_shows_under_the_text), "0"), new Opt(tr(R.string.solid_black), tr(R.string.only_the_log_nothing_under_it), "1")),
                o -> idx(o, Sys.prop("persist.sys.ponydroid.bootlog_opaque", "0")),
                o -> Sys.setProp("persist.sys.ponydroid.bootlog_opaque", (String) o.v)));
        pages.add(p);

        p = new Page(tr(R.string.wallpaper_and_outer_screen), tr(R.string.backgrounds_and_the_faces_on_the_lid));
        // K9r: one picker for the phone (Gallery > Wallpapers): photos, classics, Kyocera, the era homes' sets, live
        p.items.add(new Choice(tr(R.string.wallpaper), tr(R.string.your_photos_android_classics_kyocera_each_eras), () -> {
            try { c.startActivity(new Intent(Intent.ACTION_SET_WALLPAPER).setPackage("org.ponydroidos.camera")); } catch (Throwable ignored) { }
        }));
        p.items.add(new Choice(tr(R.string.outer_screen), tr(R.string.faces_fonts_and_the_led_in_outer), () -> open("org.ponydroidos.outerlab")));
        pages.add(p);
    }

    // ------------------------------------------------------------ builders
    static int idx(List<Opt> o, Object v) {
        for (int i = 0; i < o.size(); i++) { Object x = o.get(i).v; if (x == null ? v == null : x.equals(v)) return i; }
        return -1;
    }

    /** Which choice is the overlay that is on. */
    int curOverlay(List<Opt> o, String cat) { return Math.max(0, idx(o, Sys.enabledOf(ovs, Sys.byCategory(ovs, cat)))); }

    /** A row for a number in Android's settings. */
    Choice sysInt(String t, String key, int def, String[] labels, int[] vals) {
        return new Choice(t, null, () -> barOpts(key, opts(labels, vals)), o -> idx(o, Sys.sys(c, key, def)), o -> Sys.sysPut(c, key, (Integer) o.v));
    }

    /** A row for a number in Lineage's settings. */
    Choice lineageInt(String t, String key, int def, String[] labels, int[] vals) {
        return new Choice(t, null, () -> barOpts(key, opts(labels, vals)), o -> idx(o, Sys.lineage(c, key, def)), o -> Sys.lineagePut(c, key, (Integer) o.v));
    }

    /** K8j: settings that change the status bar show it, as it would look with that option. */
    List<Opt> barOpts(String key, List<Opt> l) {
        if (!BAR_KEYS.contains(key)) return l;
        Bar base = new Bar();
        for (Opt o : l) o.view = barPreview(base.with(key, o.v));
        return l;
    }

    /** Fills in the preview of a choice. */
    interface Preview { void fill(Opt o, String pkg); }

    /** crDroid "berry" style: write the number (SystemUI swaps the overlay) and switch the overlay ourselves too. */
    Choice berry(String t, String key, String prefix, String[] labels, int[] vals, String[] names, Preview pv) {
        return new Choice(t, null, () -> {
            List<Opt> l = new ArrayList<>();
            for (int i = 0; i < labels.length; i++)
                if (names[i] == null || Sys.installed(c, prefix + names[i])) {
                    Opt o = new Opt(labels[i], null, vals[i]);
                    try { if (pv != null) pv.fill(o, names[i] == null ? null : prefix + names[i]); } catch (Throwable ignored) { }
                    l.add(o);
                }
            return l;
        }, o -> idx(o, Sys.sys(c, key, 0)), o -> {
            int v = (Integer) o.v; Sys.sysPut(c, key, v);
            String pkg = null;
            for (int i = 0; i < vals.length; i++) if (vals[i] == v && names[i] != null) pkg = prefix + names[i];
            Sys.pick(Sys.byPrefix(ovs, prefix), pkg);
            refresh();
        });
    }

    /** Choices from names and numbers. */
    static List<Opt> opts(String[] labels, int[] vals) {
        List<Opt> l = new ArrayList<>();
        for (int i = 0; i < labels.length; i++) l.add(new Opt(labels[i], null, vals[i]));
        return l;
    }

    /** Choices from all overlays of a kind, each with its icons. */
    List<Opt> variantOpts(String cat, String... res) {
        List<Opt> l = new ArrayList<>();
        Opt d = new Opt(tr(R.string.android_default), null, null);
        d.icons = drawables("android", res);
        l.add(d);
        for (String s : Sys.byCategory(ovs, cat)) {
            Opt o = new Opt(Sys.label(c, s), null, s);
            o.icons = drawables(s, res);
            l.add(o);
        }
        return l;
    }

    /** The accent colours. */
    List<Opt> accentOpts() {
        List<Opt> l = new ArrayList<>();
        l.add(new Opt(tr(R.string.t_default), tr(R.string.crdroids_own), null));
        List<String> all = Sys.byCategory(ovs, Sys.CAT_ACCENT), rest = new ArrayList<>();
        for (String k : new String[]{"ponyred", "crimson", "cherry", "wine", "coral", "rose", "ink", "graphite"})
            if (all.contains("org.ponydroidos.accent." + k)) l.add(accentOpt("org.ponydroidos.accent." + k, tr(R.string.pony_palette)));
        for (String k : new String[]{"gborange", "holoblue", "lpteal", "googleblue", "youpurple"})
            if (all.contains("org.ponydroidos.accent." + k)) l.add(accentOpt("org.ponydroidos.accent." + k, tr(R.string.classic_android)));
        if (all.contains("org.ponydroidos.accent.flipyellow")) l.add(accentOpt("org.ponydroidos.accent.flipyellow", tr(R.string.flipped_accent_sum)));   // K11a
        for (String s : all) if (!s.startsWith("org.ponydroidos.")) rest.add(s);
        for (String s : rest) l.add(accentOpt(s, null));
        return l;
    }

    /** One accent colour. */
    Opt accentOpt(String pkg, String desc) {
        Opt o = new Opt(Sys.label(c, pkg), desc, pkg);
        o.swatch = color(pkg, "accent_device_default_dark", null);
        if (o.swatch == null) o.swatch = color(pkg, "accent_device_default_light", null);
        return o;
    }

    /** One status bar pack, shown as a small bar. */
    Opt packOpt(String label, String desc, String id, String pack) {
        Opt o = new Opt(label, desc, id);
        o.view = barPreview(pack);
        return o;
    }

    /** The status bar packs. */
    List<Opt> packOpts() {
        List<Opt> l = new ArrayList<>();
        Opt s = new Opt(tr(R.string.system), tr(R.string.androids_icons_with_crdroids_bar_styles), "system");
        s.view = barPreview("system");
        l.add(s);
        for (String[] p : PACKS) if (packInstalled(p[0])) l.add(packOpt(p[1], p[2], p[0], p[0]));
        return l;
    }

    /** K8j: what a preview status bar shows. Starts from the phone's current settings; each option changes one thing. */
    final class Bar implements Cloneable {
        String pack = Sys.prop(P_ICONS, "system");
        int batt = Sys.sys(c, "status_bar_battery_style", 0), pct = Sys.sys(c, "status_bar_show_battery_percent", 0);
        int pctCharging = Sys.sys(c, "status_bar_battery_text_charging", 1), bbar = Sys.sys(c, "statusbar_battery_bar", 0);
        int clock = Sys.lineage(c, "status_bar_clock", 2), secs = Sys.sys(c, "status_bar_clock_seconds", 0);
        int ampm = Sys.lineage(c, "status_bar_am_pm", 2), date = Sys.sys(c, "status_bar_clock_date_display", 0);
        int datePos = Sys.sys(c, "status_bar_clock_date_position", 0), dateCase = Sys.sys(c, "status_bar_clock_date_style", 0);
        String dateFmt = Sys.sysStr(c, "status_bar_clock_date_format");
        boolean charging; int heightDp = 30;
        /** The same bar with one thing changed, for previews. */
        Bar with(String key, Object v) {
            Bar b; try { b = (Bar) clone(); } catch (CloneNotSupportedException e) { b = this; }
            int n = v instanceof Integer ? (Integer) v : 0;
            switch (key) {
                case "pack": b.pack = (String) v; break;
                case "status_bar_battery_style": b.batt = n; break;
                case "status_bar_show_battery_percent": b.pct = n; break;
                case "status_bar_battery_text_charging": b.pctCharging = n; b.charging = true; break;
                case "statusbar_battery_bar": b.bbar = n; break;
                case "status_bar_clock": b.clock = n; break;
                case "status_bar_clock_seconds": b.secs = n; break;
                case "status_bar_am_pm": b.ampm = n; break;
                case "status_bar_clock_date_display": b.date = n; break;
                case "status_bar_clock_date_position": b.datePos = n; if (b.date == 0) b.date = 1; break;
                case "status_bar_clock_date_style": b.dateCase = n; if (b.date == 0) b.date = 1; break;
                case "status_bar_clock_date_format": b.dateFmt = (String) v; if (b.date == 0) b.date = 1; break;
                case "size": b.heightDp = Math.round(n * 1.25f); break;
            }
            return b;
        }
    }

    static final java.util.Set<String> BAR_KEYS = new java.util.HashSet<>(Arrays.asList("status_bar_battery_style",
            "status_bar_show_battery_percent", "status_bar_battery_text_charging", "statusbar_battery_bar", "status_bar_clock",
            "status_bar_clock_seconds", "status_bar_am_pm", "status_bar_clock_date_display", "status_bar_clock_date_position",
            "status_bar_clock_date_style"));

    /** A preview of a pack. */
    ViewMaker barPreview(String pack) { return barPreview(new Bar().with("pack", pack)); }

    /** K8i/K8j: a small status bar, drawn the way the pack draws it: its own bar background, original colours for packs
     *  that keep them, its battery images, and the clock, date and battery the way the settings put them. */
    ViewMaker barPreview(final Bar b) {
        final boolean sys = b.pack == null || "system".equals(b.pack);
        final String a = sys ? "android" : b.pack + ".android", u = sys ? "com.android.systemui" : b.pack + ".systemui";
        return cx -> {
            float den = cx.getResources().getDisplayMetrics().density;
            int h = Math.round(b.heightDp * den), ic = Math.round(b.heightDp * 0.63f * den), gap = Math.round(b.heightDp / 6f * den);
            float textSp = b.heightDp * 0.47f;
            boolean keep = bool(u, "pony_statusbar_keep_colors", false);
            int tone = integer(u, "pony_statusbar_tone", -1);
            final int fg = tone == 1 ? 0xFF1A1A1A : Color.WHITE;
            // K11b: on the highlighted row, text and icons turn dark, except inside something that can be clicked: this picture keeps its colours
            android.widget.LinearLayout bar = new android.widget.LinearLayout(cx) {
                @Override public boolean onTouchEvent(android.view.MotionEvent e) { return false; }   // clicks still go to the row
            };
            bar.setClickable(true);
            bar.setFocusable(false);
            bar.setGravity(android.view.Gravity.CENTER_VERTICAL);
            bar.setPadding(gap * 2, 0, gap * 2, 0);
            Drawable bg = sys ? null : drawable(u, "pony_statusbar_bg");
            if (bg == null) { GradientDrawable g = new GradientDrawable(); g.setColor(0xFF202124); bg = g; }
            bar.setBackground(bg);
            if (b.clock == 2) bar.addView(clockView(cx, b, fg, textSp, gap));
            for (String n : new String[]{"stat_sys_alarm", "stat_sys_data_bluetooth_connected", "stat_sys_ringer_vibrate"})
                for (Drawable d : firstOf(u, n)) bar.addView(icon(cx, d, keep, fg, ic, gap));
            bar.addView(new View(cx), new android.widget.LinearLayout.LayoutParams(0, 1, 1));
            if (b.clock == 1) {
                bar.addView(clockView(cx, b, fg, textSp, gap));
                bar.addView(new View(cx), new android.widget.LinearLayout.LayoutParams(0, 1, 1));
            }
            List<Drawable> right = new ArrayList<>();
            if (sys) { right.addAll(firstOf("android", "ic_signal_cellular_4_4_bar")); right.addAll(firstOf("android", "ic_wifi_signal_4")); }
            else {
                right.addAll(firstOf(u, "ic_4g_mobiledata", "ic_lte_mobiledata", "ic_3g_mobiledata", "ic_h_mobiledata"));
                right.addAll(firstOf(a, "ic_signal_cellular_4_4_bar", "ic_signal_cellular_4_5_bar"));
                right.addAll(firstOf(a, "ic_wifi_signal_4"));
            }
            for (Drawable d : right) bar.addView(icon(cx, d, keep, fg, ic, gap));
            boolean showPct = b.pct > 0 || b.batt == 4 || (b.charging && b.pctCharging == 1);
            int pctMode = b.batt == 4 ? 2 : b.pct > 0 ? b.pct : 2;
            if (showPct && pctMode == 3) bar.addView(text(cx, "93%", fg, textSp, 0, gap / 2));
            if (b.batt != 5 && b.batt != 4) {
                Drawable img = b.batt == 0 && bool(u, "pony_battery_images", false) ? drawable(u, b.charging ? "pony_battery_charge" : "pony_battery") : null;
                if (img != null) { img = img.mutate(); img.setLevel(93); bar.addView(icon(cx, img, true, fg, ic, gap)); }
                else bar.addView(batteryShape(cx, b.batt, fg, ic, gap, showPct && pctMode == 1, b.charging));
            }
            if (showPct && pctMode == 2) bar.addView(text(cx, "93%", fg, textSp, 0, gap));
            if (b.clock == 0) bar.addView(clockView(cx, b, fg, textSp, gap));
            android.widget.FrameLayout box = new android.widget.FrameLayout(cx);
            box.addView(bar, new android.widget.FrameLayout.LayoutParams(-1, h));
            if (b.bbar == 1) {
                View line = new View(cx);
                line.setBackgroundColor(attrColor(android.R.attr.colorAccent, 0xFF33B5E5));
                android.widget.FrameLayout.LayoutParams lp = new android.widget.FrameLayout.LayoutParams(0, Math.max(2, Math.round(2 * den)),
                        android.view.Gravity.BOTTOM | android.view.Gravity.START);
                box.addView(line, lp);
                box.post(() -> { lp.width = Math.round(box.getWidth() * 0.93f); line.setLayoutParams(lp); });
            }
            android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(-1, h);
            lp.topMargin = Math.round(6 * den); lp.bottomMargin = Math.round(4 * den);
            box.setLayoutParams(lp);
            return box;
        };
    }

    /** A text for the small bar. */
    android.widget.TextView text(Context cx, CharSequence s, int fg, float sp, int padL, int padR) {
        android.widget.TextView t = new android.widget.TextView(cx);
        t.setText(s);
        t.setTextColor(fg);
        t.setTextSize(TypedValue.COMPLEX_UNIT_DIP, sp);
        t.setSingleLine(true);
        t.setPadding(padL, 0, padR, 0);
        return t;
    }

    /** The clock of the small bar. */
    View clockView(Context cx, Bar b, int fg, float sp, int gap) {
        String time = b.secs == 1 ? "12:30:45" : "12:30";
        android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder(time);
        if (b.ampm != 2) {
            int st = sb.length(); sb.append(" PM");
            if (b.ampm == 1) sb.setSpan(new android.text.style.RelativeSizeSpan(0.7f), st, sb.length(), 0);
        }
        if (b.date != 0) {
            String f = b.dateFmt == null || b.dateFmt.isEmpty() ? "EEE dd" : b.dateFmt;
            String d;
            try { d = new java.text.SimpleDateFormat(f, java.util.Locale.getDefault()).format(new java.util.Date()); } catch (Throwable e) { d = tr(R.string.tue_15); }
            d = b.dateCase == 1 ? d.toLowerCase() : b.dateCase == 2 ? d.toUpperCase() : d;
            android.text.SpannableString ds = new android.text.SpannableString(d);
            if (b.date == 1) ds.setSpan(new android.text.style.RelativeSizeSpan(0.7f), 0, ds.length(), 0);
            if (b.datePos == 0) { sb.insert(0, " "); sb.insert(0, ds); } else { sb.append(" "); sb.append(ds); }
        }
        return text(cx, sb, fg, sp, gap, gap);
    }

    /** crDroid's battery styles, drawn simply: 0 portrait, 6/7 landscape, 1 circle, 2 dotted circle, 3 filled circle. */
    View batteryShape(Context cx, final int style, final int fg, int size, int gap, final boolean pctInside, final boolean charging) {
        View v = new View(cx) {
            final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            /** Draws the battery in the chosen style. */
            @Override protected void onDraw(android.graphics.Canvas cv) {
                float w = getWidth(), h = getHeight(), lvl = 0.93f;
                p.setColor(fg);
                if (style == 1 || style == 2 || style == 3) {
                    float r = Math.min(w, h) / 2f - h * 0.08f, cxp = w / 2f, cyp = h / 2f;
                    android.graphics.RectF o = new android.graphics.RectF(cxp - r, cyp - r, cxp + r, cyp + r);
                    p.setStyle(android.graphics.Paint.Style.STROKE); p.setStrokeWidth(h * 0.1f);
                    if (style == 2) p.setPathEffect(new android.graphics.DashPathEffect(new float[]{h * 0.08f, h * 0.06f}, 0));
                    p.setAlpha(80); cv.drawArc(o, 0, 360, false, p);
                    p.setAlpha(255);
                    if (style == 3) { p.setStyle(android.graphics.Paint.Style.FILL); p.setPathEffect(null); cv.drawArc(o, 270, 360 * lvl, true, p); }
                    else cv.drawArc(o, 270, 360 * lvl, false, p);
                    p.setPathEffect(null);
                    return;
                }
                boolean land = style == 6 || style == 7;
                float bw = land ? w * 0.92f : h * 0.5f, bh = land ? h * 0.5f : h * 0.86f;
                float x0 = (w - bw) / 2f, y0 = (h - bh) / 2f;
                p.setStyle(android.graphics.Paint.Style.FILL);
                p.setAlpha(80);
                cv.drawRoundRect(new android.graphics.RectF(x0, y0, x0 + bw, y0 + bh), h * 0.06f, h * 0.06f, p);
                p.setAlpha(255);
                if (land) {
                    float fw = bw * lvl;
                    if (style == 6) cv.drawRect(x0, y0, x0 + fw, y0 + bh, p); else cv.drawRect(x0 + bw - fw, y0, x0 + bw, y0 + bh, p);
                } else cv.drawRect(x0, y0 + bh * (1 - lvl), x0 + bw, y0 + bh, p);
                if (pctInside) {
                    p.setColor(fg == Color.WHITE ? 0xFF202124 : Color.WHITE);
                    p.setTextAlign(android.graphics.Paint.Align.CENTER);
                    p.setTextSize(Math.min(bw, bh) * 0.55f);
                    cv.drawText("93", w / 2f, h / 2f + p.getTextSize() * 0.35f, p);
                }
            }
        };
        boolean land = style == 6 || style == 7;
        android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(land ? Math.round(size * 1.4f) : size, size);
        lp.setMarginEnd(gap);
        v.setLayoutParams(lp);
        return v;
    }

    /** An icon for the small bar. */
    View icon(Context cx, Drawable d, boolean keep, int fg, int size, int gap) {
        android.widget.ImageView iv = new android.widget.ImageView(cx);
        Drawable dd = d.getConstantState() != null ? d.getConstantState().newDrawable().mutate() : d.mutate();
        if (d.getLevel() != 0) dd.setLevel(d.getLevel());
        boolean bitmap = dd instanceof android.graphics.drawable.BitmapDrawable || dd instanceof android.graphics.drawable.LevelListDrawable
                || dd instanceof android.graphics.drawable.AnimationDrawable;
        if (!(keep && bitmap)) dd.setTint(fg);
        iv.setImageDrawable(dd);
        iv.setAdjustViewBounds(true);
        iv.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(-2, size);
        lp.setMarginEnd(gap);
        iv.setLayoutParams(lp);
        return iv;
    }

    /** The first of these pictures that exists. */
    List<Drawable> firstOf(String pkg, String... names) {
        List<Drawable> l = new ArrayList<>();
        for (String n : names) { Drawable d = drawable(pkg, n); if (d != null) { l.add(d); break; } }
        return l;
    }

    /** A yes or no from a package. */
    boolean bool(String pkg, String name, boolean def) {
        try { Resources r = res(pkg); int id = r == null ? 0 : r.getIdentifier(name, "bool", pkg); return id == 0 ? def : r.getBoolean(id); }
        catch (Throwable e) { return def; }
    }

    /** A number from a package. */
    int integer(String pkg, String name, int def) {
        try { Resources r = res(pkg); int id = r == null ? 0 : r.getIdentifier(name, "integer", pkg); return id == 0 ? def : r.getInteger(id); }
        catch (Throwable e) { return def; }
    }

    /** The icon packs for quick settings. */
    List<Opt> iconPackOpts() {
        List<Opt> l = new ArrayList<>();
        Opt d = new Opt(tr(R.string.t_default), null, null);
        d.icons = drawables("android", "ic_qs_bluetooth", "ic_qs_airplane", "ic_qs_flashlight", "ic_qs_dnd", "ic_qs_auto_rotate");
        l.add(d);
        for (String s : Sys.byCategory(ovs, Sys.ICON_PACK_CAT + "android")) {
            String n = s.replace("com.android.theme.icon_pack.", "").replace(".android", "");
            String lab = n.equals("oos") ? tr(R.string.oxygenos) : n.equals("sam") ? tr(R.string.samsung) : n.equals("kai") ? tr(R.string.kai) : Character.toUpperCase(n.charAt(0)) + n.substring(1);
            Opt o = new Opt(lab, null, n);
            o.icons = drawables(s, "ic_qs_bluetooth", "ic_qs_airplane", "ic_qs_flashlight", "ic_qs_dnd", "ic_qs_auto_rotate");
            l.add(o);
        }
        return l;
    }

    /** The icon shapes. */
    List<Opt> shapeOpts() {
        List<Opt> l = new ArrayList<>();
        Opt d = new Opt(tr(R.string.t_default), null, null);
        d.icons = shape(string("android", "config_icon_mask"));
        l.add(d);
        for (String s : Sys.byCategory(ovs, Sys.CAT_SHAPE)) {
            Opt o = new Opt(Sys.label(c, s), null, s);
            o.icons = shape(string(s, "config_icon_mask"));
            l.add(o);
        }
        return l;
    }

    // ------------------------------------------------------------ previews
    void switchPreview(Opt o, String pkg) {
        String src = pkg == null ? "android" : pkg;
        Drawable track = drawable(src, "switch_track_material"), thumb = drawable(src, "switch_thumb_material_anim");
        if (track == null && thumb == null && pkg != null) return;
        o.view = ctx -> {
            android.widget.LinearLayout row = new android.widget.LinearLayout(ctx);
            for (boolean on : new boolean[]{false, true}) {
                Switch s = new Switch(ctx);
                Drawable tr = drawable(src, "switch_track_material"), th = drawable(src, "switch_thumb_material_anim");
                if (tr != null) s.setTrackDrawable(tr);
                if (th != null) s.setThumbDrawable(th);
                s.setChecked(on);
                s.setFocusable(false);
                s.setClickable(false);
                row.addView(s);
            }
            return row;
        };
    }

    /** Shows two quick settings tiles, one on and one off. */
    void tilePreview(Opt o, String pkg) {
        String src = pkg == null ? "com.android.systemui" : pkg;
        Drawable on = drawable(src, "ic_qs_circle"), off = drawable(src, "ic_qs_circle");
        if (on == null) return;
        int accent = attrColor(android.R.attr.colorAccent, 0xFFB3263A);
        on.mutate().setTint(accent);
        off.mutate().setTint(0x66888888);
        List<Drawable> l = new ArrayList<>();
        for (Drawable bg : new Drawable[]{on, off}) {
            Drawable ic = drawable("android", "ic_qs_flashlight");
            if (ic == null) { l.add(bg); continue; }
            ic.mutate().setTint(bg == on ? Color.WHITE : attrColor(android.R.attr.textColorPrimary, Color.GRAY));
            LayerDrawable ld = new LayerDrawable(new Drawable[]{bg, ic});
            int in = dp(8);
            ld.setLayerInset(1, in, in, in, in);
            l.add(ld);
        }
        o.icons = l;
        o.tintIcons = false;
    }

    /** Shows how round corners get. */
    void cornerPreview(Opt o, String pkg) {
        float r = dimen(pkg == null ? "android" : pkg, "config_dialogCornerRadius", pkg == null ? 8 : 0);
        GradientDrawable g = new GradientDrawable();
        g.setColor(attrColor(android.R.attr.colorBackgroundFloating, 0xFF424242));
        g.setStroke(dp(1), attrColor(android.R.attr.textColorSecondary, Color.GRAY));
        g.setCornerRadius(r);
        g.setSize(dp(56), dp(36));
        o.icons = new ArrayList<>(Arrays.asList((Drawable) g));
        o.tintIcons = false;
    }

    /** Turns the outline of a shape into a picture. */
    List<Drawable> shape(String path) {
        List<Drawable> l = new ArrayList<>();
        if (path == null) return l;
        try {
            Path p = (Path) Class.forName("android.util.PathParser").getMethod("createPathFromPathData", String.class).invoke(null, path);
            ShapeDrawable d = new ShapeDrawable(new PathShape(p, 100, 100));
            d.getPaint().setColor(attrColor(android.R.attr.colorAccent, 0xFFB3263A));
            d.setIntrinsicWidth(dp(28));
            d.setIntrinsicHeight(dp(28));
            l.add(d);
        } catch (Throwable e) { Log.w(TAG, "shape", e); }
        return l;
    }

    // ------------------------------------------------------------ resource helpers
    Resources res(String pkg) {
        try { return "android".equals(pkg) ? Resources.getSystem() : c.createPackageContext(pkg, 0).getResources(); }
        catch (Throwable e) { return null; }
    }

    /** A picture from a package, or null. */
    Drawable drawable(String pkg, String name) {
        try {
            Resources r = res(pkg); if (r == null) return null;
            int id = r.getIdentifier(name, "drawable", pkg);
            return id == 0 ? null : r.getDrawable(id, c.getTheme());
        } catch (Throwable e) { return null; }
    }

    /** Several of them, leaving out what isn't there. */
    List<Drawable> drawables(String pkg, String... names) {
        List<Drawable> l = new ArrayList<>();
        for (String n : names) { Drawable d = drawable(pkg, n); if (d != null) l.add(d); }
        return l;
    }

    /** A colour from a package. */
    Integer color(String pkg, String name, Integer def) {
        try {
            Resources r = res(pkg); if (r == null) return def;
            int id = r.getIdentifier(name, "color", pkg);
            return id == 0 ? def : r.getColor(id, null);
        } catch (Throwable e) { return def; }
    }

    /** A text from a package. */
    String string(String pkg, String name) {
        try {
            Resources r = res(pkg); if (r == null) return null;
            int id = r.getIdentifier(name, "string", pkg);
            return id == 0 ? null : r.getString(id);
        } catch (Throwable e) { return null; }
    }

    /** A size from a package. */
    float dimen(String pkg, String name, float defDp) {
        try {
            Resources r = res(pkg);
            int id = r == null ? 0 : r.getIdentifier(name, "dimen", pkg);
            if (id != 0) return r.getDimension(id);
        } catch (Throwable ignored) { }
        return dp((int) defDp);
    }

    /** A colour of the theme. */
    int attrColor(int attr, int def) {
        TypedValue tv = new TypedValue();
        if (!c.getTheme().resolveAttribute(attr, tv, true)) return def;
        try { return tv.resourceId != 0 ? c.getColorStateList(tv.resourceId).getDefaultColor() : tv.data; }
        catch (Throwable e) { return tv.data; }
    }

    /** Screen pixels for a size that is the same on every screen. */
    int dp(int v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    /** A font from a file. */
    Typeface face(String path) {
        try { if (new File(path).exists()) return Typeface.createFromFile(path); } catch (Throwable ignored) { }
        return Typeface.DEFAULT;
    }

    // ------------------------------------------------------------ appliers
    boolean packInstalled(String id) { return Sys.installed(c, id + ".android") || Sys.installed(c, id + ".systemui"); }

    /** Switches the status bar pack. */
    void applyPack(String id) {
        try {
            // only touch packs that are actually on: each overlay switch makes every app reload its resources
            for (Sys.Ov o : ovs)
                if (o.enabled && o.pkg.startsWith("org.ponydroidos.icons.") && !o.pkg.startsWith(id + ".")) Sys.setEnabled(o.pkg, false);
            if (!"system".equals(id)) {
                Sys.pickManaged(c, Sys.byCategory(ovs, Sys.CAT_SIGNAL), Sys.CAT_SIGNAL, null);
                Sys.pickManaged(c, Sys.byCategory(ovs, Sys.CAT_WIFI), Sys.CAT_WIFI, null);
                for (String sfx : new String[]{".android", ".systemui"})
                    if (Sys.installed(c, id + sfx)) { Sys.setEnabled(id + sfx, true); Sys.toTop(id + sfx); }
            }
            Sys.setProp(P_ICONS, id);
            refresh();
            applySbSize(sbSize());   // classic packs use the classic flavour of the size
        } catch (Throwable e) { Log.e(TAG, "icon pack " + id, e); }
    }

    /** K8k: app icon packs, previewed with a row of their own icons. Only packs the ROM carries are listed. */
    List<Opt> appIconOpts() {
        List<Opt> l = new ArrayList<>();
        Opt s = new Opt(tr(R.string.system), tr(R.string.each_apps_own_icon), "system");
        s.icons = new ArrayList<>();
        for (String pkg : APPICON_PREVIEW) {
            try {   // straight from the app's resources, so the preview is right while a pack is on
                android.content.pm.ApplicationInfo ai = c.getPackageManager().getApplicationInfo(pkg, 0);
                s.icons.add(c.getPackageManager().getResourcesForApplication(ai).getDrawable(ai.icon, null));
            } catch (Throwable ignored) { }
        }
        s.tintIcons = false;
        l.add(s);
        for (String[] p : PACKS) {
            String id = p[0].replace("org.ponydroidos.icons.", "");
            String dir = new File(APPICONS + id).isDirectory() ? APPICONS : "/data/ponyicons/";   // K10h: a pack only the user has (ripped from their own dump)
            if (!new File(dir + id).isDirectory()) continue;
            Opt o = new Opt(p[1], "kyf42".equals(id) ? tr(R.string.the_stock_menu_icons)   // K8k: kyf42 app icons
                    : id.startsWith("garakei") ? tr(R.string.ponydroidos_pixel_art)   // K8r: Garakei app icons
                    : "android32".equals(id) ? tr(R.string.from_aosp_holo_as_on_4_0) : tr(R.string.from_aosp), id);
            o.icons = new ArrayList<>();
            for (String pkg : APPICON_PREVIEW) {
                android.graphics.Bitmap b = android.graphics.BitmapFactory.decodeFile(dir + id + "/" + pkg + ".png");
                if (b != null) o.icons.add(new android.graphics.drawable.BitmapDrawable(c.getResources(), b));
            }
            o.tintIcons = false;
            l.add(o);
        }
        Opt flip = new Opt(tr(R.string.flipped), tr(R.string.flipped_icons_sum), FlipLook.ID);   // K11a
        flip.icons = new ArrayList<>();
        for (String pkg : APPICON_PREVIEW) flip.icons.add(new android.graphics.drawable.BitmapDrawable(c.getResources(), FlipLook.icon(pkg, accentNow(), 72)));
        flip.tintIcons = false;
        l.add(flip);
        // K10d: installed third-party icon packs (IconPacks: copied once into /data/ponyicons/x_<pack>/ when picked)
        for (java.util.Map.Entry<String, String> e : IconPacks.installed(c).entrySet()) {
            Opt o = new Opt(e.getValue(), tr(R.string.icon_pack_app_apps_it_covers_get),
                    IconPacks.id(e.getKey()));
            o.icons = IconPacks.preview(c, e.getKey(), APPICON_PREVIEW);
            o.tintIcons = false;
            sXPacks.put(IconPacks.id(e.getKey()), e.getKey());
            l.add(o);
        }
        return l;
    }
    static final java.util.Map<String, String> sXPacks = new java.util.concurrent.ConcurrentHashMap<>();   // K10d: id -> package

    /** K8l: the pack's names (labels.txt), as the framework reads them. */
    java.util.Map<String, String> packNames(String pack) {
        java.util.Map<String, String> m = new java.util.HashMap<>();
        try (java.io.BufferedReader r = new java.io.BufferedReader(new java.io.FileReader(APPICONS + pack + "/labels.txt"))) {
            for (String line; (line = r.readLine()) != null; ) {
                int eq = line.indexOf('=');
                if (!line.startsWith("#") && eq > 0) m.put(line.substring(0, eq).trim(), line.substring(eq + 1).trim());
            }
        } catch (Throwable ignored) { }
        return m;
    }

    /** K8l: an app's own name, straight from its resources (loadLabel would already give the era name). */
    String ownName(String pkg) {
        try {
            android.content.pm.ApplicationInfo ai = c.getPackageManager().getApplicationInfo(pkg, 0);
            if (ai.nonLocalizedLabel != null) return ai.nonLocalizedLabel.toString();
            return c.getPackageManager().getResourcesForApplication(ai).getText(ai.labelRes).toString();
        } catch (Throwable e) { return pkg; }
    }

    /** K8l: up to three of the current pack's icons with their names underneath, era names or the apps' own. */
    ViewMaker namesPreview(final boolean era) {
        return cx -> {
            String pack = Sys.prop(P_APPICONS, "system");
            java.util.Map<String, String> m = packNames(pack);
            List<String> show = new ArrayList<>();
            for (String pkg : NAME_PREVIEW) if (m.containsKey(pkg) && show.size() < 3) show.add(pkg);
            for (String pkg : NAME_PREVIEW) if (!show.contains(pkg) && show.size() < 3) show.add(pkg);
            android.widget.LinearLayout row = new android.widget.LinearLayout(cx);
            row.setOrientation(android.widget.LinearLayout.HORIZONTAL);
            for (String pkg : show) {
                android.widget.LinearLayout cell = new android.widget.LinearLayout(cx);
                cell.setOrientation(android.widget.LinearLayout.VERTICAL);
                cell.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
                cell.setPadding(dp(4), dp(2), dp(4), dp(2));
                android.widget.ImageView iv = new android.widget.ImageView(cx);
                android.graphics.Bitmap b = android.graphics.BitmapFactory.decodeFile(APPICONS + pack + "/" + pkg + ".png");
                try {
                    iv.setImageDrawable(b != null ? new android.graphics.drawable.BitmapDrawable(cx.getResources(), b)
                            : cx.getPackageManager().getApplicationIcon(pkg));
                } catch (Throwable e) { iv.setImageDrawable(cx.getDrawable(android.R.drawable.sym_def_app_icon)); }
                cell.addView(iv, new android.widget.LinearLayout.LayoutParams(dp(36), dp(36)));
                android.widget.TextView tv = new android.widget.TextView(cx);
                tv.setText(era && m.containsKey(pkg) ? m.get(pkg) : ownName(pkg));
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
                tv.setSingleLine(true);
                tv.setGravity(android.view.Gravity.CENTER);
                cell.addView(tv, new android.widget.LinearLayout.LayoutParams(dp(72), -2));
                row.addView(cell);
            }
            return row;
        };
    }

    /** The choices for era app names. */
    List<Opt> nameOpts() {
        List<Opt> l = new ArrayList<>();
        String pack = Sys.prop(P_APPICONS, "system");
        boolean sys = "system".equals(pack) || !appIconsInstalled(pack);
        Opt on = new Opt(tr(R.string.t_on), sys ? tr(R.string.works_with_an_app_icon_pack_on) : tr(R.string.like_alarm_clock_on_1_6_or), "1");
        on.view = namesPreview(true);
        l.add(on);
        Opt off = new Opt(tr(R.string.t_off), tr(R.string.apps_keep_their_own_names), "0");
        off.view = namesPreview(false);
        l.add(off);
        return l;
    }

    /** K8m: a theme as a small phone: its status bar, then its app icons over a slice of its wallpaper, then its accent. */
    ViewMaker themePreview(final Object[] t) {
        final String pack = (String) t[4];
        final ViewMaker bar = barPreview(pack);
        return cx -> {
            android.widget.LinearLayout v = new android.widget.LinearLayout(cx);
            v.setOrientation(android.widget.LinearLayout.VERTICAL);
            View top = bar.make(cx);
            final boolean flip = FlipLook.ID.equals(t[8]);   // K11a: its bar takes the accent, its icons and wallpaper are drawn
            Integer own = flip ? color("org.ponydroidos.accent." + t[5], "accent_device_default_dark", null) : null;
            final int ac = own == null ? accentNow() : own;
            if (flip) {
                android.graphics.Paint q = new android.graphics.Paint();
                q.setColorFilter(new android.graphics.PorterDuffColorFilter(ac, android.graphics.PorterDuff.Mode.SRC_IN));
                ((android.view.ViewGroup) top).getChildAt(0).setBackground(null);
                top.setLayerType(View.LAYER_TYPE_HARDWARE, q);
                android.widget.FrameLayout black = new android.widget.FrameLayout(cx);
                black.setBackgroundColor(0xFF000000);
                black.addView(top);
                top = black;
            }
            v.addView(top);
            android.widget.LinearLayout row = new android.widget.LinearLayout(cx);
            row.setOrientation(android.widget.LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.setPadding(dp(6), dp(4), dp(6), dp(4));
            File wf = t[8] == null ? null : new File(WALLS + t[8]);
            if (flip) row.setBackground(new android.graphics.drawable.BitmapDrawable(cx.getResources(), android.graphics.Bitmap.createBitmap(FlipLook.wall(ac, 240, 427), 0, 170, 240, 48)));
            else if (wf != null && wf.exists()) row.setBackground(thumb(wf)); else row.setBackgroundColor(0xFF202124);
            String ap = "system".equals(pack) ? "system" : pack.replace("org.ponydroidos.icons.", "");
            boolean hasPack = !"system".equals(ap) && appIconsInstalled(ap);
            for (String pkg : APPICON_PREVIEW) {
                android.widget.ImageView iv = new android.widget.ImageView(cx);
                android.graphics.Bitmap b = flip ? FlipLook.icon(pkg, ac, 72) : hasPack ? previewIcon(APPICONS + ap + "/" + pkg + ".png") : null;   // K8o: cached
                Drawable d = b != null ? new android.graphics.drawable.BitmapDrawable(cx.getResources(), b) : ownIcon(pkg);
                if (d == null) continue;
                iv.setImageDrawable(d);
                android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(dp(28), dp(28));
                lp.setMarginEnd(dp(4));
                row.addView(iv, lp);
            }
            Integer sw = t[5] == null ? null : color("org.ponydroidos.accent." + t[5], "accent_device_default_dark", null);
            if (sw != null) {
                View dot = new View(cx);
                GradientDrawable g = new GradientDrawable();
                g.setShape(GradientDrawable.OVAL);
                g.setColor(sw);
                g.setStroke(dp(1), 0xFFFFFFFF);
                dot.setBackground(g);
                android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(dp(14), dp(14));
                lp.setMarginStart(dp(4));
                row.addView(dot, lp);
            }
            v.addView(row);
            return v;
        };
    }

    /** K8o: icons decoded once for the theme previews. */
    private static final java.util.HashMap<String, android.graphics.Bitmap> sPreviewIcons = new java.util.HashMap<>();
    /** An icon for a preview, kept so scrolling stays smooth. */
    static synchronized android.graphics.Bitmap previewIcon(String path) {
        if (!sPreviewIcons.containsKey(path)) sPreviewIcons.put(path, android.graphics.BitmapFactory.decodeFile(path));
        return sPreviewIcons.get(path);
    }

    /** K8m: an app's own icon, straight from its resources (loadIcon would already give the pack's). */
    Drawable ownIcon(String pkg) {
        try {
            android.content.pm.ApplicationInfo ai = c.getPackageManager().getApplicationInfo(pkg, 0);
            return c.getPackageManager().getResourcesForApplication(ai).getDrawable(ai.icon, null);
        } catch (Throwable e) { return null; }
    }

    /** K8k2: previews: generic icons when off, the current pack's Browser, Music and Gallery when on. */
    List<Opt> roleOpts() {
        List<Opt> l = new ArrayList<>();
        Opt off = new Opt(tr(R.string.t_off), tr(R.string.other_apps_keep_their_own_icons), "0");
        off.icons = new ArrayList<>();
        for (int i = 0; i < 3; i++) off.icons.add(c.getDrawable(android.R.drawable.sym_def_app_icon));
        off.tintIcons = false;
        l.add(off);
        String pack = Sys.prop(P_APPICONS, "system");
        boolean sys = "system".equals(pack) || !appIconsInstalled(pack);
        final String from = pack.startsWith("x_") ? IconPacks.DIR : APPICONS;   // K11a
        Opt on = new Opt(tr(R.string.t_on), sys ? tr(R.string.works_with_an_app_icon_pack_on) : tr(R.string.two_browsers_will_share_the_browser_icon), "1");
        on.icons = new ArrayList<>();
        for (String pkg : new String[]{"org.lineageos.jelly", "org.ponydroidos.music", "com.android.gallery3d"}) {
            android.graphics.Bitmap b = sys ? null : android.graphics.BitmapFactory.decodeFile(from + pack + "/" + pkg + ".png");
            on.icons.add(b != null ? new android.graphics.drawable.BitmapDrawable(c.getResources(), b) : c.getDrawable(android.R.drawable.sym_def_app_icon));
        }
        on.tintIcons = false;
        l.add(on);
        return l;
    }

    /** K8k2: init copies the user's PNGs (ponyicons.sh, as root, so Kisekae needs no storage access), then we redraw. */
    void loadMyIcons() {
        Sys.setProp("sys.pony.icons.import", "1");
        final android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
        new Thread(() -> {
            String r = "";
            for (int i = 0; i < 100 && !(r = Sys.prop("sys.pony.icons.import", "")).startsWith("done:"); i++) {
                try { Thread.sleep(100); } catch (InterruptedException ignored) { }
            }
            final String n = r.startsWith("done:") ? r.substring(5) : null;
            h.post(() -> {
                if (n != null) refreshIcons();
                android.widget.Toast.makeText(c, n == null ? tr(R.string.couldnt_load_your_icons) : tr(R.string.loaded_of_your_icons, n),
                        android.widget.Toast.LENGTH_SHORT).show();
            });
        }).start();
    }

    /** Whether we have app icons for this pack. */
    boolean appIconsInstalled(String id) {
        return id != null && (new File(APPICONS + id).isDirectory()
                || (id.startsWith("x_") && new File(IconPacks.DIR + id).isDirectory()));   // K10d
    }

    /** K8k: the framework reads the property, Launcher3 keys its icon cache on the setting; the launcher restarts. */
    void applyAppIcons(String id) {
        if (FlipLook.ID.equals(id)) {   // K11a: drawn in the accent of this moment
            if (!FlipLook.icons(accentNow())) return;
            Sys.setProp(P_APPICONS, id);
            refreshIcons();
            return;
        }
        if (id != null && id.startsWith("x_")) {   // K10d: (re)copy the pack's icons, so apps installed since get theirs too
            String pkg = sXPacks.get(id);
            int n = pkg == null ? 0 : IconPacks.extract(c, pkg);
            if (n == 0 && !appIconsInstalled(id)) return;
            Sys.setProp(P_APPICONS, id);
            refreshIcons();
            return;
        }
        if (id == null || !appIconsInstalled(id)) id = "system";
        if (id.equals(Sys.prop(P_APPICONS, "system"))) return;
        Sys.setProp(P_APPICONS, id);
        refreshIcons();
    }

    /** What the home screen compares to know whether its icons are still right. */
    static String iconStamp() { return Sys.prop(P_APPICONS, "system") + "|" + Sys.prop(P_ROLES, "0") + "|" + Sys.prop(P_LABELS, "1") + "|" + System.currentTimeMillis(); }

    /** K8k2: Launcher3 keys its icon cache on pony_app_icons, so any change here redraws every icon; then it restarts. */
    void refreshIcons() {
        Sys.sysStrPut(c, "pony_app_icons", iconStamp());   // K8l: names are cached with the icons
        try {
            Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            android.content.pm.ResolveInfo ri = c.getPackageManager().resolveActivity(home, 0);
            if (ri != null && ri.activityInfo != null && !"android".equals(ri.activityInfo.packageName)) {
                Object am = c.getSystemService(Context.ACTIVITY_SERVICE);
                am.getClass().getMethod("forceStopPackage", String.class).invoke(am, ri.activityInfo.packageName);
            }
        } catch (Throwable e) { Log.e(TAG, "launcher restart", e); }
    }

    /** Switches the quick settings icons, which come in one overlay for each part of the system. */
    void applyIconPack(String name) {
        for (String t : Sys.ICON_PACK_TARGETS) {
            String cat = Sys.ICON_PACK_CAT + t;
            String pkg = name == null ? null : "com.android.theme.icon_pack." + name + "." + t;
            if (pkg != null && !Sys.installed(c, pkg)) pkg = null;
            Sys.pickManaged(c, Sys.byCategory(ovs, cat), cat, pkg);
        }
        refresh();
    }

    /** Built-in fonts plus every crDroid font the build turned into a whole-system font (pony-fonts.list). */
    static List<String[]> allFonts() {
        List<String[]> l = new ArrayList<>(Arrays.asList(FONTS));
        try (java.io.BufferedReader r = new java.io.BufferedReader(new java.io.FileReader("/system/etc/pony-fonts.list"))) {
            for (String line; (line = r.readLine()) != null; ) {
                String[] f = line.split("\\|");
                if (f.length == 4) l.add(f);
            }
        } catch (Throwable ignored) { }
        return l;
    }

    /** Sets the font. It is loaded when the phone starts, so it needs a restart. */
    void setFont(String id) {
        Sys.setProp(P_FONT, id);
        if (!"roboto".equals(id)) { Sys.pickManaged(c, Sys.byCategory(ovs, Sys.CAT_FONT), Sys.CAT_FONT, null); refresh(); }
    }

    /** K9r: a theme comes with its wallpaper; ask before replacing the one the user picked. */
    void askThemeWallpaper(final String file, String themeName) {
        // K9u: applyTheme runs on a background thread; a dialog has to be built on the main one
        // K9z: a theme that also switches light / dark recreates this screen and took the question with it: the new screen asks again
        sAsk = new String[]{file, themeName};
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(this::askPending, 600);
    }

    private static volatile String[] sAsk;
    private static java.lang.ref.WeakReference<Context> sAskedBy;
    /** Shows the wallpaper question that is still open, once per screen. */
    void askPending() {
        final String[] q = sAsk;
        if (q == null || (sAskedBy != null && sAskedBy.get() == c)) return;
        if (c instanceof android.app.Activity && (((android.app.Activity) c).isDestroyed() || ((android.app.Activity) c).isFinishing())) return;
        sAskedBy = new java.lang.ref.WeakReference<>(c);
        final String file = q[0], themeName = q[1];
        {
            try {
                new android.app.AlertDialog.Builder(c).setTitle(tr(R.string.wallpaper))
                        .setMessage(tr(R.string.comes_with_its_own_wallpaper_use_it, themeName))
                        .setPositiveButton(tr(R.string.use_the_themes), (d, w) -> { sAsk = null; sAskedBy = null; setWallpaper(file); })
                        .setNegativeButton(tr(R.string.keep_mine), (d, w) -> { sAsk = null; sAskedBy = null; })
                        .setOnCancelListener(d -> { sAsk = null; sAskedBy = null; }).show();
            } catch (Throwable e) { Log.e(TAG, "wallpaper question", e); }
        }
    }

    /** Sets the wallpaper, away from the screen. */
    void setWallpaper(String file) {
        if (FlipLook.ID.equals(file)) { new Thread(() -> FlipLook.setWall(c, accentNow())).start(); return; }   // K11a
        final File f = new File(WALLS + file);
        new Thread(() -> {
            try (java.io.FileInputStream in = new java.io.FileInputStream(f)) {
                android.app.WallpaperManager.getInstance(c).setStream(in);
            } catch (Throwable e) { Log.e(TAG, "wallpaper " + file, e); }
        }).start();
    }

    /** A small version of a picture; the whole one wouldn't fit in memory many times. */
    Drawable thumb(File f) {
        try {
            android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
            o.inSampleSize = 8;
            android.graphics.Bitmap b = android.graphics.BitmapFactory.decodeFile(f.getPath(), o);
            int h = dp(48), w = Math.max(1, b.getWidth() * h / Math.max(1, b.getHeight()));
            return new android.graphics.drawable.BitmapDrawable(c.getResources(), android.graphics.Bitmap.createScaledBitmap(b, w, h, true));
        } catch (Throwable e) { return new GradientDrawable(); }
    }

    /** K11g: a phone that starts in Flipped by default and has no drawn icons yet. Once they are there this is over. */
    static boolean wantsFirstLook(Context c) { return "flipped".equals(Sys.sysStr(c, "pony_theme")) && Sys.sysStr(c, "pony_app_icons") == null; }

    /** K11g: the parts of the Flipped theme that can't be built-in defaults. Runs behind the first setup, so it restarts nothing. */
    void firstLook() {
        if (!wantsFirstLook(c)) return;   // another theme was picked meanwhile
        String accent = "org.ponydroidos.accent.flipyellow";
        if (Sys.installed(c, accent)) Sys.pickManaged(c, Sys.byCategory(ovs, Sys.CAT_ACCENT), Sys.CAT_ACCENT, accent);   // into SystemUI's list, or the next change there drops it
        refresh();
        Sys.lineagePut(c, "status_bar_clock", 0);
        if (Sys.sys(c, "pony_flip_wall", -1) < 0) FlipLook.setWall(c, accentNow());   // never twice: by then it may be a photo
        applySoundSet(THEME_SOUNDS.get("flipped"));
        applyUiSounds(THEME_UI.get("flipped"));
        if (!FlipLook.icons(accentNow()) || !wantsFirstLook(c)) return;   // no icons: the next start tries again
        Sys.setProp(P_APPICONS, FlipLook.ID);
        Sys.sysStrPut(c, "pony_app_icons", iconStamp());
    }

    /** Uses a whole theme: font, icons, colours, sounds, home screen and the rest. */
    void applyTheme(String id) {
        Object[] t = null;
        for (Object[] x : THEMES) if (x[0].equals(id)) t = x;
        if (t == null) return;
        Sys.sysStrPut(c, "pony_theme", id);   // K9g
        homeForTheme(id);
        setFont((String) t[3]);
        String pack = (String) t[4];
        applyPack(packInstalled(pack) ? pack : "system");
        if (!FlipLook.ID.equals(t[8])) applyAppIcons(pack.replace("org.ponydroidos.icons.", ""));   // K8k: the theme's own era app icons, else the apps' own
        String accent = t[5] == null ? null : "org.ponydroidos.accent." + t[5];
        if (accent != null && !Sys.installed(c, accent)) accent = null;
        Sys.pickManaged(c, Sys.byCategory(ovs, Sys.CAT_ACCENT), Sys.CAT_ACCENT, accent);
        applyControls(c);   // K9z: after the accent, it decides the colours
        refresh();
        Sys.sysPut(c, FOCUS_FOLLOW, 1);
        focusFollowAccent();
        if (t[8] == null && FlipLook.wallOn(c)) FlipLook.clearWall(c);   // K11g: the yellow one is ours, not a picture someone picked
        flipFollowAccent(FlipLook.ID.equals(t[8]));   // K11a: after the accent, because its icons take it
        String set = THEME_SOUNDS.get(id);
        if (set != null) applySoundSet(set);
        String ui = THEME_UI.get(id);
        if (ui != null) applyUiSounds(ui);
        Sys.sysPut(c, "lockscreen_lock_icon", 0);   // K8k: hidden in every theme, Lock screen > Lock icon turns it on
        Sys.lineagePut(c, "status_bar_clock", (Integer) t[6]);
        if ((Integer) t[7] > 0) Sys.nightMode(c, (Integer) t[7]);
        if (t[8] != null && (FlipLook.ID.equals(t[8]) || new File(WALLS + t[8]).exists())) askThemeWallpaper((String) t[8], (String) t[1]);   // K9r: asks
        Sys.sysPut(c, "screen_off_animation", (Integer) t[9]);
        Sys.sysPut(c, "status_bar_battery_style", 0);
        applyVal(find(tr(R.string.switch_style)), (Integer) t[10]);
        applyVal(find(tr(R.string.quick_settings_tiles)), (Integer) t[11]);
        refresh();
        freshApps();
    }

    /** K11b: our apps waiting in the background still hold the old colours. They are ended once the new ones are in, and start fresh. */
    void freshApps() {
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> new Thread(() -> {
            try {
                android.app.ActivityManager am = (android.app.ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
                for (android.content.pm.ApplicationInfo a : c.getPackageManager().getInstalledApplications(0))
                    if (a.packageName.startsWith("org.ponydroidos.") && !a.packageName.contains(".launcher.") && !a.packageName.equals(c.getPackageName()))
                        am.killBackgroundProcesses(a.packageName);   // whatever is playing, recording or on screen stays
            } catch (Throwable e) { Log.w(TAG, "fresh apps", e); }
        }).start(), 2500);
    }

    // ------------------------------------------------------------ boot animations (K9g)
    static final String BOOTS = "/product/media/bootanimations/";
    /** The start and shutdown animations. */
    List<Opt> bootOpts(boolean shutdown) {
        String[][] all = {
                {"ponydroid", tr(R.string.ponydroid), tr(R.string.the_silhouette_and_the_name), shutdown ? "ponydroid-shutdown.zip" : "ponydroid.zip"},
                {"handshake", tr(R.string.handshake), tr(R.string.a_hand_shakes_a_foot_then_the), shutdown ? "handshake-shutdown.zip" : "handshake.zip"},
                {"kyocera", tr(R.string.kyocera), tr(R.string.the_phones_own), shutdown ? "kyocera-shutdown.zip" : "kyocera.zip"},
                {"crdroid", tr(R.string.crdroid), tr(R.string.crdroids), "/product/media/bootanimation.zip"},
                {"android", tr(R.string.plain_android), tr(R.string.the_shining_android_letters), null}};   // K9k: the boot log is a switch now
        List<Opt> l = new ArrayList<>();
        for (String[] b : all) {
            if (shutdown && b[0].equals("crdroid")) continue;
            String z = b[3] == null ? null : (b[3].startsWith("/") ? b[3] : BOOTS + b[3]);
            if (b[0].equals("kyocera") && !new File(z).exists()) z = Stock.BOOT + b[3];   // K10i
            final String zip = z;
            if (zip != null && !new File(zip).exists()) continue;
            Opt o = new Opt(b[1], b[2], b[0]);
            if (zip != null) o.view = cx -> {
                android.widget.ImageView iv = new android.widget.ImageView(cx);
                iv.setImageBitmap(bootThumb(zip));
                iv.setAdjustViewBounds(true);
                iv.setLayoutParams(new android.widget.LinearLayout.LayoutParams(-2, dp(120)));
                return iv;
            };
            l.add(o);
        }
        return l;
    }

    /** A preview frame from a boot animation zip: the last frame of its first part (where the picture has settled). */
    android.graphics.Bitmap bootThumb(String zip) {
        try (java.util.zip.ZipFile z = new java.util.zip.ZipFile(zip)) {
            String bestPart = null, bestName = null;
            for (java.util.Enumeration<? extends java.util.zip.ZipEntry> e = z.entries(); e.hasMoreElements(); ) {
                String n = e.nextElement().getName();
                if (!(n.endsWith(".png") || n.endsWith(".jpg")) || !n.contains("/")) continue;
                String part = n.substring(0, n.indexOf('/'));
                if (bestPart == null || part.compareTo(bestPart) < 0) { bestPart = part; bestName = n; }
                else if (part.equals(bestPart) && n.compareTo(bestName) > 0) bestName = n;
            }
            if (bestName == null) return null;
            android.graphics.BitmapFactory.Options op = new android.graphics.BitmapFactory.Options(); op.inSampleSize = 4;
            try (java.io.InputStream in = z.getInputStream(z.getEntry(bestName))) {
                return android.graphics.BitmapFactory.decodeStream(in, null, op);
            }
        } catch (Throwable t) { return null; }
    }

    // ------------------------------------------------------------ home app (K9g)
    static final String[][] HOMES = {
            {"", tr(R.string.follow_the_theme), tr(R.string.each_android_theme_gets_the_home_of)},   // K9h
            {"com.android.launcher3", tr(R.string.standard_home), tr(R.string.android_11s_home_our_keypad_version)},
            {"org.ponydroidos.launcher.nougat", tr(R.string.home_7_1_nougat), tr(R.string.the_android_7_home)},
            {"org.ponydroidos.launcher.lollipop", tr(R.string.home_5_1_lollipop), tr(R.string.the_android_5_and_6_home)},
            {"org.ponydroidos.launcher.kitkat", tr(R.string.home_4_4_kitkat), tr(R.string.the_android_4_4_home)},
            {"org.ponydroidos.launcher.ics", tr(R.string.home_4_0_ice_cream_sandwich), tr(R.string.the_android_3_x_and_4_0)},
            {"org.ponydroidos.launcher.gingerbread", tr(R.string.home_2_3_gingerbread), tr(R.string.the_android_2_x_home)},
            {"org.ponydroidos.launcher.donut", tr(R.string.home_1_6_donut), tr(R.string.the_android_1_x_home)},
    };
    /** "" instead of nothing. */
    static String nz(String s) { return s == null ? "" : s; }

    /** Picks the home screen: the one that was chosen, or the one of the theme's time. */
    void homeForTheme(String theme) {
        String pkg = nz(Sys.sysStr(c, "pony_home"));
        if (pkg.isEmpty()) {   // K9h: the home of the theme's era
            String era = "a16".equals(theme) ? "donut" : Arrays.asList("a22", "a23").contains(theme) ? "gingerbread"
                    : Arrays.asList("a32", "a40").contains(theme) ? "ics" : "a44".equals(theme) ? "kitkat"
                    : "a51".equals(theme) ? "lollipop" : "a71".equals(theme) ? "nougat" : null;
            pkg = era == null ? "com.android.launcher3" : "org.ponydroidos.launcher." + era;
        }
        if (!Sys.installed(c, pkg)) pkg = "com.android.launcher3";
        setHome(pkg);
    }

    /** The HOME role (what the Home key opens), through RoleManager (system API; Kisekae runs as system). */
    void setHome(final String pkg) {
        try {
            Object rm = c.getSystemService("role");
            rm.getClass().getMethod("addRoleHolderAsUser", String.class, String.class, int.class, android.os.UserHandle.class,
                    java.util.concurrent.Executor.class, java.util.function.Consumer.class)
                    .invoke(rm, "android.app.role.HOME", pkg, 0, android.os.Process.myUserHandle(), c.getMainExecutor(),
                            (java.util.function.Consumer<Boolean>) ok -> Log.i("PonyHome", "home " + pkg + ": " + ok));
        } catch (Throwable e) { Log.e("PonyHome", "home " + pkg, e); }
    }

    // ------------------------------------------------------------ focus highlight (framework patch, round 1/K3a)
    static final String FOCUS_FOLLOW = "pony_focus_follow_accent";

    /** A setting for the highlight, also under its older name. */
    static String focusProp(String name, String def) {
        String v = Sys.prop("persist.sys.ponydroidos.focus_" + name, "");
        if (v.isEmpty()) v = Sys.prop("persist.sys.ponydroid.focus_" + name, "");
        return v.isEmpty() ? def : v;
    }

    /** Changes a setting for the highlight and tells running apps. */
    static void setFocusProp(String name, String v) {
        Sys.setProp("persist.sys.ponydroidos.focus_" + name, v);
        try { Class.forName("android.os.SystemProperties").getMethod("reportSyspropChanged").invoke(null); } catch (Throwable ignored) { }
    }

    /** The colours for the highlight. */
    List<Opt> focusOpts() {
        List<Opt> l = new ArrayList<>();
        Opt m = new Opt(tr(R.string.match_the_accent), tr(R.string.changes_when_the_accent_or_theme_does), null);
        l.add(m);
        String[][] cs = {{"B3263A", tr(R.string.pony_red)}, {"E85A6E", tr(R.string.rose)}, {"FF8800", tr(R.string.gingerbread_orange)}, {"33B5E5", tr(R.string.holo_blue)},
                {"4DB6AC", tr(R.string.lollipop_teal)}, {"8AB4F8", tr(R.string.google_blue)}, {"D0BCFF", tr(R.string.material_you_purple)}, {"43A047", tr(R.string.green)},
                {"FDD835", tr(R.string.yellow)}, {"FFFFFF", tr(R.string.white)}};
        for (String[] x : cs) { Opt o = new Opt(x[1], "#" + x[0], x[0]); o.swatch = 0xFF000000 | Integer.parseInt(x[0], 16); l.add(o); }
        String cur = focusProp("color", "B3263A").replace("#", "").toUpperCase();
        if (cur.length() == 8) cur = cur.substring(2);
        if (idx(l, cur) < 0 && cur.matches("[0-9A-F]{6}")) {
            Opt o = new Opt(tr(R.string.custom), tr(R.string.set_in_tweaks, cur), cur); o.swatch = 0xFF000000 | Integer.parseInt(cur, 16); l.add(o);
        }
        return l;
    }

    /** With "Match the accent" on, the highlight takes the accent overlay's dark-theme colour (crDroid default: Pony red). */
    void focusFollowAccent() {
        if (Sys.sys(c, FOCUS_FOLLOW, 1) != 1) return;
        String acc = Sys.enabledOf(ovs, Sys.byCategory(ovs, Sys.CAT_ACCENT));
        Integer col = acc == null ? null : color(acc, "accent_device_default_dark", null);
        if (col == null && acc != null) col = color(acc, "accent_device_default_light", null);
        setFocusProp("color", col == null ? "B3263A" : String.format("%06X", col & 0xFFFFFF));
    }

    /** K11a: the accent colour in use, as the highlight shows it. */
    int accentNow() {
        String acc = Sys.enabledOf(ovs, Sys.byCategory(ovs, Sys.CAT_ACCENT));
        Integer col = acc == null ? null : color(acc, "accent_device_default_dark", null);
        if (col == null && acc != null) col = color(acc, "accent_device_default_light", null);
        return col == null ? 0xFFB3263A : col | 0xFF000000;
    }

    /** K11a: the Flipped icons and wallpaper take the accent: drawn again when it changes, but only while they are in use. */
    void flipFollowAccent(boolean start) {
        if (start || FlipLook.ID.equals(Sys.prop(P_APPICONS, "system"))) applyAppIcons(FlipLook.ID);
        if (FlipLook.wallOn(c)) setWallpaper(FlipLook.ID);
    }

    // ------------------------------------------------------------ lock screen clocks (SystemUI ClockManager)
    static final String[][] LOCK_CLOCKS = {
            {"", tr(R.string.t_default), tr(R.string.androids_own)},
            {"DefaultBoldClockController", tr(R.string.default_bold), null}, {"SamsungClockController", tr(R.string.samsung), null},
            {"SamsungBoldClockController", tr(R.string.samsung_bold), null}, {"SamsungHighlightClockController", tr(R.string.samsung_accent), null},
            {"BubbleClockController", tr(R.string.bubble), null}, {"AnalogClockController", tr(R.string.analog), null},
            {"TypeClockController", tr(R.string.type), null}, {"TypeClockAltController", tr(R.string.type_alternative), null},
            {"BinaryClockController", tr(R.string.binary), null}, {"DividedLinesClockController", tr(R.string.divided_lines), null},
            {"SfunyClockController", "SFUNY", null}, {"MNMLBoxClockController", tr(R.string.mnml_box), null},
            {"MNMLMinimalClockController", tr(R.string.mnml_minimal), null}, {"IDEClockController", "IDE", null},
            {"FluidClockController", tr(R.string.fluid), null}, {"OronosClockController", tr(R.string.oro_o), null},
            {"SpectrumClockController", tr(R.string.spectrum), null}, {"SneekyClockController", tr(R.string.sneeky), null},
            {"ShapeShiftClockController", tr(R.string.oxygenos), null}, {"TuxClockController", tr(R.string.tux), null},
            {"PonyClocks$Malmo", tr(R.string.android_1_x_home_screen_clock), "pony_clk_malmo_dial"},
            {"PonyClocks$Classic", tr(R.string.android_1_x_classic), "pony_clk_classic_dial"},
            {"PonyClocks$Droid", tr(R.string.android_1_x_droid), "pony_clk_droid_dial"},
            {"PonyClocks$Droids", tr(R.string.android_1_x_droids), "pony_clk_droids_dial"},
            {"PonyClocks$Google", tr(R.string.android_1_x_colours), "pony_clk_google_dial"},
            {"PonyClocks$Glow", tr(R.string.android_2_x_glow_analog), "pony_clk_glow_dial"},
            {"PonyClocks$Gingerbread", tr(R.string.android_2_3_digital), null},
            {"PonyClocks$Garakei", tr(R.string.garakei_digital), null},
    };
    // K9w: SystemUI's PonyLock draws these; "" follows pony_theme
    static final String[][] LOCK_STYLES = {
            {"", tr(R.string.follow_the_theme), tr(R.string.each_android_theme_gets_the_lock_screen)},
            {"a11", tr(R.string.android_11), tr(R.string.androids_own_with_the_clock_you_pick)},
            {"flipped", tr(R.string.flipped), tr(R.string.flipped_lock_sum)},   // K11a
            {"kyf42", tr(R.string.kyf42_classic), tr(R.string.kyoceras_own_with_its_notification_list)},   // K10f: the stock lock screen
            {"a16", tr(R.string.android_1_6_donut), tr(R.string.the_dark_panel_press_ok_to_unlock)},
            {"a22", tr(R.string.android_2_2_froyo), tr(R.string.glass_tabs_left_or_ok_unlocks_right)},
            {"a23", tr(R.string.android_2_3_gingerbread), tr(R.string.dark_tabs_left_or_ok_unlocks_right)},
            {"a32", tr(R.string.android_3_2_honeycomb), tr(R.string.the_padlock_and_its_light_waves)},
            {"a40", tr(R.string.android_4_0_ice_cream_sandwich), tr(R.string.the_ring_right_or_ok_unlocks_left)},
            {"a44", tr(R.string.android_4_4_kitkat), tr(R.string.roboto_thin_and_the_glowing_padlock)},
            {"a51", tr(R.string.android_5_1_lollipop), tr(R.string.notifications_stay_left_is_the_phone_right)},
            {"a71", tr(R.string.android_7_1_nougat), tr(R.string.notifications_stay_left_is_the_phone_right)},
    };
    // K9z: overlays on the framework, one per Android version; "" follows pony_theme
    static final String CONTROLS = "pony_controls_style", CONTROLS_PKG = "org.ponydroidos.controls.";
    static final String[][] CONTROL_STYLES = {
            {"", tr(R.string.follow_the_theme), tr(R.string.each_android_theme_gets_the_buttons_of)},
            {"a11", tr(R.string.android_11), tr(R.string.androids_own)},
            {"a22", tr(R.string.android_1_6_and_2_2), tr(R.string.glossy_with_checkboxes_for_switches)},
            {"a23", tr(R.string.android_2_3_gingerbread), tr(R.string.dark_and_flat_with_checkboxes_for_switches)},
            {"a40", tr(R.string.android_3_2_and_4_0), tr(R.string.holo_with_slanted_switches)},
            {"a44", tr(R.string.android_4_4_kitkat), tr(R.string.holo_with_square_switches)},
            {"a51", tr(R.string.android_5_1_and_7_1), tr(R.string.material_with_square_corners)},
    };
    /** The pack a theme id uses (some versions looked the same). */
    static String controlsEra(String id) { return "a16".equals(id) ? "a22" : "a32".equals(id) ? "a40" : "a71".equals(id) ? "a51" : "flipped".equals(id) ? "a11" : id; }

    /** The styles for switches, buttons and the like. */
    List<Opt> controlStyleOpts() {
        List<Opt> l = new ArrayList<>();
        for (String[] s : CONTROL_STYLES) {
            Opt o = new Opt(s[1], s[2], s[0]);
            String era = s[0].isEmpty() ? controlsEra(nz(Sys.sysStr(c, "pony_theme"))) : s[0];
            final int shot = c.getResources().getIdentifier("ctlshot_" + era, "drawable", c.getPackageName());
            if (shot != 0) o.view = cx -> {
                android.widget.ImageView iv = new android.widget.ImageView(cx);
                iv.setImageResource(shot);
                iv.setAdjustViewBounds(true);
                iv.setLayoutParams(new android.widget.LinearLayout.LayoutParams(-2, dp(136)));
                return iv;
            };
            l.add(o);
        }
        return l;
    }

    /** The overlay of the picked style (or the theme's) on, the others off. Only touches what has to change.
     *  Everything is drawn in the accent colour. Only with their own orange do 1.6 to 2.3 show their real mix (green ticks, yellow bars). */
    static void applyControls(Context c) {
        String s = nz(Sys.sysStr(c, CONTROLS));
        if (s.isEmpty()) s = controlsEra(nz(Sys.sysStr(c, "pony_theme")));
        List<Sys.Ov> all = Sys.overlays();
        String era = s.equals("a22") || s.equals("a23") || s.equals("a40") || s.equals("a44") ? s : "a11";   // K10s: the highlight's shape
        if (!era.equals(focusProp("era", ""))) setFocusProp("era", era);
        if ((s.equals("a22") || s.equals("a23"))
                && !"org.ponydroidos.accent.gborange".equals(Sys.enabledOf(all, Sys.byCategory(all, Sys.CAT_ACCENT)))) s += "c";
        String want = CONTROLS_PKG + s;
        for (Sys.Ov o : all) if (o.enabled && o.pkg.startsWith(CONTROLS_PKG) && !o.pkg.equals(want)) Sys.setEnabled(o.pkg, false);
        for (Sys.Ov o : all) if (!o.enabled && o.pkg.equals(want)) { Sys.setEnabled(want, true); Sys.toTop(want); }
    }

    // K9y: SystemUI's PonyPanel draws these; "" follows pony_theme
    static final String[][] PANEL_STYLES = {
            {"", tr(R.string.follow_the_theme), tr(R.string.each_android_theme_gets_the_menus_of)},
            {"a11", tr(R.string.android_11), tr(R.string.androids_own_power_menu_and_volume_window)},
            {"flipped", tr(R.string.flipped), tr(R.string.flipped_panel_sum)},   // K11a
            {"a16", tr(R.string.android_1_6_donut), tr(R.string.phone_options_and_the_volume_in_the)},
            {"a22", tr(R.string.android_2_2_froyo), tr(R.string.phone_options_and_the_volume_in_the)},
            {"a23", tr(R.string.android_2_3_gingerbread), tr(R.string.phone_options_and_the_volume_in_the)},
            {"a32", tr(R.string.android_3_2_honeycomb), tr(R.string.holo_with_the_sound_modes_in_the)},
            {"a40", tr(R.string.android_4_0_ice_cream_sandwich), tr(R.string.holo_with_the_sound_modes_in_the)},
            {"a44", tr(R.string.android_4_4_kitkat), tr(R.string.holo_with_the_sound_modes_in_the)},
            {"a51", tr(R.string.android_5_1_lollipop), tr(R.string.white_menu_volume_card_at_the_top)},
            {"a71", tr(R.string.android_7_1_nougat), tr(R.string.menu_and_volume_card_at_the_top)},
    };
    /** K10j: a picture as the preview. */
    private android.view.View shot(Context cx, int id) {
        android.widget.ImageView iv = new android.widget.ImageView(cx);
        iv.setImageResource(id); iv.setAdjustViewBounds(true);
        iv.setLayoutParams(new android.widget.LinearLayout.LayoutParams(-2, dp(136)));
        return iv;
    }
    /** K10k: PANEL_STYLES has the same versions in the same order. */
    List<Opt> settingsStyleOpts() {
        List<Opt> l = new ArrayList<>();
        for (String[] s : PANEL_STYLES) {
            int note = s[0].isEmpty() ? R.string.settings_follow_sum : s[0].equals("flipped") ? R.string.flipped_settings_sum : s[0].equals("a11") ? R.string.settings_a11_sum : s[0].equals("a51") ? R.string.settings_a51_sum
                    : s[0].equals("a71") ? R.string.settings_a71_sum : s[0].startsWith("a1") || s[0].startsWith("a2") ? R.string.settings_flat_sum : R.string.settings_holo_sum;
            Opt o = new Opt(s[1], tr(note), s[0]);
            int shot = c.getResources().getIdentifier("setshot_" + (s[0].isEmpty() ? nz(Sys.sysStr(c, "pony_theme")) : s[0]), "drawable", c.getPackageName());
            if (shot != 0) o.view = cx -> shot(cx, shot);
            l.add(o);
        }
        return l;
    }
    /** The styles for notifications and quick settings. */
    List<Opt> panelStyleOpts() {
        List<Opt> l = new ArrayList<>();
        for (String[] s : PANEL_STYLES) {
            Opt o = new Opt(s[1], s[2], s[0]);
            String era = s[0].isEmpty() ? nz(Sys.sysStr(c, "pony_theme")) : s[0];
            final int shot = c.getResources().getIdentifier("panelshot_" + era, "drawable", c.getPackageName());
            if (shot != 0) o.view = cx -> {
                android.widget.ImageView iv = new android.widget.ImageView(cx);
                iv.setImageResource(shot);
                iv.setAdjustViewBounds(true);
                iv.setLayoutParams(new android.widget.LinearLayout.LayoutParams(-2, dp(136)));
                return iv;
            };
            l.add(o);
        }
        return l;
    }

    /** The styles for the lock screen. */
    List<Opt> lockStyleOpts() {
        List<Opt> l = new ArrayList<>();
        for (String[] s : LOCK_STYLES) {
            Opt o = new Opt(s[1], s[2], s[0]);
            String era = s[0].isEmpty() ? nz(Sys.sysStr(c, "pony_theme")) : s[0];
            final int shot = c.getResources().getIdentifier("lockshot_" + era, "drawable", c.getPackageName());
            if (shot != 0) o.view = cx -> {
                android.widget.ImageView iv = new android.widget.ImageView(cx);
                iv.setImageResource(shot);
                iv.setAdjustViewBounds(true);
                iv.setLayoutParams(new android.widget.LinearLayout.LayoutParams(-2, dp(136)));
                return iv;
            };
            l.add(o);
        }
        return l;
    }

    static final String CLOCK_PKG = "com.android.keyguard.clock.";

    /** The clocks for the lock screen. */
    List<Opt> lockClockOpts() {
        List<Opt> l = new ArrayList<>();
        for (String[] k : LOCK_CLOCKS) {
            Opt o = new Opt(k[1], k[0].startsWith("Pony") ? tr(R.string.from_older_android) : k[0].isEmpty() ? k[2] : tr(R.string.from_crdroid),
                    k[0].isEmpty() ? "" : CLOCK_PKG + k[0]);
            if (k[0].startsWith("Pony") && k[2] != null) {
                List<Drawable> d = drawables("com.android.systemui", k[2]);
                if (!d.isEmpty()) { o.icons = d; o.tintIcons = false; }
            }
            if (k[0].endsWith("Gingerbread")) o.tf = face("/system/fonts/DroidSans.ttf");
            if (k[0].endsWith("Garakei")) o.tf = face("/system/fonts/PonyMincho-Bold.ttf");
            if (k[0].endsWith("Gingerbread") || k[0].endsWith("Garakei")) {   // K9k: a drawn preview
                o.icons = Arrays.asList(digitalClockPreview(o.tf, k[0].endsWith("Garakei")));
                o.tintIcons = false;
            }
            l.add(o);
        }
        return l;
    }

    /** K9k: "10:08" in the clock's own font on a dark plate, with the date line (2.3) or the weekday kanji (Garakei). */
    Drawable digitalClockPreview(android.graphics.Typeface tf, boolean garakei) {
        int w = dp(150), h = dp(72);
        android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas cv = new android.graphics.Canvas(b);
        android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xff202124); cv.drawRoundRect(0, 0, w, h, dp(8), dp(8), p);
        p.setTypeface(tf); p.setColor(0xffffffff); p.setTextAlign(android.graphics.Paint.Align.CENTER);
        p.setTextSize(dp(garakei ? 34 : 38)); cv.drawText("10:08", w / 2f, dp(42), p);
        p.setTextSize(dp(12)); p.setColor(0xffb0b0b0);
        cv.drawText(garakei ? "12月20日（土）" : tr(R.string.saturday_december_20), w / 2f, dp(62), p);
        return new android.graphics.drawable.BitmapDrawable(c.getResources(), b);
    }

    /** The lock screen clock in use. */
    String lockClock() {
        String v = android.provider.Settings.Secure.getString(c.getContentResolver(), "lock_screen_custom_clock_face");
        if (v == null || v.isEmpty()) return "";
        try { return new org.json.JSONObject(v).optString("clock", ""); } catch (Throwable e) { return v; }
    }

    /** Sets the lock screen clock. */
    void setLockClock(String cls) {
        try {
            String v = cls.isEmpty() ? null : new org.json.JSONObject().put("clock", cls).put("_applied_timestamp", System.currentTimeMillis()).toString();
            android.provider.Settings.Secure.putString(c.getContentResolver(), "lock_screen_custom_clock_face", v);
        } catch (Throwable e) { Log.e(TAG, "lock clock", e); }
    }

    // ------------------------------------------------------------ sounds
    /** id, label, description, ringtone, notification, alarm (file names in /product/media/audio). */
    static final String[][] SOUND_SETS = {
            {"kyocera", tr(R.string.kyocera_kyf42), tr(R.string.the_phones_own_ringtone_mail_and_alarm), "01_rt.mp3", "01_nt.mp3", "01_al_alarm01.mp3"},
            {"a1", tr(R.string.android_1_x), tr(R.string.synth_ring_the_f1_sms_chime_and), "Ring_Synth_04.ogg", "F1_New_SMS.ogg", "Alarm_Beep_01.ogg"},
            {"a2", tr(R.string.android_2_x), tr(R.string.classic_ring_on_the_hunt_and_the), "Ring_Classic_02.ogg", "OnTheHunt.ogg", "Alarm_Classic.ogg"},
            {"a4", tr(R.string.android_4_0_to_4_3), tr(R.string.pyxis_tejat_and_cesium), "Pyxis.ogg", "Tejat.ogg", "Cesium.ogg"},
            {"a44", tr(R.string.android_4_4), tr(R.string.titania_tethys_and_oxygen), "Titania.ogg", "Tethys.ogg", "Oxygen.ogg"},
            {"a5", tr(R.string.android_5_and_later), tr(R.string.atria_ariel_and_osmium), "Atria.ogg", "Ariel.ogg", "Osmium.ogg"},
    };
    static final java.util.Map<String, String> THEME_SOUNDS = new java.util.HashMap<>();
    static {
        for (String t : new String[]{"kyf42", "g2005", "g2010"}) THEME_SOUNDS.put(t, "kyocera");
        THEME_SOUNDS.put("a16", "a1"); THEME_SOUNDS.put("a22", "a1"); THEME_SOUNDS.put("a23", "a2");
        THEME_SOUNDS.put("a32", "a4"); THEME_SOUNDS.put("a40", "a4"); THEME_SOUNDS.put("a44", "a44");
        for (String t : new String[]{"a51", "a71", "a90", "a10", "a13", "a16b", "flipped"}) THEME_SOUNDS.put(t, "a5");
    }

    /** Sounds Android has indexed in its internal media store, by file name. */
    List<Opt> soundOpts(int type) {
        String col = type == android.media.RingtoneManager.TYPE_RINGTONE ? "is_ringtone"
                : type == android.media.RingtoneManager.TYPE_ALARM ? "is_alarm" : "is_notification";
        List<Opt> l = new ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();   // K10i: the user's own sounds and the import too
        for (android.net.Uri base : SOUND_PLACES)
        try (android.database.Cursor cu = c.getContentResolver().query(base, new String[]{"_id", "title", "_display_name"},
                col + "=1", null, "title COLLATE NOCASE")) {
            while (cu != null && cu.moveToNext()) {
                String file = cu.getString(2), title = cu.getString(1);
                if (seen.add(file)) l.add(new Opt(soundLabel(file, title), soundSource(file), file));
            }
        } catch (Throwable e) { Log.e(TAG, "sounds", e); }
        return l;
    }

    /** A name for a sound; Kyocera's files only have numbers. */
    static String soundLabel(String file, String title) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^(\\d\\d)_(rt|nt|al_alarm\\d+)\\.mp3$").matcher(file == null ? "" : file);
        if (m.find()) {
            int n = Integer.parseInt(m.group(1));
            return m.group(2).equals("rt") ? tr(R.string.kyocera_ringtone, n) : m.group(2).equals("nt") ? tr(R.string.kyocera_mail, n) : tr(R.string.kyocera_alarm, n);
        }
        return title == null || title.isEmpty() ? file : title.replace('_', ' ');
    }

    /** Where a sound comes from. */
    static String soundSource(String file) {
        return file != null && file.matches("^\\d\\d_.*\\.mp3$") ? tr(R.string.kyocera) : tr(R.string.android);
    }

    /** The sound in use. */
    String soundNow(int type) {
        try {
            android.net.Uri u = android.media.RingtoneManager.getActualDefaultRingtoneUri(c, type);
            if (u == null) return null;
            try (android.database.Cursor cu = c.getContentResolver().query(u, new String[]{"_display_name"}, null, null, null)) {
                if (cu != null && cu.moveToFirst()) return cu.getString(0);
            }
        } catch (Throwable ignored) { }
        return null;
    }

    android.media.Ringtone mPreview;

    static final android.net.Uri[] SOUND_PLACES = {android.provider.MediaStore.Audio.Media.INTERNAL_CONTENT_URI,
            android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI};

    /** K10i: a sound by file name, the ROM's first. */
    android.net.Uri soundUri(String file) {
        for (android.net.Uri base : SOUND_PLACES)
            try (android.database.Cursor cu = c.getContentResolver().query(base, new String[]{"_id"}, "_display_name=?", new String[]{file}, null)) {
                if (cu != null && cu.moveToFirst()) return android.content.ContentUris.withAppendedId(base, cu.getLong(0));
            } catch (Throwable e) { Log.e(TAG, "sound " + file, e); }
        return null;
    }

    /** Sets a sound. */
    boolean setSound(int type, String file) {
        try {
            android.net.Uri u = soundUri(file);
            if (u == null) return false;
            android.media.RingtoneManager.setActualDefaultRingtoneUri(c, type, u);
            try {
                if (mPreview != null) mPreview.stop();
                mPreview = android.media.RingtoneManager.getRingtone(c, u);
                if (mPreview != null) {
                    mPreview.play();
                    final android.media.Ringtone r = mPreview;
                    new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(r::stop, 4000);
                }
            } catch (Throwable ignored) { }
            return true;
        } catch (Throwable e) { Log.e(TAG, "set sound " + file, e); return false; }
    }

    /** Uses a whole set of sounds. */
    void applySoundSet(String id) {
        for (String[] st : SOUND_SETS) {
            if (!st[0].equals(id)) continue;
            setSound(android.media.RingtoneManager.TYPE_ALARM, st[5]);
            setSound(android.media.RingtoneManager.TYPE_NOTIFICATION, st[4]);
            setSound(android.media.RingtoneManager.TYPE_RINGTONE, st[3]);
        }
    }

    // ------------------------------------------------------------ size
    static final String[][] SB_SIZES = {{"standard", tr(R.string.standard), tr(R.string.androids_24_dp_bar)}, {"large", tr(R.string.large), "28 dp"},
            {"larger", tr(R.string.larger), "32 dp"}, {"huge", tr(R.string.huge), "36 dp"}};
    static final String[] CLASSIC_PACKS = {"android16", "android22", "android23", "android32", "android40", "android44"};

    /** Whether the status bar pack is one of the old ones, which need other sizes. */
    static boolean classicPack() {
        String p = Sys.prop(P_ICONS, "system");
        for (String k : CLASSIC_PACKS) if (p.equals("org.ponydroidos.icons." + k)) return true;
        return false;
    }

    /** The size of the status bar. */
    String sbSize() {
        String v = Sys.sysStr(c, "pony_sb_size");
        return v == null ? "standard" : v;
    }

    /** One size pair (android + systemui) on, in the classic flavour when a 1.6-4.4 pack is on. */
    void applySbSize(String size) {
        applySbSize(c, ovs, size);
        Sys.sysStrPut(c, "pony_sb_size", size);
        refresh();
    }

    /** Switches the overlays for the size of the status bar. */
    static void applySbSize(Context c, List<Sys.Ov> ovs, String size) {
        String want = "org.ponydroidos.sbsize." + size + "_" + (classicPack() ? "classic" : "modern") + ".";
        for (Sys.Ov o : ovs)
            if (o.pkg.startsWith("org.ponydroidos.sbsize.") && o.enabled && !o.pkg.startsWith(want)) Sys.setEnabled(o.pkg, false);
        for (String t : new String[]{"android", "systemui"}) {
            boolean on = false;
            for (Sys.Ov o : ovs) if (o.pkg.equals(want + t)) on = o.enabled;
            if (!on && Sys.installed(c, want + t)) { Sys.setEnabled(want + t, true); Sys.toTop(want + t); }
        }
    }

    /** K8j: a line of text and a few icons, scaled the way a font size (text) or display size (everything) would. */
    ViewMaker sizeSample(final float text, final float all) {
        return cx -> {
            android.widget.LinearLayout row = new android.widget.LinearLayout(cx);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            float den = cx.getResources().getDisplayMetrics().density;
            int ic = Math.round(24 * den * all), gap = Math.round(8 * den * all);
            int col = attrColor(android.R.attr.textColorPrimary, Color.GRAY);
            for (String n : new String[]{"ic_settings", "ic_lock", "ic_wifi_signal_4"})
                for (Drawable d : firstOf("android", n)) row.addView(icon(cx, d, false, col, ic, gap));
            android.widget.TextView t = text(cx, "Messages  12:30", col, 16 * text * all, gap / 2, 0);
            t.setTypeface(Typeface.DEFAULT);
            row.addView(t);
            row.setPadding(0, Math.round(6 * den), 0, Math.round(4 * den));
            return row;
        };
    }

    /** The sizes of things on the screen. */
    List<Opt> densityOpts() {
        int base = Sys.initialDensity();
        List<Opt> l = new ArrayList<>();
        String[] n = {tr(R.string.biggest), tr(R.string.bigger), tr(R.string.big), tr(R.string.t_default), tr(R.string.small), tr(R.string.smaller)};
        float[] f = {1.25f, 1.15f, 1.07f, 1f, 0.94f, 0.875f};   // more dpi = bigger things
        for (int i = 0; i < n.length; i++) {
            int d = Math.round(base * f[i] / 4f) * 4;
            if (i == 3) d = base;
            Opt o = new Opt(n[i], d + " dpi", d);
            o.view = sizeSample(1f, (float) d / Math.max(1, Sys.density()));
            l.add(o);
        }
        int cur = Sys.density();
        if (idx(l, cur) < 0) l.add(new Opt(tr(R.string.custom), cur + " dpi", cur));
        return l;
    }

    // ------------------------------------------------------------ system (UI) sounds: Settings.Global file paths
    static final String UI = "/product/media/audio/ui/";
    static final String[] UI_KEYS = {"lock_sound", "unlock_sound", "low_battery_sound", "charging_started_sound",
            "wireless_charging_started_sound", "desk_dock_sound", "desk_undock_sound", "car_dock_sound", "car_undock_sound"};
    /** id, label, description, then a file for each UI_KEYS entry (null = Android 10+'s). */
    static final String[][] UI_SETS = {
            {"modern", tr(R.string.android_10_and_later), tr(R.string.android_11s_own), null, null, null, null, null, null, null, null, null},
            {"lollipop", tr(R.string.android_5_to_9), tr(R.string.material_redesign_low_battery_wireless_charging),
                    UI + "pony/lollipop/Lock.ogg", UI + "pony/lollipop/Unlock.ogg", UI + "pony/lollipop/LowBattery.ogg", null,
                    UI + "pony/lollipop/WirelessChargingStarted.ogg", UI + "pony/lollipop/Dock.ogg", UI + "pony/lollipop/Undock.ogg",
                    UI + "pony/lollipop/Dock.ogg", UI + "pony/lollipop/Undock.ogg"},
            {"classic", tr(R.string.android_2_2_to_4_4), tr(R.string.the_original_lock_unlock_low_battery_and),
                    UI + "pony/classic/Lock.ogg", UI + "pony/classic/Unlock.ogg", UI + "pony/classic/LowBattery.ogg", null, null,
                    UI + "pony/classic/Dock.ogg", UI + "pony/classic/Undock.ogg", UI + "pony/classic/Dock.ogg", UI + "pony/classic/Undock.ogg"},
            {"kyocera", tr(R.string.kyocera_kyf42), tr(R.string.the_phones_own_unlock_and_charger_sounds),
                    null, "/system/media/audio/ui/kc_unlock.ogg", null, "/system/media/audio/ui/kc_charge_on.mp3", null, null, null, null, null},
    };
    static final String[] UI_DEFAULTS = {UI + "Lock.ogg", UI + "Unlock.ogg", UI + "LowBattery.ogg", UI + "ChargingStarted.ogg",
            UI + "WirelessChargingStarted.ogg", UI + "Dock.ogg", UI + "Undock.ogg", UI + "Dock.ogg", UI + "Undock.ogg"};
    static final java.util.Map<String, String> THEME_UI = new java.util.HashMap<>();
    static {
        for (String t : new String[]{"kyf42", "g2005", "g2010"}) THEME_UI.put(t, "kyocera");
        for (String t : new String[]{"a16", "a22", "a23", "a32", "a40", "a44"}) THEME_UI.put(t, "classic");
        for (String t : new String[]{"a51", "a71", "a90"}) THEME_UI.put(t, "lollipop");
        for (String t : new String[]{"a10", "a13", "a16b", "default", "flipped"}) THEME_UI.put(t, "modern");
    }

    static final String SILENT = "/system/media/audio/ui/kc_silence";   // Tweaks' "Android stays quiet" path

    /** "lock": sounds when the phone locks and unlocks, the lid itself is quiet. "lid": sounds when the lid opens and
     *  closes, locking and unlocking are quiet. Never both, so closing the lid doesn't play two sounds. */
    String lidMode() {
        String m = Sys.sysStr(c, "pony_lid_mode");
        return m != null ? m : "kyocera".equals(Sys.sysStr(c, "pony_ui_sounds")) ? "lid" : "lock";
    }

    /** K8j: one whole set. Android plays everything it can (lock, unlock, plug, unplug); Outer Lab only plays the lid,
     *  and only in "lid" mode. LineageOS's power notification sound is turned off so nothing doubles up. */
    void applyUiSounds(String id) {
        if ("kyocera".equals(id) && !Stock.hasSounds()) id = "classic";   // K10i: a build without Kyocera's files
        boolean kyo = "kyocera".equals(id);
        String mode = lidMode();
        for (String[] u : UI_SETS) {
            if (!u[0].equals(id)) continue;
            String lock = null, unlock = null;
            for (int i = 0; i < UI_KEYS.length; i++) {
                String f = u[3 + i] != null && new File(u[3 + i]).exists() ? u[3 + i] : UI_DEFAULTS[i];
                if (kyo && "unlock_sound".equals(UI_KEYS[i])) f = Stock.sound("kc_unlock.ogg");
                if (kyo && "lock_sound".equals(UI_KEYS[i])) f = Stock.sound("kc_lid_close.mp3");
                if (kyo && "charging_started_sound".equals(UI_KEYS[i])) f = Stock.sound("kc_charge_on.mp3");
                if ("lock_sound".equals(UI_KEYS[i])) { lock = f; if ("lid".equals(mode)) f = SILENT; }
                if ("unlock_sound".equals(UI_KEYS[i])) { unlock = f; if ("lid".equals(mode)) f = SILENT; }
                try { android.provider.Settings.Global.putString(c.getContentResolver(), UI_KEYS[i], f); } catch (Throwable e) { Log.e(TAG, "ui sound", e); }
            }
            try {   // K8j: Android's unplug sound (SystemServer patch); old Android had none
                android.provider.Settings.Global.putString(c.getContentResolver(), "pony_charging_stopped_sound",
                        kyo ? Stock.sound("kc_charge_off.mp3") : "silent");
                android.provider.Settings.Secure.putInt(c.getContentResolver(), "charging_sounds_enabled", 1);
            } catch (Throwable e) { Log.e(TAG, "ui sound", e); }
            Sys.lineageGlobalPut(c, "power_notifications_enabled", 0);
            Sys.sysStrPut(c, "pony_unlock_sound", "android");   // Tweaks/Outer Lab: Android plays it
            Sys.sysStrPut(c, "pony_plug_sound", "android");
            Sys.sysStrPut(c, "pony_unplug_sound", "off");
            boolean lid = "lid".equals(mode);
            Sys.sysStrPut(c, "pony_lid_sound_open", !lid ? "off" : kyo ? "" : unlock);    // Tweaks: "" is Kyocera's
            Sys.sysStrPut(c, "pony_lid_sound_close", !lid ? "off" : kyo ? "" : lock);
            Sys.sysStrPut(c, "pony_ui_sounds", id);
        }
    }

    /** Uses the choice with this value, if there is one. */
    void applyVal(Choice ch, int v) {
        if (ch == null) return;
        try { for (Opt o : ch.opts.get()) if (Integer.valueOf(v).equals(o.v)) { ch.apply.to(o); return; } } catch (Throwable ignored) { }
    }

    /** Opens an app. */
    void open(String pkg) {
        try {
            Intent i = c.getPackageManager().getLaunchIntentForPackage(pkg);
            if (i != null) c.startActivity(i);
        } catch (Throwable ignored) { }
    }
}
