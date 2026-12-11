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

/**
 * FavoritesScreen.tsx: the favorite verses or hymns (whichever mode the
 * reader was in), oldest first; one opens it in the reader, × removes it
 * after a question.
 */
public class FavoritesActivity extends Activity {
    private Palette p;
    private boolean hymnMode, jesoa;
    private FrameLayout body;
    private JSONArray items;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        p = Palette.of(this);
        hymnMode = getIntent().getBooleanExtra("hymnMode", false);
        jesoa = "jesoa".equals(getSharedPreferences(Palette.PREFS, MODE_PRIVATE).getString("jesus_name", "jesosy"));

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(p.backgroundPrimary);
        if (Build.VERSION.SDK_INT >= 14) root.setFitsSystemWindows(true);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.addView(Ui.stackHeader(this, p, "Ankafizina", null));
        // TEXT_STYLES.heading (20) on navBackground, a light rule below. Its weight 600 with
        // fontFamily "Roboto" shows regular in the RN app (screenshots side by side).
        TextView heading = Ui.text(this, hymnMode ? "Ankafizina ao anaty Fihirana" : "Ankafizina ao anaty Baiboly",
                20, 0xFFFFFFFF, false);
        int pad = Ui.dp(this, 16);
        heading.setPadding(pad, pad, pad, pad);
        heading.setBackgroundColor(p.navBackground);
        column.addView(heading, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        View rule = new View(this);
        rule.setBackgroundColor(0xFFE5E5E5);
        column.addView(rule, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, Ui.dp(this, 1)));
        body = new FrameLayout(this);
        column.addView(body, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 0, 1));
        root.addView(column);
        Ui.blueLightVeil(root, p);
        setContentView(root);
        refresh();
    }

    private void refresh() {
        items = Store.list(this, hymnMode ? Store.HYMN_FAVORITES : Store.BIBLE_FAVORITES);
        body.removeAllViews();
        if (items.length() == 0) {
            TextView none = Ui.centered(this, hymnMode ? "Tsy mbola misy fihirana ankafizina"
                    : "Tsy mbola misy andininy ankafizina", 16, p.textSecondary, false);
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
                return items.length();
            }

            public Object getItem(int i) {
                return items.opt(i);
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
                return item(items.optJSONObject(i));
            }
        });
        body.addView(list);
    }

    private View item(final JSONObject o) {
        String title, text;
        if (hymnMode) {
            String cat = o.optString("category", "");
            title = (cat.length() > 0 ? cat.toUpperCase(java.util.Locale.ENGLISH) + " " : "")
                    + "Fihirana " + o.optInt("number");
            text = o.optString("title", "");
        } else {
            title = BookNames.shortName(o.optInt("book_id"), o.optString("bookName")) + " "
                    + o.optInt("chapter") + ":" + o.optInt("verse_number");
            String t = Ui.jesusName(o.optString("text", ""), jesoa);
            text = (t.length() > 100 ? t.substring(0, 100) : t) + "...";
        }
        FrameLayout card = new FrameLayout(this);
        card.setBackgroundDrawable(Ui.rounded(this, p.backgroundSecondary, 8, 0));
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 16);
        content.setPadding(pad, pad, pad, pad);
        TextView t1 = Ui.text(this, title, 16, p.textPrimary, true);
        t1.setPadding(0, 0, 0, Ui.dp(this, 4));
        content.addView(t1);
        TextView t2 = Ui.text(this, text, 14, p.textSecondary, false);
        Ui.lineHeight(t2, 20);
        content.addView(t2);
        content.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Intent r = new Intent();
                if (hymnMode) r.putExtra("hymn", o.optString("id"));
                else r.putExtra("book", o.optInt("book_id")).putExtra("chapter", o.optInt("chapter"))
                        .putExtra("verseFrom", o.optInt("verse_number")).putExtra("verseTo", o.optInt("verse_number"));
                setResult(RESULT_OK, r);
                finish();
            }
        });
        card.addView(content);

        // × at top 8, right 8, 24 x 24: weight 300, 20, textSecondary.
        TextView x = Ui.centered(this, "×", 20, p.textSecondary, false);
        x.setContentDescription("Esory");
        x.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Ui.confirm(FavoritesActivity.this, "Esorina ao amin'ny ankafizina",
                        "Tena esorina ao amin'ny ankafizina ve ity?", "Esory", new Runnable() {
                            public void run() {
                                if (hymnMode) Store.removeHymnFavorite(FavoritesActivity.this, o.optString("id"));
                                else Store.removeBibleFavorite(FavoritesActivity.this, o.optInt("book_id"),
                                        o.optInt("chapter"), o.optInt("verse_number"));
                                refresh();
                            }
                        });
            }
        });
        FrameLayout.LayoutParams xl = new FrameLayout.LayoutParams(Ui.dp(this, 24), Ui.dp(this, 24),
                Gravity.TOP | Gravity.RIGHT);
        xl.topMargin = xl.rightMargin = Ui.dp(this, 8);
        card.addView(x, xl);
        return Ui.inset(card, 16, 4, 16, 4);
    }
}
