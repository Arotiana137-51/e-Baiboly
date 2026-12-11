package com.ebaiboly.ancien;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.database.Cursor;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.IOException;

/**
 * HymnSelectionModal.tsx (docs/legacy-ui-spec.md section 7): over a light
 * veil, the hymn books as chips on navBackground, "Hira 1 – N", then the
 * number field, ⌫ and a 1-9 / 0 OK keypad centered below.
 */
public class HymnSelectActivity extends Activity {
    /** The RN modal stays mounted: it keeps the last hymn book chosen in it. */
    private static String lastCategory;

    private Palette p;
    private final TextView[] chips = new TextView[Hymnals.KEYS.length];
    private TextView range, field;
    private int book, max;
    private String typed = "";

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        p = Palette.of(this);
        if (lastCategory == null) {
            String current = getIntent().getStringExtra("category");
            lastCategory = current == null ? "ffpm" : current;
        }
        book = 0;
        for (int i = 0; i < Hymnals.KEYS.length; i++) if (Hymnals.KEYS[i].equals(lastCategory)) book = i;

        FrameLayout veil = new FrameLayout(this);
        veil.setBackgroundColor(0x26000000); // rgba(0,0,0,0.15)
        veil.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                finish();
            }
        });
        if (Build.VERSION.SDK_INT >= 14) veil.setFitsSystemWindows(true);

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.addView(buildCategories());

        FrameLayout area = new FrameLayout(this);
        area.addView(buildKeypad(), new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        column.addView(area, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 0, 1));
        veil.addView(column);
        Ui.blueLightVeil(veil, p);
        setContentView(veil);
        Ui.statusBar(this, p.navBackground);
        select(book);
        // 7.1: the keypad fades in and out over the reader.
        if (Build.VERSION.SDK_INT >= 5) overridePendingTransition(android.R.anim.fade_in, 0);
    }

    @Override
    public void finish() {
        super.finish();
        if (Build.VERSION.SDK_INT >= 5) overridePendingTransition(0, android.R.anim.fade_out);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Tour.enter(this, "modal");
    }

    @Override
    protected void onPause() {
        Tour.leave(this);
        super.onPause();
    }

    /** 7.2: chips two by two (one row from 600 dp), then the range line. */
    private View buildCategories() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.VERTICAL);
        bar.setBackgroundColor(p.navBackground);
        bar.setClickable(true); // taps on the bar don't close
        int pad = Ui.dp(this, 12), gap = Ui.dp(this, 8);
        bar.setPadding(pad, Ui.dp(this, 20), pad, Ui.dp(this, 6));
        Tour.target("hymnCategoryTabs", bar);
        boolean wide = Ui.screenDp(this, true) >= 600;
        int perRow = wide ? 4 : 2;
        LinearLayout row = null;
        for (int i = 0; i < chips.length; i++) {
            if (i % perRow == 0) {
                row = new LinearLayout(this);
                LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.FILL_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                if (i > 0) rp.topMargin = gap;
                bar.addView(row, rp);
            }
            final int k = i;
            chips[i] = Ui.centered(this, Hymnals.LABELS[i], Ui.screenDp(this, true) <= 360 ? 15 : 17, 0xFFFFFFFF, true);
            chips[i].setSingleLine(true);
            chips[i].setPadding(pad, 0, pad, 0);
            chips[i].setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    select(k);
                    Tour.notify(HymnSelectActivity.this, "category");
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1);
            if (i % perRow > 0) lp.leftMargin = gap;
            row.addView(chips[i], lp);
        }
        range = Ui.centered(this, " ", 13, 0xD9FFFFFF, false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, Ui.dp(this, 18));
        // categoryRange: right under the chips (their paddingBottom RANGE_GAP 6), marginBottom 10.
        lp.bottomMargin = Ui.dp(this, 10);
        bar.addView(range, lp);
        return bar;
    }

    /** 7.3: sizes from the screen, as HymnSelectionModal.tsx computes them. */
    private View buildKeypad() {
        float w = Ui.screenDp(this, true), h = Ui.screenDp(this, false);
        int width = (int) Math.min(320, Math.floor(w * 0.75));
        boolean shortScreen = h < 500;
        int gap = shortScreen ? 6 : 12, top = shortScreen ? 6 : 24, bottom = shortScreen ? 6 : 12;
        int barH = Ui.screenDp(this, true) >= 600 ? 98 : 150;
        int base = (int) Math.min(80, Math.floor(w * 0.22));
        int byWidth = Math.max(52, (int) Math.floor(base * 0.8));
        float avail = h - statusBarDp() - barH - 16;
        int byHeight = (int) Math.floor((avail - top - bottom - 4 * gap) / 5);
        int b = Math.max(36, Math.min(byWidth, byHeight));
        int keyRadius = Math.max(8, (int) Math.floor(b * 0.12));
        int bright = Palette.lighten(p.accent, 15);

        LinearLayout pad = new LinearLayout(this);
        pad.setOrientation(LinearLayout.VERTICAL);
        pad.setClickable(true); // taps on the keypad don't close
        Tour.target("hymnKeypad", pad);

        LinearLayout fieldRow = new LinearLayout(this);
        fieldRow.setGravity(Gravity.CENTER_VERTICAL);
        field = Ui.text(this, "", Ui.screenDp(this, true) <= 360 ? 20 : 22, p.textPrimary, true);
        field.setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
        field.setSingleLine(true);
        field.setBackgroundDrawable(Ui.rounded(this, p.backgroundPrimary, 16, p.divider));
        field.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 14), 0);
        int fieldH = Math.min(Math.max(44, Ui.scale(this, 56, true)), b);
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(Ui.dp(this, width * 0.55f), Ui.dp(this, fieldH));
        fp.rightMargin = Ui.dp(this, Math.max(8, (int) Math.floor(b * 0.12)));
        fieldRow.addView(field, fp);
        fieldRow.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        TextView back = key("⌫", 28, bright, 16);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (typed.length() > 0) setTyped(typed.substring(0, typed.length() - 1));
            }
        });
        fieldRow.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, Math.round(b * 1.3f)), Ui.dp(this, b)));
        pad.addView(fieldRow, new LinearLayout.LayoutParams(Ui.dp(this, width), ViewGroup.LayoutParams.WRAP_CONTENT));

        String[][] rows = {{"1", "2", "3"}, {"4", "5", "6"}, {"7", "8", "9"}, {"0", "OK"}};
        for (int r = 0; r < rows.length; r++) {
            LinearLayout row = new LinearLayout(this);
            for (int i = 0; i < rows[r].length; i++) {
                final String label = rows[r][i];
                boolean ok = "OK".equals(label);
                TextView k = key(label, ok ? Math.round(22 * 0.85f) : 22, ok ? bright : p.navBackground, keyRadius);
                k.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        if ("OK".equals(label)) confirm();
                        else digit(label);
                    }
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, b), ok ? 2 : 1);
                if (i > 0) lp.leftMargin = Ui.dp(this, gap);
                row.addView(k, lp);
            }
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(Ui.dp(this, width), ViewGroup.LayoutParams.WRAP_CONTENT);
            rp.topMargin = Ui.dp(this, r == 0 ? top : gap);
            if (r == rows.length - 1) rp.bottomMargin = Ui.dp(this, bottom);
            pad.addView(row, rp);
        }
        return pad;
    }

    private float statusBarDp() {
        int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
        float px = id > 0 ? getResources().getDimensionPixelSize(id) : Ui.dp(this, 24);
        return px / getResources().getDisplayMetrics().density;
    }

    private TextView key(String label, float sp, int fill, float radius) {
        TextView t = Ui.centered(this, label, sp, 0xFFFFFFFF, true);
        t.setBackgroundDrawable(Ui.rounded(this, fill, radius, 0));
        return t;
    }

    /** Changing hymn book clears the number; the range shows its highest number. */
    private void select(int k) {
        book = k;
        lastCategory = Hymnals.KEYS[k];
        for (int i = 0; i < chips.length; i++) {
            boolean on = i == k;
            chips[i].setBackgroundDrawable(Ui.rounded(this, on ? p.readerBackground : 0x1FFFFFFF, 11,
                    on ? p.readerBackground : 0x4DFFFFFF));
            chips[i].setTextColor(on ? p.readerText : 0xFFFFFFFF);
        }
        max = 0;
        try {
            Cursor c = Db.hymns(this).rawQuery("SELECT MAX(number) FROM Hymns WHERE category = ?",
                    new String[]{lastCategory});
            try {
                if (c.moveToFirst()) max = c.getInt(0);
            } finally {
                c.close();
            }
        } catch (IOException e) {
            finish();
            return;
        }
        range.setText(max > 0 ? "Hira 1 – " + max : " ");
        setTyped("");
    }

    /** A digit is refused, silently, past N's length or above N. */
    private void digit(String d) {
        String next = typed + d;
        if (typed.length() >= String.valueOf(max).length()) return;
        if (Integer.parseInt(next) > max) return;
        setTyped(next);
    }

    private void setTyped(String s) {
        typed = s;
        field.setText(s);
    }

    private void confirm() {
        if (typed.length() == 0 || Integer.parseInt(typed) == 0) return;
        String id = null;
        try {
            Cursor c = Db.hymns(this).rawQuery("SELECT id FROM Hymns WHERE category = ? AND number = ?",
                    new String[]{lastCategory, typed});
            try {
                if (c.moveToFirst()) id = c.getString(0);
            } finally {
                c.close();
            }
        } catch (IOException e) {
            return;
        }
        if (id == null) {
            new AlertDialog.Builder(this).setTitle("Tsy hita")
                    .setMessage("Tsy misy an'io hira io anaty fihirana")
                    .setPositiveButton(android.R.string.ok, null).show();
            return;
        }
        setResult(RESULT_OK, new Intent().putExtra("hymn", id));
        finish();
    }
}
