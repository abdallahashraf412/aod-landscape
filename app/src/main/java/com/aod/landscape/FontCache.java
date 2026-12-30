package com.aod.landscape;

import android.content.Context;
import android.graphics.Typeface;

final class FontCache {
    private static Typeface classicThin, condensed, michroma, oswald, kaushan;

    private FontCache() {}

    static Typeface classicThin() {
        if (classicThin == null) classicThin = Typeface.create("sans-serif-thin", Typeface.NORMAL);
        return classicThin;
    }
    static Typeface condensed() {
        if (condensed == null) condensed = Typeface.create("sans-serif-condensed", Typeface.NORMAL);
        return condensed;
    }
    static Typeface michroma(Context c) {
        if (michroma == null) michroma = load(c, "fonts/michroma.ttf", null, Typeface.create("sans-serif", Typeface.NORMAL));
        return michroma;
    }
    static Typeface oswald(Context c) {
        if (oswald == null) oswald = load(c, "fonts/oswald_bold.ttf", "'wght' 500", Typeface.create("sans-serif-condensed", Typeface.BOLD));
        return oswald;
    }
    static Typeface kaushan(Context c) {
        if (kaushan == null) kaushan = load(c, "fonts/kaushan_script.ttf", null, Typeface.create("serif", Typeface.ITALIC));
        return kaushan;
    }

    private static Typeface load(Context c, String path, String variation, Typeface fallback) {
        try {
            if (variation != null) {
                Typeface t = new Typeface.Builder(c.getApplicationContext().getAssets(), path)
                        .setFontVariationSettings(variation).build();
                if (t != null) return t;
            }
            return Typeface.createFromAsset(c.getApplicationContext().getAssets(), path);
        } catch (RuntimeException e) {
            return fallback;
        }
    }
}
