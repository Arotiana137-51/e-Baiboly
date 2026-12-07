package com.ebaiboly.ancien;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * The Java search on the Ancien databases (dist/legacy-db, from
 * yarn build:legacy-db) must find what the RN app finds, in the same order:
 * search-parity.txt holds the RN results (scripts/searchParityFixtures.mjs).
 */
public class SearchParityTest {
    private static Connection bible, hymns;

    @BeforeClass
    public static void open() throws Exception {
        File dir = new File(System.getProperty("legacyDb", "../../dist/legacy-db"));
        assertTrue("run yarn build:legacy-db first: " + dir.getAbsolutePath(), new File(dir, "BibleMG65.db").exists());
        bible = DriverManager.getConnection("jdbc:sqlite:" + new File(dir, "BibleMG65.db").getPath());
        hymns = DriverManager.getConnection("jdbc:sqlite:" + new File(dir, "Hymns.db").getPath());
    }

    @AfterClass
    public static void close() throws Exception {
        bible.close();
        hymns.close();
    }

    /** Search.Sql over JDBC. */
    static Search.Sql jdbc(final Connection c) {
        return new Search.Sql() {
            public Search.Rows query(String sql, String[] args) {
                try {
                    final PreparedStatement st = c.prepareStatement(sql);
                    for (int i = 0; i < args.length; i++) st.setString(i + 1, args[i]);
                    final ResultSet rs = st.executeQuery();
                    return new Search.Rows() {
                        public boolean next() {
                            try {
                                return rs.next();
                            } catch (SQLException e) {
                                throw new RuntimeException(e);
                            }
                        }

                        public String text(int col) {
                            try {
                                return rs.getString(col + 1);
                            } catch (SQLException e) {
                                throw new RuntimeException(e);
                            }
                        }

                        public long number(int col) {
                            try {
                                return rs.getLong(col + 1);
                            } catch (SQLException e) {
                                throw new RuntimeException(e);
                            }
                        }

                        public boolean isNull(int col) {
                            try {
                                rs.getObject(col + 1);
                                return rs.wasNull();
                            } catch (SQLException e) {
                                throw new RuntimeException(e);
                            }
                        }

                        public void close() {
                            try {
                                rs.close();
                                st.close();
                            } catch (SQLException e) {
                                throw new RuntimeException(e);
                            }
                        }
                    };
                } catch (SQLException e) {
                    throw new RuntimeException(e);
                }
            }
        };
    }

    private static List<String[]> cases() throws Exception {
        List<String[]> out = new ArrayList<String[]>();
        BufferedReader in = new BufferedReader(new InputStreamReader(
                SearchParityTest.class.getResourceAsStream("/search-parity.txt"), "UTF-8"));
        try {
            String line;
            while ((line = in.readLine()) != null) {
                if (line.startsWith("#") || line.length() == 0) continue;
                String[] f = line.split("\t", -1);
                out.add(f);
            }
        } finally {
            in.close();
        }
        return out;
    }

    @Test
    public void sameResultsAsTheRnApp() throws Exception {
        List<String> failures = new ArrayList<String>();
        int checked = 0;
        for (String[] c : cases()) {
            boolean whole = "1".equals(c[1]);
            String query = c[3], expected = c[4], actual;
            if ("bible".equals(c[0])) {
                StringBuilder b = new StringBuilder();
                for (Search.BibleBook r : Search.bible(jdbc(bible), query, whole)) {
                    if (b.length() > 0) b.append(';');
                    b.append(r.bookId).append(',').append(r.verseCount).append(',').append(r.chapter).append(',').append(r.verse);
                }
                actual = b.toString();
            } else if ("hymns".equals(c[0])) {
                StringBuilder b = new StringBuilder();
                for (Search.Hymn h : Search.hymns(jdbc(hymns), query, whole)) {
                    if (b.length() > 0) b.append(';');
                    b.append(h.id).append(',').append(h.verseNumber >= 0 ? String.valueOf(h.verseNumber) : "").append(',');
                    for (int i = 0; i < h.matchedVerses.size(); i++) {
                        b.append(i > 0 ? " " : "").append(h.matchedVerses.get(i).verse);
                    }
                }
                actual = b.toString();
            } else if ("highlight".equals(c[0])) {
                // searchHighlight.ts: c[2] is the text, the results are start,end ranges.
                StringBuilder b = new StringBuilder();
                for (int[] r : Search.highlightRanges(c[2], Search.normalizeContent(query), whole)) {
                    if (b.length() > 0) b.append(';');
                    b.append(r[0]).append(',').append(r[1]);
                }
                actual = b.toString();
            } else {
                StringBuilder b = new StringBuilder();
                for (Search.BibleVerse v : Search.versesOfBook(jdbc(bible), Integer.parseInt(c[2]), query, whole)) {
                    if (b.length() > 0) b.append(';');
                    b.append(v.chapter).append(',').append(v.verse);
                }
                actual = b.toString();
            }
            checked++;
            if (!expected.equals(actual)) {
                failures.add(c[0] + (whole ? " (whole)" : "") + " \"" + query + "\""
                        + ("highlight".equals(c[0]) ? " in \"" + cut(c[2]) + "\"" : "")
                        + "\n  RN:   " + cut(expected)
                        + "\n  Java: " + cut(actual) + "\n  first difference at result " + firstDiff(expected, actual));
            }
        }
        if (!failures.isEmpty()) {
            StringBuilder m = new StringBuilder(failures.size() + " of " + checked + " queries differ:\n");
            for (int i = 0; i < failures.size(); i++) m.append(failures.get(i)).append('\n');
            System.out.println(m);
        }
        assertEquals("queries whose results differ from the RN app", 0, failures.size());
    }

    private static String cut(String s) {
        return s.length() > 160 ? s.substring(0, 160) + "..." : s;
    }

    private static int firstDiff(String a, String b) {
        String[] x = a.split(";", -1), y = b.split(";", -1);
        int i = 0;
        while (i < x.length && i < y.length && x[i].equals(y[i])) i++;
        return i;
    }

    @Test
    public void normalizesLikeTheRnApp() {
        assertEquals("tompo o", Search.normalizeQuery("TOMPO ô!"));
        assertEquals("amin ny lanitra", Search.normalizeQuery("  amin'ny   lanitra "));
        assertEquals("fiderana", Search.normalizeContent("Fiderana!"));
        assertEquals("(jesosy*) OR (jesoa*)", Search.prefixQuery("jesosy").toString());
        assertEquals("(jeso* AND tia*) OR (jesosy* AND tia*) OR (jesoa* AND tia*)", Search.prefixQuery("jeso tia").toString());
        // Expected texts printed by makeFtsPrefixQuery itself (src/utils/searchNormalize.ts).
        assertEquals("a*", Search.prefixQuery("a b").toString());
        assertEquals("(tia* AND ny*) OR (tiany*)", Search.prefixQuery("tia ny").toString());
        assertEquals("(amin* AND ny* AND lanitra*) OR (aminnylanitra*)", Search.prefixQuery("amin ny lanitra").toString());
    }
}
