package com.ebaiboly.ancien;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.View;

/**
 * MenuIcons.tsx and ToggleThemeButton.tsx drawn on a Canvas (spec 5.4, 5.5).
 * Coordinates are the spec's, in dp, in a 24 x 24 box; RN borders sit inside
 * their box, so a stroked shape is inset by half the stroke.
 */
final class MenuIcons {
    static final String HEART = "heart", HISTORY = "history", NOTES = "notes", PALETTE = "palette",
            HANDS = "hands", BOOK = "book", DICTIONARY = "dictionary", BUBBLE = "bubble", BELL = "bell",
            SIGNPOST = "signpost", ARROWS = "arrows", NOTE = "note", SHARE = "share", TRASH = "trash",
            BIBLE = "bible", PHOTO = "photo";

    /** An icon centered in a square touch box (boxDp), dimmed while pressed. */
    static View button(Context c, String kind, int color, int boxDp) {
        android.widget.FrameLayout f = new android.widget.FrameLayout(c);
        f.addView(new Icon(c, kind, color), new android.widget.FrameLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                android.view.Gravity.CENTER));
        f.setLayoutParams(new android.widget.LinearLayout.LayoutParams(Ui.dp(c, boxDp), Ui.dp(c, boxDp)));
        Ui.dimWhenPressed(f);
        return f;
    }

    static final class Icon extends View {
        private final String kind;
        private final int color;
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Drawable png;
        private float u; // px per dp

        Icon(Context c, String kind, int color) {
            super(c);
            this.kind = kind;
            this.color = color;
            fill.setColor(color);
            line.setColor(color);
            line.setStyle(Paint.Style.STROKE);
            int res = HEART.equals(kind) ? R.drawable.menu_heart : HANDS.equals(kind) ? R.drawable.menu_hands : 0;
            png = res == 0 ? null : c.getResources().getDrawable(res).mutate();
            if (png != null) png.setColorFilter(color, PorterDuff.Mode.SRC_IN);
        }

        @Override
        protected void onMeasure(int w, int h) {
            int size = Ui.dp(getContext(), 24);
            setMeasuredDimension(size, size);
        }

        private RectF box(float x, float y, float w, float h, boolean stroked) {
            float in = stroked ? 1 : 0;
            return new RectF((x + in) * u, (y + in) * u, (x + w - in) * u, (y + h - in) * u);
        }

        private void rect(Canvas c, float x, float y, float w, float h, float r, boolean stroked) {
            c.drawRoundRect(box(x, y, w, h, stroked), Math.max(0, r - (stroked ? 1 : 0)) * u,
                    Math.max(0, r - (stroked ? 1 : 0)) * u, stroked ? line : fill);
        }

        /** A filled bar w x h at (x, y), turned by deg around its center. */
        private void turned(Canvas c, float x, float y, float w, float h, float deg, float r) {
            c.save();
            c.rotate(deg, (x + w / 2) * u, (y + h / 2) * u);
            rect(c, x, y, w, h, r, false);
            c.restore();
        }

        @Override
        protected void onDraw(Canvas c) {
            u = getResources().getDisplayMetrics().density;
            line.setStrokeWidth(2 * u);
            if (png != null) {
                int m = Math.round(24 * u / 16); // 1/16 margin, as the RN image
                png.setBounds(m, m, getWidth() - m, getHeight() - m);
                png.draw(c);
            } else if (HISTORY.equals(kind)) {
                c.drawCircle(12 * u, 12 * u, 9 * u, line);
                rect(c, 11, 6, 2, 7, 1, false);
                rect(c, 11, 11, 7, 2, 1, false);
            } else if (NOTES.equals(kind)) {
                rect(c, 2, 1, 15, 20, 3, true);
                rect(c, 6, 6, 7, 2, 0, false);
                rect(c, 6, 10.5f, 7, 2, 0, false);
                rect(c, 6, 15, 4, 2, 0, false);
                turned(c, 14, 8, 4, 13, 40, 0);
                c.save();
                c.rotate(40, 11.5f * u, 21.5f * u);
                Path tip = new Path();
                tip.moveTo(9.5f * u, 19.5f * u);
                tip.lineTo(13.5f * u, 19.5f * u);
                tip.lineTo(11.5f * u, 23.5f * u);
                tip.close();
                c.drawPath(tip, fill);
                c.restore();
            } else if (BIBLE.equals(kind)) {
                // A closed book with a filled spine (rounded on the left only) and a cross on the cover.
                rect(c, 4, 2, 17, 20, 2, true);
                rect(c, 4, 2, 4, 20, 2, false);
                rect(c, 6, 2, 2, 20, 0, false);
                rect(c, 13, 6, 2, 10, 0, false);
                rect(c, 10.5f, 8.5f, 7, 2, 0, false);
            } else if (BOOK.equals(kind)) {
                page(c, 1, true);
                page(c, 12, false);
            } else if (BUBBLE.equals(kind)) {
                rect(c, 1, 3, 22, 15, 5, true);
                turned(c, 5, 15, 6, 6, 45, 0);
            } else if (BELL.equals(kind)) {
                Path dome = new Path();
                float l = 6 * u, r = 18 * u, top = 3 * u, bottom = 17 * u, rad = 6 * u;
                dome.moveTo(l, bottom);
                dome.lineTo(l, top + rad);
                dome.arcTo(new RectF(l, top, r, top + 2 * rad), 180, 180);
                dome.lineTo(r, bottom);
                c.drawPath(dome, line);
                rect(c, 2, 17, 20, 2, 1, false);
                c.drawCircle(12 * u, 21 * u, 2 * u, fill);
            } else if (PALETTE.equals(kind)) {
                int[] quarters = {0xFFD4AF37, 0xFF006747, 0xFF007991, 0xFFC8102E}; // from -90 clockwise
                RectF disc = new RectF(2 * u, 2 * u, 22 * u, 22 * u);
                Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
                for (int i = 0; i < 4; i++) {
                    q.setColor(quarters[i]);
                    c.drawArc(disc, -90 + 90 * i, 90, true, q);
                }
                c.drawCircle(12 * u, 12 * u, 10 * u, line);
            } else if (SIGNPOST.equals(kind)) {
                rect(c, 11, 2, 2, 21, 0, false);
                rect(c, 13, 3, 10, 7, 2, true);
                rect(c, 1, 11, 10, 7, 2, true);
            } else if (ARROWS.equals(kind)) {
                // Two arrows passing each other: round-ended strokes, as strokeBetween(..., ROUND).
                line.setStrokeCap(Paint.Cap.ROUND);
                float[][] s = {{4, 8, 19, 8}, {15, 4, 19, 8}, {19, 8, 15, 12}, {20, 16, 5, 16}, {9, 12, 5, 16}, {5, 16, 9, 20}};
                for (float[] l : s) c.drawLine(l[0] * u, l[1] * u, l[2] * u, l[3] * u, line);
                line.setStrokeCap(Paint.Cap.BUTT);
            } else if (NOTE.equals(kind)) {
                c.save();
                c.rotate(-20, 9 * u, 18.5f * u);
                c.drawOval(new RectF(4 * u, 15 * u, 14 * u, 22 * u), fill);
                c.restore();
                rect(c, 12, 3, 2, 16, 0, false);
                turned(c, 12, 5, 8, 3, 35, 1);
            } else if (PHOTO.equals(kind)) {
                // A frame with the sun over two hills.
                rect(c, 1, 3, 22, 18, 3, true);
                c.drawCircle(17 * u, 9 * u, 2 * u, fill);
                Path hills = new Path();
                hills.moveTo(4 * u, 19 * u);
                hills.lineTo(10 * u, 11 * u);
                hills.lineTo(16 * u, 19 * u);
                hills.close();
                hills.moveTo(11 * u, 19 * u);
                hills.lineTo(15 * u, 14 * u);
                hills.lineTo(19 * u, 19 * u);
                hills.close();
                c.drawPath(hills, fill);
            } else if (TRASH.equals(kind)) {
                // TrashIcon.tsx: handle and body are open boxes (stroke 2), lid and ribs are filled.
                Path h = new Path();
                h.moveTo(10 * u, 6 * u);
                h.lineTo(10 * u, 3 * u);
                h.lineTo(14 * u, 3 * u);
                h.lineTo(14 * u, 6 * u);
                c.drawPath(h, line);
                rect(c, 3, 5, 18, 2, 0, false);
                Path b = new Path();
                b.moveTo(6 * u, 8 * u);
                b.lineTo(6 * u, 20 * u);
                b.quadTo(6 * u, 21 * u, 7 * u, 21 * u);
                b.lineTo(17 * u, 21 * u);
                b.quadTo(18 * u, 21 * u, 18 * u, 20 * u);
                b.lineTo(18 * u, 8 * u);
                c.drawPath(b, line);
                rect(c, 9, 10, 2, 8, 0, false);
                rect(c, 13, 10, 2, 8, 0, false);
            } else if (SHARE.equals(kind)) {
                // ShareIcon.tsx: 22 dp, centered in the 24 dp column.
                float k = 22f / 24f, o = u;
                c.save();
                c.translate(o, o);
                c.scale(k, k);
                float[][] dots = {{18, 5}, {6, 12}, {18, 19}};
                for (float[] d : dots) c.drawCircle(d[0] * u, d[1] * u, 3 * u, line);
                c.drawLine(8.59f * u, 13.51f * u, 15.42f * u, 17.49f * u, line);
                c.drawLine(8.59f * u, 10.49f * u, 15.41f * u, 6.51f * u, line);
                c.restore();
            } else if (DICTIONARY.equals(kind)) {
                rect(c, 4, 2, 17, 20, 2, true);
                rect(c, 4, 2, 4, 20, 0, false);
                Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
                t.setColor(color);
                t.setTextSize(9 * u);
                t.setFakeBoldText(true);
                t.setTextAlign(Paint.Align.CENTER);
                c.drawText("Aa", 13.5f * u, 6 * u + 8.5f * u, t);
            }
        }

        /** One page of the open book: 11 x 16 at top 4, outer corners rounded 3. */
        private void page(Canvas c, float x, boolean left) {
            RectF b = box(x, 4, 11, 16, true);
            float r = 2 * u;
            float[] radii = left ? new float[]{r, r, 0, 0, 0, 0, r, r} : new float[]{0, 0, r, r, r, r, 0, 0};
            Path path = new Path();
            path.addRoundRect(b, radii, Path.Direction.CW);
            c.drawPath(path, line);
        }
    }

    /** ToggleThemeButton.tsx: a 112 x 42 track, sun and moon, and a 38 dp knob on the active side. */
    static final class ThemeToggle extends View {
        private final boolean dark;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private long flipped;

        ThemeToggle(Context c, boolean dark) {
            super(c);
            this.dark = dark;
        }

        @Override
        protected void onMeasure(int w, int h) {
            setMeasuredDimension(Ui.dp(getContext(), 112), Ui.dp(getContext(), 42));
        }

        /** The knob slides to the other side in 180 ms, then the theme changes. */
        void flip(Runnable then) {
            if (flipped > 0) return;
            flipped = android.os.SystemClock.uptimeMillis();
            invalidate();
            postDelayed(then, Palette.slowPhone(getContext()) ? 0 : 180);
        }

        @Override
        protected void onDraw(Canvas c) {
            float u = getResources().getDisplayMetrics().density;
            int track = dark ? 0xFF111111 : 0xFFFFFFFF, icon = dark ? 0xFFEDEDED : 0xFF2B2116;
            int knob = dark ? 0xFF2A2A2A : 0xFFF3E7D6;
            RectF r = new RectF(0.5f * u, 0.5f * u, getWidth() - 0.5f * u, getHeight() - 0.5f * u);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(track);
            c.drawRoundRect(r, 21 * u, 21 * u, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(u);
            paint.setColor(dark ? 0x40000000 : 0x20000000);
            c.drawRoundRect(r, 21 * u, 21 * u, paint);
            paint.setStyle(Paint.Style.FILL);

            float cy = getHeight() / 2f;
            // Fixed icons, 10 dp from each end; the inactive one at 35 %.
            sun(c, (10 + 12) * u, cy, 24, u, dark ? 0x59000000 | (icon & 0xFFFFFF) : icon, track);
            moon(c, getWidth() - (10 + 12) * u, cy, 24, u, dark ? icon : 0x59000000 | (icon & 0xFFFFFF), track);
            float t = flipped == 0 ? 0 : Math.min(1, (android.os.SystemClock.uptimeMillis() - flipped) / 180f);
            float kx = (2 + 19 + 70 * (dark ? 1 - t : t)) * u;
            if (t > 0 && t < 1) invalidate();
            paint.setColor(knob);
            c.drawCircle(kx, cy, 19 * u, paint);
            if (dark) moon(c, kx, cy, 20, u, icon, knob);
            else sun(c, kx, cy, 20, u, icon, knob);
        }

        /** 8 rays (4 bars T x r turned 0/45/90/135), a mask disc 0.66 T, a core 0.46 T. */
        private void sun(Canvas c, float cx, float cy, float t, float u, int color, int bg) {
            float r = Math.max(2, Math.round(t * 0.1f));
            paint.setColor(color);
            for (int i = 0; i < 4; i++) {
                c.save();
                c.rotate(45 * i, cx, cy);
                c.drawRoundRect(new RectF(cx - t / 2 * u, cy - r / 2 * u, cx + t / 2 * u, cy + r / 2 * u),
                        r / 2 * u, r / 2 * u, paint);
                c.restore();
            }
            paint.setColor(bg);
            c.drawCircle(cx, cy, Math.round(t * 0.66f) / 2f * u, paint);
            paint.setColor(color);
            c.drawCircle(cx, cy, Math.round(t * 0.46f) / 2f * u, paint);
        }

        /** A disc T, cut by a disc 0.78 T at (0.36 T, 0.04 T) in the background color. */
        private void moon(Canvas c, float cx, float cy, float t, float u, int color, int bg) {
            float x0 = cx - t / 2 * u, y0 = cy - t / 2 * u;
            paint.setColor(color);
            c.drawCircle(cx, cy, t / 2 * u, paint);
            float d = Math.round(t * 0.78f);
            paint.setColor(bg);
            c.drawCircle(x0 + (Math.round(t * 0.36f) + d / 2) * u, y0 + (Math.round(t * 0.04f) + d / 2) * u,
                    d / 2 * u, paint);
        }
    }

    private MenuIcons() {}
}
