package com.ebaiboly.ancien;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.UnderlineSpan;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.TextView;

import java.util.List;

/**
 * Selecting words in the reader and marking them (useSelectionBubble,
 * HighlightBubble.tsx). A long press selects the word under the finger;
 * moving before lifting it stretches the selection, across verses in the
 * Bible. Then the bubble: the phone's action (copy), a colour, B / I / U,
 * or Fafao; each lands at once and ends the selection.
 *
 * On Android the RN app uses the phone's own selection, whose two handles
 * (accent colour, under the first and last words) move each end of it; the
 * bubble leaves them room (useSelectionBubble HANDLE_ROOM). Android 1.6 has
 * no such selection, so the handles are drawn here, each in its own small
 * window as the phone does. A touch anywhere else ends the selection.
 */
final class Highlighter {
    interface Host {
        List<Marks.Mark> marks();

        void marksChanged(List<Marks.Mark> next);

        /** The chapter's (or hymn's) words between two marks offsets. */
        String words(int start, int end);

        /** Where the reader's texts are. */
        ViewGroup reader();
    }

    // HighlightBubble.tsx sizes.
    private static final int SWATCH = 30, GAP = 8, PAD = 10, BUTTON = 34, ACTIONS = 34, ARROW = 12;
    static final int WIDTH = PAD * 2 + 6 * SWATCH + 5 * GAP, HEIGHT = PAD * 2 + ACTIONS + GAP + SWATCH + GAP + BUTTON;
    private static final int HANDLE_ROOM = 30, MARGIN = 8;
    /** How far the arrow's tip reaches out of the box: half the turned square's diagonal. */
    private static final float TIP = ARROW / 2f * 1.414f;

    private final Activity a;
    private final Palette p;
    private final Host host;
    private ReaderText anchor;
    private int anchorStart, anchorEnd, start, end;
    private boolean dragging;
    private PopupWindow popup;
    /** The selection's handles, while it waits for the bubble. */
    private PopupWindow startHandle, endHandle;
    /** The handle's drawn drop: radius 11 (22 dp), like the phone's. */
    private static final int HANDLE_RADIUS = 11;

    Highlighter(Activity a, Palette p, Host host) {
        this.a = a;
        this.p = p;
        this.host = host;
    }

    boolean active() {
        return anchor != null;
    }

    /** A long press at (x, y) in the text: selects that word. */
    boolean begin(ReaderText t, float x, float y) {
        if (!t.selectable()) return false;
        int at = t.offsetAt(x, y);
        if (at < 0) return false;
        clear();
        int[] w = word(t, at);
        anchor = t;
        anchorStart = start = w[0];
        anchorEnd = end = w[1];
        dragging = true;
        if (t.getParent() != null) t.getParent().requestDisallowInterceptTouchEvent(true);
        paint();
        return true;
    }

    /** The word around a view offset, as marks offsets; one character when it isn't in a word. */
    private static int[] word(ReaderText t, int at) {
        CharSequence s = t.getText();
        int i = Math.max(t.textStart, Math.min(t.textEnd - 1, at)), j = i;
        if (!inWord(s.charAt(i))) return new int[]{t.chapterOffset(i), t.chapterOffset(i + 1)};
        while (i > t.textStart && inWord(s.charAt(i - 1))) i--;
        while (j < t.textEnd && inWord(s.charAt(j))) j++;
        return new int[]{t.chapterOffset(i), t.chapterOffset(j)};
    }

    private static boolean inWord(char c) {
        return Character.isLetterOrDigit(c) || c == '\'' || c == '’' || c == '-';
    }

    /** Every touch of the activity while a selection is being made: true when it was the selection's. */
    boolean onTouch(MotionEvent e) {
        if (!dragging) {
            // The bubble and the handles are windows of their own: a touch that reaches the
            // activity is somewhere else, and ends the selection as the phone's own does.
            if (anchor != null && e.getAction() == MotionEvent.ACTION_DOWN) clear();
            return false;
        }
        int action = e.getAction();
        if (action == MotionEvent.ACTION_MOVE) {
            ReaderText t = textAt(e.getRawX(), e.getRawY());
            if (t != null) {
                int[] at = new int[2];
                t.getLocationOnScreen(at);
                int off = t.offsetAt(e.getRawX() - at[0], e.getRawY() - at[1]);
                if (off >= 0) {
                    int[] w = word(t, off);
                    start = Math.min(anchorStart, w[0]);
                    end = Math.max(anchorEnd, w[1]);
                    paint();
                }
            }
            return true;
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            dragging = false;
            if (action == MotionEvent.ACTION_UP) {
                showBubble();
                placeHandles();
            } else {
                clear();
            }
            return true;
        }
        return false;
    }

    /** The text under a point of the screen, in the anchor's group. */
    private ReaderText textAt(float rawX, float rawY) {
        return find(host.reader(), rawX, rawY);
    }

    private ReaderText find(ViewGroup g, float rawX, float rawY) {
        int[] at = new int[2];
        for (int i = 0; i < g.getChildCount(); i++) {
            View v = g.getChildAt(i);
            v.getLocationOnScreen(at);
            if (rawY < at[1] || rawY >= at[1] + v.getHeight()) continue;
            if (v instanceof ReaderText) {
                ReaderText t = (ReaderText) v;
                if (t.selectable() && t.group == anchor.group) return t;
            } else if (v instanceof ViewGroup) {
                ReaderText t = find((ViewGroup) v, rawX, rawY);
                if (t != null) return t;
            }
        }
        return null;
    }

    private void paint() {
        paint(host.reader());
    }

    private void paint(ViewGroup g) {
        for (int i = 0; i < g.getChildCount(); i++) {
            View v = g.getChildAt(i);
            if (v instanceof ReaderText) {
                ReaderText t = (ReaderText) v;
                if (!t.selectable()) continue;
                if (anchor != null && t.group == anchor.group) t.showSelection(start, end);
                else t.showSelection(0, 0);
            } else if (v instanceof ViewGroup) {
                paint((ViewGroup) v);
            }
        }
    }

    /** Ends the selection and the bubble. */
    void clear() {
        anchor = null;
        dragging = false;
        hideBubble();
        startHandle = dismiss(startHandle);
        endHandle = dismiss(endHandle);
        paint();
    }

    /** Takes the bubble away without ending the selection (a handle is moving). */
    private void hideBubble() {
        if (popup != null) {
            PopupWindow shown = popup;
            popup = null;
            shown.dismiss();
        }
    }

    private static PopupWindow dismiss(PopupWindow w) {
        if (w != null) w.dismiss();
        return null;
    }

    // ---- The handles ----

    /** Puts each handle's point under its end of the selection, or hides it when that end isn't laid out. */
    private void placeHandles() {
        if (anchor == null) return;
        ReaderText first = null, last = null;
        List<ReaderText> texts = new java.util.ArrayList<ReaderText>();
        collect(host.reader(), texts);
        for (ReaderText t : texts) {
            if (t.group != anchor.group) continue;
            if (first == null && t.holds(start, false)) first = t;
            if (t.holds(end, true)) last = t;
        }
        startHandle = place(startHandle, first, first == null ? null : first.place(start), true);
        endHandle = place(endHandle, last, last == null ? null : last.placeEnd(end), false);
    }

    private PopupWindow place(PopupWindow w, ReaderText t, float[] at, boolean left) {
        if (t == null || at == null) return dismiss(w);
        float u = a.getResources().getDisplayMetrics().density;
        int r = Math.round(HANDLE_RADIUS * u);
        int[] loc = new int[2], root = new int[2];
        t.getLocationOnScreen(loc);
        View rootView = a.getWindow().getDecorView();
        rootView.getLocationOnScreen(root);
        // The point sits at the window's top, 3 r from the left (start) or r (end).
        int x = Math.round(loc[0] + at[0]) - (left ? 3 * r : r) - root[0];
        int y = Math.round(loc[1] + at[2]) - root[1];
        if (w != null) {
            w.update(x, y, -1, -1);
            return w;
        }
        w = new PopupWindow(new Handle(a, left), 4 * r, 3 * r);
        w.setBackgroundDrawable(new ColorDrawable(0));
        w.showAtLocation(rootView, Gravity.NO_GRAVITY, x, y);
        return w;
    }

    /** A handle dragged to a point of the screen: its end of the selection goes to the word there. */
    private void moveEnd(boolean left, float rawX, float rawY) {
        ReaderText t = anchor == null ? null : textAt(rawX, rawY);
        if (t == null) return;
        int[] at = new int[2];
        t.getLocationOnScreen(at);
        int off = t.offsetAt(rawX - at[0], rawY - at[1]);
        if (off < 0) return;
        int[] w = word(t, off);
        if (left) start = Math.min(w[0], end - 1);
        else end = Math.max(w[1], start + 1);
        paint();
        placeHandles();
    }

    /** The phone's selection handle: a drop in the accent colour, pointed at the selection. */
    private final class Handle extends View {
        private final boolean left;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float grabX, grabY;

        Handle(Context c, boolean left) {
            super(c);
            this.left = left;
            paint.setColor(p.accent);
        }

        @Override
        protected void onDraw(Canvas c) {
            float r = HANDLE_RADIUS * getResources().getDisplayMetrics().density;
            float cx = 2 * r;
            c.drawCircle(cx, r, r, paint);
            // The square quarter toward the text makes the point.
            if (left) c.drawRect(cx, 0, cx + r, r, paint);
            else c.drawRect(cx - r, 0, cx, r, paint);
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            float r = HANDLE_RADIUS * getResources().getDisplayMetrics().density;
            // The point aims just inside the line above it.
            float tipX = left ? 3 * r : r, lift = 8 * getResources().getDisplayMetrics().density;
            switch (e.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    grabX = e.getX() - tipX;
                    grabY = e.getY();
                    hideBubble();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    moveEnd(left, e.getRawX() - grabX, e.getRawY() - grabY - lift);
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (anchor != null) {
                        showBubble();
                        placeHandles();
                    }
                    return true;
                default:
                    return true;
            }
        }
    }

    // ---- The bubble ----

    private void showBubble() {
        if (anchor == null || end <= start) {
            clear();
            return;
        }
        // Above the first selected line when it fits, else under the last one, clear of a finger.
        ReaderText first = null, last = null;
        List<ReaderText> texts = new java.util.ArrayList<ReaderText>();
        collect(host.reader(), texts);
        for (ReaderText t : texts) {
            boolean in = t.base < end && t.base + (t.textEnd - t.textStart) > start;
            if (!in) continue;
            if (first == null) first = t;
            last = t;
        }
        if (first == null) first = last = anchor;
        float u = a.getResources().getDisplayMetrics().density;
        int[] fa = new int[2], la = new int[2], root = new int[2];
        first.getLocationOnScreen(fa);
        last.getLocationOnScreen(la);
        View rootView = a.getWindow().getDecorView();
        rootView.getLocationOnScreen(root);
        float[] top = first.place(start), bottom = last.place(Math.max(start, end - 1));
        if (top == null || bottom == null) {
            clear();
            return;
        }
        int w = Math.round(WIDTH * u), h = Math.round(HEIGHT * u);
        int x = Math.round(fa[0] + top[0]);
        int above = Math.round(fa[1] + top[1] - (ARROW / 2f + 4) * u) - h;
        int[] reader = new int[2];
        host.reader().getLocationOnScreen(reader);
        boolean below = above < reader[1] + MARGIN * u;
        int y = below ? Math.round(la[1] + bottom[2] + HANDLE_ROOM * u) : above;
        int screenW = rootView.getWidth(), screenH = rootView.getHeight();
        int left = Math.min(Math.max(x - w / 2, Math.round(MARGIN * u)), screenW - w - Math.round(MARGIN * u));
        y = Math.max(Math.round(MARGIN * u), Math.min(y, screenH - h - Math.round(MARGIN * u)));
        int arrowX = Math.min(Math.max(x - left, Math.round(18 * u)), w - Math.round(18 * u));

        popup = new PopupWindow(bubble(arrowX, below), w, h + Math.round(TIP * u));
        popup.setBackgroundDrawable(new ColorDrawable(0));
        // Not "outside touchable": a touch on a handle must not end the selection (see onTouch).
        popup.setOnDismissListener(new PopupWindow.OnDismissListener() {
            public void onDismiss() {
                if (popup != null) {
                    popup = null;
                    clear();
                }
            }
        });
        popup.showAtLocation(rootView, Gravity.NO_GRAVITY, left - root[0],
                (below ? y - Math.round(TIP * u) : y) - root[1]);
        Tour.notify(a, "highlightMenuOpened");
    }

    private static void collect(ViewGroup g, List<ReaderText> out) {
        for (int i = 0; i < g.getChildCount(); i++) {
            View v = g.getChildAt(i);
            if (v instanceof ReaderText) {
                if (((ReaderText) v).selectable()) out.add((ReaderText) v);
            } else if (v instanceof ViewGroup) {
                collect((ViewGroup) v, out);
            }
        }
    }

    private View bubble(int arrowX, boolean below) {
        final int from = start, to = end;
        Context c = a;
        final Marks.Current current = Marks.current(host.marks(), from, to);
        FrameLayout frame = new FrameLayout(c);
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = Ui.rounded(c, p.backgroundSecondary, 14, p.divider);
        box.setBackgroundDrawable(bg);
        int pad = Ui.dp(c, PAD);
        box.setPadding(pad, pad, pad, pad);
        FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                Ui.dp(c, HEIGHT), below ? Gravity.BOTTOM : Gravity.TOP);
        frame.addView(box, bl);

        // The phone's action: copy the words.
        LinearLayout actions = new LinearLayout(c);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        TextView copy = Ui.text(c, "Adika", 14, p.textPrimary, true);
        copy.setGravity(Gravity.CENTER_VERTICAL);
        copy.setPadding(Ui.dp(c, 10), 0, Ui.dp(c, 10), 0);
        copy.setBackgroundDrawable(Ui.pressable(c, 0, p.tertiary(), 8));
        copy.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                android.text.ClipboardManager clip = (android.text.ClipboardManager)
                        a.getSystemService(Context.CLIPBOARD_SERVICE);
                clip.setText(host.words(from, to));
                clear();
            }
        });
        actions.addView(copy, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(c, ACTIONS - 4)));
        box.addView(actions, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, Ui.dp(c, ACTIONS)));
        View rule = new View(c);
        rule.setBackgroundColor(p.divider);
        box.addView(rule, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 1));

        // The colours.
        LinearLayout colors = new LinearLayout(c);
        Tour.target("hlColorPicker", colors);
        for (int i = 0; i < Marks.COLORS.length; i++) {
            final String color = Marks.COLORS[i];
            View swatch = new View(c);
            GradientDrawable d = new GradientDrawable();
            d.setShape(GradientDrawable.OVAL);
            d.setColor(Marks.dim(color, p.dark));
            if (color.equals(current.color)) d.setStroke(Ui.dp(c, 2.5f), p.textPrimary);
            swatch.setBackgroundDrawable(d);
            swatch.setContentDescription("Loko");
            Ui.dimWhenPressed(swatch);
            swatch.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    land(Marks.apply(host.marks(), from, to, Marks.HIGHLIGHT, color));
                }
            });
            LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(Ui.dp(c, SWATCH), Ui.dp(c, SWATCH));
            if (i > 0) sl.leftMargin = Ui.dp(c, GAP);
            colors.addView(swatch, sl);
        }
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        cl.topMargin = Ui.dp(c, GAP) - 1;
        box.addView(colors, cl);

        // B, I, U, then Fafao on the right.
        LinearLayout styles = new LinearLayout(c);
        styles.setGravity(Gravity.CENTER_VERTICAL);
        String[] keys = {Marks.BOLD, Marks.ITALIC, Marks.UNDERLINE}, labels = {"B", "I", "U"},
                names = {"Gras", "Italique", "Souligné"};
        boolean[] on = {current.bold, current.italic, current.underline};
        for (int i = 0; i < 3; i++) {
            final String style = keys[i];
            SpannableString label = new SpannableString(labels[i]);
            if (i == 2) label.setSpan(new UnderlineSpan(), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            TextView b = Ui.centered(c, label, 17, on[i] ? 0xFFFFFFFF : p.textPrimary, true);
            if (i == 1) b.setTypeface(Typeface.DEFAULT, Typeface.BOLD_ITALIC);
            b.setBackgroundDrawable(Ui.rounded(c, on[i] ? p.accent : p.tertiary(), 9, 0));
            b.setContentDescription(names[i]);
            Ui.dimWhenPressed(b);
            b.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    land(Marks.apply(host.marks(), from, to, style, null));
                }
            });
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(Ui.dp(c, BUTTON), Ui.dp(c, BUTTON));
            if (i > 0) l.leftMargin = Ui.dp(c, GAP);
            styles.addView(b, l);
        }
        styles.addView(new View(c), new LinearLayout.LayoutParams(0, 1, 1));
        TextView erase = Ui.centered(c, "Fafao", 14, p.textPrimary, true);
        erase.setBackgroundDrawable(Ui.rounded(c, p.tertiary(), BUTTON / 2f, 0));
        erase.setPadding(Ui.dp(c, 14), 0, Ui.dp(c, 14), 0);
        Ui.dimWhenPressed(erase);
        Tour.target("hlEraseBtn", erase);
        erase.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                land(Marks.erase(host.marks(), from, to));
            }
        });
        styles.addView(erase, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(c, BUTTON)));
        LinearLayout.LayoutParams stl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        stl.topMargin = Ui.dp(c, GAP);
        box.addView(styles, stl);

        frame.addView(new Arrow(c, arrowX, below), new FrameLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                ViewGroup.LayoutParams.FILL_PARENT));
        return frame;
    }

    private void land(List<Marks.Mark> next) {
        clear();
        host.marksChanged(next);
        Tour.notify(a, "editorSaved");
    }

    /** The point aimed at the words: a 12 dp square turned 45°, over the bubble's border. */
    private final class Arrow extends View {
        private final int x;
        private final boolean up;
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);

        Arrow(Context c, int x, boolean up) {
            super(c);
            this.x = x;
            this.up = up;
            fill.setColor(p.backgroundSecondary);
            line.setColor(p.divider);
            line.setStyle(Paint.Style.STROKE);
            line.setStrokeWidth(Ui.dp(c, 1));
        }

        @Override
        protected void onDraw(Canvas c) {
            float u = getResources().getDisplayMetrics().density, half = TIP * u;
            float edge = up ? half : getHeight() - half;
            float tip = up ? edge - half : edge + half;
            Path f = new Path();
            f.moveTo(x - half, edge);
            f.lineTo(x, tip);
            f.lineTo(x + half, edge);
            f.close();
            c.drawPath(f, fill);
            Path s = new Path();
            s.moveTo(x - half, edge);
            s.lineTo(x, tip);
            s.lineTo(x + half, edge);
            c.drawPath(s, line);
        }
    }
}
