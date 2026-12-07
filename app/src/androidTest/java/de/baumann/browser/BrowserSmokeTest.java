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
import de.baumann.browser.unit.SpeechFixture;
import de.baumann.browser.view.GlassesDirectionKeys;
import de.baumann.browser.view.NinjaWebView;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

public final class BrowserSmokeTest extends Instrumentation {
    private Integer initialDisplayOffset;
    private String browserSize;

    @Override
    public void onCreate(Bundle arguments) {
        super.onCreate(arguments);
        start();
    }

    @Override
    public void onStart() {
        Bundle result = new Bundle();
        Activity browser = null;
        int resultCode = Activity.RESULT_CANCELED;
        try {
            verifySwipeReports();
            verifyGoogleSearch();
            assertEquals("launcher label", "Lens Navigator", getTargetContext().getApplicationInfo()
                    .loadLabel(getTargetContext().getPackageManager()).toString());
            Intent launch = new Intent(Intent.ACTION_MAIN)
                    .setClass(getTargetContext(), BrowserActivity.class)
                    .addCategory(Intent.CATEGORY_LAUNCHER)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            browser = startActivitySync(launch);
            Activity activity = browser;
            SystemClock.sleep(1000);

            NinjaWebView initialWeb = launchWebView(activity);
            verifyGoogleHomeToolbar(activity, initialWeb);
            int savedDisplayOffset = verifyDisplayAdjustment(activity);
            press(KeyEvent.KEYCODE_DPAD_CENTER);
            SystemClock.sleep(1000);
            assertKeyboard(activity);
            assertEquals("the Google query starts empty", "", addressText(activity));
            typeA();
            assertEquals("address edit", "a", addressText(activity));
            sendKeyDownUpSync(KeyEvent.KEYCODE_DEL);
            sendStringSync("example website");
            assertEquals("address before Go", "example website", addressText(activity));
            pressAddressGo();

            assertGoogleResults(initialWeb, "example website");
            assertEquals("the search term shown in the address bar", "example website", toolbarText(activity));
            verifyDirectAddress(activity, initialWeb);
            press(KeyEvent.KEYCODE_MENU);
            getTargetContext().startActivity(new Intent(launch));
            SystemClock.sleep(900);
            NinjaWebView web = launchWebView(activity);
            assertGoogleHome(activity, web);
            verifyWidePageFit(web);

            runOnMainSync(() -> {
                web.getSettings().setJavaScriptEnabled(true);
                web.loadDataWithBaseURL("https://navigation.test/", """
                        <!doctype html><meta name=viewport content="width=device-width, initial-scale=1, maximum-scale=1">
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
            verifyMobileViewport(web);
            verifyAddressScroll(activity, web);
            touchpadGesture(activity, 120, 370);
            SystemClock.sleep(200);
            assertToolbarSelection(activity, R.id.rokid_omnibox_mic);
            touchpadGesture(activity, 120, 370);
            SystemClock.sleep(200);
            assertToolbarSelection(activity, R.id.rokid_omnibox_menu);
            touchpadGesture(activity, 120, 120);
            SystemClock.sleep(90);
            touchpadGesture(activity, 120, 370);
            SystemClock.sleep(200);
            assertToolbarSelection(activity, R.id.rokid_omnibox_back);
            press(KeyEvent.KEYCODE_DPAD_LEFT);
            assertToolbarSelection(activity, R.id.rokid_omnibox_menu);
            selectPageItems();
            assertEquals("first swipe highlights link", "\"link\"", evaluate(web, "document.activeElement.id"));
            assertEquals("selected link has a bright focus ring", "\"rgb(112, 255, 138)\"",
                    evaluate(web, "getComputedStyle(document.activeElement).outlineColor"));
            press(KeyEvent.KEYCODE_DPAD_LEFT);
            assertToolbarSelection(activity, R.id.rokid_omnibox_refresh);
            press(KeyEvent.KEYCODE_DPAD_RIGHT);
            assertToolbarSelection(activity, R.id.rokid_omnibox_refresh);
            press(KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_LEFT);
            selectPageItems();
            assertEquals("page selection returns to the first page item", "\"link\"",
                    evaluate(web, "document.activeElement.id"));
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
            verifyVoiceSearch(activity, web);
            assertExitedAfterBack(activity);
            waitForIdleSync();
            assertExitedAfterDoubleTap(launch, savedDisplayOffset);
            result.putString("stream", "\nPASS: full-width browser " + browserSize + ", zoomed-out mobile pages and wide page fit, "
                    + "toolbar Back and Refresh, "
                    + "scrolling from the address bar, browser menu, Settings and display position, "
                    + "top-level Go, quiet speech to Google, page navigation, mouse click, "
                    + "one step per swipe, direct exit\n");
            resultCode = Activity.RESULT_OK;
        } catch (Throwable failure) {
            result.putString("stream", "\nFAIL: " + android.util.Log.getStackTraceString(failure) + "\n");
        } finally {
            if (initialDisplayOffset != null) {
                androidx.preference.PreferenceManager.getDefaultSharedPreferences(getTargetContext())
                        .edit().putInt("glasses_display_offset", initialDisplayOffset).commit();
            }
        }
        finish(resultCode, result);
    }

    private NinjaWebView launchWebView(Activity activity) {
        AtomicReference<NinjaWebView> web = new AtomicReference<>();
        runOnMainSync(() -> web.set(findWeb(activity.findViewById(R.id.main_content))));
        if (web.get() == null) throw new AssertionError("No WebView on launch");
        return web.get();
    }

    private void verifyGoogleHomeToolbar(Activity activity, NinjaWebView web) throws Exception {
        assertGoogleHome(activity, web);
        getUiAutomation().grantRuntimePermission(getTargetContext().getPackageName(), Manifest.permission.RECORD_AUDIO);
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        assertToolbarSelection(activity, R.id.rokid_omnibox_mic);
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        if (voiceDialog(activity) == null) throw new AssertionError("The toolbar microphone did not open");
        press(KeyEvent.KEYCODE_BACK);
        if (voiceDialog(activity) != null) throw new AssertionError("The toolbar microphone did not cancel");
        press(KeyEvent.KEYCODE_DPAD_LEFT);
        assertToolbarSelection(activity, R.id.appBar);
    }

    private void assertGoogleHome(Activity activity, NinjaWebView web) {
        for (int i = 0; i < 20 && !activity.hasWindowFocus(); i++) SystemClock.sleep(250);
        if (!activity.hasWindowFocus()) throw new AssertionError("A dialog covered Google on launch");
        Uri home = Uri.EMPTY;
        for (int i = 0; i < 20; i++) {
            home = Uri.parse(currentUrl(web));
            if ("www.google.com".equals(home.getHost()) || "google.com".equals(home.getHost())) break;
            SystemClock.sleep(250);
        }
        if (!"www.google.com".equals(home.getHost()) && !"google.com".equals(home.getHost())) {
            throw new AssertionError("The launch page was not Google");
        }
        assertEquals("Google homepage path", "/", home.getPath());
        assertToolbarSelection(activity, R.id.appBar);
        assertEquals("startup address label", "google.com", toolbarText(activity));
    }

    private String toolbarText(Activity activity) {
        AtomicReference<String> value = new AtomicReference<>();
        runOnMainSync(() -> value.set(((android.widget.TextView) activity.findViewById(R.id.appbar_URL)).getText().toString()));
        return value.get();
    }

    private void assertToolbarSelection(Activity activity, int selected) {
        AtomicReference<String> failure = new AtomicReference<>();
        runOnMainSync(() -> {
            int[] controls = {R.id.appBar, R.id.rokid_omnibox_mic, R.id.rokid_omnibox_menu,
                    R.id.rokid_omnibox_back, R.id.rokid_omnibox_refresh};
            android.graphics.Rect bounds = new android.graphics.Rect();
            int previousRight = 0;
            for (int id : controls) {
                View control = activity.findViewById(id);
                if (activity.isFinishing() || !control.getGlobalVisibleRect(bounds)
                        || bounds.left < previousRight || control.isSelected() != (id == selected)) {
                    failure.set(activity.getResources().getResourceEntryName(id));
                    return;
                }
                previousRight = bounds.right;
            }
        });
        if (failure.get() != null) throw new AssertionError("Unexpected toolbar layout or selection at " + failure.get());
    }

    private void selectPageItems() {
        press(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_DPAD_RIGHT);
    }

    private void pressAddressGo() {
        for (int i = 0; i < 6; i++) press(KeyEvent.KEYCODE_DPAD_RIGHT);
        press(KeyEvent.KEYCODE_DPAD_CENTER);
    }

    private void verifyDirectAddress(Activity activity, NinjaWebView web) throws Exception {
        String firstPage = "https://example.com/";
        String secondPage = "https://example.com/next";
        AtomicReference<android.webkit.WebViewClient> originalClient = new AtomicReference<>();
        AtomicReference<String> requestedUrl = new AtomicReference<>();
        CountDownLatch request = new CountDownLatch(1);
        java.util.concurrent.BlockingQueue<String> finishedPages = new java.util.concurrent.LinkedBlockingQueue<>();
        java.util.concurrent.atomic.AtomicInteger pageRequests = new java.util.concurrent.atomic.AtomicInteger();
        runOnMainSync(() -> {
            web.stopLoading();
            originalClient.set(web.getWebViewClient());
            web.setWebViewClient(new android.webkit.WebViewClient() {
                @Override public android.webkit.WebResourceResponse shouldInterceptRequest(
                        android.webkit.WebView view, android.webkit.WebResourceRequest resource) {
                    if (!resource.isForMainFrame()) return null;
                    requestedUrl.set(resource.getUrl().toString());
                    pageRequests.incrementAndGet();
                    request.countDown();
                    byte[] html = "<title>Example website</title>".getBytes(java.nio.charset.StandardCharsets.UTF_8);
                    return new android.webkit.WebResourceResponse("text/html", "UTF-8", 200, "OK",
                            java.util.Map.of("Cache-Control", "no-store"), new java.io.ByteArrayInputStream(html));
                }

                @Override public void onPageFinished(android.webkit.WebView view, String url) {
                    if (url.equals(firstPage) || url.equals(secondPage)) finishedPages.add(url);
                }
            });
            activity.findViewById(R.id.appBar).performClick();
        });
        try {
            SystemClock.sleep(350);
            assertKeyboard(activity);
            sendStringSync("example.com");
            assertEquals("website address before Go", "example.com", addressText(activity));
            pressAddressGo();
            if (!request.await(8, TimeUnit.SECONDS)) throw new AssertionError("Go did not request the typed address");
            assertEquals("Go opens a typed website directly", firstPage, requestedUrl.get());
            assertEquals("Go loaded the typed website", firstPage, finishedPages.poll(8, TimeUnit.SECONDS));

            runOnMainSync(() -> web.loadUrl(secondPage));
            assertEquals("test loaded the second page", secondPage, finishedPages.poll(8, TimeUnit.SECONDS));
            press(KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_LEFT);
            assertToolbarSelection(activity, R.id.rokid_omnibox_back);
            press(KeyEvent.KEYCODE_DPAD_CENTER);
            assertEquals("Back restores the previous page", firstPage, finishedPages.poll(8, TimeUnit.SECONDS));
            int requestsBeforeRefresh = pageRequests.get();
            press(KeyEvent.KEYCODE_DPAD_RIGHT);
            assertToolbarSelection(activity, R.id.rokid_omnibox_refresh);
            press(KeyEvent.KEYCODE_DPAD_CENTER);
            assertEquals("Refresh reloads the current page", firstPage, finishedPages.poll(8, TimeUnit.SECONDS));
            if (pageRequests.get() <= requestsBeforeRefresh) throw new AssertionError("Refresh did not request the page again");
        } finally {
            runOnMainSync(() -> web.setWebViewClient(originalClient.get()));
        }
    }

    private Object voiceDialog(Activity activity) throws ReflectiveOperationException {
        java.lang.reflect.Field field = BrowserActivity.class.getDeclaredField("voiceSearchDialog");
        field.setAccessible(true);
        return field.get(activity);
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

    private void assertExitedAfterDoubleTap(Intent launch, int expectedDisplayOffset) throws Exception {
        Activity reopened = startActivitySync(new Intent(launch));
        SystemClock.sleep(700);
        if (displayOffset(reopened) != expectedDisplayOffset) throw new AssertionError("Display position did not restore");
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
        holdSelect();
        if (activity.hasWindowFocus()) throw new AssertionError("Hold did not open browser controls");
        press(KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_CENTER);
        evaluate(web, "window.scrollTo(0, 0)");
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        if (Integer.parseInt(evaluate(web, "Math.round(window.scrollY)")) <= 0) {
            throw new AssertionError("A swipe did not scroll the page in reading mode");
        }
    }

    private void verifyAddressScroll(Activity activity, NinjaWebView web) throws Exception {
        evaluate(web, "window.scrollTo(0, 0)");
        touchpadGesture(activity, 370, 120);
        SystemClock.sleep(180);
        assertToolbarSelection(activity, View.NO_ID);
        assertEquals("entering the page keeps the current position", "0", evaluate(web, "Math.round(scrollY)"));
        verticalTouchpadSwipe(activity, 100, 360);
        if (Integer.parseInt(evaluate(web, "Math.round(scrollY)")) <= 0) {
            throw new AssertionError("Swiping down did not scroll the page after entering from the address bar");
        }
        verticalTouchpadSwipe(activity, 360, 100);
        assertEquals("swiping up scrolls back to the start", "0", evaluate(web, "Math.round(scrollY)"));
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        assertToolbarSelection(activity, R.id.appBar);
    }

    private void verifyMobileViewport(NinjaWebView web) throws Exception {
        int[] viewportSize = new int[2];
        java.util.concurrent.atomic.AtomicBoolean fillsViewport = new java.util.concurrent.atomic.AtomicBoolean();
        runOnMainSync(() -> {
            View viewport = (View) web.getParent();
            viewportSize[0] = viewport.getWidth();
            viewportSize[1] = viewport.getHeight();
            android.graphics.Rect pageBounds = new android.graphics.Rect();
            android.graphics.Rect viewportBounds = new android.graphics.Rect();
            fillsViewport.set(web.getGlobalVisibleRect(pageBounds) && viewport.getGlobalVisibleRect(viewportBounds)
                    && pageBounds.equals(viewportBounds));
        });
        float density = web.getResources().getDisplayMetrics().density;
        org.json.JSONArray visible = new org.json.JSONArray(evaluate(web, "[visualViewport.width, visualViewport.height]"));
        double widthGain = visible.getDouble(0) * density / viewportSize[0];
        double heightGain = visible.getDouble(1) * density / viewportSize[1];
        if (!fillsViewport.get() || widthGain < 1.2 || widthGain > 1.3 || heightGain < 1.2 || heightGain > 1.3) {
            throw new AssertionError("Mobile page should fill the box with about 25% more content in each direction. "
                    + "Measured width " + widthGain + " and height " + heightGain);
        }
        assertPageFitsWidth(web);
    }

    private void verifyWidePageFit(NinjaWebView web) throws Exception {
        runOnMainSync(() -> {
            web.getSettings().setJavaScriptEnabled(true);
            web.loadDataWithBaseURL("https://wide.test/", """
                    <!doctype html><body style="margin:0"><main id=wide style="width:900px">Wide page</main>
                    """, "text/html", "UTF-8", null);
        });
        SystemClock.sleep(800);
        assertEquals("wide page fixture is present", "900", evaluate(web, "document.getElementById('wide').offsetWidth"));
        assertPageFitsWidth(web);
    }

    private void assertPageFitsWidth(NinjaWebView web) throws Exception {
        double visibleWidth = Double.parseDouble(evaluate(web, "visualViewport.width"));
        double pageWidth = Double.parseDouble(evaluate(web, "document.documentElement.scrollWidth"));
        if (visibleWidth + 1 < pageWidth) {
            throw new AssertionError("Only " + visibleWidth + " CSS pixels fit across a " + pageWidth + " CSS pixel page");
        }
    }

    private void holdSelect() {
        long down = SystemClock.uptimeMillis();
        sendKeySync(new KeyEvent(down, down, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER, 0));
        SystemClock.sleep(android.view.ViewConfiguration.getLongPressTimeout() + 80);
        sendKeySync(new KeyEvent(down, SystemClock.uptimeMillis(), KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_CENTER, 0));
        SystemClock.sleep(300);
    }

    private int verifyDisplayAdjustment(Activity activity) throws Exception {
        initialDisplayOffset = displayOffset(activity);
        press(KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_RIGHT);
        assertToolbarSelection(activity, R.id.rokid_omnibox_menu);
        verifyBrowserMenu(activity);
        openSettingsFromMenu();
        assertMenuActions(activity, "Display position");
        press(KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_DPAD_CENTER);
        assertMenuActions(activity, "Display position");
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        if (!activity.findViewById(R.id.display_adjustment).isShown()) {
            throw new AssertionError("Display position was not the first Settings option");
        }
        runOnMainSync(() -> activity.findViewById(R.id.display_position_center).performClick());
        waitForIdleSync();
        int[] center = hudGeometry(activity);
        verifyBrowserSize(activity);

        verticalTouchpadSwipe(activity, 360, 100);
        if (displayOffset(activity) != -4) throw new AssertionError("A long upward swipe did not move exactly one step");
        int[] higher = hudGeometry(activity);
        int step = Math.round(4 * activity.getResources().getDisplayMetrics().density);
        if (center[0] - higher[0] != step || center[1] - higher[1] != step) {
            throw new AssertionError("Page and toolbar did not move upward together");
        }
        verticalTouchpadSwipe(activity, 100, 360);
        if (displayOffset(activity) != 0) throw new AssertionError("A downward swipe did not move exactly one step");
        press(KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_RIGHT);
        if (displayOffset(activity) != 8) throw new AssertionError("Two separate swipes did not move two steps");

        repeatDistinctSwipes(activity, KeyEvent.KEYCODE_DPAD_RIGHT, 50);
        assertDisplayEdge(activity, center, false);
        repeatDistinctSwipes(activity, KeyEvent.KEYCODE_DPAD_LEFT, 60);
        assertDisplayEdge(activity, center, true);
        holdSelect();
        if (displayOffset(activity) != 0) throw new AssertionError("Holding did not center the display");
        press(KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_CENTER);
        if (activity.findViewById(R.id.display_adjustment).isShown() || displayOffset(activity) != 8) {
            throw new AssertionError("Tap did not save and close display adjustment");
        }
        openSettingsFromMenu();
        press(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_BACK);
        if (activity.findViewById(R.id.display_adjustment).isShown() || displayOffset(activity) != 8) {
            throw new AssertionError("Back did not cancel the temporary movement");
        }
        press(KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_LEFT);
        return 8;
    }

    private void openSettingsFromMenu() {
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        for (int i = 0; i < 9; i++) press(KeyEvent.KEYCODE_DPAD_DOWN);
        press(KeyEvent.KEYCODE_DPAD_CENTER);
    }

    private void assertMenuActions(Activity activity, String... expectedActions) throws Exception {
        java.lang.reflect.Field settings = BrowserActivity.class.getDeclaredField("glassesControlsDialog");
        settings.setAccessible(true);
        androidx.appcompat.app.AlertDialog menu = (androidx.appcompat.app.AlertDialog) settings.get(activity);
        if (menu == null || !menu.isShowing()) throw new AssertionError("The browser menu did not open");
        AtomicReference<String[]> visibleActions = new AtomicReference<>();
        runOnMainSync(() -> {
            android.widget.ListAdapter adapter = menu.getListView().getAdapter();
            String[] labels = new String[adapter.getCount()];
            for (int i = 0; i < labels.length; i++) labels[i] = adapter.getItem(i).toString();
            visibleActions.set(labels);
        });
        if (!java.util.Arrays.equals(expectedActions, visibleActions.get())) {
            throw new AssertionError("Unexpected menu actions " + java.util.Arrays.toString(visibleActions.get()));
        }
    }

    private void verifyBrowserMenu(Activity activity) throws Exception {
        assertEquals("accessible toolbar label", "Menu",
                activity.findViewById(R.id.rokid_omnibox_menu).getContentDescription().toString());
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        assertMenuActions(activity, "Select page items", "Scroll page", "Previous page", "Favorites",
                "Find on page", "Save favorite", "Search Google", "Voice search", "More options", "Settings");
        for (int i = 0; i < 8; i++) press(KeyEvent.KEYCODE_DPAD_DOWN);
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        java.lang.reflect.Field overflow = BrowserActivity.class.getDeclaredField("dialog_overflow");
        overflow.setAccessible(true);
        android.app.Dialog moreOptions = (android.app.Dialog) overflow.get(activity);
        if (moreOptions == null || !moreOptions.isShowing()) {
            throw new AssertionError("More options could not be opened from the browser menu");
        }
        press(KeyEvent.KEYCODE_BACK);
        assertToolbarSelection(activity, R.id.rokid_omnibox_menu);
    }

    private void verifyBrowserSize(Activity activity) {
        int[] size = new int[4];
        runOnMainSync(() -> {
            View hud = activity.findViewById(R.id.main);
            View page = activity.findViewById(R.id.main_content);
            android.graphics.Insets insets = hud.getRootWindowInsets().getInsets(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.ime());
            float density = hud.getResources().getDisplayMetrics().density;
            int height = hud.getHeight() - insets.top - insets.bottom;
            int previousLimitDp = Math.min(80, Math.round(height / density) / 6);
            size[0] = page.getWidth();
            size[1] = hud.getWidth() - insets.left - insets.right;
            size[2] = page.getHeight();
            size[3] = height - hud.getResources().getDimensionPixelSize(R.dimen.appBar_size)
                    - 2 * Math.round(previousLimitDp * density) - Math.round(30 * density);
        });
        float growth = (float) (size[2] - size[3]) / size[3];
        if (size[0] != size[1] || growth < 0.27f || growth > 0.33f) {
            throw new AssertionError("Unexpected browser size " + java.util.Arrays.toString(size));
        }
        browserSize = size[0] + "×" + size[2] + " px (was " + size[3] + " px tall)";
    }

    private int displayOffset(Activity activity) throws Exception {
        java.lang.reflect.Field field = BrowserActivity.class.getDeclaredField("displayOffset");
        field.setAccessible(true);
        return field.getInt(activity);
    }

    private int[] hudGeometry(Activity activity) {
        int[] geometry = new int[5];
        runOnMainSync(() -> {
            View hud = activity.findViewById(R.id.main);
            View page = activity.findViewById(R.id.main_content);
            View toolbar = activity.findViewById(R.id.appBar);
            int[] location = new int[2];
            page.getLocationOnScreen(location);
            geometry[0] = location[1];
            toolbar.getLocationOnScreen(location);
            geometry[1] = location[1];
            geometry[2] = page.getHeight();
            geometry[3] = toolbar.getHeight();
            geometry[4] = hud.getHeight();
        });
        return geometry;
    }

    private void assertDisplayEdge(Activity activity, int[] center, boolean top) throws Exception {
        int offset = displayOffset(activity);
        java.lang.reflect.Field limitField = BrowserActivity.class.getDeclaredField("displayLimit");
        limitField.setAccessible(true);
        int limit = limitField.getInt(activity);
        if (limit < 12 || offset != (top ? -limit : limit)) {
            throw new AssertionError("Display position " + offset + " did not reach the "
                    + (top ? "upper" : "lower") + " edge at limit " + limit);
        }
        int[] edge = hudGeometry(activity);
        if (edge[2] != center[2] || edge[3] != center[3]
                || edge[0] < 0 || edge[1] + edge[3] > edge[4]) {
            throw new AssertionError("Display was resized or clipped at its limit");
        }
        repeatDistinctSwipes(activity, top ? KeyEvent.KEYCODE_DPAD_LEFT : KeyEvent.KEYCODE_DPAD_RIGHT, 1);
        if (displayOffset(activity) != offset) throw new AssertionError("Position moved beyond the display limit");
    }

    private void repeatDistinctSwipes(Activity activity, int key, int count) {
        runOnMainSync(() -> {
            long time = SystemClock.uptimeMillis();
            for (int i = 0; i < count; i++) {
                long down = time + 100L * i;
                activity.dispatchKeyEvent(new KeyEvent(down, down, KeyEvent.ACTION_DOWN, key, 0));
                activity.dispatchKeyEvent(new KeyEvent(down, down + 15, KeyEvent.ACTION_UP, key, 0));
            }
        });
        waitForIdleSync();
    }

    private void verticalTouchpadSwipe(Activity activity, int startY, int endY) {
        long down = SystemClock.uptimeMillis();
        for (int i = 0; i <= 5; i++) {
            final int index = i;
            runOnMainSync(() -> {
                int action = index == 0 ? MotionEvent.ACTION_DOWN
                        : index == 5 ? MotionEvent.ACTION_UP : MotionEvent.ACTION_MOVE;
                MotionEvent motion = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action,
                        240, startY + (endY - startY) * index / 5f, 0);
                motion.setSource(InputDevice.SOURCE_TOUCHPAD);
                try {
                    activity.dispatchTouchEvent(motion);
                } finally {
                    motion.recycle();
                }
            });
            SystemClock.sleep(80);
        }
        waitForIdleSync();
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

    private short[] speechSamples() throws Exception {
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
            return pcm;
        }
    }

    private void verifyVoiceSearch(Activity activity, NinjaWebView web) throws Exception {
        String beforeRecording = currentUrl(web);
        getUiAutomation().grantRuntimePermission(getTargetContext().getPackageName(), Manifest.permission.RECORD_AUDIO);
        runOnMainSync(() -> activity.findViewById(R.id.appBar).performClick());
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
        if (voiceDialog(activity) == null) throw new AssertionError("Voice search dialog did not open");
        press(KeyEvent.KEYCODE_BACK);
        if (voiceDialog(activity) != null) throw new AssertionError("Voice search did not cancel");
        assertEquals("canceled microphone did not navigate", beforeRecording, currentUrl(web));
        runOnMainSync(() -> ((BrowserActivity) activity).hideSearch());
        waitForIdleSync();

        // Provide quiet PCM at the microphone read boundary and exercise the toolbar's normal search flow.
        java.lang.reflect.Field recorderField = BrowserActivity.class.getDeclaredField("voiceSearch");
        recorderField.setAccessible(true);
        short[] quietSpeech = speechSamples();
        for (int i = 0; i < quietSpeech.length; i++) quietSpeech[i] /= 96;
        OfflineVoiceSearch fixture = SpeechFixture.createRecorder(activity, quietSpeech);
        AtomicReference<ReflectiveOperationException> error = new AtomicReference<>();
        runOnMainSync(() -> {
            try {
                OfflineVoiceSearch recorder = (OfflineVoiceSearch) recorderField.get(activity);
                recorderField.set(activity, fixture);
                recorder.close();
                activity.findViewById(R.id.rokid_omnibox_mic).performClick();
            } catch (ReflectiveOperationException failure) {
                fixture.close();
                error.set(failure);
            }
        });
        if (error.get() != null) throw error.get();
        if (voiceDialog(activity) == null) throw new AssertionError("Toolbar microphone did not start");
        for (int attempt = 0; attempt < 140 && voiceDialog(activity) != null; attempt++) SystemClock.sleep(250);
        waitForIdleSync();
        assertKeyboard(activity);
        assertEquals("dictation waits for Go", beforeRecording, currentUrl(web));
        String query = addressText(activity);
        if (!query.toLowerCase(java.util.Locale.ROOT).contains("fellow america")) {
            throw new AssertionError("Quiet voice input recognized unexpected words: " + query);
        }
        pressAddressGo();
        assertGoogleResults(web, query);
    }

    private void assertGoogleResults(NinjaWebView web, String query) {
        Uri target = Uri.EMPTY;
        for (int i = 0; i < 20; i++) {
            if ("www.google.com".equals(target.getHost()) && "/search".equals(target.getPath())) break;
            SystemClock.sleep(250);
            target = Uri.parse(currentUrl(web));
        }
        assertEquals("search opens Google", "www.google.com", target.getHost());
        assertEquals("opens Google's results path", "/search", target.getPath());
        assertEquals("search reaches Google unchanged", query, target.getQueryParameter("q"));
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
        if (keys.takeTouch(-1, 230, 380)
                || keys.take(direction(KeyEvent.KEYCODE_DPAD_LEFT, 410, 0))
                || !keys.takeTouch(-1, 490, 660)
                || keys.take(direction(KeyEvent.KEYCODE_DPAD_UP, 680, 0))
                || !keys.take(direction(KeyEvent.KEYCODE_DPAD_UP, 750, 0))) {
            throw new AssertionError("Touch and key reports for one swipe were counted twice");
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
                  const rect = element.getClientRects()[0];
                  const viewport = window.visualViewport;
                  const scale = viewport.scale * devicePixelRatio;
                  return [
                    Math.round((rect.x + rect.width / 2 - viewport.offsetLeft) * scale),
                    Math.round((rect.y + rect.height / 2 - viewport.offsetTop) * scale)
                  ];
                })()
                """.formatted(id));
        org.json.JSONArray coords = new org.json.JSONArray(point);
        int viewX = coords.getInt(0);
        int viewY = coords.getInt(1);
        int[] location = new int[2];
        runOnMainSync(() -> {
            if (target == null) web.getLocationOnScreen(location);
            else web.getLocationInWindow(location);
            location[0] += Math.round(viewX * web.getScaleX());
            location[1] += Math.round(viewY * web.getScaleY());
        });
        clickPointer(target, location[0], location[1], mouse);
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
