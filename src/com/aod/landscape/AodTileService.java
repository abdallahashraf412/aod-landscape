package com.aod.landscape;

import android.content.ComponentName;
import android.content.Context;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

public class AodTileService extends TileService {

    @Override
    public void onStartListening() {
        super.onStartListening();
        updateTileState();
    }

    @Override
    public void onClick() {
        super.onClick();
        boolean newState = !Prefs.isEnabled(this);
        Prefs.setEnabled(this, newState);

        if (newState) {
            AodService.start(this);
        } else {
            AodService.stopAndCloseAod(this);
        }
        updateTileState();
    }

    private void updateTileState() {
        Tile tile = getQsTile();
        if (tile == null) return;
        boolean enabled = Prefs.isEnabled(this);
        tile.setState(enabled ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        tile.setLabel(getString(R.string.tile_label));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.setSubtitle(enabled ? "Active" : "Off");
        }
        tile.updateTile();
    }

    public static void requestUpdate(Context context) {
        try {
            requestListeningState(context, new ComponentName(context, AodTileService.class));
        } catch (Exception ignored) {
            // Device may not support requesting tile state while shade is closed
        }
    }
}
