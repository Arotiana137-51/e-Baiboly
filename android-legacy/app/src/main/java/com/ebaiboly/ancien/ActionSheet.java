package com.ebaiboly.ancien;

import android.app.Activity;
import android.content.Context;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.animation.AlphaAnimation;
import android.view.animation.Animation;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.view.animation.TranslateAnimation;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/**
 * ActionSheet.tsx (docs/legacy-ui-spec.md 3.8.1): over a light veil, a card
 * 12 from the bottom and sides with a handle, the reference, the actions and
 * an optional "Misy diso?" footer. A tap on the veil closes it; so does
 * dragging the card down past 80 dp or faster than 0.8 dp/ms.
 */
final class ActionSheet {
    static final class Item {
        final String icon, label;
        final Runnable run;

        Item(String icon, String label, Runnable run) {
            this.icon = icon;
            this.label = label;
            this.run = run;
        }
    }

    private static final int FADE_MS = 200;

    /** ActionSheet.tsx onSheetLayout: what the open card hides at the bottom of the screen. */
    interface Covered {
        /** height: the card and the gap under it; top: the card's top on the screen. */
        void covered(int height, int top);
    }

    /** onClose runs once, however the sheet closes. */
    static void show(Activity a, String reference, List<Item> items, String reportLabel,
                     Runnable report, Runnable onClose) {
        show(a, reference, items, reportLabel, report, onClose, null);
    }

    /** As above; covered (or null) is told once, when the card is first laid out. */
    static void show(final Activity a, String reference, List<Item> items, String reportLabel,
                     final Runnable report, final Runnable onClose, final Covered covered) {
        final Palette p = Palette.of(a);
        final int accent = Palette.readableAccent(p.accent, p.backgroundSecondary);
        final PopupWindow popup = new PopupWindow(a);
        final FrameLayout veil = new FrameLayout(a);
        veil.setBackgroundColor(0x1F000000); // rgba(0,0,0,0.12)
        veil.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                popup.dismiss();
            }
        });

        final Sheet sheet = new Sheet(a, popup);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setClickable(true); // taps on the card don't reach the veil
        sheet.setBackgroundDrawable(Ui.rounded(a, p.backgroundSecondary, 24, 0));
        sheet.setPadding(Ui.dp(a, 20), Ui.dp(a, 10), Ui.dp(a, 20), Ui.dp(a, 8));

        View handle = new View(a);
        handle.setBackgroundDrawable(Ui.rounded(a, p.divider, 2, 0));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(Ui.dp(a, 36), Ui.dp(a, 4));
        hp.gravity = Gravity.CENTER_HORIZONTAL;
        hp.bottomMargin = Ui.dp(a, 16);
        sheet.addView(handle, hp);

        LinearLayout ref = new LinearLayout(a);
        ref.setGravity(Gravity.CENTER_VERTICAL);
        ref.setPadding(0, 0, 0, Ui.dp(a, 14));
        View rule = new View(a);
        rule.setBackgroundColor(accent);
        ref.addView(rule, new LinearLayout.LayoutParams(Ui.dp(a, 24), Math.max(1, Ui.dp(a, 1.5f))));
        TextView refText = Ui.text(a, reference, 14, accent, true);
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        rl.leftMargin = Ui.dp(a, 10);
        ref.addView(refText, rl);
        sheet.addView(ref, margins(a, 4, 0, 4, 0));
        sheet.addView(hairline(a, p), lineMargins(a, 4, 0, 4, 0));

        LinearLayout rows = new LinearLayout(a);
        rows.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < items.size(); i++) {
            final Item it = items.get(i);
            LinearLayout row = new LinearLayout(a);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(Ui.dp(a, 52));
            row.addView(new MenuIcons.Icon(a, it.icon, accent));
            TextView label = Ui.text(a, it.label, 16, p.textPrimary, false);
            LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            ll.leftMargin = Ui.dp(a, 16);
            row.addView(label, ll);
            if (MenuIcons.NOTES.equals(it.icon)) Tour.target("noteActionItem", row);
            Ui.dimWhenPressed(row);
            row.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    popup.dismiss();
                    it.run.run();
                }
            });
            rows.addView(row);
            if (i < items.size() - 1) rows.addView(hairline(a, p));
        }
        sheet.rows = new ScrollView(a);
        sheet.rows.setVerticalFadingEdgeEnabled(false);
        sheet.rows.addView(rows);
        LinearLayout.LayoutParams sp = margins(a, 4, 4, 4, 0);
        sp.weight = 1;
        sp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
        sheet.addView(sheet.rows, sp);

        if (report != null) {
            View line = hairline(a, p);
            sheet.addView(line, lineMargins(a, 0, 4, 0, 2));
            TextView r = Ui.centered(a, reportLabel, 15, p.textSecondary, false);
            r.setMinHeight(Ui.dp(a, 44));
            Ui.dimWhenPressed(r);
            r.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    popup.dismiss();
                    report.run();
                }
            });
            sheet.addView(r, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        final int inset = Ui.dp(a, 12);
        lp.setMargins(inset, 0, inset, inset);
        veil.addView(sheet, lp);
        if (covered != null) {
            // The gap under the card hides the reader too (ActionSheet.tsx bottomGap).
            sheet.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
                private boolean told;

                public void onGlobalLayout() {
                    if (told || sheet.getHeight() == 0) return;
                    told = true;
                    int[] at = new int[2];
                    sheet.getLocationOnScreen(at);
                    covered.covered(sheet.getHeight() + inset, at[1]);
                }
            });
        }

        popup.setContentView(veil);
        popup.setWidth(ViewGroup.LayoutParams.FILL_PARENT);
        popup.setHeight(ViewGroup.LayoutParams.FILL_PARENT);
        popup.setBackgroundDrawable(new ColorDrawable(0));
        popup.setFocusable(true); // the back key closes it
        popup.setOnDismissListener(new PopupWindow.OnDismissListener() {
            public void onDismiss() {
                Tour.leave(veil);
                if (onClose != null) onClose.run();
            }
        });
        popup.showAtLocation(a.getWindow().getDecorView(), Gravity.NO_GRAVITY, 0, 0);
        Tour.enter(veil, "modal");
        AlphaAnimation fade = new AlphaAnimation(0f, 1f);
        fade.setDuration(FADE_MS);
        veil.startAnimation(fade);
    }

    private static LinearLayout.LayoutParams margins(Context c, int l, int t, int r, int b) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(Ui.dp(c, l), Ui.dp(c, t), Ui.dp(c, r), Ui.dp(c, b));
        return lp;
    }

    /** A hairline's params with margins: 1 px high. Left at wrap_content, a plain View takes all the height it is offered. */
    private static LinearLayout.LayoutParams lineMargins(Context c, int l, int t, int r, int b) {
        LinearLayout.LayoutParams lp = margins(c, l, t, r, b);
        lp.height = 1;
        return lp;
    }

    private static View hairline(Context c, Palette p) {
        View v = new View(c);
        v.setBackgroundColor(p.divider);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 1));
        return v;
    }

    /** The card: at most 60 % of the screen high, dragged down to close. */
    private static final class Sheet extends LinearLayout {
        private final PopupWindow popup;
        ScrollView rows;
        private float downX, downY, lastY;
        private long downTime;
        private int dragged;
        private boolean dragging;

        Sheet(Context c, PopupWindow popup) {
            super(c);
            this.popup = popup;
        }

        @Override
        protected void onMeasure(int w, int h) {
            int max = (int) (getResources().getDisplayMetrics().heightPixels * 0.6f);
            super.onMeasure(w, MeasureSpec.makeMeasureSpec(max, MeasureSpec.AT_MOST));
        }

        /** The rows scroll when they don't all fit; then a drag scrolls them instead. */
        private boolean rowsScroll() {
            return rows != null && rows.getChildCount() > 0 && rows.getChildAt(0).getHeight() > rows.getHeight() + 1;
        }

        @Override
        public boolean onInterceptTouchEvent(MotionEvent e) {
            switch (e.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    downX = e.getRawX();
                    downY = lastY = e.getRawY();
                    downTime = e.getEventTime();
                    dragging = false;
                    return false;
                case MotionEvent.ACTION_MOVE:
                    float dy = e.getRawY() - downY, dx = e.getRawX() - downX;
                    if (!rowsScroll() && dy > Ui.dp(getContext(), 6) && dy > Math.abs(dx)) {
                        dragging = true;
                        return true;
                    }
                    return false;
                default:
                    return false;
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            switch (e.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    downX = e.getRawX();
                    downY = lastY = e.getRawY();
                    downTime = e.getEventTime();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (!dragging && e.getRawY() - downY > Ui.dp(getContext(), 6)) dragging = true;
                    if (dragging) {
                        int to = (int) Math.max(0, e.getRawY() - downY);
                        offsetTopAndBottom(to - dragged);
                        dragged = to;
                        invalidateParent();
                    }
                    lastY = e.getRawY();
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (!dragging) return super.onTouchEvent(e);
                    dragging = false;
                    float density = getResources().getDisplayMetrics().density;
                    float dyDp = (e.getRawY() - downY) / density;
                    long ms = Math.max(1, e.getEventTime() - downTime);
                    if (e.getAction() == MotionEvent.ACTION_UP && (dyDp >= 80 || dyDp / ms >= 0.8f)) slideOut();
                    else springBack();
                    return true;
                default:
                    return true;
            }
        }

        private void invalidateParent() {
            View parent = (View) getParent();
            if (parent != null) parent.invalidate();
        }

        private void springBack() {
            int from = dragged;
            offsetTopAndBottom(-dragged);
            dragged = 0;
            TranslateAnimation t = new TranslateAnimation(0, 0, from, 0);
            t.setDuration(250);
            t.setInterpolator(new OvershootInterpolator(1f));
            startAnimation(t);
            invalidateParent();
        }

        private void slideOut() {
            int rest = getHeight() + ((ViewGroup.MarginLayoutParams) getLayoutParams()).bottomMargin;
            TranslateAnimation t = new TranslateAnimation(0, 0, 0, rest);
            t.setDuration(150);
            t.setInterpolator(new DecelerateInterpolator());
            t.setFillAfter(true);
            t.setAnimationListener(new Animation.AnimationListener() {
                public void onAnimationStart(Animation an) {
                }

                public void onAnimationRepeat(Animation an) {
                }

                public void onAnimationEnd(Animation an) {
                    post(new Runnable() {
                        public void run() {
                            popup.dismiss();
                        }
                    });
                }
            });
            startAnimation(t);
        }
    }

    private ActionSheet() {}
}
