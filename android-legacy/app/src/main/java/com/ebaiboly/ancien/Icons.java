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
            float size = Ui.dp(getContext(), 19);
            float x0 = (getWidth() - size) / 2f, y0 = (getHeight() - size) / 2f;
            float r = size * 0.35f;
            canvas.drawCircle(x0 + r + 1, y0 + r + 1, r, paint);
            canvas.drawLine(x0 + size * 0.62f, y0 + size * 0.62f, x0 + size * 0.95f, y0 + size * 0.95f, paint);
        }
    }

    /** Three bars, 31 dp wide. */
    static final class Hamburger extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        Hamburger(Context c, int color) {
            super(c);
            paint.setColor(color);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeWidth(Ui.dp(c, 3));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = Ui.dp(getContext(), 24), gap = Ui.dp(getContext(), 7);
            float x0 = (getWidth() - w) / 2f, y = getHeight() / 2f;
            for (int i = -1; i <= 1; i++) canvas.drawLine(x0, y + i * gap, x0 + w, y + i * gap, paint);
        }
    }

    private Icons() {}
}
