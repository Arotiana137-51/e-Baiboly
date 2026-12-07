package com.ebaiboly.ancien;

/**
 * Short book names for the top bar, BIBLENOW_SHORT_NAMES_BY_ID in
 * src/utils/bibleBookNames.ts (copied; keep in step), and the reader's
 * chapter heading, bibleTitleLong in MainScreen.tsx.
 */
final class BookNames {
    private static final String[] SHORT = {
            "Genesisy",
            "Eksodosy",
            "Levitikosy",
            "Nomery",
            "Deotoronomia",
            "Josoa",
            "Mpitsara",
            "Rota",
            "1 Samoela",
            "2 Samoela",
            "1 Mpanjaka",
            "2 Mpanjaka",
            "1 Tantara",
            "2 Tantara",
            "Ezra",
            "Nehemia",
            "Estera",
            "Joba",
            "Salamo",
            "Ohabolana",
            "Mpitoriteny",
            "Tonon-Kiran'i Solomona",
            "Isaia",
            "Jeremia",
            "Fitomaniana",
            "Ezekiela",
            "Daniela",
            "Hosea",
            "Joela",
            "Amosa",
            "Obadia",
            "Jona",
            "Mika",
            "Nahoma",
            "Habakoka",
            "Zefania",
            "Hagay",
            "Zakaria",
            "Malakia",
            "Matio",
            "Marka",
            "Lioka",
            "Jaona",
            "Asan'ny Apostoly",
            "Romana",
            "1 Korintiana",
            "2 Korintiana",
            "Galatiana",
            "Efesiana",
            "Filipiana",
            "Kolosiana",
            "1 Tesaloniana",
            "2 Tesaloniana",
            "1 Timoty",
            "2 Timoty",
            "Titosy",
            "Filemona",
            "Hebreo",
            "Jakoba",
            "1 Petera",
            "2 Petera",
            "1 Jaona",
            "2 Jaona",
            "3 Jaona",
            "Joda",
            "Apokalypsy"
    };

    static String shortName(int bookId, String fallback) {
        return bookId >= 1 && bookId <= SHORT.length ? SHORT[bookId - 1] : fallback;
    }

    private static String chapterText(int chapter) {
        return chapter == 1 ? "voalohany" : "faha-" + chapter;
    }

    /** "Salamo faha-23" for Joba, Salamo, Ohabolana, Mpitoriteny, Tonon-kira, Fitomaniana; else "Genesisy\nToko voalohany". */
    static String chapterHeading(int bookId, String name, int chapter) {
        boolean poetry = bookId == 18 || bookId == 19 || bookId == 20 || bookId == 21
                || bookId == 22 || bookId == 25;
        return poetry ? shortName(bookId, name) + " " + chapterText(chapter)
                : name + "\nToko " + chapterText(chapter);
    }

    private BookNames() {}
}
