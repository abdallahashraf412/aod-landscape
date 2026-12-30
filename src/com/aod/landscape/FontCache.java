package com.aod.landscape;

import android.content.Context;
import android.graphics.Typeface;
import android.os.Build;

public final class FontCache {

    private static Typeface michroma;
    private static Typeface orbitron;
    private static Typeface kaushanScript;
    private static Typeface oswald;
    private static Typeface classicThin;
    private static Typeface condensed;

    private FontCache() {}

    public static Typeface getMichroma(Context ctx) {
        if (michroma == null) {
            michroma = loadAssetFont(ctx, "fonts/michroma.ttf", null,
                    Typeface.create("sans-serif", Typeface.BOLD));
        }
        return michroma;
    }

    public static Typeface getOrbitron(Context ctx) {
        if (orbitron == null) {
            orbitron = loadAssetFont(ctx, "fonts/orbitron_bold.ttf", "'wght' 700",
                    Typeface.create("sans-serif", Typeface.BOLD));
        }
        return orbitron;
    }

    public static Typeface getKaushanScript(Context ctx) {
        if (kaushanScript == null) {
            kaushanScript = loadAssetFont(ctx, "fonts/kaushan_script.ttf", null,
                    Typeface.create("serif", Typeface.BOLD_ITALIC));
        }
        return kaushanScript;
    }

    public static Typeface getOswald(Context ctx) {
        if (oswald == null) {
            oswald = loadAssetFont(ctx, "fonts/oswald_bold.ttf", "'wght' 500",
                    Typeface.create("sans-serif-condensed", Typeface.BOLD));
        }
        return oswald;
    }

    public static Typeface getClassicThin() {
        if (classicThin == null) {
            classicThin = Typeface.create("sans-serif-thin", Typeface.NORMAL);
        }
        return classicThin;
    }

    public static Typeface getCondensed() {
        if (condensed == null) {
            condensed = Typeface.create("sans-serif-condensed", Typeface.NORMAL);
        }
        return condensed;
    }

    private static Typeface loadAssetFont(Context ctx, String path, String variation, Typeface fallback) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && variation != null) {
                Typeface tf = new Typeface.Builder(ctx.getApplicationContext().getAssets(), path)
                        .setFontVariationSettings(variation)
                        .build();
                if (tf != null) return tf;
            }
            return Typeface.createFromAsset(ctx.getApplicationContext().getAssets(), path);
        } catch (Exception ignored) {
            return fallback;
        }
    }
}
