package com.ebaiboly.ancien;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * useDictionary.ts: the headwords and the chapter sizes, read once per app run
 * and shared by the list and every entry; the recent lookups under the RN key
 * "dictionary.recent" ([{"word": ...}], newest first, at most 8).
 */
final class DictionaryStore {
    private static final String RECENT_KEY = "dictionary.recent";
    private static final int RECENT_MAX = 8;

    private static List<Dictionary.Word> words;
    private static Dictionary.Finder finder;
    private static Map<String, Integer> chapterSizes;

    /** The 3167 headwords, indexed; on a worker thread the first time. */
    static synchronized List<Dictionary.Word> words(Context c) throws IOException {
        if (words == null) {
            List<Integer> ids = new ArrayList<Integer>();
            List<String> list = new ArrayList<String>();
            Cursor cur = Db.bible(c).rawQuery("SELECT id, word FROM Dictionary ORDER BY id", null);
            try {
                while (cur.moveToNext()) {
                    ids.add(Integer.valueOf(cur.getInt(0)));
                    list.add(cur.getString(1));
                }
            } finally {
                cur.close();
            }
            int[] a = new int[ids.size()];
            for (int i = 0; i < a.length; i++) a[i] = ids.get(i).intValue();
            words = Dictionary.index(a, list.toArray(new String[0]));
            finder = new Dictionary.Finder(words);
        }
        return words;
    }

    static synchronized Dictionary.Finder finder(Context c) throws IOException {
        words(c);
        return finder;
    }

    /** The headword with this id (ids follow the book's order from 1), or null. */
    static Dictionary.Word word(Context c, int id) throws IOException {
        List<Dictionary.Word> all = words(c);
        return id >= 1 && id <= all.size() && all.get(id - 1).id == id ? all.get(id - 1) : null;
    }

    /** "bookId:chapter" to the chapter's last verse. */
    static synchronized Map<String, Integer> chapterSizes(Context c) throws IOException {
        if (chapterSizes == null) {
            Map<String, Integer> m = new HashMap<String, Integer>();
            Cursor cur = Db.bible(c).rawQuery(
                    "SELECT book_id, chapter, MAX(verse_number) FROM Verses GROUP BY book_id, chapter", null);
            try {
                while (cur.moveToNext()) m.put(cur.getInt(0) + ":" + cur.getInt(1), Integer.valueOf(cur.getInt(2)));
            } finally {
                cur.close();
            }
            chapterSizes = m;
        }
        return chapterSizes;
    }

    /** {word, text} of an entry, or null. */
    static String[] entry(Context c, int id) throws IOException {
        Cursor cur = Db.bible(c).rawQuery("SELECT word, text FROM Dictionary WHERE id = ?",
                new String[]{String.valueOf(id)});
        try {
            return cur.moveToFirst() ? new String[]{cur.getString(0), cur.getString(1)} : null;
        } finally {
            cur.close();
        }
    }

    /** loadDictionaryPassage: {verse number, text without its notes and stars} of the cited verses. */
    static List<Object[]> passage(Context c, int bookId, int chapter, int from, int to) throws IOException {
        SQLiteDatabase db = Db.bible(c);
        List<Object[]> out = new ArrayList<Object[]>();
        Cursor cur = db.rawQuery("SELECT verse_number, text FROM Verses WHERE book_id = ? AND chapter = ?"
                        + " AND verse_number BETWEEN ? AND ? ORDER BY verse_number",
                new String[]{String.valueOf(bookId), String.valueOf(chapter), String.valueOf(from), String.valueOf(to)});
        try {
            while (cur.moveToNext()) {
                out.add(new Object[]{Integer.valueOf(cur.getInt(0)),
                        VerseText.withoutFootnotes(cur.getString(1)).replace("*", "")});
            }
        } finally {
            cur.close();
        }
        return out;
    }

    // ---- Recent lookups ----

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(Palette.PREFS, Context.MODE_PRIVATE);
    }

    /** The headwords looked up lately, newest first. */
    static List<String> recent(Context c) {
        List<String> out = new ArrayList<String>();
        try {
            JSONArray a = new JSONArray(prefs(c).getString(RECENT_KEY, "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                Object w = o == null ? null : o.opt("word");
                if (w instanceof String) out.add((String) w);
            }
        } catch (JSONException e) {
            // unreadable: none
        }
        return out;
    }

    static void addRecent(Context c, String word) {
        List<String> list = recent(c);
        list.remove(word);
        list.add(0, word);
        JSONArray a = new JSONArray();
        try {
            for (int i = 0; i < Math.min(RECENT_MAX, list.size()); i++) a.put(new JSONObject().put("word", list.get(i)));
        } catch (JSONException e) {
            return;
        }
        prefs(c).edit().putString(RECENT_KEY, a.toString()).commit();
    }

    static void clearRecent(Context c) {
        prefs(c).edit().remove(RECENT_KEY).commit();
    }

    private DictionaryStore() {}
}
