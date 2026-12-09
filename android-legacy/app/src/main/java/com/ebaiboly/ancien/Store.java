package com.ebaiboly.ancien;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Favorites and history, kept as the RN app keeps them in AsyncStorage: JSON
 * lists under the same keys and with the same fields (useFavorites.tsx,
 * useHymnFavorites.tsx, useBibleHistory.tsx, useHymnHistory.tsx), here in
 * the app's SharedPreferences.
 */
final class Store {
    static final String BIBLE_FAVORITES = "favorites_verses", HYMN_FAVORITES = "favorites_hymns",
            BIBLE_HISTORY = "bible_history", HYMN_HISTORY = "hymn_history";
    private static final int MAX_HISTORY_ITEMS = 50;

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(Palette.PREFS, Context.MODE_PRIVATE);
    }

    static JSONArray list(Context c, String key) {
        String s = prefs(c).getString(key, null);
        if (s == null) return new JSONArray();
        try {
            return new JSONArray(s);
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    private static void save(Context c, String key, JSONArray a) {
        prefs(c).edit().putString(key, a.toString()).commit();
        if (BIBLE_FAVORITES.equals(key)) Widget.refresh(c); // its heart
    }

    /** The list without the items for which drop says so (JSONArray.remove only exists from Android 4.4). */
    private interface Drop {
        boolean drop(JSONObject o);
    }

    private static JSONArray without(JSONArray a, Drop d) {
        JSONArray out = new JSONArray();
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null && !d.drop(o)) out.put(o);
        }
        return out;
    }

    private static String now() {
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.US);
        f.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
        return f.format(new java.util.Date());
    }

    // ---- Bible favorites ----

    static boolean isBibleFavorite(Context c, int book, int chapter, int verse) {
        JSONArray a = list(c, BIBLE_FAVORITES);
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null && sameVerse(o, book, chapter, verse)) return true;
        }
        return false;
    }

    private static boolean sameVerse(JSONObject o, int book, int chapter, int verse) {
        return o.optInt("book_id") == book && o.optInt("chapter") == chapter && o.optInt("verse_number") == verse;
    }

    /** addToFavorites(verse, bookName): appended, unless already there. */
    static void addBibleFavorite(Context c, int id, int book, int chapter, int verse, String text, String title,
                                 String bookName) {
        if (isBibleFavorite(c, book, chapter, verse)) return;
        JSONArray a = list(c, BIBLE_FAVORITES);
        try {
            JSONObject o = new JSONObject();
            o.put("id", id);
            o.put("book_id", book);
            o.put("chapter", chapter);
            o.put("verse_number", verse);
            o.put("text", text);
            o.put("title", title == null ? JSONObject.NULL : title);
            o.put("bookName", bookName);
            o.put("addedAt", now());
            a.put(o);
        } catch (JSONException e) {
            return;
        }
        save(c, BIBLE_FAVORITES, a);
    }

    static void removeBibleFavorite(Context c, final int book, final int chapter, final int verse) {
        save(c, BIBLE_FAVORITES, without(list(c, BIBLE_FAVORITES), new Drop() {
            public boolean drop(JSONObject o) {
                return sameVerse(o, book, chapter, verse);
            }
        }));
    }

    // ---- Hymn favorites ----

    static void addHymnFavorite(Context c, String id, int number, String category, String title, String note) {
        JSONArray a = list(c, HYMN_FAVORITES);
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null && id.equals(o.optString("id"))) return;
        }
        try {
            JSONObject o = new JSONObject();
            o.put("id", id);
            o.put("number", number);
            if (category != null) o.put("category", category);
            o.put("title", title == null ? "" : title);
            o.put("authors", new JSONArray());
            o.put("note", note == null ? JSONObject.NULL : note);
            o.put("addedAt", now());
            a.put(o);
        } catch (JSONException e) {
            return;
        }
        save(c, HYMN_FAVORITES, a);
    }

    static void removeHymnFavorite(Context c, final String id) {
        save(c, HYMN_FAVORITES, without(list(c, HYMN_FAVORITES), new Drop() {
            public boolean drop(JSONObject o) {
                return id.equals(o.optString("id"));
            }
        }));
    }

    // ---- History: newest first, at most 50, an item seen again moves to the top ----

    static void logAccess(Context c, String key, final String id, String title) {
        JSONArray rest = without(list(c, key), new Drop() {
            public boolean drop(JSONObject o) {
                return id.equals(o.optString("id"));
            }
        });
        JSONArray out = new JSONArray();
        try {
            JSONObject o = new JSONObject();
            o.put("id", id);
            o.put("title", title);
            o.put("lastAccessed", System.currentTimeMillis());
            out.put(o);
        } catch (JSONException e) {
            return;
        }
        for (int i = 0; i < rest.length() && out.length() < MAX_HISTORY_ITEMS; i++) out.put(rest.opt(i));
        save(c, key, out);
    }

    /** logAccess(verse, bookName) for a chapter: verse 1, as MainScreen logs it. */
    static void logBible(Context c, int book, String bookName, int chapter) {
        logAccess(c, BIBLE_HISTORY, book + "-" + chapter + "-1", bookName + " " + chapter + ":1");
    }

    static void logHymn(Context c, String id, String category, int number) {
        String cat = category == null || category.length() == 0 ? "" : category.toUpperCase(java.util.Locale.ENGLISH) + " ";
        logAccess(c, HYMN_HISTORY, id, cat + "Hymne " + number);
    }

    static void removeHistory(Context c, String key, final String id) {
        save(c, key, without(list(c, key), new Drop() {
            public boolean drop(JSONObject o) {
                return id.equals(o.optString("id"));
            }
        }));
    }

    static void clearHistory(Context c, String key) {
        prefs(c).edit().remove(key).commit();
    }

    private Store() {}
}
