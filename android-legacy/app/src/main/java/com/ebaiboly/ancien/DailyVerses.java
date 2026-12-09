package com.ebaiboly.ancien;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * The verse calendar (constants/dailyVerses.ts: 365 days, Holy Week and
 * Christmas, from the app's daily-verses.txt) and a verse as the widget and
 * the reminders show it (readingReminder.ts verseForDate: the short book name,
 * the text without headings, notes or cross-references, Jesosy or Jesoa,
 * capitalized). Checked against the RN code by DailyVersesTest.
 */
final class DailyVerses {
    final List<LifeSituations.Verse> daily = new ArrayList<LifeSituations.Verse>(),
            holyWeek = new ArrayList<LifeSituations.Verse>(), christmas = new ArrayList<LifeSituations.Verse>();

    /** daily-verses.txt: D, H or C, then b c v to (- when one verse). */
    static DailyVerses parse(String text) {
        DailyVerses d = new DailyVerses();
        for (String line : text.split("\n")) {
            line = line.replace("\r", "");
            if (line.length() == 0 || line.startsWith("#")) continue;
            String[] f = line.split("\t", -1);
            LifeSituations.Verse v = new LifeSituations.Verse(Integer.parseInt(f[1]), Integer.parseInt(f[2]),
                    Integer.parseInt(f[3]), f[4].equals("-") ? 0 : Integer.parseInt(f[4]), false);
            if (f[0].equals("D")) d.daily.add(v);
            else if (f[0].equals("H")) d.holyWeek.add(v);
            else if (f[0].equals("C")) d.christmas.add(v);
        }
        return d;
    }

    /** easterSunday (Meeus/Jones/Butcher), as a day number. */
    static int easterSunday(int year) {
        int a = year % 19, b = year / 100, c = year % 100, d = b / 4, e = b % 4, f = (b + 8) / 25;
        int g = (b - f + 1) / 3, h = (19 * a + b - d - g + 15) % 30, i = c / 4, k = c % 4;
        int l = (32 + 2 * e + 2 * i - h - k) % 7, m = (a + 11 * h + 22 * l) / 451;
        int month = (h + l - 7 * m + 114) / 31, day = ((h + l - 7 * m + 114) % 31) + 1;
        return LifeSituations.daysFromCivil(year, month, day);
    }

    /** dailyVerseFor a calendar date (month 1-12). */
    LifeSituations.Verse forDate(int year, int month, int day) {
        int today = LifeSituations.daysFromCivil(year, month, day);
        int fromEaster = today - easterSunday(year);
        if (fromEaster >= -7 && fromEaster <= 1) return holyWeek.get(fromEaster + 7);
        if (month == 12 && day >= 24 && day <= 26) return christmas.get(day - 24);
        int dayOfYear = today - LifeSituations.daysFromCivil(year, 1, 1) + 1;
        return daily.get((dayOfYear - 1) % daily.size()); // Feb 29 wraps
    }

    // ---- verseForDate's text ----

    private static final String S = BibleRefs.S;
    private static final Pattern HEADING = Pattern.compile("<n>" + S + "*\\[.*?\\]" + S + "*</n>",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL),
            TAG = Pattern.compile("<[^>]*>"),
            NOTE = Pattern.compile(S + "*\\[\\*[^\\]]*\\]"),
            CROSS_REF = Pattern.compile(S + "*\\([^()]*[A-Za-z][^()]*\\d+" + S + "*[.:]" + S + "*\\d+[^()]*\\)"),
            SPACES = Pattern.compile(S + "+"),
            EDGES = Pattern.compile("^" + S + "+|" + S + "+$");

    /** plainVerseText: no section heading, tag, translator's note, star or inline cross-reference. */
    static String plain(String text) {
        String t = HEADING.matcher(text).replaceAll("");
        t = TAG.matcher(t).replaceAll("");
        t = NOTE.matcher(t).replaceAll("");
        t = t.replace("*", "");
        t = CROSS_REF.matcher(t).replaceAll("");
        t = SPACES.matcher(t).replaceAll(" ");
        return EDGES.matcher(t).replaceAll("");
    }

    /** capitalize: a verse picked out of its sentence can start lowercase. */
    static String capitalize(String text) {
        if (text.length() == 0) return text;
        return String.valueOf(text.charAt(0)).toUpperCase(Locale.ROOT) + text.substring(1);
    }

    /** {"Salamo 23:1", the text} from the verses' raw texts and the book's name in the database. */
    static String[] format(LifeSituations.Verse ref, String bookName, List<String> texts, boolean jesoa) {
        // rows.map(plainVerseText).join(' ')
        StringBuilder joined = new StringBuilder();
        for (int i = 0; i < texts.size(); i++) {
            if (i > 0) joined.append(' ');
            joined.append(plain(texts.get(i)));
        }
        String label = BookNames.shortName(ref.b, bookName.trim()) + " " + ref.c + ":" + ref.v + (ref.to > 0 ? "-" + ref.to : "");
        return new String[]{label, capitalize(Ui.jesusName(joined.toString(), jesoa))};
    }

    /** The verse read from the Bible database, or null when MG1865 doesn't have it. */
    static String[] read(android.content.Context c, LifeSituations.Verse ref, boolean jesoa) throws java.io.IOException {
        android.database.Cursor cur = Db.bible(c).rawQuery(
                "SELECT v.text, b.name FROM Verses v JOIN Books b ON b.id = v.book_id WHERE v.book_id = ?"
                        + " AND v.chapter = ? AND v.verse_number BETWEEN ? AND ? ORDER BY v.verse_number",
                new String[]{String.valueOf(ref.b), String.valueOf(ref.c), String.valueOf(ref.v),
                        String.valueOf(ref.to > 0 ? ref.to : ref.v)});
        try {
            List<String> texts = new ArrayList<String>();
            String name = null;
            while (cur.moveToNext()) {
                texts.add(cur.getString(0));
                if (name == null) name = cur.getString(1);
            }
            return texts.isEmpty() ? null : format(ref, name, texts, jesoa);
        } finally {
            cur.close();
        }
    }
}
