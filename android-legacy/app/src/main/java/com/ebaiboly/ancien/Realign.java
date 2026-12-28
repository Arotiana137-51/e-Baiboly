package com.ebaiboly.ancien;

import java.util.ArrayList;
import java.util.List;

/**
 * Moves the marks with their words when the text changed under them (a fix
 * from the site, a newer app, Jesosy / Jesoa): realignMarks.ts, line for line.
 * RealignTest checks it against the RN code.
 */
final class Realign {
    private static final int MAX_PAIRS = 1000000;

    /** A verse or stanza: its number, where it starts in the chapter text, its words. */
    static final class Verse {
        final int number, start;
        final String text;

        Verse(int number, int start, String text) {
            this.number = number;
            this.start = start;
            this.text = text;
        }
    }

    /** markedVerses: those the marks touch. */
    static List<Verse> marked(List<Marks.Mark> marks, List<Verse> verses) {
        List<Verse> out = new ArrayList<Verse>();
        for (Verse v : verses) {
            for (Marks.Mark m : marks) {
                if (m.start <= v.start + v.text.length() && m.end >= v.start) {
                    out.add(v);
                    break;
                }
            }
        }
        return out;
    }

    private static boolean word(char c) {
        return c >= '0' && c <= '9' || c >= 'A' && c <= 'Z' || c >= 'a' && c <= 'z' || c >= 0xC0 && c <= 0x24F;
    }

    /** Whole words, and every other character on its own. */
    private static List<String> tokenize(String s) {
        List<String> out = new ArrayList<String>();
        int i = 0;
        while (i < s.length()) {
            int from = i++;
            if (word(s.charAt(from))) while (i < s.length() && word(s.charAt(i))) i++;
            out.add(s.substring(from, i));
        }
        return out;
    }

    private static int length(List<String> tokens, int from, int to) {
        int n = 0;
        for (int i = from; i < to; i++) n += tokens.get(i).length();
        return n;
    }

    /** diffGaps: {oldStart, oldEnd, newStart, newEnd} of each stretch that differs, in order. */
    private static List<int[]> gaps(String oldText, String newText) {
        List<String> a = tokenize(oldText), b = tokenize(newText);
        int head = 0, aEnd = a.size(), bEnd = b.size();
        while (head < aEnd && head < bEnd && a.get(head).equals(b.get(head))) head++;
        while (aEnd > head && bEnd > head && a.get(aEnd - 1).equals(b.get(bEnd - 1))) {
            aEnd--;
            bEnd--;
        }
        int n = aEnd - head, m = bEnd - head;
        int[][] common = (long) n * m <= MAX_PAIRS ? new int[n + 1][m + 1] : null;
        if (common != null) {
            for (int i = n - 1; i >= 0; i--) {
                for (int j = m - 1; j >= 0; j--) {
                    common[i][j] = a.get(head + i).equals(b.get(head + j)) ? common[i + 1][j + 1] + 1
                            : Math.max(common[i + 1][j], common[i][j + 1]);
                }
            }
        }
        List<int[]> out = new ArrayList<int[]>();
        int i = 0, j = 0, oldAt = length(a, 0, head), newAt = oldAt;
        while (i < n || j < m) {
            if (common != null && i < n && j < m && a.get(head + i).equals(b.get(head + j))) {
                oldAt += a.get(head + i++).length();
                newAt += b.get(head + j++).length();
                continue;
            }
            int fromI = i, fromJ = j;
            while ((i < n || j < m)
                    && !(common != null && i < n && j < m && a.get(head + i).equals(b.get(head + j)))) {
                if (j >= m || i < n && (common == null || common[i + 1][j] >= common[i][j + 1])) i++;
                else j++;
            }
            int[] gap = {oldAt, oldAt + length(a, head + fromI, head + i),
                    newAt, newAt + length(b, head + fromJ, head + j)};
            out.add(gap);
            oldAt = gap[1];
            newAt = gap[3];
        }
        return out;
    }

    /** moveEdge: text added right at the edge stays out of the mark; a word replaced inside it stays in. */
    private static int edge(List<int[]> gaps, int at, boolean end) {
        int shift = 0;
        for (int[] g : gaps) {
            if (at < g[0]) break;
            if (at <= g[1]) {
                if (g[0] == g[1]) return end ? g[2] : g[3];
                if (at == g[1]) return g[3];
                return g[2] + Math.min(at - g[0], g[3] - g[2]);
            }
            shift = g[3] - g[1];
        }
        return at + shift;
    }

    private static Verse numbered(List<Verse> verses, int number) {
        for (Verse v : verses) if (v.number == number) return v;
        return null;
    }

    /** Where an offset goes, -1 when its verse is unknown. */
    private static int move(List<Verse> before, List<Verse> now, int at, boolean end) {
        Verse found = null;
        for (Verse v : before) if (end ? v.start < at : v.start <= at) found = v;
        if (found == null || at > found.start + found.text.length()) return -1;
        Verse today = numbered(now, found.number);
        return today == null ? -1 : today.start + edge(gaps(found.text, today.text), at - found.start, end);
    }

    /**
     * realignMarks: the marks on today's text, or null when nothing moved. A mark whose words
     * are all gone is dropped; one whose verse is unknown stays where it was.
     */
    static List<Marks.Mark> move(List<Marks.Mark> marks, List<Verse> before, List<Verse> now) {
        boolean same = true;
        for (Verse v : before) {
            Verse today = numbered(now, v.number);
            if (today == null || today.start != v.start || !today.text.equals(v.text)) same = false;
        }
        if (same) return null;
        List<Marks.Mark> out = new ArrayList<Marks.Mark>();
        for (Marks.Mark m : marks) {
            int start = move(before, now, m.start, false), end = move(before, now, m.end, true);
            if (start < 0 || end < 0) out.add(m);
            else if (end > start) out.add(m.with(m.id, start, end));
        }
        return out;
    }

    private Realign() {}
}
