package com.ebaiboly.ancien;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The tutorials (TutorialContext.tsx, TutorialOverlay.tsx): the screen is
 * dimmed except for the real control to use, which stays live, and a card says
 * what to do. A step goes on with "Manaraka", or when the control has really
 * been used (notify). The steps are the RN ones (assets/tutorials.json,
 * scripts/legacyTexts.mjs).
 *
 * Each screen that takes part registers its controls (target) and says when it
 * comes and goes (enter, leave), with its scope: "screen" for the reader,
 * "cult" for the worship list, "modal" for the selectors, the menu and the
 * action sheet. A step shows only where its scope is.
 */
final class Tour {
    /** The reader: what a step needs done first, and the end of a tutorial. */
    interface Reader {
        void drive(String verb);

        void tourStarted(String id);

        void tourEnded(String id);
    }

    private static final Map<String, WeakReference<View>> TARGETS = new HashMap<String, WeakReference<View>>();
    private static Reader reader;
    private static String active;
    private static List<JSONObject> steps;
    private static int index;
    /** Where the cards show: the screen in front, then the popups over it. */
    private static final List<Object[]> HOSTS = new ArrayList<Object[]>();
    private static Overlay overlay;

    // ---- The tutorials ----

    /** {id, title, icon, order, steps}, in order. */
    static JSONArray all(Context c) {
        try {
            return new JSONArray(TenyStore.asset(c, "tutorials.json"));
        } catch (IOException e) {
            return new JSONArray();
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    static String active() {
        return active;
    }

    /** The id of the step on screen, or "". */
    static String step() {
        return active == null ? "" : steps.get(index).optString("id");
    }

    static void setReader(Reader r) {
        reader = r;
    }

    static void start(Context c, String id) {
        JSONArray list = all(c);
        for (int i = 0; i < list.length(); i++) {
            JSONObject t = list.optJSONObject(i);
            if (t == null || !id.equals(t.optString("id"))) continue;
            steps = list(t.optJSONArray("steps"));
            index = 0;
            active = id;
            if (reader != null) reader.tourStarted(id);
            show();
        }
    }

    private static List<JSONObject> list(JSONArray a) {
        List<JSONObject> out = new ArrayList<JSONObject>();
        for (int i = 0; a != null && i < a.length(); i++) out.add(a.optJSONObject(i));
        return out;
    }

    private static void next(Context c) {
        if (active == null) return;
        if (index + 1 >= steps.size()) {
            end(c);
            return;
        }
        index++;
        show();
    }

    /** The last card, or "Aok'izao". */
    private static void end(Context c) {
        String id = active;
        active = null;
        Tutorials.markDone(c, id);
        show();
        if (reader != null) reader.tourEnded(id);
    }

    /** A real control reached a milestone (notifyProgress): the step that waits for it goes on, down its branch if it has one. */
    static void notify(Context c, String key) {
        if (active == null) return;
        JSONObject s = steps.get(index);
        if (!"targetEvent".equals(s.optString("advanceOn"))) return;
        JSONObject branches = s.optJSONObject("branches");
        JSONArray branch = branches == null ? null : branches.optJSONArray(key);
        if (branch != null) {
            steps = new ArrayList<JSONObject>(steps.subList(0, index + 1));
            steps.addAll(list(branch));
        } else if (s.has("awaitProgress") && !key.equals(s.optString("awaitProgress"))) {
            return;
        }
        next(c);
    }

    // ---- Where ----

    static void target(String id, View v) {
        TARGETS.put(id, new WeakReference<View>(v));
    }

    /** A screen comes to the front (onResume). */
    static void enter(Activity a, String scope) {
        enter((FrameLayout) a.findViewById(android.R.id.content), scope);
    }

    /** A screen goes to the back (onPause). */
    static void leave(Activity a) {
        leave((FrameLayout) a.findViewById(android.R.id.content));
    }

    /** A popup that covers the screen opens: its cards go into it. */
    static void enter(FrameLayout root, String scope) {
        leave(root);
        HOSTS.add(new Object[]{root, scope});
        show();
    }

    static void leave(FrameLayout root) {
        for (int i = HOSTS.size() - 1; i >= 0; i--) if (HOSTS.get(i)[0] == root) HOSTS.remove(i);
        if (overlay != null && overlay.getParent() == root) show();
    }

    private static void show() {
        if (overlay != null) {
            ViewGroup from = (ViewGroup) overlay.getParent();
            if (from != null) from.removeView(overlay);
            overlay = null;
        }
        if (active == null) return;
        JSONObject s = steps.get(index);
        // What the step needs first; the reader may be behind another screen by now.
        String drive = s.optString("drive");
        if (drive.length() > 0 && !s.optBoolean("driven") && reader != null) {
            try {
                s.put("driven", true);
            } catch (JSONException e) {
                // a boolean: can't happen
            }
            reader.drive(drive);
        }
        if (HOSTS.isEmpty()) return;
        Object[] top = HOSTS.get(HOSTS.size() - 1);
        String scope = s.optString("scope");
        if (!(scope.length() == 0 ? "screen" : scope).equals(top[1])) return;
        FrameLayout root = (FrameLayout) top[0];
        overlay = new Overlay(root.getContext(), s, index, steps.size());
        root.addView(overlay, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                ViewGroup.LayoutParams.FILL_PARENT));
    }

    // ---- The card and the light ----

    private static final class Overlay extends FrameLayout {
        private static final int SCRIM = 0xB8000000; // rgba(0,0,0,0.72)
        private static final int POLL_MS = 150, SETTLE_MS = 600;
        private final List<String> ids = new ArrayList<String>();
        private final List<RectF> holes = new ArrayList<RectF>();
        /** The bubble the lit control is in, when it floats over this one (the highlight colours). */
        private RectF bubble;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final String placement, gesture;
        private final boolean peek, still;
        /** A selector step whose control has no light (the Bible's three): a see-through card, low on the left. */
        private final boolean floating;
        private final int accent;
        private final float u;
        private final long since = SystemClock.uptimeMillis();
        private View card;
        private boolean through;
        private final Runnable poll = new Runnable() {
            public void run() {
                measureHoles();
                postDelayed(this, POLL_MS);
            }
        };

        Overlay(final Context c, JSONObject s, int index, int count) {
            super(c);
            setWillNotDraw(false);
            u = getResources().getDisplayMetrics().density;
            Palette p = Palette.of(c);
            accent = p.navBackground;
            still = Palette.slowPhone(c);
            placement = s.optString("placement");
            gesture = s.optString("gesture");
            peek = s.optBoolean("peekCard");
            if (!s.isNull("targetId")) ids.add(s.optString("targetId"));
            JSONArray extra = s.optJSONArray("extraTargetIds");
            for (int i = 0; extra != null && i < extra.length(); i++) ids.add(extra.optString(i));
            boolean lit = false;
            for (String id : ids) lit |= TARGETS.containsKey(id);
            floating = !lit && "modal".equals(s.optString("scope"));
            card = card(c, p, s, index, count);
            float screen = Ui.screenDp(c, true);
            addView(card, new LayoutParams(Ui.dp(c, peek && !floating ? screen * 0.62f : Math.min(320, screen * 0.9f)),
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            card.setVisibility(ids.isEmpty() || floating ? VISIBLE : INVISIBLE);
        }

        private View card(final Context c, Palette p, JSONObject s, int index, int count) {
            boolean compact = Ui.screenDp(c, false) < 700, tinted = peek || floating;
            LinearLayout card = new LinearLayout(c);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setClickable(true);
            int pad = Ui.dp(c, compact ? 14 : 18);
            card.setPadding(pad, pad, pad, pad);
            // Over a light reader the card needs its edge: the RN shadow from Android 5, a line before.
            boolean shadow = !tinted && android.os.Build.VERSION.SDK_INT >= 21;
            card.setBackgroundDrawable(Ui.rounded(c, tinted ? Palette.alpha(accent, 0.55f) : p.backgroundSecondary, 14,
                    tinted || shadow ? 0 : p.divider));
            if (shadow) card.setElevation(8 * u);
            TextView n = Ui.text(c, index + 1 + " / " + count, 12, tinted ? 0xD9FFFFFF : p.textSecondary, true);
            n.setPadding(0, 0, 0, Ui.dp(c, 6));
            card.addView(n);
            TextView body = Ui.text(c, s.optString("text"), compact ? 14 : 16, tinted ? 0xFFFFFFFF : p.textPrimary, false);
            Ui.lineHeight(body, compact ? 19 : 22);
            body.setPadding(0, 0, 0, Ui.dp(c, compact ? 10 : 14));
            card.addView(body);

            Flow buttons = new Flow(c, 8);
            TextView skip = Ui.centered(c, "Aok'izao  ✕", 14, accent, true);
            skip.setPadding(Ui.dp(c, 16), Ui.dp(c, 10), Ui.dp(c, 16), Ui.dp(c, 10));
            android.graphics.drawable.GradientDrawable ring = Ui.rounded(c, 0xFFFFFFFF, 999, 0);
            ring.setStroke(Ui.dp(c, 1.5f), accent);
            skip.setBackgroundDrawable(ring);
            skip.setOnClickListener(new OnClickListener() {
                public void onClick(View v) {
                    end(c);
                }
            });
            buttons.addView(skip);
            // A step the real control moves on has no button.
            if (!"targetEvent".equals(s.optString("advanceOn"))) {
                TextView next = Ui.centered(c, index == count - 1 ? "Vita ✓" : "Manaraka →", 15, 0xFFFFFFFF, true);
                next.setPadding(Ui.dp(c, 18), Ui.dp(c, 10), Ui.dp(c, 18), Ui.dp(c, 10));
                next.setBackgroundDrawable(Ui.rounded(c, accent, 999, 0));
                next.setOnClickListener(new OnClickListener() {
                    public void onClick(View v) {
                        next(c);
                    }
                });
                buttons.addView(next);
                buttons.spread = true;
            }
            card.addView(buttons, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            return card;
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            post(poll);
        }

        @Override
        protected void onDetachedFromWindow() {
            removeCallbacks(poll);
            super.onDetachedFromWindow();
        }

        /** Again and again while the card shows: a list scrolls, the keyboard moves things, a grid comes late. */
        private void measureHoles() {
            List<RectF> now = new ArrayList<RectF>();
            int[] me = new int[2], at = new int[2];
            getLocationOnScreen(me);
            float pad = 8 * u;
            bubble = null;
            for (String id : ids) {
                WeakReference<View> r = TARGETS.get(id);
                View v = r == null ? null : r.get();
                if (v == null || !v.isShown() || v.getWidth() == 0 || v.getHeight() == 0) continue;
                View window = v.getRootView();
                if (window != getRootView()) {
                    window.getLocationOnScreen(at);
                    bubble = new RectF(at[0] - me[0], at[1] - me[1], at[0] - me[0] + window.getWidth(),
                            at[1] - me[1] + window.getHeight());
                }
                v.getLocationOnScreen(at);
                float x = at[0] - me[0], y = at[1] - me[1];
                now.add(new RectF(Math.max(0, x - pad), Math.max(0, y - pad), x + v.getWidth() + pad,
                        y + v.getHeight() + pad));
            }
            boolean settled = !now.isEmpty() || ids.isEmpty() || SystemClock.uptimeMillis() - since > SETTLE_MS;
            if (settled && card.getVisibility() != VISIBLE) card.setVisibility(VISIBLE);
            if (now.equals(holes)) return;
            holes.clear();
            holes.addAll(now);
            requestLayout();
            invalidate();
        }

        private RectF box() {
            if (holes.isEmpty()) return null;
            RectF b = new RectF(holes.get(0));
            for (RectF h : holes) b.union(h);
            return b;
        }

        /** Under the light when it ends in the top 60 % or has more room there, else over it; always whole. */
        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            int w = card.getMeasuredWidth(), ch = card.getMeasuredHeight(), H = b - t, W = r - l;
            float gap = 14 * u;
            RectF box = box();
            float top;
            int left = (W - w) / 2;
            if (floating) {
                top = H - ch - 66 * u;
                left = Math.round(16 * u);
            } else if (peek) {
                top = (H - ch) / 2f;
                left = W - w - Math.round(16 * u);
            } else if (box == null) {
                top = H * 0.5f - 90 * u;
            } else if (bubble != null) {
                // Over it, so the words chosen under it show too; under them when there is no room.
                top = bubble.top - gap - ch >= gap ? bubble.top - gap - ch : bubble.bottom + 72 * u;
            } else {
                boolean auto = !"bottom".equals(placement) && !"top".equals(placement);
                boolean below = auto ? box.bottom < H * 0.6f : "bottom".equals(placement);
                if (auto && !below && box.top < ch + 2 * gap && box.top < H - box.bottom) {
                    // No room over it and more under it: there, right against the edges.
                    below = true;
                    gap = 4 * u;
                }
                top = below ? box.bottom + gap : box.top - gap - ch;
            }
            int y = Math.round(Math.max(gap, Math.min(top, H - ch - gap)));
            card.layout(left, y, left + w, y + ch);
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            RectF box = box();
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(SCRIM);
            if (box == null) {
                // Nothing to light: dimmed whole, unless a live control must be found.
                if (ids.isEmpty()) c.drawRect(0, 0, w, h, paint);
                return;
            }
            if (!peek) c.drawRect(0, 0, w, box.top, paint);
            c.drawRect(0, box.bottom, w, h, paint);
            float x = 0;
            for (RectF hole : leftToRight()) {
                if (hole.left > x) c.drawRect(x, box.top, hole.left, box.bottom, paint);
                x = Math.max(x, hole.right);
            }
            if (x < w) c.drawRect(x, box.top, w, box.bottom, paint);

            long now = SystemClock.uptimeMillis();
            float wave = still ? 0 : (1 - (float) Math.cos(now % 1800 / 1800f * 2 * Math.PI)) / 2;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth((2 + 2 * wave) * u);
            paint.setColor(accent);
            for (RectF hole : holes) c.drawRoundRect(hole, 12 * u, 12 * u, paint);
            paint.setStyle(Paint.Style.FILL);
            if (gesture.length() > 0) hint(c, holes.get(0), still ? 0.5f : now % 1400 / 1400f);
            if (!still) postInvalidateDelayed(40);
        }

        private List<RectF> leftToRight() {
            List<RectF> out = new ArrayList<RectF>(holes);
            java.util.Collections.sort(out, new java.util.Comparator<RectF>() {
                public int compare(RectF a, RectF b) {
                    return Float.compare(a.left, b.left);
                }
            });
            return out;
        }

        /** The gesture on the light: a finger that holds, slides sideways, or grabs and moves up and down. */
        private void hint(Canvas c, RectF hole, float press) {
            float x = hole.centerX(), y = hole.centerY() + 5 * u;
            if (!"swipeHorizontal".equals(gesture)) {
                float hold = Math.max(0, (press - 0.35f) / 0.65f);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(3 * u);
                paint.setColor(Palette.alpha(accent, (1 - hold) * 0.7f));
                c.drawCircle(x, y, 48 * u * (0.3f + hold * 1.1f), paint);
                paint.setStyle(Paint.Style.FILL);
            }
            float wave = (float) Math.sin(press * Math.PI * 2), held = Math.min(1, press * 2);
            if ("swipeHorizontal".equals(gesture)) x += wave * 22 * u;
            else if ("dragVertical".equals(gesture)) y += wave * 22 * u;
            else y += (6 - held * 6) * u;
            GuidePicture.finger(c, paint, u, x, y - 22 * u, 44, false);
        }

        /** The light lets the touch through to the real control; the dimmed part keeps it. */
        @Override
        public boolean dispatchTouchEvent(MotionEvent e) {
            if (e.getAction() == MotionEvent.ACTION_DOWN) {
                through = false;
                boolean onCard = card.getVisibility() == VISIBLE && e.getX() >= card.getLeft() && e.getX() < card.getRight()
                        && e.getY() >= card.getTop() && e.getY() < card.getBottom();
                if (!onCard) {
                    RectF box = box();
                    if (box == null) through = !ids.isEmpty();
                    else through = peek && e.getY() < box.top;
                    for (RectF h : holes) through |= h.contains(e.getX(), e.getY());
                }
            }
            if (through) return false;
            super.dispatchTouchEvent(e);
            return true;
        }
    }

    private Tour() {}
}
