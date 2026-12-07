package com.ebaiboly.ancien;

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

    // Typography.ts (sp)
    static final float H2 = 20, BODY = 18, SMALL = 14;
    static final float LINE_HEIGHT_BODY = 1.65f;
}
