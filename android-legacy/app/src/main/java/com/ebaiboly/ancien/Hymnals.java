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

    private Hymnals() {}
}
