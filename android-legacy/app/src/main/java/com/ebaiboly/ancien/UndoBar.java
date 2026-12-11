package com.ebaiboly.ancien;

import android.os.Handler;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * UndoBar.tsx: after a note is deleted, a dark bar for 5 s with "Averina"
 * (accentGold) that brings it back. One at a time per screen.
 */
final class UndoBar {
    private static final long SHOWN_MS = 5000;
    private final FrameLayout root;
    private final Handler handler = new Handler();
    private View bar;
    private final Runnable hide = new Runnable() {
        public void run() {
            dismiss();
        }
    };

    UndoBar(FrameLayout root) {
        this.root = root;
    }

    /** bottomDp: from the bottom of the screen (16, or 16 + 72 above the reader's pill). */
    void show(String message, int bottomDp, final Runnable undo) {
        dismiss();
        android.content.Context c = root.getContext();
        LinearLayout b = new LinearLayout(c);
        b.setGravity(Gravity.CENTER_VERTICAL);
        b.setBackgroundDrawable(Ui.rounded(c, 0xFF323232, 10, 0));
        if (android.os.Build.VERSION.SDK_INT >= 21) b.setElevation(Ui.dp(c, 6)); // elevation 6, as the RN bar
        b.setMinimumHeight(Ui.dp(c, 48));
        b.setPadding(Ui.dp(c, 16), 0, Ui.dp(c, 8), 0);
        b.setClickable(true);
        b.addView(Ui.text(c, message, 14, 0xFFFFFFFF, false),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView action = Ui.centered(c, "Averina", 14, 0xFFFFD60A, true);
        action.setPadding(Ui.dp(c, 12), Ui.dp(c, 12), Ui.dp(c, 12), Ui.dp(c, 12));
        Ui.dimWhenPressed(action);
        action.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                dismiss();
                undo.run();
            }
        });
        b.addView(action);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        lp.leftMargin = lp.rightMargin = Ui.dp(c, 16);
        lp.bottomMargin = Ui.dp(c, bottomDp);
        root.addView(b, lp);
        bar = b;
        handler.postDelayed(hide, SHOWN_MS);
    }

    void dismiss() {
        handler.removeCallbacks(hide);
        if (bar != null) root.removeView(bar);
        bar = null;
    }
}
