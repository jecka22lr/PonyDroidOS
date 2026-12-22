package org.ponydroidos.outerlab;

import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/** PonyDroidOS K6d: Quick Settings tile, media to headphones or the speaker without unplugging. */
public class HeadphoneTile extends TileService {
    /** Quick settings opened: show how it is now. */
    @Override public void onStartListening() { update(); }

    /** Switches between headphones and speaker. */
    @Override public void onClick() {
        if (!OuterService.hpConnected(this)) { update(); return; }
        OuterService.setMediaSpeaker(!OuterService.mediaSpeaker);
        update();
    }

    /** Draws the tile; without headphones there is nothing to switch. */
    private void update() {
        Tile t = getQsTile();
        if (t == null) return;
        boolean hp = OuterService.hpConnected(this);
        if (!hp) {
            t.setState(Tile.STATE_UNAVAILABLE);
            t.setLabel("Media output");
            t.setSubtitle("No headphones");
        } else {
            t.setState(OuterService.mediaSpeaker ? Tile.STATE_INACTIVE : Tile.STATE_ACTIVE);
            t.setLabel(OuterService.mediaSpeaker ? "Speaker" : "Headphones");
            t.setSubtitle("Media output");
        }
        t.updateTile();
    }
}
