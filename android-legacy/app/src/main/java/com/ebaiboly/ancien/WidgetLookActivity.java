package com.ebaiboly.ancien;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Calendar;

/**
 * "Lokon'ny widget" (WidgetLookScreen.tsx, LookGrid in LookPicker.tsx): a live
 * preview and the Fond / Soratra tabs stay on top, the chosen tab's settings
 * scroll under them. Every pick is saved and reaches the widget at once. From
 * the widget's own sliders, "Vita" goes back to the home screen.
 */
public class WidgetLookActivity extends Activity {
    private static final int PICK = 1;
    private static final String[] TABS = {"Fond", "Soratra"};
    private static final String[][] FONTS = {{"serif", "Klasika"}, {"sans", "Maoderina"}, {"italic", "Mitongilana"}};
    private static final String[] SIZE_LABELS = {"A\u2212", "A", "A+", "A++"};
    private static final String[][] INKS = {{"auto", "Ho azy"}, {"white", "Fotsy"}, {"dark", "Mainty"}};

    private final Background worker = new Background(), photos = new Background();
    private Palette p;
    private Earth e;
    private FrameLayout body;
    private LinearLayout preview, settings;
    private SegmentedToggle tabs;
    private int tab;
    private WidgetLook look;
    private WidgetLook.Text text;
    /** The photo, kept while a colour is chosen so that it is one tap away. */
    private Bitmap photo;
    private Widget.Day today;

    @Override
    protected void onCreate(Bundle s) {
        super.onCreate(s);
        p = Palette.of(this);
        e = new Earth(this);
        look = WidgetLook.load(this);
        text = WidgetLook.Text.load(this);
        if (look.photo) photo = readPhoto();
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(e.ground);
        if (Build.VERSION.SDK_INT >= 14) root.setFitsSystemWindows(true);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.addView(e.header(this, "Sakafom-panahy"));
        body = new FrameLayout(this);
        column.addView(body, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 0, 1));
        root.addView(column);
        Ui.blueLightVeil(root, p);
        setContentView(root);
        layout();

        worker.later(new Background.Task() {
            public void loading() {
            }

            public Object work() {
                return Widget.today(WidgetLookActivity.this);
            }

            public void show(Object result) {
                today = (Widget.Day) result;
                showPreview();
            }
        }, 0);
    }

    @Override
    public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        layout();
    }

    private Bitmap readPhoto() {
        return WidgetLook.decode(WidgetLook.photoFile(this), getResources().getDisplayMetrics().widthPixels,
                Ui.dp(this, 200), true);
    }

    // ---- The page ----

    private void layout() {
        body.removeAllViews();
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.VERTICAL);
        top.setPadding(e.side(16), Ui.dp(this, 16), e.side(16), Ui.dp(this, 8));
        preview = new LinearLayout(this);
        preview.setOrientation(LinearLayout.VERTICAL);
        preview.setMinimumHeight(Ui.dp(this, 160));
        top.addView(preview);
        tabs = new SegmentedToggle(this, p, TABS, new SegmentedToggle.Listener() {
            public void onChange(int index) {
                if (index == tab) return;
                tab = index;
                showSettings(true);
            }
        }, getResources().getDisplayMetrics().widthPixels - 2 * e.side(16));
        top.addView(tabs.view);
        col.addView(top);

        ScrollView sv = new ScrollView(this);
        sv.setVerticalFadingEdgeEnabled(false);
        settings = new LinearLayout(this);
        settings.setOrientation(LinearLayout.VERTICAL);
        settings.setPadding(e.side(16), Ui.dp(this, 16), e.side(16), Ui.dp(this, 24));
        sv.addView(settings);
        col.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 0, 1));

        View rule = new View(this);
        rule.setBackgroundColor(e.line);
        col.addView(rule, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 1));
        View done = SheetDialog.filled(this, p, "Vita", new Runnable() {
            public void run() {
                if (getIntent().getBooleanExtra("fromWidget", false)) moveTaskToBack(true);
                finish();
            }
        });
        LinearLayout footer = new LinearLayout(this);
        footer.setPadding(e.side(16), Ui.dp(this, 12), e.side(16), Ui.dp(this, 12));
        footer.addView(done, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        col.addView(footer);
        body.addView(col);
        showPreview();
        showSettings(true);
    }

    private LinearLayout.LayoutParams gap(int top, int bottom) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, top);
        lp.bottomMargin = Ui.dp(this, bottom);
        return lp;
    }

    /** The look as a rounded background. */
    private final class Card extends Drawable {
        private final WidgetLook look;
        private final float radius;

        Card(WidgetLook look, float radiusDp) {
            this.look = look;
            radius = Ui.dp(WidgetLookActivity.this, radiusDp);
        }

        @Override
        public void draw(Canvas c) {
            c.save();
            c.translate(getBounds().left, getBounds().top);
            look.paint(c, getBounds().width(), getBounds().height(), radius, photo);
            c.restore();
        }

        @Override
        public void setAlpha(int alpha) {
        }

        @Override
        public void setColorFilter(ColorFilter f) {
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    /** What the home screen shows right now. */
    private void showPreview() {
        WidgetLook shown = WidgetLook.shown(this, look, text);
        preview.removeAllViews();
        preview.setBackgroundDrawable(new Card(shown, 24));
        int pad = Ui.dp(this, 14);
        preview.setPadding(pad, pad, pad, pad);

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView badge = Ui.text(this, Widget.dateLabel(Calendar.getInstance()).toUpperCase(), 10, shown.text, true);
        badge.setPadding(Ui.dp(this, 9), Ui.dp(this, 2), Ui.dp(this, 9), Ui.dp(this, 2));
        badge.setBackgroundDrawable(Ui.rounded(this, Palette.alpha(shown.text, 0.15f), 999, 0));
        if (Build.VERSION.SDK_INT >= 21) badge.setLetterSpacing(0.1f);
        top.addView(badge);
        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        if (today != null && today.verse != null) {
            top.addView(icon(today.favorite ? R.drawable.ic_widget_heart_filled : R.drawable.ic_widget_heart, shown.text,
                    18));
        }
        preview.addView(top);

        TextView verse = Ui.text(this, today == null ? "" : today.verse != null ? "\u201C" + today.text + "\u201D"
                : today.text, 15 * text.scale, shown.text, false);
        verse.setTypeface(face(text.font), style(text.font));
        Ui.lineHeight(verse, 21 * text.scale);
        verse.setMaxLines(7);
        verse.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams vl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        vl.topMargin = vl.bottomMargin = Ui.dp(this, 10);
        preview.addView(verse, vl);

        View rule = new View(this);
        rule.setBackgroundColor(Palette.alpha(shown.text, 0.2f));
        preview.addView(rule, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 1));
        LinearLayout bottom = new LinearLayout(this);
        bottom.setGravity(Gravity.CENTER_VERTICAL);
        bottom.addView(Ui.text(this, today == null ? "" : today.ref, 12, shown.accent, true));
        TextView tag = Ui.text(this, "MG1865", 9, shown.text, true);
        tag.setPadding(Ui.dp(this, 3), 0, Ui.dp(this, 3), 0);
        tag.setBackgroundDrawable(Ui.rounded(this, Palette.alpha(shown.text, 0.1f), 4, 0));
        LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        gl.leftMargin = gl.rightMargin = Ui.dp(this, 6);
        bottom.addView(tag, gl);
        TextView mode = Ui.text(this, today == null ? "" : today.label.toUpperCase(), 10,
                Palette.alpha(shown.text, 0.7f), true);
        mode.setSingleLine(true);
        mode.setEllipsize(TextUtils.TruncateAt.END);
        mode.setGravity(Gravity.RIGHT);
        mode.setPadding(0, 0, Ui.dp(this, 6), 0);
        bottom.addView(mode, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        bottom.addView(icon(R.drawable.ic_widget_tune, Palette.alpha(shown.text, 0.7f), 14));
        preview.addView(bottom, gap(6, 0));
    }

    private ImageView icon(int res, int color, int sizeDp) {
        ImageView v = new ImageView(this);
        v.setImageBitmap(Widget.icon(this, res, color, sizeDp));
        v.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, sizeDp), Ui.dp(this, sizeDp)));
        return v;
    }

    private static Typeface face(String font) {
        return "sans".equals(font) ? Typeface.DEFAULT : Typeface.SERIF;
    }

    private static int style(String font) {
        return "italic".equals(font) ? Typeface.ITALIC : Typeface.NORMAL;
    }

    // ---- Settings ----

    private void showSettings(boolean fromTop) {
        tabs.select(tab);
        settings.removeAllViews();
        if (tab == 0) backgrounds();
        else texts();
        if (fromTop) ((ScrollView) settings.getParent()).scrollTo(0, 0);
    }

    private void apply(WidgetLook next) {
        look = next;
        next.save(this);
        showPreview();
        showSettings(false);
    }

    /** LookGrid: the photo, the ready-made looks, the palette in rainbow order; then the night switch. */
    private void backgrounds() {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(Ui.dp(this, 64));
        int pad = Ui.dp(this, 10);
        row.setPadding(pad, pad, pad, pad);
        row.setBackgroundDrawable(ring(e.card, look.photo, 14));
        TextView thumb = Ui.centered(this, photo == null ? "+" : "", 18, e.ink, true);
        thumb.setBackgroundDrawable(photo == null ? Ui.rounded(this, e.chip, 10, 0) : new Card(WidgetLook.forPhoto(), 10));
        row.addView(thumb, new LinearLayout.LayoutParams(Ui.dp(this, 56), Ui.dp(this, 44)));
        TextView label = Ui.text(this, "Misafidiana sary atao fond ny widget", 15, e.ink, true);
        label.setPadding(Ui.dp(this, 12), 0, 0, 0);
        row.addView(label, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        row.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                // The photo chosen before comes back first; a second tap changes it.
                if (photo != null && !look.photo) apply(WidgetLook.forPhoto());
                else pickPhoto();
            }
        });
        settings.addView(row);

        Flow cards = new Flow(this, 10);
        for (final WidgetLook preset : WidgetLook.PRESETS) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setGravity(Gravity.CENTER);
            card.setBackgroundDrawable(ring(preset.background, look.is(preset), 12));
            card.addView(bar(preset.text), new LinearLayout.LayoutParams(Ui.dp(this, 30), Ui.dp(this, 4)));
            LinearLayout.LayoutParams ref = new LinearLayout.LayoutParams(Ui.dp(this, 16), Ui.dp(this, 4));
            ref.topMargin = Ui.dp(this, 5);
            card.addView(bar(preset.accent), ref);
            cards.addView(sized(card, 62, 44, preset));
        }
        settings.addView(cards, gap(20, 0));

        Flow circles = new Flow(this, 10);
        for (WidgetLook.Swatch s : WidgetLook.palette(this)) {
            boolean on = look.is(s.look);
            TextView circle = Ui.centered(this, on ? "\u2713" : "", 18, s.look.text, true);
            circle.setContentDescription(s.name);
            circle.setBackgroundDrawable(ring(s.look.background, on, 22));
            circles.addView(sized(circle, 44, 44, s.look));
        }
        settings.addView(circles, gap(20, 0));

        LinearLayout dark = new LinearLayout(this);
        dark.setGravity(Gravity.CENTER_VERTICAL);
        pad = Ui.dp(this, 14);
        dark.setPadding(pad, pad, pad, pad);
        dark.setBackgroundDrawable(Ui.rounded(this, e.card, 14, e.line));
        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        words.addView(Ui.text(this, "Mode sombre", 15, e.ink, true));
        TextView hint = Ui.text(this, "Maizina koa ny widget rehefa mode sombre ny finday.", 14, e.muted, false);
        Ui.lineHeight(hint, 20);
        words.addView(hint, gap(2, 0));
        dark.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        final boolean follow = WidgetLook.followDark(this);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(Ui.dp(this, 52), Ui.dp(this, 32));
        sl.leftMargin = Ui.dp(this, 12);
        dark.addView(new Toggle(this, follow, follow ? e.accentText : e.edge, e.card), sl);
        dark.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                WidgetLook.setFollowDark(WidgetLookActivity.this, !follow);
                showPreview();
                showSettings(false);
            }
        });
        settings.addView(dark, gap(20, 0));
    }

    private Drawable ring(int fill, boolean on, float radius) {
        return e.framed(fill, on ? e.accentText : e.line, on ? 3 : 1, radius);
    }

    private View bar(int color) {
        View v = new View(this);
        v.setBackgroundDrawable(Ui.rounded(this, color, 2, 0));
        return v;
    }

    /** A swatch of a fixed size (Flow asks its children what they want). */
    private View sized(View swatch, int w, int h, final WidgetLook choice) {
        LinearLayout box = new LinearLayout(this);
        box.addView(swatch, new LinearLayout.LayoutParams(Ui.dp(this, w), Ui.dp(this, h)));
        box.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                apply(choice);
            }
        });
        return box;
    }

    private void texts() {
        settings.addView(title("Karazana soratra"), gap(0, 8));
        LinearLayout fonts = new LinearLayout(this);
        for (int i = 0; i < FONTS.length; i++) {
            final String font = FONTS[i][0];
            LinearLayout tile = new LinearLayout(this);
            tile.setOrientation(LinearLayout.VERTICAL);
            tile.setGravity(Gravity.CENTER);
            tile.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
            tile.setBackgroundDrawable(choice(font.equals(text.font), 14));
            TextView sample = Ui.centered(this, "Abc", 20, e.ink, false);
            sample.setTypeface(face(font), style(font));
            tile.addView(sample);
            tile.addView(Ui.centered(this, FONTS[i][1], 12, e.muted, false), gap(2, 0));
            onPick(tile, new WidgetLook.Text(text.scale, font, text.ink));
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            if (i > 0) tl.leftMargin = Ui.dp(this, 8);
            fonts.addView(tile, tl);
        }
        settings.addView(fonts, gap(0, 20));

        settings.addView(title("Haben'ny soratra"), gap(0, 8));
        Flow sizes = new Flow(this, 8);
        for (int i = 0; i < SIZE_LABELS.length; i++) {
            float scale = WidgetLook.Text.SCALES[i];
            View v = option(SIZE_LABELS[i], 13 + 2 * i, 0, scale == text.scale);
            v.setContentDescription(Math.round(scale * 100) + "%");
            onPick(v, new WidgetLook.Text(scale, text.font, text.ink));
            sizes.addView(v);
        }
        settings.addView(sizes, gap(0, 20));

        settings.addView(title("Lokon'ny soratra"), gap(0, 8));
        Flow inks = new Flow(this, 8);
        for (String[] ink : INKS) {
            View v = option(ink[1], 15, ink[0].equals("white") ? 0xFFFFFFFF : ink[0].equals("dark") ? 0xFF1B1B1B : 0,
                    ink[0].equals(text.ink));
            onPick(v, new WidgetLook.Text(text.scale, text.font, ink[0]));
            inks.addView(v);
        }
        settings.addView(inks, gap(0, 20));
    }

    private TextView title(String s) {
        return Ui.text(this, s, 15, e.ink, true);
    }

    /** Same cards as Teny ho anao: the accent's outline and wash when chosen. */
    private Drawable choice(boolean on, float radius) {
        return e.framed(on ? e.accentTint : e.card, on ? e.accentText : e.line, 1.5f, radius);
    }

    /** A pill: an ink's dot (0 for none) and its words. */
    private View option(String label, float size, int dot, boolean on) {
        LinearLayout v = new LinearLayout(this);
        v.setGravity(Gravity.CENTER_VERTICAL);
        v.setMinimumHeight(Ui.dp(this, 44));
        v.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), 0);
        v.setBackgroundDrawable(choice(on, 22));
        if (dot != 0) {
            View d = new View(this);
            d.setBackgroundDrawable(Ui.rounded(this, dot, 8, e.edge));
            LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(Ui.dp(this, 16), Ui.dp(this, 16));
            dl.rightMargin = Ui.dp(this, 8);
            v.addView(d, dl);
        }
        v.addView(Ui.text(this, label, size, e.ink, true));
        return v;
    }

    private void onPick(View v, final WidgetLook.Text next) {
        v.setOnClickListener(new View.OnClickListener() {
            public void onClick(View view) {
                text = next;
                next.save(WidgetLookActivity.this);
                showPreview();
                showSettings(false);
            }
        });
    }

    // ---- The photo ----

    private void pickPhoto() {
        try {
            startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), PICK);
        } catch (ActivityNotFoundException ex) {
            // no gallery on this phone
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        if (request != PICK || result != RESULT_OK || data == null || data.getData() == null) return;
        final Uri uri = data.getData();
        photos.later(new Background.Task() {
            public void loading() {
            }

            public Object work() {
                return WidgetLook.importPhoto(WidgetLookActivity.this, uri,
                        WidgetLook.photoFile(WidgetLookActivity.this)) ? readPhoto() : null;
            }

            public void show(Object picked) {
                if (picked == null) return;
                photo = (Bitmap) picked;
                apply(WidgetLook.forPhoto());
            }
        }, 0);
    }
}
