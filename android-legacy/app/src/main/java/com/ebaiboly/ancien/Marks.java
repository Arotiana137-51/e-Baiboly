package com.ebaiboly.ancien;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Highlights, bold, italic and underline over a chapter or a hymn
 * (chapterMarks.ts, useChapterMarks.ts): offsets into the verses' display
 * texts joined by "\n" (VerseText), kept as the RN app keeps them, a JSON
 * list under "chapterMarks:<book>:<chapter>" or "hymnMarks:<hymn id>".
 */
final class Marks {
    static final String HIGHLIGHT = "highlight", BOLD = "bold", ITALIC = "italic", UNDERLINE = "underline";
    /** HighlightBubble.tsx: the pen colours. */
    static final String[] COLORS = {"#FFEB3B", "#4CAF50", "#2196F3", "#E91E63", "#FF9800", "#9C27B0"};

    static final class Mark {
        String id, style, color, createdAt, note;
        int start, end;

        Mark(String id, int start, int end, String style, String color, String createdAt) {
            this.id = id;
            this.start = start;
            this.end = end;
            this.style = style;
            this.color = color;
            this.createdAt = createdAt;
        }

        Mark with(String id, int start, int end) {
            Mark m = new Mark(id, start, end, style, color, createdAt);
            m.note = note;
            return m;
        }
    }

    static String chapterKey(int book, int chapter) {
        return "chapterMarks:" + book + ":" + chapter;
    }

    static String hymnKey(String hymnId) {
        return "hymnMarks:" + hymnId;
    }

    // ---- Storage (useChapterMarks: old "note" marks are hidden, and kept) ----

    /** marksStorage.ts: the verses the marks touch, as they read when the marks were last right. */
    private static final String TEXT_PREFIX = "marksText:";

    /** The marks on the verses shown, moved with their words when the text changed since (Realign). */
    static List<Mark> load(android.content.Context c, String key, List<Realign.Verse> shown) {
        List<Mark> marks = load(c, key);
        if (marks.isEmpty()) return marks;
        List<Realign.Verse> before = new ArrayList<Realign.Verse>();
        org.json.JSONArray a = Store.list(c, TEXT_PREFIX + key);
        for (int i = 0; i < a.length(); i++) {
            org.json.JSONArray v = a.optJSONArray(i);
            if (v != null) before.add(new Realign.Verse(v.optInt(0), v.optInt(1), v.optString(2)));
        }
        List<Mark> moved = before.isEmpty() ? marks : Realign.move(marks, before, shown);
        if (moved == null) return marks;
        save(c, key, moved, shown);
        return moved;
    }

    private static List<Mark> load(android.content.Context c, String key) {
        List<Mark> out = new ArrayList<Mark>();
        org.json.JSONArray a = Store.list(c, key);
        for (int i = 0; i < a.length(); i++) {
            org.json.JSONObject o = a.optJSONObject(i);
            if (o == null || !(o.opt("id") instanceof String) || !(o.opt("start") instanceof Number)
                    || !(o.opt("end") instanceof Number) || !(o.opt("style") instanceof String)) continue;
            Mark m = new Mark(o.optString("id"), o.optInt("start"), o.optInt("end"), o.optString("style"),
                    o.has("color") && !o.isNull("color") ? o.optString("color") : null, o.optString("createdAt", ""));
            if (o.has("note") && !o.isNull("note")) m.note = o.optString("note");
            if (m.end > m.start && !"note".equals(m.style)) out.add(m);
        }
        return out;
    }

    static void save(android.content.Context c, String key, List<Mark> marks, List<Realign.Verse> shown) {
        org.json.JSONArray kept = new org.json.JSONArray();
        org.json.JSONArray old = Store.list(c, key);
        try {
            for (Mark m : marks) {
                org.json.JSONObject o = new org.json.JSONObject();
                o.put("id", m.id);
                o.put("start", m.start);
                o.put("end", m.end);
                o.put("style", m.style);
                if (m.color != null) o.put("color", m.color);
                o.put("createdAt", m.createdAt);
                if (m.note != null) o.put("note", m.note);
                kept.put(o);
            }
            for (int i = 0; i < old.length(); i++) {
                org.json.JSONObject o = old.optJSONObject(i);
                if (o != null && "note".equals(o.optString("style"))) kept.put(o);
            }
        } catch (org.json.JSONException e) {
            return;
        }
        android.content.SharedPreferences.Editor e = c.getSharedPreferences(Palette.PREFS,
                android.content.Context.MODE_PRIVATE).edit();
        if (kept.length() == 0) {
            e.remove(key).remove(TEXT_PREFIX + key);
        } else {
            org.json.JSONArray text = new org.json.JSONArray();
            for (Realign.Verse v : Realign.marked(marks, shown)) {
                text.put(new org.json.JSONArray().put(v.number).put(v.start).put(v.text));
            }
            e.putString(key, kept.toString()).putString(TEXT_PREFIX + key, text.toString());
        }
        e.commit();
    }

    // ---- Editing a range, as the highlight bubble does ----

    /** `${Date.now()}-${Math.random().toString(36).slice(2, 8)}` */
    static String newId() {
        StringBuilder r = new StringBuilder();
        java.util.Random random = new java.util.Random();
        for (int i = 0; i < 6; i++) r.append(Character.forDigit(random.nextInt(36), 36));
        return System.currentTimeMillis() + "-" + r;
    }

    /** Whether the marks together cover every character of [start, end). */
    static boolean covers(List<Mark> marks, int start, int end) {
        List<Mark> sorted = new ArrayList<Mark>(marks);
        Collections.sort(sorted, new Comparator<Mark>() {
            public int compare(Mark a, Mark b) {
                return a.start - b.start;
            }
        });
        int cursor = start;
        for (Mark m : sorted) {
            if (m.start > cursor) break;
            cursor = Math.max(cursor, m.end);
        }
        return cursor >= end;
    }

    interface Pick {
        boolean cut(Mark m);
    }

    /** Takes [start, end) out of the marks `pick` picks; one running past it on both sides is split. */
    static List<Mark> cut(List<Mark> marks, int start, int end, Pick pick) {
        List<Mark> out = new ArrayList<Mark>();
        for (Mark m : marks) {
            if (!pick.cut(m) || m.end <= start || m.start >= end) {
                out.add(m);
                continue;
            }
            boolean before = m.start < start;
            if (before) out.add(m.with(m.id, m.start, start));
            if (m.end > end) out.add(m.with(before ? newId() : m.id, end, m.end));
        }
        return out;
    }

    private static List<Mark> ofStyle(List<Mark> marks, String style, String color) {
        List<Mark> out = new ArrayList<Mark>();
        for (Mark m : marks) {
            if (m.style.equals(style) && (color == null || color.equals(m.color))) out.add(m);
        }
        return out;
    }

    /** rangeStyles: the one colour over all of the range, if any, and whether it is all bold / italic / underlined. */
    static final class Current {
        String color;
        boolean bold, italic, underline;
    }

    static Current current(List<Mark> marks, int start, int end) {
        Current c = new Current();
        c.bold = covers(ofStyle(marks, BOLD, null), start, end);
        c.italic = covers(ofStyle(marks, ITALIC, null), start, end);
        c.underline = covers(ofStyle(marks, UNDERLINE, null), start, end);
        for (Mark m : marks) {
            if (!HIGHLIGHT.equals(m.style)) continue;
            List<Mark> same = new ArrayList<Mark>();
            for (Mark o : marks) {
                if (HIGHLIGHT.equals(o.style) && (o.color == null ? m.color == null : o.color.equals(m.color))) same.add(o);
            }
            if (covers(same, start, end)) {
                c.color = m.color;
                break;
            }
        }
        return c;
    }

    /** applyMarkToRange: a colour replaces the one underneath; what already covers the whole range comes off. */
    static List<Mark> apply(List<Mark> marks, int start, int end, final String style, final String color) {
        List<Mark> same = new ArrayList<Mark>();
        for (Mark m : marks) {
            if (m.style.equals(style) && (!HIGHLIGHT.equals(style)
                    || (m.color == null ? color == null : m.color.equals(color)))) same.add(m);
        }
        boolean already = covers(same, start, end);
        List<Mark> rest = cut(marks, start, end, new Pick() {
            public boolean cut(Mark m) {
                return m.style.equals(style);
            }
        });
        if (already) return rest;
        rest.add(new Mark(newId(), start, end, style, HIGHLIGHT.equals(style) ? color : null, Notes.now()));
        return rest;
    }

    /** eraseMarksInRange: every colour, bold, italic and underline off the range. */
    static List<Mark> erase(List<Mark> marks, int start, int end) {
        return cut(marks, start, end, new Pick() {
            public boolean cut(Mark m) {
                return !"note".equals(m.style);
            }
        });
    }

    // ---- Drawing (colorUtils.ts) ----

    /** dimHighlightForLightMode / dimHighlightForDarkMode. */
    static int dim(String hex, boolean dark) {
        Integer parsed = Palette.parseHex(hex);
        if (parsed == null) return 0;
        double r = (parsed >> 16) & 255, g = (parsed >> 8) & 255, b = parsed & 255;
        if (!dark) {
            r = Math.round(r + (255 - r) * 0.23);
            g = Math.round(g + (255 - g) * 0.23);
            b = Math.round(b + (255 - b) * 0.23);
        } else {
            double gray = 0.2126 * r + 0.7152 * g + 0.0722 * b;
            r = Math.round(r + (gray - r) * 0.25);
            g = Math.round(g + (gray - g) * 0.25);
            b = Math.round(b + (gray - b) * 0.25);
            r = Math.round(r * 0.55);
            g = Math.round(g * 0.55);
            b = Math.round(b * 0.55);
        }
        return 0xFF000000 | ((int) clamp(r) << 16) | ((int) clamp(g) << 8) | (int) clamp(b);
    }

    private static double clamp(double n) {
        return Math.max(0, Math.min(255, n));
    }

    private Marks() {}
}
