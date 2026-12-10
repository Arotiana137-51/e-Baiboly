package com.ebaiboly.ancien;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.Gravity;
import android.view.View;
import android.view.animation.AlphaAnimation;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

/**
 * Worship mode in the reader (MainScreen.tsx): the progress bar over the
 * reader's top edge (CultProgressBar.tsx) and the floating ⏮ ■ ⏭ controls
 * 88 dp above the bottom (CULT_PLAYER_BAR_LIFT), translucent so the text shows
 * through (CULT_PLAYER_BUTTON_ALPHA 0.48).
 */
final class CultPlayer {
    static final int LIFT = 88, GAP = 40, SLOP = 12;
    static final float ALPHA = 0.48f, DISABLED = 0.35f;

    interface Listener {
        void prev();

        void stop();

        void next();
    }

    /** One segment per entry, filled up to the one on screen: 4 high, 2 apart, 2 under the top bar. */
    static final class Progress extends View {
        private final Paint done = new Paint(), todo = new Paint();
        private int current, count;

        Progress(Context c, Palette p) {
            super(c);
            int ink = Palette.accentShade(p.navBackground, p.readerBackground);
            done.setColor(ink);
            todo.setColor(Palette.alpha(ink, 0.22f));
        }

        void set(int current, int count) {
            this.current = current;
            this.count = count;
            setVisibility(count > 0 ? VISIBLE : GONE);
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            if (count <= 0) return;
            float gap = 2 * getResources().getDisplayMetrics().density;
            float w = (getWidth() - gap * (count - 1)) / count;
            for (int i = 0; i < count; i++) {
                float left = i * (w + gap);
                c.drawRect(left, 0, left + w, getHeight(), i <= current ? done : todo);
            }
        }

        static FrameLayout.LayoutParams params(Context c) {
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(FrameLayout.LayoutParams.FILL_PARENT,
                    Ui.dp(c, 4), Gravity.TOP);
            lp.topMargin = Ui.dp(c, 2);
            return lp;
        }
    }

    /** The three controls in a row; prev and next fade to 0.35 at the ends. */
    static final class Bar extends LinearLayout {
        private final Button prev, stop, next;

        Bar(Context c, Palette p, final Listener l) {
            super(c);
            setGravity(Gravity.CENTER);
            prev = new Button(c, p, Button.PREV);
            stop = new Button(c, p, Button.STOP);
            next = new Button(c, p, Button.NEXT);
            prev.setOnClickListener(new OnClickListener() {
                public void onClick(View v) {
                    l.prev();
                }
            });
            Tour.target("cultReaderNav", prev);
            Tour.target("cultReaderNavNext", next);
            Tour.target("cultStopButton", stop);
            stop.setContentDescription("Ajanony");
            stop.setOnClickListener(new OnClickListener() {
                public void onClick(View v) {
                    l.stop();
                }
            });
            next.setOnClickListener(new OnClickListener() {
                public void onClick(View v) {
                    l.next();
                }
            });
            // The touch boxes reach 12 past each circle (hitSlop), so the visible gap of 40 is 16 between boxes.
            int between = Ui.dp(c, GAP - 2 * SLOP);
            addView(prev);
            LayoutParams sl = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            sl.leftMargin = between;
            sl.rightMargin = between;
            addView(stop, sl);
            addView(next);
        }

        void set(boolean first, boolean last) {
            prev.able(!first);
            next.able(!last);
        }

        static FrameLayout.LayoutParams params(Context c) {
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(FrameLayout.LayoutParams.FILL_PARENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
            lp.bottomMargin = Ui.dp(c, LIFT - SLOP);
            return lp;
        }
    }

    /** A circle on navBackground at 48 %, its white glyph at 48 % too: skip back, stop, skip forward. */
    static final class Button extends View {
        static final int PREV = 0, STOP = 1, NEXT = 2;
        private final int kind, size;
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), glyph = new Paint(Paint.ANTI_ALIAS_FLAG);

        Button(Context c, Palette p, int kind) {
            super(c);
            this.kind = kind;
            size = kind == STOP ? 60 : 48;
            fill.setColor(Palette.alpha(p.navBackground, CultPlayer.ALPHA));
            glyph.setColor(Palette.alpha(0xFFFFFFFF, CultPlayer.ALPHA));
            setClickable(true);
        }

        void able(boolean on) {
            setEnabled(on);
            if (on) {
                clearAnimation();
            } else {
                AlphaAnimation dim = new AlphaAnimation(CultPlayer.DISABLED, CultPlayer.DISABLED);
                dim.setFillAfter(true);
                startAnimation(dim);
            }
        }

        @Override
        protected void onMeasure(int w, int h) {
            int box = Ui.dp(getContext(), size + 2 * SLOP);
            setMeasuredDimension(box, box);
        }

        @Override
        protected void onDraw(Canvas c) {
            float u = getResources().getDisplayMetrics().density, cx = getWidth() / 2f, cy = getHeight() / 2f;
            c.drawCircle(cx, cy, size / 2f * u, fill);
            if (kind == STOP) {
                // cultPlayerStopIcon: 18 x 18, radius 3.
                c.drawRoundRect(new RectF(cx - 9 * u, cy - 9 * u, cx + 9 * u, cy + 9 * u), 3 * u, 3 * u, glyph);
                return;
            }
            // skipIconRow: a 3 x 16 bar and a 13 x 16 triangle, 2 apart (|◀ or ▶|), 18 wide in all.
            float left = cx - 9 * u, top = cy - 8 * u, bottom = cy + 8 * u;
            Path t = new Path();
            if (kind == PREV) {
                c.drawRoundRect(new RectF(left, top, left + 3 * u, bottom), u, u, glyph);
                float tl = left + 5 * u;
                t.moveTo(tl + 13 * u, top);
                t.lineTo(tl, cy);
                t.lineTo(tl + 13 * u, bottom);
            } else {
                t.moveTo(left, top);
                t.lineTo(left + 13 * u, cy);
                t.lineTo(left, bottom);
                c.drawRoundRect(new RectF(left + 15 * u, top, left + 18 * u, bottom), u, u, glyph);
            }
            t.close();
            c.drawPath(t, glyph);
        }
    }

    private CultPlayer() {}
}
