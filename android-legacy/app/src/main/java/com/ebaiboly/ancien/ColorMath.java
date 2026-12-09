package com.ebaiboly.ancien;

/**
 * colorUtils.ts on 0xAARRGGBB ints, with plain bit operations (no
 * android.graphics.Color) so ColorMathTest can run it on the JVM.
 */
final class ColorMath {
    static int red(int c) {
        return (c >> 16) & 0xFF;
    }

    static int green(int c) {
        return (c >> 8) & 0xFF;
    }

    static int blue(int c) {
        return c & 0xFF;
    }

    static int rgb(int r, int g, int b) {
        return 0xFF000000 | (clamp(r) << 16) | (clamp(g) << 8) | clamp(b);
    }

    private static int clamp(int v) {
        return Math.max(0, Math.min(255, v));
    }

    /** getRelativeLuminance. */
    static double luminance(int c) {
        double[] ch = {red(c) / 255.0, green(c) / 255.0, blue(c) / 255.0};
        for (int i = 0; i < 3; i++) {
            ch[i] = ch[i] <= 0.03928 ? ch[i] / 12.92 : Math.pow((ch[i] + 0.055) / 1.055, 2.4);
        }
        return 0.2126 * ch[0] + 0.7152 * ch[1] + 0.0722 * ch[2];
    }

    /** contrastRatio. */
    static double contrast(int a, int b) {
        double x = luminance(a), y = luminance(b);
        return (Math.max(x, y) + 0.05) / (Math.min(x, y) + 0.05);
    }

    /** lightenHex / darkenHex: toward white or black by t (0..1). */
    static int mix(int color, boolean toWhite, float t) {
        int r = red(color), g = green(color), b = blue(color);
        if (toWhite) return rgb(Math.round(r + (255 - r) * t), Math.round(g + (255 - g) * t), Math.round(b + (255 - b) * t));
        return rgb(Math.round(r * (1 - t)), Math.round(g * (1 - t)), Math.round(b * (1 - t)));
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

    /**
     * accentShade: a shade of accent that reads on ground (3:1) and still
     * stands apart from accent (1.5:1). Bright accents try darker first.
     */
    static int accentShade(int accent, int ground) {
        boolean dimFirst = luminance(accent) > 0.14;
        Integer shade = dimFirst ? dimmer(accent, ground) : lighter(accent, ground);
        if (shade == null) shade = dimFirst ? lighter(accent, ground) : dimmer(accent, ground);
        return shade != null ? shade.intValue() : readableAccent(accent, ground);
    }

    private static boolean fits(int c, int accent, int ground) {
        return contrast(c, ground) >= 3 && contrast(c, accent) >= 1.5;
    }

    private static Integer lighter(int accent, int ground) {
        if (luminance(ground) <= 0.4) {
            for (int step = 9; step <= 20; step++) {
                int c = mix(accent, true, step / 20f);
                if (fits(c, accent, ground)) return Integer.valueOf(c);
            }
            return null;
        }
        // On a light ground the lightest tint that still reads, at most halfway to white.
        Integer best = null;
        for (int step = 1; step <= 10 && contrast(mix(accent, true, step / 20f), ground) >= 3; step++) {
            best = Integer.valueOf(mix(accent, true, step / 20f));
        }
        return best != null && fits(best.intValue(), accent, ground) ? best : null;
    }

    private static Integer dimmer(int accent, int ground) {
        for (int step = 1; step <= 20; step++) {
            int c = mix(accent, false, step / 20f);
            if (fits(c, accent, ground)) return Integer.valueOf(c);
        }
        return null;
    }

    /** mixHex: a toward b by t (0..1). */
    static int mixHex(int a, int b, float t) {
        return rgb(Math.round(red(a) + (red(b) - red(a)) * t), Math.round(green(a) + (green(b) - green(a)) * t),
                Math.round(blue(a) + (blue(b) - blue(a)) * t));
    }

    /**
     * accentFill: a filled button's {fill, text}. White text when it reads on the
     * accent (4.5:1), else the warm ink #2E2924, else the accent darkened by 5 %
     * steps until white reads.
     */
    static int[] accentFill(int accent) {
        int white = 0xFFFFFFFF, ink = 0xFF2E2924;
        if (contrast(accent, white) >= 4.5) return new int[]{accent, white};
        if (contrast(accent, ink) >= 4.5) return new int[]{accent, ink};
        int fill = accent;
        for (int step = 1; contrast(fill, white) < 4.5 && step <= 20; step++) fill = mix(accent, false, step / 20f);
        return new int[]{fill, white};
    }

    private ColorMath() {}
}
