package com.ebaiboly.ancien;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * bibleRefs.ts: the book names as stored in Books, and the parenthesized
 * "(Isaia 7:14)" refs of verse text as tappable segments (lot 10c).
 * Checked against the RN code by DictionaryParityTest.
 */
final class BibleRefs {
    /** JavaScript's \s (Java's \s is ASCII only). */
    static final String S = "[\\t\\n\\x0B\\f\\r \\u00A0\\u1680\\u2000-\\u200A\\u2028\\u2029\\u202F\\u205F\\u3000\\uFEFF]";
    /** JavaScript's \S. */
    static final String NOT_S = "[^\\t\\n\\x0B\\f\\r \\u00A0\\u1680\\u2000-\\u200A\\u2028\\u2029\\u202F\\u205F\\u3000\\uFEFF]";

    /** BOOKS: Books.name by id (index + 1). */
    static final String[] BOOKS = {"Genesisy", "Eksodosy", "Levitikosy", "Nomery", "Deoteronomia", "Josoa",
            "Mpitsara", "Rota", "I Samoela", "II Samoela", "I Mpanjaka", "II Mpanjaka", "I Tantara", "II Tantara",
            "Ezra", "Nehemia", "Estera", "Joba", "Salamo", "Ohabolana", "Mpitoriteny", "Tonon-kiran'i Solomona",
            "Isaia", "Jeremia", "Fitomaniana", "Ezekiela", "Daniela", "Hosea", "Joela", "Amosa", "Obadia", "Jona",
            "Mika", "Nahoma", "Habakoka", "Zefania", "Hagay", "Zakaria", "Malakia", "Matio", "Marka", "Lioka",
            "Jaona", "Asan'ny Apostoly", "Romana", "I Korintiana", "II Korintiana", "Galatiana", "Efesiana",
            "Filipiana", "Kolosiana", "I Tesaloniana", "II Tesaloniana", "I Timoty", "II Timoty", "Titosy",
            "Filemona", "Hebreo", "Jakoba", "I Petera", "II Petera", "I Jaona", "II Jaona", "III Jaona", "Joda",
            "Apokalypsy"};

    /** A piece of text: plain ('p'), a Bible ref ('r') or a link to a dictionary entry ('e'), as offsets. */
    static final class Segment {
        final char kind;
        final int start, end;
        int bookId, chapter, verseStart, verseEnd, entryId;

        Segment(char kind, int start, int end) {
            this.kind = kind;
            this.start = start;
            this.end = end;
        }
    }

    /** Names sorted longest first (a stable sort, as Array.sort), each quoted, joined as alternatives. */
    static String alternation(List<String> names) {
        List<String> sorted = new ArrayList<String>(names);
        Collections.sort(sorted, new Comparator<String>() {
            public int compare(String a, String b) {
                return b.length() - a.length();
            }
        });
        StringBuilder s = new StringBuilder();
        for (String n : sorted) {
            if (s.length() > 0) s.append('|');
            s.append(Pattern.quote(n));
        }
        return s.toString();
    }

    private static List<String> books() {
        List<String> l = new ArrayList<String>();
        Collections.addAll(l, BOOKS);
        return l;
    }

    private static final Pattern REF = Pattern.compile("\\((" + alternation(books()) + ")" + S + "+(\\d+)[:.]" + S
            + "*(\\d+)(?:" + S + "*[-–]" + S + "*(\\d+))?\\)");

    /** A run of digits as a number, capped instead of overflowing (parseInt never throws). */
    static int num(String digits) {
        try {
            return Integer.parseInt(digits);
        } catch (NumberFormatException e) {
            return Integer.MAX_VALUE;
        }
    }

    static int bookId(String name) {
        for (int i = 0; i < BOOKS.length; i++) if (BOOKS[i].equals(name)) return i + 1;
        return 0;
    }

    /** parseInlineBibleRefs: plain and ref segments that cover the text end to end. */
    static List<Segment> parseInline(String text) {
        List<Segment> out = new ArrayList<Segment>();
        if (text == null || text.length() == 0) return out;
        int last = 0;
        Matcher m = REF.matcher(text);
        while (m.find()) {
            if (m.start() > last) out.add(new Segment('p', last, m.start()));
            int chapter = num(m.group(2)), a = num(m.group(3));
            int b = m.group(4) != null && m.group(4).length() > 0 ? num(m.group(4)) : a;
            Segment r = new Segment('r', m.start(), m.end());
            r.bookId = bookId(m.group(1));
            r.chapter = chapter;
            r.verseStart = Math.min(a, b);
            r.verseEnd = Math.max(a, b);
            out.add(r);
            last = m.end();
        }
        if (last < text.length()) out.add(new Segment('p', last, text.length()));
        if (out.isEmpty()) out.add(new Segment('p', 0, text.length()));
        return out;
    }

    private BibleRefs() {}
}
