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
    }

    static void show(final Activity a, final Host host, View anchor) {
        final Palette p = Palette.of(a);
        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(a, 12);
        card.setPadding(pad, pad, pad, pad);
        card.setBackgroundDrawable(Ui.rounded(a, p.backgroundSecondary, 16, p.divider));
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

        LinearLayout controls = new LinearLayout(a);
        controls.setGravity(Gravity.CENTER_VERTICAL);
        controls.addView(control(a, p, "A−", new View.OnClickListener() {
            public void onClick(View v) {
                host.changeFontScale(-0.1f);
            }
        }));
        controls.addView(control(a, p, "A+", new View.OnClickListener() {
            public void onClick(View v) {
                host.changeFontScale(0.1f);
            }
        }));
        controls.addView(control(a, p, p.dark ? "Mazava" : "Maizina", new View.OnClickListener() {
            public void onClick(View v) {
                popup.dismiss();
                host.toggleDark();
            }
        }));
        card.addView(controls);

        TextView about = Ui.text(a, "Mombamomba", 15, p.textSecondary, false);
        int v = Ui.dp(a, 12);
        about.setPadding(v, v, v, v);
        comingSoon(a, popup, about);
        card.addView(about);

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
