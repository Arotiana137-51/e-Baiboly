package com.ebaiboly.ancien;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AlphaAnimation;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * "Zarao" (ShareCardModal.tsx, LookStrip and LookPager in LookPicker.tsx): the
 * card takes all the room the controls leave, beside them in landscape. Under
 * it the number of verses, the photo and the first colours, "Zarao"; "Loko"
 * swaps these for every colour, nine a page. Verses go out as a picture only.
 */
public class ShareActivity extends Activity {
    private static final int PICK = 1, SEND = 2, PAGE = 9;
    private final Background worker = new Background();
    private Palette p;
    private ShareCard card;
    private List<WidgetLook> swatches;
    private List<String> names;
    private View stage, close;
    private LinearLayout controls;
    /** The page of colours open, -1 for the strip. */
    private int page = -1;
    private boolean busy, sent, left;

    @Override
    protected void onCreate(Bundle s) {
        super.onCreate(s);
        p = Palette.of(this);
        Intent i = getIntent();
        try {
            card = i.hasExtra("hymn") ? ShareCard.hymn(this, i.getStringExtra("hymn"), i.getIntExtra("stanza", 1))
                    : ShareCard.bible(this, i.getIntExtra("book", 1), i.getStringExtra("bookName"),
                    i.getIntExtra("chapter", 1), i.getIntExtra("verse", 1),
                    "jesoa".equals(getSharedPreferences(Palette.PREFS, MODE_PRIVATE).getString("jesus_name", "jesosy")));
        } catch (IOException e) {
            card = null;
        }
        if (card == null || card.items.isEmpty()) {
            finish();
            return;
        }
        // SWATCHES: the default and the dark look, the palette from its bright hues, the earth tones last.
        swatches = new ArrayList<WidgetLook>();
        names = new ArrayList<String>();
        swatch(WidgetLook.PRESETS[0], null);
        swatch(WidgetLook.PRESETS[1], null);
        for (WidgetLook.Swatch w : WidgetLook.palette(this)) swatch(WidgetLook.forCard(w.look.background), w.name);
        swatch(WidgetLook.PRESETS[2], null);
        swatch(WidgetLook.PRESETS[3], null);
        layout();
    }

    private void swatch(WidgetLook look, String name) {
        swatches.add(look);
        names.add(name);
    }

    @Override
    public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        layout();
    }

    @Override
    public boolean onKeyDown(int code, KeyEvent e) {
        if (code == KeyEvent.KEYCODE_BACK && page >= 0) {
            open(-1);
            return true;
        }
        return super.onKeyDown(code, e);
    }

    // ---- The page ----

    private void layout() {
        float width = Ui.screenDp(this, true);
        boolean landscape = width > Ui.screenDp(this, false);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(p.backgroundSecondary);
        if (Build.VERSION.SDK_INT >= 14) root.setFitsSystemWindows(true);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(0, 0, 0, Ui.dp(this, 12));
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.RIGHT);
        top.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), 0);
        close = Ui.centered(this, "×", 30, p.textSecondary, false);
        close.setContentDescription("Hidio");
        close.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                finish();
            }
        });
        top.addView(close, new LinearLayout.LayoutParams(Ui.dp(this, 48), Ui.dp(this, 48)));
        column.addView(top);

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(landscape ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        stage = new Stage(this);
        LinearLayout.LayoutParams sl = landscape ? new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.FILL_PARENT, 1)
                : new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 0, 1);
        sl.leftMargin = sl.rightMargin = Ui.dp(this, 16);
        body.addView(stage, sl);
        controls = new LinearLayout(this);
        controls.setOrientation(LinearLayout.VERTICAL);
        controls.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), 0);
        ScrollView sv = new ScrollView(this);
        sv.setVerticalFadingEdgeEnabled(false);
        sv.addView(controls);
        body.addView(sv, landscape ? new LinearLayout.LayoutParams(Ui.dp(this, Math.min(400, width * 0.5f)),
                ViewGroup.LayoutParams.FILL_PARENT) : new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        column.addView(body, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 0, 1));
        root.addView(column);
        Ui.blueLightVeil(root, p);
        setContentView(root);
        Ui.statusBar(this, p.backgroundSecondary);
        fill();
    }

    /** The card, whole, with 14 dp corners. */
    private final class Stage extends View {
        private Bitmap shown;

        Stage(Context c) {
            super(c);
            if (Build.VERSION.SDK_INT >= 21) {
                // ShareCardModal preview: elevation 6 around the card, not the whole view.
                setElevation(Ui.dp(c, 6));
                setOutlineProvider(new android.view.ViewOutlineProvider() {
                    @Override
                    public void getOutline(View v, android.graphics.Outline o) {
                        float scale = Math.min((float) v.getWidth() / ShareCard.WIDTH, (float) v.getHeight() / ShareCard.HEIGHT);
                        int w = Math.round(ShareCard.WIDTH * scale), h = Math.round(ShareCard.HEIGHT * scale);
                        int l = (v.getWidth() - w) / 2, t = (v.getHeight() - h) / 2;
                        o.setRoundRect(l, t, l + w, t + h, Ui.dp(v.getContext(), 14));
                    }
                });
            }
        }

        void changed() {
            shown = null;
            invalidate();
        }

        @Override
        protected void onSizeChanged(int w, int h, int ow, int oh) {
            changed();
            if (Build.VERSION.SDK_INT >= 21) invalidateOutline();
        }

        @Override
        protected void onDraw(Canvas c) {
            float scale = Math.min((float) getWidth() / ShareCard.WIDTH, (float) getHeight() / ShareCard.HEIGHT);
            int w = Math.round(ShareCard.WIDTH * scale), h = Math.round(ShareCard.HEIGHT * scale);
            if (w < 1 || h < 1) return;
            if (shown == null) {
                // Once per change: text shadows are slow to draw on an old phone.
                shown = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                Canvas into = new Canvas(shown);
                into.scale(scale, scale);
                card.draw(into);
            }
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            paint.setShader(new android.graphics.BitmapShader(shown, android.graphics.Shader.TileMode.CLAMP,
                    android.graphics.Shader.TileMode.CLAMP));
            c.translate((getWidth() - w) / 2f, (getHeight() - h) / 2f);
            float r = Ui.dp(ShareActivity.this, 14);
            c.drawRoundRect(new RectF(0, 0, w, h), r, r, paint);
        }
    }

    private void redraw() {
        ((Stage) stage).changed();
        fill();
    }

    private void open(int to) {
        page = to;
        fill();
    }

    /** themeFill: the theme colour, darkened just enough for white to read on it. */
    private int themeFill() {
        int fill = p.navBackground;
        for (int step = 1; ColorMath.contrast(fill, 0xFFFFFFFF) < 4.5 && step <= 20; step++) {
            fill = ColorMath.mix(p.navBackground, false, step / 20f);
        }
        return fill;
    }

    private LinearLayout.LayoutParams gap(int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, top);
        return lp;
    }

    private void fill() {
        controls.removeAllViews();
        // "Hidio" closes the colours; a cross that dropped the whole share there would surprise.
        close.setVisibility(page >= 0 ? View.INVISIBLE : View.VISIBLE);
        int fill = themeFill();
        if (page >= 0) {
            controls.addView(Ui.text(this, "Fond", 13, p.textSecondary, true));
            controls.addView(pager(fill), gap(14));
            controls.addView(button("Hidio", p.dark ? Palette.readableAccent(fill, p.backgroundSecondary) : fill, 0, fill,
                    new Runnable() {
                        public void run() {
                            open(-1);
                        }
                    }), gap(14));
            return;
        }
        controls.addView(stepper());
        controls.addView(strip(fill), gap(14));
        controls.addView(button("Zarao", 0xFFFFFFFF, fill, 0, new Runnable() {
            public void run() {
                share();
            }
        }), gap(14));
    }

    private View button(String label, int ink, int fill, int border, final Runnable run) {
        TextView b = Ui.centered(this, label, 16, ink, true);
        b.setMinHeight(Ui.dp(this, 48));
        GradientDrawable d = Ui.rounded(this, fill, 24, 0);
        if (border != 0) d.setStroke(Ui.dp(this, 1.5f), ink);
        b.setBackgroundDrawable(d);
        Ui.dimWhenPressed(b);
        b.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                run.run();
            }
        });
        return b;
    }

    private static void fade(View v, float alpha) {
        AlphaAnimation a = new AlphaAnimation(alpha, alpha);
        a.setFillAfter(true);
        v.startAnimation(a);
    }

    /** "- 3 andininy +": how many, from the touched one. */
    private View stepper() {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER);
        row.addView(step("−", "Esory andininy iray", -1));
        TextView n = Ui.centered(this, card.count + " andininy", 17, p.textPrimary, true);
        n.setMinWidth(Ui.dp(this, 110));
        LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        nl.leftMargin = nl.rightMargin = Ui.dp(this, 14);
        row.addView(n, nl);
        row.addView(step("+", "Ampio andininy iray", 1));
        return row;
    }

    private View step(String glyph, String name, final int by) {
        TextView b = Ui.centered(this, glyph, 22, p.textPrimary, true);
        b.setContentDescription(name);
        b.setBackgroundDrawable(Ui.rounded(this, 0, 22, p.divider));
        b.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));
        final int next = card.count + by;
        if (next < 1 || next > card.items.size()) {
            fade(b, 0.35f);
        } else {
            b.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    card.count = next;
                    redraw();
                }
            });
        }
        return b;
    }

    private int chosen() {
        for (int i = 0; i < swatches.size(); i++) if (card.look.is(swatches.get(i))) return i;
        return -1;
    }

    /** The photo, as many colours as fit (one picked further on takes the last place), and "every colour". */
    private View strip(final int fill) {
        final LinearLayout strip = new LinearLayout(this);
        View photo = tile(card.look.photo, p.tertiary(), p.divider, card.photo == null
                ? new MenuIcons.Icon(this, MenuIcons.PHOTO, p.textPrimary) : new Thumb(this), "Sary", new Runnable() {
            public void run() {
                // The photo chosen before comes back first; a second tap changes it.
                if (card.photo != null && !card.look.photo) {
                    card.look = WidgetLook.forPhoto();
                    redraw();
                } else if (!busy) {
                    pickPhoto();
                }
            }
        });
        strip.addView(photo);
        float width = Ui.screenDp(this, true) > Ui.screenDp(this, false) ? Math.min(400, Ui.screenDp(this, true) * 0.5f)
                : Ui.screenDp(this, true);
        int fit = Math.max(3, (int) ((width - 32 - 2 * 56 - 8) / (44 + 8))), chosen = chosen();
        for (int i = 0; i < fit; i++) {
            strip.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
            View c = circle(i == fit - 1 && chosen >= fit ? chosen : i, 44);
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44));
            cl.topMargin = Ui.dp(this, 4);
            strip.addView(c, cl);
        }
        strip.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        strip.addView(tile(false, fill, fill, new Dots(this), "Loko", new Runnable() {
            public void run() {
                open(Math.max(0, chosen() / PAGE));
            }
        }));
        return strip;
    }

    private View tile(boolean on, int fill, int border, View inside, String label, final Runnable run) {
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER_HORIZONTAL);
        FrameLayout tile = new FrameLayout(this);
        GradientDrawable d = Ui.rounded(this, fill, 12, 0);
        d.setStroke(Ui.dp(this, on ? 3 : 1), on ? p.accent : border);
        tile.setBackgroundDrawable(d);
        tile.addView(inside, inside instanceof Thumb ? new FrameLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                ViewGroup.LayoutParams.FILL_PARENT) : new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        column.addView(tile, new LinearLayout.LayoutParams(Ui.dp(this, 52), Ui.dp(this, 52)));
        TextView t = Ui.centered(this, label, 13, p.textPrimary, true);
        t.setSingleLine(true);
        t.setPadding(0, Ui.dp(this, 4), 0, 0);
        column.addView(t);
        column.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 56), ViewGroup.LayoutParams.WRAP_CONTENT));
        column.setContentDescription(label);
        column.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                run.run();
            }
        });
        return column;
    }

    /** The chosen photo in its tile. */
    private final class Thumb extends View {
        Thumb(Context c) {
            super(c);
        }

        @Override
        protected void onDraw(Canvas c) {
            int in = Ui.dp(ShareActivity.this, card.look.photo ? 3 : 1);
            c.translate(in, in);
            WidgetLook.forPhoto().paint(c, getWidth() - 2 * in, getHeight() - 2 * in, Ui.dp(ShareActivity.this, 10),
                    card.photo);
        }
    }

    /** Nine white dots: "every colour". */
    private static final class Dots extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        Dots(Context c) {
            super(c);
            paint.setColor(0xFFFFFFFF);
        }

        @Override
        protected void onMeasure(int w, int h) {
            setMeasuredDimension(Ui.dp(getContext(), 21), Ui.dp(getContext(), 21));
        }

        @Override
        protected void onDraw(Canvas c) {
            float u = getResources().getDisplayMetrics().density;
            for (int i = 0; i < 9; i++) c.drawCircle((i % 3 * 8 + 2.5f) * u, (i / 3 * 8 + 2.5f) * u, 2.5f * u, paint);
        }
    }

    private View circle(final int index, int size) {
        WidgetLook look = swatches.get(index);
        boolean on = card.look.is(look);
        TextView c = Ui.centered(this, on ? "✓" : "", 18, look.text, true);
        c.setContentDescription(names.get(index));
        GradientDrawable d = Ui.rounded(this, look.background, size / 2f, 0);
        d.setStroke(Ui.dp(this, on ? 3 : 1), on ? p.accent : p.divider);
        c.setBackgroundDrawable(d);
        c.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                card.look = swatches.get(index);
                // A colour picked among all is the choice made: back to "Zarao".
                page = -1;
                redraw();
            }
        });
        return c;
    }

    // ---- Every colour, three by three ----

    private View pager(int fill) {
        final int pages = (swatches.size() + PAGE - 1) / PAGE;
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(arrow(-1, pages, fill));
        LinearLayout grid = new Swiped(this, pages);
        grid.setOrientation(LinearLayout.VERTICAL);
        for (int r = 0; r < 3; r++) {
            LinearLayout line = new LinearLayout(this);
            for (int i = 0; i < 3; i++) {
                int index = page * PAGE + r * 3 + i;
                LinearLayout cell = new LinearLayout(this);
                cell.setGravity(Gravity.CENTER);
                cell.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
                // An empty place keeps the last page as high as the others.
                cell.addView(index < swatches.size() ? circle(index, 48) : new View(this),
                        new LinearLayout.LayoutParams(Ui.dp(this, 48), Ui.dp(this, 48)));
                line.addView(cell, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            }
            grid.addView(line);
        }
        row.addView(grid, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        row.addView(arrow(1, pages, fill));
        box.addView(row);
        LinearLayout dots = new LinearLayout(this);
        dots.setGravity(Gravity.CENTER);
        for (int i = 0; i < pages; i++) {
            View d = new View(this);
            d.setBackgroundDrawable(Ui.rounded(this, i == page ? fill : p.divider, 4, 0));
            LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(Ui.dp(this, 8), Ui.dp(this, 8));
            if (i > 0) dl.leftMargin = Ui.dp(this, 8);
            dots.addView(d, dl);
        }
        box.addView(dots, gap(12));
        return box;
    }

    /** A sideways swipe turns the page too. */
    private final class Swiped extends LinearLayout {
        private final int pages;
        private float downX;

        Swiped(Context c, int pages) {
            super(c);
            this.pages = pages;
        }

        @Override
        public boolean onInterceptTouchEvent(MotionEvent e) {
            if (e.getAction() == MotionEvent.ACTION_DOWN) downX = e.getX();
            return e.getAction() == MotionEvent.ACTION_MOVE && Math.abs(e.getX() - downX) > Ui.dp(ShareActivity.this, 16);
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            if (e.getAction() == MotionEvent.ACTION_UP) {
                float by = e.getX() - downX;
                int to = page + (by < 0 ? 1 : -1);
                if (Math.abs(by) > Ui.dp(ShareActivity.this, 40) && to >= 0 && to < pages) open(to);
            }
            return true;
        }
    }

    private View arrow(final int by, int pages, int fill) {
        final boolean back = by < 0;
        View a = new View(this) {
            @Override
            protected void onDraw(Canvas c) {
                float u = getResources().getDisplayMetrics().density, x = getWidth() / 2f, y = getHeight() / 2f;
                float tip = back ? -4 * u : 4 * u;
                Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
                line.setColor(0xFFFFFFFF);
                line.setStyle(Paint.Style.STROKE);
                line.setStrokeWidth(3 * u);
                Path chevron = new Path();
                chevron.moveTo(x - tip, y - 8 * u);
                chevron.lineTo(x + tip, y);
                chevron.lineTo(x - tip, y + 8 * u);
                c.drawPath(chevron, line);
            }
        };
        a.setContentDescription(back ? "Pejy teo aloha" : "Pejy manaraka");
        a.setBackgroundDrawable(Ui.rounded(this, fill, 12, 0));
        a.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 36), Ui.dp(this, 44)));
        final int to = page + by;
        if (to < 0 || to >= pages) {
            fade(a, 0.3f);
        } else {
            a.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    open(to);
                }
            });
        }
        return a;
    }

    // ---- The photo, and sending ----

    private File photoFile() {
        return new File(getCacheDir(), "share-photo.jpg");
    }

    private void pickPhoto() {
        try {
            startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), PICK);
        } catch (ActivityNotFoundException e) {
            // no gallery on this phone
        }
    }

    private void share() {
        if (busy) return;
        busy = true;
        final ShareCard now = card.copy();
        worker.later(new Background.Task() {
            public void loading() {
            }

            public Object work() {
                Bitmap b = now.picture();
                return b == null ? null : SharedPicture.put(ShareActivity.this, b);
            }

            public void show(Object uri) {
                busy = false;
                if (uri == null) return;
                Intent send = new Intent(Intent.ACTION_SEND).setType("image/png")
                        .putExtra(Intent.EXTRA_STREAM, (Uri) uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                try {
                    sent = true;
                    left = false;
                    startActivityForResult(Intent.createChooser(send, "Zarao"), SEND);
                } catch (ActivityNotFoundException e) {
                    sent = false;
                }
            }
        }, 0);
    }

    // The chooser only covers this screen; an app picked in it replaces it.
    @Override
    protected void onStop() {
        super.onStop();
        if (sent) left = true;
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (sent && left) finish();
        sent = false;
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        if (request != PICK || result != RESULT_OK || data == null || data.getData() == null) return;
        final Uri uri = data.getData();
        busy = true;
        worker.later(new Background.Task() {
            public void loading() {
            }

            public Object work() {
                return WidgetLook.importPhoto(ShareActivity.this, uri, photoFile())
                        ? WidgetLook.decode(photoFile(), ShareCard.WIDTH * 2, ShareCard.HEIGHT * 2, true) : null;
            }

            public void show(Object picked) {
                busy = false;
                if (picked == null) return;
                card.photo = (Bitmap) picked;
                card.look = WidgetLook.forPhoto();
                redraw();
            }
        }, 0);
    }
}
