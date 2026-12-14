package com.ebaiboly.ancien;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.PorterDuff;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.AbsoluteSizeSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.text.style.TypefaceSpan;
import android.view.View;
import android.widget.RemoteViews;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * Home-screen daily verse widget (DailyVerseWidgetProvider.kt and the feed of
 * dailyVerseWidget.ts): the date badge, the heart, the day's verse, its
 * reference, MG1865 and the mode. The verse is a "Teny ho anao" plan's when
 * one is live and shown on the widget, the check-in card on a check-in day,
 * else the calendar's. The RN app writes two months of days into a file the
 * widget reads; here the widget works today out itself, with the app's code.
 *
 * Android 1.6 RemoteViews can't tint or recolour a view: the card, the icons
 * and the divider are painted into bitmaps, and before Android 8 (no
 * autoSize) the verse's size travels as a span. The look is WidgetLook's; the
 * night one, read at each refresh. Refreshed every 30 minutes by the
 * launcher (widget_daily_verse_info) and whenever the app changes what it
 * shows (favorites, Teny ho anao, leaving the reader).
 */
public class Widget extends AppWidgetProvider {
    private static final String[] DAY_SHORT = {"Alh", "Alt", "Tal", "Alr", "Alk", "Zom", "Sab"};
    private static final String[] MONTH_SHORT = {"Jan", "Feb", "Mar", "Apr", "Mey", "Jon", "Jol", "Aog", "Sep", "Okt",
            "Nov", "Des"};
    private static final float CORNER_RADIUS_DP = 24;
    private static final int MAX_BITMAP_EDGE = 1400;

    @Override
    public void onUpdate(Context c, AppWidgetManager manager, int[] ids) {
        for (int id : ids) manager.updateAppWidget(id, responsive(c, options(manager, id)));
    }

    // Android 4.1 and later: re-bound for the new size.
    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager manager, int id, Bundle options) {
        manager.updateAppWidget(id, responsive(c, options));
    }

    private static Bundle options(AppWidgetManager manager, int id) {
        return Build.VERSION.SDK_INT >= 16 ? manager.getAppWidgetOptions(id) : null;
    }

    /** Re-renders every placed widget (refreshAll); nothing to do when none is placed. */
    static void refresh(Context c) {
        AppWidgetManager manager = AppWidgetManager.getInstance(c);
        int[] ids = manager == null ? null : manager.getAppWidgetIds(new ComponentName(c, Widget.class));
        if (ids == null) return;
        for (int id : ids) manager.updateAppWidget(id, responsive(c, options(manager, id)));
    }

    // ---- The day (WidgetDay) ----

    static final class Day {
        String ref, text, label, dateLabel;
        /** The verse, for the heart and the tap; null on a check-in day. */
        LifeSituations.Verse verse;
        boolean favorite;
    }

    private static boolean jesoa(Context c) {
        return "jesoa".equals(c.getSharedPreferences(Palette.PREFS, Context.MODE_PRIVATE)
                .getString("jesus_name", "jesosy"));
    }

    /** dateLabel: "Tal 15 Sep". */
    static String dateLabel(Calendar d) {
        return DAY_SHORT[d.get(Calendar.DAY_OF_WEEK) - 1] + " " + d.get(Calendar.DAY_OF_MONTH) + " "
                + MONTH_SHORT[d.get(Calendar.MONTH)];
    }

    /** Today's entry, null when the Bible is not ready yet (the RN widget's "no feed"). */
    static Day today(Context c) {
        if (!Db.ready(c)) return null;
        try {
            LifeSituations plans = TenyStore.plans(c);
            TenyStore.State s = TenyStore.load(c, plans);
            int today = TenyStore.today();
            List<LifeSituations.Active> situations = s.onWidget ? s.situations
                    : new ArrayList<LifeSituations.Active>();
            Day d = new Day();
            d.dateLabel = dateLabel(Calendar.getInstance());
            // Deliberately generic: whoever glances at the home screen must not learn the situation.
            if (plans.isCheckInDay(today, situations)) {
                d.ref = "Teny ho anao";
                d.text = "Mbola mety aminao ve ireo teny ireo? Tsindrio eto raha hamaly.";
                d.label = "";
                return d;
            }
            List<LifeSituations.Scheduled> day = plans.schedule(situations, today, 1, s.since).get(0);
            LifeSituations.Scheduled planned = day.isEmpty() ? null : day.get(0);
            LifeSituations.Verse ref;
            if (planned != null) {
                ref = planned.ref;
            } else {
                String[] ymd = LifeSituations.isoDay(today).split("-");
                ref = TenyStore.calendar(c).forDate(Integer.parseInt(ymd[0]), Integer.parseInt(ymd[1]),
                        Integer.parseInt(ymd[2]));
            }
            String[] verse = DailyVerses.read(c, ref, jesoa(c));
            if (verse == null) return null;
            d.ref = verse[0];
            d.text = verse[1];
            d.verse = ref;
            if (planned == null) {
                d.label = "Fampaherezana";
            } else {
                // The plan verses shown up to yesterday, plus today's; never the situation's name.
                Integer n = plans.planPositions(situations, today - 1, s.since).get(planned.situationId);
                int shown = (n == null ? 0 : n.intValue()) + 1;
                LifeSituations.Situation plan = plans.byId(planned.situationId);
                // "5/21 andro", as the RN widget: short enough for the 4×2 size.
                d.label = plan != null && plan.days > 0 ? Math.min(shown, plan.days) + "/" + plan.days + " andro"
                        : "Teny ho anao";
            }
            d.favorite = true;
            for (int v = ref.v; v <= (ref.to > 0 ? ref.to : ref.v); v++) {
                if (!Store.isBibleFavorite(c, ref.b, ref.c, v)) d.favorite = false;
            }
            return d;
        } catch (java.io.IOException e) {
            return null;
        }
    }

    // ---- Rendering ----

    private static RemoteViews responsive(Context c, Bundle options) {
        Day day = today(c);
        WidgetLook.Text style = WidgetLook.Text.load(c);
        WidgetLook look = WidgetLook.shown(c, WidgetLook.load(c), style);
        if (Build.VERSION.SDK_INT >= 31) {
            // The launcher picks the largest class that fits, on every resize or rotation.
            java.util.Map<android.util.SizeF, RemoteViews> sizes = new java.util.HashMap<android.util.SizeF, RemoteViews>();
            sizes.put(new android.util.SizeF(110, 110), build(c, day, look, style, 110, 110));
            sizes.put(new android.util.SizeF(250, 110), build(c, day, look, style, 250, 110));
            sizes.put(new android.util.SizeF(250, 250), build(c, day, look, style, 250, 250));
            return new RemoteViews(sizes);
        }
        // Portrait size of the placed widget in dp; 4 x 2 cells when unknown.
        int w = options == null ? 0 : options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
        int h = options == null ? 0 : options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
        return build(c, day, look, style, w > 0 ? w : 250, h > 0 ? h : 110);
    }

    private static int ink(int color, int alpha) {
        return (alpha << 24) | (color & 0x00FFFFFF);
    }

    private static int flags() {
        return PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
    }

    private static RemoteViews build(Context c, Day day, WidgetLook look, WidgetLook.Text style, float widthDp,
                                     float heightDp) {
        RemoteViews views = new RemoteViews(c.getPackageName(), R.layout.widget_daily_verse);
        int text = look.text;
        views.setImageViewBitmap(R.id.widget_bg, card(c, look, widthDp, heightDp));
        // Size classes: the small one drops the secondary items; the verse grows with the card.
        boolean small = widthDp < 200, large = !small && heightDp >= 250;
        int secondary = small ? View.GONE : View.VISIBLE;
        views.setViewVisibility(R.id.widget_label, secondary);
        views.setViewVisibility(R.id.widget_settings, secondary);
        views.setViewVisibility(R.id.widget_settings_hit, secondary);

        views.setTextColor(R.id.widget_date, ink(text, 230));
        views.setTextColor(R.id.widget_label, ink(text, 179));
        views.setTextColor(R.id.widget_text, text);
        views.setTextColor(R.id.widget_ref, look.accent);
        views.setTextColor(R.id.widget_translation, ink(text, 153));
        views.setImageViewBitmap(R.id.widget_divider, solid(ink(text, 51)));
        views.setImageViewBitmap(R.id.widget_settings_icon, icon(c, R.drawable.ic_widget_tune, ink(text, 179), 16));
        // Pills for light or dark ink. setBackgroundResource reaches RemoteViews from Android 2.2;
        // before, the light pill of the layout stays.
        if (Build.VERSION.SDK_INT >= 8) {
            // The layout's gradient is the picker's preview; under the card it shows at stretched corners.
            views.setInt(R.id.widget_root, "setBackgroundResource", 0);
            boolean light = ColorMath.luminance(text) > 0.5;
            views.setInt(R.id.widget_date, "setBackgroundResource", light ? R.drawable.widget_badge
                    : R.drawable.widget_badge_dark);
            views.setInt(R.id.widget_translation, "setBackgroundResource", light ? R.drawable.widget_tag
                    : R.drawable.widget_tag_dark);
        }

        Intent open = new Intent(c, MainActivity.class);
        if (day == null) {
            views.setTextViewText(R.id.widget_date, "E-BAIBOLY");
            views.setTextViewText(R.id.widget_label, "");
            views.setTextViewText(R.id.widget_text, verse(c, "Sokafy ny e-Baiboly hahitana ny andinin-teny androany.",
                    style, small, large));
            views.setViewVisibility(R.id.widget_ref, View.GONE);
            views.setViewVisibility(R.id.widget_translation, View.GONE);
            views.setViewVisibility(R.id.widget_heart, View.GONE);
        } else {
            views.setTextViewText(R.id.widget_date, day.dateLabel.toUpperCase());
            views.setTextViewText(R.id.widget_label, day.label.toUpperCase());
            // Quotes around a verse; the check-in card's question stays bare.
            views.setTextViewText(R.id.widget_text, verse(c, day.verse != null ? "“" + day.text + "”"
                    : day.text, style, small, large));
            views.setViewVisibility(R.id.widget_ref, View.VISIBLE);
            views.setTextViewText(R.id.widget_ref, day.ref);
            views.setViewVisibility(R.id.widget_translation, small ? View.GONE : View.VISIBLE);
            views.setTextViewText(R.id.widget_translation, "MG1865");
            if (day.verse == null) {
                // The check-in is answered on the Teny ho anao screen.
                open = new Intent(c, TenyHoAnaoActivity.class);
                views.setViewVisibility(R.id.widget_heart, View.GONE);
            } else {
                LifeSituations.Verse v = day.verse;
                open.putExtra("readBook", v.b).putExtra("readChapter", v.c).putExtra("readFrom", v.v)
                        .putExtra("readTo", v.v).putExtra("readRange", false);
                views.setViewVisibility(R.id.widget_heart, View.VISIBLE);
                views.setImageViewBitmap(R.id.widget_heart, icon(c, day.favorite ? R.drawable.ic_widget_heart_filled
                        : R.drawable.ic_widget_heart, ink(text, 230), 18));
                Intent heart = new Intent(c, Heart.class).putExtra("key", key(v)).putExtra("on", !day.favorite);
                views.setOnClickPendingIntent(R.id.widget_heart, PendingIntent.getBroadcast(c, 2, heart, flags()));
            }
        }
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        views.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getActivity(c, 0, open, flags()));
        // The sliders at the end of the bottom line: straight to the look, then back to the home screen.
        Intent settings = new Intent(c, WidgetLookActivity.class).putExtra("fromWidget", true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        views.setOnClickPendingIntent(R.id.widget_settings_hit, PendingIntent.getActivity(c, 1, settings, flags()));
        return views;
    }

    /** The verse in the chosen typeface and size; before Android 8 from its size class's 13, 15 or 16 sp. */
    private static CharSequence verse(Context c, String text, WidgetLook.Text style, boolean small, boolean large) {
        SpannableString s = new SpannableString(text);
        int whole = Spanned.SPAN_INCLUSIVE_EXCLUSIVE;
        s.setSpan(new TypefaceSpan("sans".equals(style.font) ? "sans-serif" : "serif"), 0, s.length(), whole);
        if ("italic".equals(style.font)) s.setSpan(new StyleSpan(Typeface.ITALIC), 0, s.length(), whole);
        if (Build.VERSION.SDK_INT < 26) {
            float sp = (small ? 13 : large ? 16 : 15) * style.scale;
            s.setSpan(new AbsoluteSizeSpan(Math.round(sp * c.getResources().getDisplayMetrics().scaledDensity)), 0,
                    s.length(), whole);
        } else if (style.scale != 1) {
            s.setSpan(new RelativeSizeSpan(style.scale), 0, s.length(), whole);
        }
        return s;
    }

    /** verseKey: "19:23:1" or "20:3:5-6". */
    static String key(LifeSituations.Verse v) {
        return v.b + ":" + v.c + ":" + v.v + (v.to > 0 ? "-" + v.to : "");
    }

    /** The rounded card, sized to the placed widget. */
    private static Bitmap card(Context c, WidgetLook look, float widthDp, float heightDp) {
        float density = c.getResources().getDisplayMetrics().density;
        float w = Math.min(MAX_BITMAP_EDGE, widthDp * density), h = Math.min(MAX_BITMAP_EDGE, heightDp * density);
        // Before Android 5 the bitmap may travel inside the 1 MB message to the launcher, which stretches it back.
        float shrink = Build.VERSION.SDK_INT >= 21 ? 1 : Math.min(1, (float) Math.sqrt(180000 / (w * h)));
        int bw = Math.max(1, Math.round(w * shrink)), bh = Math.max(1, Math.round(h * shrink));
        Bitmap b = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
        Bitmap picture = look.photo ? WidgetLook.decode(WidgetLook.photoFile(c), bw, bh, true) : null;
        look.paint(new Canvas(b), bw, bh, CORNER_RADIUS_DP * density * shrink, picture);
        return b;
    }

    private static Bitmap solid(int color) {
        Bitmap b = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888);
        b.eraseColor(color);
        return b;
    }

    /** A white icon tinted with the ink (setColorFilter on the RN widget). */
    static Bitmap icon(Context c, int res, int color, int sizeDp) {
        int px = Math.round(sizeDp * c.getResources().getDisplayMetrics().density);
        Bitmap b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
        Drawable d = c.getResources().getDrawable(res);
        d.setColorFilter(color, PorterDuff.Mode.SRC_IN);
        d.setBounds(0, 0, px, px);
        d.draw(new Canvas(b));
        return b;
    }

    // ---- On the home screen (DailyVerseWidgetModule) ----

    /** Android 8 and later, with a launcher that can add a widget for the app. */
    static boolean canPin(Context c) {
        return Build.VERSION.SDK_INT >= 26 && AppWidgetManager.getInstance(c).isRequestPinAppWidgetSupported();
    }

    /** The launcher shows its own "add to home screen?" card. */
    static void pin(Context c) {
        if (canPin(c)) AppWidgetManager.getInstance(c).requestPinAppWidget(new ComponentName(c, Widget.class), null, null);
    }

    static boolean isPlaced(Context c) {
        AppWidgetManager manager = AppWidgetManager.getInstance(c);
        int[] ids = manager == null ? null : manager.getAppWidgetIds(new ComponentName(c, Widget.class));
        return ids != null && ids.length > 0;
    }

    // ---- The heart (WidgetHeartReceiver) ----

    /** Adds the verse to the favorites, or takes it out, without opening the app. Not exported. */
    public static final class Heart extends BroadcastReceiver {
        @Override
        public void onReceive(Context c, Intent intent) {
            String key = intent.getStringExtra("key");
            if (key == null || !Db.ready(c)) return;
            String[] parts = key.split("[:-]");
            int b = Integer.parseInt(parts[0]), ch = Integer.parseInt(parts[1]), from = Integer.parseInt(parts[2]);
            int to = parts.length > 3 ? Integer.parseInt(parts[3]) : from;
            boolean on = intent.getBooleanExtra("on", true);
            try {
                if (!on) {
                    for (int v = from; v <= to; v++) Store.removeBibleFavorite(c, b, ch, v);
                } else {
                    // The verses as the reader stores them (readWidgetHearts).
                    Cursor cur = Db.bible(c).rawQuery("SELECT v.id, v.verse_number, v.text, v.title, b.name FROM Verses v"
                                    + " JOIN Books b ON b.id = v.book_id WHERE v.book_id = ? AND v.chapter = ?"
                                    + " AND v.verse_number BETWEEN ? AND ? ORDER BY v.verse_number",
                            new String[]{String.valueOf(b), String.valueOf(ch), String.valueOf(from), String.valueOf(to)});
                    try {
                        while (cur.moveToNext()) {
                            Store.addBibleFavorite(c, cur.getInt(0), b, ch, cur.getInt(1), cur.getString(2),
                                    cur.getString(3), cur.getString(4));
                        }
                    } finally {
                        cur.close();
                    }
                }
            } catch (java.io.IOException e) {
                return;
            }
            refresh(c);
        }
    }
}
