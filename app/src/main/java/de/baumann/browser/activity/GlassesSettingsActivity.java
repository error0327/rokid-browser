package de.baumann.browser.activity;

import android.view.FocusFinder;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;

import androidx.appcompat.app.AppCompatActivity;

import de.baumann.browser.view.GlassesDirectionKeys;
import de.baumann.browser.R;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import android.content.DialogInterface;

/** Navigate every settings screen with either axis of the temple touchpad. */
abstract class GlassesSettingsActivity extends AppCompatActivity {
    private final GlassesDirectionKeys directionKeys = new GlassesDirectionKeys();

    protected void confirmDelete(String message, Runnable delete) {
        var dialog = new MaterialAlertDialogBuilder(this, R.style.RokidDialog)
                .setMessage(message)
                .setNegativeButton(R.string.app_cancel, null)
                .setPositiveButton(R.string.menu_delete, (window, which) -> delete.run())
                .show();
        var cancel = dialog.getButton(DialogInterface.BUTTON_NEGATIVE);
        var confirm = dialog.getButton(DialogInterface.BUTTON_POSITIVE);
        cancel.setFocusableInTouchMode(true);
        cancel.requestFocus();
        var keys = new GlassesDirectionKeys();
        dialog.setOnKeyListener((window, code, event) -> {
            int step = GlassesDirectionKeys.direction(event);
            if (step == 0) return false;
            if (keys.take(event)) (step < 0 ? cancel : confirm).requestFocus();
            return true;
        });
    }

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
