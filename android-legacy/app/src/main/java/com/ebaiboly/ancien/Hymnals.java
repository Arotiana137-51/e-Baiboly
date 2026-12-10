package com.ebaiboly.ancien;

/** Hymn books, in the order and with the names of HymnSelectionModal.tsx. */
final class Hymnals {
    static final String[] KEYS = {"ffpm", "fifo", "ff", "antema"};
    static final String[] LABELS = {"Fihirana", "F. Fifohazana", "F. Fanampiny", "Antema"};
    /** HYMN_CHORUS_LABEL in src/utils/chapterMarks.ts. */
    static final String CHORUS = "Refrain";

    static String label(String key) {
        for (int i = 0; i < KEYS.length; i++) if (KEYS[i].equals(key)) return LABELS[i];
        return key;
    }

    /** Top bar title, MainScreen.tsx: FFPM 12, F. Fifohazana 5, F.Fanampiny 12, ANTEMA 3. */
    static String topTitle(String key, int number) {
        String name;
        if ("fifo".equals(key)) name = "F. Fifohazana";
        else if ("ff".equals(key)) name = "F.Fanampiny";
        else if (key == null || key.length() == 0) name = "Fihirana";
        else name = key.toUpperCase();
        return name + " " + number;
    }

    /** headerAuthors in HymnReaderView.tsx: the column's JSON list as "A, B"; "" for none. */
    static String authors(String json) {
        StringBuilder b = new StringBuilder();
        try {
            org.json.JSONArray a = new org.json.JSONArray(json == null ? "[]" : json);
            for (int i = 0; i < a.length(); i++) {
                String name = a.getString(i).trim();
                if (name.length() > 0) b.append(b.length() > 0 ? ", " : "").append(name);
            }
        } catch (org.json.JSONException e) {
            return "";
        }
        return b.toString();
    }

    private Hymnals() {}
}
