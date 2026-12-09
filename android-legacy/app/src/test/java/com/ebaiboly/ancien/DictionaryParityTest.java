package com.ebaiboly.ancien;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Dictionary.java and BibleRefs.java against the RN code: every line of
 * dictionary-parity.txt (written by scripts/dictionaryFixtures.mjs, which runs
 * dictionary.ts and bibleRefs.ts) is computed again here, in Java, from the
 * Ancien database (yarn build:legacy-db), and must come out the same.
 */
public class DictionaryParityTest {
    private static final Pattern NOT_BLANK = Pattern.compile(BibleRefs.NOT_S);

    @Test
    public void dictionaryAndBibleRefsMatchTheRnApp() throws Exception {
        File dir = new File(System.getProperty("legacyDb", "../../dist/legacy-db"));
        assertTrue("run yarn build:legacy-db first: " + dir.getAbsolutePath(), new File(dir, "BibleMG65.db").exists());
        Connection db = DriverManager.getConnection("jdbc:sqlite:" + new File(dir, "BibleMG65.db").getPath());
        Statement st = db.createStatement();

        List<Integer> idList = new ArrayList<Integer>();
        List<String> wordList = new ArrayList<String>();
        Map<Integer, String> texts = new HashMap<Integer, String>();
        ResultSet rs = st.executeQuery("SELECT id, word, text FROM Dictionary ORDER BY id");
        while (rs.next()) {
            idList.add(Integer.valueOf(rs.getInt(1)));
            wordList.add(rs.getString(2));
            texts.put(Integer.valueOf(rs.getInt(1)), rs.getString(3));
        }
        int[] ids = new int[idList.size()];
        for (int i = 0; i < ids.length; i++) ids[i] = idList.get(i).intValue();
        List<Dictionary.Word> words = Dictionary.index(ids, wordList.toArray(new String[0]));
        Map<Integer, Dictionary.Word> byId = new HashMap<Integer, Dictionary.Word>();
        for (Dictionary.Word w : words) byId.put(Integer.valueOf(w.id), w);
        Dictionary.Finder finder = new Dictionary.Finder(words);

        Map<String, Integer> sizes = new HashMap<String, Integer>();
        rs = st.executeQuery("SELECT book_id, chapter, MAX(verse_number) FROM Verses GROUP BY book_id, chapter");
        while (rs.next()) sizes.put(rs.getInt(1) + ":" + rs.getInt(2), Integer.valueOf(rs.getInt(3)));
        Map<String, String> verses = new HashMap<String, String>();
        rs = st.executeQuery("SELECT book_id, chapter, verse_number, text FROM Verses WHERE text LIKE '%(%'");
        while (rs.next()) verses.put(rs.getInt(1) + ":" + rs.getInt(2) + ":" + rs.getInt(3), rs.getString(4));
        db.close();

        Map<Integer, List<List<BibleRefs.Segment>>> parsed = new HashMap<Integer, List<List<BibleRefs.Segment>>>();
        int lines = 0;
        List<String> wrong = new ArrayList<String>();
        BufferedReader in = new BufferedReader(new InputStreamReader(
                DictionaryParityTest.class.getResourceAsStream("/dictionary-parity.txt"), "UTF-8"));
        for (String line; (line = in.readLine()) != null; ) {
            if (line.startsWith("#") || line.length() == 0) continue;
            String[] f = line.split("\t", -1);
            String actual;
            if (f[0].equals("K")) {
                Dictionary.Word w = byId.get(Integer.valueOf(f[1]));
                actual = "K\t" + w.id + "\t" + clean(w.main) + "\t" + clean(w.detail) + "\t" + join(w.keys, "|");
            } else if (f[0].equals("LETTERS")) {
                actual = "LETTERS\t" + join(Dictionary.letters(words), "");
            } else if (f[0].equals("S")) {
                actual = "S\t" + f[1] + "\t" + ids(Dictionary.search(words, f[1]));
            } else if (f[0].equals("F")) {
                actual = "F\t" + f[1] + "\t" + ids(Dictionary.fuzzy(words, f[1], 20));
            } else if (f[0].equals("P")) {
                List<List<BibleRefs.Segment>> ps = paragraphs(parsed, texts, Integer.valueOf(f[1]), finder);
                actual = "P\t" + f[1] + "\t" + f[2] + "\t" + encode(ps.get(Integer.parseInt(f[2])), sizes);
            } else if (f[0].equals("D")) {
                Dictionary.Word w = byId.get(Integer.valueOf(f[1]));
                actual = "D\t" + f[1] + "\t" + encode(Dictionary.parseParagraph(w.detail, finder), sizes);
            } else if (f[0].equals("LINKED")) {
                int id = Integer.parseInt(f[1]);
                actual = "LINKED\t" + id + "\t"
                        + join(Dictionary.linkedEntries(paragraphs(parsed, texts, Integer.valueOf(id), finder), id), ",");
            } else if (f[0].equals("I")) {
                actual = "I\t" + f[1] + "\t" + encode(BibleRefs.parseInline(verses.get(f[1])), null);
            } else {
                actual = "? " + f[0];
            }
            lines++;
            if (!actual.equals(line) && wrong.size() < 15) wrong.add("expected " + line + "\n     got " + actual);
        }
        in.close();
        assertTrue("fixture lines read: " + lines, lines > 15000);
        assertEquals(join(wrong, "\n"), 0, wrong.size());
    }

    /** The entry's paragraphs as the entry screen splits them: on \n, the blank ones dropped. */
    private static List<List<BibleRefs.Segment>> paragraphs(Map<Integer, List<List<BibleRefs.Segment>>> cache,
                                                           Map<Integer, String> texts, Integer id,
                                                           Dictionary.Finder finder) {
        List<List<BibleRefs.Segment>> ps = cache.get(id);
        if (ps != null) return ps;
        ps = new ArrayList<List<BibleRefs.Segment>>();
        for (String p : texts.get(id).split("\n", -1)) {
            if (NOT_BLANK.matcher(p).find()) ps.add(Dictionary.parseParagraph(p, finder));
        }
        cache.put(id, ps);
        return ps;
    }

    /** As the fixture script: kind,start,end and, for a ref, its verses and its resolution (or x); for a link, the entry. */
    private static String encode(List<BibleRefs.Segment> segments, Map<String, Integer> sizes) {
        StringBuilder s = new StringBuilder();
        for (BibleRefs.Segment g : segments) {
            if (s.length() > 0) s.append(';');
            s.append(g.kind).append(',').append(g.start).append(',').append(g.end);
            if (g.kind == 'r') {
                s.append(',').append(g.bookId).append(',').append(g.chapter).append(',').append(g.verseStart)
                        .append(',').append(g.verseEnd);
                if (sizes != null) {
                    int[] r = Dictionary.resolveRef(g, sizes);
                    s.append(',').append(r == null ? "x" : String.valueOf(r[1]));
                }
            } else if (g.kind == 'e') {
                s.append(',').append(g.entryId);
            }
        }
        return s.toString();
    }

    private static String clean(String s) {
        return s.replace('\t', ' ').replace('\n', ' ');
    }

    private static String ids(List<Dictionary.Word> words) {
        StringBuilder s = new StringBuilder();
        for (Dictionary.Word w : words) {
            if (s.length() > 0) s.append(',');
            s.append(w.id);
        }
        return s.toString();
    }

    private static String join(List<?> items, String sep) {
        StringBuilder s = new StringBuilder();
        for (Object o : items) {
            if (s.length() > 0) s.append(sep);
            s.append(o);
        }
        return s.toString();
    }
}
