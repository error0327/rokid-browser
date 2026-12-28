package de.baumann.browser.view;

import android.graphics.Matrix;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;

import de.baumann.browser.R;

/** Maps glasses rotation to a pointer drawn over the browser's visible viewport. */
public final class GlassesMouse {
    private final View viewport;
    private final HeadMotion motion;
    private final Drawable cursor;
    private final int cursorSize;
    private boolean active;
    private boolean paused;
    private boolean watchingVideo;
    private boolean hiddenForVideo;
    private final Runnable videoExpired = this::endVideo;
    private final Runnable hideCursor = this::hideForVideo;
    private float x, y;

    public GlassesMouse(View viewport) {
        this.viewport = viewport;
        motion = new HeadMotion(viewport, (dx, dy) -> {
            x = clamp(x + dx);
            y = clamp(y + dy);
            updateCursor();
        });
        cursor = viewport.getContext().getDrawable(R.drawable.icon_glasses_cursor).mutate();
        cursorSize = cursor.getIntrinsicWidth();
        viewport.addOnLayoutChangeListener((view, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            if (active && !paused) updateCursor();
        });
    }

    public boolean isActive() {
        return active;
    }

    public boolean start() {
        if (active) return true;
        if (!paused && !motion.start()) return false;
        active = true;
        x = y = 0.5f;
        if (!paused) showCursor();
        return true;
    }

    public void stop() {
        if (!active) return;
        active = false;
        endVideo();
        motion.stop();
        viewport.getOverlay().remove(cursor);
    }

    public void setPaused(boolean paused) {
        if (this.paused == paused) return;
        this.paused = paused;
        if (!active) return;
        if (paused) {
            endVideo();
            motion.stop();
            viewport.getOverlay().remove(cursor);
        } else if (motion.start()) showCursor();
        else stop();
    }

    public void videoProgress() {
        if (!active || paused) return;
        if (!watchingVideo) {
            watchingVideo = true;
            viewport.postDelayed(hideCursor, 10_000);
        }
        // A removed, paused or stalled player stops sending progress events.
        viewport.removeCallbacks(videoExpired);
        viewport.postDelayed(videoExpired, 1_500);
    }

    public void endVideo() {
        watchingVideo = false;
        viewport.removeCallbacks(videoExpired);
        viewport.removeCallbacks(hideCursor);
        revealCursor();
    }

    /** Returns true if this gesture should only reveal the pointer. */
    public boolean pointerInput() {
        if (!watchingVideo) return false;
        viewport.removeCallbacks(hideCursor);
        viewport.postDelayed(hideCursor, 10_000);
        return revealCursor();
    }

    private void hideForVideo() {
        hiddenForVideo = true;
        motion.stop();
        viewport.getOverlay().remove(cursor);
    }

    private boolean revealCursor() {
        if (!hiddenForVideo) return false;
        hiddenForVideo = false;
        if (active && !paused) {
            if (motion.start()) showCursor();
            else stop();
        }
        return true;
    }

    public void click(NinjaWebView web) {
        if (!active || paused || hiddenForVideo || !web.isShown() || web.getParent() != viewport) return;
        float[] point = {cursorX() - web.getLeft(), cursorY() - web.getTop()};
        Matrix fromViewport = new Matrix();
        if (!web.getMatrix().invert(fromViewport)) return;
        fromViewport.mapPoints(point);
        if (point[0] < 0 || point[0] >= web.getWidth() || point[1] < 0 || point[1] >= web.getHeight()) return;

        MotionEvent.PointerProperties pointer = new MotionEvent.PointerProperties();
        pointer.id = 0;
        pointer.toolType = MotionEvent.TOOL_TYPE_MOUSE;
        MotionEvent.PointerCoords coords = new MotionEvent.PointerCoords();
        coords.x = point[0];
        coords.y = point[1];
        coords.pressure = 1;
        long now = SystemClock.uptimeMillis();
        MotionEvent.PointerProperties[] pointers = {pointer};
        MotionEvent.PointerCoords[] coordinates = {coords};
        MotionEvent down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, 1, pointers, coordinates,
                0, MotionEvent.BUTTON_PRIMARY, 1, 1, 0, 0, InputDevice.SOURCE_MOUSE, 0);
        coords.pressure = 0;
        MotionEvent up = MotionEvent.obtain(now, now, MotionEvent.ACTION_UP, 1, pointers, coordinates,
                0, 0, 1, 1, 0, 0, InputDevice.SOURCE_MOUSE, 0);
        try {
            web.dispatchTouchEvent(down);
            web.dispatchTouchEvent(up);
        } finally {
            down.recycle();
            up.recycle();
        }
    }

    private void showCursor() {
        updateCursor();
        viewport.getOverlay().add(cursor);
    }

    private void updateCursor() {
        int inset = cursorSize / 12;
        int left = Math.round(cursorX()) - inset;
        int top = Math.round(cursorY()) - inset;
        Rect bounds = cursor.getBounds();
        if (bounds.left != left || bounds.top != top || bounds.width() != cursorSize) {
            cursor.setBounds(left, top, left + cursorSize, top + cursorSize);
            viewport.invalidate();
        }
    }

    private float cursorX() {
        return x * Math.max(0, viewport.getWidth() - 1);
    }

    private float cursorY() {
        return y * Math.max(0, viewport.getHeight() - 1);
    }

    private static float clamp(float coordinate) {
        return Math.max(0, Math.min(1, coordinate));
    }
}
