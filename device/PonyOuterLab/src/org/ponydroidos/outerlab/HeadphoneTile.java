package org.ponydroidos.outerlab;

import static org.ponydroidos.t.Tr.*;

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
            t.setLabel(tr(R.string.media_output));
            t.setSubtitle(tr(R.string.no_headphones));
        } else {
            t.setState(OuterService.mediaSpeaker ? Tile.STATE_INACTIVE : Tile.STATE_ACTIVE);
            t.setLabel(OuterService.mediaSpeaker ? tr(R.string.tile_speaker) : tr(R.string.tile_headphones));
            t.setSubtitle(tr(R.string.media_output));
        }
        t.updateTile();
    }
}
