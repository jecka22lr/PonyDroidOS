package org.ponydroidos.outerlab;

import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/** PonyDroidOS K6d: Quick Settings tile, media to headphones or the speaker without unplugging. */
public class HeadphoneTile extends TileService {
    @Override public void onStartListening() { update(); }

    @Override public void onClick() {
        if (!OuterService.hpConnected(this)) { update(); return; }
        OuterService.setMediaSpeaker(!OuterService.mediaSpeaker);
        update();
    }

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
