package de.baumann.browser;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;

import de.baumann.browser.activity.BrowserActivity;
import de.baumann.browser.view.GlassesDirectionKeys;
import de.baumann.browser.view.NinjaWebView;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

public final class BrowserSmokeTest extends Instrumentation {
    @Override
    public void onCreate(Bundle arguments) {
        super.onCreate(arguments);
        start();
    }

    @Override
    public void onStart() {
        Bundle result = new Bundle();
        Activity browser = null;
        try {
            verifySwipeReports();
            assertEquals("launcher label", "Lens Navigator", getTargetContext().getApplicationInfo()
                    .loadLabel(getTargetContext().getPackageManager()).toString());
            Intent launch = new Intent(Intent.ACTION_MAIN)
                    .setClass(getTargetContext(), BrowserActivity.class)
                    .addCategory(Intent.CATEGORY_LAUNCHER)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            browser = startActivitySync(launch);
            Activity activity = browser;
            SystemClock.sleep(1000);

            if (activity.hasWindowFocus()) press(KeyEvent.KEYCODE_MENU);
            press(KeyEvent.KEYCODE_DPAD_CENTER);
            SystemClock.sleep(1000);
            assertKeyboard(activity);
            typeA();
            assertEquals("address edit", "a", addressText(activity));
            sendKeyDownUpSync(KeyEvent.KEYCODE_DEL);
            sendStringSync("example.com");
            assertEquals("address before Go", "example.com", addressText(activity));
            press(KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_CENTER,
                    KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_CENTER);

            AtomicReference<NinjaWebView> webRef = new AtomicReference<>();
            runOnMainSync(() -> {
                NinjaWebView web = findWeb(activity.findViewById(R.id.main_content));
                webRef.set(web);
            });
            NinjaWebView web = webRef.get();
            if (web == null) throw new AssertionError("No WebView on launch");
            SystemClock.sleep(1000);
            AtomicReference<String> url = new AtomicReference<>();
            runOnMainSync(() -> url.set(web.getUrl()));
            assertEquals("address loaded on Go", "https://example.com/", url.get());
            String liveTitle = evaluate(web, "document.title");
            runOnMainSync(() -> {
                web.getSettings().setJavaScriptEnabled(true);
                web.loadDataWithBaseURL(null, """
                        <!doctype html><meta name=viewport content="width=device-width, initial-scale=1">
                        <body style="margin:0;background:black;color:white">
                        <label for=name>Example form</label>
                        <input id=name style="display:block;width:300px;height:48px" autocomplete=off>
                        <input id=secret type=password style="display:block;width:300px;height:48px"
                          autocomplete=off>
                        """, "text/html", "UTF-8", null);
            });
            SystemClock.sleep(800);
            tapWebField(web, "name");
            assertKeyboard(activity);
            assertImeHidden(web);
            typeA();
            assertEquals("web form edit", "\"a\"", evaluate(web, "document.getElementById('name').value"));
            sendKeyDownUpSync(KeyEvent.KEYCODE_BACK);
            waitForIdleSync();
            tapWebField(web, "secret");
            assertKeyboard(activity);
            assertEquals("masked field focus", "\"secret\"", evaluate(web, "document.activeElement.id"));
            typeA();
            assertEquals("first field remains unchanged", "\"a\"", evaluate(web, "document.getElementById('name').value"));
            assertEquals("masked field edit", "\"a\"", evaluate(web, "document.getElementById('secret').value"));
            evaluate(web, "document.activeElement.blur()");
            typeA();
            assertEquals("masked field remains unchanged after blur", "\"a\"",
                    evaluate(web, "document.getElementById('secret').value"));
            result.putString("stream", "\nPASS: swipe reports, address and Go, web text and masked field input, system IME hidden\n"
                    + "HTTPS page title: " + liveTitle + "\n");
            finish(Activity.RESULT_OK, result);
        } catch (Throwable failure) {
            result.putString("stream", "\nFAIL: " + failure + "\n");
            finish(Activity.RESULT_CANCELED, result);
        }
    }

    private void typeA() {
        press(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_DPAD_CENTER);
        SystemClock.sleep(400);
    }

    private void press(int... keys) {
        for (int key : keys) {
            sendKeyDownUpSync(key);
            SystemClock.sleep(180);
        }
    }

    private String addressText(Activity browser) throws ReflectiveOperationException {
        java.lang.reflect.Field search = BrowserActivity.class.getDeclaredField("search_input");
        search.setAccessible(true);
        android.widget.EditText input = (android.widget.EditText) search.get(browser);
        AtomicReference<String> value = new AtomicReference<>();
        runOnMainSync(() -> value.set(input.getText().toString()));
        return value.get();
    }

    private void assertKeyboard(Activity browser) throws ReflectiveOperationException {
        java.lang.reflect.Field keyboard = BrowserActivity.class.getDeclaredField("glassesKeyboard");
        keyboard.setAccessible(true);
        if (keyboard.get(browser) == null) throw new AssertionError("Keyboard did not appear");
    }

    private void assertImeHidden(View view) {
        java.util.concurrent.atomic.AtomicBoolean visible = new java.util.concurrent.atomic.AtomicBoolean();
        runOnMainSync(() -> visible.set(view.getRootWindowInsets().isVisible(WindowInsets.Type.ime())));
        if (visible.get()) throw new AssertionError("The system keyboard was visible");
    }

    private void verifySwipeReports() {
        GlassesDirectionKeys keys = new GlassesDirectionKeys();
        if (!keys.take(direction(KeyEvent.KEYCODE_DPAD_RIGHT, 100, 0))
                || keys.take(direction(KeyEvent.KEYCODE_DPAD_DOWN, 120, 0))
                || keys.take(direction(KeyEvent.KEYCODE_DPAD_RIGHT, 150, 1))
                || !keys.take(direction(KeyEvent.KEYCODE_DPAD_RIGHT, 180, 0))
                || !keys.take(direction(KeyEvent.KEYCODE_DPAD_LEFT, 200, 0))) {
            throw new AssertionError("Swipe reports did not produce one adjacent move per gesture");
        }
    }

    private KeyEvent direction(int code, long time, int repeat) {
        return new KeyEvent(time, time, KeyEvent.ACTION_DOWN, code, repeat);
    }

    private void tapWebField(NinjaWebView web, String id) throws Exception {
        String point = evaluate(web, """
                (() => {
                  const rect = document.getElementById('%s').getBoundingClientRect();
                  const viewport = window.visualViewport;
                  const scale = viewport.scale * devicePixelRatio;
                  return [
                    Math.round((rect.x + rect.width / 2 - viewport.offsetLeft) * scale),
                    Math.round((rect.y + rect.height / 2 - viewport.offsetTop) * scale)
                  ];
                })()
                """.formatted(id));
        org.json.JSONArray coords = new org.json.JSONArray(point);
        int[] location = new int[2];
        runOnMainSync(() -> web.getLocationOnScreen(location));
        int x = location[0] + coords.getInt(0);
        int y = location[1] + coords.getInt(1);
        long now = SystemClock.uptimeMillis();
        MotionEvent down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x, y, 0);
        MotionEvent up = MotionEvent.obtain(now, now + 20, MotionEvent.ACTION_UP, x, y, 0);
        try {
            sendPointerSync(down);
            sendPointerSync(up);
        } finally {
            down.recycle();
            up.recycle();
        }
        SystemClock.sleep(400);
    }

    private String evaluate(NinjaWebView web, String expression) throws InterruptedException {
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<String> value = new AtomicReference<>();
        runOnMainSync(() -> web.evaluateJavascript(expression, output -> {
            value.set(output);
            done.countDown();
        }));
        if (!done.await(5, TimeUnit.SECONDS)) throw new AssertionError("Web form timed out");
        return value.get();
    }

    private NinjaWebView findWeb(View view) {
        if (view instanceof NinjaWebView web) return web;
        if (view instanceof android.view.ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) {
                NinjaWebView web = findWeb(group.getChildAt(i));
                if (web != null) return web;
            }
        }
        return null;
    }

    private void assertEquals(String label, String expected, String actual) {
        if (!expected.equals(actual)) throw new AssertionError(label + " did not match expected value");
    }
}
