package com.ebaiboly.ancien;

import android.app.Activity;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * useEarthTheme and EarthSteps: the calm sand-and-paper palette of Teny ho
 * anao and the widget's screens (only the accent follows the theme), their
 * header on the sand ground, the Pill and the StepFooter.
 */
final class Earth {
    final Context c;
    final boolean dark;
    final int ground, card, quote, chip, ink, muted, line, edge, accent, onAccent, accentText, accentTint;

    Earth(Context c) {
        this.c = c;
        Palette p = Palette.of(c);
        dark = p.dark;
        int color = p.accent;
        if (dark) {
            ground = 0xFF1E1A16; card = 0xFF2A241F; quote = 0xFF332C25; chip = 0xFF3A3129;
            ink = 0xFFEDE4D8; muted = 0xFFB5A898; line = 0xFF3E352D; edge = 0xFF5A4E43;
        } else {
            ground = 0xFFF3ECE2; card = 0xFFFBF7F1; quote = 0xFFF1E8DC; chip = 0xFFEADFD1;
            ink = 0xFF2E2924; muted = 0xFF6B5F53; line = 0xFFE7DCCD; edge = 0xFFD2C2AE;
        }
        // Checked on the chip, the surface closest to the text's own tone.
        accentText = ColorMath.readableAccent(color, chip);
        int[] fill = ColorMath.accentFill(dark ? accentText : color);
        accent = fill[0];
        onAccent = fill[1];
        accentTint = ColorMath.mixHex(card, color, dark ? 0.2f : 0.12f);
    }

    /** The side padding of the 560 dp column these screens keep on tablets and sideways phones, in px. */
    int side(int dp) {
        return Ui.dp(c, dp + Math.max(0, (Ui.screenDp(c, true) - 560) / 2));
    }

    /** A calm header on the sand ground, for these screens only: the back arrow and the title in ink. */
    View header(final Activity a, String title) {
        LinearLayout bar = new LinearLayout(c);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(ground);
        TextView back = Ui.centered(c, "←", 24, ink, false);
        back.setContentDescription("Hiverina");
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                a.finish();
            }
        });
        bar.addView(back, new LinearLayout.LayoutParams(Ui.dp(c, 56), Ui.dp(c, 56)));
        bar.addView(Ui.text(c, title, 18, ink, true));
        if (Build.VERSION.SDK_INT >= 21) {
            a.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
            a.getWindow().setStatusBarColor(ground);
            if (Build.VERSION.SDK_INT >= 23 && !dark) {
                a.getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
            }
        }
        return bar;
    }

    /** Pill: the step's action filled, the others outlined ("quiet" for the one that changes nothing). */
    View pill(String label, String kind, final Runnable run) {
        boolean filled = kind.equals("filled");
        int color = filled ? onAccent : kind.equals("outline") ? accentText : ink;
        TextView b = Ui.centered(c, label, 17, color, true);
        b.setMinHeight(Ui.dp(c, 54));
        b.setPadding(Ui.dp(c, 20), Ui.dp(c, 12), Ui.dp(c, 20), Ui.dp(c, 12));
        b.setBackgroundDrawable(filled ? Ui.rounded(c, accent, 27, 0)
                : framed(0, kind.equals("outline") ? accentText : edge, 1.5f, 27));
        Ui.dimWhenPressed(b);
        b.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                run.run();
            }
        });
        return b;
    }

    /** StepFooter: the step dots, the next step as a wide pill, the quiet way back as text under it. */
    View footer(int[] dots, String next, Runnable onNext, String back, final Runnable onBack) {
        LinearLayout f = new LinearLayout(c);
        f.setOrientation(LinearLayout.VERTICAL);
        f.setBackgroundColor(ground);
        f.setPadding(side(24), Ui.dp(c, 14), side(24), Ui.dp(c, 12));
        LinearLayout row = new LinearLayout(c);
        row.setGravity(Gravity.CENTER);
        for (int i = 0; i < dots[0]; i++) {
            View d = new View(c);
            d.setBackgroundDrawable(Ui.rounded(c, i == dots[1] ? accentText : edge, 3, 0));
            LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(Ui.dp(c, i == dots[1] ? 20 : 6), Ui.dp(c, 6));
            if (i > 0) dl.leftMargin = Ui.dp(c, 8);
            row.addView(d, dl);
        }
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        rl.bottomMargin = Ui.dp(c, 12);
        f.addView(row, rl);
        f.addView(pill(next, "filled", onNext));
        TextView b = Ui.centered(c, back, 16, muted, true);
        b.setMinHeight(Ui.dp(c, 48));
        b.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                onBack.run();
            }
        });
        f.addView(b);
        return f;
    }

    /** A rounded fill with a border (width in dp). */
    GradientDrawable framed(int fill, int border, float width, float radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(Ui.dp(c, radius));
        d.setStroke(Ui.dp(c, width), border);
        return d;
    }
}
