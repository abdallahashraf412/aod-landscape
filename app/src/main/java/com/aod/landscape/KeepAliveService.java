package com.aod.landscape;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.os.Build;
import android.view.accessibility.AccessibilityEvent;

/**
 * Exists only so the system keeps the app's process running: some phones freeze it otherwise,
 * and the screen-off signal never arrives. It reads nothing from the screen.
 */
public class KeepAliveService extends AccessibilityService {
    private static KeepAliveService running;

    /** Locks the screen; false if the service is off or the phone is older than Android 9. */
    static boolean turnScreenOff() {
        return Build.VERSION.SDK_INT >= 28 && running != null
                && running.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN);
    }

    @Override
    public boolean onUnbind(Intent intent) {
        running = null;
        return super.onUnbind(intent);
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        running = this;
        EventLog.add(this, "accessibility service connected");
        if (Prefs.isEnabled(this)) AodService.start(this);
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
    }

    @Override
    public void onInterrupt() {
    }
}
