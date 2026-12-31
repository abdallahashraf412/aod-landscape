package com.aod.landscape;

import android.content.Context;
import android.content.res.Configuration;

import java.util.Locale;

/** Applies the theme and language picked inside the app; "system" leaves the phone's setting alone. */
final class UiContext {
    private UiContext() {}

    static Context wrap(Context base) {
        Configuration c = new Configuration(base.getResources().getConfiguration());
        int theme = Prefs.getThemeMode(base);
        if (theme != 0) {
            c.uiMode = (c.uiMode & ~Configuration.UI_MODE_NIGHT_MASK)
                    | (theme == 1 ? Configuration.UI_MODE_NIGHT_NO : Configuration.UI_MODE_NIGHT_YES);
        }
        String language = Prefs.getLanguage(base);
        if (!language.isEmpty()) c.setLocale(new Locale(language));
        return base.createConfigurationContext(c);
    }
}
