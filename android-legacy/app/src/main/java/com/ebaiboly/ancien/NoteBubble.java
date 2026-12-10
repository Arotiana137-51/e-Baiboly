package com.ebaiboly.ancien;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AlphaAnimation;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * NoteBubble.tsx: the note over its verse or stanza. A new note opens in
 * edit mode; a saved one shows its text (a tap edits it). On a verse, the
 * stepper stretches it over the following verses. What is typed is saved
 * by "Tahirizo" or when the bubble closes; × while typing drops it; an
 * empty note is deleted.
 */
final class NoteBubble {
    interface Host {
        /** The bubble wants to close; the host calls close(save). */
        void closeBubble(boolean save);

        /** A saved note was deleted: offer it back. */
        void deleted(Notes.Note note);
    }

    final FrameLayout view;
    final Notes.Note draft;
    private Notes.Note stored;
    private final Activity a;
    private final Palette p;
    private final Host host;
    private final String hymnLabel; // "FFPM 12 · ", for a hymn
    private final int maxVerse;
    private final boolean jesoa;
    private boolean editing;
    private final TextView reference, date, endLabel, minus, plus, button;
    private final View share;
    private final LinearLayout body;
    private EditText input;

    /**
     * stored: the saved note, or null for a new one (draft carries its anchor).
     * hymnLabel: null for a verse. maxVerse: the chapter's last verse.
     */
    NoteBubble(Activity a, Palette p, Host host, Notes.Note stored, Notes.Note draft, String bookName,
               String hymnLabel, String hymnPart, int maxVerse, boolean jesoa) {
        this.a = a;
        this.p = p;
        this.host = host;
        this.stored = stored;
        this.draft = stored != null ? stored.copy() : draft;
        if (this.draft.text == null) this.draft.text = "";
        this.hymnLabel = hymnLabel;
        this.maxVerse = maxVerse;
        this.jesoa = jesoa;
        editing = stored == null;

        view = new FrameLayout(a);
        LinearLayout column = new LinearLayout(a);
        column.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(a, 12);
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundDrawable(Ui.rounded(a, p.backgroundSecondary, 12, p.accent));
        ((android.graphics.drawable.GradientDrawable) box.getBackground()).setStroke(Ui.dp(a, 1.5f), p.accent);
        box.setPadding(pad, pad, pad, pad);
        column.addView(box);
        column.addView(new Arrow(a), new LinearLayout.LayoutParams(Ui.dp(a, 48), Ui.dp(a, 9)));
        view.addView(column);
        view.setPadding(0, 0, 0, Ui.dp(a, 6));

        // Header: reference 15 bold, "Novaina" date 12; × 44 dp.
        LinearLayout head = new LinearLayout(a);
        head.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout names = new LinearLayout(a);
        names.setOrientation(LinearLayout.VERTICAL);
        reference = Ui.text(a, "", 15, p.textPrimary, true);
        names.addView(reference);
        date = Ui.text(a, "", 12, p.textSecondary, false);
        names.addView(date);
        head.addView(names, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView close = Ui.centered(a, "×", 28, p.textSecondary, false);
        close.setContentDescription("Hidio");
        Ui.dimWhenPressed(close);
        close.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                // × while typing drops what was typed; otherwise the bubble closes as it is.
                NoteBubble.this.host.closeBubble(!editing);
            }
        });
        head.addView(close, new LinearLayout.LayoutParams(Ui.dp(a, 44), Ui.dp(a, 44)));
        box.addView(head);
        this.bookName = bookName;
        this.hymnPart = hymnPart;

        body = new LinearLayout(a);
        body.setOrientation(LinearLayout.VERTICAL);
        box.addView(body);

        // Stepper (verses only): "Andininy 3 hatramin'ny  −  5  +".
        endLabel = Ui.centered(a, "", 15, p.textPrimary, true);
        minus = stepButton("−", -1);
        plus = stepButton("+", 1);
        if (this.draft.bible) {
            LinearLayout stepper = new LinearLayout(a);
            stepper.setGravity(Gravity.CENTER_VERTICAL);
            stepper.addView(Ui.text(a, "Andininy " + this.draft.verseStart + " hatramin'ny", 14, p.textSecondary, false),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            stepper.addView(minus, new LinearLayout.LayoutParams(Ui.dp(a, 36), Ui.dp(a, 36)));
            stepper.addView(endLabel, new LinearLayout.LayoutParams(Ui.dp(a, 40), ViewGroup.LayoutParams.WRAP_CONTENT));
            stepper.addView(plus, new LinearLayout.LayoutParams(Ui.dp(a, 36), Ui.dp(a, 36)));
            LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            sp.topMargin = Ui.dp(a, 10);
            box.addView(stepper, sp);
        }

        // Footer: share, trash, then "Tahirizo" (filled) or "Ovay" (outlined).
        LinearLayout foot = new LinearLayout(a);
        foot.setGravity(Gravity.CENTER_VERTICAL);
        share = iconButton(MenuIcons.SHARE, p.accent);
        share.setContentDescription("Zarao");
        share.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                share();
            }
        });
        foot.addView(share);
        View trash = iconButton(MenuIcons.TRASH, p.textSecondary);
        trash.setContentDescription("Fafao");
        trash.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Notes.Note gone = NoteBubble.this.stored;
                if (gone != null) Notes.remove(NoteBubble.this.a, gone.id);
                NoteBubble.this.stored = null;
                NoteBubble.this.host.closeBubble(false);
                if (gone != null) NoteBubble.this.host.deleted(gone);
            }
        });
        foot.addView(trash);
        foot.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1));
        button = Ui.centered(a, "", 16, 0xFFFFFFFF, true);
        button.setMinWidth(Ui.dp(a, 110));
        button.setMinHeight(Ui.dp(a, 44));
        button.setPadding(Ui.dp(a, 22), 0, Ui.dp(a, 22), 0);
        Ui.dimWhenPressed(button);
        button.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (editing) save();
                else edit();
            }
        });
        foot.addView(button);
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        fp.topMargin = Ui.dp(a, 12);
        box.addView(foot, fp);
        paint();
    }

    private final String bookName, hymnPart;

    /** True when the bubble belongs to this chapter (book, chapter) or this hymn (book ignored). */
    boolean at(boolean bible, int book, int chapter, String hymnId) {
        if (draft.bible != bible) return false;
        return bible ? draft.bookId == book && draft.chapter == chapter : draft.hymnId.equals(hymnId);
    }

    String referenceText() {
        if (!draft.bible) return hymnLabel + hymnPart;
        return bookName + " " + draft.chapter + ":" + draft.verseStart
                + (draft.verseEnd > draft.verseStart ? "-" + draft.verseEnd : "");
    }

    private String text() {
        return editing && input != null ? input.getText().toString() : draft.text;
    }

    /** Redraws the bubble for edit or read mode. */
    private void paint() {
        reference.setText(referenceText());
        date.setText(stored != null ? "Novaina " + Notes.date(stored.updatedAt) : "");
        date.setVisibility(stored != null ? View.VISIBLE : View.GONE);
        body.removeAllViews();
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        if (editing) {
            if (input == null) {
                input = new EditText(a);
                input.setText(draft.text);
                input.setHint("Soraty eto ny naotinao…");
                input.setHintTextColor(p.textSecondary);
                input.setTextColor(p.readerText);
                input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
                Ui.lineHeight(input, 24);
                input.setGravity(Gravity.TOP | Gravity.LEFT);
                input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                        | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
                input.setBackgroundDrawable(Ui.rounded(a, p.readerBackground, 10, p.divider));
                input.setPadding(Ui.dp(a, 12), Ui.dp(a, 10), Ui.dp(a, 12), Ui.dp(a, 10));
                float h = Ui.screenDp(a, false);
                input.setMinHeight(Ui.dp(a, Math.max(92, Math.min(h * 0.16f, h - 300))));
                input.addTextChangedListener(new android.text.TextWatcher() {
                    public void beforeTextChanged(CharSequence s, int st, int c, int af) {}

                    public void onTextChanged(CharSequence s, int st, int b, int c) {}

                    public void afterTextChanged(android.text.Editable s) {
                        paintShare();
                    }
                });
            }
            lp.topMargin = Ui.dp(a, 10);
            body.addView(input, lp);
            // In its tutorial the card is read first; a tap on the field then brings the keyboard.
            if (Tour.active() == null) {
                input.requestFocus();
                InputMethodManager im = (InputMethodManager) a.getSystemService(Context.INPUT_METHOD_SERVICE);
                im.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT);
            }
            button.setText("Tahirizo");
            button.setTextColor(0xFFFFFFFF);
            button.setBackgroundDrawable(Ui.rounded(a, p.navBackground, 22, 0));
        } else {
            TextView t = Ui.text(a, draft.text, 17, p.readerText, false);
            Ui.lineHeight(t, 24);
            t.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    edit();
                }
            });
            lp.topMargin = Ui.dp(a, 8);
            body.addView(t, lp);
            button.setText("Ovay");
            button.setTextColor(p.navBackground);
            android.graphics.drawable.GradientDrawable g = Ui.rounded(a, 0, 22, 0);
            g.setStroke(Ui.dp(a, 1.5f), p.navBackground);
            button.setBackgroundDrawable(g);
        }
        button.setPadding(Ui.dp(a, 22), 0, Ui.dp(a, 22), 0);
        endLabel.setText(String.valueOf(draft.verseEnd));
        fade(minus, draft.verseEnd > draft.verseStart);
        fade(plus, draft.verseEnd < maxVerse);
        paintShare();
    }

    private void paintShare() {
        fade(share, text().trim().length() > 0);
    }

    /** Opacity 0.4 when disabled (View.setAlpha is API 11). */
    private static void fade(View v, boolean on) {
        v.setEnabled(on);
        AlphaAnimation an = new AlphaAnimation(on ? 1 : 0.4f, on ? 1 : 0.4f);
        an.setDuration(0);
        an.setFillAfter(true);
        v.startAnimation(an);
    }

    private TextView stepButton(String label, final int step) {
        TextView b = Ui.centered(a, label, 20, p.accent, true);
        b.setBackgroundDrawable(Ui.rounded(a, 0, 18, p.accent));
        b.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                draft.verseEnd = Math.max(draft.verseStart, Math.min(maxVerse, draft.verseEnd + step));
                reference.setText(referenceText());
                endLabel.setText(String.valueOf(draft.verseEnd));
                fade(minus, draft.verseEnd > draft.verseStart);
                fade(plus, draft.verseEnd < maxVerse);
            }
        });
        return b;
    }

    private View iconButton(String kind, int color) {
        return MenuIcons.button(a, kind, color, 36);
    }

    private void edit() {
        editing = true;
        paint();
    }

    /** "Tahirizo": save, then show the note; an empty note is deleted. */
    private void save() {
        Notes.Note gone = commit();
        hideKeyboard();
        if (gone != null || stored == null) {
            host.closeBubble(false);
            if (gone != null) host.deleted(gone);
            return;
        }
        editing = false;
        paint();
    }

    /**
     * Saves what the bubble holds: a changed note is updated, a new one is
     * created, an emptied one is deleted (returned, for the undo bar).
     */
    Notes.Note commit() {
        String text = text().trim();
        if (text.length() == 0) {
            Notes.Note gone = stored;
            if (gone != null) Notes.remove(a, gone.id);
            stored = null;
            return gone;
        }
        boolean changed = stored == null || !text.equals(stored.text) || draft.verseEnd != stored.verseEnd;
        if (!changed) return null;
        String now = Notes.now();
        draft.text = text;
        draft.updatedAt = now;
        if (stored == null) {
            draft.id = Notes.newId();
            draft.createdAt = now;
        }
        Notes.save(a, draft);
        stored = draft.copy();
        return null;
    }

    void hideKeyboard() {
        if (input == null) return;
        InputMethodManager im = (InputMethodManager) a.getSystemService(Context.INPUT_METHOD_SERVICE);
        im.hideSoftInputFromWindow(input.getWindowToken(), 0);
    }

    /** shareText: the reference, the verses or stanza, then the note. */
    private void share() {
        String text = text().trim();
        if (text.length() == 0) return;
        String quote = Notes.details(a, draft, jesoa).quote;
        String body = referenceText() + (quote != null && quote.length() > 0 ? "\n" + quote : "") + "\n\n" + text;
        Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, body);
        try {
            a.startActivity(Intent.createChooser(send, null));
        } catch (android.content.ActivityNotFoundException e) {
            // nothing on the phone can share text
        }
    }

    /** The point under the box: a 12 dp square turned 45°, at left 18, its upper half hidden by the box. */
    private final class Arrow extends View {
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), stroke = new Paint(Paint.ANTI_ALIAS_FLAG);

        Arrow(Context c) {
            super(c);
            fill.setColor(p.backgroundSecondary);
            stroke.setColor(p.accent);
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeWidth(Ui.dp(c, 1.5f));
        }

        @Override
        protected void onDraw(Canvas c) {
            float u = getResources().getDisplayMetrics().density, half = 8.5f * u, cx = 24 * u;
            // Overlap the box's border by 1.5 dp so the point joins it.
            float top = -1.5f * u;
            Path f = new Path();
            f.moveTo(cx - half, top);
            f.lineTo(cx + half, top);
            f.lineTo(cx, top + half);
            f.close();
            c.drawPath(f, fill);
            Path s = new Path();
            s.moveTo(cx - half + u, top + u);
            s.lineTo(cx, top + half);
            s.lineTo(cx + half - u, top + u);
            c.drawPath(s, stroke);
        }
    }
}
