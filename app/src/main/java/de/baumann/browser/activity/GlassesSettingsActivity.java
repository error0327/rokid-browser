package de.baumann.browser.activity;

import android.view.FocusFinder;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;

import androidx.appcompat.app.AppCompatActivity;

import de.baumann.browser.view.GlassesDirectionKeys;

/** Navigate every settings screen with either axis of the temple touchpad. */
abstract class GlassesSettingsActivity extends AppCompatActivity {
    private final GlassesDirectionKeys directionKeys = new GlassesDirectionKeys();

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        int step = GlassesDirectionKeys.direction(event);
        if (step == 0) return super.dispatchKeyEvent(event);
        if (directionKeys.take(event)) {
            int direction = step < 0 ? View.FOCUS_UP : View.FOCUS_DOWN;
            View focus = getCurrentFocus();
            View next = focus == null
                    ? FocusFinder.getInstance().findNextFocus((ViewGroup) getWindow().getDecorView(), null, direction)
                    : focus.focusSearch(direction);
            if (next != null) next.requestFocus(direction);
        }
        return true;
    }
}
