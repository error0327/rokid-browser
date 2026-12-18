package de.baumann.browser.view;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.view.ViewTreeObserver;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import de.baumann.browser.R;

/** The head position is normalized to the key grid. Only the selected key is filled. */
final class FullKeyboardView extends View {
    private static final int GREEN = 0xff70ff8a;
    private static final String DIGITS = "1234567890";
    private static final String[] SYMBOLS = {"!@#$%&*()_", "-+=[]{}<>", "/?:;,'\"~|`"};
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<List<String>> rows = new ArrayList<>();
    private final RectF bounds = new RectF();
    private final View editor;
    private final HeadMotion motion;
    private final Runnable activity;
    private final ViewTreeObserver.OnWindowFocusChangeListener focus = this::track;
    private final float density;
    private float x = .5f, y = .42f;
    private int row, column;
    private boolean tracking, shifted, symbols, multiline;
    private KeyboardLanguage next;

    FullKeyboardView(View editor, Runnable activity) {
        super(editor.getContext());
        this.editor = editor;
        this.activity = activity;
        motion = new HeadMotion(editor, this::move);
        density = getResources().getDisplayMetrics().density;
        setBackgroundColor(Color.BLACK);
        setDefaultFocusHighlightEnabled(false);
        paint.setTextAlign(Paint.Align.CENTER);
    }

    void start() {
        editor.getViewTreeObserver().addOnWindowFocusChangeListener(focus);
        track(editor.hasWindowFocus());
    }

    void stop() {
        editor.getViewTreeObserver().removeOnWindowFocusChangeListener(focus);
        motion.stop();
    }

    private void track(boolean focused) {
        if (!focused) motion.stop();
        else tracking = motion.start();
        invalidate();
    }

    void layoutKeys(KeyboardLanguage language, KeyboardLanguage next, boolean shifted,
                    boolean symbols, boolean numeric, boolean voice, boolean multiline) {
        this.next = next;
        this.shifted = shifted;
        this.symbols = symbols;
        this.multiline = multiline;
        rows.clear();
        if (numeric) {
            for (String digits : new String[]{"123", "456", "789", "-0."}) rows.add(chars(digits));
            rows.add(List.of("+", "#", "*", ",", "Delete", "Done"));
        } else {
            rows.add(chars(DIGITS));
            String[] letters = symbols ? SYMBOLS : language.rows;
            for (String line : letters) rows.add(chars(shifted && !symbols ? line.toUpperCase(Locale.ROOT) : line));
            List<String> bottom = rows.get(3);
            if (language == KeyboardLanguage.EN && !symbols) bottom.add(0, "Shift");
            bottom.add("Delete");
            List<String> tools = new ArrayList<>();
            if (language == KeyboardLanguage.AR && !symbols) tools.addAll(List.of("أ", "إ", "آ", "،", "؟"));
            else if (symbols) tools.addAll(List.of("\\", "^", ","));
            else tools.addAll(List.of("@", "/", ","));
            tools.addAll(List.of("←", "→"));
            if (voice) tools.add("Voice");
            rows.add(tools);
            List<String> actions = new ArrayList<>();
            actions.add("123 / ABC");
            if (next != null) actions.add("Language");
            actions.addAll(List.of(".com", "Space", ".co.", ".", "Done"));
            rows.add(actions);
        }
        locate(false);
        requestLayout();
        invalidate();
    }

    private static List<String> chars(String line) {
        List<String> result = new ArrayList<>();
        for (int i = 0; i < line.length(); i++) result.add(line.substring(i, i + 1));
        return result;
    }

    String selectedKey() { return rows.get(row).get(column); }

    private String caption(String key) {
        return switch (key) {
            case "123 / ABC" -> symbols ? "ABC" : "#+=";
            case "Shift" -> shifted ? "⇧ •" : "⇧";
            case "Voice" -> getResources().getString(R.string.rokid_voice_key);
            case "Language" -> "⇄ " + next.name();
            case "Delete" -> "⌫";
            case "Done" -> multiline ? "Enter" : "Go";
            default -> key.length() == 1 ? key.toUpperCase(Locale.ROOT) : key;
        };
    }

    private float inset(int line) {
        return line == 2 && rows.get(line).size() == 9 ? .05f : 0;
    }

    private static float weight(String key) {
        return switch (key) {
            case "Space" -> 2.2f;
            case "Language", ".com" -> 1.5f;
            case "Delete", "Shift", "Done", ".co.", "123 / ABC" -> 1.25f;
            default -> 1;
        };
    }

    // Use the same weighted key boundaries for drawing, gyro selection and direct taps.
    private void cell(int line, int index) {
        List<String> keys = rows.get(line);
        float total = 0, before = 0;
        for (int i = 0; i < keys.size(); i++) {
            if (i == index) before = total;
            total += weight(keys.get(i));
        }
        float edge = inset(line), unit = (1 - edge * 2) / total;
        bounds.set(edge + before * unit, (float) line / rows.size(),
                edge + (before + weight(keys.get(index))) * unit, (line + 1f) / rows.size());
    }

    private void locate(boolean stabilize) {
        if (stabilize) {
            cell(row, column);
            // A small dead band prevents flicker at the boundary between two keys.
            bounds.inset(-.009f, -.014f);
            if (bounds.contains(x, y)) return;
        }
        row = Math.min(rows.size() - 1, (int) (y * rows.size()));
        column = 0;
        while (column < rows.get(row).size() - 1) {
            cell(row, column);
            if (x < bounds.right) break;
            column++;
        }
        setContentDescription(caption(selectedKey()));
        invalidate();
    }

    private void move(float dx, float dy) {
        int oldRow = row, oldColumn = column;
        x = Math.max(0, Math.min(1, x + dx));
        y = Math.max(0, Math.min(1, y + dy));
        locate(true);
        if (row != oldRow || column != oldColumn) activity.run();
    }

    void step(int direction) {
        column += direction;
        if (column < 0) {
            row = Math.floorMod(row - 1, rows.size());
            column = rows.get(row).size() - 1;
        } else if (column >= rows.get(row).size()) {
            row = (row + 1) % rows.size();
            column = 0;
        }
        cell(row, column);
        x = bounds.centerX();
        y = bounds.centerY();
        locate(false);
    }

    private float gridWidth() { return getWidth() - 12 * density; }
    private float gridHeight() { return getHeight() - 26 * density; }

    void pointAt(float rawX, float rawY) {
        int[] origin = new int[2];
        getLocationOnScreen(origin);
        float u = (rawX - origin[0] - 6 * density) / gridWidth();
        float v = (rawY - origin[1] - 3 * density) / gridHeight();
        if (u < 0 || u > 1 || v < 0 || v > 1) return;
        x = u;
        y = v;
        locate(false);
    }

    int preferredHeight() {
        return Math.round((rows.size() * 34 + 26) * density);
    }

    @Override protected void onMeasure(int width, int height) {
        setMeasuredDimension(MeasureSpec.getSize(width), resolveSize(preferredHeight(), height));
    }

    @Override protected void onDraw(Canvas canvas) {
        for (int r = 0; r < rows.size(); r++) {
            List<String> keys = rows.get(r);
            for (int c = 0; c < keys.size(); c++) {
                cell(r, c);
                bounds.set(6*density + bounds.left * gridWidth(), 3*density + bounds.top * gridHeight(),
                        6*density + bounds.right * gridWidth(), 3*density + bounds.bottom * gridHeight());
                bounds.inset(1.7f * density, 1.8f * density);
                boolean selected = r == row && c == column;
                paint.setStyle(selected ? Paint.Style.FILL : Paint.Style.STROKE);
                paint.setStrokeWidth(1.1f * density);
                paint.setColor(selected ? GREEN : 0xff42b85b);
                canvas.drawRoundRect(bounds, 5*density, 5*density, paint);
                String label = caption(keys.get(c));
                paint.setFakeBoldText(selected);
                paint.setColor(selected ? Color.BLACK : GREEN);
                drawLabel(canvas, label, bounds.centerX(), bounds.centerY(), bounds.width() - 3*density,
                        Math.min(bounds.height() * .68f, (label.length() > 1 ? 14 : selected ? 20 : 17) * density));
            }
        }
        paint.setColor(GREEN);
        paint.setFakeBoldText(false);
        drawLabel(canvas, getResources().getString(tracking ? R.string.rokid_keyboard_hint : R.string.rokid_keyboard_fallback),
                getWidth() / 2f, getHeight() - 12*density, gridWidth(), 12*density);
    }

    private void drawLabel(Canvas canvas, String text, float cx, float cy, float width, float size) {
        paint.setStyle(Paint.Style.FILL);
        paint.setTextSize(size);
        float measured = paint.measureText(text);
        if (measured > width) paint.setTextSize(size * width / measured);
        canvas.drawText(text, cx, cy - (paint.ascent() + paint.descent()) / 2, paint);
    }
}
