package de.baumann.browser.view;

import android.view.InputDevice;
import android.view.MotionEvent;

public final class GlassesPointer {
    public static boolean isDirectPointer(MotionEvent event) {
        int tool = event.getToolType(0);
        return isMouse(event) || tool == MotionEvent.TOOL_TYPE_STYLUS || tool == MotionEvent.TOOL_TYPE_ERASER
                // Desktop mirroring can inject a mouse click as a virtual touchscreen tap.
                || (event.getDeviceId() <= 0 && event.isFromSource(InputDevice.SOURCE_TOUCHSCREEN));
    }

    public static boolean isMouse(MotionEvent event) {
        int tool = event.getToolType(0);
        return tool == MotionEvent.TOOL_TYPE_MOUSE
                || (tool == MotionEvent.TOOL_TYPE_UNKNOWN && event.isFromSource(InputDevice.SOURCE_MOUSE));
    }

    private GlassesPointer() {}
}
