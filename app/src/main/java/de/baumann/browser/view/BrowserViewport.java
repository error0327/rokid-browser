package de.baumann.browser.view;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.widget.FrameLayout;

/** Gives scaled web pages a larger layout area inside the same HUD bounds. */
public final class BrowserViewport extends FrameLayout {
    public BrowserViewport(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        for (int index = 0; index < getChildCount(); index++) {
            View child = getChildAt(index);
            if (child instanceof NinjaWebView web && web.getVisibility() != GONE && web.getScaleX() != 1f) {
                web.measure(expand(web.getMeasuredWidth(), web.getScaleX()),
                        expand(web.getMeasuredHeight(), web.getScaleY()));
            }
        }
    }

    private static int expand(int size, float scale) {
        return MeasureSpec.makeMeasureSpec(Math.round(size / scale), MeasureSpec.EXACTLY);
    }
}
