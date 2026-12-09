package com.ebaiboly.ancien;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The verse as the reader shows it, ported line for line from
 * bibleTextUtils.tsx (normalizeTextPreservingMarkers,
 * processBibleTextWithMetadataForReader, flattenBibleTextForReader,
 * extractBracketFootnotes) and chapterMarks.ts (buildVerseDisplay). The
 * highlights count their offsets in this text, so it must match the RN app
 * character for character: ReaderTextTest checks it against the RN code.
 *
 * JavaScript's \s and trim() take Unicode spaces and leave control
 * characters alone, unlike Java's: WS and trim() below spell them out.
 */
final class VerseText {
    static final char ITALIC_START = '\u0002', ITALIC_END = '\u0003', BLOCK_ITALIC = '\u0004';
    static final int PSALMS = 19, PROVERBS = 20;

    /** JavaScript's \s. */
    private static final String WS = "[\\t\\n\\u000B\\f\\r \\u00A0\\u1680\\u2000-\\u200A\\u2028\\u2029\\u202F\\u205F\\u3000\\uFEFF]";
    private static final String L = "[A-Za-z\\u00C0-\\u00FF]";

    private static Pattern p(String regex) {
        return Pattern.compile(regex);
    }

    private static final Pattern TABS = p("[\\t\\f\\u000B]+"), SPACES2 = p("[ ]{2,}"),
            BEFORE_PUNCT = p(WS + "+([,.;:!?])"), AFTER_PUNCT = p("([,.;:!?])(?=[A-Za-z0-9\\u00C0-\\u00FF])"),
            BEFORE_CLOSE = p(WS + "+([\\u00BB\"'])"), AFTER_OPEN = p("([\\u00AB\"'])(?![ \\n])"),
            APOSTROPHE = p("(" + L + ")" + WS + "*'" + WS + "*(" + L + ")"),
            OPEN_PAREN = p(WS + "*\\(" + WS + "*"), CLOSE_PAREN = p(WS + "*\\)" + WS + "*"),
            OPEN_BRACKET = p(WS + "*\\[" + WS + "*"), CLOSE_BRACKET = p(WS + "*\\]" + WS + "*"),
            HYPHEN = p("(" + L + ")" + WS + "*-" + WS + "*(" + L + ")"), AROUND_BREAK = p(WS + "*\\n" + WS + "*"),
            LIST = p("([),.])\\n\\n- "), BREAKS4 = p("\\n{4,}"), PERCENT = p("([0-9])" + WS + "*%" + WS + "*"),
            UNICODE_SPACES = p("[\\u00A0\\u2000-\\u200A\\u202F\\u205F\\u3000]");

    private static final Pattern BLOCK_N = Pattern.compile("<\\s*n\\s*>\\s*\\[(.*?)\\]\\s*<\\s*/\\s*n\\s*>",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL),
            INLINE_N = Pattern.compile("<\\s*n\\s*>(.*?)<\\s*/\\s*n\\s*>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL),
            BR_SLASH = Pattern.compile("<\\s*br\\s*/\\s*>", Pattern.CASE_INSENSITIVE),
            BR = Pattern.compile("<\\s*br\\s*>", Pattern.CASE_INSENSITIVE),
            P_END = Pattern.compile("<\\s*/\\s*p\\s*>", Pattern.CASE_INSENSITIVE),
            P_START = Pattern.compile("<\\s*p\\s*>", Pattern.CASE_INSENSITIVE),
            TAG = p("<[^>]*>"), FOOTNOTE = p("\\[\\*([^\\]]+)\\]");

    private static boolean jsSpace(char c) {
        return c == '\t' || c == '\n' || c == 0x0B || c == '\f' || c == '\r' || c == ' ' || c == 0xA0 || c == 0x1680
                || (c >= 0x2000 && c <= 0x200A) || c == 0x2028 || c == 0x2029 || c == 0x202F || c == 0x205F
                || c == 0x3000 || c == 0xFEFF;
    }

    /** String.prototype.trim. */
    static String trim(String s) {
        int a = 0, b = s.length();
        while (a < b && jsSpace(s.charAt(a))) a++;
        while (b > a && jsSpace(s.charAt(b - 1))) b--;
        return s.substring(a, b);
    }

    private static String rep(Pattern p, String s, String replacement) {
        return p.matcher(s).replaceAll(replacement);
    }

    static String normalizeTextPreservingMarkers(String input) {
        if (input == null || input.length() == 0) return "";
        String start = "__ITALIC_START__", end = "__ITALIC_END__";
        String s = input.replace(String.valueOf(ITALIC_START), start).replace(String.valueOf(ITALIC_END), end);
        s = rep(TABS, s, " ");
        s = rep(SPACES2, s, " ");
        s = trim(s);
        s = rep(BEFORE_PUNCT, s, "$1");
        s = rep(AFTER_PUNCT, s, "$1 ");
        s = rep(BEFORE_CLOSE, s, "$1");
        s = rep(AFTER_OPEN, s, "$1 ");
        s = rep(APOSTROPHE, s, "$1'$2");
        s = rep(OPEN_PAREN, s, " (");
        s = rep(CLOSE_PAREN, s, ") ");
        s = rep(OPEN_BRACKET, s, " [");
        s = rep(CLOSE_BRACKET, s, "] ");
        s = rep(HYPHEN, s, "$1-$2");
        s = rep(SPACES2, s, " ");
        s = rep(AROUND_BREAK, s, "\n");
        s = rep(LIST, s, "$1\n\n\n- ");
        s = rep(BREAKS4, s, "\n\n");
        s = rep(PERCENT, s, "$1%");
        s = rep(UNICODE_SPACES, s, " ");
        s = rep(SPACES2, s, " ");
        s = trim(s);
        return s.replace(start, String.valueOf(ITALIC_START)).replace(end, String.valueOf(ITALIC_END));
    }

    /** Lines of the verse (inline italics as markers) and which ones are block italics. */
    static final class Lines {
        final List<String> lines = new ArrayList<String>();
        final List<Integer> italic = new ArrayList<Integer>();
    }

    static Lines process(String text) {
        Lines out = new Lines();
        if (text == null) return out;
        Matcher m = BLOCK_N.matcher(text);
        StringBuffer b = new StringBuffer();
        while (m.find()) {
            m.appendReplacement(b, Matcher.quoteReplacement("\n" + BLOCK_ITALIC + trim(m.group(1)) + "\n"));
        }
        m.appendTail(b);
        String s = rep(INLINE_N, b.toString(), Matcher.quoteReplacement(String.valueOf(ITALIC_START)) + "$1"
                + Matcher.quoteReplacement(String.valueOf(ITALIC_END)));
        s = rep(BR_SLASH, s, "\n");
        s = rep(BR, s, "\n");
        s = rep(P_END, s, "\n");
        s = rep(P_START, s, "\n");
        s = rep(TAG, s, " ");
        s = s.replace("\r\n", "\n");
        s = rep(p("[ \\t\\f\\u000B]+"), s, " ");
        s = rep(p("\\n[ \\t]+"), s, "\n");
        s = rep(p("[ \\t]+\\n"), s, "\n");
        s = rep(p("\\n{3,}"), s, "\n\n");
        s = trim(s);
        if (s.length() == 0) return out;
        for (String raw : s.split("\n", -1)) {
            String t = normalizeTextPreservingMarkers(raw);
            if (t.length() == 0) continue;
            if (t.charAt(0) == BLOCK_ITALIC) {
                String content = normalizeTextPreservingMarkers(t.substring(1));
                if (content.length() == 0) continue;
                out.italic.add(Integer.valueOf(out.lines.size()));
                out.lines.add(content);
                continue;
            }
            out.lines.add(t);
        }
        return out;
    }

    static String flatten(String text) {
        if (text == null || text.length() == 0) return "";
        Lines l = process(text);
        if (l.lines.isEmpty()) return "";
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < l.lines.size(); i++) {
            String line = l.lines.get(i);
            if (line.length() == 0) continue;
            boolean endsWithBreak = out.length() > 0 && out.charAt(out.length() - 1) == '\n';
            if (l.italic.contains(Integer.valueOf(i))) {
                if (out.length() > 0 && !endsWithBreak) out.append('\n');
                out.append(trim(line)).append('\n');
                continue;
            }
            if (out.length() > 0 && !endsWithBreak) out.append(' ');
            out.append(trim(line));
        }
        return normalizeTextPreservingMarkers(trim(rep(SPACES2, out.toString(), " ")));
    }

    /** buildVerseDisplay: what the reader shows of one verse. */
    static final class Display {
        /** The words, lines joined by "\n", without italic markers: what the marks count in. */
        String text = "";
        /** The lines with their italic markers, and the block-italic ones. */
        List<String> lines = new ArrayList<String>();
        List<Integer> italicLines = new ArrayList<Integer>();
        String title;
        final List<String> footnotes = new ArrayList<String>();
    }

    static String stripMarkers(String s) {
        return s.replace(String.valueOf(ITALIC_START), "").replace(String.valueOf(ITALIC_END), "");
    }

    /** extractBracketFootnotes(text).textWithoutFootnotes: the [*...] notes taken out, spaces tidied. */
    static String withoutFootnotes(String text) {
        if (text == null || text.length() == 0) return "";
        return normalizeTextPreservingMarkers(trim(rep(SPACES2, rep(FOOTNOTE, text, ""), " ")));
    }

    /** text and title already through the Jesosy / Jesoa choice (transformText). */
    static Display verse(int bookId, String text, String title) {
        Display d = new Display();
        boolean psalmsOrProverbs = bookId == PSALMS || bookId == PROVERBS;
        boolean hasTitle = title != null && trim(title).length() > 0;
        String reader = !psalmsOrProverbs && !hasTitle ? flatten(text) : text;
        // extractBracketFootnotes
        String withoutFootnotes = "";
        if (reader != null && reader.length() > 0) {
            Matcher m = FOOTNOTE.matcher(reader);
            while (m.find()) {
                String content = trim(m.group(1));
                if (content.length() > 0) d.footnotes.add(content);
            }
            withoutFootnotes = normalizeTextPreservingMarkers(trim(rep(SPACES2, rep(FOOTNOTE, reader, ""), " ")));
        }
        Lines l = process(withoutFootnotes);
        d.lines = l.lines;
        d.italicLines = l.italic;
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < l.lines.size(); i++) {
            if (i > 0) b.append('\n');
            b.append(stripMarkers(l.lines.get(i)));
        }
        d.text = b.toString();
        d.title = hasTitle ? trim(title) : null;
        return d;
    }

    private VerseText() {}
}
