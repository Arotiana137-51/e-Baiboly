package com.ebaiboly.ancien;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.BufferedReader;
import java.io.InputStreamReader;

/**
 * WidgetLook against shareCard.ts: lookForColor, widgetInk and nightLook on the
 * 52 palette colours and the preset looks, as printed by the RN code
 * (scripts/widgetLookFixtures.mjs).
 */
public class WidgetLookTest {
    private static int color(String hex) {
        return 0xFF000000 | Integer.parseInt(hex.substring(1), 16);
    }

    private static WidgetLook look(String[] f, int at) {
        return new WidgetLook(color(f[at]), color(f[at + 1]), color(f[at + 2]));
    }

    private static void same(String line, WidgetLook expected, WidgetLook actual) {
        assertEquals(line, Integer.toHexString(expected.background), Integer.toHexString(actual.background));
        assertEquals(line, Integer.toHexString(expected.text), Integer.toHexString(actual.text));
        assertEquals(line, Integer.toHexString(expected.accent), Integer.toHexString(actual.accent));
    }

    @Test
    public void sameLooksAsRn() throws Exception {
        BufferedReader in = new BufferedReader(new InputStreamReader(
                getClass().getResourceAsStream("/widget-look-parity.txt"), "UTF-8"));
        int lines = 0;
        java.util.List<WidgetLook> bases = new java.util.ArrayList<WidgetLook>();
        for (String line; (line = in.readLine()) != null; lines++) {
            String[] f = line.trim().split(" ");
            if (f[0].equals("C")) same(line, look(f, 2), WidgetLook.forColor(color(f[1])));
            else if (f[0].equals("I")) same(line, look(f, 5), look(f, 1).inked(f[4]));
            else {
                same(line, look(f, 4), look(f, 1).night());
                bases.add(look(f, 1));
            }
        }
        in.close();
        assertTrue("only " + lines + " lines", lines > 250);
        // PRESET_LOOKS come last.
        for (int i = 0; i < 4; i++) same("preset " + i, bases.get(bases.size() - 4 + i), WidgetLook.PRESETS[i]);
    }

    @Test
    public void photosGetAVeil() {
        assertEquals(0x73000000, WidgetLook.forPhoto().inked("auto").veil);
        assertEquals(0xFFFFD60A, WidgetLook.forPhoto().inked("auto").accent);
        assertEquals(0xFFFFFFFF, WidgetLook.forPhoto().inked("white").accent);
        assertEquals(0x99FFFFFF, WidgetLook.forPhoto().inked("dark").veil);
    }
}
