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

    /** AnimatedHamburger.tsx: three bars 31 x 2.48 dp, 7.75 dp apart. */
    static final class Hamburger extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        Hamburger(Context c, int color) {
            super(c);
            paint.setColor(color);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeWidth(Ui.dp(c, 2.48f));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = Ui.dp(getContext(), 31), gap = Ui.dp(getContext(), 7.75f + 2.48f);
            float x0 = (getWidth() - w) / 2f, y = getHeight() / 2f;
            for (int i = -1; i <= 1; i++) canvas.drawLine(x0, y + i * gap, x0 + w, y + i * gap, paint);
        }
    }

    private Icons() {}
}
