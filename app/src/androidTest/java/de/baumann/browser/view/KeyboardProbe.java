package de.baumann.browser.view;

import android.widget.EditText;
import de.baumann.browser.activity.BrowserActivity;

/** Drive the real popup through its motion and one-key navigation paths. */
public final class KeyboardProbe {
    private final FullKeyboardView grid;
    private final GlassesKeyboard keyboard;

    public KeyboardProbe(BrowserActivity browser) {
        keyboard = (GlassesKeyboard) field(browser, "glassesKeyboard");
        grid = (FullKeyboardView) field(keyboard, "full");
        if (grid == null) throw new AssertionError("Expected full keyboard");
    }

    private static Object field(Object owner, String name) {
        try {
            var field = owner.getClass().getDeclaredField(name);
            field.setAccessible(true);
            return field.get(owner);
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError(failure);
        }
    }

    public void selectText() { ((EditText) field(keyboard, "editor")).selectAll(); }
    public boolean visible() { return grid.isAttachedToWindow(); }

    public void checkEditorAboveKeys() {
        android.view.View editor = (android.view.View) field(keyboard, "editor");
        int[] input = new int[2], keys = new int[2];
        editor.getLocationOnScreen(input);
        grid.getLocationOnScreen(keys);
        float bottom = input[1] + editor.getHeight() * editor.getScaleY();
        if (input[1] < 0 || editor.getHeight() <= 0 || bottom > keys[1] + 1
                || keys[1] + grid.getHeight() > grid.getResources().getDisplayMetrics().heightPixels) {
            throw new AssertionError(editor + " at " + input[1] + ".." + bottom + ", grid " + keys[1] + ".."
                    + (keys[1] + grid.getHeight()));
        }
    }

    public void checkMotion() {
        HeadMotion motion = (HeadMotion) field(grid, "motion");
        motion.sample(1_000_000_000L, 0, 0);
        motion.sample(1_050_000_000L, 0, -1.5f);
        if (!grid.selectedKey().equals("h")) throw new AssertionError("Yaw " + grid.selectedKey());
        motion.sample(1_100_000_000L, 1.7f, 0);
        if (!grid.selectedKey().equals("u")) throw new AssertionError("Pitch " + grid.selectedKey());
        motion.sample(1_150_000_000L, .01f, -.01f);
        if (!grid.selectedKey().equals("u")) throw new AssertionError("Noise moved selection");
    }

    public void aim(String value) {
        for (int i = 0; i < 80; i++) {
            if (grid.selectedKey().equals(value)) return;
            grid.step(1);
        }
        throw new AssertionError("Missing key " + value);
    }

    public void checkSingleLanguage() {
        for (int i = 0; i < 80; i++) {
            if (grid.selectedKey().equals("Language")) throw new AssertionError("Unexpected language switch");
            grid.step(1);
        }
    }
}
