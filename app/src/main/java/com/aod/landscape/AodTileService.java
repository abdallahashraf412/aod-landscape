package com.aod.landscape;

import android.content.ComponentName;
import android.content.Context;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

public class AodTileService extends TileService {
    static void requestUpdate(Context c) {
        requestListeningState(c, new ComponentName(c, AodTileService.class));
    }

    @Override
    public void onStartListening() {
        super.onStartListening();
        update();
    }

    @Override
    public void onClick() {
        super.onClick();
        boolean on = !Prefs.isEnabled(this);
        Prefs.setEnabled(this, on);
        if (on) AodService.start(this);
        else AodService.stopAndCloseAod(this);
        update();
    }

    private void update() {
        Tile tile = getQsTile();
        if (tile == null) return;
        boolean on = Prefs.isEnabled(this);
        tile.setState(on ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        tile.setLabel(getString(R.string.tile_label));
        if (Build.VERSION.SDK_INT >= 29) tile.setSubtitle(UiContext.wrap(this).getString(on ? R.string.tile_on : R.string.show_off));
        tile.updateTile();
    }
}
