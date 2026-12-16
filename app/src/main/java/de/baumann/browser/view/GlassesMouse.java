package de.baumann.browser.view;

import android.graphics.Matrix;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;

import de.baumann.browser.R;

/** Maps glasses rotation to a pointer drawn over the browser's visible viewport. */
public final class GlassesMouse implements SensorEventListener {
    private static final float NOISE_FLOOR = 0.015f;
    private static final float WIDTHS_PER_RADIAN = 1.5f;
    private static final float HEIGHTS_PER_RADIAN = 2f;

    private final View viewport;
    private final SensorManager sensors;
    private final Drawable cursor;
    private final int cursorSize;
    private boolean active;
    private boolean paused;
    private long lastSample;
    private float x, y;

    public GlassesMouse(View viewport) {
        this.viewport = viewport;
        sensors = viewport.getContext().getSystemService(SensorManager.class);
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
        Sensor gyro = sensors == null ? null : sensors.getDefaultSensor(Sensor.TYPE_GYROSCOPE);
        if (gyro == null || !sensors.registerListener(this, gyro, SensorManager.SENSOR_DELAY_GAME)) return false;
        active = true;
        lastSample = 0;
        x = y = 0.5f;
        if (!paused) showCursor();
        return true;
    }

    public void stop() {
        if (!active) return;
        active = false;
        sensors.unregisterListener(this);
        viewport.getOverlay().remove(cursor);
    }

    public void setPaused(boolean paused) {
        if (this.paused == paused) return;
        this.paused = paused;
        lastSample = 0;
        if (!active) return;
        if (paused) viewport.getOverlay().remove(cursor);
        else showCursor();
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (!active || paused) return;
        long elapsed = event.timestamp - lastSample;
        lastSample = event.timestamp;
        if (!viewport.hasWindowFocus()) return;
        if (elapsed > 0 && elapsed <= 100_000_000L) {
            float seconds = elapsed / 1_000_000_000f;
            // Android axes point to the wearer's right (+X) and up (+Y).
            x = clamp(x - removeNoise(event.values[1]) * seconds * WIDTHS_PER_RADIAN);
            y = clamp(y - removeNoise(event.values[0]) * seconds * HEIGHTS_PER_RADIAN);
        }
        updateCursor();
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    public void click(NinjaWebView web) {
        if (!active || paused || !web.isShown() || web.getParent() != viewport) return;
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

    private static float removeNoise(float rate) {
        return Math.abs(rate) <= NOISE_FLOOR ? 0 : rate;
    }

    private static float clamp(float coordinate) {
        return Math.max(0, Math.min(1, coordinate));
    }
}
