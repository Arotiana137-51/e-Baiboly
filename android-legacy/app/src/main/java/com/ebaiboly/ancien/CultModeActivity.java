package com.ebaiboly.ancien;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.animation.AlphaAnimation;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Fotoam-pivavahana, the worship playlist (CultModeScreen.tsx): ▶ / ⏸ for the
 * session with its summary, "+ Ampio Baiboly" / "+ Ampio Fihirana", then the
 * entries: a long press (200 ms) drags one to a new place, a swipe or the trash
 * removes it, a tap during a session plays it in the reader. Not ported: the
 * tutorial overlay (lot 14).
 */
public class CultModeActivity extends Activity {
    private static final int PICK_BIBLE = 1, PICK_HYMN = 2;
    private static final int PLAY = 56, ICON_TILE = 40, DRAG_DELAY_MS = 200, FLASH_MS = 1600;
    private static final int DELETE_RED = 0xFFD32F2F;

    private Palette p;
    private CultMode mode;
    /** The entry added last: the tutorial lights its row. */
    private String added;
    private TextView sessionLabel, sessionMeta;
    private FrameLayout play;
    private PlayIcon playIcon;
    private ListView list;
    private View empty;
    private final Handler ui = new Handler();
    /** The row just added, outlined for a moment (flashEntry). */
    private String highlightId;
    /** A row being dragged: where it started, where it is now, and the order shown meanwhile. */
    private boolean dragging, dragCancelled;
    private int dragFrom, dragTo;
    private final List<CultMode.Entry> order = new ArrayList<CultMode.Entry>();

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        p = Palette.of(this);
        mode = CultMode.load(this);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(p.backgroundPrimary);
        if (Build.VERSION.SDK_INT >= 14) root.setFitsSystemWindows(true);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.addView(header());
        column.addView(actions());
        View rule = new View(this);
        rule.setBackgroundColor(p.divider);
        column.addView(rule, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 1));

        FrameLayout body = new FrameLayout(this);
        list = new ListView(this);
        list.setDivider(null);
        list.setCacheColorHint(p.backgroundPrimary);
        list.setSelector(new android.graphics.drawable.ColorDrawable(0));
        list.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 24));
        list.setClipToPadding(false);
        list.setItemsCanFocus(true);
        body.addView(list);
        Tour.target("cultList", list);
        empty = emptyState();
        body.addView(empty, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP));
        column.addView(body, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 0, 1));
        root.addView(column);
        Ui.blueLightVeil(root, p);
        setContentView(root);
        refresh();
    }

    /** The screen's own header: padding 16 on navBackground, ‹ 28, the title 20 semi-bold, a 1 px #e5e5e5 rule. */
    private View header() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.VERTICAL);
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundColor(p.navBackground);
        int pad = Ui.dp(this, 16);
        row.setPadding(pad, pad, pad, pad);
        TextView back = Ui.text(this, "‹", 28, 0xFFFFFFFF, false);
        back.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
        // backButtonText lineHeight 30: a one-line text ignores line spacing, so a 30 dp box.
        back.setIncludeFontPadding(false);
        back.setGravity(Gravity.CENTER_VERTICAL);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                finish();
            }
        });
        row.addView(back, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 30)));
        TextView title = Ui.heading(this, "Fotoam-pivavahana", 0xFFFFFFFF);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        tl.leftMargin = Ui.dp(this, 8);
        row.addView(title, tl);
        bar.addView(row);
        View rule = new View(this);
        rule.setBackgroundColor(0xFFE5E5E5);
        bar.addView(rule, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, Ui.dp(this, 1)));
        Ui.statusBar(this, p.navBackground);
        return bar;
    }

    /** The session row (label, summary, ▶ / ⏸) and the two add buttons. */
    private View actions() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 14));

        LinearLayout session = new LinearLayout(this);
        session.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout text = new LinearLayout(this);
        text.setOrientation(LinearLayout.VERTICAL);
        text.setPadding(0, 0, Ui.dp(this, 12), 0);
        sessionLabel = Ui.text(this, "", 18, p.textPrimary, true);
        text.addView(sessionLabel);
        sessionMeta = Ui.text(this, "", 13, p.textSecondary, false);
        LinearLayout.LayoutParams ml = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        ml.topMargin = Ui.dp(this, 4);
        text.addView(sessionMeta, ml);
        session.addView(text, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        play = new FrameLayout(this);
        play.setBackgroundDrawable(Ui.rounded(this, p.navBackground, PLAY / 2f, 0));
        playIcon = new PlayIcon(this);
        play.addView(playIcon);
        play.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                playPause();
            }
        });
        session.addView(play, new LinearLayout.LayoutParams(Ui.dp(this, PLAY), Ui.dp(this, PLAY)));
        box.addView(session);

        LinearLayout adds = new LinearLayout(this);
        Tour.target("cultAddButtons", adds);
        Tour.target("cultActivateToggle", play);
        String[] labels = {"Ampio Baiboly", "Ampio Fihirana"};
        for (int i = 0; i < 2; i++) {
            final boolean bible = i == 0;
            LinearLayout b = new LinearLayout(this);
            b.setGravity(Gravity.CENTER);
            b.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
            b.setBackgroundDrawable(Ui.rounded(this, p.navBackground, 20, 0));
            TextView plus = Ui.text(this, "+", 18, 0xFFFFFFFF, true);
            Ui.lineHeight(plus, 20);
            LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            pl.rightMargin = Ui.dp(this, 6);
            b.addView(plus, pl);
            TextView label = Ui.text(this, labels[i], 14, 0xFFFFFFFF, true);
            label.setSingleLine(true);
            label.setEllipsize(TextUtils.TruncateAt.END);
            b.addView(label);
            Ui.dimWhenPressed(b);
            b.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    if (bible) {
                        startActivityForResult(new Intent(CultModeActivity.this, BibleSelectActivity.class)
                                .putExtra("pickOnly", true), PICK_BIBLE);
                    } else {
                        startActivityForResult(new Intent(CultModeActivity.this, HymnSelectActivity.class), PICK_HYMN);
                    }
                }
            });
            LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            if (i > 0) bl.leftMargin = Ui.dp(this, 8);
            adds.addView(b, bl);
        }
        LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        al.topMargin = Ui.dp(this, 14);
        box.addView(adds, al);
        return box;
    }

    /** ListEmptyComponent: the two icons, "Ampio andinin'teny na hira", then the intro. */
    private View emptyState() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(Ui.dp(this, 24), Ui.dp(this, 8 + 40), Ui.dp(this, 24), Ui.dp(this, 40));
        LinearLayout icons = new LinearLayout(this);
        int dim = Palette.alpha(p.textSecondary, 0.7f);
        icons.addView(new MenuIcons.Icon(this, MenuIcons.BIBLE, dim));
        View note = new MenuIcons.Icon(this, MenuIcons.NOTE, dim);
        LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        nl.leftMargin = Ui.dp(this, 12);
        icons.addView(note, nl);
        LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        il.bottomMargin = Ui.dp(this, 16);
        box.addView(icons, il);
        TextView title = Ui.centered(this, "Ampio andinin'teny na hira", 16, p.textPrimary, true);
        LinearLayout.LayoutParams ttl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        ttl.bottomMargin = Ui.dp(this, 12);
        box.addView(title, ttl);
        TextView intro = Ui.centered(this, "Ito dia fampidirana ny programam-pivavahana ka rehefa alahatrao"
                + " mialoha eto ireo tokony ho vakianao mandritra ny fotoana dia tsy mila mikaroka boky/fihirana"
                + " intsony ianao fa manindry ny teboka (prev, next) ery ambany fotsiny. Alaminao otrany ireny"
                + " mandamina “Playlist” ireny izy ity mba hanamorana ny fampiasanao ny appli e-Baiboly"
                + " mandritra ny fotoam-bavaka.", 14, p.textSecondary, false);
        Ui.lineHeight(intro, 21);
        box.addView(intro, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return box;
    }

    /** Redraws the session row and the list from the playlist (or the order being dragged). */
    private static CultModeActivity front;

    @Override
    protected void onResume() {
        super.onResume();
        front = this;
        Tour.enter(this, "cult");
    }

    @Override
    protected void onPause() {
        front = null;
        Tour.leave(this);
        super.onPause();
    }

    /** Its tutorial started or ended with this list on screen: the other list now. */
    static void reload() {
        if (front == null) return;
        front.mode = CultMode.load(front);
        front.refresh();
    }

    private void refresh() {
        boolean active = mode.active();
        sessionLabel.setText(active ? "Ajanony" : "Velomy ny fotoana");
        int bible = 0;
        for (CultMode.Entry e : mode.entries) if (e.bible()) bible++;
        String summary = mode.entries.isEmpty() ? ""
                : bible + " andinin'teny · " + (mode.entries.size() - bible) + " hira";
        sessionMeta.setText(summary);
        sessionMeta.setVisibility(summary.length() == 0 ? View.GONE : View.VISIBLE);
        playIcon.paused = active;
        playIcon.invalidate();
        boolean disabled = mode.entries.isEmpty();
        play.setEnabled(!disabled);
        if (disabled) {
            AlphaAnimation fade = new AlphaAnimation(0.35f, 0.35f);
            fade.setFillAfter(true);
            play.startAnimation(fade);
        } else {
            play.clearAnimation();
        }
        empty.setVisibility(mode.entries.isEmpty() ? View.VISIBLE : View.GONE);
        List<View> rows = new ArrayList<View>();
        List<CultMode.Entry> shown = dragging ? order : mode.entries;
        for (int i = 0; i < shown.size(); i++) rows.add(row(shown.get(i), i));
        int top = list.getFirstVisiblePosition();
        View first = list.getChildAt(0);
        int offset = first == null ? 0 : first.getTop() - list.getPaddingTop();
        list.setAdapter(new Rows(rows));
        list.setSelectionFromTop(top, offset);
    }

    /** describeEntry: what it is, then where it comes from. */
    private static String[] describe(CultMode.Entry e) {
        if (!e.bible()) {
            String ref = e.category + " " + e.hymnNumber;
            return e.title != null && e.title.length() > 0 ? new String[]{e.title, ref} : new String[]{ref, ""};
        }
        String subtitle = "Toko manontolo";
        if (!e.isWholeChapter()) {
            String range = e.verseStart == e.verseEnd ? String.valueOf(e.verseStart) : e.verseStart + "-" + e.verseEnd;
            subtitle = "Andininy " + range;
        }
        return new String[]{e.bookName + " " + e.chapter, subtitle};
    }

    private View row(final CultMode.Entry e, final int index) {
        boolean current = mode.active() && !dragging && index == mode.index();
        boolean lifted = dragging && index == dragTo, flashed = e.id.equals(highlightId);
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10));
        r.setClipChildren(false);
        r.setBackgroundDrawable(lifted || flashed
                ? framed(p.backgroundSecondary, flashed ? p.navBackground : 0)
                : framed(p.backgroundPrimary, 0));

        TextView grip = Ui.text(this, "☰", 18, Palette.alpha(p.textSecondary, 0.6f), false);
        grip.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 10), 0);
        r.addView(grip);
        if (e.id.equals(added)) Tour.target("cultFlashRow", r);

        // The current entry gets a solid tile, the rest a light tint; its place in the order off the corner.
        FrameLayout tile = new FrameLayout(this);
        tile.setClipChildren(false);
        View tint = new View(this);
        tint.setBackgroundDrawable(Ui.rounded(this, Palette.alpha(p.navBackground, current ? 1f : 0.12f), 8, 0));
        tile.addView(tint, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                ViewGroup.LayoutParams.FILL_PARENT));
        tile.addView(new MenuIcons.Icon(this, e.bible() ? MenuIcons.BIBLE : MenuIcons.NOTE,
                current ? 0xFFFFFFFF : p.accent), new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        TextView number = Ui.text(this, String.valueOf(index + 1), 11, p.textSecondary, true);
        FrameLayout.LayoutParams nl = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.RIGHT | Gravity.BOTTOM);
        nl.rightMargin = -Ui.dp(this, 10);
        nl.bottomMargin = -Ui.dp(this, 4);
        tile.addView(number, nl);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(Ui.dp(this, ICON_TILE), Ui.dp(this, ICON_TILE));
        tl.rightMargin = Ui.dp(this, 16);
        r.addView(tile, tl);

        String[] what = describe(e);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        TextView title = Ui.text(this, what[0], 16, current ? p.accent : p.textPrimary, true);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        content.addView(title);
        if (what[1].length() > 0) {
            TextView sub = Ui.text(this, what[1], 13, p.textSecondary, false);
            sub.setSingleLine(true);
            sub.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            sl.topMargin = Ui.dp(this, 2);
            content.addView(sub, sl);
        }
        r.addView(content, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        // No confirmation: an entry only points at bundled text, so adding it again restores it.
        View trash = MenuIcons.button(this, MenuIcons.TRASH, p.textSecondary, 40);
        trash.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                remove(e.id);
            }
        });
        LinearLayout.LayoutParams trl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        trl.leftMargin = Ui.dp(this, 4);
        r.addView(trash, trl);

        r.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                // Like tapping a track in a music app: during a session, the entry plays in the reader.
                if (mode.active()) {
                    mode.goTo(index);
                    toReader();
                }
            }
        });
        r.setOnTouchListener(new DragStarter(index));

        TextView remove = Ui.centered(this, "Esory", 14, 0xFFFFFFFF, true);
        remove.setBackgroundDrawable(Ui.rounded(this, DELETE_RED, 10, 0));
        remove.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                remove(e.id);
            }
        });
        return Ui.inset(new SwipeRow(this, r, remove), 8, 0, 8, 0);
    }

    /** itemContainer: radius 10 and a 1.5 border, transparent unless the row is outlined. */
    private android.graphics.drawable.GradientDrawable framed(int fill, int border) {
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(Ui.dp(this, 10));
        if (border != 0) d.setStroke(Ui.dp(this, 1.5f), border);
        return d;
    }

    private void remove(String id) {
        mode.remove(id);
        refresh();
    }

    /** Play: off to the reader. Pause: stay here. */
    private void playPause() {
        if (mode.active()) {
            mode.toggle(Boolean.FALSE);
            refresh();
            return;
        }
        mode.toggle(Boolean.TRUE);
        if (mode.active()) {
            Tour.notify(this, "cultActivated");
            toReader();
        }
    }

    private void toReader() {
        setResult(RESULT_OK, new Intent().putExtra("cultShow", true));
        finish();
    }

    // ---- Adding (handleBibleSelect, handleHymnSelect) ----

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        if (result != RESULT_OK || data == null) return;
        try {
            String id = null;
            if (request == PICK_BIBLE && data.hasExtra("book")) id = addBible(data);
            else if (request == PICK_HYMN && data.hasExtra("hymn")) id = addHymn(data.getStringExtra("hymn"));
            if (id != null) flash(id);
            added = id;
            if (id != null) Tour.notify(this, request == PICK_BIBLE ? "cultBibleAdded" : "cultHymnAdded");
        } catch (IOException e) {
            // the database couldn't be opened: nothing added
        }
        refresh();
    }

    private String addBible(Intent data) throws IOException {
        int book = data.getIntExtra("book", 1), chapter = data.getIntExtra("chapter", 1);
        int from = data.getIntExtra("verseFrom", 0), to = data.getIntExtra("verseTo", 0);
        SQLiteDatabase db = Db.bible(this);
        String name = "";
        Cursor c = db.rawQuery("SELECT name FROM Books WHERE id = ?", new String[]{String.valueOf(book)});
        try {
            if (c.moveToFirst()) name = c.getString(0);
        } finally {
            c.close();
        }
        boolean whole = from == 0 && to == 0;
        if (whole) {
            // The chapter's real last verse, so the label shows the right range.
            from = 1;
            Cursor last = db.rawQuery("SELECT MAX(verse_number) FROM Verses WHERE book_id = ? AND chapter = ?",
                    new String[]{String.valueOf(book), String.valueOf(chapter)});
            try {
                to = last.moveToFirst() ? last.getInt(0) : 1;
            } finally {
                last.close();
            }
        }
        return mode.add(CultMode.Entry.bible(book, name, chapter, from, to, whole));
    }

    private String addHymn(String hymnId) throws IOException {
        Cursor c = Db.hymns(this).rawQuery("SELECT number, category, title FROM Hymns WHERE id = ?",
                new String[]{hymnId});
        try {
            if (!c.moveToFirst()) return null;
            return mode.add(CultMode.Entry.hymn(hymnId, c.isNull(1) ? "" : c.getString(1), c.getInt(0),
                    c.isNull(2) ? "" : c.getString(2)));
        } finally {
            c.close();
        }
    }

    /** flashEntry: the new row outlined for 1.6 s, so the user sees where it landed. */
    private void flash(String id) {
        highlightId = id;
        ui.removeCallbacksAndMessages(null);
        ui.postDelayed(new Runnable() {
            public void run() {
                highlightId = null;
                refresh();
            }
        }, FLASH_MS);
        for (int i = 0; i < mode.entries.size(); i++) {
            if (mode.entries.get(i).id.equals(id)) list.setSelection(i);
        }
    }

    // ---- Dragging a row (DraggableFlatList, onLongPress={drag} delayLongPress={200}) ----

    /** Starts a drag when a finger stays 200 ms on a row without moving. */
    private final class DragStarter implements View.OnTouchListener {
        private final int index;
        private float downX, downY;
        private final Runnable start = new Runnable() {
            public void run() {
                beginDrag(index);
            }
        };

        DragStarter(int index) {
            this.index = index;
        }

        public boolean onTouch(View v, MotionEvent e) {
            switch (e.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    downX = e.getX();
                    downY = e.getY();
                    ui.postDelayed(start, DRAG_DELAY_MS);
                    break;
                case MotionEvent.ACTION_MOVE:
                    int slop = ViewConfiguration.get(CultModeActivity.this).getScaledTouchSlop();
                    if (Math.abs(e.getX() - downX) > slop || Math.abs(e.getY() - downY) > slop) ui.removeCallbacks(start);
                    break;
                default:
                    ui.removeCallbacks(start);
                    break;
            }
            return false;
        }
    }

    private void beginDrag(int index) {
        dragging = true;
        dragCancelled = false;
        dragFrom = dragTo = index;
        order.clear();
        order.addAll(mode.entries);
        refresh();
    }

    /** While a row is dragged, the finger moves it through the list; the rows don't get the touch. */
    @Override
    public boolean dispatchTouchEvent(MotionEvent e) {
        if (!dragging) return super.dispatchTouchEvent(e);
        if (!dragCancelled) {
            // The row that was pressed lets go of its press.
            MotionEvent cancel = MotionEvent.obtain(e);
            cancel.setAction(MotionEvent.ACTION_CANCEL);
            super.dispatchTouchEvent(cancel);
            cancel.recycle();
            dragCancelled = true;
        }
        int action = e.getAction();
        if (action == MotionEvent.ACTION_MOVE) {
            int[] at = new int[2];
            list.getLocationOnScreen(at);
            int to = list.pointToPosition(list.getWidth() / 2, Math.round(e.getRawY()) - at[1]);
            if (to != AdapterView.INVALID_POSITION && to != dragTo) {
                order.add(to, order.remove(dragTo));
                dragTo = to;
                refresh();
            }
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            dragging = false;
            if (dragFrom != dragTo) mode.reorder(dragFrom, dragTo);
            refresh();
        }
        return true;
    }

    @Override
    protected void onDestroy() {
        ui.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    /** ▶ (a triangle nudged right to look centered) or ⏸ (two bars), white. */
    private static final class PlayIcon extends View {
        boolean paused;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        PlayIcon(Context c) {
            super(c);
            paint.setColor(0xFFFFFFFF);
        }

        @Override
        protected void onDraw(Canvas c) {
            float u = getResources().getDisplayMetrics().density, cx = getWidth() / 2f, cy = getHeight() / 2f;
            if (paused) {
                // pauseBar 6 x 22, radius 1, gap 6.
                c.drawRoundRect(new RectF(cx - 9 * u, cy - 11 * u, cx - 3 * u, cy + 11 * u), u, u, paint);
                c.drawRoundRect(new RectF(cx + 3 * u, cy - 11 * u, cx + 9 * u, cy + 11 * u), u, u, paint);
            } else {
                // playTriangle: 18 wide, 22 high, margin-left 5.
                float left = cx - 9 * u + 2.5f * u;
                Path t = new Path();
                t.moveTo(left, cy - 11 * u);
                t.lineTo(left + 18 * u, cy);
                t.lineTo(left, cy + 11 * u);
                t.close();
                c.drawPath(t, paint);
            }
        }
    }

    private static final class Rows extends BaseAdapter {
        private final List<View> rows;

        Rows(List<View> rows) {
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

        @Override
        public int getItemViewType(int i) {
            return IGNORE_ITEM_VIEW_TYPE;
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
            return rows.get(i);
        }
    }
}
