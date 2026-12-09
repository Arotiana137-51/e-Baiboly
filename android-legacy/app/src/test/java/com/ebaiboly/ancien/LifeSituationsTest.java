package com.ebaiboly.ancien;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * LifeSituations.java against the RN code: every line of
 * life-situations-parity.txt (written by scripts/tenyHoAnaoFixtures.mjs from
 * utils/lifeSituations.ts) is computed again here and must come out the same.
 */
public class LifeSituationsTest {
    @Test
    public void scheduleMatchesTheRnApp() throws Exception {
        LifeSituations l = LifeSituations.parse(read(new FileInputStream(new File("src/main/assets/life-situations.txt"))));
        assertEquals(43, l.all.size());

        Map<String, List<LifeSituations.Active>> actives = new HashMap<String, List<LifeSituations.Active>>();
        Map<String, String> since = new HashMap<String, String>();
        List<String> wrong = new ArrayList<String>();
        int lines = 0;
        for (String line : read(LifeSituationsTest.class.getResourceAsStream("/life-situations-parity.txt")).split("\n")) {
            line = line.replace("\r", "");
            if (line.startsWith("#") || line.length() == 0) continue;
            String[] f = line.split("\t", -1);
            if (f[0].equals("SCENARIO")) {
                since.put(f[1], f[2].equals("-") ? null : f[2]);
                List<LifeSituations.Active> list = new ArrayList<LifeSituations.Active>();
                for (String a : f[3].split(";")) {
                    String[] p = a.split(",");
                    list.add(new LifeSituations.Active(p[0], p[1], p[2].equals("-") ? null : p[2],
                            p[3].equals("-") ? -1 : Integer.parseInt(p[3])));
                }
                actives.put(f[1], list);
                continue;
            }
            List<LifeSituations.Active> sc = actives.get(f[1]);
            String sn = since.get(f[1]);
            int day = LifeSituations.dayNumber(f[2]);
            String actual;
            if (f[0].equals("SCHED")) {
                StringBuilder s = new StringBuilder();
                for (List<LifeSituations.Scheduled> d : l.schedule(sc, day, Integer.parseInt(f[3]), sn)) {
                    if (s.length() > 0) s.append(' ');
                    if (d.isEmpty()) s.append('-');
                    for (int i = 0; i < d.size(); i++) {
                        if (i > 0) s.append('+');
                        LifeSituations.Verse v = d.get(i).ref;
                        s.append(d.get(i).situationId).append(':').append(v.b).append('.').append(v.c).append('.').append(v.v);
                        if (v.to > 0) s.append('-').append(v.to);
                    }
                }
                actual = "SCHED\t" + f[1] + "\t" + f[2] + "\t" + f[3] + "\t" + s;
            } else if (f[0].equals("DUE")) {
                StringBuilder s = new StringBuilder();
                for (LifeSituations.Active a : l.checkInsDue(day, sc)) s.append(s.length() > 0 ? "," : "").append(a.id);
                actual = "DUE\t" + f[1] + "\t" + f[2] + "\t" + s;
            } else if (f[0].equals("CHECKDAY")) {
                actual = "CHECKDAY\t" + f[1] + "\t" + f[2] + "\t" + (l.isCheckInDay(day, sc) ? 1 : 0);
            } else if (f[0].equals("LIVE")) {
                StringBuilder s = new StringBuilder();
                for (LifeSituations.Active a : sc) s.append(l.isLive(a, day) ? 1 : 0);
                actual = "LIVE\t" + f[1] + "\t" + f[2] + "\t" + s;
            } else if (f[0].equals("REBASE")) {
                StringBuilder s = new StringBuilder();
                for (LifeSituations.Active a : l.rebase(sc, sn, day)) {
                    if (s.length() > 0) s.append(';');
                    s.append(a.id).append(',').append(a.startedOn).append(',').append(a.checkedOn == null ? "-" : a.checkedOn)
                            .append(',').append(a.shown < 0 ? "-" : String.valueOf(a.shown));
                }
                actual = "REBASE\t" + f[1] + "\t" + f[2] + "\t" + s;
            } else if (f[0].equals("POS")) {
                StringBuilder s = new StringBuilder();
                for (Map.Entry<String, Integer> e : l.planPositions(sc, day, sn).entrySet()) {
                    s.append(s.length() > 0 ? "," : "").append(e.getKey()).append('=').append(e.getValue());
                }
                actual = "POS\t" + f[1] + "\t" + f[2] + "\t" + s;
            } else {
                actual = "? " + f[0];
            }
            lines++;
            if (!actual.equals(line) && wrong.size() < 10) wrong.add("expected " + line + "\n     got " + actual);
        }
        assertTrue("fixture lines read: " + lines, lines > 2000);
        assertEquals(String.join("\n", wrong), 0, wrong.size());
        // isoDay is dayNumber's inverse.
        for (int d = LifeSituations.dayNumber("1999-12-25"); d < LifeSituations.dayNumber("2031-03-01"); d += 13) {
            assertEquals(d, LifeSituations.dayNumber(LifeSituations.isoDay(d)));
        }
        assertEquals("2026-12-09", LifeSituations.isoDay(LifeSituations.dayNumber("2026-12-09")));
    }

    private static String read(java.io.InputStream in) throws Exception {
        BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"));
        StringBuilder s = new StringBuilder();
        for (String line; (line = r.readLine()) != null; ) s.append(line).append('\n');
        r.close();
        return s.toString();
    }
}
