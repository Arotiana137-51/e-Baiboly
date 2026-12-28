package com.ebaiboly.ancien;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Highlights following their words (Realign) against the RN code:
 * realign-parity.txt, written by scripts/realignMarksFixtures.mjs.
 */
public class RealignTest {
    private static List<Realign.Verse> verses(String field) {
        List<Realign.Verse> out = new ArrayList<Realign.Verse>();
        int start = 0;
        for (String v : field.replace("\\n", "\n").split("\u001E", -1)) {
            int eq = v.indexOf('=');
            String text = v.substring(eq + 1);
            out.add(new Realign.Verse(Integer.parseInt(v.substring(0, eq)), start, text));
            start += text.length() + 1;
        }
        return out;
    }

    @Test
    public void movesLikeTheRnCode() throws Exception {
        BufferedReader in = new BufferedReader(new InputStreamReader(
                RealignTest.class.getResourceAsStream("/realign-parity.txt"), "UTF-8"));
        int n = 0;
        try {
            String line;
            while ((line = in.readLine()) != null) {
                if (line.startsWith("#") || line.length() == 0) continue;
                String[] f = line.split("\t", -1);
                List<Marks.Mark> marks = Collections.singletonList(new Marks.Mark("m",
                        Integer.parseInt(f[2]), Integer.parseInt(f[3]), Marks.HIGHLIGHT, "#FFEB3B", ""));
                List<Marks.Mark> moved = Realign.move(marks, Realign.marked(marks, verses(f[0])), verses(f[1]));
                if (moved == null) moved = marks;
                String got = moved.isEmpty() ? "-\t-" : moved.get(0).start + "\t" + moved.get(0).end;
                assertEquals(line, f[4] + "\t" + f[5], got);
                n++;
            }
        } finally {
            in.close();
        }
        assertTrue(n > 100);
    }
}
