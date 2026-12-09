package com.ebaiboly.ancien;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

/**
 * DailyVerses.java against the RN code: verse-of-day-parity.txt (written by
 * scripts/tenyHoAnaoFixtures.mjs) holds dailyVerseFor over eight years and
 * verseForDate's text for every calendar and plan verse, both names of Jesus.
 */
public class DailyVersesTest {
    @Test
    public void calendarAndTextMatchTheRnApp() throws Exception {
        DailyVerses d = DailyVerses.parse(read(new FileInputStream(new File("src/main/assets/daily-verses.txt"))));
        assertEquals(365, d.daily.size());
        File dir = new File(System.getProperty("legacyDb", "../../dist/legacy-db"));
        assertTrue("run yarn build:legacy-db first", new File(dir, "BibleMG65.db").exists());
        Connection db = DriverManager.getConnection("jdbc:sqlite:" + new File(dir, "BibleMG65.db").getPath());
        PreparedStatement q = db.prepareStatement("SELECT v.text, b.name FROM Verses v JOIN Books b ON b.id = v.book_id"
                + " WHERE v.book_id = ? AND v.chapter = ? AND v.verse_number BETWEEN ? AND ? ORDER BY v.verse_number");

        List<String> wrong = new ArrayList<String>();
        int days = 0, texts = 0;
        for (String line : read(DailyVersesTest.class.getResourceAsStream("/verse-of-day-parity.txt")).split("\n")) {
            line = line.replace("\r", "");
            if (line.startsWith("#") || line.length() == 0) continue;
            String[] f = line.split("\t", -1);
            String actual;
            if (f[0].equals("DAILY")) {
                String[] ymd = f[1].split("-");
                actual = "DAILY\t" + f[1] + "\t" + key(d.forDate(Integer.parseInt(ymd[0]), Integer.parseInt(ymd[1]),
                        Integer.parseInt(ymd[2])));
                days++;
            } else {
                String[] r = f[1].split("[.-]");
                LifeSituations.Verse ref = new LifeSituations.Verse(Integer.parseInt(r[0]), Integer.parseInt(r[1]),
                        Integer.parseInt(r[2]), r.length > 3 ? Integer.parseInt(r[3]) : 0, false);
                q.setInt(1, ref.b);
                q.setInt(2, ref.c);
                q.setInt(3, ref.v);
                q.setInt(4, ref.to > 0 ? ref.to : ref.v);
                ResultSet rs = q.executeQuery();
                List<String> rows = new ArrayList<String>();
                String name = null;
                while (rs.next()) {
                    rows.add(rs.getString(1));
                    if (name == null) name = rs.getString(2);
                }
                if (rows.isEmpty()) {
                    actual = "TEXT\t" + f[1] + "\t-";
                } else {
                    String[] v = DailyVerses.format(ref, name, rows, f[2].equals("jesoa"));
                    actual = "TEXT\t" + f[1] + "\t" + f[2] + "\t" + v[0] + "\t" + v[1];
                }
                texts++;
            }
            if (!actual.equals(line) && wrong.size() < 10) wrong.add("expected " + line + "\n     got " + actual);
        }
        db.close();
        assertTrue("days " + days + ", texts " + texts, days > 800 && texts > 1300);
        assertEquals(String.join("\n", wrong), 0, wrong.size());
    }

    private static String key(LifeSituations.Verse v) {
        return v.b + "." + v.c + "." + v.v + (v.to > 0 ? "-" + v.to : "");
    }

    private static String read(InputStream in) throws Exception {
        BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"));
        StringBuilder s = new StringBuilder();
        for (String line; (line = r.readLine()) != null; ) s.append(line).append('\n');
        r.close();
        return s.toString();
    }
}
