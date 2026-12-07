package com.ebaiboly.ancien;

import android.content.Context;
import android.graphics.Color;

/**
 * The RN app's theme colors (src/contexts/ThemeContext.tsx, lightColors and
 * darkColors) and type scale (src/constants/Typography.ts). Keep in step with
 * those files: the Ancien app must look the same.
 */
final class Palette {
    final boolean dark;
    final int backgroundPrimary, backgroundSecondary, readerBackground, readerText,
            textPrimary, textSecondary, divider, accent, navBackground, verseNumber;

    private Palette(boolean dark, String bg1, String bg2, String readerBg, String readerFg,
                    String text1, String text2, String div, String accentHex, String nav, String verse) {
        this.dark = dark;
        backgroundPrimary = Color.parseColor(bg1);
        backgroundSecondary = Color.parseColor(bg2);
        readerBackground = Color.parseColor(readerBg);
        readerText = Color.parseColor(readerFg);
        textPrimary = Color.parseColor(text1);
        textSecondary = Color.parseColor(text2);
        divider = Color.parseColor(div);
        accent = Color.parseColor(accentHex);
        navBackground = Color.parseColor(nav);
        verseNumber = Color.parseColor(verse);
    }

    static final Palette LIGHT = new Palette(false, "#FBF3E6", "#F2E6D5", "#F6EBD9", "#2B2116",
            "#2B2116", "#6B5A44", "#E2D1BB", "#007991", "#004E64", "#007991");
    static final Palette DARK = new Palette(true, "#000000", "#1C1C1E", "#0B0B0C", "#B3B3B3",
            "#F2F2F7", "#8E8E93", "#3A3A3C", "#007991", "#004E64", "#007991");

    static final String PREFS = "ancien";

    /** backgroundTertiary: light #FBF3E6, dark #2C2C2E. */
    int tertiary() {
        return dark ? 0xFF2C2C2E : 0xFFFBF3E6;
    }

    private Palette(Palette base, int primary) {
        dark = base.dark;
        backgroundPrimary = base.backgroundPrimary;
        backgroundSecondary = base.backgroundSecondary;
        readerBackground = base.readerBackground;
        readerText = base.readerText;
        textPrimary = base.textPrimary;
        textSecondary = base.textSecondary;
        divider = base.divider;
        // ThemeContext.tsx: a primary color replaces exactly these three.
        accent = primary;
        navBackground = primary;
        verseNumber = primary;
    }

    /**
     * The palette the user chose (menu: light / dark), as ThemeContext does,
     * with the primary color if one is saved (pref "primary_color", #RGB or
     * #RRGGBB like primaryColorStorage.ts; anything else is ignored).
     */
    static Palette of(Context c) {
        android.content.SharedPreferences prefs = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        Palette base = prefs.getBoolean("dark", false) ? DARK : LIGHT;
        Integer primary = parseHex(prefs.getString("primary_color", null));
        return primary == null ? base : new Palette(base, primary.intValue());
    }

    static Integer parseHex(String hex) {
        if (hex == null || !hex.matches("#([0-9a-fA-F]{3}|[0-9a-fA-F]{6})")) return null;
        if (hex.length() == 4) {
            hex = "#" + hex.charAt(1) + hex.charAt(1) + hex.charAt(2) + hex.charAt(2) + hex.charAt(3) + hex.charAt(3);
        }
        return Integer.valueOf(Color.parseColor(hex));
    }

    /** lightenColor in HymnSelectionModal.tsx: + round(2.55 x pct) per channel, capped at 255. */
    static int lighten(int color, int pct) {
        int add = Math.round(2.55f * pct);
        return Color.rgb(Math.min(255, Color.red(color) + add), Math.min(255, Color.green(color) + add),
                Math.min(255, Color.blue(color) + add));
    }

    /** The color at opacity a (0..1), as hexToRgba does. */
    static int alpha(int color, float a) {
        return (Math.round(a * 255) << 24) | (color & 0x00FFFFFF);
    }

    // ---- colorUtils.ts ----

    static double luminance(int c) {
        double[] ch = {Color.red(c) / 255.0, Color.green(c) / 255.0, Color.blue(c) / 255.0};
        for (int i = 0; i < 3; i++) {
            ch[i] = ch[i] <= 0.03928 ? ch[i] / 12.92 : Math.pow((ch[i] + 0.055) / 1.055, 2.4);
        }
        return 0.2126 * ch[0] + 0.7152 * ch[1] + 0.0722 * ch[2];
    }

    static double contrast(int a, int b) {
        double x = luminance(a), y = luminance(b);
        return (Math.max(x, y) + 0.05) / (Math.min(x, y) + 0.05);
    }

    /** lightenHex / darkenHex: toward white or black by t (0..1). */
    static int mix(int color, boolean toWhite, float t) {
        int r = Color.red(color), g = Color.green(color), b = Color.blue(color);
        if (toWhite) return Color.rgb(Math.round(r + (255 - r) * t), Math.round(g + (255 - g) * t), Math.round(b + (255 - b) * t));
        return Color.rgb(Math.round(r * (1 - t)), Math.round(g * (1 - t)), Math.round(b * (1 - t)));
    }

    /** readableAccent: the accent darkened (light ground) or lightened (dark ground) by 5 % steps to 4.5:1. */
    static int readableAccent(int accent, int ground) {
        boolean lighten = luminance(ground) <= 0.4;
        int color = accent;
        for (int step = 1; contrast(color, ground) < 4.5 && step <= 20; step++) {
            color = mix(accent, lighten, step / 20f);
        }
        return color;
    }

    /** Reader text scale, readerFontScale.ts: 0.8 to 1.6 in steps of 0.1. */
    static final float FONT_SCALE_MIN = 0.8f, FONT_SCALE_MAX = 1.6f;

    static float fontScale(Context c) {
        float s = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getFloat("font_scale", 1f);
        return s >= FONT_SCALE_MIN && s <= FONT_SCALE_MAX ? s : 1f;
    }

    // Typography.ts (sp)
    static final float H2 = 20, BODY = 18, SMALL = 14;
}
