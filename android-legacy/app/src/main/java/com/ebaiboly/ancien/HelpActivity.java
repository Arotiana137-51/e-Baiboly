package com.ebaiboly.ancien;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * "Toro-lalana" (HelpScreen.tsx): each tutorial with its icon and whether it is
 * done; a touch goes back to the reader and starts it. The widget's guide is
 * the last card: it is read, not played.
 */
public class HelpActivity extends Activity {
    private Palette p;

    @Override
    protected void onCreate(Bundle s) {
        super.onCreate(s);
        p = Palette.of(this);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(p.backgroundPrimary);
        if (Build.VERSION.SDK_INT >= 14) root.setFitsSystemWindows(true);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.addView(Ui.stackHeader(this, p, "Toro-lalana", null));
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 16);
        c.setPadding(pad, pad, pad, Ui.dp(this, 32));
        TextView subtitle = Ui.text(this, "Fidio ny fampianarana tianao hoverina.", 14, p.textSecondary, false);
        subtitle.setPadding(0, 0, 0, pad);
        c.addView(subtitle);
        JSONArray all = Tour.all(this);
        for (int i = 0; i < all.length(); i++) {
            final JSONObject t = all.optJSONObject(i);
            card(c, new TourIcon(this, t.optString("icon"), p.navBackground, p.backgroundSecondary), t.optString("title"),
                    Boolean.valueOf(Tutorials.done(this, t.optString("id"))), new Runnable() {
                        public void run() {
                            setResult(RESULT_OK, new Intent().putExtra("tour", t.optString("id")));
                            finish();
                        }
                    });
        }
        card(c, new MenuIcons.Icon(this, MenuIcons.BUBBLE, p.navBackground), "Hametraka ny widget", null, new Runnable() {
            public void run() {
                startActivity(new Intent(HelpActivity.this, WidgetGuideActivity.class));
            }
        });
        ScrollView sv = new ScrollView(this);
        sv.addView(c);
        column.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 0, 1));
        root.addView(column);
        Ui.blueLightVeil(root, p);
        setContentView(root);
    }

    private void card(LinearLayout parent, View icon, String title, Boolean done, final Runnable run) {
        LinearLayout card = new LinearLayout(this);
        card.setGravity(Gravity.CENTER_VERTICAL);
        int pad = Ui.dp(this, 16);
        card.setPadding(pad, pad, pad, pad);
        card.setBackgroundDrawable(Ui.rounded(this, p.backgroundSecondary, 12, p.divider));
        LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        il.rightMargin = Ui.dp(this, 14);
        card.addView(icon, il);
        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        TextView t = Ui.text(this, title, 17, p.textPrimary, true);
        t.setPadding(0, 0, 0, Ui.dp(this, 4));
        words.addView(t);
        if (done != null) {
            words.addView(Ui.text(this, done.booleanValue() ? "● Vita" : "○ Mbola tsy natao", 13,
                    done.booleanValue() ? p.navBackground : p.textSecondary, true));
        }
        card.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView chevron = Ui.text(this, "›", 28, p.navBackground, false);
        chevron.setPadding(Ui.dp(this, 8), 0, 0, 0);
        card.addView(chevron);
        Ui.dimWhenPressed(card);
        card.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                run.run();
            }
        });
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        cl.bottomMargin = Ui.dp(this, 12);
        parent.addView(card, cl);
    }

    /** TutorialIcons.tsx, in its 28 box: a rocket, a church, a highlighter, a written page. */
    static final class TourIcon extends View {
        private final String name;
        private final int color, ground;
        private final float u;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        TourIcon(Context c, String name, int color, int ground) {
            super(c);
            this.name = name;
            this.color = color;
            this.ground = ground;
            u = c.getResources().getDisplayMetrics().density;
        }

        @Override
        protected void onMeasure(int w, int h) {
            setMeasuredDimension(Math.round(28 * u), Math.round(28 * u));
        }

        private void rect(Canvas c, int color, float x, float y, float w, float h, float r) {
            paint.setColor(color);
            c.drawRoundRect(new RectF(x, y, x + w, y + h), r, r, paint);
        }

        private void shape(Canvas c, int color, float... points) {
            paint.setColor(color);
            Path path = new Path();
            path.moveTo(points[0], points[1]);
            for (int i = 2; i < points.length; i += 2) path.lineTo(points[i], points[i + 1]);
            path.close();
            c.drawPath(path, paint);
        }

        @Override
        protected void onDraw(Canvas c) {
            c.scale(u, u);
            if ("rocket".equals(name)) {
                for (int side = -1; side <= 1; side += 2) {
                    float x = side < 0 ? 6 : 22;
                    c.save();
                    c.rotate(18 * side, x, 15.5f);
                    shape(c, color, x, 11, x + 4, 20, x - 4, 20);
                    c.restore();
                }
                rect(c, color, 9, 1, 10, 16, 5);
                rect(c, color, 9, 8, 10, 12, 3);
                rect(c, ground, 11, 6, 6, 6, 3);
                rect(c, Palette.alpha(color, 0.55f), 11, 21, 6, 6, 3);
            } else if ("church".equals(name)) {
                rect(c, color, 13, 0, 2, 7, 0);
                rect(c, color, 11, 2, 6, 2, 0);
                shape(c, color, 14, 7, 25, 16, 3, 16);
                rect(c, color, 5, 16, 18, 8, 0);
                rect(c, color, 5, 18, 18, 10, 2);
                rect(c, ground, 11, 20, 6, 6, 3);
                rect(c, ground, 11, 23, 6, 5, 0);
            } else if ("highlighter".equals(name)) {
                rect(c, Palette.alpha(color, 0.35f), 3, 22, 22, 5, 2);
                c.save();
                c.rotate(32, 14, 11);
                rect(c, color, 9, 0, 10, 10, 3);
                rect(c, color, 9, 5, 10, 9, 0);
                shape(c, color, 9, 16, 19, 16, 14, 22);
                c.restore();
            } else {
                shape(c, color, 5, 1, 16, 1, 23, 8, 23, 27, 5, 27);
                shape(c, Palette.alpha(ground, 0.45f), 16, 1, 23, 8, 16, 8);
                rect(c, ground, 9, 12, 10, 2, 1);
                rect(c, ground, 9, 17, 10, 2, 1);
                rect(c, ground, 9, 22, 6, 2, 1);
            }
        }
    }
}
