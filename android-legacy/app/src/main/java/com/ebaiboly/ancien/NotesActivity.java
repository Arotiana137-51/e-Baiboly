package com.ebaiboly.ancien;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.BackgroundColorSpan;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * NotesScreen.tsx: every note, in Bible then hymn order, filtered
 * Rehetra / Baiboly / Fihirana and by words; one opens in the reader,
 * the trash or a swipe to the left deletes it (with "Averina").
 * "Zarao daholo" shares them all as text.
 */
public class NotesActivity extends Activity {
    private static final String[] FILTERS = {"Rehetra", "Baiboly", "Fihirana"};
    private static final int ALL = 0, BIBLE = 1, HYMNS = 2;
    private static final int GOLD = 0xFFFFD60A;

    private Palette p;
    private boolean jesoa;
    private int filter = ALL;
    private String query = "";
    private FrameLayout body;
    private View tools, export;
    private SegmentedToggle toggle;
    private UndoBar undo;
    private final List<Notes.Note> all = new ArrayList<Notes.Note>(), shown = new ArrayList<Notes.Note>();
    private final java.util.Map<String, Notes.Details> details = new java.util.HashMap<String, Notes.Details>();

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        p = Palette.of(this);
        jesoa = "jesoa".equals(getSharedPreferences(Palette.PREFS, MODE_PRIVATE).getString("jesus_name", "jesosy"));

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(p.backgroundPrimary);
        if (Build.VERSION.SDK_INT >= 14) root.setFitsSystemWindows(true);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.addView(Ui.stackHeader(this, p, "Ireo Naoty", null));

        // The strip: "Ireo Naoty" (heading 20) and "Zarao daholo" on navBackground.
        LinearLayout strip = new LinearLayout(this);
        strip.setGravity(Gravity.CENTER_VERTICAL);
        strip.setBackgroundColor(p.navBackground);
        int pad = Ui.dp(this, 16);
        strip.setPadding(pad, pad, pad, pad);
        strip.addView(Ui.text(this, "Ireo Naoty", 20, 0xFFFFFFFF, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        LinearLayout share = new LinearLayout(this);
        share.setGravity(Gravity.CENTER_VERTICAL);
        share.addView(new MenuIcons.Icon(this, MenuIcons.SHARE, 0xFFFFFFFF));
        TextView shareLabel = Ui.text(this, "Zarao daholo", 14, 0xFFFFFFFF, true);
        shareLabel.setPadding(Ui.dp(this, 6), 0, 0, 0);
        share.addView(shareLabel);
        share.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), 0, Ui.dp(this, 6));
        Ui.dimWhenPressed(share);
        share.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                exportAll();
            }
        });
        strip.addView(share);
        export = share;
        column.addView(strip, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        toggle = new SegmentedToggle(this, p, FILTERS, new SegmentedToggle.Listener() {
            public void onChange(int index) {
                filter = index;
                refresh();
            }
        });
        t.addView(toggle.view);
        EditText search = new EditText(this);
        search.setHint("Hitady ao amin'ny naoty");
        search.setHintTextColor(p.textSecondary);
        search.setTextColor(p.textPrimary);
        search.setTextSize(15);
        search.setSingleLine(true);
        search.setBackgroundDrawable(Ui.rounded(this, p.backgroundSecondary, 10, p.divider));
        search.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        search.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int st, int c, int af) {}

            public void onTextChanged(CharSequence s, int st, int b, int c) {}

            public void afterTextChanged(android.text.Editable s) {
                query = s.toString();
                refresh();
            }
        });
        t.addView(Ui.inset(search, 16, 0, 16, 8));
        tools = t;
        column.addView(t);

        body = new FrameLayout(this);
        column.addView(body, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 0, 1));
        root.addView(column);
        undo = new UndoBar(root);
        Ui.blueLightVeil(root, p);
        setContentView(root);
        reload();
    }

    private void reload() {
        all.clear();
        all.addAll(Notes.all(this));
        Notes.sort(all);
        refresh();
    }

    private Notes.Details detailsOf(Notes.Note n) {
        Notes.Details d = details.get(n.id);
        if (d == null) {
            d = Notes.details(this, n, jesoa);
            details.put(n.id, d);
        }
        return d;
    }

    private void refresh() {
        toggle.select(filter);
        boolean any = !all.isEmpty();
        tools.setVisibility(any ? View.VISIBLE : View.GONE);
        export.setVisibility(any ? View.VISIBLE : View.GONE);
        shown.clear();
        String q = Search.normalizeQuery(query);
        String[] tokens = q.length() == 0 ? new String[0] : q.split("\\s+");
        for (Notes.Note n : all) {
            if (filter == BIBLE && !n.bible || filter == HYMNS && n.bible) continue;
            if (tokens.length > 0) {
                String hay = Search.normalizeContent(n.text + " " + detailsOf(n).reference);
                boolean ok = true;
                for (String tk : tokens) if (hay.indexOf(tk) < 0) ok = false;
                if (!ok) continue;
            }
            shown.add(n);
        }
        body.removeAllViews();
        if (shown.isEmpty()) {
            TextView none = Ui.centered(this, any ? "Tsy misy naoty mifanaraka amin'izany" : "Mbola tsy misy naoty",
                    16, p.textSecondary, false);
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
        list.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 80));
        list.setClipToPadding(false);
        list.setAdapter(new BaseAdapter() {
            public int getCount() {
                return shown.size();
            }

            public Object getItem(int i) {
                return shown.get(i);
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
                return item(shown.get(i));
            }
        });
        body.addView(list);
    }

    private View item(final Notes.Note n) {
        Notes.Details d = detailsOf(n);
        LinearLayout card = new LinearLayout(this);
        card.setBackgroundDrawable(Ui.rounded(this, p.backgroundSecondary, 10, 0));
        int pad = Ui.dp(this, 14);
        card.setPadding(pad, pad, pad, pad);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(Ui.text(this, d.shortReference, 16, p.textPrimary, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        top.addView(Ui.text(this, Notes.date(n.updatedAt), 12, p.textSecondary, false));
        content.addView(top);
        if (d.quote.length() > 0) {
            TextView quote = Ui.text(this, d.quote, 13, p.textSecondary, false);
            quote.setTypeface(Typeface.DEFAULT, Typeface.ITALIC);
            Ui.lineHeight(quote, 19);
            quote.setMaxLines(2);
            quote.setEllipsize(TextUtils.TruncateAt.END);
            quote.setPadding(0, Ui.dp(this, 4), 0, 0);
            content.addView(quote);
        }
        TextView text = Ui.text(this, marked(n.text), 15, p.textPrimary, false);
        Ui.lineHeight(text, 21);
        text.setMaxLines(3);
        text.setEllipsize(TextUtils.TruncateAt.END);
        text.setPadding(0, Ui.dp(this, 6), 0, 0);
        content.addView(text);
        card.addView(content, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        View trash = MenuIcons.button(this, MenuIcons.TRASH, p.textSecondary, 36);
        trash.setContentDescription("Fafao");
        trash.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                delete(n);
            }
        });
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(Ui.dp(this, 36), Ui.dp(this, 36));
        tl.leftMargin = Ui.dp(this, 8);
        card.addView(trash, tl);
        card.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                setResult(RESULT_OK, new Intent().putExtra("note", n.id));
                finish();
            }
        });

        TextView remove = Ui.centered(this, "Esory", 15, 0xFFFFFFFF, true);
        remove.setBackgroundDrawable(Ui.rounded(this, 0xFFD32F2F, 10, 0));
        remove.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                delete(n);
            }
        });
        return Ui.inset(new SwipeRow(card, remove), 16, 4, 16, 4);
    }

    /** The note's text with what was searched on a gold background. */
    private CharSequence marked(String text) {
        String q = Search.normalizeQuery(query);
        if (q.length() == 0) return text;
        SpannableString s = new SpannableString(text);
        for (String tk : q.split("\\s+")) {
            for (int[] r : Search.highlightRanges(text, tk, false)) {
                s.setSpan(new BackgroundColorSpan(GOLD), r[0], r[1], Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
        return s;
    }

    private void delete(final Notes.Note n) {
        Notes.remove(this, n.id);
        reload();
        undo.show("Voafafa ny naoty", 16, new Runnable() {
            public void run() {
                Notes.save(NotesActivity.this, n);
                reload();
            }
        });
    }

    /** "Ny naotiko — e-Baiboly", then each note: reference (date), “quote”, text. */
    private void exportAll() {
        StringBuilder b = new StringBuilder("Ny naotiko — e-Baiboly\n\n");
        for (int i = 0; i < all.size(); i++) {
            Notes.Note n = all.get(i);
            Notes.Details d = detailsOf(n);
            if (i > 0) b.append("\n\n———\n\n");
            b.append(d.reference).append(" (").append(Notes.date(n.updatedAt)).append(")\n");
            if (d.quote.length() > 0) b.append('“').append(d.quote).append("”\n");
            b.append(n.text);
        }
        Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, b.toString());
        try {
            startActivity(Intent.createChooser(send, null));
        } catch (android.content.ActivityNotFoundException e) {
            // nothing on the phone can share text
        }
    }

    /** A note card that slides left to show the red "Esory" (96 wide) behind it. */
    private final class SwipeRow extends FrameLayout {
        private final View front, back;
        private final int open, slop;
        private float downX, downY, startOffset;
        private int offset;
        private boolean dragging;

        SwipeRow(View front, View back) {
            super(NotesActivity.this);
            this.front = front;
            this.back = back;
            back.setVisibility(INVISIBLE);
            open = Ui.dp(NotesActivity.this, 96);
            slop = ViewConfiguration.get(NotesActivity.this).getScaledTouchSlop();
            addView(back, new LayoutParams(open, ViewGroup.LayoutParams.FILL_PARENT, Gravity.RIGHT));
            addView(front, new LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        @Override
        protected void onMeasure(int w, int h) {
            // The red button is as tall as the card.
            front.measure(w, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
            int height = front.getMeasuredHeight();
            super.onMeasure(w, MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            super.onLayout(changed, l, t, r, b);
            front.layout(offset, 0, offset + front.getMeasuredWidth(), front.getMeasuredHeight());
        }

        @Override
        public boolean onInterceptTouchEvent(MotionEvent e) {
            switch (e.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    downX = e.getX();
                    downY = e.getY();
                    startOffset = offset;
                    dragging = false;
                    break;
                case MotionEvent.ACTION_MOVE:
                    float dx = e.getX() - downX, dy = e.getY() - downY;
                    if (Math.abs(dx) > slop && Math.abs(dx) > Math.abs(dy)) {
                        dragging = true;
                        getParent().requestDisallowInterceptTouchEvent(true);
                    }
                    break;
                default:
                    break;
            }
            return dragging;
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            switch (e.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    downX = e.getX();
                    startOffset = offset;
                    return true;
                case MotionEvent.ACTION_MOVE:
                    slide(Math.round(startOffset + e.getX() - downX));
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    slide(offset < -open / 2 ? -open : 0);
                    dragging = false;
                    return true;
                default:
                    return true;
            }
        }

        private void slide(int to) {
            offset = Math.max(-open, Math.min(0, to));
            back.setVisibility(offset < 0 ? VISIBLE : INVISIBLE);
            front.layout(offset, 0, offset + front.getMeasuredWidth(), front.getMeasuredHeight());
            invalidate();
        }
    }
}
