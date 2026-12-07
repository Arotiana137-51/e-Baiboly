package com.ebaiboly.ancien;

import android.app.Activity;
import android.content.Intent;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * HistoryScreen.tsx: what was read, newest first, filtered Rehetra /
 * Baiboly / Fihirana (starting on the reader's mode); × removes one,
 * "Fafao daholo" in the header clears the shown ones after a question.
 */
public class HistoryActivity extends Activity {
    private static final String[] FILTERS = {"Rehetra", "Baiboly", "Fihirana"};
    private static final int ALL = 0, BIBLE = 1, HYMNS = 2;

    private Palette p;
    private int filter;
    private TextView title;
    private View clearAll;
    private SegmentedToggle toggle;
    private FrameLayout body;
    private final List<JSONObject> items = new ArrayList<JSONObject>();

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        p = Palette.of(this);
        filter = getIntent().getBooleanExtra("hymnMode", false) ? HYMNS : BIBLE;

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(p.backgroundPrimary);
        if (Build.VERSION.SDK_INT >= 14) root.setFitsSystemWindows(true);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        View header = Ui.stackHeader(this, p, "", clearButton());
        title = (TextView) header.getTag();
        column.addView(header);
        toggle = new SegmentedToggle(this, p, FILTERS, new SegmentedToggle.Listener() {
            public void onChange(int index) {
                filter = index;
                refresh();
            }
        });
        column.addView(toggle.view);
        body = new FrameLayout(this);
        column.addView(body, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 0, 1));
        root.addView(column);
        Ui.blueLightVeil(root, p);
        setContentView(root);
        refresh();
    }

    /** headerRight: "Fafao daholo", 14 bold white, border white 70 %, radius 6, padding 12 / 6. */
    private View clearButton() {
        TextView b = Ui.centered(this, "Fafao daholo", 14, 0xFFFFFFFF, true);
        b.setBackgroundDrawable(Ui.rounded(this, 0, 6, 0xB3FFFFFF));
        b.setPadding(Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6));
        Ui.dimWhenPressed(b);
        b.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Ui.confirm(HistoryActivity.this, "Fafao ny tsiahy", "Tena hofafana daholo ve ny tsiahy?", "Fafao",
                        new Runnable() {
                            public void run() {
                                if (filter != HYMNS) Store.clearHistory(HistoryActivity.this, Store.BIBLE_HISTORY);
                                if (filter != BIBLE) Store.clearHistory(HistoryActivity.this, Store.HYMN_HISTORY);
                                refresh();
                            }
                        });
            }
        });
        clearAll = b;
        return b;
    }

    private void add(String key, String kind) {
        JSONArray a = Store.list(this, key);
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            try {
                o.put("kind", kind);
            } catch (org.json.JSONException e) {
                continue;
            }
            items.add(o);
        }
    }

    private void refresh() {
        toggle.select(filter);
        title.setText(filter == ALL ? "Tsiahy" : filter == BIBLE ? "Tsiahy Baiboly" : "Tsiahy Fihirana");
        items.clear();
        if (filter != HYMNS) add(Store.BIBLE_HISTORY, "bible");
        if (filter != BIBLE) add(Store.HYMN_HISTORY, "hymnal");
        if (filter == ALL) {
            Collections.sort(items, new Comparator<JSONObject>() {
                public int compare(JSONObject x, JSONObject y) {
                    long a = x.optLong("lastAccessed"), b = y.optLong("lastAccessed");
                    return a < b ? 1 : a > b ? -1 : 0;
                }
            });
        }
        clearAll.setVisibility(items.isEmpty() ? View.GONE : View.VISIBLE);
        body.removeAllViews();
        if (items.isEmpty()) {
            TextView none = Ui.centered(this, filter == ALL ? "Tsy mbola misy tsiahy" : filter == BIBLE
                    ? "Tsy mbola misy tsiahy Baiboly" : "Tsy mbola misy tsiahy Fihirana", 16, p.textSecondary, false);
            int pad = Ui.dp(this, 40);
            none.setPadding(pad, pad, pad, pad);
            body.addView(none, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
            return;
        }
        ListView list = new ListView(this);
        list.setDivider(null);
        list.setSelector(new ColorDrawable(0));
        list.setCacheColorHint(0);
        list.setAdapter(new BaseAdapter() {
            public int getCount() {
                return items.size();
            }

            public Object getItem(int i) {
                return items.get(i);
            }

            public long getItemId(int i) {
                return i;
            }

            @Override
            public boolean areAllItemsEnabled() {
                return false;
            }

            @Override
            public boolean isEnabled(int i) {
                return false;
            }

            public View getView(int i, View old, ViewGroup parent) {
                return item(items.get(i));
            }
        });
        body.addView(list);
    }

    private static final String[] MONTHS = {"Jan", "Feb", "Mar", "Apr", "Mey", "Jon", "Jol", "Aog", "Sep", "Okt",
            "Nov", "Des"};

    /** toLocaleDateString('mg-MG', day, short month, year, hour and minute on 2 digits). */
    static String date(long ms) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(ms);
        return c.get(Calendar.DAY_OF_MONTH) + " " + MONTHS[c.get(Calendar.MONTH)] + " " + c.get(Calendar.YEAR) + " "
                + two(c.get(Calendar.HOUR_OF_DAY)) + ":" + two(c.get(Calendar.MINUTE));
    }

    private static String two(int n) {
        return n < 10 ? "0" + n : String.valueOf(n);
    }

    private View item(final JSONObject o) {
        final boolean bible = "bible".equals(o.optString("kind"));
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int pad = Ui.dp(this, 16);
        row.setPadding(pad, pad, pad, pad);
        row.setBackgroundDrawable(Ui.rounded(this, p.backgroundSecondary, 8, 0));
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        TextView t1 = Ui.text(this, o.optString("title"), 16, p.textPrimary, true);
        t1.setPadding(0, 0, 0, Ui.dp(this, 4));
        content.addView(t1);
        String when = (filter == ALL ? (bible ? "Baiboly" : "Fihirana") + " · " : "") + date(o.optLong("lastAccessed"));
        TextView t2 = Ui.text(this, when, 14, p.textSecondary, false);
        Ui.lineHeight(t2, 20);
        content.addView(t2);
        row.addView(content, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView x = Ui.text(this, "×", 22, 0xFF9E9E9E, false);
        x.setContentDescription("Esory");
        x.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8), Ui.dp(this, 4));
        x.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Store.removeHistory(HistoryActivity.this, bible ? Store.BIBLE_HISTORY : Store.HYMN_HISTORY,
                        o.optString("id"));
                refresh();
            }
        });
        LinearLayout.LayoutParams xl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        xl.leftMargin = Ui.dp(this, 8);
        row.addView(x, xl);
        row.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                open(o, bible);
            }
        });
        return Ui.inset(row, 16, 4, 16, 4);
    }

    private void open(JSONObject o, boolean bible) {
        Intent r = new Intent();
        if (bible) {
            String[] parts = o.optString("id").split("-");
            if (parts.length < 3) return;
            try {
                int verse = Integer.parseInt(parts[2]);
                r.putExtra("book", Integer.parseInt(parts[0])).putExtra("chapter", Integer.parseInt(parts[1]))
                        .putExtra("verseFrom", verse).putExtra("verseTo", verse);
            } catch (NumberFormatException e) {
                return;
            }
        } else {
            r.putExtra("hymn", o.optString("id"));
        }
        setResult(RESULT_OK, r);
        finish();
    }
}
