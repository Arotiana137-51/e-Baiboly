package com.ebaiboly.ancien;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.TranslateAnimation;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * SegmentedToggle.tsx: the bottom bar's look as a row of choices: a
 * translucent pill track (margins 16 / 12 top / 8 bottom, padding 4, border
 * 1) and a navBackground pill sliding under the chosen one in 220 ms.
 */
final class SegmentedToggle {
    interface Listener {
        void onChange(int index);
    }

    final View view;
    private final Activity a;
    private final Palette p;
    private final View pill;
    private final TextView[] labels;
    private final int segment;
    private int shown = -1;

    SegmentedToggle(Activity a, Palette p, String[] options, Listener listener) {
        this(a, p, options, listener, a.getResources().getDisplayMetrics().widthPixels);
    }

    /** In a column of the given width, in px. */
    SegmentedToggle(Activity a, Palette p, String[] options, final Listener listener, int width) {
        this.a = a;
        this.p = p;
        int trackWidth = width - Ui.dp(a, 32);
        FrameLayout frame = new FrameLayout(a);
        frame.setBackgroundDrawable(Ui.rounded(a, Palette.alpha(p.readerBackground, 0.85f), 999,
                Palette.alpha(p.divider, p.dark ? 0.38f : 0.5f)));
        int inner = Ui.dp(a, 4), border = Ui.dp(a, 1), h = Ui.dp(a, 40);
        segment = (trackWidth - 2 * (inner + border)) / options.length;
        pill = new View(a);
        pill.setBackgroundDrawable(Ui.rounded(a, p.navBackground, 999, 0));
        FrameLayout.LayoutParams pl = new FrameLayout.LayoutParams(segment, h);
        pl.setMargins(inner + border, inner + border, 0, inner + border);
        frame.addView(pill, pl);

        LinearLayout track = new LinearLayout(a);
        track.setPadding(inner + border, inner + border, inner + border, inner + border);
        // fontFor(isSmall ? 13 : 15): the moderate scale of that size.
        int base = Ui.screenDp(a, true) <= 360 ? 13 : 15;
        float size = Math.max(12, Math.round(base + (Ui.scale(a, base, false) - base) * 0.5f));
        labels = new TextView[options.length];
        for (int i = 0; i < options.length; i++) {
            final int index = i;
            TextView t = Ui.centered(a, options[i], size, p.textPrimary, true);
            t.setSingleLine(true);
            t.setPadding(Ui.dp(a, 8), 0, Ui.dp(a, 8), 0);
            t.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    listener.onChange(index);
                }
            });
            labels[i] = t;
            track.addView(t, new LinearLayout.LayoutParams(0, h, 1));
        }
        frame.addView(track, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout wrap = new LinearLayout(a);
        wrap.setPadding(Ui.dp(a, 16), Ui.dp(a, 12), Ui.dp(a, 16), Ui.dp(a, 8));
        wrap.addView(frame, new LinearLayout.LayoutParams(trackWidth, ViewGroup.LayoutParams.WRAP_CONTENT));
        view = wrap;
    }

    /** Moves the pill under option index (no slide the first time). */
    void select(int index) {
        if (index == shown) return;
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) pill.getLayoutParams();
        int from = lp.leftMargin, to = Ui.dp(a, 5) + index * segment;
        lp.leftMargin = to;
        pill.setLayoutParams(lp);
        if (shown >= 0) {
            TranslateAnimation slide = new TranslateAnimation(from - to, 0, 0, 0);
            slide.setDuration(220);
            slide.setInterpolator(new DecelerateInterpolator(1.5f));
            pill.startAnimation(slide);
        }
        shown = index;
        for (int i = 0; i < labels.length; i++) labels[i].setTextColor(i == index ? 0xFFFFFFFF : p.textPrimary);
    }
}
