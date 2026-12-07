package com.ebaiboly.ancien;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Home, as in MainScreen.tsx: the Bible or hymn reader under a top bar whose
 * title opens the selection, and the Baiboly / Fihirana pill at the bottom.
 */
public class MainActivity extends Activity implements Menu.Host {
    static final int PICK_BIBLE = 1, PICK_HYMN = 2;
    private Palette p;
    private float fontScale;
    private SharedPreferences prefs;
    private TextView title;
    private ListView list;
    private TextView bibleTab, hymnTab;
    private boolean hymnMode;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences(Palette.PREFS, MODE_PRIVATE);
        hymnMode = prefs.getBoolean("hymnMode", false);
        rebuild();
    }

    private void rebuild() {
        p = Palette.of(this);
        fontScale = Palette.fontScale(this);
        setContentView(buildLayout());
        show();
    }

    public void changeFontScale(float delta) {
        float next = Math.round((fontScale + delta) * 10) / 10f;
        fontScale = Math.max(Palette.FONT_SCALE_MIN, Math.min(Palette.FONT_SCALE_MAX, next));
        prefs.edit().putFloat("font_scale", fontScale).commit();
        ((BaseAdapter) list.getAdapter()).notifyDataSetChanged();
    }

    public void toggleDark() {
        prefs.edit().putBoolean("dark", !p.dark).commit();
        rebuild();
    }

    private View buildLayout() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(p.readerBackground);
        // Android 15+ draws apps edge to edge; keep clear of the bars.
        if (Build.VERSION.SDK_INT >= 14) root.setFitsSystemWindows(true);

        root.addView(buildTopBar(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.FILL_PARENT, Ui.dp(this, 50)));

        list = new ListView(this);
        list.setDivider(null);
        list.setCacheColorHint(p.readerBackground);
        list.setBackgroundColor(p.readerBackground);
        root.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 0, 1));

        root.addView(buildBottomNav());
        return root;
    }

    /** TopBar.tsx: ‹‹, the title (opens the selection), ››, search, menu. */
    private View buildTopBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(p.navBackground);
        int pad = Ui.dp(this, 10);
        bar.setPadding(pad, 0, pad, 0);

        bar.addView(arrow("‹‹", -1), square());
        title = Ui.centered(this, "", 18, 0xFFFFFFFF, true);
        title.setSingleLine(true);
        title.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                startActivityForResult(new Intent(MainActivity.this,
                        hymnMode ? HymnSelectActivity.class : BibleSelectActivity.class),
                        hymnMode ? PICK_HYMN : PICK_BIBLE);
            }
        });
        bar.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.FILL_PARENT, 1));
        bar.addView(arrow("››", 1), square());

        View search = new Icons.Search(this, 0xFFFFFFFF);
        search.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                // GlobalSearchScreen arrives with lot 7 (docs/legacy-parity.md).
                android.widget.Toast.makeText(MainActivity.this,
                        "Ho avy tsy ho ela amin'ity version ity.", android.widget.Toast.LENGTH_SHORT).show();
            }
        });
        bar.addView(search, square());

        final View menu = new Icons.Hamburger(this, 0xFFFFFFFF);
        menu.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Menu.show(MainActivity.this, MainActivity.this, menu);
            }
        });
        bar.addView(menu, square());
        return bar;
    }

    private LinearLayout.LayoutParams square() {
        return new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44));
    }

    private TextView arrow(String label, final int step) {
        TextView t = Ui.centered(this, label, 28, 0xFFFFFFFF, true);
        t.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (hymnMode) stepHymn(step);
                else stepChapter(step);
            }
        });
        return t;
    }

    /** CustomBottomNav.tsx: a rounded track with a pill under the active tab. */
    private View buildBottomNav() {
        FrameLayout wrap = new FrameLayout(this);
        int pad = Ui.dp(this, 8);
        wrap.setPadding(Ui.dp(this, 16), pad, Ui.dp(this, 16), pad);

        LinearLayout track = new LinearLayout(this);
        track.setOrientation(LinearLayout.HORIZONTAL);
        track.setBackgroundDrawable(Ui.rounded(this, p.backgroundSecondary, 999, p.divider));
        int inner = Ui.dp(this, 4);
        track.setPadding(inner, inner, inner, inner);

        bibleTab = tab("Baiboly", false);
        hymnTab = tab("Fihirana", true);
        track.addView(bibleTab, new LinearLayout.LayoutParams(0, Ui.dp(this, 42), 1));
        track.addView(hymnTab, new LinearLayout.LayoutParams(0, Ui.dp(this, 42), 1));

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                Math.min(getResources().getDisplayMetrics().widthPixels - Ui.dp(this, 32), Ui.dp(this, 380)),
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL);
        wrap.addView(track, lp);
        return wrap;
    }

    private TextView tab(String label, final boolean hymns) {
        TextView t = Ui.centered(this, label, 16, p.textPrimary, true);
        t.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (hymnMode == hymns) return;
                hymnMode = hymns;
                prefs.edit().putBoolean("hymnMode", hymns).commit();
                show();
            }
        });
        return t;
    }

    private void paintTabs() {
        TextView on = hymnMode ? hymnTab : bibleTab, off = hymnMode ? bibleTab : hymnTab;
        on.setBackgroundDrawable(Ui.rounded(this, p.accent, 999, 0));
        on.setTextColor(0xFFFFFFFF);
        off.setBackgroundDrawable(null);
        off.setTextColor(p.textPrimary);
    }

    private void show() {
        paintTabs();
        try {
            if (hymnMode) showHymn(prefs.getString("hymn", "ffpm_1"));
            else showChapter(prefs.getInt("book", 1), prefs.getInt("chapter", 1));
        } catch (Db.NoSpaceException e) {
            showMessage("Tsy ampy ny toerana ao amin'ny finday: mila "
                    + (e.neededBytes / (1024 * 1024) + 1) + " Mo malalaka ny e-Baiboly.");
        } catch (IOException e) {
            showMessage("Tsy nety nosokafana ny e-Baiboly: " + e.getMessage());
        }
    }

    private void showMessage(String message) {
        title.setText("e-Baiboly");
        List<CharSequence> rows = new ArrayList<CharSequence>();
        rows.add(message);
        list.setAdapter(new Rows(rows));
    }

    // ---- Bible ----

    private void showChapter(int book, int chapter) throws IOException {
        SQLiteDatabase db = Db.bible(this);
        String name = "";
        Cursor b = db.rawQuery("SELECT name, chapters FROM Books WHERE id = ?",
                new String[]{String.valueOf(book)});
        try {
            if (b.moveToFirst()) {
                name = b.getString(0);
            }
        } finally {
            b.close();
        }
        title.setText(name + " " + chapter);

        List<CharSequence> rows = new ArrayList<CharSequence>();
        Cursor c = db.rawQuery("SELECT verse_number, text, title FROM Verses"
                        + " WHERE book_id = ? AND chapter = ? ORDER BY verse_number",
                new String[]{String.valueOf(book), String.valueOf(chapter)});
        try {
            while (c.moveToNext()) {
                SpannableStringBuilder s = new SpannableStringBuilder();
                String heading = c.isNull(2) ? null : c.getString(2);
                if (heading != null && heading.length() > 0) {
                    append(s, heading + "\n", new StyleSpan(Typeface.BOLD),
                            new ForegroundColorSpan(p.textPrimary));
                }
                append(s, c.getInt(0) + " ", new StyleSpan(Typeface.BOLD),
                        new ForegroundColorSpan(p.verseNumber),
                        new RelativeSizeSpan(Palette.SMALL / Palette.BODY));
                s.append(c.getString(1));
                rows.add(s);
            }
        } finally {
            c.close();
        }
        list.setAdapter(new Rows(rows));
        list.setSelection(0);
    }

    /** ‹‹ / ››: the chapter before or after, across books (Genesisy 1 .. Apokalypsy 22). */
    private void stepChapter(int step) {
        int book = prefs.getInt("book", 1), chapter = prefs.getInt("chapter", 1) + step;
        try {
            SQLiteDatabase db = Db.bible(this);
            if (chapter < 1) {
                if (book <= 1) return;
                book--;
                chapter = chaptersOf(db, book);
            } else if (chapter > chaptersOf(db, book)) {
                if (book >= 66) return;
                book++;
                chapter = 1;
            }
        } catch (IOException e) {
            return;
        }
        openChapter(book, chapter);
    }

    private static int chaptersOf(SQLiteDatabase db, int book) {
        Cursor c = db.rawQuery("SELECT chapters FROM Books WHERE id = ?", new String[]{String.valueOf(book)});
        try {
            return c.moveToFirst() ? c.getInt(0) : 1;
        } finally {
            c.close();
        }
    }

    /** ‹‹ / ››: the hymn numbered before or after, in the same hymn book. */
    private void stepHymn(int step) {
        String id = prefs.getString("hymn", "ffpm_1");
        try {
            Cursor c = Db.hymns(this).rawQuery("SELECT n.id FROM Hymns h JOIN Hymns n ON n.category = h.category"
                    + " WHERE h.id = ? AND " + (step > 0 ? "n.number > h.number ORDER BY n.number"
                    : "n.number < h.number ORDER BY n.number DESC") + " LIMIT 1", new String[]{id});
            try {
                if (!c.moveToFirst()) return;
                prefs.edit().putString("hymn", c.getString(0)).commit();
            } finally {
                c.close();
            }
        } catch (IOException e) {
            return;
        }
        show();
    }

    private void openChapter(int book, int chapter) {
        prefs.edit().putInt("book", book).putInt("chapter", chapter).commit();
        show();
    }

    // ---- Hymns ----

    private void showHymn(String hymnId) throws IOException {
        SQLiteDatabase db = Db.hymns(this);
        List<CharSequence> rows = new ArrayList<CharSequence>();
        Cursor h = db.rawQuery("SELECT number, category, title FROM Hymns WHERE id = ?",
                new String[]{hymnId});
        try {
            if (h.moveToFirst()) {
                title.setText(Hymnals.label(h.getString(1)) + " " + h.getInt(0));
                if (!h.isNull(2)) {
                    SpannableStringBuilder s = new SpannableStringBuilder();
                    append(s, h.getString(2), new StyleSpan(Typeface.BOLD));
                    rows.add(s);
                }
            }
        } finally {
            h.close();
        }

        // HymnReaderView.tsx: stanzas in order, the chorus after each one.
        List<String> chorus = new ArrayList<String>();
        List<int[]> order = new ArrayList<int[]>();
        List<String[]> stanzas = new ArrayList<String[]>();
        Cursor c = db.rawQuery("SELECT verse_number, heading, text, is_chorus FROM HymnVerses"
                + " WHERE hymn_id = ? ORDER BY verse_number", new String[]{hymnId});
        try {
            while (c.moveToNext()) {
                if (c.getInt(3) != 0) chorus.add(c.getString(2));
                else {
                    order.add(new int[]{c.getInt(0)});
                    stanzas.add(new String[]{c.isNull(1) ? null : c.getString(1), c.getString(2)});
                }
            }
        } finally {
            c.close();
        }
        for (int i = 0; i < stanzas.size(); i++) {
            SpannableStringBuilder s = new SpannableStringBuilder();
            String heading = stanzas.get(i)[0];
            if (heading != null && heading.length() > 0) {
                append(s, heading + "\n", new StyleSpan(Typeface.BOLD));
            }
            append(s, order.get(i)[0] + "\n", new StyleSpan(Typeface.BOLD),
                    new ForegroundColorSpan(p.verseNumber));
            s.append(stanzas.get(i)[1]);
            rows.add(s);
            for (int k = 0; k < chorus.size(); k++) rows.add(chorusRow(chorus.get(k)));
        }
        if (stanzas.isEmpty()) for (int k = 0; k < chorus.size(); k++) rows.add(chorusRow(chorus.get(k)));
        list.setAdapter(new Rows(rows));
        list.setSelection(0);
    }

    private CharSequence chorusRow(String text) {
        SpannableStringBuilder s = new SpannableStringBuilder();
        append(s, Hymnals.CHORUS + "\n", new StyleSpan(Typeface.BOLD),
                new ForegroundColorSpan(p.verseNumber));
        append(s, text, new StyleSpan(Typeface.ITALIC));
        return s;
    }

    private static void append(SpannableStringBuilder s, String text, Object... spans) {
        int start = s.length();
        s.append(text);
        for (int i = 0; i < spans.length; i++) {
            s.setSpan(spans[i], start, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        if (result != RESULT_OK || data == null) return;
        if (request == PICK_BIBLE) {
            openChapter(data.getIntExtra("book", 1), data.getIntExtra("chapter", 1));
        } else if (request == PICK_HYMN) {
            prefs.edit().putString("hymn", data.getStringExtra("hymn")).commit();
            show();
        }
    }

    /** The reader's rows: verses or stanzas. */
    private final class Rows extends BaseAdapter {
        private final List<CharSequence> rows;

        Rows(List<CharSequence> rows) {
            this.rows = rows;
        }

        public int getCount() {
            return rows.size();
        }

        public Object getItem(int i) {
            return rows.get(i);
        }

        public long getItemId(int i) {
            return i;
        }

        public View getView(int i, View old, ViewGroup parent) {
            TextView t = old instanceof TextView ? (TextView) old : null;
            if (t == null) {
                t = Ui.text(MainActivity.this, "", Palette.BODY, p.readerText, false);
                t.setLineSpacing(0, Palette.LINE_HEIGHT_BODY);
                int h = Ui.dp(MainActivity.this, 16), v = Ui.dp(MainActivity.this, 6);
                t.setPadding(h, v, h, v);
            }
            t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Palette.BODY * fontScale);
            t.setText(rows.get(i));
            return t;
        }
    }
}
