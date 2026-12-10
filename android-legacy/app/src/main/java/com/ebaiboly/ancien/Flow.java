package com.ebaiboly.ancien;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

/**
 * flexDirection row + flexWrap wrap with a gap: children left to right,
 * onto a new line when the row is full (the dictionary's chips).
 */
final class Flow extends ViewGroup {
    private final int gap;
    /** justifyContent center: each line in the middle. */
    boolean centered;
    /** marginLeft auto on the last child: at the right end of its line. */
    boolean spread;

    Flow(Context c, int gapDp) {
        super(c);
        gap = Ui.dp(c, gapDp);
    }

    @Override
    protected void onMeasure(int w, int h) {
        int width = MeasureSpec.getSize(w) - getPaddingLeft() - getPaddingRight();
        int x = 0, y = 0, line = 0, used = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View c = getChildAt(i);
            if (c.getVisibility() == GONE) continue;
            c.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.AT_MOST),
                    MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
            if (x > 0 && x + c.getMeasuredWidth() > width) {
                x = 0;
                y += line + gap;
                line = 0;
            }
            used = Math.max(used, x + c.getMeasuredWidth());
            x += c.getMeasuredWidth() + gap;
            line = Math.max(line, c.getMeasuredHeight());
        }
        // Wrap content hugs the widest line, like a View with alignSelf flex-start.
        int size = MeasureSpec.getMode(w) == MeasureSpec.EXACTLY ? MeasureSpec.getSize(w)
                : Math.min(MeasureSpec.getSize(w), used + getPaddingLeft() + getPaddingRight());
        setMeasuredDimension(size, y + line + getPaddingTop() + getPaddingBottom());
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int width = r - l - getPaddingLeft() - getPaddingRight();
        int x = 0, y = 0, line = 0, indent = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View c = getChildAt(i);
            if (c.getVisibility() == GONE) continue;
            if (x > 0 && x + c.getMeasuredWidth() > width) {
                x = 0;
                y += line + gap;
                line = 0;
            }
            if (x == 0) indent = centered ? Math.max(0, (width - lineWidth(i, width)) / 2) : 0;
            if (spread && i == getChildCount() - 1) x = Math.max(x, width - c.getMeasuredWidth());
            int left = getPaddingLeft() + indent + x, top = getPaddingTop() + y;
            c.layout(left, top, left + c.getMeasuredWidth(), top + c.getMeasuredHeight());
            x += c.getMeasuredWidth() + gap;
            line = Math.max(line, c.getMeasuredHeight());
        }
    }

    /** The width of the line that starts with child first. */
    private int lineWidth(int first, int width) {
        int x = 0;
        for (int i = first; i < getChildCount(); i++) {
            View c = getChildAt(i);
            if (c.getVisibility() == GONE) continue;
            if (x > 0 && x + gap + c.getMeasuredWidth() > width) break;
            x += (x > 0 ? gap : 0) + c.getMeasuredWidth();
        }
        return x;
    }
}
