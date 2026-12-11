package com.ebaiboly.ancien;

import android.app.Activity;
import android.content.Intent;
import android.graphics.PorterDuff;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * GlobalSearchScreen.tsx: one field searching the Bible and the hymns, the
 * results in an accordion (Baiboly / Fihirana, then testament or hymnal,
 * then, in "Isan-tsokajiny" mode, genre or FFPM theme), shown as two big
 * tiles while both are closed. A book opens VerseListActivity; a hymn goes
 * back to the reader with it.
 */
public class GlobalSearchActivity extends Activity {
    static final String[][] BIBLE_GENRES = {
            {"Pentateoka", "1", "5"}, {"Boky ara-tantara", "6", "17"}, {"Bokim-pahendrena", "18", "22"},
            {"Mpaminany lehibe", "23", "27"}, {"Mpaminany madinika", "28", "39"}, {"Filazantsara", "40", "43"},
            {"Asan'ny Apostoly", "44", "44"}, {"Epistily nosoratan'i Paoly", "45", "57"},
            {"Taratasy Ankapobeny", "58", "65"}, {"Apokalipsy", "66", "66"}};
    static final String[][] FFPM_THEMES = {
            {"Andriamanitra Ray", "1", "36"}, {"Jesosy Kristy Tompo", "37", "173"},
            {"Ny Fanahy Masina", "174", "189"}, {"Ny telo izay iray", "190", "204"},
            {"Ny soratra masina", "205", "216"}};
    static final String[] HYMN_ORDER = {"FFPM", "F. Fifohazana", "F. Fanampiny", "Antema"};
    private static final int TIP_MS = 2500;
    private static final int OPEN_BOOK = 1;

    private Palette p;
    private final Background background = new Background();
    private final Handler ui = new Handler();
    private EditText input;
    private ImageView wholeWordIcon;
    private View tip;
    private FrameLayout body;
    private final TextView[] modes = new TextView[2];

    private String query = "";
    private boolean wholeWord, categorized;
    private List<Search.BibleBook> bible = new ArrayList<Search.BibleBook>();
    private List<Search.Hymn> hymns = new ArrayList<Search.Hymn>();
    private final Map<String, Boolean> expanded = new HashMap<String, Boolean>();
    private final List<Row> rows = new ArrayList<Row>();
    private RowAdapter adapter;

    private final Runnable hideTip = new Runnable() {
        public void run() {
            tip.setVisibility(View.GONE);
        }
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        p = Palette.of(this);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(p.backgroundPrimary);
        if (Build.VERSION.SDK_INT >= 14) root.setFitsSystemWindows(true);

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.addView(Ui.stackHeader(this, p, "Fikarohana", modeToggle()));
        FrameLayout area = new FrameLayout(this);
        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.addView(searchBar());
        body = new FrameLayout(this);
        inner.addView(body, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 0, 1));
        area.addView(inner);
        area.addView(tip = buildTip(), tipParams());
        column.addView(area, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 0, 1));
        root.addView(column);
        Ui.blueLightVeil(root, p);
        setContentView(root);
        input.requestFocus();
    }

    @Override
    protected void onDestroy() {
        background.cancel();
        ui.removeCallbacks(hideTip);
        super.onDestroy();
    }

    // ---- Header: Tsotra / Isan-tsokajiny ----

    private View modeToggle() {
        LinearLayout box = new LinearLayout(this);
        box.setBackgroundDrawable(Ui.rounded(this, 0, 14, 0x8CFFFFFF));
        int two = Ui.dp(this, 2);
        box.setPadding(two, two, two, two);
        String[] labels = {"Tsotra", "Isan-tsokajiny"};
        for (int i = 0; i < 2; i++) {
            final boolean cat = i == 1;
            TextView t = Ui.centered(this, labels[i], 11, 0xFFFFFFFF, true);
            t.setSingleLine(true);
            t.setPadding(Ui.dp(this, 9), Ui.dp(this, 5), Ui.dp(this, 9), Ui.dp(this, 5));
            t.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    categorized = cat;
                    paintModes();
                    refresh();
                }
            });
            modes[i] = t;
            box.addView(t);
        }
        paintModes();
        return box;
    }

    private void paintModes() {
        for (int i = 0; i < 2; i++) {
            boolean on = (i == 1) == categorized;
            modes[i].setBackgroundDrawable(on ? Ui.rounded(this, 0xFFFFFFFF, 12, 0) : null);
            modes[i].setTextColor(on ? p.navBackground : 0xFFFFFFFF);
        }
    }

    // ---- Search field ----

    private View searchBar() {
        LinearLayout wrap = new LinearLayout(this);
        int pad = Ui.dp(this, 12);
        wrap.setPadding(pad, pad, pad, pad);
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundDrawable(Ui.rounded(this, p.backgroundSecondary, 12, p.divider));
        bar.setPadding(pad, Ui.dp(this, 8), pad, Ui.dp(this, 8));

        wholeWordIcon = new ImageView(this);
        wholeWordIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        wholeWordIcon.setContentDescription("Teny manontolo");
        wholeWordIcon.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                wholeWord = !wholeWord;
                paintWholeWord();
                ui.removeCallbacks(hideTip);
                tip.setVisibility(wholeWord ? View.VISIBLE : View.GONE);
                if (wholeWord) ui.postDelayed(hideTip, TIP_MS);
                search();
            }
        });
        paintWholeWord();
        bar.addView(wholeWordIcon, new LinearLayout.LayoutParams(Ui.dp(this, 33), Ui.dp(this, 24)));

        input = new EditText(this);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setBackgroundDrawable(null);
        input.setTextSize(16);
        input.setTextColor(p.textPrimary);
        input.setHint("Tadiavina ao @ Baiboly sy fihirana...");
        input.setHintTextColor(Palette.alpha(p.textSecondary, 0.5f));
        input.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 2));
        input.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void afterTextChanged(Editable s) {
                query = s.toString();
                search();
            }
        });
        // TextInput blurOnSubmit: Enter (or the keyboard's own key) puts the keyboard away.
        input.setOnEditorActionListener(new android.widget.TextView.OnEditorActionListener() {
            public boolean onEditorAction(android.widget.TextView v, int id, android.view.KeyEvent e) {
                ((android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE))
                        .hideSoftInputFromWindow(v.getWindowToken(), 0);
                return true;
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        lp.leftMargin = Ui.dp(this, 10);
        bar.addView(input, lp);
        wrap.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return wrap;
    }

    private void paintWholeWord() {
        wholeWordIcon.setImageResource(wholeWord ? R.drawable.search_whole_word_on : R.drawable.search_whole_word_off);
        wholeWordIcon.setColorFilter(wholeWord ? p.accent : p.textSecondary, PorterDuff.Mode.SRC_IN);
    }

    /** The "Teny manontolo" tip under the icon: textPrimary, radius 8, 13 bold, a small arrow. */
    private View buildTip() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        View arrow = new View(this) {
            private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);

            @Override
            protected void onDraw(android.graphics.Canvas c) {
                paint.setColor(p.textPrimary);
                float u = Ui.dp(getContext(), 1), cx = 25 * u;
                android.graphics.Path path = new android.graphics.Path();
                path.moveTo(cx - 7.1f * u, getHeight());
                path.lineTo(cx, getHeight() - 7.1f * u);
                path.lineTo(cx + 7.1f * u, getHeight());
                path.close();
                c.drawPath(path, paint);
            }
        };
        box.addView(arrow, new LinearLayout.LayoutParams(Ui.dp(this, 50), Ui.dp(this, 4)));
        TextView t = Ui.text(this, "Teny manontolo", 13, p.backgroundPrimary, true);
        t.setBackgroundDrawable(Ui.rounded(this, p.textPrimary, 8, 0));
        t.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
        box.addView(t, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        box.setVisibility(View.GONE);
        return box;
    }

    private FrameLayout.LayoutParams tipParams() {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 60 - 4);
        lp.leftMargin = Ui.dp(this, 14);
        return lp;
    }

    // ---- Searching ----

    private void search() {
        if (query.trim().length() == 0) {
            background.cancel();
            bible = new ArrayList<Search.BibleBook>();
            hymns = new ArrayList<Search.Hymn>();
            refresh();
            return;
        }
        final String q = query;
        final boolean whole = wholeWord;
        background.later(new Background.Task() {
            public void loading() {
                body.removeAllViews();
                adapter = null;
                ProgressBar spin = new ProgressBar(GlobalSearchActivity.this, null,
                        android.R.attr.progressBarStyleLarge);
                if (Build.VERSION.SDK_INT >= 21) {
                    spin.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(p.accent));
                }
                body.addView(spin, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
            }

            public Object work() throws Exception {
                Object[] r = new Object[2];
                r[0] = Search.bible(Background.sql(Db.bible(GlobalSearchActivity.this)), q, whole);
                r[1] = Search.hymns(Background.sql(Db.hymns(GlobalSearchActivity.this)), q, whole);
                return r;
            }

            @SuppressWarnings("unchecked")
            public void show(Object result) {
                Object[] r = (Object[]) result;
                bible = r == null ? new ArrayList<Search.BibleBook>() : (List<Search.BibleBook>) r[0];
                hymns = r == null ? new ArrayList<Search.Hymn>() : (List<Search.Hymn>) r[1];
                adapter = null;
                refresh();
            }
        }, 300);
    }

    // ---- Results ----

    private static final int TOP = 0, GROUP = 1, BOOK = 2, HYMN = 3;

    private static final class Row {
        int kind, count, depth;
        String id, title;
        Search.BibleBook book;
        Search.Hymn hymn;
    }

    private boolean open(String id) {
        Boolean b = expanded.get(id);
        return b != null && b.booleanValue();
    }

    private void toggle(String id) {
        expanded.put(id, Boolean.valueOf(!open(id)));
        refresh();
    }

    private Row header(int kind, String id, String title, int count, int depth) {
        Row r = new Row();
        r.kind = kind;
        r.id = id;
        r.title = title;
        r.count = count;
        r.depth = depth;
        rows.add(r);
        return r;
    }

    private void book(Search.BibleBook b, int depth) {
        Row r = new Row();
        r.kind = BOOK;
        r.book = b;
        r.depth = depth;
        rows.add(r);
    }

    private void hymn(Search.Hymn h, int depth) {
        Row r = new Row();
        r.kind = HYMN;
        r.hymn = h;
        r.depth = depth;
        rows.add(r);
    }

    private static int verses(List<Search.BibleBook> books) {
        int n = 0;
        for (Search.BibleBook b : books) n += b.verseCount;
        return n;
    }

    static String bibleGenre(int bookId) {
        for (String[] g : BIBLE_GENRES) {
            if (bookId >= Integer.parseInt(g[1]) && bookId <= Integer.parseInt(g[2])) return g[0];
        }
        return "Hafa";
    }

    static String ffpmTheme(int number) {
        for (String[] g : FFPM_THEMES) {
            if (number >= Integer.parseInt(g[1]) && number <= Integer.parseInt(g[2])) return g[0];
        }
        return null;
    }

    static String hymnalTitle(String raw) {
        String c = raw == null ? "" : raw.trim().toLowerCase();
        if (c.equals("ffpm") || c.equals("ffpm hymns")) return "FFPM";
        if (c.equals("fifo")) return "F. Fifohazana";
        if (c.equals("ff")) return "F. Fanampiny";
        if (c.equals("antema")) return "Antema";
        return raw == null || raw.length() == 0 ? "Fihirana" : raw;
    }

    /** groupInOrder: groups in the given order, other keys after it, alphabetically. */
    private static <T> List<Map.Entry<String, List<T>>> grouped(Map<String, List<T>> groups, String[] order) {
        List<Map.Entry<String, List<T>>> out = new ArrayList<Map.Entry<String, List<T>>>();
        List<String> rest = new ArrayList<String>(groups.keySet());
        for (String key : order) {
            if (groups.containsKey(key)) {
                out.add(new Group<T>(key, groups.get(key)));
                rest.remove(key);
            }
        }
        java.util.Collections.sort(rest);
        for (String key : rest) out.add(new Group<T>(key, groups.get(key)));
        return out;
    }

    /** A key and its items (AbstractMap.SimpleEntry only exists from Android 2.3). */
    private static final class Group<T> implements Map.Entry<String, List<T>> {
        private final String key;
        private final List<T> items;

        Group(String key, List<T> items) {
            this.key = key;
            this.items = items;
        }

        public String getKey() {
            return key;
        }

        public List<T> getValue() {
            return items;
        }

        public List<T> setValue(List<T> v) {
            throw new UnsupportedOperationException();
        }
    }

    private static <T> void put(Map<String, List<T>> groups, String key, T item) {
        List<T> l = groups.get(key);
        if (l == null) groups.put(key, l = new ArrayList<T>());
        l.add(item);
    }

    private static String[] titles(String[][] table) {
        String[] out = new String[table.length];
        for (int i = 0; i < table.length; i++) out[i] = table[i][0];
        return out;
    }

    private void buildRows() {
        rows.clear();
        if (!bible.isEmpty()) {
            header(TOP, "baiboly", "Baiboly", verses(bible), 0);
            if (open("baiboly")) {
                Map<String, List<Search.BibleBook>> byTestament = new LinkedHashMap<String, List<Search.BibleBook>>();
                for (Search.BibleBook b : bible) put(byTestament, "new".equals(b.testament) ? "new" : "old", b);
                for (Map.Entry<String, List<Search.BibleBook>> t : grouped(byTestament, new String[]{"old", "new"})) {
                    String tid = "testament:" + t.getKey();
                    header(GROUP, tid, t.getKey().equals("old") ? "Testamenta taloha" : "Testamenta vaovao",
                            verses(t.getValue()), 1);
                    if (!open(tid)) continue;
                    if (!categorized) {
                        for (Search.BibleBook b : t.getValue()) book(b, 2);
                        continue;
                    }
                    Map<String, List<Search.BibleBook>> byGenre = new LinkedHashMap<String, List<Search.BibleBook>>();
                    for (Search.BibleBook b : t.getValue()) put(byGenre, bibleGenre(b.bookId), b);
                    for (Map.Entry<String, List<Search.BibleBook>> g : grouped(byGenre, titles(BIBLE_GENRES))) {
                        String gid = tid + ":" + g.getKey();
                        header(GROUP, gid, g.getKey(), verses(g.getValue()), 2);
                        if (open(gid)) for (Search.BibleBook b : g.getValue()) book(b, 3);
                    }
                }
            }
        }
        if (!hymns.isEmpty()) {
            header(TOP, "fihirana", "Fihirana", hymns.size(), 0);
            if (open("fihirana")) {
                Map<String, List<Search.Hymn>> byHymnal = new LinkedHashMap<String, List<Search.Hymn>>();
                for (Search.Hymn h : hymns) put(byHymnal, hymnalTitle(h.category), h);
                for (Map.Entry<String, List<Search.Hymn>> c : grouped(byHymnal, HYMN_ORDER)) {
                    String cid = "category:" + c.getKey();
                    header(GROUP, cid, c.getKey(), c.getValue().size(), 1);
                    if (!open(cid)) continue;
                    if (!categorized || !c.getKey().equals("FFPM")) {
                        for (Search.Hymn h : c.getValue()) hymn(h, 2);
                        continue;
                    }
                    Map<String, List<Search.Hymn>> byTheme = new LinkedHashMap<String, List<Search.Hymn>>();
                    List<Search.Hymn> other = new ArrayList<Search.Hymn>();
                    for (Search.Hymn h : c.getValue()) {
                        String theme = ffpmTheme(h.number);
                        if (theme == null) other.add(h);
                        else put(byTheme, theme, h);
                    }
                    for (Map.Entry<String, List<Search.Hymn>> t : grouped(byTheme, titles(FFPM_THEMES))) {
                        String id = cid + ":" + t.getKey();
                        header(GROUP, id, t.getKey(), t.getValue().size(), 2);
                        if (open(id)) for (Search.Hymn h : t.getValue()) hymn(h, 3);
                    }
                    if (!other.isEmpty()) {
                        String id = cid + ":Hafa";
                        header(GROUP, id, "Hafa", other.size(), 2);
                        if (open(id)) for (Search.Hymn h : other) hymn(h, 3);
                    }
                }
            }
        }
    }

    /** Shows the results as tiles, a list, "no results" or nothing, as the RN screen does. */
    private void refresh() {
        buildRows();
        boolean has = !bible.isEmpty() || !hymns.isEmpty();
        boolean allClosed = true;
        for (Row r : rows) if (r.kind == TOP && open(r.id)) allClosed = false;
        if (has && !allClosed) {
            if (adapter != null) {
                adapter.notifyDataSetChanged();
                return;
            }
            body.removeAllViews();
            ListView list = new ListView(this);
            list.setDivider(null);
            list.setSelector(new ColorDrawable(0));
            list.setCacheColorHint(0);
            list.setBackgroundColor(p.backgroundPrimary);
            list.setPadding(0, 0, 0, Ui.dp(this, 24));
            list.setClipToPadding(false);
            adapter = new RowAdapter();
            list.setAdapter(adapter);
            body.addView(list);
            return;
        }
        adapter = null;
        body.removeAllViews();
        if (has) {
            body.addView(tiles());
        } else if (query.trim().length() > 0) {
            TextView none = Ui.centered(this, "Tsy nahitana valiny tao amin'ny Baiboly", 14, p.textSecondary, false);
            int pad = Ui.dp(this, 24);
            none.setPadding(pad, pad, pad, pad);
            body.addView(none, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        }
    }

    private final class RowAdapter extends BaseAdapter {
        public int getCount() {
            return rows.size();
        }

        public Object getItem(int i) {
            return rows.get(i);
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
            Row r = rows.get(i);
            if (r.kind == BOOK) return bookCard(r.book, r.depth);
            if (r.kind == HYMN) return hymnCard(r.hymn, r.depth);
            return headerRow(r);
        }
    }

    // ---- Row views ----

    private int pressedColor() {
        return Palette.alpha(p.accent, 0x1A / 255f);
    }

    private View countPill(int count, float textSp, int padH, int padV, float radius) {
        TextView t = Ui.centered(this, String.valueOf(count), textSp, p.accent, true);
        t.setBackgroundDrawable(Ui.rounded(this, pressedColor(), radius, 0));
        t.setPadding(Ui.dp(this, padH), Ui.dp(this, padV), Ui.dp(this, padH), Ui.dp(this, padV));
        return t;
    }

    private View headerRow(final Row r) {
        boolean top = r.kind == TOP;
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(Ui.dp(this, top ? 56 : 48));
        int left = r.depth == 1 ? 32 : r.depth == 2 ? 52 : 16, v = top ? 15 : 12;
        row.setPadding(Ui.dp(this, left), Ui.dp(this, v), Ui.dp(this, 16), Ui.dp(this, v));
        row.setBackgroundDrawable(Ui.pressable(this, top ? p.backgroundSecondary : p.backgroundPrimary,
                pressedColor(), top ? 10 : 0));
        row.setContentDescription(r.title + ", " + r.count);
        row.setOnClickListener(new View.OnClickListener() {
            public void onClick(View view) {
                toggle(r.id);
            }
        });
        float size = top ? 17 : r.depth == 1 ? 15 : 14;
        TextView title = Ui.text(this, r.title, size, top ? p.textPrimary : p.textSecondary, top || r.depth == 1);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        row.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = Ui.dp(this, 10);
        row.addView(countPill(r.count, 13, 8, 3, 10), lp);
        TextView chevron = Ui.text(this, open(r.id) ? "▾" : "▸", 18, p.textSecondary, true);
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        cl.leftMargin = Ui.dp(this, 10);
        row.addView(chevron, cl);
        return top ? Ui.inset(row, 8, 8, 8, 0) : row;
    }

    private LinearLayout card(int depth) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 14);
        card.setPadding(pad, pad, pad, pad);
        card.setBackgroundDrawable(Ui.pressable(this, p.backgroundSecondary, pressedColor(), 12));
        return card;
    }

    private TextView snippet(CharSequence text, int lines) {
        TextView t = Ui.text(this, text, 14, p.textSecondary, false);
        Ui.lineHeight(t, 20);
        t.setMaxLines(lines);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setPadding(0, Ui.dp(this, 8), 0, 0);
        return t;
    }

    private View bookCard(final Search.BibleBook b, int depth) {
        LinearLayout card = card(depth);
        String name = BookNames.shortName(b.bookId, b.bookName);
        String count = b.verseCount + " valiny";
        card.setContentDescription(name + ", " + count);
        card.addView(Ui.text(this, name, 16, p.textPrimary, true));
        TextView c = Ui.text(this, count, 13, p.accent, false);
        c.setPadding(0, Ui.dp(this, 2), 0, 0);
        card.addView(c);
        if (b.text != null && b.text.length() > 0) {
            android.text.SpannableStringBuilder s = new android.text.SpannableStringBuilder();
            if (b.chapter > 0 && b.verse > 0) s.append(b.chapter + ":" + b.verse + " — ");
            s.append(Ui.highlight(b.text, query, wholeWord, p.accent));
            card.addView(snippet(s, 2));
        }
        card.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Intent i = new Intent(GlobalSearchActivity.this, VerseListActivity.class);
                i.putExtra("bookId", b.bookId);
                i.putExtra("bookName", b.bookName);
                i.putExtra("query", query);
                i.putExtra("wholeWord", wholeWord);
                startActivityForResult(i, OPEN_BOOK);
            }
        });
        return Ui.inset(card, depth == 2 ? 32 : 52, 4, 12, 4);
    }

    private View hymnCard(final Search.Hymn h, int depth) {
        LinearLayout card = card(depth);
        card.setContentDescription(h.number + ", " + h.title);
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView badge = Ui.centered(this, String.valueOf(h.number), 13, 0xFFFFFFFF, true);
        badge.setMinWidth(Ui.dp(this, 28));
        badge.setPadding(Ui.dp(this, 6), Ui.dp(this, 2), Ui.dp(this, 6), Ui.dp(this, 2));
        badge.setBackgroundDrawable(Ui.rounded(this, p.accent, 8, 0));
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        bl.rightMargin = Ui.dp(this, 10);
        head.addView(badge, bl);
        TextView title = Ui.text(this, Ui.highlight(h.title, query, wholeWord, p.accent), 16, p.textPrimary, true);
        title.setMaxLines(2);
        title.setEllipsize(TextUtils.TruncateAt.END);
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        card.addView(head);
        if (h.matchedVerse != null && h.matchedVerse.length() > 0) {
            card.addView(snippet(Ui.highlight(h.matchedVerse, query, wholeWord, p.accent), 3));
        }
        card.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                setResult(RESULT_OK, new Intent().putExtra("hymn", h.id));
                finish();
            }
        });
        return Ui.inset(card, depth == 2 ? 32 : 52, 4, 12, 4);
    }

    // ---- Big tiles, while Baiboly and Fihirana are both closed ----

    private View tiles() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 12);
        box.setPadding(pad, pad, pad, pad);
        int n = 0;
        for (Row r : rows) {
            if (r.kind != TOP) continue;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 0, 2);
            if (n++ > 0) lp.topMargin = pad;
            box.addView(new Tile(r), lp);
        }
        LinearLayout.LayoutParams spacer = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 0, n);
        spacer.topMargin = pad;
        box.addView(new View(this), spacer);
        return box;
    }

    private static int clamp(float v, float min, float max) {
        return Math.round(Math.min(Math.max(v, min), max));
    }

    /** responsiveFontSize(base, 1, window width). */
    private int widthCeiling(float base) {
        float f = Math.min(Math.max(Ui.screenDp(this, true) / 375f, 0.85f), 1.25f);
        return Math.max(12, Math.round(base * f));
    }

    /** A big tile; its text follows its height, as bigTileSizes does. */
    private final class Tile extends LinearLayout {
        private final TextView title, count, caption, chevron;

        Tile(final Row r) {
            super(GlobalSearchActivity.this);
            setOrientation(VERTICAL);
            setGravity(Gravity.CENTER);
            int pad = Ui.dp(getContext(), 20);
            setPadding(pad, pad, pad, pad);
            setBackgroundDrawable(Ui.pressable(getContext(), p.backgroundSecondary, pressedColor(), 20));
            setContentDescription(r.title + ", " + r.count);
            setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    toggle(r.id);
                }
            });
            title = Ui.centered(getContext(), r.title, 14, p.textPrimary, true);
            count = Ui.centered(getContext(), String.valueOf(r.count), 13, p.accent, true);
            count.setBackgroundDrawable(Ui.rounded(getContext(), pressedColor(), 14, 0));
            caption = Ui.centered(getContext(), "teny hita", 11, p.accent, false);
            chevron = Ui.centered(getContext(), "▾", 13, p.textSecondary, true);
            addView(title);
            addView(count);
            addView(caption);
            addView(chevron);
            size(220);
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldW, int oldH) {
            super.onSizeChanged(w, h, oldW, oldH);
            final float dpH = h / getResources().getDisplayMetrics().density;
            post(new Runnable() {
                public void run() {
                    size(dpH > 0 ? dpH : 220);
                }
            });
        }

        private void size(float h) {
            title.setTextSize(clamp(h * 0.16f, 14, widthCeiling(28)));
            count.setTextSize(clamp(h * 0.12f, 13, widthCeiling(22)));
            caption.setTextSize(clamp(h * 0.08f, 11, widthCeiling(15)));
            chevron.setTextSize(clamp(h * 0.11f, 13, widthCeiling(24)));
            int ph = Ui.dp(getContext(), clamp(h * 0.07f, 8, 20)), pv = Ui.dp(getContext(), clamp(h * 0.03f, 3, 10));
            count.setPadding(ph, pv, ph, pv);
            margin(title, 0, clamp(h * 0.06f, 4, 16));
            margin(count, 0, 0); // the pill hugs its number, as alignItems center does
            margin(caption, clamp(h * 0.05f, 4, 12), 0);
            margin(chevron, clamp(h * 0.06f, 6, 14), 0);
        }

        private void margin(View v, int top, int bottom) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(getContext(), top);
            lp.bottomMargin = Ui.dp(getContext(), bottom);
            v.setLayoutParams(lp);
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        // A verse picked in the list: back to the reader with it, as navigate('Home') does.
        if (request == OPEN_BOOK && result == RESULT_OK && data != null) {
            setResult(RESULT_OK, data);
            finish();
        }
    }
}
