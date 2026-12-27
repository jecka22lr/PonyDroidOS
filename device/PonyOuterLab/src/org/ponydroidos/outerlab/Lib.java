package org.ponydroidos.outerlab;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Shared bits for the service and the Lab UI: prefs, fonts, GIF folders, scene names. */
final class Lib {
    static final String[] SCENES = {"Clock", "Text", "Marquee", "Bouncing ball", "Starfield", "FPS stress",
            "Blinker (GIFs)", "Now playing", "Lyrics", "Notifications", "Picture"};   // K9a: Picture
    static final int NOW_PLAYING = 7, LYRICS = 8, NOTIFS = 9, PICTURE = 10;
    /** The screens the side key goes through, in this order. */
    static final List<Integer> ORDER = Arrays.asList(NOW_PLAYING, LYRICS, 0, NOTIFS, PICTURE, 3, 4);
    static final String DEFAULT_ROT = "0,7";
    /** Settings that no longer have a row: one style, one side key, no light, no GIFs. */
    static final String GONE = "(ln_(style|font|hold|back|timeout|sounds|tilt)|(n_|np_|lyr_)?(text_mode|text_fade|blink_ms|blink_gap|blink_all)|n_(app|title|body)|np_(lines|tpl\\d)|lyr_(size.*|offset|next|hide)"
            + "|nl_.*|gif_.*|ball_.*|star_.*|chg_(in|out)_.*|chg_(live_custom|min_items|dir|outline|fade|sec)|ce_.*|cled_.*|call_led.*|call_deadzone|led_.*|hp_led.*|hp_(toast|sound|mute_keys|resume)|dac_hwvol|c[123]|bright|period|on|off"
            + "|rot_order|rot_v2|text|size|speed|anim_speed|fps|threshold|flip|autoflip|invert|dither|tr_.*|(tap|dtap|hold)_action|sk_.*|night_(bright|from|to)|auto_sec|idle_(after|when)|show_app|intro|layout"
            + "|pause_lid_open|panel_off_lid_open|slow_still|peek|shake|tapwake.*|tap_sens|gest_.*|stealth_.*|bt_auto_min|gal_note_seen|nowarn_.*)";

    /** Our settings. */
    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("outer", Context.MODE_PRIVATE);
    }

    /** Now playing lines (also what Lyrics falls back to). */
    static String[] npTemplates() { return new String[]{"{albumartist} · {album}", "{title}"}; }

    // ---------------------------------------------------------------- fonts

    /** Small letters drawn dot by dot, and the digits of a clock radio. */
    static final Typeface SMALL = font("Silkscreen"), DIGITS = font("DSEG7-Classic");

    /** A font of the ROM, Android's own when it is missing. */
    private static Typeface font(String n) {
        try { return Typeface.createFromFile("/product/fonts/" + n + ".ttf"); } catch (RuntimeException e) { return Typeface.DEFAULT; }
    }

    /** Dot letters have no bold of their own, and a made-up bold runs them together. */
    static Typeface bold(Typeface tf) { return tf == SMALL ? tf : Typeface.create(tf, Typeface.BOLD); }

    // ---------------------------------------------------------------- names

    /** The translated name of a face, scene or style for the main screen; the name itself when there is no text for it. */
    static String label(String en) {
        android.content.res.Resources r = org.ponydroidos.t.Tr.res(); int id = r.getIdentifier("n_" + slug(en), "string", "org.ponydroidos.outerlab");
        return id == 0 ? en : r.getString(id);
    }
    /** "Garakei (Japanese)" becomes garakei_japanese, the name of its text. */
    static String slug(String s) { return s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_|_$", ""); }

    // ---------------------------------------------------------------- csv ints

    /** Reads numbers with commas between them. */
    static List<Integer> ints(String csv) {
        List<Integer> r = new ArrayList<>();
        for (String s : csv.split(",")) {
            try { if (!s.trim().isEmpty()) r.add(Integer.parseInt(s.trim())); } catch (NumberFormatException ignored) { }
        }
        return r;
    }

    /** Writes them. */
    static String csv(List<Integer> l) {
        StringBuilder b = new StringBuilder();
        for (int i : l) { if (b.length() > 0) b.append(','); b.append(i); }
        return b.toString();
    }
}
