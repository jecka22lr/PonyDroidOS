package org.ponydroidos.tweaks;

import static org.ponydroidos.t.Tr.*;


import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/** Quick Settings tile: sunlight boost on/off at the level chosen in Tweaks. Ends when the screen goes off. */
public class SunlightTile extends TileService {
    /** Quick settings opened: show how it is now. */
    @Override public void onStartListening() { update(); }

    /** Switches the extra brightness. */
    @Override public void onClick() {
        int level = Sys.prefs(this).getInt("boost_level", 1);
        // K10a: an active tile isn't told when the kernel ends the boost at screen off, so follow what the tile shows
        Tile t = getQsTile();
        boolean shownOn = t != null ? t.getState() == Tile.STATE_ACTIVE : Sys.boostNow() > 0;
        Sys.setBoost(this, shownOn ? 0 : level);
        update();
    }

    /** Draws the tile. */
    private void update() {
        Tile t = getQsTile();
        if (t == null) return;
        int b = Sys.boostNow();
        t.setState(b > 0 ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        t.setLabel(tr(R.string.sunlight));
        t.setSubtitle(b == 2 ? "20 mA" : b == 1 ? "18 mA" : null);
        t.updateTile();
    }
}
