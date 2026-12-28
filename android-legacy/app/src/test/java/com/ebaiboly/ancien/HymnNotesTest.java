package com.ebaiboly.ancien;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

/**
 * The hymn meaning notes (HymnNotes) against what the RN code gives for the same stanzas:
 * hymn-notes-parity.txt, written by scripts/hymnNotesFixtures.mjs.
 */
public class HymnNotesTest {
    private static final String RS = "\u001E";

    @Test
    public void splitsLikeTheRnCode() throws Exception {
        BufferedReader in = new BufferedReader(new InputStreamReader(
                HymnNotesTest.class.getResourceAsStream("/hymn-notes-parity.txt"), "UTF-8"));
        int n = 0;
        try {
            String line;
            while ((line = in.readLine()) != null) {
                if (line.startsWith("#") || line.length() == 0) continue;
                String[] f = line.split("\t", -1);
                HymnNotes h = HymnNotes.split(unescape(f[0]));
                assertEquals(f[0], unescape(f[1]), h.text);
                List<String> want = new ArrayList<String>();
                String notes = unescape(f[2]);
                if (notes.length() > 0) for (String s : notes.split(RS, -1)) want.add(s);
                assertEquals(f[0], want, h.notes);
                n++;
            }
        } finally {
            in.close();
        }
        assertTrue(n >= 5);
    }

    private static String unescape(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c != '\\' || i + 1 == s.length()) {
                b.append(c);
                continue;
            }
            char n = s.charAt(++i);
            b.append(n == 't' ? '\t' : n == 'n' ? '\n' : n == 'r' ? '\r' : n);
        }
        return b.toString();
    }
}
