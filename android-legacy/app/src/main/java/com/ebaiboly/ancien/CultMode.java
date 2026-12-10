package com.ebaiboly.ancien;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Worship mode, Fotoam-pivavahana (CultModeContext.tsx, types/cultMode.ts):
 * the playlist and the session, under the RN app's own keys and JSON
 * (cult_playlist_v1: {"entries": [...]}, cult_mode_active_v1:
 * {"isActive", "index"}). The rules are plain Java, for CultModeTest.
 * Not ported: beginTutorial / endTutorial (the tutorials come in lot 14).
 */
final class CultMode {
    static final String PLAYLIST_KEY = "cult_playlist_v1", ACTIVE_KEY = "cult_mode_active_v1";
    /** WHOLE_CHAPTER_VERSE_END: the verseEnd of whole chapters saved before isWholeChapter existed. */
    static final int WHOLE_CHAPTER_VERSE_END = 999;

    /** CultBibleEntry or CultHymnEntry. */
    static final class Entry {
        String id, type, label;
        int bookId, chapter, verseStart, verseEnd;
        String bookName;
        /** Null on entries saved before the field existed. */
        Boolean wholeChapter;
        String hymnId, category, title;
        int hymnNumber;

        boolean bible() {
            return "bible".equals(type);
        }

        /** isWholeChapterEntry. */
        boolean isWholeChapter() {
            return wholeChapter != null ? wholeChapter.booleanValue() : verseEnd >= WHOLE_CHAPTER_VERSE_END;
        }

        static Entry bible(int bookId, String bookName, int chapter, int verseStart, int verseEnd, boolean whole) {
            Entry e = new Entry();
            e.type = "bible";
            e.bookId = bookId;
            e.bookName = bookName;
            e.chapter = chapter;
            e.verseStart = verseStart;
            e.verseEnd = verseEnd;
            e.wholeChapter = Boolean.valueOf(whole);
            e.label = bibleLabel(bookName, chapter, verseStart, verseEnd);
            return e;
        }

        static Entry hymn(String hymnId, String category, int number, String title) {
            Entry e = new Entry();
            e.type = "hymn";
            e.hymnId = hymnId;
            e.category = category;
            e.hymnNumber = number;
            e.title = title;
            e.label = hymnLabel(category, number, title);
            return e;
        }
    }

    /** buildBibleLabel. */
    static String bibleLabel(String bookName, int chapter, int verseStart, int verseEnd) {
        return verseStart == verseEnd ? bookName + " " + chapter + ":" + verseStart
                : bookName + " " + chapter + ":" + verseStart + "-" + verseEnd;
    }

    /** buildHymnLabel. */
    static String hymnLabel(String category, int number, String title) {
        return category + " " + number + " — " + title;
    }

    /** Where the state goes after each change. */
    interface Saver {
        void playlist(List<Entry> entries);

        void active(boolean active, int index);
    }

    final List<Entry> entries = new ArrayList<Entry>();
    private final Saver saver;
    private boolean active;
    private int index, revealTick;

    CultMode(Saver saver) {
        this.saver = saver;
    }

    boolean active() {
        return active;
    }

    int index() {
        return index;
    }

    /** Bumped by goTo, so a tap on the entry already playing still brings the reader back to it. */
    int revealTick() {
        return revealTick;
    }

    boolean isFirst() {
        return index <= 0;
    }

    boolean isLast() {
        return entries.isEmpty() || index >= entries.size() - 1;
    }

    /** The entry on screen during a session, else null. */
    Entry current() {
        if (!active || entries.isEmpty()) return null;
        return entries.get(Math.max(0, Math.min(index, entries.size() - 1)));
    }

    /** The saved state, as hydrated at launch: isActive only when true, index only when a whole number >= 0. */
    void restore(List<Entry> saved, boolean wasActive, int savedIndex) {
        entries.clear();
        entries.addAll(saved);
        active = wasActive;
        index = Math.max(0, savedIndex);
        clamp();
    }

    /** The index follows the playlist when it shrinks (the clamp effect). */
    private void clamp() {
        if (entries.isEmpty()) index = 0;
        else if (index >= entries.size()) index = entries.size() - 1;
    }

    private void changed(boolean playlist) {
        clamp();
        if (playlist) saver.playlist(entries);
        saver.active(active, index);
    }

    /** An edit while stopped makes a new service: ▶ starts it from the top. */
    private void restartIfStopped() {
        if (!active) index = 0;
    }

    /** Adds at the end; returns the new id, so the screen can flash its row. */
    String add(Entry e) {
        e.id = newId();
        entries.add(e);
        restartIfStopped();
        changed(true);
        return e.id;
    }

    void remove(String id) {
        int at = -1;
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).id.equals(id)) at = i;
        }
        if (at != -1) entries.remove(at);
        // During a session, an entry removed above the current one must not shift it onto the next.
        if (active) {
            if (at != -1 && at < index) index--;
        } else {
            restartIfStopped();
        }
        changed(true);
    }

    void reorder(int from, int to) {
        boolean valid = from >= 0 && from < entries.size() && to >= 0 && to < entries.size();
        if (valid) entries.add(to, entries.remove(from));
        restartIfStopped();
        changed(valid);
    }

    /**
     * ▶ resumes where ■ left the session, like pause; stopped on the last
     * entry, the service was over, so it starts again from the top.
     * next null: the opposite of now.
     */
    void toggle(Boolean next) {
        boolean target = next != null ? next.booleanValue() : !active;
        if (target && entries.isEmpty()) return;
        active = target;
        if (target && index >= entries.size() - 1) index = 0;
        changed(false);
    }

    void next() {
        index = entries.isEmpty() ? 0 : Math.min(index + 1, entries.size() - 1);
        changed(false);
    }

    void prev() {
        index = Math.max(index - 1, 0);
        changed(false);
    }

    void goTo(int i) {
        index = Math.max(0, Math.min(i, entries.size() - 1));
        revealTick++;
        changed(false);
    }

    private static final Random RANDOM = new Random();

    /** generateCultEntryId: the time in base 36, "_", then 8 random base-36 characters. */
    static String newId() {
        StringBuilder s = new StringBuilder(Long.toString(System.currentTimeMillis(), 36)).append('_');
        for (int i = 0; i < 8; i++) s.append(Character.forDigit(RANDOM.nextInt(36), 36));
        return s.toString();
    }

    // ---- Storage (SharedPreferences "ancien", the RN app's AsyncStorage keys) ----

    private static final String ASIDE = "cult_before_tutorial";

    /** beginTutorial: the walkthrough plays on an empty list, the real one waits aside. */
    static void beginTutorial(Context c) {
        SharedPreferences prefs = c.getSharedPreferences(Palette.PREFS, Context.MODE_PRIVATE);
        if (prefs.contains(ASIDE)) return;
        try {
            prefs.edit().putString(ASIDE, new JSONObject().put("list", prefs.getString(PLAYLIST_KEY, ""))
                    .put("active", prefs.getString(ACTIVE_KEY, "")).toString()).remove(PLAYLIST_KEY).remove(ACTIVE_KEY)
                    .commit();
        } catch (JSONException e) {
            // strings only: can't happen
        }
    }

    /** endTutorial: the real list back; also at the next launch if the app was closed midway. */
    static void endTutorial(Context c) {
        SharedPreferences prefs = c.getSharedPreferences(Palette.PREFS, Context.MODE_PRIVATE);
        String raw = prefs.getString(ASIDE, null);
        if (raw == null) return;
        SharedPreferences.Editor e = prefs.edit().remove(ASIDE).remove(PLAYLIST_KEY).remove(ACTIVE_KEY);
        try {
            JSONObject o = new JSONObject(raw);
            if (o.optString("list").length() > 0) e.putString(PLAYLIST_KEY, o.optString("list"));
            if (o.optString("active").length() > 0) e.putString(ACTIVE_KEY, o.optString("active"));
        } catch (JSONException ex) {
            // what was put aside above: always readable
        }
        e.commit();
    }

    static CultMode load(Context c) {
        final SharedPreferences prefs = c.getSharedPreferences(Palette.PREFS, Context.MODE_PRIVATE);
        CultMode m = new CultMode(new Saver() {
            public void playlist(List<Entry> entries) {
                try {
                    JSONArray a = new JSONArray();
                    for (Entry e : entries) a.put(toJson(e));
                    prefs.edit().putString(PLAYLIST_KEY, new JSONObject().put("entries", a).toString()).commit();
                } catch (JSONException e) {
                    // not saved, as the RN app logs and goes on
                }
            }

            public void active(boolean active, int index) {
                try {
                    prefs.edit().putString(ACTIVE_KEY,
                            new JSONObject().put("isActive", active).put("index", index).toString()).commit();
                } catch (JSONException e) {
                    // not saved
                }
            }
        });
        List<Entry> saved = new ArrayList<Entry>();
        boolean wasActive = false;
        int savedIndex = 0;
        try {
            String raw = prefs.getString(PLAYLIST_KEY, null);
            JSONArray a = raw == null ? null : new JSONObject(raw).optJSONArray("entries");
            if (a != null) {
                for (int i = 0; i < a.length(); i++) {
                    JSONObject o = a.optJSONObject(i);
                    if (o != null) saved.add(fromJson(o));
                }
            }
        } catch (JSONException e) {
            // an unreadable playlist reads as empty
        }
        try {
            String raw = prefs.getString(ACTIVE_KEY, null);
            if (raw != null) {
                JSONObject o = new JSONObject(raw);
                wasActive = Boolean.TRUE.equals(o.opt("isActive"));
                Object at = o.opt("index");
                if (at instanceof Number) {
                    double d = ((Number) at).doubleValue();
                    if (d >= 0 && d == Math.floor(d) && d <= Integer.MAX_VALUE) savedIndex = (int) d;
                }
            }
        } catch (JSONException e) {
            // stopped, from the top
        }
        m.restore(saved, wasActive, savedIndex);
        return m;
    }

    private static JSONObject toJson(Entry e) throws JSONException {
        JSONObject o = new JSONObject().put("id", e.id).put("type", e.type).put("label", e.label);
        if (e.bible()) {
            o.put("bookId", e.bookId).put("bookName", e.bookName).put("chapter", e.chapter)
                    .put("verseStart", e.verseStart).put("verseEnd", e.verseEnd);
            if (e.wholeChapter != null) o.put("isWholeChapter", e.wholeChapter.booleanValue());
        } else {
            o.put("hymnId", e.hymnId).put("category", e.category).put("hymnNumber", e.hymnNumber)
                    .put("title", e.title);
        }
        return o;
    }

    private static Entry fromJson(JSONObject o) {
        Entry e = new Entry();
        e.id = o.optString("id", newId());
        e.type = o.optString("type", "bible");
        e.label = o.optString("label", "");
        if (e.bible()) {
            e.bookId = o.optInt("bookId");
            e.bookName = o.optString("bookName", "");
            e.chapter = o.optInt("chapter");
            e.verseStart = o.optInt("verseStart");
            e.verseEnd = o.optInt("verseEnd");
            Object whole = o.opt("isWholeChapter");
            e.wholeChapter = whole instanceof Boolean ? (Boolean) whole : null;
        } else {
            e.hymnId = o.optString("hymnId", "");
            e.category = o.optString("category", "");
            e.hymnNumber = o.optInt("hymnNumber");
            e.title = o.optString("title", "");
        }
        return e;
    }
}
