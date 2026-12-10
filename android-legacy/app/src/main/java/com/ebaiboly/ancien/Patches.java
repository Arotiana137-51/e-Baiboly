package com.ebaiboly.ancien;

import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Small fixes to the Bible and hymn texts, from the site (PatchManager.ts,
 * patchSchema.ts, applyBiblePatch and applyHymnsPatch; the files of
 * docs/patches): a few hundred bytes instead of a whole new app. Asked at
 * launch, from Android 4.1, never more than once in 5 minutes. Each file is
 * checked field by field, then applied whole or not at all; the first that
 * fails stops the chain until the next launch. Nothing here ever shows.
 */
final class Patches {
    private static final String BASE = "https://arotiana137-51.github.io/e-Baiboly/patches",
            LAST_CHECK = "@patch_manager_last_check";
    private static final long THROTTLE_MS = 5 * 60 * 1000;

    /** At launch, once the databases are there. */
    static void check(Context context) {
        final Context c = context.getApplicationContext();
        final SharedPreferences prefs = c.getSharedPreferences(Palette.PREFS, Context.MODE_PRIVATE);
        if (!Net.available()) return;
        long last = 0;
        try {
            last = Long.parseLong(prefs.getString(LAST_CHECK, "0"));
        } catch (NumberFormatException e) {
            // asked again
        }
        long since = System.currentTimeMillis() - last;
        if (since >= 0 && since < THROTTLE_MS) return;
        Thread t = new Thread("patches") {
            @Override
            public void run() {
                try {
                    // Offline, the first request fails and the next launch asks again.
                    sync(c, "bible", Db.BIBLE);
                    sync(c, "hymns", Db.HYMNS);
                    prefs.edit().putString(LAST_CHECK, String.valueOf(System.currentTimeMillis())).commit();
                } catch (IOException e) {
                    // Later. The log tells a phone offline from one the site refuses (old ciphers).
                    android.util.Log.w("ancien", "text fixes: " + e + "; " + Net.ciphers());
                }
            }
        };
        t.setPriority(Thread.MIN_PRIORITY);
        t.start();
    }

    /** syncTarget. An IOException: no answer from the site. */
    private static void sync(Context c, String target, String name) throws IOException {
        JSONObject index = json(BASE + "/" + target + "/index.json");
        if (index == null) return;
        File file = c.getDatabasePath(name);
        List<Integer> pending = pending(index, Db.version(file));
        for (Integer version : pending) {
            JSONObject patch = json(BASE + "/" + target + "/" + version + ".json");
            if (patch == null || !valid(patch, target, version.intValue())) return;
            // Its own connection: the readers' one sees the change once it is whole.
            SQLiteDatabase db = null;
            try {
                db = SQLiteDatabase.openDatabase(file.getPath(), null,
                        SQLiteDatabase.OPEN_READWRITE | SQLiteDatabase.NO_LOCALIZED_COLLATORS);
                apply(db, patch, target.equals("bible"));
            } catch (RuntimeException e) {
                return; // full phone, locked file: nothing was kept
            } catch (JSONException e) {
                return;
            } finally {
                if (db != null) db.close();
            }
        }
    }

    /** The answer as JSON; null for an error page or anything else. */
    private static JSONObject json(String url) throws IOException {
        Net.Answer a = Net.request(url, null);
        if (a.status != 200 || !a.type.contains("application/json") && !a.type.contains("text/plain")) return null;
        try {
            return new JSONObject(a.body);
        } catch (JSONException e) {
            return null;
        }
    }

    // ---- Checks (patchSchema.ts) ----

    private static boolean whole(Object v, long min, long max) {
        if (!(v instanceof Integer) && !(v instanceof Long)) return false;
        long n = ((Number) v).longValue();
        return n >= min && n <= max;
    }

    private static boolean date(Object v) {
        return whole(v, 20000000, 99999999);
    }

    /** The versions to apply, in order; none when up to date, too far behind, or the index is malformed. */
    static List<Integer> pending(JSONObject index, int onDisk) {
        List<Integer> out = new ArrayList<Integer>();
        JSONArray all = index.optJSONArray("patches");
        if (!date(index.opt("latest")) || !date(index.opt("minBaseline")) || all == null) return out;
        if (onDisk >= index.optInt("latest") || onDisk < index.optInt("minBaseline")) return out;
        for (int i = 0; i < all.length(); i++) {
            if (!date(all.opt(i))) return new ArrayList<Integer>();
            if (all.optInt(i) > onDisk) out.add(Integer.valueOf(all.optInt(i)));
        }
        Collections.sort(out);
        return out;
    }

    private static boolean text(Object v) {
        return v instanceof String;
    }

    private static boolean textOrNone(JSONObject o, String key) {
        return o.isNull(key) || text(o.opt(key));
    }

    /** parsePatchFile, and the hymns and books rows too, since they reach the database as well. */
    static boolean valid(JSONObject p, String target, int version) {
        if (!target.equals(p.opt("appliesTo")) || !whole(p.opt("version"), version, version)) return false;
        boolean bible = target.equals("bible");
        JSONArray rows = p.optJSONArray(bible ? "verses" : "hymnVerses"), heads = p.optJSONArray(bible ? "books" : "hymns");
        for (int i = 0; rows != null && i < rows.length(); i++) {
            JSONObject r = rows.optJSONObject(i);
            if (r == null || !text(r.opt("text")) || !text(r.opt("text_plain"))) return false;
            if (bible ? !whole(r.opt("book_id"), 1, 66) || !whole(r.opt("chapter"), 1, 200)
                    || !whole(r.opt("verse_number"), 1, 200) || !r.has("title") || !textOrNone(r, "title")
                    : !text(r.opt("hymn_id")) || r.optString("hymn_id").length() == 0
                    || !whole(r.opt("verse_number"), 0, 50) || !textOrNone(r, "heading")
                    || !whole(r.opt("is_chorus"), 0, 1)) return false;
        }
        for (int i = 0; heads != null && i < heads.length(); i++) {
            JSONObject r = heads.optJSONObject(i);
            if (r == null) return false;
            if (bible ? !whole(r.opt("id"), 1, 66) || !text(r.opt("name")) || !text(r.opt("testament"))
                    || !whole(r.opt("chapters"), 1, 200) || !text(r.opt("filename"))
                    : !text(r.opt("id")) || !whole(r.opt("number"), 1, 100000) || !text(r.opt("category"))
                    || !text(r.opt("title")) || !text(r.opt("title_plain")) || !textOrNone(r, "authors")
                    || !text(r.opt("authors_plain")) || !textOrNone(r, "note")) return false;
        }
        return true;
    }

    // ---- The change ----

    private static void apply(SQLiteDatabase db, JSONObject p, boolean bible) throws JSONException {
        db.beginTransaction();
        try {
            if (bible) {
                JSONArray books = p.optJSONArray("books"), verses = p.optJSONArray("verses");
                for (int i = 0; books != null && i < books.length(); i++) {
                    put(db, "Books", books.getJSONObject(i), "id", "name", "testament", "chapters", "filename");
                }
                for (int i = 0; verses != null && i < verses.length(); i++) {
                    JSONObject v = verses.getJSONObject(i);
                    long id = id(db, "SELECT id FROM Verses WHERE book_id = ? AND chapter = ? AND verse_number = ?",
                            v.getString("book_id"), v.getString("chapter"), v.getString("verse_number"));
                    row(db, "Verses", "VersesPlain", id, v, "book_id", "chapter", "verse_number", "text", "title");
                }
            } else {
                JSONArray hymns = p.optJSONArray("hymns"), verses = p.optJSONArray("hymnVerses");
                for (int i = 0; hymns != null && i < hymns.length(); i++) {
                    JSONObject h = hymns.getJSONObject(i);
                    put(db, "Hymns", h, "id", "number", "category", "title", "authors", "note");
                    put(db, "HymnsPlain", new JSONObject().put("hymn_id", h.getString("id"))
                            .put("title_plain", h.getString("title_plain")).put("authors_plain", h.getString("authors_plain")),
                            "hymn_id", "title_plain", "authors_plain");
                }
                for (int i = 0; verses != null && i < verses.length(); i++) {
                    JSONObject v = verses.getJSONObject(i);
                    long id = id(db, "SELECT id FROM HymnVerses WHERE hymn_id = ? AND verse_number = ?",
                            v.getString("hymn_id"), v.getString("verse_number"));
                    row(db, "HymnVerses", "HymnVersesPlain", id, v, "hymn_id", "verse_number", "heading", "text", "is_chorus");
                }
            }
            db.setVersion(p.getInt("version"));
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    private static long id(SQLiteDatabase db, String sql, String... args) {
        Cursor c = db.rawQuery(sql, args);
        try {
            return c.moveToFirst() ? c.getLong(0) : -1;
        } finally {
            c.close();
        }
    }

    private static ContentValues values(JSONObject o, String... columns) throws JSONException {
        ContentValues v = new ContentValues();
        for (String c : columns) {
            if (o.isNull(c)) v.putNull(c);
            else v.put(c, o.getString(c)); // a column of whole numbers stores it as one
        }
        return v;
    }

    /** Updates the row whose first column is the same, or adds it. */
    private static void put(SQLiteDatabase db, String table, JSONObject o, String... columns) throws JSONException {
        ContentValues v = values(o, columns);
        if (db.update(table, v, columns[0] + " = ?", new String[]{o.getString(columns[0])}) == 0) {
            db.insertOrThrow(table, null, v);
        }
    }

    /** A verse or stanza, and its search text under the same id. */
    private static void row(SQLiteDatabase db, String table, String plain, long id, JSONObject o, String... columns)
            throws JSONException {
        ContentValues v = values(o, columns);
        if (id < 0) id = db.insertOrThrow(table, null, v);
        else db.update(table, v, "id = ?", new String[]{String.valueOf(id)});
        put(db, plain, new JSONObject().put("id", id).put("text_plain", o.getString("text_plain")), "id", "text_plain");
    }

    private Patches() {}
}
