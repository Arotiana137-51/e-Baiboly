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

    BottomNav(Activity a, Palette p, final Listener listener) {
        this.a = a;
        this.p = p;
        FrameLayout wrap = new FrameLayout(a);
        wrap.setPadding(Ui.dp(a, 16), Ui.dp(a, 8), Ui.dp(a, 16), Ui.dp(a, 12));

        LinearLayout track = new LinearLayout(a);
        track.setBackgroundDrawable(Ui.rounded(a, Palette.alpha(p.readerBackground, 0.85f), 999,
                Palette.alpha(p.divider, p.dark ? 0.38f : 0.5f)));
        int inner = Ui.dp(a, 4);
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
        int h = Ui.dp(a, Math.max(38, Ui.scale(a, 42, true)));
        track.addView(bible, new LinearLayout.LayoutParams(0, h, 1));
        track.addView(hymns, new LinearLayout.LayoutParams(0, h, 1));

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                Math.min(a.getResources().getDisplayMetrics().widthPixels - Ui.dp(a, 32), Ui.dp(a, 380)),
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL);
        wrap.addView(track, lp);
        view = wrap;
    }

    void paint(boolean hymnMode) {
        TextView on = hymnMode ? hymns : bible, off = hymnMode ? bible : hymns;
        on.setBackgroundDrawable(Ui.rounded(a, p.navBackground, 999, 0));
        on.setTextColor(0xFFFFFFFF);
        off.setBackgroundDrawable(null);
        off.setTextColor(p.textPrimary);
    }

    /** Lays the pill over the bottom of a FrameLayout. */
    FrameLayout.LayoutParams params() {
        return new FrameLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
    }
}
