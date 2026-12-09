package com.ebaiboly.ancien;

import android.app.Activity;
import android.content.Context;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AlphaAnimation;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.TextView;

/**
 * SheetModal.tsx: a centered card over a 40 % dark veil, 28 from the sides,
 * at most 80 % of the screen high: the title and ×, a hairline, the content
 * (which shrinks and scrolls when it doesn't fit), then the footer's outline
 * button. A tap on the veil, ×, the button or Back closes it.
 */
final class SheetDialog {
    private static final int EDGE = 24;

    private final PopupWindow popup;
    private final FrameLayout body;

    private SheetDialog(PopupWindow popup, FrameLayout body) {
        this.popup = popup;
        this.body = body;
    }

    /** footer: the outline button's label (SheetButton), or null for none. onClose may be null. */
    static SheetDialog show(Activity a, String title, View content, String footer, Runnable onClose) {
        return show(a, title, content, footer, null, null, onClose);
    }

    /** As above, with a filled button after the outline one (action, then the sheet closes). */
    static SheetDialog show(final Activity a, String title, View content, String footer, String actionLabel,
                            final Runnable action, final Runnable onClose) {
        final Palette p = Palette.of(a);
        final PopupWindow popup = new PopupWindow(a);
        FrameLayout veil = new FrameLayout(a);
        veil.setBackgroundColor(0x66000000); // rgba(0,0,0,0.4)
        veil.setPadding(Ui.dp(a, 28), Ui.dp(a, EDGE), Ui.dp(a, 28), Ui.dp(a, EDGE));
        veil.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                popup.dismiss();
            }
        });

        Card card = new Card(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setClickable(true); // taps on the card don't reach the veil
        card.setBackgroundDrawable(Ui.rounded(a, p.backgroundSecondary, 16, 0));

        LinearLayout header = new LinearLayout(a);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(Ui.dp(a, 20), Ui.dp(a, 8), Ui.dp(a, 8), Ui.dp(a, 8));
        if (title != null) {
            TextView t = Ui.text(a, title, 18, p.textPrimary, true);
            t.setSingleLine(true);
            t.setEllipsize(TextUtils.TruncateAt.END);
            t.setPadding(0, 0, Ui.dp(a, 12), 0);
            header.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        } else {
            header.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1));
        }
        TextView close = Ui.centered(a, "×", 28, p.textSecondary, false);
        close.setContentDescription("Hidio");
        close.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                popup.dismiss();
            }
        });
        header.addView(close, new LinearLayout.LayoutParams(Ui.dp(a, 44), Ui.dp(a, 44)));
        card.addView(header);
        if (title != null) card.addView(hairline(a, p));

        FrameLayout body = new FrameLayout(a);
        body.addView(content);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        card.addView(body, bl);

        if (footer != null) {
            card.addView(hairline(a, p));
            LinearLayout foot = new LinearLayout(a);
            foot.setPadding(Ui.dp(a, 20), Ui.dp(a, 16), Ui.dp(a, 20), Ui.dp(a, 16));
            foot.addView(button(a, p, footer, new Runnable() {
                public void run() {
                    popup.dismiss();
                }
            }), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            if (actionLabel != null) {
                LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
                al.leftMargin = Ui.dp(a, 12);
                foot.addView(filled(a, p, actionLabel, new Runnable() {
                    public void run() {
                        popup.dismiss();
                        action.run();
                    }
                }), al);
            }
            card.addView(foot);
        }

        veil.addView(card, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_VERTICAL));
        popup.setContentView(veil);
        popup.setWidth(ViewGroup.LayoutParams.FILL_PARENT);
        popup.setHeight(ViewGroup.LayoutParams.FILL_PARENT);
        popup.setBackgroundDrawable(new ColorDrawable(0));
        popup.setFocusable(true); // Back closes it
        popup.setOnDismissListener(new PopupWindow.OnDismissListener() {
            public void onDismiss() {
                if (onClose != null) onClose.run();
            }
        });
        popup.showAtLocation(a.getWindow().getDecorView(), Gravity.NO_GRAVITY, 0, 0);
        AlphaAnimation fade = new AlphaAnimation(0f, 1f); // animationType="fade"
        fade.setDuration(200);
        veil.startAnimation(fade);
        return new SheetDialog(popup, body);
    }

    /** Swaps the content (a loading state for the result, say). */
    void setContent(View content) {
        body.removeAllViews();
        body.addView(content);
    }

    void dismiss() {
        popup.dismiss();
    }

    boolean showing() {
        return popup.isShowing();
    }

    /** SheetButton, outline: 48 high, radius 24, a 1.5 border and bold 16 text in the readable accent. */
    static View button(Context c, Palette p, String label, final Runnable run) {
        int accent = Palette.readableAccent(p.accent, p.backgroundSecondary);
        TextView b = Ui.centered(c, label, 16, accent, true);
        b.setMinHeight(Ui.dp(c, 48));
        b.setPadding(Ui.dp(c, 16), 0, Ui.dp(c, 16), 0);
        android.graphics.drawable.StateListDrawable bg = new android.graphics.drawable.StateListDrawable();
        bg.addState(new int[]{android.R.attr.state_pressed}, outline(c, Palette.alpha(accent, 0.08f), accent));
        bg.addState(new int[]{}, outline(c, 0, accent));
        b.setBackgroundDrawable(bg);
        b.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                run.run();
            }
        });
        return b;
    }

    /** SheetButton, filled: accentFill's colours, a little see-through while pressed. */
    static View filled(Context c, Palette p, String label, final Runnable run) {
        int[] f = ColorMath.accentFill(p.accent);
        TextView b = Ui.centered(c, label, 16, f[1], true);
        b.setMinHeight(Ui.dp(c, 48));
        b.setPadding(Ui.dp(c, 16), 0, Ui.dp(c, 16), 0);
        b.setBackgroundDrawable(Ui.rounded(c, f[0], 24, 0));
        Ui.dimWhenPressed(b);
        b.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                run.run();
            }
        });
        return b;
    }

    private static GradientDrawable outline(Context c, int fill, int border) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(Ui.dp(c, 24));
        d.setStroke(Ui.dp(c, 1.5f), border);
        return d;
    }

    private static View hairline(Context c, Palette p) {
        View v = new View(c);
        v.setBackgroundColor(p.divider);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 1));
        return v;
    }

    /** maxHeight: min(80 % of the screen, the screen less the edges). */
    private static final class Card extends LinearLayout {
        Card(Context c) {
            super(c);
        }

        @Override
        protected void onMeasure(int w, int h) {
            int screen = getResources().getDisplayMetrics().heightPixels;
            int max = Math.min((int) (screen * 0.8f), screen - 2 * Ui.dp(getContext(), EDGE));
            super.onMeasure(w, MeasureSpec.makeMeasureSpec(max, MeasureSpec.AT_MOST));
        }
    }
}
