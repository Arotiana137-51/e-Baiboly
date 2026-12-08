package com.ebaiboly.ancien;

import android.content.Context;
import android.text.Layout;
import android.text.Spannable;
import android.text.Spanned;
import android.text.style.BackgroundColorSpan;
import android.widget.TextView;

/**
 * A text of the reader whose words can be selected and marked: a verse, a
 * stanza or the chorus. Its words run from textStart to textEnd in the
 * view, and from `base` in the chapter's (or hymn's) marks offsets.
 */
class ReaderText extends TextView {
    /** The phone's text selection colour. */
    static final int SELECTION = 0x660A84FF;
    int base = -1, textStart, textEnd;
    /** Only texts of the same group join one selection (the Bible's verses: 0; each stanza card: its own). */
    int group;
    private BackgroundColorSpan shown;

    ReaderText(Context c) {
        super(c);
    }

    boolean selectable() {
        return base >= 0 && textEnd > textStart;
    }

    /** The character under (x, y) in the view, or -1 before the first layout. */
    int offsetAt(float x, float y) {
        Layout l = getLayout();
        if (l == null) return -1;
        int line = l.getLineForVertical(Math.round(y) - getTotalPaddingTop());
        return l.getOffsetForHorizontal(line, x - getTotalPaddingLeft());
    }

    /** That character as a marks offset, kept within the words. */
    int chapterOffset(int viewOffset) {
        return base + Math.max(0, Math.min(textEnd, viewOffset) - textStart);
    }

    /** Shows [start, end) of the chapter's offsets selected, as far as it falls in this text. */
    void showSelection(int start, int end) {
        Spannable sp = (Spannable) getText();
        if (shown != null) sp.removeSpan(shown);
        shown = null;
        int from = Math.max(start, base) - base + textStart, to = Math.min(end, base + textEnd - textStart) - base + textStart;
        if (to > from) {
            shown = new BackgroundColorSpan(SELECTION);
            sp.setSpan(shown, from, to, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        invalidate();
    }

    /** Where a marks offset sits in the view: its {x, line top, line bottom}. */
    float[] place(int chapterOffset) {
        Layout l = getLayout();
        if (l == null) return null;
        int at = Math.max(textStart, Math.min(textEnd, chapterOffset - base + textStart));
        int line = l.getLineForOffset(at);
        return new float[]{getTotalPaddingLeft() + l.getPrimaryHorizontal(at),
                getTotalPaddingTop() + l.getLineTop(line), getTotalPaddingTop() + l.getLineBottom(line)};
    }

    /** Where the character before a marks offset ends, on that character's line: the end of a selection. */
    float[] placeEnd(int chapterOffset) {
        Layout l = getLayout();
        if (l == null || textEnd <= textStart) return null;
        int at = Math.max(textStart + 1, Math.min(textEnd, chapterOffset - base + textStart));
        int line = l.getLineForOffset(at - 1);
        // At a line break the offset belongs to the next line: measure the last character instead.
        float x = l.getLineForOffset(at) == line ? l.getPrimaryHorizontal(at)
                : l.getPrimaryHorizontal(at - 1) + getPaint().measureText(getText(), at - 1, at);
        return new float[]{getTotalPaddingLeft() + x,
                getTotalPaddingTop() + l.getLineTop(line), getTotalPaddingTop() + l.getLineBottom(line)};
    }

    /** Whether a marks offset falls in this text's words; atEnd: as the end of a range. */
    boolean holds(int chapterOffset, boolean atEnd) {
        int len = textEnd - textStart;
        return atEnd ? chapterOffset > base && chapterOffset <= base + len
                : chapterOffset >= base && chapterOffset < base + len;
    }
}
