package org.ponydroidos.outerlab;

import android.content.SharedPreferences;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/** Quick Settings tile: stealth mode (outer screen and side LED off until pressed again). */
public class StealthTile extends TileService {
    /** Quick settings opened: show how it is now. */
    @Override public void onStartListening() { update(); }

    /** Switches stealth. */
    @Override public void onClick() {
        SharedPreferences p = Lib.prefs(this);
        p.edit().putBoolean("stealth", !p.getBoolean("stealth", false)).commit();
        OuterService s = OuterService.instance;
        if (s != null) s.applyStealth();
        update();
    }

    /** Draws the tile. */
    private void update() {
        Tile t = getQsTile();
        if (t == null) return;
        boolean on = Lib.prefs(this).getBoolean("stealth", false);
        t.setState(on ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        t.setLabel("Stealth");
        t.updateTile();
    }
}
