package com.ebaiboly.ancien;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/**
 * "Loko manokana" (PersonalizationScreen.tsx): the app's colour, taken at the
 * first touch; the screen repaints in it, then goes back to the reader. The
 * first launch adds the welcome on top and goes on to the next step
 * (firstRun: no way back).
 */
public class PersonalizationActivity extends Activity {
    // Long enough to see the colour before leaving.
    private static final int APPLY_DELAY_MS = 450;
    private final Handler handler = new Handler();
    private final Runnable leave = new Runnable() {
        public void run() {
            if (firstRun) startActivity(new Intent(PersonalizationActivity.this, OnboardingActivity.class));
            finish();
        }
    };
    private boolean firstRun;
    private ScrollView scroll;

    @Override
    protected void onCreate(Bundle s) {
        super.onCreate(s);
        firstRun = getIntent().getBooleanExtra("firstRun", false);
        render(0);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(leave);
        super.onDestroy();
    }

    @Override
    public boolean onKeyDown(int code, KeyEvent e) {
        return firstRun && code == KeyEvent.KEYCODE_BACK || super.onKeyDown(code, e);
    }

    private void render(final int y) {
        Palette p = Palette.of(this);
        int accent = p.navBackground;
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(p.backgroundPrimary);
        if (Build.VERSION.SDK_INT >= 14) root.setFitsSystemWindows(true);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.addView(firstRun ? Ui.rootHeader(this, p, "Loko manokana")
                : Ui.stackHeader(this, p, "Loko manokana", null));
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        int pad = Ui.dp(this, 24);
        c.setPadding(pad, pad, pad, Ui.dp(this, 32));
        if (firstRun) welcome(c, p, accent);

        String chosen = getSharedPreferences(Palette.PREFS, MODE_PRIVATE).getString("primary_color", null);
        List<String[]> options = Palette.options(this);
        String[] active = options.get(0);
        for (String[] o : options) if (o[1].equalsIgnoreCase(chosen)) active = o;
        LinearLayout name = new LinearLayout(this);
        name.setGravity(Gravity.CENTER_VERTICAL);
        name.addView(dot(0xFF3BD16F), dotSize(8, 6));
        name.addView(Ui.text(this, active[2], 13, accent, true));
        c.addView(name, wrap(24));

        Flow grid = new Flow(this, 0);
        grid.centered = true;
        for (final String[] o : options) {
            boolean on = o == active;
            TextView swatch = Ui.centered(this, on ? "✓" : "", 18, 0xFFFFFFFF, true);
            GradientDrawable d = Ui.rounded(this, Palette.parseHex(o[1]).intValue(), 22, 0);
            d.setStroke(Ui.dp(this, on ? 3 : 1), on ? accent : p.divider);
            swatch.setBackgroundDrawable(d);
            LinearLayout cell = new LinearLayout(this);
            int six = Ui.dp(this, 6);
            cell.setPadding(six, six, six, six);
            cell.setContentDescription(o[2]);
            cell.addView(swatch, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));
            Ui.dimWhenPressed(cell);
            cell.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    select(o);
                }
            });
            grid.addView(cell);
        }
        c.addView(grid, fill(16));
        if (!firstRun) c.addView(widgetRow(p, accent), fill(28));

        LinearLayout hint = new LinearLayout(this);
        hint.setGravity(Gravity.CENTER_VERTICAL);
        hint.setPadding(Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6));
        hint.setBackgroundDrawable(Ui.rounded(this, p.backgroundSecondary, 999, 0));
        hint.addView(dot(accent), dotSize(7, 8));
        TextView words = Ui.text(this, "KITIHO NY LOKO HANDROSOANA", 10, accent, true);
        if (Build.VERSION.SDK_INT >= 21) words.setLetterSpacing(0.15f);
        hint.addView(words);
        c.addView(hint, wrap(24));

        scroll = new ScrollView(this);
        scroll.addView(c);
        column.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 0, 1));
        root.addView(column);
        Ui.blueLightVeil(root, p);
        setContentView(root);
        scroll.post(new Runnable() {
            public void run() {
                scroll.scrollTo(0, y);
            }
        });
    }

    private void select(String[] option) {
        SharedPreferences.Editor e = getSharedPreferences(Palette.PREFS, MODE_PRIVATE).edit();
        // The default colour is no choice at all, as in the RN app.
        if (option == Palette.options(this).get(0)) e.remove("primary_color");
        else e.putString("primary_color", option[1]);
        e.commit();
        render(scroll.getScrollY());
        handler.removeCallbacks(leave);
        handler.postDelayed(leave, APPLY_DELAY_MS);
    }

    /** The brand column of the first launch. */
    private void welcome(LinearLayout c, Palette p, int accent) {
        GuidePicture logo = new GuidePicture(this, R.drawable.ic_launcher, 1, 0);
        logo.radius = 14;
        LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(Ui.dp(this, 64), Ui.dp(this, 64));
        ll.topMargin = Ui.dp(this, 12);
        c.addView(logo, ll);
        c.addView(Ui.text(this, "e-Baiboly", 24, p.textPrimary, true), wrap(16));
        TextView badge = Ui.text(this, "FISAFIDIANANA LOKO", 10, accent, true);
        if (Build.VERSION.SDK_INT >= 21) badge.setLetterSpacing(0.1f);
        badge.setPadding(Ui.dp(this, 10), Ui.dp(this, 3), Ui.dp(this, 10), Ui.dp(this, 3));
        badge.setBackgroundDrawable(Ui.rounded(this, Palette.alpha(accent, 0.1f), 999, 0));
        c.addView(badge, wrap(8));
        c.addView(Ui.centered(this, "Tongasoa eto amin'ny e-Baiboly! Faly miarahaba anao izahay.", 15, p.textPrimary,
                false), fill(16));
        LinearLayout.LayoutParams rule = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 1);
        rule.topMargin = Ui.dp(this, 12);
        c.addView(line(p), rule);
        TextView desc = Ui.centered(this, "Safidio ny loko tianao ampiasaina ato anatin'ny e-Baiboly", 12,
                p.textSecondary, false);
        desc.setTypeface(Typeface.DEFAULT, Typeface.ITALIC);
        Ui.lineHeight(desc, 18);
        desc.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
        c.addView(desc, fill(0));
        c.addView(line(p), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 1));
    }

    private View widgetRow(Palette p, int accent) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int pad = Ui.dp(this, 14);
        row.setPadding(pad, pad, pad, pad);
        row.setBackgroundDrawable(Ui.rounded(this, p.backgroundSecondary, 12, 0));
        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        words.addView(Ui.text(this, "Sakafom-panahy (widget)", 15, p.textPrimary, true));
        words.addView(Ui.text(this, "Ny lokon'ny andinin-teny eo amin'ny écran fandraisana.", 13, p.textSecondary,
                false), fill(4));
        row.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView chevron = Ui.text(this, "›", 26, accent, false);
        chevron.setPadding(Ui.dp(this, 8), 0, 0, 0);
        row.addView(chevron);
        row.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                startActivity(new Intent(PersonalizationActivity.this, WidgetLookActivity.class));
            }
        });
        return row;
    }

    private View line(Palette p) {
        View v = new View(this);
        v.setBackgroundColor(p.divider);
        return v;
    }

    private View dot(int color) {
        View v = new View(this);
        v.setBackgroundDrawable(Ui.rounded(this, color, 4, 0));
        return v;
    }

    private LinearLayout.LayoutParams dotSize(int size, int right) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(this, size), Ui.dp(this, size));
        lp.rightMargin = Ui.dp(this, right);
        return lp;
    }

    private LinearLayout.LayoutParams fill(int top) {
        LinearLayout.LayoutParams lp = wrap(top);
        lp.width = ViewGroup.LayoutParams.FILL_PARENT;
        return lp;
    }

    private LinearLayout.LayoutParams wrap(int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, top);
        return lp;
    }
}
