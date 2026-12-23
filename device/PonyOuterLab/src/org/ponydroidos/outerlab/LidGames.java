/*
 * Copyright (C) 2026 PonyDroidOS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.ponydroidos.outerlab;

import static org.ponydroidos.t.Tr.*;


import android.app.AlertDialog;
import android.app.ListActivity;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.ListView;
import android.widget.SimpleAdapter;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** PonyDroidOS K8q: Lid Games. Pick a game on the main screen; close the lid and it starts on the outer screen,
 *  the right way up. Keypad: d-pad to pick, centre to choose. */
public class LidGames extends ListActivity {
    Games.Game[] games;

    /** The games, for picking on the big screen and playing with the lid closed. */
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setTitle(tr(R.string.lid_games));
        Dress.up(getListView());   // K11h
    }

    /** Shows the games with the best results. */
    @Override
    protected void onResume() {
        super.onResume();
        games = Games.all();
        SharedPreferences sp = Lib.prefs(this);
        List<Map<String, String>> rows = new ArrayList<>();
        for (Games.Game g : games) {
            Map<String, String> m = new HashMap<>();
            String n = g.name.charAt(0) + g.name.substring(1).toLowerCase(Locale.ROOT);
            m.put("t", n);
            m.put("s", tr(R.string.best_result, g.best(sp).toLowerCase(Locale.ROOT)));
            rows.add(m);
        }
        setListAdapter(new SimpleAdapter(this, rows, android.R.layout.simple_list_item_2,
                new String[]{"t", "s"}, new int[]{android.R.id.text1, android.R.id.text2}));
    }

    /** Remembers the picked game until the lid is closed. */
    @Override
    protected void onListItemClick(ListView l, View v, int pos, long id) {
        OuterService s = OuterService.instance;
        if (s == null) { Toast.makeText(this, tr(R.string.the_outer_screen_is_off_start_it), Toast.LENGTH_LONG).show(); return; }
        Games.Game g = games[pos];
        s.lidGame(g.id);
        new AlertDialog.Builder(this)
                .setTitle(g.name.charAt(0) + g.name.substring(1).toLowerCase(Locale.ROOT))
                .setMessage(tr(R.string.close_the_lid_to_play_tap_the))
                .setPositiveButton(android.R.string.ok, (d, w) -> finish())
                .setOnCancelListener(d -> finish())
                .show();
    }
}
