package com.ebaiboly.ancien;

import android.app.Activity;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * CustomBottomNav.tsx (spec section 2): a translucent pill track floating at
 * the bottom, Baiboly / Fihirana, the active segment on navBackground. Shared
 * by the home screen and the Bible selection, which it stays visible over.
 */
final class BottomNav {
    interface Listener {
        void onMode(boolean hymns);
    }

    final View view;
    private final Palette p;
    private final TextView bible, hymns;
    private final Activity a;
    private final View pill, frame;
    private final int trackWidth;
    private int shown = -1;

    BottomNav(Activity a, Palette p, final Listener listener) {
        this.a = a;
        this.p = p;
        FrameLayout wrap = new FrameLayout(a);
        wrap.setPadding(Ui.dp(a, 16), Ui.dp(a, 8), Ui.dp(a, 16), Ui.dp(a, 12));

        trackWidth = Math.min(a.getResources().getDisplayMetrics().widthPixels - Ui.dp(a, 32), Ui.dp(a, 380));
        FrameLayout frame = new FrameLayout(a);
        frame.setBackgroundDrawable(Ui.rounded(a, Palette.alpha(p.readerBackground, 0.85f), 999,
                Palette.alpha(p.divider, p.dark ? 0.38f : 0.5f)));
        // segmentedTrack elevation 7; no shadows before Android 5.0.
        if (android.os.Build.VERSION.SDK_INT >= 21) {
            frame.setElevation(Ui.dp(a, 7));
            // A see-through background with a border gives no outline, hence no shadow.
            frame.setOutlineProvider(new android.view.ViewOutlineProvider() {
                @Override
                public void getOutline(View v, android.graphics.Outline o) {
                    o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), v.getHeight() / 2f);
                    o.setAlpha(1f);
                }
            });
        }
        int inner = Ui.dp(a, 4);
        int h = Ui.dp(a, Math.max(38, Ui.scale(a, 42, true)));
        // The active pill: absolute, top / bottom / left 4, width (track - 10) / 2.
        pill = new View(a);
        pill.setBackgroundDrawable(Ui.rounded(a, p.navBackground, 999, 0));
        FrameLayout.LayoutParams pl = new FrameLayout.LayoutParams((trackWidth - Ui.dp(a, 10)) / 2, h);
        pl.setMargins(inner, inner, 0, inner);
        frame.addView(pill, pl);
        LinearLayout track = new LinearLayout(a);
        track.setPadding(inner, inner, inner, inner);

        boolean small = Ui.screenDp(a, true) <= 360;
        bible = Ui.centered(a, "Baiboly", small ? 14 : 16, p.textPrimary, true);
        hymns = Ui.centered(a, "Fihirana", small ? 14 : 16, p.textPrimary, true);
        bible.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                listener.onMode(false);
            }
        });
        hymns.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                listener.onMode(true);
            }
        });
        this.frame = frame;
        track.addView(bible, new LinearLayout.LayoutParams(0, h, 1));
        track.addView(hymns, new LinearLayout.LayoutParams(0, h, 1));

        frame.addView(track, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(trackWidth,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL);
        wrap.addView(frame, lp);
        view = wrap;
    }

    /** The reader's own switch is the one the tutorials light (the Bible selector has one too). */
    void lightForTour() {
        Tour.target("bottomNav", frame);
        Tour.target("bottomNavBibleTab", bible);
        Tour.target("bottomNavHymnTab", hymns);
    }

    /** Slides the pill under the active label: 220 ms, ease out; no slide the first time. */
    void paint(boolean hymnMode) {
        int index = hymnMode ? 1 : 0;
        if (index == shown) return;
        int segment = (trackWidth - Ui.dp(a, 8)) / 2;
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) pill.getLayoutParams();
        int from = lp.leftMargin, to = Ui.dp(a, 4) + index * segment;
        lp.leftMargin = to;
        pill.setLayoutParams(lp);
        if (shown >= 0) {
            android.view.animation.TranslateAnimation slide =
                    new android.view.animation.TranslateAnimation(from - to, 0, 0, 0);
            slide.setDuration(220);
            slide.setInterpolator(new android.view.animation.DecelerateInterpolator(1.5f));
            pill.startAnimation(slide);
        }
        shown = index;
        TextView on = hymnMode ? hymns : bible, off = hymnMode ? bible : hymns;
        on.setTextColor(0xFFFFFFFF);
        off.setTextColor(p.textPrimary);
    }

    /** Lays the pill over the bottom of a FrameLayout. */
    FrameLayout.LayoutParams params() {
        return new FrameLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
    }
}
