package com.ebaiboly.ancien;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.BufferedReader;
import java.io.InputStreamReader;

/**
 * The share card's texts and colours against shareCard.ts (cleanShareText,
 * lookForColor 'large'): share-card-parity.txt, written by
 * scripts/shareCardFixtures.mjs.
 */
public class ShareCardTest {
    private static int color(String hex) {
        return 0xFF000000 | Integer.parseInt(hex.substring(1), 16);
    }

    private static String unescape(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c != '\\') {
                b.append(c);
                continue;
            }
            char n = s.charAt(++i);
            b.append(n == 't' ? '\t' : n == 'n' ? '\n' : n == 'r' ? '\r' : n);
        }
        return b.toString();
    }

    @Test
    public void sameTextsAndColoursAsRn() throws Exception {
        BufferedReader in = new BufferedReader(new InputStreamReader(
                getClass().getResourceAsStream("/share-card-parity.txt"), "UTF-8"));
        int texts = 0, looks = 0;
        for (String line; (line = in.readLine()) != null; ) {
            String[] f = line.split("\t", -1);
            if (f[0].equals("T")) {
                assertEquals(unescape(f[2]), ShareCard.clean(unescape(f[1])));
                texts++;
            } else {
                WidgetLook look = WidgetLook.forCard(color(f[1]));
                assertEquals(line, color(f[2]), look.background);
                assertEquals(line, color(f[3]), look.text);
                assertEquals(line, color(f[4]), look.accent);
                assertEquals(line, f[5].equals("1"), look.softShadow);
                looks++;
            }
        }
        in.close();
        assertTrue(texts + " texts, " + looks + " looks", texts > 300 && looks > 50);
    }
}
