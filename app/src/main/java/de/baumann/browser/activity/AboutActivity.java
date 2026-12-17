package de.baumann.browser.activity;

import android.content.ContentValues;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.preference.PreferenceManager;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import de.baumann.browser.R;
import de.baumann.browser.view.GlassesDirectionKeys;
import de.baumann.browser.view.GlassesPointer;

/** Separate screens keep the reading position and menu selection on Back. */
public final class AboutActivity extends ComponentActivity {
    private final GlassesDirectionKeys keys = new GlassesDirectionKeys();
    private final List<TextView> actions = new ArrayList<>();
    private ScrollView scroll;
    private LinearLayout content;
    private int selected;
    private boolean saving;
    private final String hardware = (Build.MANUFACTURER + " " + Build.MODEL + " " + Build.PRODUCT)
            .toLowerCase(java.util.Locale.ROOT);
    private boolean swiping;
    private float startX, startY;
    private long lastTouch = -100;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.BLACK);
        scroll.setDefaultFocusHighlightEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), 0, dp(16), dp(8));
        scroll.addView(content);
        int offset = PreferenceManager.getDefaultSharedPreferences(this).getInt("glasses_display_offset", 0);
        int shift = Math.max(-32, Math.min(32, offset));
        ViewCompat.setOnApplyWindowInsetsListener(scroll, (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(bars.left, bars.top + dp(32 + shift), bars.right, bars.bottom + dp(32 - shift));
            return insets;
        });
        setContentView(scroll);
        int page = getIntent().getIntExtra("page", R.string.rokid_about);
        text(getString(page), 22).setTypeface(Typeface.DEFAULT_BOLD);
        if (page == R.string.rokid_about) {
            text(getString(R.string.rokid_about_version, getString(R.string.app_name), version()), 19);
            text(getString(R.string.rokid_about_description), 17);
            text(getString(R.string.rokid_license_summary), 17);
            link(R.string.rokid_licenses);
        } else if (page == R.string.rokid_licenses) {
            text(getString(R.string.rokid_copyright), 16);
            text(getString(R.string.rokid_source_summary), 16);
            link(R.string.rokid_agpl);
            action(R.string.rokid_source_save, this::saveSource);
            link(R.string.rokid_third_party);
            link(R.string.rokid_apache);
            link(R.string.rokid_llvm);
        } else {
            text(getString(R.string.rokid_read_hint), 15);
            try {
                String document;
                if (page == R.string.rokid_agpl) {
                    document = read("LICENSE.md") + read("licenses/AGPL-3.0.txt");
                } else if (page == R.string.rokid_third_party) {
                    document = read("THIRD_PARTY_NOTICES.md") + "whisper.cpp\n" +
                            read("voice/whisper-cpp-LICENSE.txt") + "OpenAI Whisper\n" +
                            read("voice/openai-whisper-LICENSE.txt");
                } else {
                    document = read(page == R.string.rokid_apache ? "licenses/Apache-2.0.txt" : "licenses/LLVM.txt");
                }
                text(document, 16);
            } catch (IOException e) {
                text(getString(R.string.rokid_license_error), 17);
            }
        }
    }

    private String version() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    private String read(String path) throws IOException {
        try (BufferedReader input = new BufferedReader(new InputStreamReader(
                getAssets().open(path), StandardCharsets.UTF_8))) {
            StringBuilder result = new StringBuilder();
            String line;
            while ((line = input.readLine()) != null) result.append(line.trim()).append('\n');
            return result.append('\n').toString();
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private TextView text(String value, int size) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextColor(getColor(R.color.lens_green));
        view.setTextSize(size);
        view.setPadding(0, 0, 0, dp(10));
        content.addView(view);
        return view;
    }

    private void link(int title) {
        action(title, () -> startActivity(new Intent(this, AboutActivity.class).putExtra("page", title)));
    }

    private void action(int title, Runnable run) {
        TextView button = text(getString(title), 17);
        button.setBackgroundResource(R.drawable.rokid_toolbar_selection);
        button.setPadding(dp(12), dp(10), dp(12), dp(10));
        ((LinearLayout.LayoutParams) button.getLayoutParams()).bottomMargin = dp(8);
        button.setFocusable(true);
        button.setOnFocusChangeListener((view, focused) -> {
            if (focused) select(actions.indexOf(view));
        });
        button.setOnClickListener(view -> {
            select(actions.indexOf(view));
            run.run();
        });
        actions.add(button);
        button.setSelected(actions.size() == 1);
    }

    private void select(int index) {
        actions.get(selected).setSelected(false);
        selected = index;
        actions.get(selected).setSelected(true);
    }

    private void move(int step) {
        if (actions.isEmpty()) {
            int height = scroll.getHeight() - scroll.getPaddingTop() - scroll.getPaddingBottom();
            scroll.scrollBy(0, step * height * 3 / 4);
        } else if (selected + step >= 0 && selected + step < actions.size()) {
            select(selected + step);
            TextView target = actions.get(selected);
            target.requestFocus();
            target.requestRectangleOnScreen(new android.graphics.Rect(0, 0, target.getWidth(), target.getHeight()));
        } else if (step < 0) {
            scroll.scrollTo(0, 0);
        }
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        if (GlassesPointer.isDirectPointer(event) || (!event.isFromSource(InputDevice.SOURCE_TOUCHPAD)
                && !hardware.contains("rokid") && !hardware.contains("rv101"))) return super.dispatchTouchEvent(event);
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN -> {
                swiping = true;
                startX = event.getX();
                startY = event.getY();
            }
            case MotionEvent.ACTION_UP -> {
                swiping = false;
                lastTouch = event.getEventTime();
                float x = event.getX() - startX, y = event.getY() - startY;
                float delta = Math.abs(x) > Math.abs(y) ? x : y;
                if (Math.abs(delta) < dp(24)) {
                    if (!actions.isEmpty()) actions.get(selected).performClick();
                } else {
                    int step = delta < 0 ? -1 : 1;
                    if (keys.takeTouch(step, event.getDownTime(), lastTouch)) move(step);
                }
            }
            case MotionEvent.ACTION_CANCEL -> swiping = false;
        }
        return true;
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        int step = GlassesDirectionKeys.direction(event);
        if (step != 0) {
            if (!swiping && keys.take(event)) move(step);
            return true;
        }
        int key = event.getKeyCode();
        if (!actions.isEmpty() && (key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER
                || key == KeyEvent.KEYCODE_BUTTON_A || key == KeyEvent.KEYCODE_SPACE)) {
            if (!swiping && event.getEventTime() - lastTouch > 65
                    && event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) actions.get(selected).performClick();
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    private void saveSource() {
        if (saving) return;
        saving = true;
        new Thread(() -> {
            int result;
            try {
                writeSource();
                result = R.string.rokid_source_saved;
            } catch (IOException | RuntimeException e) {
                result = R.string.rokid_source_error;
            }
            int message = result;
            runOnUiThread(() -> {
                saving = false;
                Toast.makeText(getApplicationContext(), message, Toast.LENGTH_LONG).show();
            });
        }, "source-export").start();
    }

    private void writeSource() throws IOException {
        ContentValues values = new ContentValues();
        values.put(MediaStore.Downloads.DISPLAY_NAME, "Lens Navigator-" + version() + "-source.zip");
        values.put(MediaStore.Downloads.MIME_TYPE, "application/zip");
        values.put(MediaStore.Downloads.IS_PENDING, 1);
        Uri file = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
        if (file == null) throw new IOException("Downloads unavailable");
        try {
            try (InputStream input = getAssets().open("source.zip");
                 OutputStream output = getContentResolver().openOutputStream(file)) {
                if (output == null) throw new IOException("Cannot write source ZIP");
                byte[] buffer = new byte[32768];
                int length;
                while ((length = input.read(buffer)) != -1) output.write(buffer, 0, length);
            }
            values.clear();
            values.put(MediaStore.Downloads.IS_PENDING, 0);
            if (getContentResolver().update(file, values, null, null) != 1) throw new IOException("Cannot publish ZIP");
        } catch (IOException | RuntimeException e) {
            getContentResolver().delete(file, null, null);
            throw e;
        }
    }
}
