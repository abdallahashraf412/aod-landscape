package com.aod.landscape;

import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.AccessibilityEvent;

/**
 * Exists only so the system keeps the app's process running: some phones freeze it otherwise,
 * and the screen-off signal never arrives. It reads nothing from the screen.
 */
public class KeepAliveService extends AccessibilityService {
    static LockOverlay overlay;

    @Override
    public boolean onUnbind(android.content.Intent intent) {
        if (overlay != null) overlay.hide();
        overlay = null;
        return super.onUnbind(intent);
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        overlay = new LockOverlay(this);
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
