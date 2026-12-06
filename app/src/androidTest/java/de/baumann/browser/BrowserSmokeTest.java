package de.baumann.browser;

import android.Manifest;
import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;

import de.baumann.browser.activity.BrowserActivity;
import de.baumann.browser.unit.BrowserUnit;
import de.baumann.browser.unit.OfflineVoiceSearch;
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
            verifyGoogleSearch();
            String transcript = transcribeSample();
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
                web.loadDataWithBaseURL("https://navigation.test/", """
                        <!doctype html><meta name=viewport content="width=device-width, initial-scale=1">
                        <body style="margin:0;background:black;color:white">
                        <a id=link href="#destination">Open sample link</a>
                        <button disabled>Unavailable</button>
                        <button id=button onclick="document.body.dataset.clicked='yes'">Press button</button>
                        <span id=mouse onclick="document.body.dataset.clicked='mouse'">Pointer target</span>
                        <label for=name>Example form</label>
                        <input id=name style="display:block;width:300px;height:48px" autocomplete=off>
                        <input id=secret type=password style="display:block;width:300px;height:48px"
                          autocomplete=off>
                        <div style="height:900px"></div><p id=destination>Destination</p>
                        """, "text/html", "UTF-8", null);
            });
            SystemClock.sleep(800);
            touchpadGesture(activity, 120, 370);
            SystemClock.sleep(200);
            assertEquals("first swipe highlights link", "\"link\"", evaluate(web, "document.activeElement.id"));
            assertEquals("selected link has a bright focus ring", "\"rgb(112, 255, 138)\"",
                    evaluate(web, "getComputedStyle(document.activeElement).outlineColor"));
            press(KeyEvent.KEYCODE_DPAD_CENTER);
            assertEquals("tap opens highlighted link", "\"#destination\"", evaluate(web, "location.hash"));
            evaluate(web, "history.back()");
            SystemClock.sleep(400);
            evaluate(web, "document.getElementById('link').focus()");
            press(KeyEvent.KEYCODE_DPAD_RIGHT);
            assertEquals("forward swipe highlights next button", "\"button\"", evaluate(web, "document.activeElement.id"));
            press(KeyEvent.KEYCODE_DPAD_LEFT);
            assertEquals("reverse swipe highlights previous link", "\"link\"", evaluate(web, "document.activeElement.id"));
            press(KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_CENTER);
            assertEquals("tap activates highlighted button", "\"yes\"", evaluate(web, "document.body.dataset.clicked"));
            verifyMouseClick(activity, web);
            press(KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_CENTER);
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
            runOnMainSync(() -> ((BrowserActivity) activity).closeGlassesKeyboard());
            verifyScrollMode(activity, web);
            verifyVoiceSearch(activity, web, transcript);
            assertExitedAfterBack(activity);
            waitForIdleSync();
            assertExitedAfterDoubleTap(launch);
            result.putString("stream", "\nPASS: Google, offline speech, microphone controls, mouse click, touchpad, direct exit\n"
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

    private void assertExitedAfterBack(Activity activity) {
        sendKeyDownUpSync(KeyEvent.KEYCODE_BACK);
        assertExiting(activity, "Back");
    }

    private void assertExitedAfterDoubleTap(Intent launch) {
        Activity reopened = startActivitySync(new Intent(launch));
        SystemClock.sleep(700);
        // A blank launch opens the browser controls. Dismiss that panel to reach the page.
        if (!reopened.hasWindowFocus()) press(KeyEvent.KEYCODE_BACK);
        touchpadGesture(reopened, 240, 240);
        SystemClock.sleep(90);
        touchpadGesture(reopened, 240, 240);
        assertExiting(reopened, "Touchpad double-tap");
    }

    private void assertExiting(Activity activity, String action) {
        waitForIdleSync();
        java.util.concurrent.atomic.AtomicBoolean exited = new java.util.concurrent.atomic.AtomicBoolean();
        runOnMainSync(() -> exited.set(activity.isFinishing()));
        if (!exited.get()) throw new AssertionError(action + " did not exit the browser immediately");
    }

    private void verifyScrollMode(Activity activity, NinjaWebView web) throws Exception {
        long down = SystemClock.uptimeMillis();
        sendKeySync(new KeyEvent(down, down, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER, 0));
        SystemClock.sleep(android.view.ViewConfiguration.getLongPressTimeout() + 80);
        sendKeySync(new KeyEvent(down, SystemClock.uptimeMillis(), KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_CENTER, 0));
        SystemClock.sleep(300);
        if (activity.hasWindowFocus()) throw new AssertionError("Hold did not open browser controls");
        for (int i = 0; i < 7; i++) press(KeyEvent.KEYCODE_DPAD_RIGHT);
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        evaluate(web, "window.scrollTo(0, 0)");
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        if (Integer.parseInt(evaluate(web, "Math.round(window.scrollY)")) <= 0) {
            throw new AssertionError("A swipe did not scroll the page in reading mode");
        }
    }

    private void verifyGoogleSearch() {
        String text = "tea & #نعناع";
        Uri target = Uri.parse(BrowserUnit.queryWrapper(getTargetContext(), text));
        assertEquals("default search host", "www.google.com", target.getHost());
        assertEquals("search path", "/search", target.getPath());
        assertEquals("search terms retain punctuation and Unicode", text, target.getQueryParameter("q"));
        assertEquals("typed web address still opens directly", "https://example.com",
                BrowserUnit.queryWrapper(getTargetContext(), "example.com"));
    }

    private String transcribeSample() throws Exception {
        final short[] samples;
        try (java.io.InputStream wav = getContext().getAssets().open("jfk.wav")) {
            java.nio.ByteBuffer bytes = java.nio.ByteBuffer.wrap(wav.readAllBytes())
                    .order(java.nio.ByteOrder.LITTLE_ENDIAN);
            bytes.position(12);
            short[] pcm = null;
            while (bytes.remaining() >= 8) {
                int chunk = bytes.getInt();
                int size = bytes.getInt();
                if (size < 0 || size > bytes.remaining()) break;
                if (chunk == 0x61746164) { // "data"
                    pcm = new short[Math.min(size / 2, 160_000)];
                    bytes.asShortBuffer().get(pcm);
                    break;
                }
                bytes.position(bytes.position() + size + (size & 1));
            }
            if (pcm == null) throw new AssertionError("Missing speech fixture samples");
            samples = pcm;
        }
        String output = OfflineVoiceSearch.transcribe(getTargetContext().getAssets(), samples);
        String normalized = output.toLowerCase(java.util.Locale.ROOT);
        if (!normalized.contains("fellow americans") || !normalized.contains("country")) {
            throw new AssertionError("Offline speech did not recognize the fixture: " + output);
        }
        return output;
    }

    private void verifyVoiceSearch(Activity activity, NinjaWebView web, String transcript) throws Exception {
        String beforeRecording = currentUrl(web);
        getUiAutomation().grantRuntimePermission(getTargetContext().getPackageName(), Manifest.permission.RECORD_AUDIO);
        press(KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_DPAD_CENTER);
        SystemClock.sleep(350);
        java.lang.reflect.Field addressDialogView = BrowserActivity.class.getDeclaredField("dialogViewSearch");
        addressDialogView.setAccessible(true);
        View microphone = ((View) addressDialogView.get(activity)).findViewById(R.id.search_voice_button);
        int[] position = new int[2];
        runOnMainSync(() -> {
            microphone.getLocationOnScreen(position);
            position[0] += microphone.getWidth() / 2;
            position[1] += microphone.getHeight() / 2;
        });
        clickPointer(null, position[0], position[1], false);
        java.lang.reflect.Field voiceDialog = BrowserActivity.class.getDeclaredField("voiceSearchDialog");
        voiceDialog.setAccessible(true);
        if (voiceDialog.get(activity) == null) throw new AssertionError("Voice search dialog did not open");
        press(KeyEvent.KEYCODE_BACK);
        if (voiceDialog.get(activity) != null) throw new AssertionError("Voice search did not cancel");
        assertEquals("canceled microphone did not navigate", beforeRecording, currentUrl(web));
        runOnMainSync(() -> ((BrowserActivity) activity).hideSearch());
        waitForIdleSync();

        // Feed the independently verified offline result into the same completion action as the mic.
        java.lang.reflect.Method submit = BrowserActivity.class.getDeclaredMethod("submitVoiceSearch", String.class);
        submit.setAccessible(true);
        AtomicReference<ReflectiveOperationException> error = new AtomicReference<>();
        runOnMainSync(() -> {
            try {
                submit.invoke(activity, transcript);
            } catch (ReflectiveOperationException failure) {
                error.set(failure);
            }
        });
        if (error.get() != null) throw error.get();
        Uri target = Uri.EMPTY;
        for (int i = 0; i < 20; i++) {
            if ("www.google.com".equals(target.getHost())) break;
            SystemClock.sleep(250);
            target = Uri.parse(currentUrl(web));
        }
        assertEquals("voice result opens Google", "www.google.com", target.getHost());
        assertEquals("voice result reaches Google unchanged", transcript, target.getQueryParameter("q"));
    }

    private String currentUrl(NinjaWebView web) {
        AtomicReference<String> value = new AtomicReference<>("");
        runOnMainSync(() -> value.set(web.getUrl() == null ? "" : web.getUrl()));
        return value.get();
    }

    private void verifyMouseClick(Activity activity, NinjaWebView web) throws Exception {
        evaluate(web, """
                delete document.body.dataset.clicked;
                window.pointerTest = [];
                for (const type of ['pointerdown', 'pointerup', 'click']) {
                  document.addEventListener(type, event =>
                    window.pointerTest.push([type, event.target.id, event.pointerType, event.button]), true);
                }
                """);
        java.lang.reflect.Field rokid = BrowserActivity.class.getDeclaredField("rokidTouchpad");
        rokid.setAccessible(true);
        setGlassesInput(activity, rokid, true);
        try {
            pointAtWebElement(activity, web, "mouse", true);
            if (!"\"mouse\"".equals(evaluate(web, "document.body.dataset.clicked"))) {
                throw new AssertionError("Mouse did not activate the pointed target: " + evaluate(web, "window.pointerTest"));
            }
            evaluate(web, "delete document.body.dataset.clicked");
            pointAtWebElement(activity, web, "mouse", false);
            assertEquals("mirrored click reaches the same target", "\"mouse\"",
                    evaluate(web, "document.body.dataset.clicked"));
        } finally {
            setGlassesInput(activity, rokid, false);
        }
    }

    private void setGlassesInput(Activity activity, java.lang.reflect.Field field, boolean enabled) {
        runOnMainSync(() -> {
            try {
                field.setBoolean(activity, enabled);
            } catch (IllegalAccessException failure) {
                throw new IllegalStateException(failure);
            }
        });
    }

    private void touchpadGesture(Activity activity, int fromX, int toX) {
        long down = SystemClock.uptimeMillis();
        runOnMainSync(() -> dispatchTouchpad(activity, down, down, MotionEvent.ACTION_DOWN, fromX));
        if (fromX != toX) {
            SystemClock.sleep(35);
            runOnMainSync(() -> dispatchTouchpad(activity, down, SystemClock.uptimeMillis(),
                    MotionEvent.ACTION_MOVE, (fromX + toX) / 2f));
        }
        SystemClock.sleep(25);
        runOnMainSync(() -> dispatchTouchpad(activity, down, SystemClock.uptimeMillis(), MotionEvent.ACTION_UP, toX));
    }

    private void dispatchTouchpad(Activity activity, long down, long time, int action, float x) {
        MotionEvent motion = MotionEvent.obtain(down, time, action, x, 280, 0);
        motion.setSource(InputDevice.SOURCE_TOUCHPAD);
        try {
            activity.dispatchTouchEvent(motion);
        } finally {
            motion.recycle();
        }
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
        pointAtWebElement(null, web, id, false);
    }

    private void pointAtWebElement(Activity target, NinjaWebView web, String id, boolean mouse) throws Exception {
        String point = evaluate(web, """
                (() => {
                  const element = document.getElementById('%s');
                  element.scrollIntoView({block: 'center', inline: 'nearest'});
                  const rect = element.getBoundingClientRect();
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
        runOnMainSync(() -> {
            if (target == null) web.getLocationOnScreen(location);
            else web.getLocationInWindow(location);
        });
        int x = location[0] + coords.getInt(0);
        int y = location[1] + coords.getInt(1);
        clickPointer(target, x, y, mouse);
    }

    private void clickPointer(Activity target, int x, int y, boolean mouse) {
        long now = SystemClock.uptimeMillis();
        MotionEvent down = pointEvent(now, now, MotionEvent.ACTION_DOWN, x, y, mouse);
        MotionEvent up = pointEvent(now, now + 20, MotionEvent.ACTION_UP, x, y, mouse);
        try {
            if (target == null) {
                sendPointerSync(down);
                sendPointerSync(up);
            } else {
                runOnMainSync(() -> {
                    target.dispatchTouchEvent(down);
                    target.dispatchTouchEvent(up);
                });
            }
        } finally {
            down.recycle();
            up.recycle();
        }
        SystemClock.sleep(400);
    }

    private MotionEvent pointEvent(long down, long time, int action, int x, int y, boolean mouse) {
        if (!mouse) {
            MotionEvent touch = MotionEvent.obtain(down, time, action, x, y, 0);
            touch.setSource(InputDevice.SOURCE_TOUCHSCREEN);
            return touch;
        }
        MotionEvent.PointerProperties pointer = new MotionEvent.PointerProperties();
        pointer.id = 0;
        pointer.toolType = MotionEvent.TOOL_TYPE_MOUSE;
        MotionEvent.PointerCoords coordinates = new MotionEvent.PointerCoords();
        coordinates.x = x;
        coordinates.y = y;
        coordinates.pressure = action == MotionEvent.ACTION_DOWN ? 1 : 0;
        return MotionEvent.obtain(down, time, action, 1, new MotionEvent.PointerProperties[]{pointer},
                new MotionEvent.PointerCoords[]{coordinates}, 0,
                action == MotionEvent.ACTION_DOWN ? MotionEvent.BUTTON_PRIMARY : 0,
                1, 1, 0, 0, InputDevice.SOURCE_MOUSE, 0);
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
