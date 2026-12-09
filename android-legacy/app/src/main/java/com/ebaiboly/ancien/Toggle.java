package com.ebaiboly.ancien;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/**
 * RN's Switch, drawn (the phone's own only came with Android 4.0): the track
 * in trackColor, the thumb with the native thumb's shadow so a thumb the
 * colour of its card still shows. Size it 52 x 32 dp.
 */
final class Toggle extends View {
    private final boolean on;
    private final int track, thumb;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    Toggle(Context c, boolean on, int track, int thumb) {
        super(c);
        this.on = on;
        this.track = track;
        this.thumb = thumb;
    }

    @Override
    protected void onDraw(Canvas c) {
        float h = getHeight(), w = getWidth(), u = getResources().getDisplayMetrics().density;
        paint.setColor(track);
        c.drawRoundRect(new RectF(0, h / 2 - 9 * u, w, h / 2 + 9 * u), 9 * u, 9 * u, paint);
        float r = 11 * u, x = on ? w - r - u : r + u;
        paint.setColor(0x40000000);
        c.drawCircle(x, h / 2 + u, r + 0.5f * u, paint);
        paint.setColor(thumb);
        c.drawCircle(x, h / 2, r, paint);
    }
}
