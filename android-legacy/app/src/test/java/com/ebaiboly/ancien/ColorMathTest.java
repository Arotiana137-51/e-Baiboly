package com.ebaiboly.ancien;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/**
 * ColorMath.accentShade against colorUtils.ts accentShade. The expected
 * shades were printed by the RN function itself (node
 * --experimental-strip-types, 8 Dec 2026), for the reader's light and dark
 * grounds and a spread of theme colours (CultProgressBar's ink).
 */
public class ColorMathTest {
    private static final String[][] CASES = {
            {"#004E64", "#F6EBD9", "#598c9a"}, {"#8B0000", "#F6EBD9", "#bf7373"},
            {"#1B5E20", "#F6EBD9", "#5f8e63"}, {"#F9A825", "#F6EBD9", "#ae761a"},
            {"#4A148C", "#F6EBD9", "#9272ba"}, {"#000000", "#F6EBD9", "#808080"},
            {"#FFFFFF", "#F6EBD9", "#808080"}, {"#007991", "#F6EBD9", "#005b6d"},
            {"#004E64", "#0B0B0C", "#739eaa"}, {"#8B0000", "#0B0B0C", "#bf7373"},
            {"#1B5E20", "#0B0B0C", "#82a684"}, {"#F9A825", "#0B0B0C", "#c7861e"},
            {"#4A148C", "#0B0B0C", "#9b7ec0"}, {"#000000", "#0B0B0C", "#737373"},
            {"#FFFFFF", "#0B0B0C", "#cccccc"}, {"#007991", "#0B0B0C", "#73b5c3"},
    };

    private static int hex(String s) {
        return 0xFF000000 | Integer.parseInt(s.substring(1), 16);
    }

    @Test
    public void accentShadeMatchesTheRnApp() {
        for (String[] c : CASES) {
            assertEquals(c[0] + " on " + c[1], Integer.toHexString(hex(c[2])),
                    Integer.toHexString(ColorMath.accentShade(hex(c[0]), hex(c[1]))));
        }
    }
}
