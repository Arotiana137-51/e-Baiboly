package com.ebaiboly.ancien;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.TextView;

/** Small view helpers shared by the screens (no AndroidX, API 4 only). */
final class Ui {
    static int dp(Context c, float dp) {
        return (int) (dp * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    /** Rounded fill with an optional border, like the RN pills and cards. */
    static GradientDrawable rounded(Context c, int fill, float radiusDp, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(c, radiusDp));
        if (stroke != 0) d.setStroke(dp(c, 1), stroke);
        return d;
    }

    static TextView text(Context c, CharSequence s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    static TextView centered(Context c, CharSequence s, float sp, int color, boolean bold) {
        TextView t = text(c, s, sp, color, bold);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    /** Sets the line height to lineHeightDp, as RN lineHeight does (text size must be set first). */
    static void lineHeight(TextView t, float lineHeightDp) {
        int natural = t.getPaint().getFontMetricsInt(null);
        t.setLineSpacing(dp(t.getContext(), lineHeightDp) - natural, 1f);
    }

    /** responsive.ts scale(n) (width) and verticalScale(n) (height) on Android. */
    static int scale(Context c, float n, boolean vertical) {
        float v = n * (vertical ? screenDp(c, false) / 812f : screenDp(c, true) / 375f);
        return Math.round(Math.max(0.85f * n, Math.min(1.25f * n, v)));
    }

    /**
     * ThemeContext.tsx 8.1: in dark mode a warm veil rgba(255,200,120,0.05)
     * covers the whole app (it doesn't take touches). Add it last.
     */
    static void blueLightVeil(android.widget.FrameLayout root, Palette p) {
        if (!p.dark) return;
        android.view.View veil = new android.view.View(root.getContext());
        veil.setBackgroundColor(0x0DFFC878);
        root.addView(veil, new android.widget.FrameLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.FILL_PARENT, android.view.ViewGroup.LayoutParams.FILL_PARENT));
    }

    /** jesusName.ts: Jesosy or Jesoa, as the user chose, as a whole word in any casing. */
    private static final java.util.regex.Pattern JESUS =
            java.util.regex.Pattern.compile("(?<![A-Za-z0-9_])(Jesosy|Jesoa)(?![A-Za-z0-9_])",
                    java.util.regex.Pattern.CASE_INSENSITIVE);

    static String jesusName(String text, boolean jesoa) {
        if (text == null) return null;
        return JESUS.matcher(text).replaceAll(jesoa ? "Jesoa" : "Jesosy");
    }

    /** Width or height of the screen in dp. */
    static float screenDp(Context c, boolean width) {
        android.util.DisplayMetrics m = c.getResources().getDisplayMetrics();
        return (width ? m.widthPixels : m.heightPixels) / m.density;
    }

    /** Raises text by a number of pixels, like the RN verse number's translateY. */
    static final class Raise extends android.text.style.MetricAffectingSpan {
        private final int px;

        Raise(int px) {
            this.px = px;
        }

        @Override
        public void updateDrawState(android.text.TextPaint tp) {
            tp.baselineShift -= px;
        }

        @Override
        public void updateMeasureState(android.text.TextPaint tp) {
            tp.baselineShift -= px;
        }
    }

    private Ui() {}
}
