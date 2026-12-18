package de.baumann.browser.view;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.TextView;

import androidx.preference.PreferenceManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import de.baumann.browser.R;

/** An in-app keyboard that leaves focus on the active Android or WebView editor. */
public final class GlassesKeyboard {
    private static final int GREEN = 0xff70ff8a;
    private final SharedPreferences prefs;
    private final List<KeyboardLanguage> languages;
    private KeyboardLanguage language;
    private final FullKeyboardView full;
    private String pendingKey;
    private final Runnable confirmKey = this::confirmTap;
    // Digits and punctuation adapted from TvKeyboardLayouts.kt. See THIRD_PARTY_NOTICES.md.
    private static final String[] SYMBOLS = {"12345", "67890", "-_.,:", "/?&=#", "@%+!'",
            "$*()\"", "[\\]{}","<>;^|","~`"};
    private static final String DOT_COM = ".com";
    private static final String DOT_CO_DOT = ".co.";

    private final View editor;
    private final InputConnection connection;
    private final EditorInfo info;
    private final BooleanSupplier editorActive;
    private final Runnable submit;
    private final Runnable voice;
    private final boolean webDictation;
    private final PopupWindow window;
    private final Runnable onTouchActivity;
    private final LinearLayout row;
    private final TextView title;
    private final TextView hint;
    private final boolean numeric;
    private final String[] tools;
    private final GlassesDirectionKeys directionKeys = new GlassesDirectionKeys();
    private boolean symbols;
    private boolean shifted;
    private int group = -1;
    private int category;
    private int selection;
    private float touchX, touchY;
    private boolean touchActive;
    private volatile boolean open;
    private long lastTouch;
    private long lastKey;

    public GlassesKeyboard(View editor, InputConnection connection, EditorInfo info,
                           BooleanSupplier editorActive, Runnable submit, Runnable voice, Runnable closed,
                           Runnable onTouchActivity) {
        this.editor = editor;
        this.connection = connection;
        this.info = info;
        this.editorActive = editorActive;
        this.submit = submit;
        this.voice = voice;
        webDictation = voice != null && submit == null;
        this.onTouchActivity = onTouchActivity;
        int inputClass = info.inputType & InputType.TYPE_MASK_CLASS;
        numeric = inputClass == InputType.TYPE_CLASS_NUMBER || inputClass == InputType.TYPE_CLASS_PHONE;
        symbols = numeric;

        ArrayList<String> actions = new ArrayList<>();
        Collections.addAll(actions, "Space", "Delete");
        if (!numeric) Collections.addAll(actions, DOT_COM, DOT_CO_DOT);
        Collections.addAll(actions, "Shift", "123 / ABC", "←", "→");
        if (voice != null && !webDictation) actions.add("Voice");
        Collections.addAll(actions, "Done", "Close");
        tools = actions.toArray(new String[0]);

        Context context = editor.getContext();
        prefs = PreferenceManager.getDefaultSharedPreferences(context);
        languages = KeyboardLanguage.enabled(prefs);
        language = languages.get(0);
        for (KeyboardLanguage candidate : languages) {
            if (candidate.name().equals(prefs.getString(KeyboardLanguage.CURRENT, ""))) language = candidate;
        }
        full = prefs.getBoolean(KeyboardLanguage.FULL, false) ? new FullKeyboardView(editor, onTouchActivity) : null;
        if (full == null) {
            LinearLayout panel = new LinearLayout(context);
            panel.setOrientation(LinearLayout.VERTICAL);
            panel.setBackgroundColor(Color.BLACK);
            panel.setPadding(dp(8), dp(8), dp(8), dp(12));
            panel.setDefaultFocusHighlightEnabled(false);
            title = label(context, 16);
            panel.addView(title, new LinearLayout.LayoutParams(-1, dp(28)));
            row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            panel.addView(row, new LinearLayout.LayoutParams(-1, dp(52)));
            hint = label(context, 12);
            panel.addView(hint, new LinearLayout.LayoutParams(-1, dp(26)));
            panel.setOnTouchListener((view, event) -> touch(event, -1));
            window = new PopupWindow(panel, ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, false);
        } else {
            title = hint = null;
            row = null;
            // Capture temple taps anywhere while leaving focus on the native or web editor.
            FrameLayout overlay = new FrameLayout(context);
            overlay.setDefaultFocusHighlightEnabled(false);
            overlay.setOnTouchListener((view, event) -> dispatchTouchpad(event));
            overlay.addView(full, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
            window = new PopupWindow(overlay, -1, -1, false);
            // The HUD already accounts for display position and system bars.
            // Use the same screen coordinates even when anchored to the search dialog.
            window.setIsLaidOutInScreen(true);
            window.setClippingEnabled(false);
        }
        window.setAnimationStyle(0);
        window.setBackgroundDrawable(new ColorDrawable(full == null ? Color.BLACK : Color.TRANSPARENT));
        window.setOutsideTouchable(true);
        window.setInputMethodMode(PopupWindow.INPUT_METHOD_NOT_NEEDED);
        window.setOnDismissListener(() -> {
            open = false;
            pendingKey = null;
            editor.removeCallbacks(confirmKey);
            if (full != null) full.stop();
            closed.run();
        });
        render();
    }

    public int fullHeight() {
        return full == null ? 0 : full.preferredHeight();
    }

    public void show(int bottomOffset) {
        open = true;
        if (full != null) {
            ((FrameLayout.LayoutParams) full.getLayoutParams()).bottomMargin = bottomOffset;
            bottomOffset = 0;
            full.start();
        }
        window.showAtLocation(editor, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL, 0, bottomOffset);
    }

    private void confirmTap() {
        String key = pendingKey;
        pendingKey = null;
        if (open && key != null && editor.hasWindowFocus() && editorActive.getAsBoolean()) activate(key);
    }

    private void tapFull() {
        if (pendingKey != null) {
            dismiss();
            return;
        }
        // Lock the key at tap time. A double-tap exits without committing either tap.
        pendingKey = full.selectedKey();
        editor.postDelayed(confirmKey, ViewConfiguration.getDoubleTapTimeout());
    }

    public boolean dispatchTouchpad(MotionEvent event) {
        if (!open || full == null) return false;
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN && GlassesPointer.isDirectPointer(event)
                && !event.isFromSource(android.view.InputDevice.SOURCE_TOUCHPAD)) {
            full.pointAt(event.getRawX(), event.getRawY());
        }
        return touch(event, -1);
    }

    public void dismiss() {
        open = false;
        window.dismiss();
    }

    public boolean edits(View view) {
        return editor == view;
    }

    public static boolean acceptsDictation(EditorInfo info) {
        if ((info.inputType & InputType.TYPE_MASK_CLASS) != InputType.TYPE_CLASS_TEXT) return false;
        int variation = info.inputType & InputType.TYPE_MASK_VARIATION;
        return variation != InputType.TYPE_TEXT_VARIATION_PASSWORD
                && variation != InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                && variation != InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD;
    }

    public void insertDictation(String text) {
        if (open) insert(text);
    }

    public boolean dispatch(KeyEvent event) {
        if (!open || (event.getFlags() & KeyEvent.FLAG_SOFT_KEYBOARD) != 0) return false;
        boolean tab = event.getKeyCode() == KeyEvent.KEYCODE_TAB;
        int direction = tab ? (event.isShiftPressed() ? -1 : 1) : GlassesDirectionKeys.direction(event);
        boolean tap = event.getKeyCode() == KeyEvent.KEYCODE_DPAD_CENTER
                || event.getKeyCode() == KeyEvent.KEYCODE_ENTER || event.getKeyCode() == KeyEvent.KEYCODE_BUTTON_A
                || event.getKeyCode() == KeyEvent.KEYCODE_SPACE;
        if (event.getKeyCode() == KeyEvent.KEYCODE_BACK) {
            if (event.getAction() == KeyEvent.ACTION_UP) back();
            return true;
        }
        if (direction == 0 && !tap) return false;
        if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0
                && !touchActive && event.getEventTime() - lastTouch > 65) {
            lastKey = event.getEventTime();
            if (!tap && (tab || directionKeys.take(event))) move(direction);
        } else if (tap && event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()
                && !touchActive && event.getEventTime() - lastTouch > 65) {
            lastKey = event.getEventTime();
            if (full != null) tapFull();
            else select();
        }
        return true;
    }

    private boolean touch(MotionEvent event, int key) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN -> {
                onTouchActivity.run();
                touchActive = true;
                touchX = event.getRawX();
                touchY = event.getRawY();
            }
            case MotionEvent.ACTION_CANCEL -> touchActive = false;
            case MotionEvent.ACTION_UP -> {
                if (!touchActive) return true;
                touchActive = false;
                lastTouch = event.getEventTime();
                if (lastTouch - lastKey <= 65) return true;
                float dx = event.getRawX() - touchX;
                float dy = event.getRawY() - touchY;
                float distance = Math.abs(dx) >= Math.abs(dy) ? dx : dy;
                if (Math.abs(distance) >= dp(22)) move(distance > 0 ? 1 : -1);
                else if (full != null) tapFull();
                else {
                    if (key >= 0) selection = key;
                    select();
                }
            }
        }
        return true;
    }

    private void move(int direction) {
        if (full != null) {
            full.step(direction);
            return;
        }
        selection = Math.floorMod(selection + direction, options().length);
        render();
    }

    private void back() {
        if (group < 0) dismiss();
        else returnToCategories();
    }

    private void returnToCategories() {
        group = -1;
        selection = category;
        render();
    }

    private String[] groups() {
        if (numeric) return new String[]{"12345", "67890", "+-.,", "#*"};
        return symbols ? SYMBOLS : language.groups;
    }

    private String[] options() {
        String[] groups = groups();
        if (group == groups.length) return tools;
        if (group >= 0) {
            String chars = shifted && !symbols ? groups[group].toUpperCase(Locale.ROOT) : groups[group];
            return chars.chars().mapToObj(c -> Character.toString((char) c)).toArray(String[]::new);
        }
        boolean go = submit != null || (info.inputType & InputType.TYPE_TEXT_FLAG_MULTI_LINE) == 0;
        boolean switchable = languages.size() > 1 && !numeric;
        String[] labels = new String[groups.length + 1 + (go ? 1 : 0) + (webDictation ? 1 : 0) + (switchable ? 1 : 0)];
        for (int i = 0; i < groups.length; i++) {
            String chars = groups[i];
            labels[i] = !symbols ? (chars.charAt(0) + "–" + chars.charAt(chars.length() - 1))
                    .toUpperCase(Locale.ROOT) : chars;
        }
        labels[groups.length] = "Tools";
        if (go) labels[groups.length + 1] = "Go";
        if (switchable) labels[labels.length - 1 - (webDictation ? 1 : 0)] = "Language";
        if (webDictation) labels[labels.length - 1] = "Voice";
        return labels;
    }

    private void select() {
        if (group < 0) {
            if (selection > groups().length) {
                activate(options()[selection]);
                return;
            }
            category = selection;
            group = selection;
            selection = 0;
            render();
            return;
        }
        activate(options()[selection]);
    }

    private KeyboardLanguage nextLanguage() {
        return languages.get((languages.indexOf(language) + 1) % languages.size());
    }

    private void activate(String key) {
        switch (key) {
            case "Language" -> {
                language = nextLanguage();
                prefs.edit().putString(KeyboardLanguage.CURRENT, language.name()).apply();
                shifted = symbols = false;
                category = 0;
                returnToCategories();
            }
            case "Space" -> insert(" ");
            case "Delete" -> edit(c -> {
                c.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL));
                c.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL));
            });
            case "Shift" -> {
                shifted = !shifted;
                returnToCategories();
            }
            case "123 / ABC" -> {
                if (numeric) return;
                symbols = !symbols;
                category = 0;
                returnToCategories();
            }
            case "←" -> cursor(KeyEvent.KEYCODE_DPAD_LEFT);
            case "→" -> cursor(KeyEvent.KEYCODE_DPAD_RIGHT);
            case "Voice" -> voice.run();
            case "Go", "Done" -> finish();
            case "Close" -> dismiss();
            default -> {
                insert(key);
                if (full == null || shifted) {
                    shifted = false;
                    returnToCategories();
                }
            }
        }
    }

    private void insert(String value) {
        edit(c -> c.commitText(value, 1));
    }

    private void cursor(int code) {
        edit(c -> sendKey(c, code));
    }

    private void sendKey(InputConnection c, int code) {
        long now = android.os.SystemClock.uptimeMillis();
        c.sendKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0, 0,
                -1, 0, KeyEvent.FLAG_SOFT_KEYBOARD));
        c.sendKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_UP, code, 0, 0,
                -1, 0, KeyEvent.FLAG_SOFT_KEYBOARD));
    }

    private void finish() {
        if (submit != null) {
            dismiss();
            if (editorActive.getAsBoolean()) submit.run();
        } else if ((info.inputType & InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0) {
            insert("\n");
        } else {
            int action = info.imeOptions & EditorInfo.IME_MASK_ACTION;
            edit(c -> {
                if (action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) {
                    c.performEditorAction(action);
                } else {
                    sendKey(c, KeyEvent.KEYCODE_ENTER);
                }
                editor.post(this::dismiss);
            });
        }
    }

    private void edit(Consumer<InputConnection> action) {
        if (!editorActive.getAsBoolean()) {
            dismiss();
            return;
        }
        // Chromium input connections may require their own handler.
        android.os.Handler handler = connection.getHandler();
        if (handler == null || handler.getLooper().isCurrentThread()) action.accept(connection);
        else handler.post(() -> {
            if (open) action.accept(connection);
        });
    }

    private void render() {
        if (full != null) {
            boolean multiline = submit == null && (info.inputType & InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0;
            full.layoutKeys(language, languages.size() > 1 ? nextLanguage() : null, shifted, symbols,
                    numeric, voice != null, multiline);
            return;
        }
        String[] keys = options();
        title.setText(group < 0 ? "Keyboard" : group == groups().length ? "Editing" : groups()[group].toUpperCase(Locale.ROOT));
        hint.setText("Swipe to move  •  Tap to choose  •  Back to return");
        if (languages.size() > 1 && !numeric) title.append(" · " + language.label);
        row.removeAllViews();
        int visible = keys.length > 7 ? 5 : keys.length;
        // Wrap the multilingual strip so the previous actions (language and Mic)
        // are visible immediately beside the first group.
        int first = group < 0 && languages.size() > 1 && !numeric && visible < keys.length
                ? selection - visible / 2
                : Math.max(0, Math.min(selection - visible / 2, keys.length - visible));
        if (visible < keys.length) title.append("   " + (selection + 1) + " / " + keys.length);
        for (int i = first; i < first + visible; i++) {
            int index = Math.floorMod(i, keys.length);
            TextView key = label(editor.getContext(), keys.length > 7 ? 14 : 16);
            key.setSingleLine();
            key.setAutoSizeTextTypeUniformWithConfiguration(10, 16, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
            String caption = keys[index];
            if ("Language".equals(caption)) caption = "⇄ " + nextLanguage().name();
            if ("123 / ABC".equals(caption)) caption = symbols ? "ABC" : "123";
            if ("Done".equals(caption) && submit != null) caption = "Go";
            else if ("Done".equals(caption) && (info.inputType & InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0) caption = "Enter";
            key.setText("Voice".equals(caption) ? editor.getContext().getString(R.string.rokid_voice_key) : caption);
            key.setTextColor(index == selection ? Color.BLACK : GREEN);
            GradientDrawable border = new GradientDrawable();
            border.setColor(index == selection ? GREEN : Color.BLACK);
            border.setCornerRadius(dp(5));
            border.setStroke(dp(1), GREEN);
            key.setBackground(border);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, -1, 1);
            params.setMargins(dp(2), dp(4), dp(2), dp(4));
            row.addView(key, params);
            key.setOnTouchListener((view, event) -> touch(event, index));
        }
    }

    private TextView label(Context context, int size) {
        TextView view = new TextView(context);
        view.setGravity(Gravity.CENTER);
        view.setTextSize(size);
        view.setTextColor(GREEN);
        view.setDefaultFocusHighlightEnabled(false);
        return view;
    }

    private int dp(int value) {
        return Math.round(editor.getResources().getDisplayMetrics().density * value);
    }
}
