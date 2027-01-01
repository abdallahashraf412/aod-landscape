package com.aod.landscape;

import android.content.Context;
import android.graphics.Typeface;

final class FontCache {
    private static Typeface classicThin, condensed, michroma, oswald, kaushan, orbitron;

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
    /** Fonts the user can put on the time; 0 keeps each style's own. */
    static final int COUNT = 11;

    static Typeface pick(Context c, int index, Typeface original) {
        switch (index) {
            case 1: return condensed();
            case 2: return Typeface.create("serif", Typeface.BOLD);
            case 3: return Typeface.create("casual", Typeface.NORMAL);
            case 4: return Typeface.create("cursive", Typeface.BOLD);
            case 5: return Typeface.create("monospace", Typeface.BOLD);
            case 6: return Typeface.create("sans-serif-black", Typeface.NORMAL);
            case 7: return michroma(c);
            case 8: return oswald(c);
            case 9: return kaushan(c);
            case 10: return orbitron(c);
            default: return original;
        }
    }

    static Typeface orbitron(Context c) {
        if (orbitron == null) orbitron = load(c, "fonts/orbitron_bold.ttf", null, Typeface.create("sans-serif", Typeface.BOLD));
        return orbitron;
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
