package com.ebaiboly.ancien;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * BibleSelectionModal.tsx with SelectionTopBar.tsx (docs/legacy-ui-spec.md
 * section 6): Boky / Toko / Andininy tabs, a header with ← and ×, then the
 * books in two testament columns, the chapter grid (6 columns) or the verse
 * grid (7 columns: tap the first verse, then the last).
 */
public class BibleSelectActivity extends Activity {
    private static final int BOOK = 0, CHAPTER = 1, VERSE = 2;
    private static final String[] TABS = {"Boky", "Toko", "Andininy"};

    private Palette p;
    private final List<int[]> books = new ArrayList<int[]>(); // id, chapters, testament (0 old, 1 new)
    private final List<String> names = new ArrayList<String>();
    private final List<String> shortNames = new ArrayList<String>();
    private final TextView[] tabs = new TextView[3];
    private TextView back, title, subtitle;
    private FrameLayout content;

    private int step = BOOK;
    private int book, chapter, armed;
    private String filter = "";
    private EditText search;
    private LinearLayout oldColumn, newColumn;
    private FrameLayout contentResults;
    private final Background background = new Background();

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        p = Palette.of(this);
        // The book and chapter being read, so Toko and Andininy go straight to them.
        book = getIntent().getIntExtra("book", 0);
        chapter = getIntent().getIntExtra("chapter", 0);
        try {
            Cursor c = Db.bible(this).rawQuery("SELECT id, name, testament, chapters FROM Books ORDER BY id", null);
            try {
                while (c.moveToNext()) {
                    books.add(new int[]{c.getInt(0), c.getInt(3), "old".equals(c.getString(2)) ? 0 : 1});
                    names.add(c.getString(1));
                    shortNames.add(BookNames.shortName(c.getInt(0), c.getString(1)));
                }
            } finally {
                c.close();
            }
        } catch (IOException e) {
            finish();
            return;
        }

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(p.backgroundSecondary);
        if (Build.VERSION.SDK_INT >= 14) root.setFitsSystemWindows(true);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        View tabBar = buildTabs();
        // The Boky / Toko / Andininy tabs are MainScreen's: worship mode's picker has none.
        if (!getIntent().getBooleanExtra("pickOnly", false)) {
            column.addView(tabBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, Ui.dp(this, 62)));
        }
        column.addView(buildHeader());
        content = new FrameLayout(this);
        column.addView(content, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 0, 1));
        root.addView(column);

        // pickOnly: picking for worship mode (CultModeScreen's modal), no Baiboly / Fihirana bar.
        if (!getIntent().getBooleanExtra("pickOnly", false)) {
            BottomNav nav = new BottomNav(this, p, new BottomNav.Listener() {
                public void onMode(boolean hymns) {
                    if (!hymns) return;
                    setResult(RESULT_OK, new Intent().putExtra("hymnMode", true));
                    finish();
                }
            });
            nav.paint(false);
            root.addView(nav.view, nav.params());
            worship(root);
        }
        Ui.blueLightVeil(root, p);
        setContentView(root);
        Ui.statusBar(this, p.navBackground);
        go(BOOK);
    }

    /**
     * MainScreen draws worship's progress (under the tabs) and controls over its
     * inline Bible selector too. Here ‹ › go back to the reader on the entry
     * (cultShow), ■ ends the session and the selector stays.
     */
    private void worship(final FrameLayout root) {
        final CultMode cult = CultMode.load(this);
        if (!cult.active()) return;
        final CultPlayer.Progress progress = new CultPlayer.Progress(this, p);
        progress.set(cult.index(), cult.entries.size());
        FrameLayout.LayoutParams pl = CultPlayer.Progress.params(this);
        pl.topMargin += Ui.dp(this, 62);
        root.addView(progress, pl);
        final CultPlayer.Bar[] bar = new CultPlayer.Bar[1];
        bar[0] = new CultPlayer.Bar(this, p, new CultPlayer.Listener() {
            public void prev() {
                cult.prev();
                show();
            }

            public void stop() {
                cult.toggle(Boolean.FALSE);
                root.removeView(progress);
                root.removeView(bar[0]);
                Tour.notify(BibleSelectActivity.this, "cultStopped");
            }

            public void next() {
                cult.next();
                show();
            }

            private void show() {
                setResult(RESULT_OK, new Intent().putExtra("cultShow", true));
                finish();
            }
        });
        bar[0].set(cult.isFirst(), cult.isLast());
        root.addView(bar[0], CultPlayer.Bar.params(this));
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

    /** 6.1: three equal tabs on navBackground, the active one lightenColor(accent, 25). */
    private View buildTabs() {
        LinearLayout bar = new LinearLayout(this);
        bar.setBackgroundColor(p.navBackground);
        bar.setPadding(0, Ui.dp(this, 6), 0, 0);
        for (int i = 0; i < tabs.length; i++) {
            final int k = i;
            tabs[i] = Ui.centered(this, TABS[i], 16, 0xFFFFFFFF, true);
            tabs[i].setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    // Toko needs a book; Andininy needs a book and a chapter.
                    if (k == CHAPTER && book == 0) return;
                    if (k == VERSE && (book == 0 || chapter == 0)) return;
                    go(k);
                }
            });
            bar.addView(tabs[i], new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.FILL_PARENT, 1));
            if (i < tabs.length - 1) {
                View sep = new View(this);
                sep.setBackgroundColor(0x47FFFFFF);
                bar.addView(sep, new LinearLayout.LayoutParams(1, ViewGroup.LayoutParams.FILL_PARENT));
            }
        }
        return bar;
    }

    /** 6.2: ←, title and subtitle, × in a light circle; divider underneath. */
    private View buildHeader() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int pad = Ui.dp(this, 16);
        row.setPadding(pad, pad, pad, pad);

        back = Ui.centered(this, "←", 52, p.accent, true);
        back.setIncludeFontPadding(false);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (step > BOOK) go(step - 1);
            }
        });
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(Ui.dp(this, 56), Ui.dp(this, 56));
        bl.topMargin = -Ui.dp(this, 15); // backButton marginTop -15: the row is 41 dp, not 56
        row.addView(back, bl);

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        title = Ui.centered(this, "", 17, p.textPrimary, true);
        title.setSingleLine(true);
        subtitle = Ui.centered(this, "", 13, p.textSecondary, true);
        subtitle.setSingleLine(true);
        subtitle.setEllipsize(TextUtils.TruncateAt.END);
        titles.addView(title);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.FILL_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sp.topMargin = Ui.dp(this, 2);
        titles.addView(subtitle, sp);
        row.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        TextView close = Ui.centered(this, "×", 26, p.textPrimary, false);
        close.setBackgroundDrawable(Ui.rounded(this, 0x0F000000, 20, 0));
        close.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                finish();
            }
        });
        row.addView(close, new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40)));
        box.addView(row);
        box.addView(rule(), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, Ui.dp(this, 1)));
        return box;
    }

    private View rule() {
        View v = new View(this);
        v.setBackgroundColor(p.divider);
        return v;
    }

    private void go(int next) {
        step = next;
        if (step < VERSE) armed = 0;
        if (step != BOOK) background.cancel();
        for (int i = 0; i < tabs.length; i++) {
            tabs[i].setBackgroundColor(i == step ? Palette.lighten(p.accent, 25) : 0);
            tabs[i].setTextColor(i == step ? 0xFFFFFFFF : 0xEBFFFFFF);
        }
        back.setTextColor(step == BOOK ? Palette.alpha(p.accent, 0.25f) : p.accent);
        content.removeAllViews();
        if (step == BOOK) showBooks();
        else if (step == CHAPTER) showChapters();
        else showVerses();
        setTitles();
        if (step != BOOK) Tour.notify(this, step == CHAPTER ? "chapter" : "verse");
    }

    private void setTitles() {
        String name = book > 0 ? shortNames.get(indexOf(book)) : "";
        if (step == BOOK) {
            title.setText("Fisafidianana boky");
            subtitle.setVisibility(View.GONE);
            return;
        }
        subtitle.setVisibility(View.VISIBLE);
        if (step == CHAPTER) {
            title.setText("Fisafidianana toko");
            subtitle.setText(name);
        } else if (armed == 0) {
            title.setText("Fisafidianana andininy");
            subtitle.setText(name + " " + chapter);
        } else {
            title.setText("Fisafidianana andininy farany");
            subtitle.setText(name + " " + chapter + " (manomboka " + armed + ")");
        }
    }

    private int indexOf(int bookId) {
        for (int i = 0; i < books.size(); i++) if (books.get(i)[0] == bookId) return i;
        return 0;
    }

    // ---- 6.3 books ----

    private void showBooks() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);

        LinearLayout searchBox = new LinearLayout(this);
        int pad = Ui.dp(this, 16);
        searchBox.setPadding(pad, pad, pad, pad);
        search = new EditText(this);
        search.setSingleLine(true);
        search.setText(filter);
        search.setHint("Anaran'ny boky karohana...");
        search.setHintTextColor(p.textSecondary);
        search.setTextColor(p.textPrimary);
        search.setTextSize(16);
        search.setBackgroundDrawable(Ui.rounded(this, p.tertiary(), 12, 0));
        int fp = Ui.dp(this, 12);
        search.setPadding(fp, fp, fp, fp);
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void afterTextChanged(Editable s) {
                filter = s.toString();
                fillBooks();
                contentSearch();
            }
        });
        searchBox.addView(search, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        page.addView(searchBox);
        page.addView(rule(), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, Ui.dp(this, 1)));
        contentResults = new FrameLayout(this);
        page.addView(contentResults);

        // Two columns side by side, each scrolling on its own.
        LinearLayout columns = new LinearLayout(this);
        int gap = Ui.dp(this, 12);
        // twoColumnRow paddingBottom 12 + bottomScrollSpacerAdjusted (round(89 x 0.5) + 7):
        // the columns stop above the floating pill.
        columns.setPadding(gap, gap, gap, Ui.dp(this, 12 + 45 + 7));
        oldColumn = new LinearLayout(this);
        newColumn = new LinearLayout(this);
        LinearLayout.LayoutParams left = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.FILL_PARENT, 1);
        left.rightMargin = gap / 2;
        LinearLayout.LayoutParams right = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.FILL_PARENT, 1);
        right.leftMargin = gap / 2;
        columns.addView(scroll(oldColumn), left);
        columns.addView(scroll(newColumn), right);
        page.addView(columns, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 0, 1));
        content.addView(page);
        fillBooks();
        contentSearch();
    }

    /**
     * 6.3: 300 ms after typing, the verses that match the words, as in the
     * global search; one opens the verse step with that verse armed.
     */
    private void contentSearch() {
        contentResults.removeAllViews();
        if (filter.trim().length() == 0) {
            background.cancel();
            return;
        }
        final String q = filter;
        background.later(new Background.Task() {
            public void loading() {
                ProgressBar spin = new ProgressBar(BibleSelectActivity.this);
                if (Build.VERSION.SDK_INT >= 21) {
                    spin.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(p.accent));
                }
                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Ui.dp(BibleSelectActivity.this, 36),
                        Ui.dp(BibleSelectActivity.this, 36), Gravity.CENTER);
                lp.topMargin = lp.bottomMargin = Ui.dp(BibleSelectActivity.this, 16);
                contentResults.removeAllViews();
                contentResults.addView(spin, lp);
            }

            public Object work() throws Exception {
                return Search.bible(Background.sql(Db.bible(BibleSelectActivity.this)), q, false);
            }

            @SuppressWarnings("unchecked")
            public void show(Object result) {
                contentResults.removeAllViews();
                if (result == null || ((List<Search.BibleBook>) result).isEmpty()) return;
                LinearLayout rows = new LinearLayout(BibleSelectActivity.this);
                rows.setOrientation(LinearLayout.VERTICAL);
                for (Search.BibleBook b : (List<Search.BibleBook>) result) rows.addView(contentRow(b));
                ScrollView scroll = new ScrollView(BibleSelectActivity.this) {
                    @Override
                    protected void onMeasure(int w, int h) {
                        // maxHeight 240 (View.setMaxHeight doesn't exist before Android 7.0).
                        super.onMeasure(w, MeasureSpec.makeMeasureSpec(Ui.dp(getContext(), 240), MeasureSpec.AT_MOST));
                    }
                };
                scroll.addView(rows);
                LinearLayout wrap = new LinearLayout(BibleSelectActivity.this);
                wrap.setOrientation(LinearLayout.VERTICAL);
                wrap.addView(scroll);
                wrap.addView(rule(), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                        Ui.dp(BibleSelectActivity.this, 1)));
                contentResults.addView(wrap);
            }
        }, 300);
    }

    private View contentRow(final Search.BibleBook b) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(Ui.dp(this, 16), Ui.dp(this, 10), Ui.dp(this, 16), Ui.dp(this, 10));
        TextView ref = Ui.text(this, BookNames.shortName(b.bookId, b.bookName) + " " + b.chapter + ":" + b.verse,
                14, p.accent, true);
        ref.setPadding(0, 0, 0, Ui.dp(this, 2));
        row.addView(ref);
        if (b.text != null && b.text.length() > 0) {
            TextView t = Ui.text(this, b.text, 13, p.textSecondary, false);
            Ui.lineHeight(t, 18);
            t.setMaxLines(2);
            t.setEllipsize(TextUtils.TruncateAt.END);
            row.addView(t);
        }
        row.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (b.chapter <= 0 || b.verse <= 0) return;
                background.cancel();
                book = b.bookId;
                chapter = b.chapter;
                armed = b.verse;
                go(VERSE);
            }
        });
        // A hairline under each row.
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.addView(row);
        View line = new View(this);
        line.setBackgroundColor(p.divider);
        box.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 1));
        return box;
    }

    @Override
    protected void onDestroy() {
        background.cancel();
        super.onDestroy();
    }

    private ScrollView scroll(LinearLayout inner) {
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.setPadding(0, 0, 0, Ui.dp(this, 8)); // columnContent paddingBottom
        ScrollView s = new ScrollView(this);
        s.addView(inner);
        return s;
    }

    private void fillBooks() {
        oldColumn.removeAllViews();
        newColumn.removeAllViews();
        oldColumn.addView(columnTitle("Testamenta Taloha"));
        newColumn.addView(columnTitle("Testamenta Vaovao"));
        String q = filter.trim().toLowerCase();
        int shown = 0;
        for (int i = 0; i < books.size(); i++) {
            if (q.length() > 0 && names.get(i).toLowerCase().indexOf(q) < 0
                    && shortNames.get(i).toLowerCase().indexOf(q) < 0) continue;
            final int id = books.get(i)[0];
            TextView b = Ui.centered(this, shortNames.get(i), 15, p.textPrimary, true);
            b.setSingleLine(true);
            b.setEllipsize(TextUtils.TruncateAt.END);
            b.setMinHeight(Ui.dp(this, 44));
            b.setPadding(Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12));
            b.setBackgroundDrawable(Ui.rounded(this, p.tertiary(), 12, 0));
            b.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    if (book != id) chapter = 0;
                    book = id;
                    go(CHAPTER);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = Ui.dp(this, 8);
            (books.get(i)[2] == 0 ? oldColumn : newColumn).addView(b, lp);
            shown++;
        }
        if (shown == 0) {
            TextView none = Ui.centered(this, "Tsy misy valiny.", 15, p.textSecondary, false);
            none.setPadding(0, Ui.dp(this, 18), 0, Ui.dp(this, 18));
            oldColumn.addView(none);
        }
    }

    private TextView columnTitle(String label) {
        TextView t = Ui.centered(this, label.toUpperCase(), 15, p.textSecondary, true);
        t.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 10));
        return t;
    }

    // ---- 6.4 chapters, 6.5 verses ----

    private void showChapters() {
        int count = books.get(indexOf(book))[1];
        LinearLayout grid = grid(count, 6, 16, 14, 50);
        // gridContentContainer: paddingHorizontal 12, paddingVertical 16.
        grid.setPadding(Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 80));
        ScrollView s = new ScrollView(this);
        s.addView(grid);
        content.addView(s);
    }

    private void showVerses() {
        int count = 0;
        try {
            Cursor c = Db.bible(this).rawQuery("SELECT MAX(verse_number) FROM Verses WHERE book_id = ? AND chapter = ?",
                    new String[]{String.valueOf(book), String.valueOf(chapter)});
            try {
                if (c.moveToFirst()) count = c.getInt(0);
            } finally {
                c.close();
            }
        } catch (IOException e) {
            finish();
            return;
        }
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 80));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setPadding(Ui.dp(this, 6), 0, Ui.dp(this, 6), Ui.dp(this, 12));
        // verseHeader: the hint, then (before the first tap) the whole-chapter button, gap 8.
        TextView hint = Ui.centered(this, armed == 0 ? "Tsindrio ny andininy voalohany."
                : "Tsindrio ny andininy farany (na ny voalohany indray raha andininy tokana).", 14, p.textSecondary, false);
        Ui.lineHeight(hint, 20);
        head.addView(hint);
        if (armed == 0 && count > 0) {
            TextView whole = Ui.centered(this, "Toko manontolo (1–" + count + ")", 16, 0xFFFFFFFF, true);
            whole.setBackgroundDrawable(Ui.rounded(this, p.accent, 14, 0));
            whole.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 14));
            whole.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    done(0, 0);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(this, 8);
            head.addView(whole, lp);
        }
        page.addView(head);
        if (count == 0) {
            TextView none = Ui.centered(this, "Tsy misy andininy.", 15, p.textSecondary, false);
            none.setPadding(0, Ui.dp(this, 18), 0, Ui.dp(this, 18));
            page.addView(none);
        } else {
            // rowGap 10 also runs between the list header (hint, button) and the first row.
            LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            gl.topMargin = Ui.dp(this, 10);
            page.addView(grid(count, 7, 14, 12, 45), gl);
        }
        ScrollView s = new ScrollView(this);
        s.addView(page);
        content.addView(s);
    }

    /**
     * Numbered cells, cols per row, flex 1 with margin 6 (so the last, shorter
     * row stretches to fill), radius 14, on backgroundTertiary.
     */
    private LinearLayout grid(int count, int cols, float textSp, int padV, int minH) {
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        int m = Ui.dp(this, 6);
        LinearLayout row = null;
        for (int n = 1; n <= count; n++) {
            if ((n - 1) % cols == 0) {
                row = new LinearLayout(this);
                LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                if (n > 1) rp.topMargin = Ui.dp(this, 10); // gridContentContainer rowGap 10
                grid.addView(row, rp);
            }
            final int number = n;
            boolean on = step == VERSE && n == armed;
            TextView t = Ui.centered(this, String.valueOf(n), textSp, on ? 0xFFFFFFFF : p.textPrimary, true);
            t.setBackgroundDrawable(Ui.rounded(this, on ? p.accent : p.tertiary(), 14, 0));
            t.setPadding(0, Ui.dp(this, padV), 0, Ui.dp(this, padV));
            t.setMinHeight(Ui.dp(this, minH));
            t.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    tap(number);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            lp.setMargins(m, m, m, m);
            row.addView(t, lp);
        }
        return grid;
    }

    private void tap(int n) {
        if (step == CHAPTER) {
            chapter = n;
            go(VERSE);
        } else if (armed == 0) {
            armed = n;
            go(VERSE);
        } else {
            done(Math.min(armed, n), Math.max(armed, n));
        }
    }

    /** from..to = 0: the whole chapter; from == to: one verse; otherwise a range. */
    private void done(int from, int to) {
        setResult(RESULT_OK, new Intent().putExtra("book", book).putExtra("chapter", chapter)
                .putExtra("verseFrom", from).putExtra("verseTo", to));
        finish();
    }
}
