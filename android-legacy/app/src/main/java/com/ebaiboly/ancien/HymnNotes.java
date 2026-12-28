package com.ebaiboly.ancien;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * src/utils/hymnNotes.ts (splitHymnNotes): the [*...] meaning notes written at the end of a stanza,
 * taken out of its text. Only the note and the spaces before it go, so the text left is the stanza
 * as it was and a note never moves a saved mark. The reader shows the notes under the stanza.
 */
final class HymnNotes {
    private static final Pattern NOTE = Pattern.compile("[ \\t]*\\[\\*([^\\]]+)\\]");

    final String text;
    final List<String> notes;

    private HymnNotes(String text, List<String> notes) {
        this.text = text;
        this.notes = notes;
    }

    static HymnNotes split(String text) {
        List<String> notes = new ArrayList<String>();
        if (text == null || text.indexOf("[*") < 0) return new HymnNotes(text, notes);
        StringBuffer out = new StringBuffer();
        Matcher m = NOTE.matcher(text);
        while (m.find()) {
            String note = VerseText.trim(m.group(1));
            if (note.length() > 0) notes.add(note);
            m.appendReplacement(out, "");
        }
        m.appendTail(out);
        return new HymnNotes(out.toString(), notes);
    }
}
