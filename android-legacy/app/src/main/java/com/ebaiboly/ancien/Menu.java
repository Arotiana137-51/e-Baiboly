package com.ebaiboly.ancien;

import android.app.Activity;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/**
 * HamburgerMenuPopover.tsx: four tiles (favorites, history, notes, colors),
 * the full-width rows, the text size and theme controls, and About. Entries
 * whose screen the Ancien app doesn't have yet say so (docs/legacy-parity.md).
 */
final class Menu {
    interface Host {
        void changeFontScale(float delta);

        void toggleDark();

        float fontScale();
    }

    /** menuAccent: navBackground, lightened toward white in dark mode (55 / 45 / 30 % by luminance). */
    static int menuAccent(Palette p, int base) {
        if (!p.dark) return base;
        double l = luminance(base);
        float t = l < 0.05 ? 0.55f : l < 0.12 ? 0.45f : 0.30f;
        int r = android.graphics.Color.red(base), g = android.graphics.Color.green(base), b = android.graphics.Color.blue(base);
        return android.graphics.Color.rgb(Math.round(r + (255 - r) * t), Math.round(g + (255 - g) * t),
                Math.round(b + (255 - b) * t));
    }

    private static double luminance(int c) {
        double[] ch = {android.graphics.Color.red(c) / 255.0, android.graphics.Color.green(c) / 255.0,
                android.graphics.Color.blue(c) / 255.0};
        for (int i = 0; i < 3; i++) {
            ch[i] = ch[i] <= 0.03928 ? ch[i] / 12.92 : Math.pow((ch[i] + 0.055) / 1.055, 2.4);
        }
        return 0.2126 * ch[0] + 0.7152 * ch[1] + 0.0722 * ch[2];
    }

    static void show(final Activity a, final Host host, View anchor) {
        final Palette p = Palette.of(a);
        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(a, 12);
        card.setPadding(pad, pad, pad, pad);
        card.setBackgroundDrawable(Ui.rounded(a, p.backgroundSecondary, 10, 0));
        ((android.graphics.drawable.GradientDrawable) card.getBackground()).setStroke(Ui.dp(a, 2), p.divider);
        final int accent = menuAccent(p, p.navBackground);
        final PopupWindow popup = new PopupWindow(a);

        // Same order and labels as the RN menu (strings.ts and the popover).
        String[][] tiles = {{"Ankafizina", "Tsiahy"}, {"Naoty", "Loko"}};
        for (int r = 0; r < tiles.length; r++) {
            LinearLayout row = new LinearLayout(a);
            for (int i = 0; i < 2; i++) {
                TextView t = Ui.centered(a, tiles[r][i], 15, p.textPrimary, true);
                t.setBackgroundDrawable(Ui.rounded(a, p.backgroundPrimary, 12, p.divider));
                int v = Ui.dp(a, 14);
                t.setPadding(v, v, v, v);
                comingSoon(a, popup, t);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
                lp.setMargins(Ui.dp(a, 4), Ui.dp(a, 4), Ui.dp(a, 4), Ui.dp(a, 4));
                row.addView(t, lp);
            }
            card.addView(row);
        }
        String[] rows = {"Fotoam-pivavahana", "Fanekem-pinoana", "Diksionera", "Widget",
                "Ora famakiana tiana", "Toro-lalana"};
        for (int i = 0; i < rows.length; i++) {
            TextView t = Ui.text(a, rows[i], 16, p.textPrimary, false);
            int h = Ui.dp(a, 12), v = Ui.dp(a, 12);
            t.setPadding(h, v, h, v);
            comingSoon(a, popup, t);
            card.addView(t);
        }

        // Text size pill (5.2): A+ | 110% | A-, on navBackground. In the RN app it
        // sits in the top bar beside the hamburger; here it heads the menu.
        LinearLayout pill = new LinearLayout(a);
        pill.setBackgroundDrawable(Ui.rounded(a, p.navBackground, 999, 0x2EFFFFFF));
        final TextView value = Ui.centered(a, "", 14, p.textPrimary, true);
        value.setBackgroundColor(p.readerBackground);
        pill.addView(sizeButton(a, "A+", host, 0.1f, value), new LinearLayout.LayoutParams(Ui.dp(a, 56), Ui.dp(a, 50)));
        pill.addView(separator(a), new LinearLayout.LayoutParams(1, Ui.dp(a, 50)));
        pill.addView(value, new LinearLayout.LayoutParams(Ui.dp(a, 64), Ui.dp(a, 50)));
        pill.addView(separator(a), new LinearLayout.LayoutParams(1, Ui.dp(a, 50)));
        pill.addView(sizeButton(a, "A-", host, -0.1f, value), new LinearLayout.LayoutParams(Ui.dp(a, 56), Ui.dp(a, 50)));
        showPercent(value, host);
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pl.gravity = Gravity.CENTER_HORIZONTAL;
        pl.topMargin = Ui.dp(a, 8);
        card.addView(pill, pl);

        // Theme toggle and the round "?" (About; "Mombamomba" is only its label for screen readers).
        LinearLayout controls = new LinearLayout(a);
        controls.setGravity(Gravity.CENTER_VERTICAL);
        int cv = Ui.dp(a, 10), ch = Ui.dp(a, 18);
        controls.setPadding(ch, cv, ch, cv);
        TextView theme = control(a, p, p.dark ? "Mazava" : "Maizina", new View.OnClickListener() {
            public void onClick(View v) {
                popup.dismiss();
                host.toggleDark();
            }
        });
        controls.addView(theme);
        controls.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1));
        TextView about = Ui.centered(a, "?", 20, accent, true);
        android.graphics.drawable.GradientDrawable ring = Ui.rounded(a, 0, 18, 0);
        ring.setStroke(Ui.dp(a, 2), accent);
        about.setBackgroundDrawable(ring);
        about.setContentDescription("Mombamomba");
        comingSoon(a, popup, about);
        controls.addView(about, new LinearLayout.LayoutParams(Ui.dp(a, 36), Ui.dp(a, 36)));
        View rule = new View(a);
        rule.setBackgroundColor(p.divider);
        card.addView(rule, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 1));
        card.addView(controls);

        ScrollView scroll = new ScrollView(a);
        scroll.addView(card);
        popup.setContentView(scroll);
        popup.setWidth(Math.min(a.getResources().getDisplayMetrics().widthPixels - Ui.dp(a, 24), Ui.dp(a, 320)));
        popup.setHeight(ViewGroup.LayoutParams.WRAP_CONTENT);
        popup.setFocusable(true);
        popup.setOutsideTouchable(true);
        popup.setBackgroundDrawable(new ColorDrawable(0));
        popup.showAsDropDown(anchor, -Ui.dp(a, 12), 0);
    }

    private static TextView sizeButton(Activity a, String label, final Host host, final float delta,
                                       final TextView value) {
        TextView t = Ui.centered(a, label, 18, 0xFFFFFFFF, true);
        t.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                host.changeFontScale(delta); // the menu stays open, as in the RN app
                showPercent(value, host);
            }
        });
        return t;
    }

    private static void showPercent(TextView value, Host host) {
        value.setText(Math.round(host.fontScale() * 100) + "%");
    }

    private static View separator(Activity a) {
        View v = new View(a);
        v.setBackgroundColor(0x2EFFFFFF);
        return v;
    }

    private static TextView control(Activity a, Palette p, String label, View.OnClickListener click) {
        TextView t = Ui.centered(a, label, 16, p.textPrimary, true);
        t.setBackgroundDrawable(Ui.rounded(a, p.backgroundPrimary, 999, p.divider));
        int h = Ui.dp(a, 14), v = Ui.dp(a, 8);
        t.setPadding(h, v, h, v);
        t.setOnClickListener(click);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(Ui.dp(a, 4), Ui.dp(a, 8), Ui.dp(a, 4), Ui.dp(a, 4));
        t.setLayoutParams(lp);
        return t;
    }

    private static void comingSoon(final Activity a, final PopupWindow popup, View v) {
        v.setOnClickListener(new View.OnClickListener() {
            public void onClick(View view) {
                popup.dismiss();
                Toast.makeText(a, "Ho avy tsy ho ela amin'ity version ity.", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private Menu() {}
}
