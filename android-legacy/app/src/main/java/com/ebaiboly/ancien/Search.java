package com.ebaiboly.ancien;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The RN app's search (useBibleSearch.ts, useHymnSearch.ts, searchNormalize.ts,
 * searchSynonyms.ts) over the Ancien databases, which have no FTS5: the same
 * MATCH expressions are run as LIKE on the *Plain tables, and FTS5's bm25()
 * is computed here with the same formula, so results come in the same order.
 *
 * Plain Java (no android.*) so the JVM tests run it against the real
 * databases: see app/src/test and scripts/searchParityFixtures.py.
 */
final class Search {
    /** The few database calls the engine needs: Android's SQLiteDatabase, or JDBC in tests. */
    interface Sql {
        Rows query(String sql, String[] args);
    }

    interface Rows {
        boolean next();

        String text(int column);

        long number(int column);

        boolean isNull(int column);

        void close();
    }

    // ---- Results, as the RN hooks return them ----

    static final class BibleBook {
        int bookId;
        String bookName;
        String testament;
        int verseCount;
        int chapter, verse;
        String text;
        double score;
    }

    static final class BibleVerse {
        int bookId, chapter, verse;
        String bookName, text;
    }

    static final class HymnVerse {
        final int verse;
        final String text;

        HymnVerse(int verse, String text) {
            this.verse = verse;
            this.text = text;
        }
    }

    static final class Hymn {
        String id, category, title, authors;
        int number;
        String matchedVerse;
        int verseNumber = -1;
        final List<HymnVerse> matchedVerses = new ArrayList<HymnVerse>();
    }

    // ---- Normalization (searchNormalize.ts) ----

    /** normalizeForFtsQuery: lowercase, no diacritics, punctuation to spaces, spaces collapsed. */
    static String normalizeQuery(String raw) {
        return normalize(raw, false);
    }

    /** normalizeForFtsContent: the same, keeping only a-z and 0-9 (what the *Plain columns hold). */
    static String normalizeContent(String raw) {
        return normalize(raw, true);
    }

    private static String normalize(String raw, boolean asciiOnly) {
        if (raw == null || raw.length() == 0) return "";
        String lower = raw.toLowerCase(Locale.ENGLISH);
        StringBuilder out = new StringBuilder(lower.length());
        boolean space = true; // drops leading spaces and collapses runs
        for (int i = 0; i < lower.length(); i++) {
            char c = lower.charAt(i);
            if (c >= 0x300 && c <= 0x36F) continue; // combining marks
            c = baseLetter(c);
            boolean keep = asciiOnly ? (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')
                    : Character.isLetterOrDigit(c);
            if (!keep) {
                if (!space) out.append(' ');
                space = true;
            } else {
                out.append(c);
                space = false;
            }
        }
        int end = out.length();
        if (end > 0 && out.charAt(end - 1) == ' ') out.setLength(end - 1);
        return out.toString();
    }

    // NFD then dropping marks, for every lowercase letter of U+00C0-024F and
    // U+1E00-1EFF that NFD splits into an ASCII letter and marks. java.text.Normalizer only exists from Android 2.3.
    private static final String ACCENTED =
            "àáâãäåçèéêëìíîïñòóôõöùúûüýÿāăąćĉċčďēĕėęěĝğġģĥĩīĭįĵķĺļľńņňōŏőŕŗřśŝşšţťũūŭůűųŵŷźżžơưǎǐǒǔǖǘǚǜǟǡǧǩǫǭǰǵǹǻȁȃȅȇȉȋȍȏȑȓȕȗșțȟȧȩȫȭȯȱȳḁḃḅḇḉḋḍḏḑḓḕḗḙḛḝḟḡḣḥḧḩḫḭḯḱḳḵḷḹḻḽḿṁṃṅṇṉṋṍṏṑṓṕṗṙṛṝṟṡṣṥṧṩṫṭṯṱṳṵṷṹṻṽṿẁẃẅẇẉẋẍẏẑẓẕẖẗẘẙạảấầẩẫậắằẳẵặẹẻẽếềểễệỉịọỏốồổỗộớờởỡợụủứừửữựỳỵỷỹ";
    private static final String BASE =
            "aaaaaaceeeeiiiinooooouuuuyyaaaccccdeeeeegggghiiiijklllnnnooorrrssssttuuuuuuwyzzzouaiouuuuuaagkoojgnaaaeeiioorruusthaeooooyabbbcdddddeeeeefghhhhhiikkkllllmmmnnnnoooopprrrrsssssttttuuuuuvvwwwwwxxyzzzhtwyaaaaaaaaaaaaeeeeeeeeiioooooooooooouuuuuuuyyyy";

    static char baseLetter(char c) {
        if (c < 0xC0) return c;
        int i = ACCENTED.indexOf(c);
        return i < 0 ? c : BASE.charAt(i);
    }

    // ---- Highlight (searchHighlight.ts) ----

    /**
     * findHighlightRanges: where the words of the query fall in text, as
     * {start, end} pairs, each widened to its whole word, merged when they
     * touch. With wholeWord, only words the query covers exactly.
     * normalizedQuery is normalizeForHighlight(query), i.e. normalizeContent.
     */
    static List<int[]> highlightRanges(String text, String normalizedQuery, boolean wholeWord) {
        List<int[]> raw = new ArrayList<int[]>();
        if (text == null || text.length() == 0 || normalizedQuery == null) return raw;
        // One folded char per char of text: a-z / 0-9 or a space.
        char[] folded = new char[text.length()];
        for (int i = 0; i < folded.length; i++) {
            char c = baseLetter(Character.toLowerCase(text.charAt(i)));
            folded[i] = (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') ? c : ' ';
        }
        String flat = new String(folded);
        for (String token : normalizedQuery.split(" ")) {
            if (token.length() == 0) continue;
            int from = 0;
            while (from <= flat.length()) {
                int idx = flat.indexOf(token, from);
                if (idx < 0) break;
                int start = idx, end = idx + token.length();
                while (start > 0 && folded[start - 1] != ' ') start--;
                while (end < folded.length && folded[end] != ' ') end++;
                if (end > start && (!wholeWord || (start == idx && end == idx + token.length()))) {
                    raw.add(new int[]{start, end});
                }
                from = idx + token.length();
            }
        }
        Collections.sort(raw, new Comparator<int[]>() {
            public int compare(int[] a, int[] b) {
                return a[0] - b[0];
            }
        });
        List<int[]> merged = new ArrayList<int[]>();
        for (int[] r : raw) {
            int[] last = merged.isEmpty() ? null : merged.get(merged.size() - 1);
            if (last != null && r[0] <= last[1]) last[1] = Math.max(last[1], r[1]);
            else merged.add(new int[]{r[0], r[1]});
        }
        return merged;
    }

    // ---- Query expressions (makeFtsPrefixQuery and friends) ----

    /** An FTS5 expression: AND / OR of phrases; a phrase is words in a row, the last maybe a prefix. */
    static final class Expr {
        final int kind; // 0 phrase, 1 AND, 2 OR
        final String[] words;
        final boolean prefix;
        final List<Expr> parts;
        /** makeFtsPrefixQuery writes each OR branch in parentheses; the other builders don't. */
        private boolean wrap;

        private Expr(int kind, String[] words, boolean prefix, List<Expr> parts) {
            this.kind = kind;
            this.words = words;
            this.prefix = prefix;
            this.parts = parts;
        }

        Expr wrapped() {
            wrap = true;
            return this;
        }

        static Expr phrase(String text, boolean prefix) {
            return new Expr(0, text.split(" "), prefix, null);
        }

        static Expr all(List<Expr> parts) {
            return parts.size() == 1 ? parts.get(0) : new Expr(1, null, false, parts);
        }

        static Expr any(List<Expr> parts) {
            return parts.size() == 1 ? parts.get(0) : new Expr(2, null, false, parts);
        }

        /** The text FTS5 would get, for tests and logs. */
        public String toString() {
            if (kind == 0) {
                String s = join(words, " ");
                return words.length > 1 ? "\"" + s + "\"" : prefix ? s + "*" : s;
            }
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < parts.size(); i++) {
                if (i > 0) b.append(kind == 1 ? " AND " : " OR ");
                Expr e = parts.get(i);
                b.append(e.kind == 0 && !wrap ? e.toString() : "(" + e + ")");
            }
            return b.toString();
        }

        /** Phrases in the order FTS5 numbers them (duplicates kept: bm25 counts each). */
        void phrases(List<Expr> out) {
            if (kind == 0) out.add(this);
            else for (int i = 0; i < parts.size(); i++) parts.get(i).phrases(out);
        }
    }

    private static List<String> tokens(String normalized) {
        List<String> out = new ArrayList<String>();
        String[] all = normalized.split(" ");
        for (int i = 0; i < all.length; i++) if (all[i].length() > 0) out.add(all[i]);
        return out;
    }

    static final String[] JESUS_VARIANTS = {"jesosy", "jesoa"};

    /** searchSynonyms.ts looksLikeJesusPrefix. */
    static boolean looksLikeJesus(String token) {
        if (token == null || token.length() == 0) return false;
        String t = token.toLowerCase(Locale.ENGLISH);
        for (int i = 0; i < JESUS_VARIANTS.length; i++) {
            if (JESUS_VARIANTS[i].startsWith(t) || t.startsWith(JESUS_VARIANTS[i])) return true;
        }
        return t.startsWith("jeso") || t.equals("jes") || t.equals("je");
    }

    static boolean containsJesus(String normalized) {
        String q = normalized.toLowerCase(Locale.ENGLISH);
        for (int i = 0; i < JESUS_VARIANTS.length; i++) if (q.indexOf(JESUS_VARIANTS[i]) >= 0) return true;
        List<String> t = tokens(q);
        for (int i = 0; i < t.size(); i++) if (looksLikeJesus(t.get(i))) return true;
        return false;
    }

    /** makeFtsPrefixQuery with expandJesusToken. */
    static Expr prefixQuery(String normalized) {
        List<String> raw = tokens(normalized);
        List<String> toks = new ArrayList<String>();
        for (int i = 0; i < raw.size(); i++) if (raw.get(i).length() > 1) toks.add(raw.get(i));
        if (toks.isEmpty() && !raw.isEmpty()) toks.add(raw.get(0));
        if (toks.isEmpty()) return null;

        LinkedHashMap<String, Expr> branches = new LinkedHashMap<String, Expr>();
        Expr base = andOfPrefixes(toks, -1, null);
        branches.put(base.toString(), base);
        boolean shortOne = false;
        StringBuilder collapsed = new StringBuilder();
        for (int i = 0; i < toks.size(); i++) {
            collapsed.append(toks.get(i));
            if (toks.get(i).length() <= 2) shortOne = true;
        }
        if (toks.size() > 1 && shortOne) {
            Expr c = Expr.phrase(collapsed.toString(), true);
            if (!branches.containsKey(c.toString())) branches.put(c.toString(), c);
        }
        for (int i = 0; i < toks.size(); i++) {
            if (!looksLikeJesus(toks.get(i))) continue;
            for (int v = 0; v < JESUS_VARIANTS.length; v++) {
                Expr e = andOfPrefixes(toks, i, JESUS_VARIANTS[v]);
                if (!branches.containsKey(e.toString())) branches.put(e.toString(), e);
            }
        }
        Expr any = Expr.any(new ArrayList<Expr>(branches.values()));
        return any.kind == 2 ? any.wrapped() : any;
    }

    private static Expr andOfPrefixes(List<String> toks, int swap, String with) {
        List<Expr> parts = new ArrayList<Expr>();
        for (int i = 0; i < toks.size(); i++) parts.add(Expr.phrase(i == swap ? with : toks.get(i), true));
        return Expr.all(parts);
    }

    /** Bible whole words: the query as one phrase. */
    static Expr bibleWholeWordQuery(String normalized) {
        return Expr.phrase(normalized, false);
    }

    /** useHymnSearch makeFtsWholeWordQuery: the phrase, plus each Jesus-name spelling. */
    static Expr hymnWholeWordQuery(String normalized) {
        List<String> toks = tokens(normalized);
        if (toks.isEmpty()) return null;
        LinkedHashSet<String> phrases = new LinkedHashSet<String>();
        phrases.add(join(toks, " "));
        if (containsJesus(normalized)) {
            for (int v = 0; v < JESUS_VARIANTS.length; v++) {
                List<String> r = new ArrayList<String>();
                for (int i = 0; i < toks.size(); i++) r.add(looksLikeJesus(toks.get(i)) ? JESUS_VARIANTS[v] : toks.get(i));
                phrases.add(join(r, " "));
            }
        }
        List<Expr> parts = new ArrayList<Expr>();
        for (String s : phrases) parts.add(Expr.phrase(s, false));
        return Expr.any(parts);
    }

    // ---- Matching and bm25 over a *Plain table ----

    /** A *Plain table: its name, its indexed columns, and how its rows join the real data. */
    static final class Table {
        final String name;
        final String[] columns;

        Table(String name, String... columns) {
            this.name = name;
            this.columns = columns;
        }
    }

    static final Table VERSES = new Table("VersesPlain", "text_plain");
    static final Table HYMN_VERSES = new Table("HymnVersesPlain", "text_plain");
    static final Table HYMN_TITLES = new Table("HymnsPlain", "title_plain", "authors_plain");

    /** SQL that is true when the row matches e; args get the LIKE patterns. */
    static String where(Expr e, Table t, String alias, List<String> args) {
        if (e.kind == 0) {
            StringBuilder b = new StringBuilder("(");
            String pattern = "% " + join(e.words, " ") + (e.prefix ? "%" : " %");
            for (int i = 0; i < t.columns.length; i++) {
                if (i > 0) b.append(" OR ");
                b.append("(' ' || ").append(alias).append('.').append(t.columns[i]).append(" || ' ') LIKE ?");
                args.add(pattern);
            }
            return b.append(')').toString();
        }
        StringBuilder b = new StringBuilder("(");
        for (int i = 0; i < e.parts.size(); i++) {
            if (i > 0) b.append(e.kind == 1 ? " AND " : " OR ");
            b.append(where(e.parts.get(i), t, alias, args));
        }
        return b.append(')').toString();
    }

    private static final Map<String, double[]> STATS = new HashMap<String, double[]>();

    /** Rows and average tokens per row, as FTS5 keeps them for bm25. */
    private static synchronized double[] stats(Sql db, Table t) {
        double[] s = STATS.get(t.name);
        if (s != null) return s;
        StringBuilder tokens = new StringBuilder();
        for (int i = 0; i < t.columns.length; i++) {
            if (i > 0) tokens.append(" + ");
            String c = t.columns[i];
            tokens.append("CASE WHEN ").append(c).append(" = '' THEN 0 ELSE length(").append(c)
                    .append(") - length(replace(").append(c).append(", ' ', '')) + 1 END");
        }
        Rows r = db.query("SELECT COUNT(*), SUM(" + tokens + ") FROM " + t.name, new String[0]);
        try {
            r.next();
            long n = r.number(0), total = r.number(1);
            s = new double[]{n, n == 0 ? 0 : (double) total / (double) n};
        } finally {
            r.close();
        }
        STATS.put(t.name, s);
        return s;
    }

    /** bm25 idf of each phrase: rows containing it, in one pass over the table. */
    private static double[] idf(Sql db, Table t, List<Expr> phrases, double rows) {
        StringBuilder sql = new StringBuilder("SELECT ");
        List<String> args = new ArrayList<String>();
        for (int i = 0; i < phrases.size(); i++) {
            if (i > 0) sql.append(", ");
            sql.append("SUM(CASE WHEN ").append(where(phrases.get(i), t, "p", args)).append(" THEN 1 ELSE 0 END)");
        }
        sql.append(" FROM ").append(t.name).append(" p");
        double[] out = new double[phrases.size()];
        Rows r = db.query(sql.toString(), args.toArray(new String[args.size()]));
        try {
            r.next();
            for (int i = 0; i < out.length; i++) {
                double hits = r.isNull(i) ? 0 : r.number(i);
                double v = Math.log((rows - hits + 0.5) / (hits + 0.5));
                out[i] = v <= 0.0 ? 1e-6 : v;
            }
        } finally {
            r.close();
        }
        return out;
    }

    /**
     * fts5_aux.c bm25: -(sum idf * f (k1 + 1) / (f + k1 (1 - b + b D / avgdl))), k1 = 1.2, b = 0.75.
     * f counts a phrase's hits in the row, but only where its branch of the
     * expression matches the row: FTS5 clears the others (fts5ExprClearPoslists).
     */
    static double bm25(String[] columns, Expr e, List<Expr> phrases, double[] idf, double avgdl) {
        int size = 0;
        String[][] words = new String[columns.length][];
        for (int c = 0; c < columns.length; c++) {
            words[c] = columns[c] == null || columns[c].length() == 0 ? new String[0] : columns[c].split(" ");
            size += words[c].length;
        }
        double[] f = new double[phrases.size()];
        eval(e, words, f, new int[1]);
        double d = size, score = 0;
        for (int i = 0; i < phrases.size(); i++) {
            score += idf[i] * ((f[i] * (1.2 + 1.0)) / (f[i] + 1.2 * (1 - 0.75 + 0.75 * d / avgdl)));
        }
        return -1.0 * score;
    }

    /** Fills f with e's phrase hits (from next[0] on); a branch that doesn't match keeps zeros. */
    private static boolean eval(Expr e, String[][] words, double[] f, int[] next) {
        int first = next[0];
        boolean matched;
        if (e.kind == 0) {
            int n = 0;
            for (int c = 0; c < words.length; c++) n += hits(words[c], e);
            f[next[0]++] = n;
            matched = n > 0;
        } else {
            matched = e.kind == 1;
            for (int i = 0; i < e.parts.size(); i++) {
                boolean m = eval(e.parts.get(i), words, f, next);
                matched = e.kind == 1 ? matched && m : matched || m;
            }
        }
        if (!matched) for (int i = first; i < next[0]; i++) f[i] = 0;
        return matched;
    }

    private static int hits(String[] row, Expr phrase) {
        String[] w = phrase.words;
        int n = 0;
        for (int i = 0; i + w.length <= row.length; i++) {
            boolean ok = true;
            for (int k = 0; k < w.length && ok; k++) {
                boolean last = k == w.length - 1;
                ok = last && phrase.prefix ? row[i + k].startsWith(w[k]) : row[i + k].equals(w[k]);
            }
            if (ok) n++;
        }
        return n;
    }

    /** A matching row: its key into the real table, its *Plain text, its score. */
    static final class Match {
        long id;
        String key;
        String[] plain;
        double score;
    }

    /**
     * Rows of t matching e, best first, as "... WHERE X MATCH ? ORDER BY bm25(X)"
     * returns them (ties keep FTS5's rowid order). keyColumn picks the row key.
     */
    static List<Match> match(Sql db, Table t, String keyColumn, Expr e, String join) {
        List<Expr> phrases = new ArrayList<Expr>();
        e.phrases(phrases);
        double[] st = stats(db, t);
        double[] idf = idf(db, t, phrases, st[0]);
        List<String> args = new ArrayList<String>();
        StringBuilder sql = new StringBuilder("SELECT p.rowid, ").append(keyColumn);
        for (int i = 0; i < t.columns.length; i++) sql.append(", p.").append(t.columns[i]);
        sql.append(" FROM ").append(t.name).append(" p ").append(join == null ? "" : join)
                .append(" WHERE ").append(where(e, t, "p", args)).append(" ORDER BY p.rowid");
        List<Match> out = new ArrayList<Match>();
        Rows r = db.query(sql.toString(), args.toArray(new String[args.size()]));
        try {
            while (r.next()) {
                Match m = new Match();
                m.id = r.number(0);
                m.key = r.text(1);
                m.plain = new String[t.columns.length];
                for (int i = 0; i < m.plain.length; i++) m.plain[i] = r.isNull(2 + i) ? "" : r.text(2 + i);
                m.score = bm25(m.plain, e, phrases, idf, st[1]);
                out.add(m);
            }
        } finally {
            r.close();
        }
        sortByScore(out);
        return out;
    }

    /** ORDER BY score ASC; equal scores keep their (rowid) order. */
    static void sortByScore(List<Match> rows) {
        Collections.sort(rows, new Comparator<Match>() {
            public int compare(Match a, Match b) {
                return Double.compare(a.score, b.score);
            }
        });
    }

    // ---- Spelling correction (correctQueryViaVocabulary, makeNearMatchQuery) ----

    private static boolean isKnownPrefix(Sql db, String token) {
        char last = token.charAt(token.length() - 1);
        String upper = token.substring(0, token.length() - 1) + (char) (last + 1);
        Rows r = db.query("SELECT 1 FROM Vocabulary WHERE word >= ? AND word < ? LIMIT 1", new String[]{token, upper});
        try {
            return r.next();
        } finally {
            r.close();
        }
    }

    private static Set<String> known(Sql db, List<String> words, String order) {
        Set<String> out = new LinkedHashSet<String>();
        if (words.isEmpty()) return out;
        StringBuilder in = new StringBuilder();
        for (int i = 0; i < words.size(); i++) in.append(i == 0 ? "?" : ",?");
        Rows r = db.query("SELECT word FROM Vocabulary WHERE word IN (" + in + ")" + order,
                words.toArray(new String[words.size()]));
        try {
            while (r.next()) out.add(r.text(0));
        } finally {
            r.close();
        }
        return out;
    }

    /** "aminny" -> amin + ny: the most balanced split into two real words. */
    static String[] splitIntoKnownWords(Sql db, String token) {
        if (token.length() < 4) return null;
        List<String> parts = new ArrayList<String>();
        for (int i = 2; i <= token.length() - 2; i++) {
            parts.add(token.substring(0, i));
            parts.add(token.substring(i));
        }
        Set<String> k = known(db, parts, "");
        String[] best = null;
        for (int i = 2; i <= token.length() - 2; i++) {
            String head = token.substring(0, i), tail = token.substring(i);
            if (!k.contains(head) || !k.contains(tail)) continue;
            if (best == null || Math.min(head.length(), tail.length()) > Math.min(best[0].length(), best[1].length())) {
                best = new String[]{head, tail};
            }
        }
        return best;
    }

    /** Real words one edit away (dropped, swapped, changed or added letter). */
    static List<String> nearKnownWords(Sql db, String token) {
        List<String> out = new ArrayList<String>();
        if (token.length() > 15) return out;
        LinkedHashSet<String> edits = new LinkedHashSet<String>();
        String letters = "abcdefghijklmnopqrstuvwxyz";
        for (int i = 0; i <= token.length(); i++) {
            if (i < token.length()) edits.add(token.substring(0, i) + token.substring(i + 1));
            if (i < token.length() - 1) {
                edits.add(token.substring(0, i) + token.charAt(i + 1) + token.charAt(i) + token.substring(i + 2));
            }
            for (int l = 0; l < letters.length(); l++) {
                char c = letters.charAt(l);
                if (i < token.length()) edits.add(token.substring(0, i) + c + token.substring(i + 1));
                edits.add(token.substring(0, i) + c + token.substring(i));
            }
        }
        edits.remove(token);
        List<String> candidates = new ArrayList<String>();
        for (String w : edits) if (w.length() > 1) candidates.add(w);
        // The RN query has no ORDER BY; SQLite walks the IN list through the word index, in order.
        out.addAll(known(db, candidates, " ORDER BY word"));
        return out;
    }

    static List<String> trigrams(String s) {
        List<String> out = new ArrayList<String>();
        if (s.length() < 3) {
            if (s.length() > 0) out.add(s);
            return out;
        }
        LinkedHashSet<String> set = new LinkedHashSet<String>();
        for (int i = 0; i <= s.length() - 3; i++) set.add(s.substring(i, i + 3));
        out.addAll(set);
        return out;
    }

    static double trigramOverlap(List<String> query, String candidate) {
        if (query.isEmpty()) return 0;
        Set<String> c = new HashSet<String>(trigrams(candidate));
        int hits = 0;
        for (int i = 0; i < query.size(); i++) if (c.contains(query.get(i))) hits++;
        return (double) hits / query.size();
    }

    /** Closest real word by trigram overlap (at least half), ties to the more frequent. */
    static String closestKnownWord(Sql db, String token) {
        final List<String> tg = trigrams(token);
        if (tg.isEmpty() || token.length() < 3) return null; // the trigram index can't look up shorter text
        StringBuilder w = new StringBuilder();
        String[] args = new String[tg.size()];
        for (int i = 0; i < tg.size(); i++) {
            w.append(i == 0 ? "word LIKE ?" : " OR word LIKE ?");
            args[i] = "%" + tg.get(i) + "%";
        }
        final List<Object[]> scored = new ArrayList<Object[]>();
        Rows r = db.query("SELECT word, freq FROM Vocabulary WHERE " + w + " ORDER BY id", args);
        try {
            while (r.next()) {
                double overlap = trigramOverlap(tg, r.text(0));
                if (overlap >= 0.5) scored.add(new Object[]{r.text(0), overlap, r.number(1)});
            }
        } finally {
            r.close();
        }
        if (scored.isEmpty()) return null;
        Collections.sort(scored, new Comparator<Object[]>() {
            public int compare(Object[] a, Object[] b) {
                int c = Double.compare((Double) b[1], (Double) a[1]);
                return c != 0 ? c : Long.valueOf((Long) b[2]).compareTo((Long) a[2]);
            }
        });
        return (String) scored.get(0)[0];
    }

    /** The query with unknown words corrected, or null when nothing changed. */
    static String correct(Sql db, String normalized) {
        List<String> toks = new ArrayList<String>();
        List<String> all = tokens(normalized);
        for (int i = 0; i < all.size(); i++) if (all.get(i).length() > 1) toks.add(all.get(i));
        if (toks.isEmpty()) return null;
        try {
            List<String> out = new ArrayList<String>();
            boolean changed = false;
            for (int i = 0; i < toks.size(); i++) {
                String token = toks.get(i);
                if (isKnownPrefix(db, token)) {
                    out.add(token);
                    continue;
                }
                String[] split = splitIntoKnownWords(db, token);
                if (split != null) {
                    out.add(split[0]);
                    out.add(split[1]);
                    changed = true;
                    continue;
                }
                String closest = closestKnownWord(db, token);
                if (closest != null && !closest.equals(token)) {
                    out.add(closest);
                    changed = true;
                    continue;
                }
                out.add(token);
            }
            return changed ? join(out, " ") : null;
        } catch (RuntimeException e) {
            return null; // no Vocabulary table: no correction, as in the RN app
        }
    }

    /** makeNearMatchQuery: each word, or a near word, or its two halves; null for a single word. */
    static Expr nearQuery(Sql db, String normalized) {
        List<String> all = new ArrayList<String>(), longer = new ArrayList<String>();
        String[] split0 = normalized.split(" ");
        for (int i = 0; i < split0.length; i++) {
            if (split0[i].length() > 1) all.add(split0[i]);
            if (split0[i].length() >= 3) longer.add(split0[i]);
        }
        List<String> toks = longer.size() >= 2 ? longer : all;
        if (toks.size() < 2) return null;
        try {
            List<Expr> parts = new ArrayList<Expr>();
            for (int i = 0; i < toks.size(); i++) {
                String token = toks.get(i);
                LinkedHashMap<String, Expr> alts = new LinkedHashMap<String, Expr>();
                put(alts, Expr.phrase(token, true));
                if (looksLikeJesus(token)) {
                    for (int v = 0; v < JESUS_VARIANTS.length; v++) put(alts, Expr.phrase(JESUS_VARIANTS[v], true));
                }
                if (token.length() >= 3) {
                    List<String> near = nearKnownWords(db, token);
                    for (int k = 0; k < near.size(); k++) put(alts, Expr.phrase(near.get(k), false));
                    String[] split = splitIntoKnownWords(db, token);
                    if (split != null) {
                        List<Expr> pair = new ArrayList<Expr>();
                        pair.add(Expr.phrase(split[0], false));
                        pair.add(Expr.phrase(split[1], false));
                        put(alts, Expr.all(pair));
                    }
                }
                parts.add(Expr.any(new ArrayList<Expr>(alts.values())));
            }
            return Expr.all(parts);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static void put(Map<String, Expr> m, Expr e) {
        String k = e.toString();
        if (!m.containsKey(k)) m.put(k, e);
    }

    // ---- Bible (useBibleSearch.ts) ----

    /** searchBible: books with matching verses, best first, each with its best verse. */
    static List<BibleBook> bible(Sql db, String query, boolean wholeWord) {
        List<BibleBook> out = new ArrayList<BibleBook>();
        if (query == null || query.trim().length() == 0) return out;
        String normalized = normalizeQuery(query);
        if (normalized.length() == 0) return out;
        Expr e = wholeWord ? bibleWholeWordQuery(normalized) : prefixQuery(normalized);
        if (e == null) return out;
        List<Match> rows = match(db, VERSES, "v.book_id", e, VERSE_JOIN);
        if (rows.isEmpty() && !wholeWord && normalized.length() >= 3) {
            String corrected = correct(db, normalized);
            if (corrected != null) rows = match(db, VERSES, "v.book_id", prefixQuery(corrected), VERSE_JOIN);
        }
        if (rows.isEmpty()) return out;

        Map<Integer, BibleBook> byBook = new LinkedHashMap<Integer, BibleBook>();
        Map<Long, BibleBook> firstRow = new HashMap<Long, BibleBook>();
        for (int i = 0; i < rows.size(); i++) {
            Match m = rows.get(i);
            int book = Integer.parseInt(m.key);
            BibleBook b = byBook.get(Integer.valueOf(book));
            if (b == null) {
                b = new BibleBook();
                b.bookId = book;
                b.testament = book <= 39 ? "old" : "new";
                b.verseCount = 1;
                b.score = m.score;
                byBook.put(Integer.valueOf(book), b);
                firstRow.put(Long.valueOf(m.id), b);
            } else {
                b.verseCount++;
            }
        }
        // The best verse of each book, with its book name.
        for (Map.Entry<Long, BibleBook> f : firstRow.entrySet()) {
            Rows r = db.query("SELECT b.name, v.chapter, v.verse_number, v.text FROM Verses v"
                    + " JOIN Books b ON b.id = v.book_id WHERE v.id = ?", new String[]{String.valueOf(f.getKey())});
            try {
                if (r.next()) {
                    BibleBook b = f.getValue();
                    b.bookName = r.text(0);
                    b.chapter = (int) r.number(1);
                    b.verse = (int) r.number(2);
                    b.text = r.text(3);
                }
            } finally {
                r.close();
            }
        }
        out.addAll(byBook.values());
        return out; // already by best score: books appear in the order of their best verse
    }

    private static final String VERSE_JOIN = "JOIN Verses v ON v.id = p.id";

    /** getVersesForBook: the matching verses of one book, in reading order. */
    static List<BibleVerse> versesOfBook(Sql db, int bookId, String query, boolean wholeWord) {
        List<BibleVerse> out = new ArrayList<BibleVerse>();
        if (query == null || query.trim().length() == 0) return out;
        String normalized = normalizeQuery(query);
        if (normalized.length() == 0) return out;
        Expr e = wholeWord ? bibleWholeWordQuery(normalized) : prefixQuery(normalized);
        if (e == null) return out;
        out = versesFor(db, bookId, e);
        if (out.isEmpty() && !wholeWord && normalized.length() >= 3) {
            String corrected = correct(db, normalized);
            if (corrected != null) out = versesFor(db, bookId, prefixQuery(corrected));
        }
        return out;
    }

    private static List<BibleVerse> versesFor(Sql db, int bookId, Expr e) {
        List<String> args = new ArrayList<String>();
        String cond = where(e, VERSES, "p", args);
        args.add(String.valueOf(bookId));
        Rows r = db.query("SELECT v.book_id, b.name, v.chapter, v.verse_number, v.text FROM VersesPlain p"
                + " JOIN Verses v ON v.id = p.id JOIN Books b ON b.id = v.book_id WHERE " + cond
                + " AND v.book_id = ? ORDER BY v.chapter, v.verse_number", args.toArray(new String[args.size()]));
        List<BibleVerse> out = new ArrayList<BibleVerse>();
        try {
            while (r.next()) {
                BibleVerse v = new BibleVerse();
                v.bookId = (int) r.number(0);
                v.bookName = r.text(1);
                v.chapter = (int) r.number(2);
                v.verse = (int) r.number(3);
                v.text = r.text(4);
                out.add(v);
            }
        } finally {
            r.close();
        }
        return out;
    }

    // ---- Hymns (useHymnSearch.ts) ----

    /** A row of the hymn query: a verse (verse >= 0) or the hymn's title / authors (verse = -1). */
    private static final class HymnRow {
        String id;
        int verse = -1;
        double score;
    }

    /**
     * The UNION ALL of verse matches and title / author matches (title score
     * - 1000), one row per (hymn, verse) with its lowest score, best first.
     */
    private static List<HymnRow> hymnRows(Sql db, Expr e) {
        List<HymnRow> rows = new ArrayList<HymnRow>();
        List<Match> verses = match(db, HYMN_VERSES, "p.id", e, null);
        Map<Long, String[]> info = hymnVerseInfo(db, verses);
        for (int i = 0; i < verses.size(); i++) {
            String[] v = info.get(Long.valueOf(verses.get(i).id));
            if (v == null) continue;
            HymnRow h = new HymnRow();
            h.id = v[0];
            h.verse = Integer.parseInt(v[1]);
            h.score = verses.get(i).score;
            rows.add(h);
        }
        List<Match> titles = match(db, HYMN_TITLES, "p.hymn_id", e, null);
        for (int i = 0; i < titles.size(); i++) {
            HymnRow h = new HymnRow();
            h.id = titles.get(i).key;
            h.score = titles.get(i).score - 1000;
            rows.add(h);
        }
        // GROUP BY id, verse_number (MIN(score)), then ORDER BY score: a stable
        // sort of the groups, which come out ordered by id then verse (NULL first).
        Map<String, HymnRow> groups = new HashMap<String, HymnRow>();
        for (int i = 0; i < rows.size(); i++) {
            HymnRow h = rows.get(i);
            String k = h.id + "\u0000" + h.verse;
            HymnRow g = groups.get(k);
            if (g == null || h.score < g.score) groups.put(k, h);
        }
        List<HymnRow> out = new ArrayList<HymnRow>(groups.values());
        Collections.sort(out, new Comparator<HymnRow>() {
            public int compare(HymnRow a, HymnRow b) {
                int c = a.id.compareTo(b.id);
                return c != 0 ? c : a.verse - b.verse;
            }
        });
        Collections.sort(out, new Comparator<HymnRow>() {
            public int compare(HymnRow a, HymnRow b) {
                return Double.compare(a.score, b.score);
            }
        });
        return out;
    }

    private static Map<Long, String[]> hymnVerseInfo(Sql db, List<Match> verses) {
        Map<Long, String[]> out = new HashMap<Long, String[]>();
        if (verses.isEmpty()) return out;
        // One query: the matching verse ids go in chunks under SQLite's 999-variable limit.
        for (int start = 0; start < verses.size(); start += 900) {
            int end = Math.min(verses.size(), start + 900);
            StringBuilder in = new StringBuilder();
            String[] args = new String[end - start];
            for (int i = start; i < end; i++) {
                in.append(i == start ? "?" : ",?");
                args[i - start] = String.valueOf(verses.get(i).id);
            }
            Rows r = db.query("SELECT id, hymn_id, verse_number FROM HymnVerses WHERE id IN (" + in + ")", args);
            try {
                while (r.next()) out.put(Long.valueOf(r.number(0)), new String[]{r.text(1), String.valueOf(r.number(2))});
            } finally {
                r.close();
            }
        }
        return out;
    }

    /** searchHymns: hymns matching in their verses, title or authors, best first. */
    static List<Hymn> hymns(Sql db, String query, boolean wholeWord) {
        List<Hymn> out = new ArrayList<Hymn>();
        if (query == null || query.trim().length() == 0) return out;
        String normalized = normalizeQuery(query);
        if (normalized.length() == 0) return out;
        Expr e = wholeWord ? hymnWholeWordQuery(normalized) : prefixQuery(normalized);
        if (e == null) return out;
        List<HymnRow> rows = hymnRows(db, e);
        if (rows.isEmpty() && !wholeWord && normalized.length() >= 3) {
            String corrected = correct(db, normalized);
            if (corrected != null) rows = hymnRows(db, prefixQuery(corrected));
        }

        // Few hymns found: a looser match for a line typed from memory, kept
        // when it shares at least 60 % of the query's trigrams (10 at most).
        Set<String> found = new HashSet<String>();
        for (int i = 0; i < rows.size(); i++) found.add(rows.get(i).id);
        if (!wholeWord && found.size() < 5) {
            Expr near = nearQuery(db, normalized);
            if (near != null) {
                List<HymnRow> loose = hymnRows(db, near);
                List<String> tg = trigrams(normalized);
                LinkedHashMap<String, Object[]> best = new LinkedHashMap<String, Object[]>();
                for (int i = 0; i < loose.size(); i++) {
                    HymnRow h = loose.get(i);
                    if (found.contains(h.id)) continue;
                    double s = trigramOverlap(tg, normalizeContent(h.verse >= 0 ? verseText(db, h) : titleOf(db, h.id)));
                    Object[] prev = best.get(h.id);
                    if (s >= 0.6 && s > (prev == null ? 0 : (Double) prev[1])) {
                        if (prev == null) best.put(h.id, new Object[]{h, Double.valueOf(s)});
                        else {
                            prev[0] = h;
                            prev[1] = Double.valueOf(s);
                        }
                    }
                }
                List<Object[]> picks = new ArrayList<Object[]>(best.values());
                Collections.sort(picks, new Comparator<Object[]>() {
                    public int compare(Object[] a, Object[] b) {
                        return Double.compare((Double) b[1], (Double) a[1]);
                    }
                });
                for (int i = 0; i < picks.size() && i < 10; i++) rows.add((HymnRow) picks.get(i)[0]);
            }
        }

        // One result per hymn, in order of its first row; its matching verses in verse order.
        LinkedHashMap<String, Hymn> byHymn = new LinkedHashMap<String, Hymn>();
        for (int i = 0; i < rows.size(); i++) {
            HymnRow row = rows.get(i);
            Hymn h = byHymn.get(row.id);
            if (h == null) {
                h = hymnInfo(db, row.id);
                if (h == null) continue;
                byHymn.put(row.id, h);
            }
            if (row.verse >= 0) {
                String text = verseText(db, row);
                h.matchedVerses.add(new HymnVerse(row.verse, text));
                if (h.matchedVerse == null) {
                    h.matchedVerse = text;
                    h.verseNumber = row.verse;
                }
            }
        }
        for (Hymn h : byHymn.values()) {
            Collections.sort(h.matchedVerses, new Comparator<HymnVerse>() {
                public int compare(HymnVerse a, HymnVerse b) {
                    return a.verse - b.verse;
                }
            });
            out.add(h);
        }
        return out;
    }

    private static String verseText(Sql db, HymnRow h) {
        Rows r = db.query("SELECT text FROM HymnVerses WHERE hymn_id = ? AND verse_number = ?",
                new String[]{h.id, String.valueOf(h.verse)});
        try {
            return r.next() ? HymnNotes.split(r.text(0)).text : ""; // the snippet goes without the meaning notes
        } finally {
            r.close();
        }
    }

    private static String titleOf(Sql db, String id) {
        Rows r = db.query("SELECT title FROM Hymns WHERE id = ?", new String[]{id});
        try {
            return r.next() && !r.isNull(0) ? r.text(0) : "";
        } finally {
            r.close();
        }
    }

    private static Hymn hymnInfo(Sql db, String id) {
        Rows r = db.query("SELECT id, number, category, title, authors FROM Hymns WHERE id = ?", new String[]{id});
        try {
            if (!r.next()) return null;
            Hymn h = new Hymn();
            h.id = r.text(0);
            h.number = (int) r.number(1);
            h.category = r.isNull(2) ? "" : r.text(2);
            h.title = r.isNull(3) ? "" : r.text(3);
            h.authors = r.isNull(4) ? "" : r.text(4);
            return h;
        } finally {
            r.close();
        }
    }

    static String join(List<String> parts, String sep) {
        return join(parts.toArray(new String[parts.size()]), sep);
    }

    static String join(String[] parts, String sep) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) b.append(sep);
            b.append(parts[i]);
        }
        return b.toString();
    }

    private Search() {}
}
