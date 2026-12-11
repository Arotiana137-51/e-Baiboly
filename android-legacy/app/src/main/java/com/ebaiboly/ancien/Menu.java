package com.ebaiboly.ancien;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * HamburgerMenuPopover.tsx (docs/legacy-ui-spec.md section 5): over a light
 * veil, a caret and a card under the hamburger with four tiles, three groups
 * of rows, the Jesosy / Jesoa switch, the light / dark toggle and the round
 * "?"; the A+ / % / A- pill sits in the top bar beside the hamburger. Entries
 * whose screen the Ancien app doesn't have yet say so (docs/legacy-parity.md).
 */
final class Menu {
    interface Host {
        void changeFontScale(float delta);

        float fontScale();

        void toggleDark();

        boolean jesoa();

        void toggleJesusName();

        void openFavorites();

        void openHistory();

        void openNotes();

        void openCultMode();

        void openDictionary();

        void openMisc();

        void openTenyHoAnao();

        void openReadingReminder();

        void openPersonalization();

        void openAbout();

        void openHelp();
    }

    /** menuAccent: base, lightened toward white in dark mode (55 / 45 / 30 % by luminance). */
    static int menuAccent(Palette p, int base) {
        if (!p.dark) return base;
        double l = luminance(base);
        float t = l < 0.05 ? 0.55f : l < 0.12 ? 0.45f : 0.30f;
        int r = Color.red(base), g = Color.green(base), b = Color.blue(base);
        return Color.rgb(Math.round(r + (255 - r) * t), Math.round(g + (255 - g) * t), Math.round(b + (255 - b) * t));
    }

    private static double luminance(int c) {
        double[] ch = {Color.red(c) / 255.0, Color.green(c) / 255.0, Color.blue(c) / 255.0};
        for (int i = 0; i < 3; i++) {
            ch[i] = ch[i] <= 0.03928 ? ch[i] / 12.92 : Math.pow((ch[i] + 0.055) / 1.055, 2.4);
        }
        return 0.2126 * ch[0] + 0.7152 * ch[1] + 0.0722 * ch[2];
    }

    /** anchor = the hamburger; its bar gives the pill's and the menu's tops. */
    static void show(final Activity a, final Host host, View anchor, boolean animated) {
        final Palette p = Palette.of(a);
        final int accent = menuAccent(p, p.navBackground);
        final PopupWindow popup = new PopupWindow(a);

        FrameLayout veil = new FrameLayout(a);
        veil.setBackgroundColor(0x2E000000); // rgba(0,0,0,0.18)
        veil.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                popup.dismiss();
            }
        });

        View bar = (View) anchor.getParent();
        int[] at = new int[2];
        // From Android 11 a popup is laid out under the status bar unless it is laid
        // out in the screen; then it covers the bar, as the RN modal, in screen coordinates.
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            popup.setIsLaidOutInScreen(true);
            bar.getLocationOnScreen(at);
        } else {
            bar.getLocationInWindow(at);
        }
        int barTop = at[1], barBottom = at[1] + bar.getHeight();
        // Without the navigation bar, which the window may run under.
        android.graphics.Rect visible = new android.graphics.Rect();
        a.getWindow().getDecorView().getWindowVisibleDisplayFrame(visible);
        int screenH = Math.min(visible.bottom, a.getWindow().getDecorView().getHeight());

        // 5.2: the text size pill sits in the top bar: top = bar top + 6, right 56.
        veil.addView(fontPill(a, p, host), position(barTop + Ui.dp(a, 6), Ui.dp(a, 56)));

        LinearLayout block = new LinearLayout(a);
        block.setOrientation(LinearLayout.VERTICAL);
        block.setClickable(true);
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(Ui.dp(a, 20), Ui.dp(a, 12));
        cl.gravity = Gravity.RIGHT;
        cl.rightMargin = Ui.dp(a, 12);
        block.addView(new Caret(a, p.backgroundSecondary), cl);

        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable frame = Ui.rounded(a, p.backgroundSecondary, 10, 0);
        frame.setStroke(Ui.dp(a, 2), p.divider);
        card.setBackgroundDrawable(frame);
        int border = Ui.dp(a, 2);
        card.setPadding(border, border, border, border);
        fill(a, p, host, popup, card, accent);

        int width = Ui.dp(a, Ui.scale(a, 260, false));
        int top = barBottom - Ui.dp(a, 12);
        int maxH = screenH - top - Ui.dp(a, 12) - Ui.dp(a, 24);
        final ScrollView scroll = new ScrollView(a);
        scroll.addView(card);
        card.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        block.addView(scroll, new LinearLayout.LayoutParams(width, Math.min(card.getMeasuredHeight(), maxH)));
        veil.addView(block, position(top, Ui.dp(a, 12)));

        popup.setContentView(veil);
        popup.setWidth(ViewGroup.LayoutParams.FILL_PARENT);
        popup.setHeight(ViewGroup.LayoutParams.FILL_PARENT);
        popup.setFocusable(true);
        popup.setBackgroundDrawable(new ColorDrawable(0));
        final Icons.Hamburger burger = anchor instanceof Icons.Hamburger ? (Icons.Hamburger) anchor : null;
        if (burger != null) burger.setOpen(true);
        final FrameLayout root = veil;
        popup.setOnDismissListener(new PopupWindow.OnDismissListener() {
            public void onDismiss() {
                if (burger != null) burger.setOpen(false);
                Tour.leave(root);
            }
        });
        if (animated) {
            appear(block);
            appear(veil.getChildAt(0));
        } else {
            // Opened again by the light / dark switch, which is at its end.
            scroll.post(new Runnable() {
                public void run() {
                    scroll.scrollTo(0, scroll.getChildAt(0).getHeight());
                }
            });
        }
        popup.showAtLocation(anchor, Gravity.TOP | Gravity.LEFT, 0, 0);
        Tour.enter(root, "modal");
        Tour.notify(a, "menuOpened");
    }

    /** 5.1: opacity 0 to 1 in 140 ms, scale 0.96 to 1 with a light spring. */
    private static void appear(View v) {
        if (Palette.slowPhone(v.getContext())) return;
        android.view.animation.AnimationSet set = new android.view.animation.AnimationSet(false);
        android.view.animation.AlphaAnimation fade = new android.view.animation.AlphaAnimation(0, 1);
        fade.setDuration(140);
        android.view.animation.ScaleAnimation grow = new android.view.animation.ScaleAnimation(0.96f, 1, 0.96f, 1,
                android.view.animation.Animation.RELATIVE_TO_SELF, 1f,
                android.view.animation.Animation.RELATIVE_TO_SELF, 0f);
        grow.setDuration(260);
        grow.setInterpolator(new android.view.animation.OvershootInterpolator(1.2f));
        set.addAnimation(fade);
        set.addAnimation(grow);
        v.startAnimation(set);
    }

    private static FrameLayout.LayoutParams position(int top, int right) {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.RIGHT);
        lp.topMargin = top;
        lp.rightMargin = right;
        return lp;
    }

    private static LinearLayout.LayoutParams wrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private static void fill(final Activity a, Palette p, final Host host, final PopupWindow popup,
                             LinearLayout card, int accent) {
        int ten = Ui.dp(a, 10);

        // 1. Tiles two by two, 48.5 % wide.
        String[][] tiles = {{MenuIcons.HEART, "Ankafizina"}, {MenuIcons.HISTORY, "Tsiahy"},
                {MenuIcons.NOTES, "Naoty"}, {MenuIcons.PALETTE, "Loko"}};
        LinearLayout grid = new LinearLayout(a);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setPadding(ten, ten, ten, ten);
        int cell = p.dark ? p.tertiary() : p.backgroundPrimary;
        for (int r = 0; r < 2; r++) {
            LinearLayout row = new LinearLayout(a);
            for (int i = 0; i < 2; i++) {
                String[] t = tiles[r * 2 + i];
                LinearLayout tile = new LinearLayout(a);
                tile.setOrientation(LinearLayout.VERTICAL);
                tile.setGravity(Gravity.CENTER);
                tile.setMinimumHeight(Ui.dp(a, Ui.scale(a, 60, false)));
                tile.setPadding(Ui.dp(a, 4), Ui.dp(a, 8), Ui.dp(a, 4), Ui.dp(a, 8));
                tile.setBackgroundDrawable(Ui.rounded(a, cell, 12, 0));
                tile.addView(new MenuIcons.Icon(a, t[0], accent));
                TextView label = Ui.centered(a, t[1], 12, accent, true);
                label.setSingleLine(true);
                LinearLayout.LayoutParams ll = wrap();
                ll.topMargin = Ui.dp(a, 4);
                tile.addView(label, ll);
                final int index = r * 2 + i;
                tile.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View view) {
                        popup.dismiss();
                        if (index == 0) host.openFavorites();
                        else if (index == 1) host.openHistory();
                        else if (index == 2) host.openNotes();
                        else host.openPersonalization();
                    }
                });
                row.addView(tile, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 48.5f));
                if (i == 0) row.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 3f));
            }
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            if (r > 0) rp.topMargin = Ui.dp(a, 8);
            grid.addView(row, rp);
        }
        card.addView(grid);

        // 2. Rows in three groups, an inset divider before each.
        String[][][] groups = {
                {{MenuIcons.HANDS, "Fotoam-pivavahana"}, {MenuIcons.BOOK, "Fanekem-pinoana"},
                        {MenuIcons.DICTIONARY, "Diksionera"}},
                {{MenuIcons.BUBBLE, "Widget"}, {MenuIcons.BELL, "Ora famakiana tiana"}},
                {{MenuIcons.SIGNPOST, "Toro-lalana"}}};
        for (int g = 0; g < groups.length; g++) {
            LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 1);
            dl.setMargins(Ui.dp(a, 16), Ui.dp(a, 4), Ui.dp(a, 16), Ui.dp(a, 4));
            card.addView(rule(a, p), dl);
            for (int i = 0; i < groups[g].length; i++) {
                LinearLayout row = new LinearLayout(a);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setMinimumHeight(Ui.dp(a, 44));
                row.setPadding(Ui.dp(a, 16), 0, Ui.dp(a, 16), 0);
                row.addView(new MenuIcons.Icon(a, groups[g][i][0], accent));
                TextView label = Ui.text(a, groups[g][i][1], 16, accent, false);
                label.setSingleLine(true);
                LinearLayout.LayoutParams ll = wrap();
                ll.leftMargin = Ui.dp(a, 14);
                row.addView(label, ll);
                if (MenuIcons.HANDS.equals(groups[g][i][0])) {
                    // HamburgerMenuPopover 'cultMode': the Fotoam-pivavahana screen.
                    row.setOnClickListener(new View.OnClickListener() {
                        public void onClick(View view) {
                            popup.dismiss();
                            host.openCultMode();
                        }
                    });
                    Tour.target("cultMenuItem", row);
                } else if (MenuIcons.BOOK.equals(groups[g][i][0])) {
                    // 'misc': Fanekem-pinoana, the creeds.
                    row.setOnClickListener(new View.OnClickListener() {
                        public void onClick(View view) {
                            popup.dismiss();
                            host.openMisc();
                        }
                    });
                } else if (MenuIcons.DICTIONARY.equals(groups[g][i][0])) {
                    // 'dictionary': Diksionera amin'ny Baiboly.
                    row.setOnClickListener(new View.OnClickListener() {
                        public void onClick(View view) {
                            popup.dismiss();
                            host.openDictionary();
                        }
                    });
                } else if (MenuIcons.BUBBLE.equals(groups[g][i][0])) {
                    // 'widget': Teny ho anao.
                    row.setOnClickListener(new View.OnClickListener() {
                        public void onClick(View view) {
                            popup.dismiss();
                            host.openTenyHoAnao();
                        }
                    });
                } else if (MenuIcons.BELL.equals(groups[g][i][0])) {
                    // 'reminder': Ora famakiana tiana.
                    row.setOnClickListener(new View.OnClickListener() {
                        public void onClick(View view) {
                            popup.dismiss();
                            host.openReadingReminder();
                        }
                    });
                } else {
                    // 'help': Toro-lalana.
                    row.setOnClickListener(new View.OnClickListener() {
                        public void onClick(View view) {
                            popup.dismiss();
                            host.openHelp();
                        }
                    });
                }
                card.addView(row);
            }
        }
        card.addView(rule(a, p), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 1));

        // 4. Name of the Lord: Jesosy / Jesoa; a tap anywhere on the switch flips it.
        LinearLayout lord = new LinearLayout(a);
        lord.setOrientation(LinearLayout.VERTICAL);
        lord.setPadding(Ui.dp(a, 18), ten, Ui.dp(a, 18), ten);
        LinearLayout.LayoutParams hl = wrap();
        hl.bottomMargin = Ui.dp(a, 8);
        lord.addView(Ui.text(a, "Anaran'ny Tompo", 12, p.textSecondary, true), hl);
        final FrameLayout names = new FrameLayout(a);
        GradientDrawable track = Ui.rounded(a, p.tertiary(), 999, 0);
        track.setStroke(1, p.dark ? 0x20FFFFFF : 0x20000000);
        names.setBackgroundDrawable(track);
        int three = Ui.dp(a, 3);
        names.setPadding(three, three, three, three);
        final TextView[] seg = {Ui.centered(a, "Jesosy", 14, accent, true), Ui.centered(a, "Jesoa", 14, accent, true)};
        final int check = menuAccent(p, p.accent);
        final int labels = accent;
        LinearLayout both = new LinearLayout(a);
        final int half = Ui.dp(a, 74);
        for (int i = 0; i < 2; i++) {
            seg[i].setPadding(0, Ui.dp(a, 6), 0, Ui.dp(a, 6));
            both.addView(seg[i], new LinearLayout.LayoutParams(half, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        both.measure(0, 0);
        final View pill = new View(a);
        pill.setBackgroundDrawable(Ui.rounded(a, check, 999, 0));
        FrameLayout.LayoutParams pl = new FrameLayout.LayoutParams(half, both.getMeasuredHeight(), Gravity.TOP | Gravity.LEFT);
        pl.leftMargin = host.jesoa() ? half : 0;
        names.addView(pill, pl);
        names.addView(both);
        paintNames(seg, host.jesoa(), labels);
        names.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                host.toggleJesusName();
                boolean jesoa = host.jesoa();
                paintNames(seg, jesoa, labels);
                FrameLayout.LayoutParams to = (FrameLayout.LayoutParams) pill.getLayoutParams();
                to.leftMargin = jesoa ? half : 0;
                pill.setLayoutParams(to);
                if (Palette.slowPhone(a)) return;
                android.view.animation.TranslateAnimation slide =
                        new android.view.animation.TranslateAnimation(jesoa ? -half : half, 0, 0, 0);
                slide.setDuration(180);
                pill.startAnimation(slide);
            }
        });
        lord.addView(names, wrap());
        card.addView(lord);
        card.addView(rule(a, p), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 1));

        // 6. Light / dark toggle, and "?" (About; "Mombamomba" is only its label for screen readers).
        LinearLayout controls = new LinearLayout(a);
        controls.setGravity(Gravity.CENTER_VERTICAL);
        controls.setPadding(Ui.dp(a, 18), ten, Ui.dp(a, 18), ten);
        final MenuIcons.ThemeToggle theme = new MenuIcons.ThemeToggle(a, p.dark);
        theme.setContentDescription(p.dark ? "Mazava" : "Maizina");
        theme.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                theme.flip(new Runnable() {
                    public void run() {
                        popup.dismiss();
                        host.toggleDark();
                    }
                });
            }
        });
        controls.addView(theme);
        controls.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1));
        TextView about = Ui.centered(a, "?", 20, accent, true);
        GradientDrawable ring = Ui.rounded(a, 0, 18, 0);
        ring.setStroke(Ui.dp(a, 2), accent);
        about.setBackgroundDrawable(ring);
        about.setContentDescription("Mombamomba");
        about.setOnClickListener(new View.OnClickListener() {
            public void onClick(View view) {
                popup.dismiss();
                host.openAbout();
            }
        });
        controls.addView(about, new LinearLayout.LayoutParams(Ui.dp(a, 36), Ui.dp(a, 36)));
        card.addView(controls);
    }

    private static void paintNames(TextView[] seg, boolean jesoa, int labels) {
        for (int i = 0; i < 2; i++) seg[i].setTextColor((i == 1) == jesoa ? 0xFFFFFFFF : labels);
    }

    /** 5.2: A+ | 110% | A- on navBackground; taps don't close the menu. */
    private static View fontPill(Activity a, Palette p, final Host host) {
        LinearLayout pill = new LinearLayout(a);
        pill.setClickable(true);
        pill.setBackgroundDrawable(Ui.rounded(a, p.navBackground, 999, 0x2EFFFFFF));
        final TextView value = Ui.centered(a, "", 14, p.textPrimary, true);
        value.setBackgroundColor(p.readerBackground);
        int h = Ui.dp(a, 50);
        pill.addView(sizeButton(a, "A+", host, 0.1f, value), new LinearLayout.LayoutParams(Ui.dp(a, 56), h));
        pill.addView(separator(a), new LinearLayout.LayoutParams(1, h));
        pill.addView(value, new LinearLayout.LayoutParams(Ui.dp(a, 64), h));
        pill.addView(separator(a), new LinearLayout.LayoutParams(1, h));
        pill.addView(sizeButton(a, "A-", host, -0.1f, value), new LinearLayout.LayoutParams(Ui.dp(a, 56), h));
        showPercent(value, host);
        return pill;
    }

    private static TextView sizeButton(Activity a, String label, final Host host, final float delta,
                                       final TextView value) {
        TextView t = Ui.centered(a, label, 18, 0xFFFFFFFF, true);
        t.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                host.changeFontScale(delta);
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

    private static View rule(Activity a, Palette p) {
        View v = new View(a);
        v.setBackgroundColor(p.divider);
        return v;
    }

    /** The caret: a triangle pointing up, 20 x 12, in the card's color. */
    private static final class Caret extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        Caret(Context c, int color) {
            super(c);
            paint.setColor(color);
        }

        @Override
        protected void onDraw(Canvas c) {
            Path t = new Path();
            t.moveTo(getWidth() / 2f, 0);
            t.lineTo(getWidth(), getHeight());
            t.lineTo(0, getHeight());
            t.close();
            c.drawPath(t, paint);
        }
    }

    private Menu() {}
}
