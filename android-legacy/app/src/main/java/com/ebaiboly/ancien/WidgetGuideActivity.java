package com.ebaiboly.ancien;

import android.app.Activity;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * "Inona ilay widget?" (WidgetGuideScreen.tsx, widgetGuide.android.ts): one
 * page at a time, first what a widget is and does (with the one-tap add where
 * the launcher can do it), then each step with its screenshot.
 *
 * NOTE: the RN app's own screenshots, from a Galaxy on One UI 8. Phones of
 * Android 1.6 to 6 add a widget another way; their pictures and wording are
 * the maintainer's to choose (RELAIS.md).
 */
public class WidgetGuideActivity extends Activity {
    private static final float SCREEN = 720f / 1600;
    private static final String[] WHAT_IT_DOES = {
            "Efajoro kely eo amin'ny \u00E9cran d'accueil-n'ny findainao, eo akaikin'ny kisarin'ireo app.",
            "Miova isan'andro ny andinin-teny, na tsy sokafanao aza ny e-Baiboly, ary tsy mila internet.",
            "Raha tsindrinao ny widget dia manokatra ny app e-Baiboly."};

    private static final class Step {
        final String text, tip;
        final int picture;
        final float x, y;
        final boolean hold;

        Step(String text, int picture, float x, float y, boolean hold, String tip) {
            this.text = text;
            this.picture = picture;
            this.x = x;
            this.y = y;
            this.hold = hold;
            this.tip = tip;
        }
    }

    private static final Step[] STEPS = {
            new Step("Tsindrio ela (long press) ny toerana malalaka eo amin'ny \u00E9cran d'accueil.",
                    R.drawable.widget_guide_1_long_press, 0.5f, 0.45f, true, null),
            new Step("Tsindrio \"Widgets\".", R.drawable.widget_guide_2_widgets, 0.617f, 0.866f, false,
                    "Raha tsy hitanao ny \"Widgets\": tsindrio ela ny kisary e-Baiboly, dia tsindrio \"Widgets\"."),
            new Step("Tsindrio \"Rechercher\", dia soraty \"e-Baiboly\".", R.drawable.widget_guide_3_search, 0.5f, 0.074f,
                    false, null),
            new Step("Tsindrio \"e-Baiboly\".", R.drawable.widget_guide_4_result, 0.31f, 0.153f, false, null),
            new Step("Tsindrio ilay widget.", R.drawable.widget_guide_5_widget, 0.5f, 0.34f, false, null),
            new Step("Tsindrio \"Ajouter\".", R.drawable.widget_guide_6_add, 0.5f, 0.386f, false, null),
            new Step("Raha hanova ny habeny: sintony ny zorony. Avy eo, tsindrio ny toerana malalaka.",
                    R.drawable.widget_guide_7_size, 0.5f, 0.6f, false, null),
            new Step("Vita! Hiseho eo amin'ny \u00E9cran isan'andro ny andinin-teny.", R.drawable.widget_guide_8_done, -1,
                    0, false, null),
            new Step("Raha hanova ny loko na ny soratra: tsindrio ity bokotra ity eo amin'ny widget.",
                    R.drawable.widget_guide_8_done, 0.887f, 0.624f, false, null)};

    private Earth e;
    private FrameLayout body;
    /** Page 0 is "what is a widget"; page n is step n. */
    private int page;

    @Override
    protected void onCreate(Bundle s) {
        super.onCreate(s);
        e = new Earth(this);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(e.ground);
        if (Build.VERSION.SDK_INT >= 14) root.setFitsSystemWindows(true);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.addView(e.header(this, "Widget"));
        body = new FrameLayout(this);
        column.addView(body, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 0, 1));
        root.addView(column);
        Ui.blueLightVeil(root, Palette.of(this));
        setContentView(root);
        render();
    }

    @Override
    public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        render();
    }

    private LinearLayout.LayoutParams under(int bottom) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, bottom);
        return lp;
    }

    private TextView text(String s, float size, int lineHeight, int color, boolean bold) {
        TextView t = Ui.text(this, s, size, color, bold);
        Ui.lineHeight(t, lineHeight);
        return t;
    }

    private void render() {
        body.removeAllViews();
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(e.side(24), Ui.dp(this, 8), e.side(24), Ui.dp(this, 16));
        // The picture gets the room the words leave, so a page only scrolls on a tiny screen.
        LinearLayout.LayoutParams room = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 0, 1);
        room.bottomMargin = Ui.dp(this, 14);
        if (page > 0) {
            // What to do first, where second: the words stay on top.
            Step s = STEPS[page - 1];
            c.addView(text(s.text, 20, 29, e.ink, true), under(14));
            if (s.tip != null) {
                TextView tip = text(s.tip, 15, 22, e.ink, false);
                int pad = Ui.dp(this, 14);
                tip.setPadding(pad, pad, pad, pad);
                tip.setBackgroundDrawable(Ui.rounded(this, e.chip, 16, 0));
                c.addView(tip, under(14));
            }
            c.addView(new GuidePicture(this, s.picture, SCREEN, 160).step(s.x, s.y, s.hold), room);
        } else {
            TextView heading = text("Inona ilay widget?", 23, 30, e.ink, false);
            heading.setTypeface(Typeface.SERIF, Typeface.BOLD);
            c.addView(heading, under(14));
            c.addView(new GuidePicture(this, R.drawable.widget_guide_result, 720f / 402, 160), room);
            c.addView(text(getString(R.string.widget_daily_verse_description), 16, 24, e.muted, false), under(12));
            for (int i = 0; i < WHAT_IT_DOES.length; i++) {
                LinearLayout point = new LinearLayout(this);
                TextView bullet = text("\u2022", 16, 23, e.accentText, true);
                bullet.setPadding(0, 0, Ui.dp(this, 10), 0);
                point.addView(bullet);
                point.addView(text(WHAT_IT_DOES[i], 16, 23, e.ink, false),
                        new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                c.addView(point, under(i < WHAT_IT_DOES.length - 1 ? 8 : 0));
            }
            // Offered even when the widget looks placed: a launcher can leave one behind, and a second one is fine.
            if (Widget.canPin(this)) {
                LinearLayout.LayoutParams pl = under(0);
                pl.topMargin = Ui.dp(this, 20);
                c.addView(e.pill("Apetraho eo amin'ny \u00E9cran ny widget", "outline", new Runnable() {
                    public void run() {
                        Widget.pin(WidgetGuideActivity.this);
                    }
                }), pl);
            }
        }
        ScrollView sv = new ScrollView(this);
        sv.setVerticalFadingEdgeEnabled(false);
        sv.setFillViewport(true);
        sv.addView(c);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 0, 1));
        final boolean last = page == STEPS.length;
        View footer = e.footer(new int[]{STEPS.length + 1, page}, last ? "Vita" : "Manaraka", new Runnable() {
            public void run() {
                if (last) finish();
                else go(page + 1);
            }
        }, "Hiverina", new Runnable() {
            public void run() {
                if (page == 0) finish();
                else go(page - 1);
            }
        });
        col.addView(footer);
        body.addView(col);
    }

    private void go(int to) {
        page = to;
        render();
    }
}
