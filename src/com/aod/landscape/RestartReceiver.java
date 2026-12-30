package com.aod.landscape;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Restarts AodService when scheduled after task removal or OS termination
 * as long as the master AOD Landscape switch is still enabled.
 */
public class RestartReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (Prefs.isEnabled(context)) {
            AodService.start(context);
        }
    }
}
