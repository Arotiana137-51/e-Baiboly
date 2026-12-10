package com.ebaiboly.ancien;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Build;
import android.os.SystemClock;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;

/**
 * A picture of the widget guide (WidgetGuideScreen.tsx), whole and with 16 dp
 * corners, and on a step the finger on the place to tap (TapFinger): it taps,
 * or for a long press stays down while the circle grows. Points up from
 * below, or down from above near the bottom so it stays in the picture.
 */
final class GuidePicture extends View {
    private static final int RING = 0xFFFF3B30;
    private final int res, minHeight;
    private final float aspect, u;
    /** Of the corners, in dp. */
    float radius = 16;
    private final Paint picture = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final AccelerateDecelerateInterpolator ease = new AccelerateDecelerateInterpolator();
    private final RectF frame = new RectF();
    private boolean top, hold;
    private float tapX = -1, tapY;

    /** minHeightDp 0: as tall as its width asks; else it takes the room the words leave, never under this. */
    GuidePicture(Context c, int res, float aspect, int minHeightDp) {
        super(c);
        this.res = res;
        this.aspect = aspect;
        minHeight = Ui.dp(c, minHeightDp);
        u = c.getResources().getDisplayMetrics().density;
    }

    /** A step's picture sits under its words; x < 0 for no finger. */
    GuidePicture step(float x, float y, boolean hold) {
        top = true;
        tapX = x;
        tapY = y;
        this.hold = hold;
        return this;
    }

    @Override
    protected void onMeasure(int ws, int hs) {
        int w = MeasureSpec.getSize(ws);
        int h = minHeight == 0 ? Math.round(w / aspect)
                : MeasureSpec.getMode(hs) == MeasureSpec.EXACTLY ? MeasureSpec.getSize(hs) : minHeight;
        setMeasuredDimension(w, h);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        float fw = Math.min(w, h * aspect), fh = fw / aspect;
        frame.set((w - fw) / 2, top ? 0 : (h - fh) / 2, (w + fw) / 2, top ? fh : (h + fh) / 2);
        picture.setShader(null);
        if (fw < 1 || fh < 1) return;
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeResource(getResources(), res, o);
        o.inJustDecodeBounds = false;
        o.inPreferredConfig = Bitmap.Config.RGB_565;
        o.inSampleSize = 1;
        while (o.outWidth / (o.inSampleSize * 2) >= fw) o.inSampleSize *= 2;
        try {
            Bitmap b = BitmapFactory.decodeResource(getResources(), res, o);
            if (b == null) return;
            BitmapShader shader = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            Matrix m = new Matrix();
            m.setScale(fw / b.getWidth(), fh / b.getHeight());
            m.postTranslate(frame.left, frame.top);
            shader.setLocalMatrix(m);
            picture.setShader(shader);
        } catch (OutOfMemoryError e) {
            // the words say it too
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        if (picture.getShader() != null) c.drawRoundRect(frame, radius * u, radius * u, picture);
        if (tapX < 0) return;
        // Down in 600 ms (a long press 1200), up in 400, over and over; still on a slow phone.
        int down = hold ? 1200 : 600;
        boolean still = Palette.slowPhone(getContext());
        long t = still ? 0 : SystemClock.uptimeMillis() % (down + 400);
        float pulse = ease.getInterpolation(t < down ? (float) t / down : 1 - (t - down) / 400f);
        boolean above = tapY > 0.7f;
        float x = frame.left + tapX * frame.width(), y = frame.top + tapY * frame.height();

        float r = 22 * u * (hold ? 0.6f + 0.9f * pulse : 1 + 0.3f * pulse);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x40FF3B30);
        c.drawCircle(x, y, r, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(3 * u);
        paint.setColor(RING);
        c.drawCircle(x, y, r - 1.5f * u, paint);
        paint.setStyle(Paint.Style.FILL);

        finger(c, paint, u, x, y + (above ? -2 * u + 6 * u * pulse : 2 * u - 6 * u * pulse), 38, above);

        if (hold) {
            float chip = y + (above ? -78 : 52) * u;
            paint.setColor(RING);
            c.drawRoundRect(new RectF(x - 50 * u, chip, x + 50 * u, chip + 22 * u), 10 * u, 10 * u, paint);
            text(c, "Tsindrio ela", 13, 0xFFFFFFFF, x, chip + 11 * u);
        }
        if (still) return;
        // Only around the finger: an old phone redraws no more than it must.
        int near = Math.round(90 * u);
        postInvalidateDelayed(30, (int) x - near, (int) y - near, (int) x + near, (int) y + near);
    }

    private void text(Canvas c, String s, float size, int color, float x, float middle) {
        paint.setColor(color);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(size * u);
        c.drawText(s, x, middle - (paint.ascent() + paint.descent()) / 2, paint);
    }

    /** The fingertip at (x, tip): the emoji, or a drawn hand on phones that have none (before Android 4.4). */
    static void finger(Canvas c, Paint paint, float u, float x, float tip, float size, boolean above) {
        if (Build.VERSION.SDK_INT >= 19) {
            paint.setColor(0xFF000000);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(size * u);
            c.drawText(above ? "\uD83D\uDC47" : "\uD83D\uDC46", x, tip + (above ? -0.6f : 0.6f) * size * u
                    - (paint.ascent() + paint.descent()) / 2, paint);
            return;
        }
        c.save();
        c.translate(x, tip);
        float k = u * size / 38;
        c.scale(k, above ? -k : k);
        // Outline first, then the same shapes a little smaller in yellow.
        for (int pass = 0; pass < 2; pass++) {
            float in = pass * 1.5f;
            paint.setColor(pass == 0 ? 0xFF8A5A00 : 0xFFFFCC4D);
            c.drawRoundRect(new RectF(-5 + in, in, 5 - in, 30), 5, 5, paint);
            c.drawRoundRect(new RectF(-9 + in, 19 + in, 18 - in, 42 - in), 7, 7, paint);
        }
        c.restore();
    }
}
