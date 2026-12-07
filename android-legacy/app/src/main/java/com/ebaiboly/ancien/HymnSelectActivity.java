package com.ebaiboly.ancien;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** HymnSelectionModal.tsx: a tab per hymn book, then its hymns by number. */
public class HymnSelectActivity extends Activity {
    private Palette p;
    private final List<String> ids = new ArrayList<String>();
    private final List<String> rows = new ArrayList<String>();
    private final TextView[] tabs = new TextView[Hymnals.KEYS.length];
    private ArrayAdapter<String> adapter;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        p = Palette.of(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(p.backgroundPrimary);
        if (Build.VERSION.SDK_INT >= 14) root.setFitsSystemWindows(true);

        LinearLayout strip = new LinearLayout(this);
        int gap = Ui.dp(this, 6);
        strip.setPadding(gap * 2, gap * 2, gap * 2, gap);
        for (int i = 0; i < tabs.length; i++) {
            final int k = i;
            tabs[i] = Ui.centered(this, Hymnals.LABELS[i], 15, p.textPrimary, true);
            int h = Ui.dp(this, 14), v = Ui.dp(this, 8);
            tabs[i].setPadding(h, v, h, v);
            tabs[i].setOnClickListener(new View.OnClickListener() {
                public void onClick(View view) {
                    load(k);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = gap;
            strip.addView(tabs[i], lp);
        }
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.addView(strip);
        root.addView(scroll);

        ListView list = new ListView(this);
        list.setCacheColorHint(p.backgroundPrimary);
        list.setDivider(null);
        adapter = new ArrayAdapter<String>(this, 0, rows) {
            @Override
            public View getView(int i, View old, ViewGroup parent) {
                TextView t = Ui.text(HymnSelectActivity.this, getItem(i), Palette.BODY, p.textPrimary, false);
                int h = Ui.dp(HymnSelectActivity.this, 16), v = Ui.dp(HymnSelectActivity.this, 12);
                t.setPadding(h, v, h, v);
                return t;
            }
        };
        list.setAdapter(adapter);
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            public void onItemClick(AdapterView<?> parent, View v, int i, long id) {
                setResult(RESULT_OK, new Intent().putExtra("hymn", ids.get(i)));
                finish();
            }
        });
        root.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 0, 1));
        setContentView(root);
        load(0);
    }

    private void load(int book) {
        for (int i = 0; i < tabs.length; i++) {
            boolean on = i == book;
            tabs[i].setBackgroundDrawable(Ui.rounded(this, on ? p.accent : p.backgroundSecondary, 999, on ? 0 : p.divider));
            tabs[i].setTextColor(on ? 0xFFFFFFFF : p.textPrimary);
        }
        ids.clear();
        rows.clear();
        try {
            Cursor c = Db.hymns(this).rawQuery("SELECT id, number, title FROM Hymns WHERE category = ? ORDER BY number",
                    new String[]{Hymnals.KEYS[book]});
            try {
                while (c.moveToNext()) {
                    ids.add(c.getString(0));
                    rows.add(c.getInt(1) + ". " + (c.isNull(2) ? "" : c.getString(2)));
                }
            } finally {
                c.close();
            }
        } catch (IOException e) {
            finish();
            return;
        }
        adapter.notifyDataSetChanged();
    }
}
