package com.ebaiboly.ancien;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Build;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A look: a flat colour with matching ink, or a photo under a veil (the colour
 * part of shareCard.ts), for the widget and the share card; and the widget's
 * saved settings (dailyVerseWidget.ts, under the RN keys and JSON).
 * WidgetLookTest and ShareCardTest check the colours against the RN code.
 */
final class WidgetLook {
    private static final String LOOK = "settings.widget.look", FOLLOW_DARK = "settings.widget.followDark",
            TEXT = "settings.widget.text", PHOTO = "widgetBackground.jpg";
    private static final int WHITE = 0xFFFFFFFF, BLACK = 0xFF000000, DARK_TEXT = 0xFF1B1B1B;
    // DEFAULT_PRIMARY_COLOR_ID's hex in personalizationPalette.ts.
    private static final int DEFAULT_ACCENT = 0xFF007991;
    // The picker's copy is at most this big (SHARE_IMAGE_WIDTH / HEIGHT).
    private static final int PHOTO_WIDTH = 1080, PHOTO_HEIGHT = 1920;

    final int background, text, accent;
    final boolean photo;
    /** The colour laid over a photo, alpha included; 0 for none. */
    final int veil;
    /** On the share card: white on a mid-tone colour, which a soft shadow helps to read. */
    boolean softShadow;

    private WidgetLook(int background, int text, int accent, boolean photo, int veil) {
        this.background = background;
        this.text = text;
        this.accent = accent;
        this.photo = photo;
        this.veil = veil;
    }

    WidgetLook(int background, int text, int accent) {
        this(background, text, accent, false, 0);
    }

    // ---- shareCard.ts ----

    /** PRESET_LOOKS; the last two are Teny ho anao's earth tones. */
    static final WidgetLook[] PRESETS = {
            new WidgetLook(0xFFF6EBD9, 0xFF2B2116, 0xFF007991),
            new WidgetLook(0xFF0B0B0C, 0xFFF2E6D5, 0xFFFFD60A),
            new WidgetLook(0xFFF6F0E7, 0xFF2E2924, 0xFF9C5A3C),
            new WidgetLook(0xFF4A3F35, 0xFFF3ECE2, 0xFFE0B99C)};

    /** lookForColor, 'small': whichever of white or dark ink reads better. */
    static WidgetLook forColor(int color) {
        int ink = ColorMath.contrast(color, WHITE) >= ColorMath.contrast(color, DARK_TEXT) ? WHITE : DARK_TEXT;
        return new WidgetLook(color, ink, ink);
    }

    /** lookForColor, 'large': the share card's verse is big, so white wins down to 2.5:1. */
    static WidgetLook forCard(int color) {
        double white = ColorMath.contrast(color, WHITE);
        int ink = white >= 2.5 ? WHITE : DARK_TEXT;
        WidgetLook look = new WidgetLook(color, ink, ink);
        look.softShadow = ink == WHITE && white < 4.5;
        return look;
    }

    /** lookForImage. */
    static WidgetLook forPhoto() {
        return new WidgetLook(BLACK, WHITE, 0xFFFFD60A, true, 0);
    }

    /** nightLook: the same hue, deep, in white; dark looks and photos stay as they are. */
    WidgetLook night() {
        if (photo || ColorMath.luminance(background) < 0.1) return this;
        return new WidgetLook(ColorMath.mixHex(background, 0xFF121212, 0.85f), WHITE, WHITE);
    }

    /** widgetInk: 'auto' keeps the look's ink; white or dark moves the colour until the text reads (4.5:1). */
    WidgetLook inked(String ink) {
        boolean dark = "dark".equals(ink), white = "white".equals(ink);
        if (photo) {
            return dark ? new WidgetLook(background, DARK_TEXT, DARK_TEXT, true, 0x99FFFFFF)
                    : new WidgetLook(background, text, white ? WHITE : accent, true, 0x73000000);
        }
        if (!dark && !white) return this;
        int on = white ? WHITE : DARK_TEXT, toward = white ? BLACK : WHITE, color = background;
        for (int step = 1; ColorMath.contrast(on, color) < 4.5 && step <= 20; step++) {
            color = ColorMath.mixHex(background, toward, step / 20f);
        }
        return new WidgetLook(color, on, on);
    }

    /** isChosen in LookPicker.tsx. */
    boolean is(WidgetLook swatch) {
        return !photo && background == swatch.background;
    }

    // ---- The palette (assets/palette.txt, written by scripts/widgetLookFixtures.mjs) ----

    static final class Swatch {
        final String name;
        final WidgetLook look;

        Swatch(String name, int color) {
            this.name = name;
            this.look = forColor(color);
        }
    }

    private static List<Swatch> palette;

    /** COLOR_LOOKS: the app's colours in rainbow order. */
    static synchronized List<Swatch> palette(Context c) {
        if (palette == null) {
            List<Swatch> out = new ArrayList<Swatch>();
            Map<String, String> names = new HashMap<String, String>();
            for (String[] option : Palette.options(c)) names.put(option[1], option[2]);
            try {
                for (String line : TenyStore.asset(c, "palette.txt").split("\n")) {
                    if (!line.startsWith("H ")) continue;
                    String hex = line.trim().substring(2);
                    out.add(new Swatch(names.get(hex), Palette.parseHex(hex).intValue()));
                }
            } catch (IOException e) {
                return out;
            }
            palette = out;
        }
        return palette;
    }

    // ---- Settings (dailyVerseWidget.ts) ----

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(Palette.PREFS, Context.MODE_PRIVATE);
    }

    private static int color(JSONObject o, String key, int fallback) {
        Integer v = Palette.parseHex(o.optString(key, null));
        return v == null ? fallback : v.intValue();
    }

    private static String hex(int color) {
        return String.format(java.util.Locale.US, "#%06X", Integer.valueOf(color & 0xFFFFFF));
    }

    /** getWidgetLook: without a choice, the app's own colour, so the widget follows "Safidio ny loko". */
    static WidgetLook load(Context c) {
        String raw = prefs(c).getString(LOOK, null);
        if (raw != null) {
            try {
                JSONObject o = new JSONObject(raw);
                if (o.optBoolean("image")) {
                    if (photoFile(c).exists()) {
                        return new WidgetLook(color(o, "background", BLACK), color(o, "text", WHITE),
                                color(o, "accent", WHITE), true, 0);
                    }
                } else {
                    WidgetLook look = new WidgetLook(color(o, "background", DEFAULT_ACCENT), color(o, "text", WHITE),
                            color(o, "accent", WHITE));
                    // withCurrentInk: a palette colour takes today's ink, whatever was saved with it.
                    for (Swatch s : palette(c)) if (look.is(s.look)) return s.look;
                    return look;
                }
            } catch (JSONException e) {
                // the app's colour
            }
        }
        Integer primary = Palette.parseHex(prefs(c).getString("primary_color", null));
        return forColor(primary != null ? primary.intValue() : DEFAULT_ACCENT);
    }

    void save(Context c) {
        try {
            prefs(c).edit().putString(LOOK, new JSONObject().put("background", hex(background)).put("text", hex(text))
                    .put("accent", hex(accent)).put("image", photo).toString()).commit();
        } catch (JSONException e) {
            return;
        }
        Widget.refresh(c);
    }

    /** Whether the widget darkens with the phone. Off by default. */
    static boolean followDark(Context c) {
        return "true".equals(prefs(c).getString(FOLLOW_DARK, null));
    }

    static void setFollowDark(Context c, boolean on) {
        prefs(c).edit().putString(FOLLOW_DARK, on ? "true" : "false").commit();
        Widget.refresh(c);
    }

    /** WidgetText: size, typeface ('serif', 'sans', 'italic') and contrast ('auto', 'white', 'dark'). */
    static final class Text {
        static final float[] SCALES = {0.85f, 1, 1.15f, 1.3f};
        final float scale;
        final String font, ink;

        Text(float scale, String font, String ink) {
            this.scale = scale;
            this.font = font;
            this.ink = ink;
        }

        static Text load(Context c) {
            try {
                JSONObject o = new JSONObject(prefs(c).getString(TEXT, "{}"));
                return new Text((float) o.optDouble("scale", 1), o.optString("font", "serif"), o.optString("ink", "auto"));
            } catch (JSONException e) {
                return new Text(1, "serif", "auto");
            }
        }

        void save(Context c) {
            try {
                // Two decimals: a float's 1.15 would be written 1.149999976158142.
                prefs(c).edit().putString(TEXT, new JSONObject().put("scale", Math.round(scale * 100) / 100.0)
                        .put("font", font).put("ink", ink).toString()).commit();
            } catch (JSONException e) {
                return;
            }
            Widget.refresh(c);
        }
    }

    /** What the home screen shows now: the night version in dark mode if followed, else the look in the chosen ink. */
    static WidgetLook shown(Context c, WidgetLook look, Text text) {
        boolean night = Build.VERSION.SDK_INT >= 8 && (c.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        return night && !look.photo && followDark(c) ? look.night() : look.inked(text.ink);
    }

    // ---- The photo ----

    static File photoFile(Context c) {
        return new File(c.getFilesDir(), PHOTO);
    }

    /** Copies a picked photo, upright and downscaled (pickBackgroundImage), over the previous one. Off the main thread. */
    static boolean importPhoto(Context c, Uri uri, File to) {
        File raw = new File(c.getCacheDir(), "picked-photo.tmp"), done = new File(to.getPath() + ".tmp");
        try {
            InputStream in = c.getContentResolver().openInputStream(uri);
            if (in == null) return false;
            try {
                copy(in, new FileOutputStream(raw));
            } finally {
                in.close();
            }
            Bitmap b = decode(raw, PHOTO_WIDTH, PHOTO_HEIGHT, false);
            if (b == null) return false;
            int turn = Build.VERSION.SDK_INT >= 5 ? rotation(raw) : 0;
            if (turn != 0) {
                Matrix m = new Matrix();
                m.setRotate(turn);
                b = Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true);
            }
            OutputStream out = new FileOutputStream(done);
            try {
                if (!b.compress(Bitmap.CompressFormat.JPEG, 90, out)) return false;
            } finally {
                out.close();
            }
            // The old photo goes only once the new one is whole.
            return done.renameTo(to);
        } catch (IOException e) {
            return false;
        } catch (SecurityException e) {
            return false;
        } catch (OutOfMemoryError e) {
            return false;
        } finally {
            raw.delete();
            done.delete();
        }
    }

    private static void copy(InputStream in, OutputStream out) throws IOException {
        try {
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
        } finally {
            out.close();
        }
    }

    private static int rotation(File f) throws IOException {
        int o = new ExifInterface(f.getPath()).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1);
        return o == 3 ? 180 : o == 6 ? 90 : o == 8 ? 270 : 0;
    }

    /**
     * Decodes at a power-of-two sample: the smallest picture that still covers
     * w x h, or (cover false) the largest that fits in it. A phone short of
     * memory gets a smaller one.
     */
    static Bitmap decode(File f, int w, int h, boolean cover) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getPath(), o);
        if (o.outWidth <= 0 || o.outHeight <= 0) return null;
        int sample = 1;
        if (cover) while (o.outWidth / (sample * 2) >= w && o.outHeight / (sample * 2) >= h) sample *= 2;
        else while (o.outWidth / sample > w || o.outHeight / sample > h) sample *= 2;
        for (int tries = 0; tries < 3; tries++, sample *= 2) {
            try {
                BitmapFactory.Options d = new BitmapFactory.Options();
                d.inSampleSize = sample;
                return BitmapFactory.decodeFile(f.getPath(), d);
            } catch (OutOfMemoryError e) {
                // a smaller one
            }
        }
        return null;
    }

    /** The rounded card: the colour, or the photo centre-cropped under its veil. */
    void paint(Canvas canvas, int w, int h, float radius, Bitmap picture) {
        RectF r = new RectF(0, 0, w, h);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        paint.setColor(background);
        if (photo && picture != null) {
            float scale = Math.max((float) w / picture.getWidth(), (float) h / picture.getHeight());
            Matrix m = new Matrix();
            m.setScale(scale, scale);
            m.postTranslate((w - picture.getWidth() * scale) / 2, (h - picture.getHeight() * scale) / 2);
            BitmapShader shader = new BitmapShader(picture, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            shader.setLocalMatrix(m);
            paint.setShader(shader);
            canvas.drawRoundRect(r, radius, radius, paint);
            paint.setShader(null);
            paint.setColor(veil);
        }
        canvas.drawRoundRect(r, radius, radius, paint);
    }
}
