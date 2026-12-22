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

    /**
     * TEXT_STYLES.heading (Typography.ts): 20, line height 24, letter spacing -0.5.
     * Its weight 600 with fontFamily "Roboto" shows regular in the RN app.
     */
    static TextView heading(Context c, CharSequence s, int color) {
        TextView t = text(c, s, 20, color, false);
        lineHeight(t, 24);
        if (android.os.Build.VERSION.SDK_INT >= 21) t.setLetterSpacing(-0.5f / 20);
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

    /**
     * BibleReaderView.tsx textAlign justify (Android). From Android 8 only (the API).
     * With the simple line breaker: the high-quality one, when justifying, fits a
     * word more by counting on spaces shrunk by up to a third, which the drawing
     * doesn't do; the line then runs past the view and its last letters are cut.
     */
    static void justify(TextView t) {
        if (android.os.Build.VERSION.SDK_INT < 26) return;
        t.setBreakStrategy(android.text.Layout.BREAK_STRATEGY_SIMPLE);
        t.setJustificationMode(android.text.Layout.JUSTIFICATION_MODE_INTER_WORD);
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

    /** jesusName.ts: Jesosy or Jesoa, as the user chose, as a whole word in any casing,
     *  keeping the text's capitals (JESOSY stays JESOSY or becomes JESOA). */
    private static final java.util.regex.Pattern JESUS =
            java.util.regex.Pattern.compile("(?<![A-Za-z0-9_])(Jesosy|Jesoa)(?![A-Za-z0-9_])",
                    java.util.regex.Pattern.CASE_INSENSITIVE);

    static String jesusName(String text, boolean jesoa) {
        if (text == null) return null;
        String name = jesoa ? "Jesoa" : "Jesosy";
        java.util.regex.Matcher m = JESUS.matcher(text);
        StringBuffer out = new StringBuffer();
        while (m.find()) {
            String g = m.group();
            String r = g.equals(g.toUpperCase(java.util.Locale.ENGLISH)) ? name.toUpperCase(java.util.Locale.ENGLISH)
                    : g.equals(g.toLowerCase(java.util.Locale.ENGLISH)) ? name.toLowerCase(java.util.Locale.ENGLISH) : name;
            m.appendReplacement(out, r);
        }
        m.appendTail(out);
        return out.toString();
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

    /** The stack header of a first screen: the title, no way back. */
    static TextView rootHeader(android.app.Activity c, Palette p, String title) {
        statusBar(c, p.navBackground);
        TextView t = text(c, title, 18, 0xFFFFFFFF, true);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(dp(c, 16), 0, dp(c, 16), 0);
        t.setBackgroundColor(p.navBackground);
        t.setLayoutParams(new android.widget.LinearLayout.LayoutParams(android.view.ViewGroup.LayoutParams.FILL_PARENT,
                dp(c, 56)));
        return t;
    }

    /**
     * The RN stack header (RootNavigator headerOptions): 56 dp on navBackground,
     * back arrow, title 18 bold white, an optional view on the right. Back finishes.
     */
    static android.view.View stackHeader(final android.app.Activity a, Palette p, String title,
                                         android.view.View right) {
        android.widget.LinearLayout bar = new android.widget.LinearLayout(a);
        bar.setBackgroundColor(p.navBackground);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        android.view.View back = new Icons.Back(a, 0xFFFFFFFF);
        back.setContentDescription("Hiverina");
        back.setOnClickListener(new android.view.View.OnClickListener() {
            public void onClick(android.view.View v) {
                a.finish();
            }
        });
        bar.addView(back, new android.widget.LinearLayout.LayoutParams(dp(a, 56), dp(a, 56)));
        TextView t = text(a, title, 18, 0xFFFFFFFF, true);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setPadding(dp(a, 16), 0, dp(a, 8), 0);
        bar.addView(t, new android.widget.LinearLayout.LayoutParams(0,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        bar.setTag(t); // the title, for screens that change it
        if (right != null) {
            android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = dp(a, 12);
            bar.addView(right, lp);
        }
        statusBar(a, p.navBackground);
        return bar;
    }

    /** The phone's status bar in the colour under it, its icons dark on a light one (Android 6; before, it stays black). */
    static void statusBar(android.app.Activity a, int color) {
        int sdk = android.os.Build.VERSION.SDK_INT;
        // White icons on the app's own colour whatever it is, as in the RN app: only the pale grounds count as light.
        boolean light = ColorMath.luminance(color) > 0.7;
        if (sdk < 21 || light && sdk < 23) return;
        a.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        a.getWindow().setStatusBarColor(color);
        if (sdk >= 23) {
            a.getWindow().getDecorView().setSystemUiVisibility(light
                    ? android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR : 0);
        }
    }

    /** A rounded fill that turns to pressedFill while touched, like the RN Pressable styles. */
    static android.graphics.drawable.Drawable pressable(Context c, int fill, int pressedFill, float radiusDp) {
        android.graphics.drawable.StateListDrawable d = new android.graphics.drawable.StateListDrawable();
        d.addState(new int[]{android.R.attr.state_pressed}, rounded(c, pressedFill, radiusDp, 0));
        d.addState(new int[0], rounded(c, fill, radiusDp, 0));
        return d;
    }

    /**
     * The RN highlight(): the words of the query in color and bold
     * (Search.highlightRanges, i.e. searchHighlight.ts).
     */
    static CharSequence highlight(String text, String query, boolean wholeWord, int color) {
        if (text == null) return "";
        android.text.SpannableString s = new android.text.SpannableString(text);
        String q = Search.normalizeContent(query);
        if (q.length() == 0) return s;
        for (int[] r : Search.highlightRanges(text, q, wholeWord)) {
            s.setSpan(new android.text.style.ForegroundColorSpan(color), r[0], r[1], 0);
            s.setSpan(new android.text.style.StyleSpan(Typeface.BOLD), r[0], r[1], 0);
        }
        return s;
    }

    /** A view in a box with padding, standing in for margins inside a ListView row. */
    static android.view.View inset(android.view.View v, int l, int t, int r, int b) {
        android.widget.FrameLayout box = new android.widget.FrameLayout(v.getContext());
        Context c = v.getContext();
        box.setPadding(dp(c, l), dp(c, t), dp(c, r), dp(c, b));
        box.addView(v, new android.widget.FrameLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.FILL_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT));
        return box;
    }

    /** RN pressed: {opacity: 0.6}, on every Android (View.setAlpha only exists from 3.0). */
    static void dimWhenPressed(final android.view.View v) {
        v.setOnTouchListener(new android.view.View.OnTouchListener() {
            public boolean onTouch(android.view.View view, android.view.MotionEvent e) {
                int action = e.getAction();
                if (action == android.view.MotionEvent.ACTION_DOWN) {
                    android.view.animation.AlphaAnimation dim = new android.view.animation.AlphaAnimation(0.6f, 0.6f);
                    dim.setDuration(0);
                    dim.setFillAfter(true);
                    view.startAnimation(dim);
                } else if (action == android.view.MotionEvent.ACTION_UP || action == android.view.MotionEvent.ACTION_CANCEL) {
                    view.clearAnimation();
                }
                return false;
            }
        });
    }

    /** A yes / no question, as Alert.alert with a cancel and a destructive button. */
    static void confirm(Context c, String title, String message, String yes, final Runnable onYes) {
        new android.app.AlertDialog.Builder(c).setTitle(title).setMessage(message)
                .setNegativeButton("Ajanony", null)
                .setPositiveButton(yes, new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int which) {
                        onYes.run();
                    }
                }).show();
    }

    private Ui() {}
}
