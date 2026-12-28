package com.ebaiboly.ancien;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Personal notes (types/notes.ts, NotesContext.tsx, useNoteDetails.ts): kept
 * as the RN app keeps them, a JSON list under "notes_v1". A note belongs to
 * verses (book, chapter, first and last verse) or to a stanza of a hymn
 * (0 = the chorus, null = the whole hymn).
 */
final class Notes {
    static final String KEY = "notes_v1";

    static final class Note {
        String id, text, createdAt, updatedAt;
        boolean bible;
        int bookId, chapter, verseStart, verseEnd;
        String hymnId;
        Integer stanza; // null: the whole hymn

        Note copy() {
            Note n = new Note();
            n.id = id;
            n.text = text;
            n.createdAt = createdAt;
            n.updatedAt = updatedAt;
            n.bible = bible;
            n.bookId = bookId;
            n.chapter = chapter;
            n.verseStart = verseStart;
            n.verseEnd = verseEnd;
            n.hymnId = hymnId;
            n.stanza = stanza;
            return n;
        }

        /** sameAnchorStart: same first verse in the same chapter, or the same stanza (or whole hymn). */
        boolean sameStart(Note o) {
            if (bible != o.bible) return false;
            if (bible) return bookId == o.bookId && chapter == o.chapter && verseStart == o.verseStart;
            return hymnId.equals(o.hymnId) && (stanza == null ? o.stanza == null : stanza.equals(o.stanza));
        }

        boolean sameAnchor(Note o) {
            return sameStart(o) && (!bible || verseEnd == o.verseEnd);
        }

        JSONObject toJson() throws JSONException {
            JSONObject a = new JSONObject();
            if (bible) {
                a.put("kind", "bible");
                a.put("bookId", bookId);
                a.put("chapter", chapter);
                a.put("verseStart", verseStart);
                a.put("verseEnd", verseEnd);
            } else {
                a.put("kind", "hymn");
                a.put("hymnId", hymnId);
                a.put("stanza", stanza == null ? JSONObject.NULL : stanza);
            }
            JSONObject o = new JSONObject();
            o.put("id", id);
            o.put("anchor", a);
            o.put("text", text);
            o.put("createdAt", createdAt);
            o.put("updatedAt", updatedAt);
            return o;
        }

        static Note fromJson(JSONObject o) {
            JSONObject a = o.optJSONObject("anchor");
            if (a == null) return null;
            Note n = new Note();
            n.id = o.optString("id");
            n.text = o.optString("text", "");
            n.createdAt = o.optString("createdAt", "");
            n.updatedAt = o.optString("updatedAt", "");
            n.bible = "bible".equals(a.optString("kind"));
            if (n.bible) {
                n.bookId = a.optInt("bookId");
                n.chapter = a.optInt("chapter");
                n.verseStart = a.optInt("verseStart");
                n.verseEnd = a.optInt("verseEnd", n.verseStart);
            } else {
                n.hymnId = a.optString("hymnId");
                n.stanza = a.isNull("stanza") ? null : Integer.valueOf(a.optInt("stanza"));
            }
            return n;
        }
    }

    static Note bible(int book, int chapter, int verse) {
        Note n = new Note();
        n.bible = true;
        n.bookId = book;
        n.chapter = chapter;
        n.verseStart = n.verseEnd = verse;
        return n;
    }

    static Note hymn(String hymnId, Integer stanza) {
        Note n = new Note();
        n.hymnId = hymnId;
        n.stanza = stanza;
        return n;
    }

    // ---- Storage ----

    static List<Note> all(Context c) {
        List<Note> out = new ArrayList<Note>();
        JSONArray a = Store.list(c, KEY);
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            Note n = o == null ? null : Note.fromJson(o);
            if (n != null) out.add(n);
        }
        return out;
    }

    private static void write(Context c, List<Note> notes) {
        JSONArray a = new JSONArray();
        try {
            for (Note n : notes) a.put(n.toJson());
        } catch (JSONException e) {
            return;
        }
        c.getSharedPreferences(Palette.PREFS, Context.MODE_PRIVATE).edit().putString(KEY, a.toString()).commit();
    }

    /** saveNote: replaces the note with that id, or adds it at the end. */
    static void save(Context c, Note note) {
        List<Note> notes = all(c);
        boolean found = false;
        for (int i = 0; i < notes.size(); i++) {
            if (notes.get(i).id.equals(note.id)) {
                notes.set(i, note);
                found = true;
            }
        }
        if (!found) notes.add(note);
        write(c, notes);
    }

    static void remove(Context c, String id) {
        List<Note> notes = all(c);
        for (int i = notes.size() - 1; i >= 0; i--) if (notes.get(i).id.equals(id)) notes.remove(i);
        write(c, notes);
    }

    static Note byId(Context c, String id) {
        for (Note n : all(c)) if (n.id.equals(id)) return n;
        return null;
    }

    static List<Note> ofChapter(Context c, int book, int chapter) {
        List<Note> out = new ArrayList<Note>();
        for (Note n : all(c)) if (n.bible && n.bookId == book && n.chapter == chapter) out.add(n);
        return out;
    }

    static List<Note> ofHymn(Context c, String hymnId) {
        List<Note> out = new ArrayList<Note>();
        for (Note n : all(c)) if (!n.bible && hymnId.equals(n.hymnId)) out.add(n);
        return out;
    }

    /** The stored note starting where `at` starts, if any. */
    static Note startingAt(List<Note> notes, Note at) {
        for (Note n : notes) if (n.sameStart(at)) return n;
        return null;
    }

    /** generateNoteId: base-36 time, "_", 8 random base-36 characters. */
    static String newId() {
        StringBuilder r = new StringBuilder();
        java.util.Random random = new java.util.Random();
        for (int i = 0; i < 8; i++) r.append(Character.forDigit(random.nextInt(36), 36));
        return Long.toString(System.currentTimeMillis(), 36) + "_" + r;
    }

    static String now() {
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.US);
        f.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
        return f.format(new java.util.Date());
    }

    /** formatNoteDate: "13/10/2026", in the phone's time zone. */
    static String date(String iso) {
        try {
            java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.US);
            f.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
            Calendar c = Calendar.getInstance();
            c.setTime(f.parse(iso));
            int d = c.get(Calendar.DAY_OF_MONTH), m = c.get(Calendar.MONTH) + 1;
            return (d < 10 ? "0" : "") + d + "/" + (m < 10 ? "0" : "") + m + "/" + c.get(Calendar.YEAR);
        } catch (Exception e) {
            return "";
        }
    }

    /** compareNotes: Bible order (book, chapter, verse), then hymns; a whole-hymn note before its stanzas. */
    static void sort(List<Note> notes) {
        Collections.sort(notes, new Comparator<Note>() {
            public int compare(Note x, Note y) {
                if (x.bible != y.bible) return x.bible ? -1 : 1;
                if (x.bible) {
                    if (x.bookId != y.bookId) return x.bookId - y.bookId;
                    if (x.chapter != y.chapter) return x.chapter - y.chapter;
                    return x.verseStart - y.verseStart;
                }
                int h = x.hymnId.compareTo(y.hymnId);
                if (h != 0) return h;
                return (x.stanza == null ? -1 : x.stanza.intValue()) - (y.stanza == null ? -1 : y.stanza.intValue());
            }
        });
    }

    // ---- Previews (noteSnippetBudget, noteSnippet) ----

    /** {maxWords, maxChars} by window width in dp. */
    static int[] budget(float widthDp) {
        return widthDp < 400 ? new int[]{3, 28} : widthDp < 600 ? new int[]{4, 36} : new int[]{6, 52};
    }

    static String snippet(String text, int[] budget) {
        String trimmed = text.trim();
        String first = trimmed.split("\n", -1)[0].trim();
        List<String> words = new ArrayList<String>();
        for (String w : first.split("\\s+")) if (w.length() > 0) words.add(w);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < Math.min(budget[0], words.size()); i++) b.append(i > 0 ? " " : "").append(words.get(i));
        String out = b.toString();
        boolean cut = words.size() > budget[0] || trimmed.indexOf('\n') >= 0;
        if (out.length() > budget[1]) {
            int lastSpace = out.lastIndexOf(' ', budget[1]);
            out = lastSpace > 0 ? out.substring(0, lastSpace) : out.substring(0, budget[1]);
            cut = true;
        }
        return cut ? out + "…" : out;
    }

    // ---- What the note list shows (useNoteDetails) ----

    static final class Details {
        String bookName = "", reference = "", shortReference = "", quote = "";
    }

    private static String range(int start, int end) {
        return end > start ? start + "-" + end : String.valueOf(start);
    }

    static Details details(Context c, Note n, boolean jesoa) {
        Details d = new Details();
        try {
            if (n.bible) {
                SQLiteDatabase db = Db.bible(c);
                Cursor b = db.rawQuery("SELECT name FROM Books WHERE id = ?", new String[]{String.valueOf(n.bookId)});
                try {
                    if (b.moveToFirst()) d.bookName = b.getString(0);
                } finally {
                    b.close();
                }
                String r = n.chapter + ":" + range(n.verseStart, n.verseEnd);
                d.reference = d.bookName + " " + r;
                d.shortReference = BookNames.shortName(n.bookId, d.bookName) + " " + r;
                Cursor v = db.rawQuery("SELECT text FROM Verses WHERE book_id = ? AND chapter = ?"
                                + " AND verse_number BETWEEN ? AND ? ORDER BY verse_number",
                        new String[]{String.valueOf(n.bookId), String.valueOf(n.chapter),
                                String.valueOf(n.verseStart), String.valueOf(n.verseEnd)});
                StringBuilder q = new StringBuilder();
                try {
                    while (v.moveToNext()) q.append(q.length() > 0 ? " " : "").append(Ui.jesusName(v.getString(0), jesoa));
                } finally {
                    v.close();
                }
                d.quote = q.toString();
                return d;
            }
            SQLiteDatabase db = Db.hymns(c);
            Cursor h = db.rawQuery("SELECT number, category, title FROM Hymns WHERE id = ?", new String[]{n.hymnId});
            try {
                if (!h.moveToFirst()) return d;
                String cat = h.isNull(1) || h.getString(1).length() == 0 ? ""
                        : h.getString(1).toUpperCase(java.util.Locale.ENGLISH) + " ";
                String label = cat + h.getInt(0);
                String title = h.isNull(2) ? "" : h.getString(2).trim();
                String part = n.stanza == null ? title : n.stanza.intValue() == 0 ? Hymnals.CHORUS : String.valueOf(n.stanza);
                d.reference = d.shortReference = part.length() > 0 ? label + " · " + part : label;
            } finally {
                h.close();
            }
            if (n.stanza != null) {
                // useNoteDetails: the rows numbered as the stanza (0 = the chorus).
                Cursor s = db.rawQuery("SELECT text FROM HymnVerses WHERE hymn_id = ? AND verse_number = ?"
                        + " ORDER BY verse_number", new String[]{n.hymnId, String.valueOf(n.stanza)});
                StringBuilder q = new StringBuilder();
                try {
                    while (s.moveToNext()) q.append(q.length() > 0 ? " / " : "").append(HymnNotes.split(s.getString(0)).text.trim());
                } finally {
                    s.close();
                }
                d.quote = q.toString();
            }
        } catch (java.io.IOException e) {
            // the databases could not be opened: show the note without its reference
        }
        return d;
    }

    private Notes() {}
}
