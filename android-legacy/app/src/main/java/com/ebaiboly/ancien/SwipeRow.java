package com.ebaiboly.ancien;

import android.content.Context;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.FrameLayout;

/**
 * A row that slides left to show the red "Esory" (96 wide) behind it, as the
 * RN app's Swipeable rows do (NotesScreen.tsx, CultModeScreen.tsx).
 */
final class SwipeRow extends FrameLayout {
    private final View front, back;
    private final int open, slop;
    private float downX, downY, startOffset;
    private int offset;
    private boolean dragging;

    SwipeRow(Context c, View front, View back) {
        super(c);
        this.front = front;
        this.back = back;
        back.setVisibility(INVISIBLE);
        open = Ui.dp(c, 96);
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        addView(back, new LayoutParams(open, ViewGroup.LayoutParams.FILL_PARENT, Gravity.RIGHT));
        addView(front, new LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    @Override
    protected void onMeasure(int w, int h) {
        // The red button is as tall as the row.
        front.measure(w, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        int height = front.getMeasuredHeight();
        super.onMeasure(w, MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        front.layout(offset, 0, offset + front.getMeasuredWidth(), front.getMeasuredHeight());
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        switch (e.getAction()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX();
                downY = e.getY();
                startOffset = offset;
                dragging = false;
                break;
            case MotionEvent.ACTION_MOVE:
                float dx = e.getX() - downX, dy = e.getY() - downY;
                if (Math.abs(dx) > slop && Math.abs(dx) > Math.abs(dy)) {
                    dragging = true;
                    getParent().requestDisallowInterceptTouchEvent(true);
                }
                break;
            default:
                break;
        }
        return dragging;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getAction()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX();
                startOffset = offset;
                return true;
            case MotionEvent.ACTION_MOVE:
                slide(Math.round(startOffset + e.getX() - downX));
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                slide(offset < -open / 2 ? -open : 0);
                dragging = false;
                return true;
            default:
                return true;
        }
    }

    private void slide(int to) {
        offset = Math.max(-open, Math.min(0, to));
        back.setVisibility(offset < 0 ? VISIBLE : INVISIBLE);
        front.layout(offset, 0, offset + front.getMeasuredWidth(), front.getMeasuredHeight());
        invalidate();
    }
}
