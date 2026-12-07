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
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * BibleSelectionModal.tsx: the books, Old then New Testament, then the
 * chosen book's chapters as a grid of numbers.
 */
public class BibleSelectActivity extends Activity {
    private Palette p;
    private final List<Integer> ids = new ArrayList<Integer>();
    private final List<Integer> chapterCounts = new ArrayList<Integer>();
    private final List<String> labels = new ArrayList<String>();

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        p = Palette.of(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(p.backgroundPrimary);
        if (Build.VERSION.SDK_INT >= 14) root.setFitsSystemWindows(true);

        try {
            Cursor c = Db.bible(this).rawQuery("SELECT id, name, testament, chapters FROM Books ORDER BY id", null);
            String testament = null;
            try {
                while (c.moveToNext()) {
                    if (!c.getString(2).equals(testament)) {
                        testament = c.getString(2);
                        ids.add(-1);
                        chapterCounts.add(0);
                        // strings.ts: bible.oldTestament / bible.newTestament
                        labels.add("old".equals(testament) ? "Testamenta taloha" : "Testamenta vaovao");
                    }
                    ids.add(c.getInt(0));
                    chapterCounts.add(c.getInt(3));
                    labels.add(c.getString(1));
                }
            } finally {
                c.close();
            }
        } catch (IOException e) {
            finish();
            return;
        }

        ListView books = new ListView(this);
        books.setCacheColorHint(p.backgroundPrimary);
        books.setDivider(null);
        books.setAdapter(new ArrayAdapter<String>(this, 0, labels) {
            @Override
            public View getView(int i, View old, ViewGroup parent) {
                boolean header = ids.get(i) < 0;
                TextView t = Ui.text(BibleSelectActivity.this, labels.get(i),
                        header ? Palette.SMALL : Palette.BODY,
                        header ? p.textSecondary : p.textPrimary, header);
                int h = Ui.dp(BibleSelectActivity.this, 16), v = Ui.dp(BibleSelectActivity.this, header ? 10 : 12);
                t.setPadding(h, v, h, v);
                if (header) t.setBackgroundColor(p.backgroundSecondary);
                return t;
            }

            @Override
            public boolean isEnabled(int i) {
                return ids.get(i) >= 0;
            }

            @Override
            public boolean areAllItemsEnabled() {
                return false;
            }
        });
        books.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            public void onItemClick(AdapterView<?> parent, View v, int i, long id) {
                showChapters(ids.get(i), labels.get(i), chapterCounts.get(i));
            }
        });
        root.addView(books, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, ViewGroup.LayoutParams.FILL_PARENT));
        setContentView(root);
    }

    private void showChapters(final int book, String name, int chapters) {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(p.backgroundPrimary);
        if (Build.VERSION.SDK_INT >= 14) root.setFitsSystemWindows(true);
        TextView title = Ui.centered(this, name, Palette.H2, p.textPrimary, true);
        int pad = Ui.dp(this, 14);
        title.setPadding(pad, pad, pad, pad);
        root.addView(title);

        List<String> numbers = new ArrayList<String>();
        for (int i = 1; i <= chapters; i++) numbers.add(String.valueOf(i));
        GridView grid = new GridView(this);
        grid.setNumColumns(5);
        grid.setCacheColorHint(p.backgroundPrimary);
        int gap = Ui.dp(this, 8);
        grid.setHorizontalSpacing(gap);
        grid.setVerticalSpacing(gap);
        grid.setPadding(gap * 2, gap, gap * 2, gap);
        grid.setAdapter(new ArrayAdapter<String>(this, 0, numbers) {
            @Override
            public View getView(int i, View old, ViewGroup parent) {
                TextView t = Ui.centered(BibleSelectActivity.this, getItem(i), Palette.BODY, p.textPrimary, true);
                t.setBackgroundDrawable(Ui.rounded(BibleSelectActivity.this, p.backgroundSecondary, 12, p.divider));
                t.setHeight(Ui.dp(BibleSelectActivity.this, 48));
                return t;
            }
        });
        grid.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            public void onItemClick(AdapterView<?> parent, View v, int i, long id) {
                setResult(RESULT_OK, new Intent().putExtra("book", book).putExtra("chapter", i + 1));
                finish();
            }
        });
        root.addView(grid, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, ViewGroup.LayoutParams.FILL_PARENT));
        setContentView(root);
    }
}
