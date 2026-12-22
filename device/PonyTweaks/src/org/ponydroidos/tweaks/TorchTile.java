package org.ponydroidos.tweaks;

import android.content.Intent;
import android.service.quicksettings.TileService;

/** K10c: Quick Settings tile that opens the torch screen (no flash LED on this phone). Active tile: no wake-ups on shade open. */
public class TorchTile extends TileService {
    /** Opens the torch. */
    @Override public void onClick() {
        startActivityAndCollapse(new Intent(this, Torch.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }
}
