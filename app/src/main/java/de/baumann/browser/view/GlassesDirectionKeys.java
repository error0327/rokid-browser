package de.baumann.browser.view;

import android.view.KeyEvent;

/** Treat horizontal and vertical reports of the same swipe as one step. */
public final class GlassesDirectionKeys {
    private static final int DUPLICATE_AXIS_WINDOW_MS = 65;
    private int lastDirection;
    private boolean lastHorizontal;
    private long lastTime = -1;
    private long lastTouchTime = -1;

    public static int direction(KeyEvent event) {
        return switch (event.getKeyCode()) {
            case KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_UP -> -1;
            case KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_DOWN -> 1;
            default -> 0;
        };
    }

    public boolean take(KeyEvent event) {
        if (event.getAction() != KeyEvent.ACTION_DOWN || event.getRepeatCount() != 0) return false;
        int direction = direction(event);
        if (direction == 0) return false;
        int key = event.getKeyCode();
        boolean horizontal = key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_DPAD_RIGHT;
        long time = event.getEventTime();
        if (lastTouchTime >= 0 && time >= lastTouchTime && time - lastTouchTime <= DUPLICATE_AXIS_WINDOW_MS) {
            return false;
        }
        if (direction == lastDirection && horizontal != lastHorizontal && time >= lastTime
                && time - lastTime <= DUPLICATE_AXIS_WINDOW_MS) return false;
        lastDirection = direction;
        lastHorizontal = horizontal;
        lastTime = time;
        return true;
    }

    public boolean takeTouch(int direction, long downTime, long upTime) {
        lastTouchTime = upTime;
        // Some touchpads send the directional key before starting the touch stream.
        return !(lastTime >= 0 && direction == lastDirection && downTime >= lastTime
                && downTime - lastTime <= DUPLICATE_AXIS_WINDOW_MS);
    }
}
