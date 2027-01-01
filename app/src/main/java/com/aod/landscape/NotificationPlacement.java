package com.aod.landscape;

import android.view.View;

final class NotificationPlacement {
    private NotificationPlacement() {}

    static void apply(View row, View screen) {
        int style = Prefs.getClockStyle(row.getContext());
        boolean portrait = screen.getHeight() > screen.getWidth();
        row.setTranslationX(Prefs.getElementX(row.getContext(), style, ClockStyleView.NOTIFICATIONS, portrait)
                * screen.getWidth());
        row.setTranslationY(Prefs.getElementY(row.getContext(), style, ClockStyleView.NOTIFICATIONS, portrait)
                * screen.getHeight());
        float scale = Prefs.getElementScale(row.getContext(), style, ClockStyleView.NOTIFICATIONS);
        row.setScaleX(scale);
        row.setScaleY(scale);
    }
}
