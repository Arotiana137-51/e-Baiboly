package com.ebaiboly.ancien;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.style.AbsoluteSizeSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * VerseListScreen.tsx: the verses of one book that match the search, in
 * reading order. A verse goes back to the reader on it.
 */
public class VerseListActivity extends Activity {
    private static final Pattern FOOTNOTE = Pattern.compile("\\[\\*[^\\]]+\\]");

    private Palette p;
    private final Background background = new Background();
    private FrameLayout body;
    private int bookId;
    private String bookName, query, shortName;
    private boolean wholeWord, jesoa;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        p = Palette.of(this);
        Intent in = getIntent();
        bookId = in.getIntExtra("bookId", 1);
        bookName = in.getStringExtra("bookName");
        query = in.getStringExtra("query");
        if (query == null) query = "";
        wholeWord = in.getBooleanExtra("wholeWord", false);
        jesoa = "jesoa".equals(getSharedPreferences(Palette.PREFS, MODE_PRIVATE).getString("jesus_name", "jesosy"));
        shortName = BookNames.shortName(bookId, bookName);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(p.backgroundPrimary);
        if (Build.VERSION.SDK_INT >= 14) root.setFitsSystemWindows(true);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.addView(Ui.stackHeader(this, p, "Valin'ny fikarohana", null));

        // The book and the query, white on navBackground, a light rule below.
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setBackgroundColor(p.navBackground);
        int pad = Ui.dp(this, 16);
        head.setPadding(pad, pad, pad, pad);
        TextView title = Ui.text(this, shortName, 22, 0xFFFFFFFF, true);
        title.setPadding(0, 0, 0, Ui.dp(this, 4));
        head.addView(title);
        head.addView(Ui.text(this, "Fikarohana: \"" + query + "\"", 14, 0xFFFFFFFF, false));
        column.addView(head);
        View rule = new View(this);
        rule.setBackgroundColor(0xFFE5E5E5);
        column.addView(rule, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, Ui.dp(this, 1)));

        body = new FrameLayout(this);
        column.addView(body, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 0, 1));
        root.addView(column);
        Ui.blueLightVeil(root, p);
        setContentView(root);
        load();
    }

    @Override
    protected void onDestroy() {
        background.cancel();
        super.onDestroy();
    }

    private void load() {
        background.later(new Background.Task() {
            public void loading() {
                ProgressBar spin = new ProgressBar(VerseListActivity.this, null, android.R.attr.progressBarStyleLarge);
                if (Build.VERSION.SDK_INT >= 21) {
                    spin.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(p.accent));
                }
                body.addView(spin, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
            }

            public Object work() throws Exception {
                return Search.versesOfBook(Background.sql(Db.bible(VerseListActivity.this)), bookId, query, wholeWord);
            }

            @SuppressWarnings("unchecked")
            public void show(Object result) {
                body.removeAllViews();
                List<Search.BibleVerse> verses = result == null
                        ? new ArrayList<Search.BibleVerse>() : (List<Search.BibleVerse>) result;
                if (verses.isEmpty()) {
                    TextView none = Ui.centered(VerseListActivity.this, "Tsy nahitana andininy ho an'ny \""
                            + query + "\" ao amin'ny " + shortName, 16, p.textSecondary, false);
                    int pad = Ui.dp(VerseListActivity.this, 40);
                    none.setPadding(pad, pad, pad, pad);
                    body.addView(none, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
                    return;
                }
                ListView list = new ListView(VerseListActivity.this);
                list.setDivider(null);
                list.setSelector(new ColorDrawable(0));
                list.setCacheColorHint(0);
                list.setAdapter(new Verses(verses));
                body.addView(list);
            }
        }, 0);
    }

    private final class Verses extends BaseAdapter {
        private final List<Search.BibleVerse> verses;

        Verses(List<Search.BibleVerse> verses) {
            this.verses = verses;
        }

        public int getCount() {
            return verses.size();
        }

        public Object getItem(int i) {
            return verses.get(i);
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
            return verseCard(verses.get(i));
        }
    }

    private View verseCard(final Search.BibleVerse v) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 16);
        card.setPadding(pad, pad, pad, pad);
        card.setBackgroundDrawable(Ui.rounded(this, p.backgroundSecondary, 8, 0));
        TextView ref = Ui.text(this, shortName + " " + v.chapter + ":" + v.verse, 14, p.textPrimary, true);
        ref.setPadding(0, 0, 0, Ui.dp(this, 8));
        card.addView(ref);

        TextView text = Ui.text(this, verseText(Ui.jesusName(v.text, jesoa)), 16, p.textPrimary, false);
        Ui.lineHeight(text, 24);
        if (Build.VERSION.SDK_INT >= 26) text.setJustificationMode(android.text.Layout.JUSTIFICATION_MODE_INTER_WORD);
        text.setPadding(Ui.dp(this, 8), 0, 0, Ui.dp(this, 4));
        card.addView(text);
        card.setOnClickListener(new View.OnClickListener() {
            public void onClick(View view) {
                setResult(RESULT_OK, new Intent().putExtra("book", v.bookId).putExtra("chapter", v.chapter)
                        .putExtra("verseFrom", v.verse).putExtra("verseTo", v.verse));
                finish();
            }
        });
        return Ui.inset(card, 16, 4, 16, 4);
    }

    /** The verse, its search words in accent bold, its [*notes] italic, 15, at 72 %. */
    private CharSequence verseText(String text) {
        SpannableStringBuilder s = new SpannableStringBuilder();
        Matcher m = FOOTNOTE.matcher(text);
        int at = 0;
        while (m.find()) {
            s.append(Ui.highlight(text.substring(at, m.start()), query, wholeWord, p.accent));
            int start = s.length();
            s.append(m.group());
            s.setSpan(new StyleSpan(Typeface.ITALIC), start, s.length(), 0);
            s.setSpan(new ForegroundColorSpan(Palette.alpha(p.textPrimary, 0.72f)), start, s.length(), 0);
            s.setSpan(new AbsoluteSizeSpan((int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 15,
                    getResources().getDisplayMetrics())), start, s.length(), 0);
            at = m.end();
        }
        s.append(Ui.highlight(text.substring(at), query, wholeWord, p.accent));
        return s;
    }
}
