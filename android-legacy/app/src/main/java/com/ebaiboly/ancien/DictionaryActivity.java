package com.ebaiboly.ancien;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Diksionera amin'ny Baiboly (DictionaryScreen.tsx): the search field with its
 * magnifier, results as you type (the nearest headwords when nothing is
 * spelled that way), and before anything is typed the recent lookups and the
 * A to Z buttons; the list keeps its letter pinned at the top as it scrolls.
 */
public class DictionaryActivity extends Activity {
    private static final int SIDE = 16, GAP = 8, LETTER_COLUMNS = 6;
    private static final Pattern NOT_BLANK = Pattern.compile(BibleRefs.NOT_S);

    private Palette p;
    private int accent, accentInk;
    private List<Dictionary.Word> words;
    private String query = "", letter;
    private EditText input;
    private TextView clear, pinned;
    private ListView list;
    private ProgressBar loading;
    private final Background search = new Background();
    /** The rows shown: TOP (recent and letters, or the count), section letters (String), headwords, or EMPTY. */
    private final List<Object> items = new ArrayList<Object>();
    private static final Object TOP = new Object(), EMPTY = new Object();
    private int resultCount;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        p = Palette.of(this);
        accent = p.navBackground; // primaryColor ?? navBackground (the colour picker comes with lot 14)
        accentInk = Palette.readableAccent(accent, p.backgroundPrimary);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(p.backgroundPrimary);
        if (Build.VERSION.SDK_INT >= 14) root.setFitsSystemWindows(true);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.addView(Ui.stackHeader(this, p, "Diksionera amin'ny Baiboly", null));
        column.addView(searchBar());

        FrameLayout body = new FrameLayout(this);
        list = new ListView(this);
        list.setDivider(null);
        list.setCacheColorHint(p.backgroundPrimary);
        list.setSelector(new android.graphics.drawable.ColorDrawable(0));
        list.setItemsCanFocus(true);
        list.setOnScrollListener(new AbsListView.OnScrollListener() {
            public void onScrollStateChanged(AbsListView v, int state) {
                // keyboardDismissMode="on-drag"
                if (state == SCROLL_STATE_TOUCH_SCROLL) hideKeyboard();
            }

            public void onScroll(AbsListView v, int first, int count, int total) {
                pin(first);
            }
        });
        body.addView(list);
        pinned = sectionHeader("");
        pinned.setVisibility(View.GONE);
        body.addView(pinned, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP));
        loading = new ProgressBar(this);
        if (Build.VERSION.SDK_INT >= 21) {
            loading.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(p.textSecondary));
        }
        FrameLayout.LayoutParams ll = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL | Gravity.TOP);
        ll.topMargin = Ui.dp(this, 32);
        body.addView(loading, ll);
        column.addView(body, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 0, 1));
        root.addView(column);
        Ui.blueLightVeil(root, p);
        setContentView(root);

        // The headwords are read once per app run (useDictionaryWords).
        new Background().later(new Background.Task() {
            public void loading() {
            }

            public Object work() throws Exception {
                return DictionaryStore.words(DictionaryActivity.this);
            }

            @SuppressWarnings("unchecked")
            public void show(Object result) {
                loading.setVisibility(View.GONE);
                words = result == null ? new ArrayList<Dictionary.Word>() : (List<Dictionary.Word>) result;
                refresh();
            }
        }, 0);
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Coming back from an entry shows it first among the recent ones.
        if (words != null && !searching()) refresh();
    }

    private boolean searching() {
        return NOT_BLANK.matcher(query).find();
    }

    /** searchBarWrap / searchBar: 12 radius, 1 border, the magnifier, the field, × while there is text. */
    private View searchBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(Ui.dp(this, 12), 0, 0, 0);
        bar.setBackgroundDrawable(Ui.rounded(this, p.backgroundSecondary, 12, p.divider));
        bar.addView(new Magnifier(this, p.textSecondary, 18));
        input = new EditText(this);
        input.setBackgroundDrawable(null);
        input.setSingleLine(true);
        input.setTextSize(17);
        input.setTextColor(p.textPrimary);
        input.setHint("Tadiavina...");
        input.setHintTextColor(Palette.alpha(p.textSecondary, 0.5f));
        input.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        clear = Ui.centered(this, "×", 22, p.textSecondary, false);
        clear.setContentDescription("Fafao");
        clear.setVisibility(View.GONE);
        clear.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                input.setText("");
            }
        });
        input.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void afterTextChanged(Editable s) {
                query = s.toString();
                if (clear != null) clear.setVisibility(query.length() > 0 ? View.VISIBLE : View.GONE);
                refresh();
            }
        });
        LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        il.leftMargin = Ui.dp(this, 10);
        bar.addView(input, il);
        bar.addView(clear, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));
        return Ui.inset(bar, SIDE, 12, SIDE, 8);
    }

    /** The sections for the field or the letter picked, off the UI thread (useDeferredValue). */
    private void refresh() {
        if (words == null) return;
        final String q = query;
        final String l = letter;
        final boolean typing = searching();
        search.later(new Background.Task() {
            public void loading() {
            }

            public Object work() {
                List<Object> out = new ArrayList<Object>();
                out.add(TOP);
                if (typing) {
                    List<Dictionary.Word> found = Dictionary.search(words, q);
                    if (found.isEmpty()) found = Dictionary.fuzzy(words, q, 20);
                    out.add(Integer.valueOf(found.size()));
                    out.addAll(found);
                } else {
                    List<Dictionary.Word> shown = words;
                    if (l != null) {
                        shown = new ArrayList<Dictionary.Word>();
                        for (Dictionary.Word w : words) if (Dictionary.firstLetter(w).equals(l)) shown.add(w);
                    }
                    for (Map.Entry<String, List<Dictionary.Word>> g : Dictionary.groupByLetter(shown).entrySet()) {
                        out.add(g.getKey());
                        out.addAll(g.getValue());
                    }
                }
                return out;
            }

            public void show(Object result) {
                if (result == null) return;
                @SuppressWarnings("unchecked")
                List<Object> out = (List<Object>) result;
                items.clear();
                resultCount = 0;
                for (Object o : out) {
                    if (o instanceof Integer) resultCount = ((Integer) o).intValue();
                    else items.add(o);
                }
                if (items.size() == 1) items.add(EMPTY);
                list.setAdapter(new Rows());
                pin(0);
            }
        }, 0);
    }

    /** The letter of the first row shown stays at the top once its own header has scrolled away. */
    private void pin(int first) {
        // setOnScrollListener calls onScroll at once, before the pinned header exists.
        if (pinned == null) return;
        if (searching() || first <= 0 || first >= items.size()) {
            pinned.setVisibility(View.GONE);
            return;
        }
        String l = null;
        for (int i = first; i >= 0 && l == null; i--) {
            Object o = items.get(i);
            if (o instanceof String) l = (String) o;
        }
        if (l == null) {
            pinned.setVisibility(View.GONE);
            return;
        }
        pinned.setText(l);
        pinned.setVisibility(View.VISIBLE);
    }

    private void open(int id) {
        // The field keeps its focus under the entry: drop the keyboard first.
        hideKeyboard();
        startActivity(new Intent(this, DictionaryEntryActivity.class).putExtra("id", id));
    }

    private void hideKeyboard() {
        InputMethodManager im = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (im != null) im.hideSoftInputFromWindow(input.getWindowToken(), 0);
    }

    // ---- Rows ----

    /** While typing: "N valiny". Before: the recent lookups, then the letters. */
    private View top() {
        if (searching()) {
            TextView count = Ui.text(this, resultCount + " valiny", 13, p.textSecondary, true);
            count.setPadding(Ui.dp(this, SIDE), Ui.dp(this, 8), Ui.dp(this, SIDE), Ui.dp(this, 8));
            return count;
        }
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        List<Dictionary.Word> recent = recentWords();
        if (!recent.isEmpty()) {
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(Ui.dp(this, SIDE), Ui.dp(this, 8), Ui.dp(this, SIDE), 0);
            TextView title = Ui.text(this, "Vao nojerena", 13, p.textSecondary, true);
            spaced(title, 0.4f);
            row.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            TextView clearRecent = Ui.text(this, "Fafao", 14, accentInk, true);
            clearRecent.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
            clearRecent.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    DictionaryStore.clearRecent(DictionaryActivity.this);
                    refresh();
                }
            });
            row.addView(clearRecent);
            box.addView(row);
            Flow chips = new Flow(this, GAP);
            chips.setPadding(Ui.dp(this, SIDE), Ui.dp(this, 8), Ui.dp(this, SIDE), Ui.dp(this, 8));
            for (final Dictionary.Word w : recent) {
                TextView chip = Ui.centered(this, w.main, 15, accentInk, true);
                chip.setMinHeight(Ui.dp(this, 40));
                chip.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 14), 0);
                chip.setBackgroundDrawable(chipBackground(Palette.alpha(accent, 0.45f)));
                chip.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        open(w.id);
                    }
                });
                chips.addView(chip);
            }
            box.addView(chips);
        }
        // Full-width grid: the buttons line up with the search field's edges.
        int size = (int) Math.floor((Ui.screenDp(this, true) - 2 * SIDE - (LETTER_COLUMNS - 1) * GAP) / (float) LETTER_COLUMNS);
        List<String> letters = Dictionary.letters(words);
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setPadding(Ui.dp(this, SIDE), Ui.dp(this, 10), Ui.dp(this, SIDE), Ui.dp(this, 14));
        LinearLayout row = null;
        for (int i = 0; i < letters.size(); i++) {
            if (i % LETTER_COLUMNS == 0) {
                row = new LinearLayout(this);
                LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                if (i > 0) rl.topMargin = Ui.dp(this, GAP);
                grid.addView(row, rl);
            }
            final String l = letters.get(i);
            boolean on = l.equals(letter);
            TextView b = Ui.centered(this, l, 19, on ? 0xFFFFFFFF : accentInk, true);
            b.setBackgroundDrawable(Ui.rounded(this, on ? accent : Palette.alpha(accent, p.dark ? 0.22f : 0.12f), 12, 0));
            b.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    letter = l.equals(letter) ? null : l;
                    refresh();
                }
            });
            LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(Ui.dp(this, size), Ui.dp(this, 48));
            if (i % LETTER_COLUMNS > 0) bl.leftMargin = Ui.dp(this, GAP);
            row.addView(b, bl);
        }
        box.addView(grid);
        return box;
    }

    /** chip: 40 high, 20 radius, a 1 border at 45 % of the accent; the divider colour while pressed. */
    private android.graphics.drawable.Drawable chipBackground(int border) {
        android.graphics.drawable.StateListDrawable s = new android.graphics.drawable.StateListDrawable();
        android.graphics.drawable.GradientDrawable on = Ui.rounded(this, p.divider, 20, border);
        android.graphics.drawable.GradientDrawable off = Ui.rounded(this, 0, 20, border);
        s.addState(new int[]{android.R.attr.state_pressed}, on);
        s.addState(new int[]{}, off);
        return s;
    }

    /** Each recent headword back to its entry in today's list. */
    private List<Dictionary.Word> recentWords() {
        List<Dictionary.Word> out = new ArrayList<Dictionary.Word>();
        for (String r : DictionaryStore.recent(this)) {
            for (Dictionary.Word w : words) {
                if (w.word.equals(r)) {
                    out.add(w);
                    break;
                }
            }
        }
        return out;
    }

    private TextView sectionHeader(String title) {
        TextView t = Ui.text(this, title, 15, accentInk, true);
        t.setPadding(Ui.dp(this, SIDE), Ui.dp(this, 6), Ui.dp(this, SIDE), Ui.dp(this, 6));
        t.setBackgroundDrawable(hairlineBelow(p.backgroundPrimary));
        return t;
    }

    /** A fill with a hairline divider along the bottom. */
    private android.graphics.drawable.Drawable hairlineBelow(int fill) {
        android.graphics.drawable.ColorDrawable line = new android.graphics.drawable.ColorDrawable(p.divider);
        android.graphics.drawable.ColorDrawable body = new android.graphics.drawable.ColorDrawable(fill);
        android.graphics.drawable.LayerDrawable d = new android.graphics.drawable.LayerDrawable(
                new android.graphics.drawable.Drawable[]{line, body});
        d.setLayerInset(1, 0, 0, 0, 1);
        return d;
    }

    private View wordRow(final Dictionary.Word w, View old) {
        LinearLayout row = old instanceof LinearLayout && old.getTag() == WORD_ROW ? (LinearLayout) old : null;
        if (row == null) {
            row = new LinearLayout(this);
            row.setTag(WORD_ROW);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(Ui.dp(this, SIDE), Ui.dp(this, 13), Ui.dp(this, 12), Ui.dp(this, 13));
            android.graphics.drawable.StateListDrawable bg = new android.graphics.drawable.StateListDrawable();
            bg.addState(new int[]{android.R.attr.state_pressed}, hairlineBelow(p.divider));
            bg.addState(new int[]{}, hairlineBelow(p.backgroundPrimary));
            row.setBackgroundDrawable(bg);
            LinearLayout body = new LinearLayout(this);
            body.setOrientation(LinearLayout.VERTICAL);
            TextView main = Ui.text(this, "", 17, p.textPrimary, true);
            spaced(main, 0.2f);
            body.addView(main);
            TextView detail = Ui.text(this, "", 14, p.textSecondary, false);
            detail.setMaxLines(2);
            detail.setEllipsize(android.text.TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            dl.topMargin = Ui.dp(this, 2);
            body.addView(detail, dl);
            row.addView(body, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            TextView chevron = Ui.text(this, "›", 24, p.textSecondary, false);
            chevron.setPadding(Ui.dp(this, 8), 0, 0, 0);
            row.addView(chevron);
        }
        LinearLayout body = (LinearLayout) row.getChildAt(0);
        ((TextView) body.getChildAt(0)).setText(w.main);
        TextView detail = (TextView) body.getChildAt(1);
        detail.setText(w.detail);
        detail.setVisibility(w.detail.length() > 0 ? View.VISIBLE : View.GONE);
        row.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                open(w.id);
            }
        });
        return row;
    }

    private static final Object WORD_ROW = new Object();

    /** letterSpacing, in ems as RN gives it in points over the font size, where the phone has it (5.0+). */
    private static void spaced(TextView t, float points) {
        if (Build.VERSION.SDK_INT >= 21) t.setLetterSpacing(points / (t.getTextSize() / t.getResources().getDisplayMetrics().scaledDensity));
    }

    private final class Rows extends BaseAdapter {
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
        public int getViewTypeCount() {
            return 2;
        }

        @Override
        public int getItemViewType(int i) {
            return items.get(i) instanceof Dictionary.Word ? 0 : IGNORE_ITEM_VIEW_TYPE;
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
            Object o = items.get(i);
            if (o == TOP) return top();
            if (o == EMPTY) {
                TextView t = Ui.centered(DictionaryActivity.this, "Tsy nahitana valiny", 15, p.textSecondary, false);
                t.setPadding(Ui.dp(DictionaryActivity.this, 24), Ui.dp(DictionaryActivity.this, 24),
                        Ui.dp(DictionaryActivity.this, 24), Ui.dp(DictionaryActivity.this, 24));
                return t;
            }
            if (o instanceof String) return sectionHeader((String) o);
            return wordRow((Dictionary.Word) o, old);
        }
    }

    /** MagnifyingGlass: a lens 0.8 of the size with a 2 border, and a handle at 45° off its corner. */
    static final class Magnifier extends View {
        private final Paint lens = new Paint(Paint.ANTI_ALIAS_FLAG), handle = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int size;

        Magnifier(Context c, int color, int sizeDp) {
            super(c);
            size = Ui.dp(c, sizeDp);
            lens.setColor(color);
            lens.setStyle(Paint.Style.STROKE);
            lens.setStrokeWidth(Ui.dp(c, 2));
            handle.setColor(color);
        }

        @Override
        protected void onMeasure(int w, int h) {
            setMeasuredDimension(size, size);
        }

        @Override
        protected void onDraw(Canvas c) {
            float half = lens.getStrokeWidth() / 2, d = size * 0.8f;
            c.drawOval(new android.graphics.RectF(half, half, d - half, d - half), lens);
            float hw = size * 0.3f, hh = size * 0.15f, right = size + size * 0.05f, bottom = size + size * 0.05f;
            c.save();
            c.rotate(45, right - hw / 2, bottom - hh / 2);
            c.drawRoundRect(new android.graphics.RectF(right - hw, bottom - hh, right, bottom),
                    Ui.dp(getContext(), 2), Ui.dp(getContext(), 2), handle);
            c.restore();
        }
    }
}
