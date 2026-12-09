package com.ebaiboly.ancien;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * dictionary.ts: headwords, search and tappable links for the Bible
 * dictionary (Diksionera amin' ny Baiboly). The JavaScript regexes are
 * written out for Java: \s is BibleRefs.S (JavaScript's, Unicode spaces
 * included) and \b before "Jereo" an ASCII word boundary, as in JavaScript.
 * Checked against the RN code by DictionaryParityTest.
 */
final class Dictionary {
    /** A range that runs into the next chapter is shown to the end of its first one. */
    static final int END_OF_CHAPTER = 999;

    private static final String S = BibleRefs.S;

    /** IndexedWord: "ABAGITA (Estera 1 : 10)" as main "ABAGITA", detail "(Estera 1 : 10)" and its spellings. */
    static final class Word {
        final int id;
        final String word, main, detail;
        /** Normalized spellings, each once, the whole headword first. */
        final List<String> keys;

        Word(int id, String word, String main, String detail, List<String> keys) {
            this.id = id;
            this.word = word;
            this.main = main;
            this.detail = detail;
            this.keys = keys;
        }
    }

    /** normalizeForHighlight. */
    static String normalize(String s) {
        return Search.normalizeContent(s);
    }

    private static final Pattern SPELLINGS = Pattern.compile("(" + S + "*," + S + "*(?:na" + S + "+)?|" + S
            + "+(?:na|sy)" + S + "+)");
    private static final Pattern NA = Pattern.compile("(?<![A-Za-z0-9_])na(?![A-Za-z0-9_])");

    /**
     * The other spellings: the parts after "na", or in capitals like the headword
     * ("ADONIRAMA, na ADORAMA", "VOLON-JAVATRA sy SORA-JAVATRA"); a part in small
     * letters describes the word instead ("JEREMIA, Mpaminany").
     */
    private static List<String> spellings(String main) {
        // main.split(SPELLINGS) with its capture: text, separator, text, ...
        List<String> parts = new ArrayList<String>();
        Matcher m = SPELLINGS.matcher(main);
        int at = 0;
        while (m.find()) {
            parts.add(main.substring(at, m.start()));
            parts.add(m.group());
            at = m.end();
        }
        parts.add(main.substring(at));
        List<String> kept = new ArrayList<String>();
        kept.add(parts.get(0));
        for (int i = 2; i < parts.size(); i += 2) {
            String part = parts.get(i);
            if (NA.matcher(parts.get(i - 1)).find() || part.equals(part.toUpperCase(Locale.ROOT))) kept.add(part);
        }
        return kept;
    }

    /** indexDictionaryWords; ids and words in the book's order. */
    static List<Word> index(int[] ids, String[] words) {
        List<Word> out = new ArrayList<Word>(ids.length);
        for (int i = 0; i < ids.length; i++) {
            String w = words[i];
            int paren = w.indexOf(" (");
            String main = paren == -1 ? w : w.substring(0, paren);
            String detail = paren == -1 ? "" : w.substring(paren + 1);
            Set<String> keys = new LinkedHashSet<String>();
            keys.add(normalize(main));
            for (String s : spellings(main)) keys.add(normalize(s));
            keys.remove("");
            out.add(new Word(ids[i], w, main, detail, new ArrayList<String>(keys)));
        }
        return out;
    }

    /** searchDictionary: headwords that start with the query, then those that contain it, each in book order. */
    static List<Word> search(List<Word> words, String query) {
        String q = normalize(query);
        if (q.length() == 0) return words;
        List<Word> starts = new ArrayList<Word>(), contains = new ArrayList<Word>();
        for (Word w : words) {
            boolean start = false;
            for (String k : w.keys) {
                if (k.startsWith(q)) {
                    start = true;
                    break;
                }
            }
            if (start) starts.add(w);
            else if (!w.keys.isEmpty() && w.keys.get(0).contains(q)) contains.add(w);
        }
        starts.addAll(contains);
        return starts;
    }

    /** Letters to change, add or drop to turn a into b, or max + 1 as soon as it can't be max or less. */
    private static int editDistance(String a, String b, int max) {
        if (Math.abs(a.length() - b.length()) > max) return max + 1;
        int[] prev = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) prev[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            int[] row = new int[b.length() + 1];
            row[0] = i;
            int best = i;
            for (int j = 1; j <= b.length(); j++) {
                row[j] = Math.min(Math.min(prev[j] + 1, row[j - 1] + 1),
                        prev[j - 1] + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1));
                best = Math.min(best, row[j]);
            }
            if (best > max) return max + 1;
            prev = row;
        }
        return prev[b.length()];
    }

    /** fuzzyDictionary: within a letter or two of the query, against the whole word or its start, closest first. */
    static List<Word> fuzzy(List<Word> words, String query, int limit) {
        String q = normalize(query);
        List<Word> out = new ArrayList<Word>();
        if (q.length() < 4) return out;
        int max = q.length() <= 5 ? 1 : 2;
        final Map<Word, Integer> distance = new HashMap<Word, Integer>();
        for (Word w : words) {
            int d = Integer.MAX_VALUE;
            for (String k : w.keys) {
                d = Math.min(d, Math.min(editDistance(q, k, max),
                        editDistance(q, k.substring(0, Math.min(k.length(), q.length())), max)));
            }
            if (d <= max) {
                out.add(w);
                distance.put(w, Integer.valueOf(d));
            }
        }
        // A stable sort, as Array.sort: equal distances keep the book's order.
        Collections.sort(out, new Comparator<Word>() {
            public int compare(Word a, Word b) {
                return distance.get(a).intValue() - distance.get(b).intValue();
            }
        });
        return out.size() > limit ? new ArrayList<Word>(out.subList(0, limit)) : out;
    }

    static String firstLetter(Word w) {
        return w.keys.isEmpty() || w.keys.get(0).length() == 0 ? ""
                : w.keys.get(0).substring(0, 1).toUpperCase(Locale.ROOT);
    }

    /** dictionaryLetters: the letters the headwords start with, sorted. */
    static List<String> letters(List<Word> words) {
        Set<String> set = new TreeSet<String>();
        for (Word w : words) {
            String l = firstLetter(w);
            if (l.length() > 0) set.add(l);
        }
        return new ArrayList<String>(set);
    }

    /** groupByLetter: one section per letter, A to Z, each in the book's order. */
    static Map<String, List<Word>> groupByLetter(List<Word> words) {
        Map<String, List<Word>> groups = new java.util.TreeMap<String, List<Word>>();
        for (Word w : words) {
            String l = firstLetter(w);
            List<Word> g = groups.get(l);
            if (g == null) {
                g = new ArrayList<Word>();
                groups.put(l, g);
            }
            g.add(w);
        }
        return groups;
    }

    /** buildEntryFinder: a phrase to the entry it names; whole headwords win over other spellings, the first over homonyms. */
    static final class Finder {
        private final Map<String, Integer> byKey = new HashMap<String, Integer>();

        Finder(List<Word> words) {
            for (int pass = 0; pass < 2; pass++) {
                for (Word w : words) {
                    List<String> keys = pass == 0 ? w.keys.subList(0, Math.min(1, w.keys.size()))
                            : w.keys.subList(Math.min(1, w.keys.size()), w.keys.size());
                    for (String k : keys) if (!byKey.containsKey(k)) byKey.put(k, Integer.valueOf(w.id));
                }
            }
        }

        /** The entry id, or -1. */
        int find(String phrase) {
            Integer id = byKey.get(normalize(phrase));
            return id == null ? -1 : id.intValue();
        }
    }

    // ---- Refs and links in an entry's text ----

    /** Books.name plus the dictionary's "Fitomaniana Jeremia" (id 25), longest first. */
    private static final Map<String, Integer> BOOK_ID = new LinkedHashMap<String, Integer>();
    private static final Pattern REF, NEXT_REF, SEE_ALSO, LIST_NEXT, WORD;

    static {
        List<String> names = new ArrayList<String>();
        for (int i = 0; i < BibleRefs.BOOKS.length; i++) {
            names.add(BibleRefs.BOOKS[i]);
            BOOK_ID.put(BibleRefs.BOOKS[i], Integer.valueOf(i + 1));
        }
        names.add("Fitomaniana Jeremia");
        BOOK_ID.put("Fitomaniana Jeremia", Integer.valueOf(25));
        // chapter : verse, then an optional "- verse" or "- chapter : verse".
        String range = "(\\d{1,3})" + S + "*:" + S + "*(\\d{1,3})(?:" + S + "*[-–]" + S + "*(\\d{1,3})(?:" + S
                + "*:" + S + "*(\\d{1,3}))?)?";
        // The book must start a word: "Rota" is not the end of "Karota".
        REF = Pattern.compile("(^|[^A-Za-zÀ-ÖØ-öø-ÿ'’-])("
                + BibleRefs.alternation(names) + ")" + S + "+" + range);
        NEXT_REF = Pattern.compile("^(" + S + "*;" + S + "*)" + range);
        SEE_ALSO = Pattern.compile("(?<![A-Za-z0-9_])[Jj]ereo(?:" + S + "+koa)?(?:" + S + "+ny" + S + "+hoe)?" + S
                + "+[«\"“]?" + S + "*");
        LIST_NEXT = Pattern.compile(S + "*," + S + "*(?:sy" + S + "+|na" + S + "+)?|" + S + "+(?:sy|na)" + S + "+");
        WORD = Pattern.compile(BibleRefs.NOT_S + "+");
    }

    private static final String PHRASE_END = ".,;:()[]«»\"“”\n";
    private static final int MAX_SEE_ALSO_WORDS = 4, MAX_SEE_ALSO_CHARS = 60;

    /** toRef: groups are chapter, verse, end, endVerse (null when absent). */
    private static void toRef(BibleRefs.Segment s, int bookId, String chapter, String verse, String end, String endVerse) {
        s.bookId = bookId;
        s.chapter = Integer.parseInt(chapter);
        s.verseStart = Integer.parseInt(verse);
        s.verseEnd = s.verseStart;
        if (endVerse == null) {
            if (end != null) s.verseEnd = Math.max(s.verseStart, Integer.parseInt(end));
        } else if (Integer.parseInt(end) == s.chapter) {
            // "41 : 7 - 41 : 15" only names its own chapter again.
            s.verseEnd = Math.max(s.verseStart, Integer.parseInt(endVerse));
        } else {
            s.verseEnd = END_OF_CHAPTER;
        }
    }

    /** The book name of a ref (Books.name, so "Fitomaniana" for 25). */
    static String bookName(int bookId) {
        return bookId >= 1 && bookId <= BibleRefs.BOOKS.length ? BibleRefs.BOOKS[bookId - 1] : "";
    }

    /** entryAtStart: the longest run of words at `from` naming an entry, up to the first punctuation: its end, and the id. */
    private static int[] entryAtStart(String text, int from, Finder f) {
        int stop = -1;
        for (int i = from; i < text.length(); i++) {
            if (PHRASE_END.indexOf(text.charAt(i)) >= 0) {
                stop = i;
                break;
            }
        }
        int runEnd = from + Math.min(stop == -1 ? text.length() - from : stop - from, MAX_SEE_ALSO_CHARS);
        List<Integer> wordEnds = new ArrayList<Integer>();
        Matcher w = WORD.matcher(text);
        w.region(from, runEnd);
        while (wordEnds.size() < MAX_SEE_ALSO_WORDS && w.find()) wordEnds.add(Integer.valueOf(w.end()));
        for (int n = wordEnds.size(); n > 0; n--) {
            int end = wordEnds.get(n - 1).intValue();
            int id = f.find(text.substring(from, end));
            if (id != -1) return new int[]{end, id};
        }
        return null;
    }

    /** linkSeeAlso over text[from, to): "Jereo X" and each one listed after it, as segments. */
    private static void linkSeeAlso(String paragraph, int from, int to, Finder f, List<BibleRefs.Segment> out) {
        String text = paragraph.substring(from, to);
        int plainStart = 0, searchFrom = 0;
        Matcher m = SEE_ALSO.matcher(text);
        while (searchFrom <= text.length() && m.find(searchFrom)) {
            int phraseStart = m.end();
            int[] found = entryAtStart(text, phraseStart, f);
            while (found != null) {
                if (phraseStart > plainStart) out.add(new BibleRefs.Segment('p', from + plainStart, from + phraseStart));
                BibleRefs.Segment e = new BibleRefs.Segment('e', from + phraseStart, from + found[0]);
                e.entryId = found[1];
                out.add(e);
                plainStart = found[0];
                Matcher next = LIST_NEXT.matcher(text);
                next.region(plainStart, text.length());
                if (!next.lookingAt()) break;
                phraseStart = next.end();
                found = entryAtStart(text, phraseStart, f);
            }
            searchFrom = Math.max(m.end(), plainStart);
        }
        if (plainStart < text.length()) out.add(new BibleRefs.Segment('p', from + plainStart, to));
    }

    /**
     * parseDictionaryParagraph: plain text, Bible refs and links to other
     * entries, covering the paragraph end to end.
     */
    static List<BibleRefs.Segment> parseParagraph(String text, Finder f) {
        List<BibleRefs.Segment> out = new ArrayList<BibleRefs.Segment>();
        int plainStart = 0, from = 0;
        Matcher m = REF.matcher(text);
        while (from <= text.length() && m.find(from)) {
            Integer id = BOOK_ID.get(m.group(2));
            int bookId = id == null ? 0 : id.intValue();
            int refStart = m.start() + m.group(1).length();
            if (refStart > plainStart) linkSeeAlso(text, plainStart, refStart, f, out);
            BibleRefs.Segment r = new BibleRefs.Segment('r', refStart, m.end());
            toRef(r, bookId, m.group(3), m.group(4), m.group(5), m.group(6));
            out.add(r);
            // "; 15 : 2" right after a ref: the same book.
            int end = m.end();
            Matcher next = NEXT_REF.matcher(text);
            while (true) {
                next.region(end, text.length());
                if (!next.lookingAt()) break;
                int sep = end + next.group(1).length();
                out.add(new BibleRefs.Segment('p', end, sep));
                BibleRefs.Segment more = new BibleRefs.Segment('r', sep, next.end());
                toRef(more, bookId, next.group(2), next.group(3), next.group(4), next.group(5));
                out.add(more);
                end = next.end();
            }
            plainStart = end;
            from = end;
        }
        if (text.length() > plainStart) linkSeeAlso(text, plainStart, text.length(), f, out);
        return out;
    }

    /**
     * resolveRef: null when the book cites a verse MG1865 doesn't have (it stays
     * plain text); a range past the chapter's end stops at its last verse.
     * lastVerse maps "bookId:chapter" to the chapter's last verse.
     */
    static int[] resolveRef(BibleRefs.Segment ref, Map<String, Integer> lastVerse) {
        Integer last = lastVerse.get(ref.bookId + ":" + ref.chapter);
        if (last == null || ref.verseStart < 1 || ref.verseStart > last.intValue()) return null;
        return new int[]{ref.verseStart, Math.min(ref.verseEnd, last.intValue())};
    }

    /** formatRef: "Genesisy 17:5-9", the app's way. */
    static String formatRef(String bookName, int chapter, int verseStart, int verseEnd) {
        return bookName + " " + chapter + ":" + verseStart + (verseEnd > verseStart ? "-" + verseEnd : "");
    }

    /** linkedEntries: every entry the text sends to, once each, in reading order, not itself. */
    static List<Integer> linkedEntries(List<List<BibleRefs.Segment>> paragraphs, int selfId) {
        List<Integer> ids = new ArrayList<Integer>();
        for (List<BibleRefs.Segment> segments : paragraphs) {
            for (BibleRefs.Segment s : segments) {
                Integer id = Integer.valueOf(s.entryId);
                if (s.kind == 'e' && s.entryId != selfId && !ids.contains(id)) ids.add(id);
            }
        }
        return ids;
    }

    private Dictionary() {}
}
