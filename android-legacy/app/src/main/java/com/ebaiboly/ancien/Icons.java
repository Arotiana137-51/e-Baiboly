package com.ebaiboly.ancien;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** The top bar's drawn icons (TopBar.tsx lens, AnimatedHamburger bars). */
final class Icons {
    /** The search lens: a ring and a slanted handle. */
    static final class Search extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        Search(Context c, int color) {
            super(c);
            paint.setColor(color);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeWidth(Ui.dp(c, 2));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            // TopBar.tsx 1.5: box S, ring 0.7 S at (0, 0) with a 2 dp border,
            // handle 0.34 S x 2 at top 0.62 S, left 0.58 S, turned 45 degrees.
            float s = Ui.dp(getContext(), Ui.screenDp(getContext(), true) <= 320 ? 17 : 19);
            float x0 = (getWidth() - s) / 2f, y0 = (getHeight() - s) / 2f, b = Ui.dp(getContext(), 2);
            float r = s * 0.35f;
            canvas.drawCircle(x0 + r, y0 + r, r - b / 2, paint);
            float cx = x0 + s * 0.58f + s * 0.17f, cy = y0 + s * 0.62f + b / 2, half = s * 0.17f * 0.7071f;
            canvas.drawLine(cx - half, cy - half, cx + half, cy + half, paint);
        }
    }

    /** The native stack header's back arrow (Material arrow_back, 24 dp, 2 dp strokes). */
    static final class Back extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        Back(Context c, int color) {
            super(c);
            paint.setColor(color);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Ui.dp(c, 2));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float u = Ui.dp(getContext(), 1);
            float x0 = (getWidth() - 24 * u) / 2f, y0 = (getHeight() - 24 * u) / 2f;
            canvas.drawLine(x0 + 4.7f * u, y0 + 12 * u, x0 + 20 * u, y0 + 12 * u, paint);
            canvas.drawLine(x0 + 5 * u, y0 + 11.3f * u, x0 + 12.7f * u, y0 + 4.7f * u, paint);
            canvas.drawLine(x0 + 5 * u, y0 + 12.7f * u, x0 + 12.7f * u, y0 + 19.3f * u, paint);
        }
    }

    /** AnimatedHamburger.tsx: three bars 31 x 2.48 dp, 7.75 dp apart. */
    static final class Hamburger extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        Hamburger(Context c, int color) {
            super(c);
            paint.setColor(color);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeWidth(Ui.dp(c, 2.48f));
        }

        private float open; // 0 = bars, 1 = X
        private long started;
        private boolean opening;

        /** 300 ms: the outer bars meet in the middle and turn 45 degrees, the middle one fades. */
        void setOpen(boolean value) {
            opening = value;
            // Already over on a slow phone.
            started = android.os.SystemClock.uptimeMillis() - (Palette.slowPhone(getContext()) ? 300 : 0);
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float t = Math.min(1f, (android.os.SystemClock.uptimeMillis() - started) / 300f);
            open = opening ? Math.max(open, t) : Math.min(open, 1 - t);
            float w = Ui.dp(getContext(), 31), gap = Ui.dp(getContext(), 7.75f + 2.48f);
            float x0 = (getWidth() - w) / 2f, cx = getWidth() / 2f, y = getHeight() / 2f;
            int color = paint.getColor();
            for (int i = -1; i <= 1; i += 2) {
                canvas.save();
                float by = y + i * gap * (1 - open);
                canvas.rotate(-i * 45 * open, cx, by);
                canvas.drawLine(x0, by, x0 + w, by, paint);
                canvas.restore();
            }
            paint.setAlpha(Math.round(255 * (1 - open)));
            canvas.drawLine(x0, y, x0 + w, y, paint);
            paint.setColor(color);
            if (t < 1) invalidate();
        }
    }

    private Icons() {}
}
