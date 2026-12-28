package com.ebaiboly.ancien;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.style.ForegroundColorSpan;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * The picture a verse or a stanza is shared as (ShareCard.tsx and the item
 * builders of shareCard.ts): 540 x 960, with the text clear of what Instagram
 * and Facebook stories cover at the top and the bottom. Drawn with Canvas, for
 * the preview and for the 1080 x 1920 file alike.
 */
final class ShareCard {
    static final int WIDTH = 540, HEIGHT = 960, MAX_ITEMS = 5;
    private static final int SAFE_TOP = 134, SAFE_BOTTOM = 192, SIDE = 48, FOOTER = 92,
            BODY = HEIGHT - SAFE_TOP - SAFE_BOTTOM - FOOTER;
    private static final float FONT = 42, MIN_FONT = FONT * 0.3f;
    private static final int MAX_LINES = 24;
    private static final Pattern FOOTNOTE = Pattern.compile("^\\*\\)?" + VerseText.WS + "*[^\\t\\n\\u000B\\f\\r "
            + "\\u00A0\\u1680\\u2000-\\u200A\\u2028\\u2029\\u202F\\u205F\\u3000\\uFEFF]"),
            END_SPACES = Pattern.compile(VerseText.WS + "+$"), BLANK_LINES = Pattern.compile("\n{3,}");

    /** {label, text}: up to five from the touched one. */
    final List<String[]> items = new ArrayList<String[]>();
    /** A Bible reference ends with ":" and gets its verses; a hymn's is whole. */
    private final String reference;
    private final boolean appendRange;
    int count = 1;
    WidgetLook look = WidgetLook.PRESETS[0];
    Bitmap photo;

    private ShareCard(String reference, boolean appendRange) {
        this.reference = reference;
        this.appendRange = appendRange;
    }

    /** As it is now, to draw away from the screen while a colour may still change here. */
    ShareCard copy() {
        ShareCard c = new ShareCard(reference, appendRange);
        c.items.addAll(items);
        c.count = count;
        c.look = look;
        c.photo = photo;
        return c;
    }

    // ---- What is shared ----

    /** cleanShareText: a footnote leads nowhere on a picture; a hymn's note goes with everything after it. */
    static String clean(String text) {
        StringBuilder b = new StringBuilder();
        String[] lines = text.split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            if (FOOTNOTE.matcher(VerseText.trim(lines[i])).find()) break;
            if (i > 0) b.append('\n');
            b.append(END_SPACES.matcher(lines[i].replace("*", "")).replaceAll(""));
        }
        return VerseText.trim(BLANK_LINES.matcher(b).replaceAll("\n\n"));
    }

    /** buildBibleShareItems: the touched verse and the ones after it. */
    static ShareCard bible(Context c, int book, String bookName, int chapter, int verse, boolean jesoa)
            throws IOException {
        ShareCard card = new ShareCard((bookName + " " + chapter + ":").trim(), true);
        Cursor cur = Db.bible(c).rawQuery("SELECT verse_number, text, title FROM Verses WHERE book_id = ? AND chapter = ?"
                + " AND verse_number >= ? ORDER BY verse_number LIMIT " + MAX_ITEMS, new String[]{String.valueOf(book),
                String.valueOf(chapter), String.valueOf(verse)});
        try {
            while (cur.moveToNext()) {
                card.items.add(new String[]{cur.getString(0), clean(VerseText.verse(book,
                        Ui.jesusName(cur.getString(1), jesoa), cur.getString(2)).text)});
            }
        } finally {
            cur.close();
        }
        return card;
    }

    /** buildHymnShareItems: the touched stanza, the chorus, then the next stanzas, as it is sung. */
    static ShareCard hymn(Context c, String hymnId, int stanza) throws IOException {
        SQLiteDatabase db = Db.hymns(c);
        ShareCard card = new ShareCard(hymnReference(db, hymnId), false);
        String[] chorus = null;
        Cursor cur = db.rawQuery("SELECT verse_number, text FROM HymnVerses WHERE hymn_id = ? ORDER BY verse_number",
                new String[]{hymnId});
        try {
            while (cur.moveToNext()) {
                int n = cur.getInt(0);
                String text = clean(VerseText.trim(HymnNotes.split(cur.getString(1)).text));
                if (n == 0) chorus = new String[]{Hymnals.CHORUS, text};
                else if (n >= stanza) card.items.add(new String[]{String.valueOf(n), text});
            }
        } finally {
            cur.close();
        }
        if (chorus != null && !card.items.isEmpty()) card.items.add(1, chorus);
        while (card.items.size() > MAX_ITEMS) card.items.remove(card.items.size() - 1);
        return card;
    }

    /** hymnShareReference: "Fihirana 12 (FFPM) · its title". */
    private static String hymnReference(SQLiteDatabase db, String hymnId) {
        Cursor cur = db.rawQuery("SELECT number, category, title FROM Hymns WHERE id = ?", new String[]{hymnId});
        try {
            if (!cur.moveToFirst()) return "";
            String category = cur.getString(1), title = cur.getString(2) == null ? "" : VerseText.trim(cur.getString(2));
            return "Fihirana " + cur.getString(0)
                    + (category == null || category.length() == 0 ? "" : " (" + category.toUpperCase(Locale.ENGLISH) + ")")
                    + (title.length() == 0 ? "" : " · " + title);
        } finally {
            cur.close();
        }
    }

    /** buildShareReference. */
    String reference() {
        if (!appendRange || items.isEmpty()) return reference;
        String first = items.get(0)[0], last = items.get(count - 1)[0];
        return first.equals(last) ? reference + first : reference + first + "-" + last;
    }

    // ---- The picture ----

    private StaticLayout body;
    private int bodyCount;
    private WidgetLook bodyLook;

    /** The text at 42, or smaller until it holds in the room and 24 lines (adjustsFontSizeToFit, down to 30 %). */
    private StaticLayout body(int room) {
        if (body != null && bodyCount == count && bodyLook == look) return body;
        SpannableStringBuilder s = new SpannableStringBuilder();
        for (int i = 0; i < count; i++) {
            if (i > 0) s.append("\n\n");
            if (count > 1) {
                int from = s.length();
                s.append(items.get(i)[0]).append(" ");
                s.setSpan(new ForegroundColorSpan(look.accent), from, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            s.append(items.get(i)[1]);
        }
        float size = body != null && bodyCount == count ? body.getPaint().getTextSize() : FONT;
        for (; ; size = Math.max(MIN_FONT, size - 1)) {
            TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
            paint.setTextSize(size);
            paint.setColor(look.text);
            shadow(paint);
            body = new StaticLayout(s, paint, WIDTH - 2 * SIDE, Layout.Alignment.ALIGN_CENTER, 1, 0, true);
            if (size <= MIN_FONT || body.getHeight() <= room && body.getLineCount() <= MAX_LINES) break;
        }
        bodyCount = count;
        bodyLook = look;
        return body;
    }

    private void shadow(Paint paint) {
        if (look.photo) paint.setShadowLayer(4, 0, 1, 0x99000000);
        else if (look.softShadow) paint.setShadowLayer(3, 0, 1, 0x4D000000);
    }

    /** On a canvas scaled so that the card is WIDTH x HEIGHT. */
    void draw(Canvas c) {
        RectF all = new RectF(0, 0, WIDTH, HEIGHT);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        paint.setColor(look.background);
        c.drawRect(all, paint);
        if (look.photo && photo != null) {
            float scale = Math.max((float) WIDTH / photo.getWidth(), (float) HEIGHT / photo.getHeight());
            Matrix m = new Matrix();
            m.setScale(scale, scale);
            m.postTranslate((WIDTH - photo.getWidth() * scale) / 2, (HEIGHT - photo.getHeight() * scale) / 2);
            BitmapShader shader = new BitmapShader(photo, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            shader.setLocalMatrix(m);
            paint.setShader(shader);
            c.drawRect(all, paint);
            paint.setShader(null);
            paint.setColor(0x73000000);
            c.drawRect(all, paint);
        }
        // A soft shade down to 25 % black, over any background.
        paint.setColor(0xFF000000);
        paint.setShader(new LinearGradient(0, 0, 0, HEIGHT, 0, 0x40000000, Shader.TileMode.CLAMP));
        c.drawRect(all, paint);
        paint.setShader(null);

        // The footer, laid out from its bottom: the name, the reference, the rule.
        float y = HEIGHT - SAFE_BOTTOM;
        TextPaint small = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        small.setTextSize(15);
        small.setColor((77 << 24) | (look.text & 0xFFFFFF));
        small.setTextAlign(Paint.Align.CENTER);
        y -= small.getFontSpacing();
        c.drawText("e-Baiboly", WIDTH / 2f, y - small.ascent(), small);
        TextPaint ref = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        ref.setTextSize(24);
        ref.setTypeface(Typeface.DEFAULT_BOLD);
        ref.setColor(look.accent);
        shadow(ref);
        StaticLayout r = new StaticLayout(reference(), ref, WIDTH - 2 * SIDE, Layout.Alignment.ALIGN_CENTER, 1, 0, true);
        y -= 12 + r.getHeight();
        c.save();
        c.translate(SIDE, y);
        r.draw(c);
        c.restore();
        paint.setColor(look.accent);
        c.drawRoundRect(new RectF(WIDTH / 2f - 24, y - 17, WIDTH / 2f + 24, y - 14), 2, 2, paint);

        // A long hymn title takes two lines: the text leaves them their room instead of running into the rule.
        int room = Math.min(BODY, Math.round(y) - 17 - 8 - SAFE_TOP);
        StaticLayout text = body(room);
        c.save();
        c.clipRect(0, SAFE_TOP, WIDTH, SAFE_TOP + room);
        c.translate(SIDE, SAFE_TOP + Math.max(0, (room - text.getHeight()) / 2f));
        text.draw(c);
        c.restore();
    }

    /** The 1080 x 1920 picture, or a lighter one on a phone short of memory; null if even that fails. */
    Bitmap picture() {
        Object[][] tries = {{Integer.valueOf(2), Bitmap.Config.ARGB_8888}, {Integer.valueOf(2), Bitmap.Config.RGB_565},
                {Integer.valueOf(1), Bitmap.Config.ARGB_8888}};
        for (Object[] t : tries) {
            int scale = ((Integer) t[0]).intValue();
            try {
                Bitmap b = Bitmap.createBitmap(WIDTH * scale, HEIGHT * scale, (Bitmap.Config) t[1]);
                Canvas c = new Canvas(b);
                c.scale(scale, scale);
                draw(c);
                return b;
            } catch (OutOfMemoryError e) {
                // the next one is smaller
            }
        }
        return null;
    }
}
