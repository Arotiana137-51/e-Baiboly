package com.ebaiboly.ancien;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * The reader's verse text (VerseText) and the highlight pen (Marks) against
 * what the RN code gives for the same input: reader-text.txt, written by
 * scripts/readerTextFixtures.mjs.
 */
public class ReaderTextTest {
    private static final String RS = "\u001E";

    private static List<String[]> cases() throws Exception {
        List<String[]> out = new ArrayList<String[]>();
        BufferedReader in = new BufferedReader(new InputStreamReader(
                ReaderTextTest.class.getResourceAsStream("/reader-text.txt"), "UTF-8"));
        try {
            String line;
            while ((line = in.readLine()) != null) {
                if (line.startsWith("#") || line.length() == 0) continue;
                String[] f = line.split("\t", -1);
                for (int i = 0; i < f.length; i++) f[i] = unescape(f[i]);
                out.add(f);
            }
        } finally {
            in.close();
        }
        return out;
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

    private static String join(List<?> items, String sep) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < items.size(); i++) b.append(i > 0 ? sep : "").append(items.get(i));
        return b.toString();
    }

    @Test
    public void versesReadAsInTheRnApp() throws Exception {
        List<String> failures = new ArrayList<String>();
        int checked = 0;
        for (String[] c : cases()) {
            if (!"display".equals(c[0])) continue;
            String title = c[2].length() == 0 ? null : c[2];
            VerseText.Display d = VerseText.verse(Integer.parseInt(c[1]), c[3], title);
            String actual = d.text + "\t" + join(d.lines, RS) + "\t" + join(d.italicLines, ",") + "\t"
                    + join(d.footnotes, RS) + "\t" + (d.title == null ? "" : d.title);
            String expected = c[4] + "\t" + c[5] + "\t" + c[6] + "\t" + c[7] + "\t" + c[8];
            checked++;
            if (!expected.equals(actual)) {
                failures.add("verse \"" + c[3] + "\"\n  RN:   " + expected.replace("\n", "\\n")
                        + "\n  Java: " + actual.replace("\n", "\\n"));
            }
        }
        report(failures, checked, "verses");
    }

    private static String show(List<Marks.Mark> marks) {
        List<Marks.Mark> sorted = new ArrayList<Marks.Mark>(marks);
        Collections.sort(sorted, new Comparator<Marks.Mark>() {
            public int compare(Marks.Mark a, Marks.Mark b) {
                if (a.start != b.start) return a.start - b.start;
                if (a.end != b.end) return a.end - b.end;
                int s = a.style.compareTo(b.style);
                if (s != 0) return s;
                return String.valueOf(a.color).compareTo(String.valueOf(b.color));
            }
        });
        StringBuilder b = new StringBuilder();
        for (Marks.Mark m : sorted) {
            if (b.length() > 0) b.append(';');
            b.append(m.start).append(',').append(m.end).append(',').append(m.style).append(',')
                    .append(m.color == null ? "" : m.color);
        }
        return b.toString();
    }

    @Test
    public void markEditsAsInTheRnApp() throws Exception {
        List<String> failures = new ArrayList<String>();
        int checked = 0;
        for (String[] c : cases()) {
            if (!"marks".equals(c[0])) continue;
            String[] ops = c[1].split("\\|", -1), expected = c[2].split("\\|", -1);
            List<Marks.Mark> marks = new ArrayList<Marks.Mark>();
            for (int k = 0; k < ops.length; k++) {
                String[] op = ops[k].split(",", -1);
                int start = Integer.parseInt(op[1]), end = Integer.parseInt(op[2]);
                marks = "erase".equals(op[0]) ? Marks.erase(marks, start, end)
                        : Marks.apply(marks, start, end, op[0], op[3].length() == 0 ? null : op[3]);
                String[] probe = expected[k].split("#", -1)[1].split(",", -1);
                Marks.Current cur = Marks.current(marks, Integer.parseInt(probe[0]), Integer.parseInt(probe[1]));
                String actual = show(marks) + "#" + probe[0] + "," + probe[1] + "," + (cur.color == null ? "" : cur.color)
                        + "," + (cur.bold ? 1 : 0) + "," + (cur.italic ? 1 : 0) + "," + (cur.underline ? 1 : 0);
                checked++;
                if (!expected[k].equals(actual)) {
                    failures.add("after " + join(java.util.Arrays.asList(ops).subList(0, k + 1), " | ")
                            + "\n  RN:   " + expected[k] + "\n  Java: " + actual);
                    break;
                }
            }
        }
        report(failures, checked, "mark edits");
    }

    private static void report(List<String> failures, int checked, String what) {
        if (!failures.isEmpty()) {
            StringBuilder m = new StringBuilder(failures.size() + " of " + checked + " " + what + " differ:\n");
            for (int i = 0; i < Math.min(40, failures.size()); i++) m.append(failures.get(i)).append('\n');
            System.out.println(m);
        }
        assertEquals(what + " that differ from the RN app", 0, failures.size());
    }
}
