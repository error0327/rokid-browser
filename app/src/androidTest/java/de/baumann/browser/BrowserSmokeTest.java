package de.baumann.browser;

import android.Manifest;
import android.app.Activity;
import android.app.DownloadManager;
import android.app.Instrumentation;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;

import de.baumann.browser.activity.AboutActivity;
import de.baumann.browser.activity.BrowserActivity;
import de.baumann.browser.activity.Settings_Activity;
import de.baumann.browser.activity.Settings_Clear;
import de.baumann.browser.activity.Settings_Profile;
import de.baumann.browser.activity.Settings_ProfileList;
import de.baumann.browser.activity.Settings_Menu;
import de.baumann.browser.browser.AdBlock;
import de.baumann.browser.browser.ProfileList;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.ListPreference;
import androidx.preference.PreferenceManager;
import de.baumann.browser.browser.BrowserContainer;
import de.baumann.browser.browser.NinjaWebViewClient;
import de.baumann.browser.database.Record;
import de.baumann.browser.database.RecordAction;
import de.baumann.browser.database.RecordUnit;
import de.baumann.browser.unit.BrowserUnit;
import de.baumann.browser.unit.CustomItemsUtils;
import de.baumann.browser.unit.OfflineVoiceSearch;
import de.baumann.browser.unit.SpeechFixture;
import de.baumann.browser.unit.WhisperModel;
import de.baumann.browser.view.AdapterMenuOverflow;
import de.baumann.browser.view.GlassesDirectionKeys;
import de.baumann.browser.view.KeyboardLanguage;
import de.baumann.browser.view.KeyboardProbe;
import de.baumann.browser.view.NinjaWebView;

import java.util.ArrayList;
import java.util.List;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

public final class BrowserSmokeTest extends Instrumentation {
    private String browserSize;
    private String fullPageSize;
    private boolean saveScreenshots;
    private boolean navigationOnly;
    private boolean menuOnly;
    private boolean modelsOnly;
    private boolean licensesOnly;
    private boolean hardwareMenu;
    private String audit;
    private Bundle auditOptions;
    private boolean renderingOnly;
    private boolean alternateSearch;
    private boolean settingsOnly;
    private boolean offlineVoiceOnly;
    private boolean voiceOnly;
    private boolean speakerVoiceOnly;
    private String speakerClip;
    private long websiteDecodeMs;
    private long searchDecodeMs;

    @Override
    public void onCreate(Bundle arguments) {
        super.onCreate(arguments);
        saveScreenshots = arguments != null && "true".equals(arguments.getString("saveScreenshots"));
        navigationOnly = arguments != null && "true".equals(arguments.getString("navigationOnly"));
        modelsOnly = arguments != null && "true".equals(arguments.getString("modelsOnly"));
        menuOnly = arguments != null && "true".equals(arguments.getString("menuOnly"));
        licensesOnly = arguments != null && "true".equals(arguments.getString("licensesOnly"));
        settingsOnly = arguments != null && "true".equals(arguments.getString("settingsOnly"));
        alternateSearch = arguments != null && "true".equals(arguments.getString("alternateSearch"));
        renderingOnly = arguments != null && "true".equals(arguments.getString("renderingOnly"));
        hardwareMenu = arguments != null && "true".equals(arguments.getString("hardwareMenu"));
        offlineVoiceOnly = arguments != null && "true".equals(arguments.getString("offlineVoiceOnly"));
        voiceOnly = arguments != null && "true".equals(arguments.getString("voiceOnly"));
        speakerVoiceOnly = arguments != null && "true".equals(arguments.getString("speakerVoiceOnly"));
        speakerClip = arguments == null ? null : arguments.getString("speakerClip");
        auditOptions = arguments;
        audit = arguments == null ? null : arguments.getString("audit");
        start();
    }

    @Override
    public void onStart() {
        if (audit != null) {
            Bundle result = new Bundle();
            try {
                assertEquals("isolated settings audit", "dev.rokid.browser.modeltest", getTargetContext().getPackageName());
                switch (audit) {
                    case "world" -> {
                        PreferenceManager.getDefaultSharedPreferences(getTargetContext()).edit()
                                .putBoolean("sp_screenOn", true).putBoolean("sp_restoreTabs", false).commit();
                        Activity browser = startActivitySync(browserLaunchIntent());
                        expect("browser focus", browser::hasWindowFocus);
                        verifyLayoutCompatibility(launchWebView(browser));
                        android.util.Log.i("LensLayout", "PASS: layered layout and visibility");
                        WorldSites.run(this, browser, auditOptions);
                    }
                    case "keyboard" -> auditKeyboard();
                    case "mediaSearch" -> auditMediaSearch();
                    case "playback" -> auditPlayback();
                    case "saveFavorite", "openFavorite" -> auditFavorite();
                    case "profiles", "timers", "clear", "filters", "seed", "restore", "reopen", "customize" -> auditSettings();
                    case "SMALL", "TURBO", "FAST", "microphone" -> auditAudio();
                    default -> throw new AssertionError("Unknown audit " + audit);
                }
                result.putString("stream", "\nPASS: " + audit + "\n");
                finish(Activity.RESULT_OK, result);
            } catch (Throwable failure) {
                result.putString("stream", "\nFAIL: " + audit + " " + android.util.Log.getStackTraceString(failure) + "\n");
                finish(Activity.RESULT_CANCELED, result);
            }
            return;
        }
        if (licensesOnly) {
            Bundle result = new Bundle();
            try {
                Activity browser = startActivitySync(browserLaunchIntent());
                ActivityMonitor monitor = addMonitor(Settings_Activity.class.getName(), null, false);
                chooseMenuAction(browser, browser.getString(R.string.setting_label));
                Activity settings = waitForMonitorWithTimeout(monitor, 5000);
                if (settings == null) throw new AssertionError("Settings did not open");
                expect("Settings gained focus", settings::hasWindowFocus);
                press(KeyEvent.KEYCODE_DPAD_RIGHT);
                verifyLicenses(settings);
                press(KeyEvent.KEYCODE_BACK);
                expect("back to browser", browser::hasWindowFocus);
                result.putString("stream", "\nPASS: About, license readers, source ZIP export and Back navigation\n");
                finish(Activity.RESULT_OK, result);
            } catch (Throwable failure) {
                result.putString("stream", "\nFAIL: " + android.util.Log.getStackTraceString(failure) + "\n");
                finish(Activity.RESULT_CANCELED, result);
            }
            return;
        }
        if (settingsOnly) {
            runSettingsChecks();
            return;
        }
        if (renderingOnly) {
            runRenderingChecks();
            return;
        }
        if (modelsOnly) {
            runModelChecks();
            return;
        }
        if (menuOnly) {
            runMenuChecks();
            return;
        }
        if (navigationOnly) {
            runNavigationChecks();
            return;
        }
        if (offlineVoiceOnly || voiceOnly) {
            runVoiceCheck();
            return;
        }
        if (speakerVoiceOnly) {
            runSpeakerVoiceCheck();
            return;
        }
        Bundle result = new Bundle();
        Activity browser = null;
        int resultCode = Activity.RESULT_CANCELED;
        SharedPreferences prefs = androidx.preference.PreferenceManager.getDefaultSharedPreferences(getTargetContext());
        SharedPreferences.Editor restore = prefs.edit();
        for (String key : new String[]{"glasses_display_offset", "glasses_page_zoom", "glasses_pin_toolbar",
                "glasses_screen_awake_seconds", "glasses_voice_timeout_seconds", "sp_screenOn",
                NinjaWebView.DEFAULT_DESKTOP_PREF}) {
            Object value = prefs.getAll().get(key);
            if (value instanceof Integer number) restore.putInt(key, number);
            else if (value instanceof Boolean flag) restore.putBoolean(key, flag);
            else restore.remove(key);
        }
        try {
            prefs.edit().remove("glasses_page_zoom").remove("glasses_pin_toolbar")
                    .putBoolean(NinjaWebView.DEFAULT_DESKTOP_PREF, false).commit();
            verifySwipeReports();
            verifyGoogleSearch();
            assertEquals("launcher label", "Lens Navigator", getTargetContext().getApplicationInfo()
                    .loadLabel(getTargetContext().getPackageManager()).toString());
            getUiAutomation().grantRuntimePermission(getTargetContext().getPackageName(), Manifest.permission.RECORD_AUDIO);
            Intent launch = browserLaunchIntent();
            browser = startActivitySync(launch);
            Activity activity = browser;
            SystemClock.sleep(1000);

            verifyIcon(activity);
            NinjaWebView initialWeb = launchWebView(activity);
            verifyGoogleHomeToolbar(activity, initialWeb);
            int savedDisplayOffset = verifyDisplayAdjustment(activity);
            runOnMainSync(() -> activity.findViewById(R.id.appBar).performClick());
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
            verifyGlassesMouse(activity, web);

            loadNavigationPage(web);
            verifyMobileViewport(web);
            verifyHud(activity, web);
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
            press(KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_CENTER);
            assertKeyboard(activity);
            // Dismiss the keyboard and address dialog without navigating away from the form.
            press(KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_BACK);
            assertToolbarSelection(activity, R.id.appBar);
            assertEquals("form is still present", "true", evaluate(web, "!!document.getElementById('link')"));
            press(KeyEvent.KEYCODE_DPAD_LEFT);
            verifyFullPage(activity, web);
            assertPointerAttached(mousePointer(activity), true);
            assertEquals("reading does not select a link or button", "null", evaluate(web,
                    "document.querySelector('[data-lens-navigator-selected], [data-lens-navigator-ring]')"));
            assertEquals("entering full screen leaves the link alone", "\"\"", evaluate(web, "location.hash"));
            verifyMouseClick(activity, web);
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
            runOnMainSync(() -> ((BrowserActivity) activity).closeGlassesKeyboard());
            holdSelect();
            originalMenu(activity);
            press(KeyEvent.KEYCODE_BACK);
            verifyTimingSettings(activity, prefs);
            verifyWebsiteDictation(activity, web);
            verifyVoiceSearch(activity, web);
            verifySearchResultsReturn(activity, web);
            waitForIdleSync();
            verifyDisplayPositionRestored(launch, savedDisplayOffset);
            result.putString("stream", "\nPASS: toolbar " + browserSize + ", full page " + fullPageSize + ", page zoom and wide page fit, "
                    + "Back, Forward and Refresh, icon and HUD focus, "
                    + "nested scrolling, visible controls, browser menu and display position, "
                    + "top-level Go, five-second display idle and wake, one-minute and Keep awake choices, "
                    + "English dictation in a website field and in Google search, mobile and desktop defaults, "
                    + "late quiet speech with the display awake, page navigation, mouse click, gyroscope mouse mode, "
                    + "one step per swipe and direct exit\n"
                    + "English fixture transcription (after recording) "
                    + websiteDecodeMs + " ms in a website and " + searchDecodeMs + " ms in address search\n");
            resultCode = Activity.RESULT_OK;
        } catch (Throwable failure) {
            result.putString("stream", "\nFAIL: " + android.util.Log.getStackTraceString(failure) + "\n");
        } finally {
            restore.commit();
        }
        finish(resultCode, result);
    }

    private Intent browserLaunchIntent() {
        return new Intent(Intent.ACTION_MAIN)
                .setClass(getTargetContext(), BrowserActivity.class)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    private void runSettingsChecks() {
        Bundle result = new Bundle();
        int code = Activity.RESULT_CANCELED;
        SharedPreferences prefs = androidx.preference.PreferenceManager.getDefaultSharedPreferences(getTargetContext());
        String engine = prefs.getString("sp_search_engine", null);
        boolean transparent = prefs.getBoolean(NinjaWebView.TRANSPARENT, false);
        StringBuilder log = new StringBuilder();
        try {
            prefs.edit().putString("sp_search_engine", "0").putBoolean(NinjaWebView.TRANSPARENT, false).commit();
            Activity browser = startActivitySync(browserLaunchIntent());
            runOnMainSync(() -> browser.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON));
            for (String action : new String[]{"rokid_voice_model", "rokid_default_website_view",
                    "rokid_page_zoom", "sp_fontSize", "rokid_display_position", "rokid_timing_settings"}) {
                ActivityMonitor monitor = addMonitor(Settings_Activity.class.getName(), null, false);
                chooseMenuAction(browser, browser.getString(R.string.setting_label));
                Settings_Activity settings = (Settings_Activity) waitForMonitorWithTimeout(monitor, 5000);
                if (settings == null) throw new AssertionError("Settings failed to launch");
                expect("Settings gained focus", settings::hasWindowFocus);
                var fragment = (androidx.preference.PreferenceFragmentCompat)
                        settings.getSupportFragmentManager().findFragmentById(R.id.content_frame);
                if ("rokid_voice_model".equals(action)) {
                    for (String key : new String[]{"sp_userAgent", "sp_userAgent_desktop", "cat_mode_enabled",
                            "settings_gesture", "start_overview", "sp_theme"}) {
                        if (fragment.findPreference(key) != null) throw new AssertionError("Obsolete setting " + key);
                    }
                    for (String key : new String[]{"sp_close_tab_confirm", "sp_reloadTabs", "sp_restoreTabs",
                            NinjaWebView.TRANSPARENT}) {
                        boolean before = prefs.getBoolean(key, false);
                        runOnMainSync(() -> fragment.findPreference(key).performClick());
                        assertEquals(key, !before, prefs.getBoolean(key, false));
                        runOnMainSync(() -> fragment.findPreference(key).performClick());
                        assertEquals(key, before, prefs.getBoolean(key, false));
                    }
                    for (String key : new String[]{"settings_profile", "edit_standard", "settings_menu",
                            "settings_data", "settings_clear"}) {
                        if ("settings_data".equals(key) && !fragment.findPreference(key).isVisible()) {
                            log.append("backup-hidden ");
                            continue;
                        }
                        runOnMainSync(() -> fragment.findPreference(key).performClick());
                        expect(key + " opens", () -> !settings.hasWindowFocus());
                        press(KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_BACK);
                        expect(key + " returns", settings::hasWindowFocus);
                        log.append(key).append(" ");
                    }
                    runOnMainSync(() -> fragment.findPreference("ab_hosts").performClick());
                    expect("ad block list opens", () -> !settings.hasWindowFocus());
                    press(KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_BACK);
                    expect("ad block list closes", settings::hasWindowFocus);
                    runOnMainSync(() -> fragment.findPreference("sp_search_engine").performClick());
                    expect("search engines open", () -> !settings.hasWindowFocus());
                    press(KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_RIGHT,
                            KeyEvent.KEYCODE_DPAD_CENTER);
                    expect("search engine selection", settings::hasWindowFocus);
                    String query = "tea & #mint";
                    Uri search = Uri.parse(BrowserUnit.queryWrapper(browser, query));
                    assertEquals("chosen search host", "duckduckgo.com", search.getHost());
                    assertEquals("intact search terms", query, search.getQueryParameter("q"));
                    log.append("DuckDuckGo ");
                }
                runOnMainSync(() -> fragment.findPreference(action).performClick());
                if ("rokid_display_position".equals(action)) {
                    expect("display adjustment visible", () -> browser.findViewById(R.id.display_adjustment).isShown());
                } else {
                    RecyclerView rows = originalMenu(browser);
                    var adapter = (AdapterMenuOverflow) rows.getAdapter();
                    if ("rokid_voice_model".equals(action)) {
                        SystemClock.sleep(800);
                        if (WhisperModel.isDownloaded(browser, WhisperModel.Variant.FAST)
                                && WhisperModel.selected(prefs) == WhisperModel.Variant.FAST) {
                            expect("selected model becomes active", () -> {
                                String label = selectedMenuText(rows, adapter);
                                return label != null && label.contains(browser.getString(R.string.rokid_model_active));
                            });
                        }
                        for (WhisperModel.Variant variant : WhisperModel.Variant.values()) {
                            if (adapter.getSelection() != variant.ordinal()) continue;
                            String label = selectedMenuText(rows, adapter);
                            log.append(label.replace('\n', ' ')).append(" ");
                            if (!WhisperModel.isDownloaded(browser, variant)
                                    && !label.contains(browser.getString(R.string.rokid_model_missing))) {
                                throw new AssertionError("Missing download status for " + variant);
                            }
                            if (variant != WhisperModel.Variant.TURBO) press(KeyEvent.KEYCODE_DPAD_RIGHT);
                        }
                    }
                }
                press(KeyEvent.KEYCODE_BACK);
                expect("return after " + action, browser::hasWindowFocus);
                log.append(action).append(" ");
            }
            NinjaWebView web = launchWebView(browser);
            runOnMainSync(() -> web.loadDataWithBaseURL("https://display.test/",
                    "<title>Display check</title><body>Text</body>", "text/html", "UTF-8", null));
            // Wait for the replacement document before asking its JS context to run.
            // A callback issued on the outgoing page may never reach the test.
            var pageTitle = new AtomicReference<String>();
            expect("display fixture", () -> {
                runOnMainSync(() -> pageTitle.set(web.getTitle()));
                return "Display check".equals(pageTitle.get());
            });
            verifyTransparentMode(browser, web);
            log.append("transparent mode and gradient");
            code = Activity.RESULT_OK;
            result.putString("stream", "\nPASS: Settings " + log + "\n");
        } catch (Throwable failure) {
            result.putString("stream", "\nFAIL: " + log + android.util.Log.getStackTraceString(failure) + "\n");
        } finally {
            prefs.edit().putString("sp_search_engine", engine).putBoolean(NinjaWebView.TRANSPARENT, transparent).commit();
        }
        finish(code, result);
    }

    private void runRenderingChecks() {
        Bundle result = new Bundle();
        int code = Activity.RESULT_CANCELED;
        SharedPreferences prefs = androidx.preference.PreferenceManager.getDefaultSharedPreferences(getTargetContext());
        var previous = prefs.getAll();
        StringBuilder log = new StringBuilder();
        try {
            prefs.edit().putBoolean("sp_screenOn", true).remove("glasses_page_zoom")
                    .putBoolean(NinjaWebView.DEFAULT_DESKTOP_PREF, false).commit();
            Activity activity = startActivitySync(browserLaunchIntent());
            NinjaWebView web = launchWebView(activity);
            boolean localOnly = "true".equals(auditOptions.getString("localLayout"));
            // Alternate viewport sizes to catch stale widths during rapid navigation on the glasses.
            for (int i = 0; i < (localOnly ? 6 : 1); i++) verifyWidePageFit(web);
            runOnMainSync(() -> {
                var poster = web.getWebChromeClient().getDefaultVideoPoster();
                assertEquals("empty video area stays transparent", 0, poster.getPixel(2, 2));
                assertEquals("small centered play mark", android.graphics.Color.WHITE,
                        poster.getPixel(poster.getWidth() / 2, poster.getHeight() / 2));
            });
            log.append("fixed-width page fit and video poster, ");
            if (localOnly) {
                runOnMainSync(() -> web.loadDataWithBaseURL("https://late-layout.test/", """
                        <!doctype html><body style="margin:0"><main>Late layout</main>
                        <script>setTimeout(() => document.querySelector('main').style.width = '960px', 2100)</script>
                        """, "text/html", "UTF-8", null));
                // An evaluation sent during navigation can be discarded with the old document.
                SystemClock.sleep(2400);
                expect("late fixed width", () -> finishedLoading(web) && "960".equals(evaluate(web,
                        "document.querySelector('main')?.offsetWidth")));
                assertPageFitsWidth(web);
                log.append("late layout fit");
            }
            String search = alternateSearch ? "https://html.duckduckgo.com/html/?q=android"
                    : "https://www.google.com/search?q=android";
            for (String url : localOnly ? new String[0] : new String[]{"https://example.com/", search}) {
                runOnMainSync(() -> web.loadUrl(url));
                expect("load " + url, 30000, () -> url.equals(currentUrl(web)) && finishedLoading(web)
                        && url.equals(evaluate(web, "location.href").replace("\"", ""))
                        && "true".equals(evaluate(web, "document.readyState==='complete' && document.body.innerText.length>10")));
                log.append(url).append(" ").append(evaluate(web, "document.title")).append(" ");
                if (url.equals(search)) {
                    String selector = alternateSearch ? ".result__a" : "h3";
                    expect("actual search results", () -> "true".equals(evaluate(web,
                            "document.querySelectorAll('" + selector + "').length > 1")));
                }
                verifyZoomSteps(activity, web, false, log);
                changeLayout(activity, web, true);
                verifyZoomSteps(activity, web, true, log);
                changeLayout(activity, web, false);
                checkWidth(web, false, 100, log);
            }
            code = Activity.RESULT_OK;
            result.putString("stream", "\nPASS: " + log + "\n");
        } catch (Throwable failure) {
            result.putString("stream", "\nFAIL: " + log + android.util.Log.getStackTraceString(failure) + "\n");
        } finally {
            var restore = prefs.edit();
            for (String key : new String[]{"sp_screenOn", "glasses_page_zoom", NinjaWebView.DEFAULT_DESKTOP_PREF}) {
                Object value = previous.get(key);
                if (value instanceof Integer number) restore.putInt(key, number);
                else if (value instanceof Boolean flag) restore.putBoolean(key, flag);
                else restore.remove(key);
            }
            restore.commit();
        }
        finish(code, result);
    }

    private void verifyLayoutCompatibility(NinjaWebView web) throws Exception {
        // Simulate WebView 95 dropping layer blocks while keeping ordinary rules.
        // The fetch returns the original CSS, including nested responsive rules.
        String page = """
                <script>
                  delete window.CSSLayerBlockRule;
                  delete Element.prototype.checkVisibility;
                  window.fetch = async () => new Response(
                    '@layer foundation{:root{--unit:4px}}@layer resets{svg{width:100%}}' +
                    '@layer parts;@layer components.buttons{.row{display:flex}' +
                    '@media(min-width:300px){.icon{width:calc(var(--unit)*5)}}}',
                    {headers:{'Content-Type':'text/css'}});
                </script>
                <link rel="stylesheet" crossorigin href="https://assets.test/design.css">
                <div class="row"><svg class="icon"></svg>Share</div><div hidden></div>
                """;
        var original = new AtomicReference<android.webkit.WebViewClient>();
        runOnMainSync(() -> {
            original.set(web.getWebViewClient());
            web.setWebViewClient(new NinjaWebViewClient(web) {
                @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                    boolean css = request.getUrl().getPath().endsWith(".css");
                    return new WebResourceResponse(css ? "text/css" : "text/html", "UTF-8", 200, "OK",
                            java.util.Map.of("Access-Control-Allow-Origin", "*"),
                            new java.io.ByteArrayInputStream((css ? ".icon{height:20px}" : page)
                                    .getBytes(StandardCharsets.UTF_8)));
                }
            });
            web.loadUrl("https://layout.test/");
        });
        try {
            expect("layered controls and visibility checks", () -> finishedLoading(web)
                    && "true".equals(evaluate(web, """
                    document.querySelector('.icon')?.getBoundingClientRect().width === 20 &&
                    getComputedStyle(document.querySelector('.row')).display === 'flex' &&
                    document.querySelector('.row').checkVisibility() && !document.querySelector('[hidden]').checkVisibility() &&
                    document.querySelector('link').sheet.cssRules.length === 4
                    """)));
            evaluate(web, """
                    const late = document.createElement('style');
                    late.id = 'late-layers';
                    late.textContent = '@layer second, first;@layer first{.row{padding:8px}}' +
                        '@layer second{.row{padding:2px}}@media all{.row{margin:1px}}';
                    document.head.append(late);
                    """);
            expect("late inline layers follow declared order, ordinary media stays single", () ->
                    "true".equals(evaluate(web, """
                    document.__lensCompat.restored === 5 &&
                    getComputedStyle(document.querySelector('.row')).paddingTop === '8px' &&
                    Array.from(document.getElementById('late-layers').sheet.cssRules)
                        .filter(r => r instanceof CSSMediaRule).length === 3
                    """)));
        } finally {
            runOnMainSync(() -> web.setWebViewClient(original.get()));
        }
    }

    private void verifyZoomSteps(Activity activity, NinjaWebView web, boolean desktop, StringBuilder log) throws Exception {
        checkWidth(web, desktop, 100, log);
        for (int zoom : new int[]{50, 75, 100, 120, 150, 100}) {
            chooseMenuAction(activity, activity.getString(R.string.rokid_page_zoom) + "\n" + web.pageZoom() + "%");
            chooseOpenMenuAction(activity, zoom + "%");
            checkWidth(web, desktop, zoom, log);
        }
    }

    private void checkWidth(NinjaWebView web, boolean desktop, int zoom, StringBuilder log) throws Exception {
        SystemClock.sleep(650);
        var metrics = new org.json.JSONArray(evaluate(web,
                "[visualViewport.width, document.documentElement.clientWidth, navigator.userAgent.includes('Android')]"));
        double width = metrics.getDouble(0);
        double expected = (desktop ? 1200 : 480) * 100.0 / zoom;
        log.append(desktop ? "D" : "M").append(zoom).append("=").append(Math.round(width)).append(" ");
        if (Math.abs(width - expected) > expected * 0.05 || metrics.getBoolean(2) == desktop) {
            throw new AssertionError("Expected " + expected + " CSS pixels, saw " + metrics);
        }
    }

    private void changeLayout(Activity activity, NinjaWebView web, boolean desktop) throws Exception {
        chooseMenuAction(activity, activity.getString(R.string.rokid_default_website_view));
        chooseOpenMenuAction(activity, activity.getString(desktop ? R.string.rokid_website_view_desktop : R.string.rokid_website_view_mobile));
        assertWebsiteUserAgent(web, desktop ? "Windows NT" : "Android");
        expect("reload", 30000, () -> finishedLoading(web) && "true".equals(evaluate(web, "document.readyState==='complete' && document.body.innerText.length>10")));
    }

    private void verifyGroupedMenu(Activity activity) throws Exception {
        press(KeyEvent.KEYCODE_MENU);
        RecyclerView rows = originalMenu(activity);
        AdapterMenuOverflow adapter = (AdapterMenuOverflow) rows.getAdapter();
        for (int i = 0; i < adapter.getItemCount(); i++) {
            if (activity.getString(R.string.rokid_history).equals(selectedMenuText(rows, adapter))) break;
            press(KeyEvent.KEYCODE_DPAD_DOWN);
        }
        int history = adapter.getSelection();
        menuSwipe(rows, 42, 280);
        assertEquals("one swipe crosses the heading", history + 1, adapter.getSelection());
        boolean full = PreferenceManager.getDefaultSharedPreferences(activity).getBoolean(KeyboardLanguage.FULL, false);
        assertEquals("keyboard leads Display", "Keyboard\n" + (full ? "Full Keyboard" : "Fast Swipe"),
                selectedMenuText(rows, adapter));
        int[] point = new int[2];
        runOnMainSync(() -> {
            View item = rows.findViewHolderForAdapterPosition(adapter.getSelection()).itemView;
            TextView heading = item.findViewById(R.id.menuHeading);
            assertEquals("display section", activity.getString(R.string.rokid_group_display), heading.getText().toString());
            assertEquals("heading visible", true, heading.isShown());
            for (int i = 0; i < rows.getChildCount(); i++) {
                View row = rows.getChildAt(i);
                if (row.isShown() && (row.getTop() < 0 || row.getBottom() > rows.getHeight())) {
                    throw new AssertionError("Menu shows a clipped row");
                }
            }
            TextView label = item.findViewById(R.id.gridTitle);
            assertEquals("black label", android.graphics.Color.BLACK, label.getCurrentTextColor());
            assertEquals("bold selection", true, label.getTypeface().isBold());
            TextView value = item.findViewById(R.id.menuValue);
            assertEquals("value on right", true, value.getLeft() > label.getRight());
            View action = item.findViewById(R.id.menuAction);
            action.getLocationOnScreen(point);
            point[0] += 8;
            point[1] += action.getHeight() / 2;
        });
        SystemClock.sleep(180);
        var screenshot = getUiAutomation().takeScreenshot();
        try {
            assertEquals("solid selection", activity.getColor(R.color.lens_green), screenshot.getPixel(point[0], point[1]));
            assertEquals("black margin", android.graphics.Color.BLACK, screenshot.getPixel(4, point[1]));
        } finally {
            screenshot.recycle();
        }
        menuSwipe(rows, 280, 42);
        assertEquals("reverse across heading", history, adapter.getSelection());
        menuSwipe(rows, 42, 280);
        menuSwipe(rows, 42, 280);
        assertEquals("two swipes reach zoom", "Page zoom\n100%", selectedMenuText(rows, adapter));
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        RecyclerView picker = originalMenu(activity);
        assertEquals("zoom picker opens on current value", "100%",
                selectedMenuText(picker, (AdapterMenuOverflow) picker.getAdapter()));
        press(KeyEvent.KEYCODE_BACK);
    }

    private void verifyTransparentMode(Activity activity, NinjaWebView web) throws Exception {
        evaluate(web, """
                document.body.style.background = 'white';
                document.body.insertAdjacentHTML('beforeend', `
                  <div id="panel" style="background:linear-gradient(white,#eee)">Sign in</div>
                  <header id="actions" style="position:fixed;top:0;height:32px;background:white">
                    <button aria-label="Share"></button><button>71</button><a href="#">Chat</a>
                  </header>`);
                for (const item of document.querySelectorAll('#actions > *')) {
                  item.style.backgroundImage = 'url("data:image/svg+xml,%3Csvg xmlns=%22http://www.w3.org/2000/svg%22/%3E")';
                }
                """);
        String artwork = """
                [getComputedStyle(document.documentElement).colorScheme,
                 ...Array.from(document.querySelectorAll('#actions > *'), item =>
                   [getComputedStyle(item).backgroundImage, getComputedStyle(item).outlineStyle])]
                """;
        String normal = evaluate(web, artwork);
        if (!normal.contains("data:image/svg+xml")) throw new AssertionError("Missing icon fixture");
        chooseMenuAction(activity, activity.getString(R.string.rokid_transparent) + "\n" + activity.getString(R.string.rokid_transparent_off));
        expect("gradient wrapper cleared", () -> "true".equals(evaluate(web,
                "getComputedStyle(document.getElementById('panel')).backgroundImage==='none'")));
        assertEquals("toolbar artwork, outlines and page color scheme preserved", normal, evaluate(web, artwork));
        assertEquals("fixed controls shielded from scrolling text", "\"rgb(0, 0, 0)\"", evaluate(web,
                "getComputedStyle(document.getElementById('actions')).backgroundColor"));
        evaluate(web, "document.body.insertAdjacentHTML('beforeend','<section style=background:white;position:fixed;inset:0>Test</section>')");
        expect("dynamic white background cleared", () -> "true".equals(evaluate(web,
                "getComputedStyle(document.querySelector('section')).backgroundColor==='rgba(0, 0, 0, 0)'")));
        evaluate(web, """
                (() => {
                  const link = document.createElement('a');
                  link.textContent = 'Sign in';
                  link.style.background = 'linear-gradient(white, #eee)';
                  document.querySelector('section').appendChild(link);
                })()
                """);
        expect("gradient behind a new link removed", () -> "true".equals(evaluate(web,
                "getComputedStyle(document.querySelector('section a')).backgroundImage === 'none'")));
        expect("late full-height panel shields the underlying article", () -> "true".equals(evaluate(web,
                "getComputedStyle(document.querySelector('section')).backgroundColor==='rgb(0, 0, 0)'")));
        SystemClock.sleep(500);
        android.graphics.Bitmap shot = getUiAutomation().takeScreenshot();
        int pixel = shot.getPixel(90, 290);
        shot.recycle();
        assertEquals("unlit web background", android.graphics.Color.BLACK, pixel);
        chooseMenuAction(activity, activity.getString(R.string.rokid_transparent) + "\n" + activity.getString(R.string.rokid_transparent_on));
        expect("white background restored", () -> "true".equals(evaluate(web,
                "getComputedStyle(document.querySelector('section')).backgroundColor==='rgb(255, 255, 255)'")));
        assertEquals("toolbar and gradient overrides removed", "true", evaluate(web,
                "!document.querySelector('[data-lens-bar],[data-lens-gradient]') && !document.__lensObserver"));
        evaluate(web, "document.querySelector('section').remove();document.getElementById('panel').remove();"
                + "document.getElementById('actions').remove();document.body.style.background=''");
    }

    private static final String TEST_URL = "https://fixture.invalid/";
    private static final String[] PROFILE_KEYS = {"javascript", "javascriptPopUp", "drm", "night",
            "dom", "cookies", "cookiesThirdParty", "deny_cookie_banners", "adBlock", "tracking",
            "fingerPrintProtection", "saveHistory", "location", "camera", "microphone", "saveData", "images"};

    private <T extends Activity> T openScreen(Activity parent, Class<T> type) throws Exception {
        ActivityMonitor monitor = addMonitor(type.getName(), null, false);
        runOnMainSync(() -> parent.startActivity(new Intent(parent, type)));
        return awaitScreen(type, monitor);
    }

    private <T extends Activity> T awaitScreen(Class<T> type, ActivityMonitor monitor) throws Exception {
        T screen = type.cast(waitForMonitorWithTimeout(monitor, 5000));
        removeMonitor(monitor);
        if (screen == null) throw new AssertionError("Missing " + type);
        expect("Focus on " + type, screen::hasWindowFocus);
        return screen;
    }

    private PreferenceFragmentCompat rows(androidx.appcompat.app.AppCompatActivity activity) {
        return (PreferenceFragmentCompat) activity.getSupportFragmentManager().findFragmentById(R.id.content_frame);
    }

    private void auditKeyboard() throws Exception {
        var prefs = PreferenceManager.getDefaultSharedPreferences(getTargetContext());
        prefs.edit().putBoolean("sp_screenOn", true).commit();
        var browser = (BrowserActivity) startActivitySync(browserLaunchIntent());
        expect("browser focus", browser::hasWindowFocus);
        assertEquals("single default language", List.of(KeyboardLanguage.EN), KeyboardLanguage.enabled(prefs));
        assertEquals("default Fast Swipe", false, prefs.getBoolean(KeyboardLanguage.FULL, false));
        ActivityMonitor monitor = addMonitor(Settings_Activity.class.getName(), null, false);
        chooseMenuAction(browser, browser.getString(R.string.setting_label));
        var settings = awaitScreen(Settings_Activity.class, monitor);
        runOnMainSync(() -> rows(settings).findPreference("rokid_keyboard").performClick());
        chooseOpenMenuAction(browser, "Full Keyboard");
        chooseOpenMenuAction(browser, "English");
        assertEquals("last language kept", true, prefs.getBoolean(KeyboardLanguage.EN.preference(), true));
        chooseOpenMenuAction(browser, "Arabic · العربية");
        chooseOpenMenuAction(browser, "Hebrew · עברית");
        assertEquals("all languages", 3, KeyboardLanguage.enabled(prefs).size());
        assertEquals("full mode", true, prefs.getBoolean(KeyboardLanguage.FULL, false));
        if (saveScreenshots) SystemClock.sleep(2200);
        saveScreenshot("rokid_keyboard_settings.png");
        press(KeyEvent.KEYCODE_BACK);
        expect("back to browser", browser::hasWindowFocus);
        runOnMainSync(() -> browser.findViewById(R.id.appBar).performClick());
        assertKeyboard(browser);
        var probe = new KeyboardProbe(browser);
        runOnMainSync(probe::checkMotion);
        for (String[] sample : new String[][]{{"en","rokid","k"},{"ar","مرحبا 123","ب"},{"he","שלום","ל"}}) {
            runOnMainSync(probe::selectText);
            for (char c : sample[1].toCharArray()) {
                runOnMainSync(() -> probe.aim(c == ' ' ? "Space" : String.valueOf(c)));
                press(KeyEvent.KEYCODE_DPAD_CENTER);
            }
            assertEquals("typed " + sample[0], sample[1], addressText(browser));
            runOnMainSync(() -> probe.aim(sample[2]));
            saveScreenshot("rokid_keyboard_" + sample[0] + ".png");
            runOnMainSync(probe::checkEditorAboveKeys);
            if (!"he".equals(sample[0])) {
                runOnMainSync(() -> probe.aim("Language"));
                press(KeyEvent.KEYCODE_DPAD_CENTER);
            }
        }
        sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_CENTER);
        sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_CENTER);
        SystemClock.sleep(450);
        assertEquals("double tap never typed", "שלום", addressText(browser));
        assertEquals("closed keyboard", false, probe.visible());
        press(KeyEvent.KEYCODE_BACK);
        expect("back to browser after address", browser::hasWindowFocus);
        var web = launchWebView(browser);
        prefs.edit().putBoolean(KeyboardLanguage.EN.preference(), false)
                .putBoolean(KeyboardLanguage.AR.preference(), false).commit();
        runOnMainSync(() -> web.loadDataWithBaseURL("https://keyboard.test/", """
                <meta name=viewport content="width=device-width, initial-scale=1">
                <body style="background:black;padding-top:320px"><input id="message" dir="auto">
                """, "text/html", "UTF-8", "https://keyboard.test/"));
        SystemClock.sleep(800);
        if (!web.isAttachedToWindow()) throw new AssertionError("Keyboard test WebView detached");
        expect("local keyboard page loaded " + currentUrl(web), 15000, () -> finishedLoading(web));
        expect("local input", () -> "true".equals(evaluate(web, "!!document.getElementById('message')")));
        runOnMainSync(() -> browser.findViewById(R.id.rokid_omnibox_mouse).performClick());
        var pointer = mousePointer(browser);
        assertPointerAttached(pointer, true);
        runOnMainSync(web::requestFocus);
        evaluate(web, "message.focus()");
        SystemClock.sleep(400);
        runOnMainSync(web::openGlassesEditor);
        assertKeyboard(browser);
        assertPointerAttached(pointer, false);
        var website = new KeyboardProbe(browser);
        expect("website editor visible above keys", () -> "true".equals(evaluate(web,
                "message.getBoundingClientRect().bottom <= innerHeight + 1")));
        runOnMainSync(() -> {
            website.checkEditorAboveKeys();
            website.checkSingleLanguage();
            website.aim("ם");
        });
        touchpadGesture(browser, 120, 120);
        expect("touchpad commits Hebrew final letter", () -> "\"ם\"".equals(evaluate(web, "message.value")));
        touchpadGesture(browser, 120, 120);
        touchpadGesture(browser, 120, 120);
        SystemClock.sleep(450);
        assertEquals("touchpad exit", "\"ם\"", evaluate(web, "message.value"));
        assertPointerAttached(pointer, true);
        press(KeyEvent.KEYCODE_BACK);
        chooseMenuAction(browser, browser.getString(R.string.menu_other_searchSite));
        assertKeyboard(browser);
        var find = new KeyboardProbe(browser);
        runOnMainSync(find::checkEditorAboveKeys);
        press(KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_BACK);
        expect("closed Find", browser::hasWindowFocus);
        runOnMainSync(() -> de.baumann.browser.browser.NinjaDownloadListener.saveAs(browser, web,
                "https://keyboard.test/example.txt", "example.txt", "text/plain"));
        assertKeyboard(browser);
        SystemClock.sleep(350);
        var name = new KeyboardProbe(browser);
        runOnMainSync(() -> {
            name.checkEditorAboveKeys();
            name.aim("Done");
        });
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        assertKeyboard(browser);
        var extension = new KeyboardProbe(browser);
        SystemClock.sleep(300);
        runOnMainSync(extension::checkEditorAboveKeys);
        press(KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_BACK);
        expect("closed Save As without downloading", browser::hasWindowFocus);
        chooseMenuAction(browser, "Keyboard\nFull Keyboard");
        chooseOpenMenuAction(browser, "Fast Swipe");
        press(KeyEvent.KEYCODE_BACK);
        expect("back from keyboard shortcut", browser::hasWindowFocus);
        assertEquals("shortcut selects Fast Swipe", false, prefs.getBoolean(KeyboardLanguage.FULL, true));
        runOnMainSync(() -> browser.findViewById(R.id.appBar).performClick());
        assertKeyboard(browser);
        typeA();
        assertEquals("Hebrew swipe groups", "א", addressText(browser));
        press(KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_BACK);
        prefs.edit().putBoolean(KeyboardLanguage.EN.preference(), true)
                .putBoolean(KeyboardLanguage.AR.preference(), true).commit();
        runOnMainSync(() -> browser.findViewById(R.id.appBar).performClick());
        assertKeyboard(browser);
        typeA();
        assertEquals("remember Hebrew after reopening", "א", addressText(browser));
        press(KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_CENTER);
        typeA();
        assertEquals("switch to English without losing text", "אa", addressText(browser));
        press(KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_CENTER);
        typeA();
        assertEquals("switch to Arabic without losing text", "אaا", addressText(browser));
        press(KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_BACK);
    }

    private void auditMediaSearch() throws Exception {
        PreferenceManager.getDefaultSharedPreferences(getTargetContext()).edit()
                .putBoolean("sp_screenOn", true).putString("sp_search_engine", "0").commit();
        Activity browser = startActivitySync(browserLaunchIntent());
        expect("browser focus", browser::hasWindowFocus);
        NinjaWebView web = launchWebView(browser);
        // Exercise the existing site-specific guard on the emulator and an unrelated
        // origin on the affected glasses. Both documents are served locally.
        String origin = "RG-glasses".equals(android.os.Build.MODEL) ? "https://media.test/" : "https://media.rtl.de/";
        runOnMainSync(() -> {
            web.setWebViewClient(new NinjaWebViewClient(web) {
                @Override public WebResourceResponse shouldInterceptRequest(WebView view,
                        android.webkit.WebResourceRequest request) {
                    String html = origin.equals(request.getUrl().toString()) ? "<title>Media</title>Player"
                            : "/search".equals(request.getUrl().getPath()) ? "<h1>Search results</h1>" : "";
                    return new WebResourceResponse("text/html", "UTF-8",
                            new java.io.ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)));
                }
            });
            web.loadUrl(origin);
        });
        expect("initial document", 20000, () -> finishedLoading(web)
                && "\"Media\"".equals(evaluate(web, "document.title")));
        evaluate(web, """
                navigator.requestMediaKeySystemAccess('org.w3.clearkey', [{
                  initDataTypes: ['cenc'], videoCapabilities: [{contentType: 'video/mp4; codecs="avc1.42E01E"'}]
                }]).then(() => window.probe = 'supported', e => window.probe = e.name);
                """);
        expect("unsupported media check settles", () ->
                "\"NotSupportedError\"".equals(evaluate(web, "window.probe")));
        runOnMainSync(() -> browser.findViewById(R.id.appBar).performClick());
        assertKeyboard(browser);
        sendStringSync("android");
        assertEquals("search text", "android", addressText(browser));
        pressAddressGo();
        assertGoogleResults(web, "android");
        expect("search replaced the document after the media check", 20000, () -> finishedLoading(web)
                && "true".equals(evaluate(web, "location.pathname === '/search' && "
                + "document.querySelector('h1')?.innerText === 'Search results'")));
    }

    private void auditPlayback() throws Exception {
        var prefs = PreferenceManager.getDefaultSharedPreferences(getTargetContext());
        prefs.edit().putBoolean("sp_screenOn", false).putInt("glasses_screen_awake_seconds", 5)
                .putBoolean("profileStandard_saveData", false).putBoolean("sp_restoreTabs", false).commit();
        Activity browser = startActivitySync(browserLaunchIntent());
        expect("browser focus", browser::hasWindowFocus);
        NinjaWebView web = launchWebView(browser);
        runOnMainSync(() -> {
            web.getSettings().setMediaPlaybackRequiresUserGesture(false);
            web.loadDataWithBaseURL("https://playback.test/", """
                    <video muted playsinline></video><audio></audio>
                    <script>
                      window.clicks = 0;
                      document.addEventListener('click', () => clicks++);
                      const canvas = document.createElement('canvas');
                      const ctx = canvas.getContext('2d');
                      setInterval(() => ctx.fillRect(0,0,10,10), 100);
                      const video = document.querySelector('video'), audio = document.querySelector('audio');
                      video.srcObject = canvas.captureStream(10);
                      // A silent WAV tests the audio element without playing a sound on the glasses.
                      const wav = new Uint8Array(8000 + 44);
                      wav.fill(128, 44);
                      wav.set([82,73,70,70,100,31,0,0,87,65,86,69,102,109,116,32,16,0,0,0,
                        1,0,1,0,64,31,0,0,64,31,0,0,1,0,8,0,100,97,116,97,64,31,0,0]);
                      audio.src = URL.createObjectURL(new Blob([wav], {type:'audio/wav'}));
                      audio.loop = true;
                    </script>
                    """, "text/html", "UTF-8", null);
        });
        expect("local playback page", () -> finishedLoading(web)
                && "true".equals(evaluate(web, "!!document.querySelector('audio')")));
        evaluate(web, "video.play()");
        expect("inline video started", () -> "true".equals(evaluate(web, "video.currentTime > 0.1")));
        SystemClock.sleep(5500);
        assertScreenAwake(browser, true, "during inline video");
        if (!browser.hasWindowFocus()) throw new AssertionError("Idle screen covered playing video");
        evaluate(web, "video.pause()");
        SystemClock.sleep(6000);
        assertScreenAwake(browser, false, "after pausing video");
        press(KeyEvent.KEYCODE_BACK);
        runOnMainSync(() -> {
            if (browser.findViewById(R.id.browser_toolbar).isShown()) {
                browser.findViewById(R.id.rokid_omnibox_full_screen).performClick();
            }
        });
        var pointer = mousePointer(browser);
        assertPointerAttached(pointer, true);
        evaluate(web, "audio.play()");
        expect("audio started", () -> "true".equals(evaluate(web, "!audio.paused && audio.currentTime > 0")));
        SystemClock.sleep(11_000);
        assertPointerAttached(pointer, true);
        assertScreenAwake(browser, true, "during audio-only playback");
        if (!browser.hasWindowFocus()) throw new AssertionError("Idle screen covered playing audio");
        evaluate(web, "audio.loop = false");
        expect("audio finished", () -> "true".equals(evaluate(web, "audio.ended")));
        SystemClock.sleep(5500);
        assertScreenAwake(browser, false, "after audio ended");

        prefs.edit().putInt("glasses_screen_awake_seconds", 0).commit();
        press(KeyEvent.KEYCODE_BACK);
        assertScreenAwake(browser, false, "device default before playback");
        evaluate(web, "audio.loop = true; audio.play()");
        SystemClock.sleep(3000);
        assertScreenAwake(browser, true, "device default during audio");
        evaluate(web, "audio.pause()");
        SystemClock.sleep(2500);
        assertScreenAwake(browser, false, "device default after pause");

        // Reproduce the original 30-second browser timer plus Android's 10-second timeout.
        prefs.edit().putInt("glasses_screen_awake_seconds", 30).commit();
        evaluate(web, "video.play()");
        for (int i = 1; i <= 8; i++) {
            SystemClock.sleep(5500);
            assertScreenAwake(browser, true, "during extended playback at step " + i);
            if (!browser.hasWindowFocus()) throw new AssertionError("Video lost focus during extended playback");
            assertPointerAttached(pointer, i % 2 == 1);
            if (i == 2) {
                touchpadGesture(browser, 120, 120);
                assertPointerAttached(pointer, true);
            } else if (i == 4) {
                assertEquals("reveal tap did not click the video", "0", evaluate(web, "clicks"));
                touchpadGesture(browser, 80, 280);
                assertPointerAttached(pointer, true);
            } else if (i == 6) {
                runOnMainSync(() -> {
                    long now = SystemClock.uptimeMillis();
                    for (int key : new int[]{KeyEvent.KEYCODE_NOTIFICATION, KeyEvent.KEYCODE_ENTER}) {
                        browser.dispatchKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_DOWN, key, 0));
                        browser.dispatchKeyEvent(new KeyEvent(now, now + 20, KeyEvent.ACTION_UP, key, 0));
                        now += 480;
                    }
                });
                assertPointerAttached(pointer, true);
            }
        }
        assertEquals("touchpad activation did not click through", "0", evaluate(web, "clicks"));
        assertEquals("video still advancing", "true", evaluate(web, "!video.paused && video.currentTime > 40"));
        evaluate(web, "video.pause()");
        SystemClock.sleep(2000);
        assertPointerAttached(pointer, true);
    }

    private void auditFavorite() throws Exception {
        var prefs = PreferenceManager.getDefaultSharedPreferences(getTargetContext());
        prefs.edit().putBoolean("sp_screenOn", true).commit();
        Activity browser = startActivitySync(browserLaunchIntent());
        expect("browser focus", browser::hasWindowFocus);
        NinjaWebView web = launchWebView(browser);
        String base = "https://example.com/";
        String target = base + "?lens=1#saved";
        if ("saveFavorite".equals(audit)) {
            press(KeyEvent.KEYCODE_MENU);
            RecyclerView menu = originalMenu(browser);
            var adapter = (AdapterMenuOverflow) menu.getAdapter();
            assertEquals("empty favorite", browser.getString(R.string.menu_openFav) + "\n"
                    + browser.getString(R.string.rokid_favorite_missing), selectedMenuText(menu, adapter));
            press(KeyEvent.KEYCODE_DPAD_CENTER);
            expect("no favorite closes menu", browser::hasWindowFocus);
            runOnMainSync(() -> web.loadUrl(base));
            expect("real website", 30000, () -> base.equals(currentUrl(web)) && finishedLoading(web)
                    && "\"Example Domain\"".equals(evaluate(web, "document.title")));
            chooseMenuAction(browser, browser.getString(R.string.menu_fav));
            assertEquals("static favorite", base, prefs.getString("favoriteURL", ""));
            // Single-page websites change the URL without downloading another document.
            evaluate(web, "history.replaceState({}, '', '?lens=1#saved')");
            expect("in-page navigation", () -> target.equals(currentUrl(web)));
            // Reproduce a stale tab label during an in-page route change.
            runOnMainSync(() -> web.setAlbumTitle("Old tab label", base));
            assertEquals("live web address", target, currentUrl(web));
            chooseMenuAction(browser, browser.getString(R.string.menu_fav));
            chooseMenuAction(browser, browser.getString(R.string.menu_quit));
            expect("quit after saving", 15000, browser::isFinishing);
            assertEquals("saved current address", target, prefs.getString("favoriteURL", ""));
        } else {
            String saved = prefs.getString("favoriteURL", "");
            if (currentUrl(web).startsWith(base)) {
                runOnMainSync(() -> web.loadUrl("https://www.google.com/"));
            }
            expect("cold start away from the favorite", 30000,
                    () -> currentUrl(web).contains("google.") && finishedLoading(web));
            press(KeyEvent.KEYCODE_MENU);
            RecyclerView menu = originalMenu(browser);
            var adapter = (AdapterMenuOverflow) menu.getAdapter();
            assertEquals("favorite destination", browser.getString(R.string.menu_openFav) + "\nexample.com",
                    selectedMenuText(menu, adapter));
            saveScreenshot("rokid_grouped_menu.png");
            String[] first = {browser.getString(R.string.menu_fav), browser.getString(R.string.rokid_bookmarks),
                    browser.getString(R.string.menu_save_bookmark), browser.getString(R.string.rokid_tab_label) + "\n1",
                    browser.getString(R.string.main_menu_new_tabOpen), browser.getString(R.string.main_menu_new_tab),
                    browser.getString(R.string.menu_closeTab)};
            for (String name : first) {
                press(KeyEvent.KEYCODE_DPAD_DOWN);
                expect(name, () -> name.equals(selectedMenuText(menu, adapter)));
                if (name.equals(browser.getString(R.string.main_menu_new_tab))) saveScreenshot("rokid_page_actions.png");
            }
            chooseOpenMenuAction(browser, browser.getString(R.string.menu_openFav));
            expect("reopened website from " + saved, 30000,
                    () -> currentUrl(web).startsWith(base) && finishedLoading(web)
                            && "true".equals(evaluate(web, "document.body.innerText.length > 10")));
            assertEquals("reopened exact URL", target, currentUrl(web));
            evaluate(web, "window.favoriteMarker=true");
            chooseMenuAction(browser, browser.getString(R.string.menu_openFav));
            expect("same favorite reloads", 15000, () -> finishedLoading(web)
                    && "true".equals(evaluate(web, "window.favoriteMarker===undefined && document.body.innerText.length>10")));
            assertEquals("same favorite address", target, currentUrl(web));
        }
    }

    private void auditSettings() throws Exception {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(getTargetContext());
        if (!"restore".equals(audit) && !"reopen".equals(audit)) {
            prefs.edit().putString("glasses_voice_model", "FAST").putBoolean("sp_screenOn", true)
                    .putBoolean("wasClosedCleanly", true).putBoolean("sp_reloadTabs", false)
                    .putBoolean("sp_restoreTabs", true).remove("openTabs").putString("profile", "profileStandard").commit();
        }
        BrowserActivity browser = (BrowserActivity) startActivitySync(browserLaunchIntent());
        expect("browser focus", browser::hasWindowFocus);
        runOnMainSync(() -> browser.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON));
        NinjaWebView web = launchWebView(browser);
        switch (audit) {
            case "timers" -> {
                String previous = "10 seconds";
                for (int seconds : new int[]{5, 15, 20, 10}) {
                    chooseMenuAction(browser, "Timing settings");
                    chooseOpenMenuAction(browser, "Voice search timeout\n" + previous);
                    previous = seconds + " seconds";
                    chooseOpenMenuAction(browser, previous);
                    assertEquals("voice timer", seconds, prefs.getInt("glasses_voice_timeout_seconds", 0));
                }
                previous = "Keep awake";
                for (int seconds : new int[]{0, 5, 10, 15, 20, 30, 45, 60, -1}) {
                    chooseMenuAction(browser, "Timing settings");
                    chooseOpenMenuAction(browser, "Screen timeout\n" + previous);
                    previous = switch (seconds) {
                        case -1 -> "Keep awake";
                        case 0 -> "Device default";
                        case 60 -> "1 minute";
                        default -> seconds + " seconds";
                    };
                    chooseOpenMenuAction(browser, previous);
                    assertEquals("screen duration", Math.max(0, seconds), prefs.getInt("glasses_screen_awake_seconds", -1));
                    assertScreenAwake(browser, seconds != 0, "timer " + seconds);
                }
                verifyTimingSettings(browser, prefs);
            }
            case "profiles" -> auditProfiles(browser, web, prefs);
            case "clear" -> auditClear(browser, prefs);
            case "filters" -> auditFilters(browser, web, prefs);
            case "customize" -> {
                Settings_Menu menu = openScreen(browser, Settings_Menu.class);
                RecyclerView list = menu.findViewById(R.id.recyclerViewSettings);
                expect("editable menu", () -> list.findViewHolderForAdapterPosition(0) != null);
                var first = de.baumann.browser.unit.MenuHelper.loadMenuList(menu).get(0);
                runOnMainSync(() -> list.findViewHolderForAdapterPosition(0).itemView
                        .findViewById(R.id.item_CardViewItem).performClick());
                press(KeyEvent.KEYCODE_BACK);
                expect("customization saved", browser::hasWindowFocus);
                var saved = de.baumann.browser.unit.MenuHelper.loadMenuList(browser);
                assertEquals("row toggled", !first.isSelected(), saved.get(0).isSelected());
                for (var entry : saved) entry.setSelected(false);
                de.baumann.browser.unit.MenuHelper.saveMenuList(browser, saved);
                ActivityMonitor monitor = addMonitor(Settings_Activity.class.getName(), null, false);
                chooseMenuAction(browser, browser.getString(R.string.setting_label));
                var settings = awaitScreen(Settings_Activity.class, monitor);
                var engine = (ListPreference) rows(settings).findPreference("sp_search_engine");
                String[] hosts = {"www.google.com", "startpage.com", "startpage.com", "duckduckgo.com",
                        "searx.be", "www.qwant.com", "www.ecosia.org", "www.mojeek.com"};
                assertEquals("engine count", hosts.length, engine.getEntryValues().length);
                for (int i = 0; i < hosts.length; i++) {
                    int index = i;
                    runOnMainSync(() -> engine.setValueIndex(index));
                    String query = "tea & #mint";
                    Uri search = Uri.parse(BrowserUnit.queryWrapper(browser, query));
                    assertEquals("engine " + i, hosts[i], search.getHost());
                    assertEquals("escaped query", query, search.getQueryParameter(i == 1 || i == 2 ? "query" : "q"));
                }
                runOnMainSync(() -> engine.setValueIndex(0));
                browser.getSharedPreferences(Settings_Menu.PREF_NAME, 0).edit().clear().commit();
                de.baumann.browser.unit.MenuHelper.loadMenuList(browser);
            }
            case "seed" -> {
                runOnMainSync(() -> {
                    web.stopLoading();
                    web.setAlbumTitle("Test", TEST_URL);
                    browser.saveOpenedTabs();
                });
                prefs.edit().commit();
                assertEquals("saved tab", TEST_URL, new org.json.JSONArray(prefs.getString("openTabs", "[]")).get(0));
            }
            case "restore", "reopen" -> {
                SystemClock.sleep(500);
                assertEquals("restored current tab", TEST_URL, web.getAlbumUrl());
                prefs.edit().putBoolean("sp_reloadTabs", "restore".equals(audit)).commit();
                runOnMainSync(browser::finish);
                expect("clean finish", browser::isDestroyed);
                assertEquals("clean exit and reload preference", "restore".equals(audit), prefs.contains("openTabs"));
            }
        }
    }

    private void auditProfiles(BrowserActivity browser, NinjaWebView web, SharedPreferences prefs) throws Exception {
        runOnMainSync(() -> {
            web.stopLoading();
            web.loadDataWithBaseURL(TEST_URL, "<title>Test</title>Page", "text/html", "utf-8", TEST_URL);
        });
        expect("site test document", 15000, () -> TEST_URL.equals(currentUrl(web)));
        runOnMainSync(() -> web.setAlbumTitle("Test", TEST_URL));
        var screen = openScreen(browser, Settings_Profile.class);
        var fragment = rows(screen);
        for (boolean enabled : new boolean[]{false, true}) {
            for (String name : PROFILE_KEYS) {
                String key = "profileStandard_" + name;
                if (prefs.getBoolean(key, !enabled) != enabled) {
                    runOnMainSync(() -> fragment.findPreference(key).performClick());
                }
                assertEquals(key, enabled, prefs.getBoolean(key, !enabled));
            }
            runOnMainSync(() -> {
                web.initPreferences(TEST_URL);
                var settings = web.getSettings();
                var cookies = android.webkit.CookieManager.getInstance();
                web.applyCustomSelectionStyle();
                assertEquals("JS", enabled, settings.getJavaScriptEnabled());
                var granted = new AtomicReference<Boolean>();
                web.getWebChromeClient().onPermissionRequest(new android.webkit.PermissionRequest() {
                    @Override public Uri getOrigin() { return Uri.parse(TEST_URL); }
                    @Override public String[] getResources() { return new String[]{RESOURCE_PROTECTED_MEDIA_ID}; }
                    @Override public void grant(String[] resources) { granted.set(true); }
                    @Override public void deny() { granted.set(false); }
                });
                assertEquals("protected media", enabled, granted.get());
                if (androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.ALGORITHMIC_DARKENING)) {
                    assertEquals("night", enabled, androidx.webkit.WebSettingsCompat.isAlgorithmicDarkeningAllowed(settings));
                } else if (android.os.Build.VERSION.SDK_INT < 33) {
                    assertEquals("legacy night", enabled, settings.getForceDark() == android.webkit.WebSettings.FORCE_DARK_ON);
                }
                assertEquals("popups", enabled, settings.getJavaScriptCanOpenWindowsAutomatically());
                assertEquals("storage", enabled, settings.getDomStorageEnabled());
                assertEquals("images", enabled, !settings.getBlockNetworkImage());
                assertEquals("cookie policy", enabled, cookies.acceptCookie());
                assertEquals("third party", enabled, cookies.acceptThirdPartyCookies(web));
                assertEquals("save data", enabled, web.getRequestHeaders().containsKey("Save-Data"));
                assertEquals("media", enabled, settings.getMediaPlaybackRequiresUserGesture());
                assertEquals("location", enabled, web.location);
                assertEquals("microphone", enabled, web.micro);
                assertEquals("camera", enabled, web.camera);
                assertEquals("history", enabled, web.isHistory());
                assertEquals("ad blocking", enabled, web.isAdBlock());
                assertEquals("fingerprints", enabled, web.isFingerPrintProtection());
                String tagged = TEST_URL + "?utm_source=test";
                assertEquals("tracking", !enabled, de.baumann.browser.unit.TrackingUtils.cleanIfEnabled(web, tagged).contains("utm_source"));
            });
        }
        press(KeyEvent.KEYCODE_BACK);
        ActivityMonitor monitor = addMonitor(Settings_Profile.class.getName(), null, false);
        chooseMenuAction(browser, browser.getString(R.string.rokid_site_controls));
        Settings_Profile site = awaitScreen(Settings_Profile.class, monitor);
        var sites = new ProfileList(browser);
        assertEquals("opening does not save a site", false, sites.isWhite(TEST_URL));
        for (String name : PROFILE_KEYS) {
            runOnMainSync(() -> rows(site).findPreference("profileStandard_" + name).performClick());
            assertEquals("site override " + name, false, prefs.getBoolean("fixture.invalid_" + name, true));
            assertEquals("standard unchanged " + name, true, prefs.getBoolean("profileStandard_" + name, false));
        }
        press(KeyEvent.KEYCODE_BACK);
        expect("site settings applied", () -> browser.hasWindowFocus() && !web.javaScript && !web.isAdBlock());
        assertEquals("site profile", "fixture.invalid", web.siteProfile());
        Settings_ProfileList saved = openScreen(browser, Settings_ProfileList.class);
        RecyclerView list = saved.findViewById(R.id.recyclerViewSettings);
        expect("saved row", () -> list.findViewHolderForAdapterPosition(0) != null);
        runOnMainSync(() -> list.findViewHolderForAdapterPosition(0).itemView
                .findViewById(R.id.item_CardViewItem).performClick());
        confirmDeletion(saved, true);
        assertEquals("deleted site", false, sites.isWhite(TEST_URL));
        press(KeyEvent.KEYCODE_BACK);
        expect("browser after removing site", browser::hasWindowFocus);
        sites.saveOverride("second.invalid", "_tracking", false);
        var allSites = openScreen(browser, Settings_ProfileList.class);
        runOnMainSync(() -> allSites.onOptionsItemSelected(new android.widget.PopupMenu(allSites, allSites.findViewById(R.id.recyclerViewSettings))
                .getMenu().add(0, R.id.menu_delete_list, 0, "Delete")));
        confirmDeletion(allSites, true);
        for (String name : PROFILE_KEYS) {
            assertEquals("no leaked override", false, prefs.contains("fixture.invalid_" + name));
            assertEquals("standard kept " + name, true, prefs.getBoolean("profileStandard_" + name, false));
            prefs.edit().remove("profileStandard_" + name).apply();
        }
        assertEquals("tracking removed", false, prefs.contains("second.invalid_tracking"));
        PreferenceManager.setDefaultValues(browser, R.xml.preference_profile_standard, true);
    }

    private void confirmDeletion(Activity parent, boolean accept) throws Exception {
        expect("confirmation", () -> !parent.hasWindowFocus());
        if (accept) press(KeyEvent.KEYCODE_DPAD_RIGHT);
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        expect("dismiss confirmation", () -> parent.isFinishing() || parent.hasWindowFocus());
    }

    private void auditClear(BrowserActivity browser, SharedPreferences prefs) throws Exception {
        var db = new RecordAction(browser);
        db.open(true);
        db.addHistory(new Record("Fixture", TEST_URL, System.currentTimeMillis(), 0));
        db.addBookmark(new Record("Fixture", TEST_URL, System.currentTimeMillis(), 0));
        var sites = new ProfileList(browser);
        sites.saveOverride("fixture.invalid", "_tracking", true);
        var cookies = android.webkit.CookieManager.getInstance();
        cookies.setCookie(TEST_URL, "fixture=yes");
        var origins = android.webkit.GeolocationPermissions.getInstance();
        origins.allow(TEST_URL);
        prefs.edit().putString("sp_fontSize", "150").putString("favoriteURL", TEST_URL).commit();
        var screen = openScreen(browser, Settings_Clear.class);
        var fragment = rows(screen);
        View clear = screen.findViewById(R.id.btn_clear_now);
        assertEquals("history seeded", true, db.listHistory(browser).stream().anyMatch(row -> TEST_URL.equals(row.getUrl())));
        assertEquals("cookie seeded", true, cookies.getCookie(TEST_URL) != null);
        for (String name : new String[]{"history", "cookies", "other", "cache", "settings", "database"}) {
            String key = "delete_" + name;
            var current = fragment;
            var parent = screen;
            runOnMainSync(() -> current.findPreference(key).performClick());
            runOnMainSync(clear::performClick);
            if ("history".equals(name)) {
                confirmDeletion(screen, false);
                assertEquals("cancel kept history", true, db.listHistory(browser).stream().anyMatch(row -> TEST_URL.equals(row.getUrl())));
                runOnMainSync(clear::performClick);
            }
            confirmDeletion(screen, true);
            assertEquals("history cleared", false, db.listHistory(browser).stream().anyMatch(row -> TEST_URL.equals(row.getUrl())));
            if ("cookies".equals(name)) expect("cookies cleared", () -> cookies.getCookie(TEST_URL) == null);
            if ("other".equals(name)) {
                AtomicReference<Boolean> allowed = new AtomicReference<>();
                runOnMainSync(() -> origins.getAllowed(TEST_URL, allowed::set));
                expect("site permissions cleared", () -> Boolean.FALSE.equals(allowed.get()));
            }
            if ("settings".equals(name)) {
                expect("reset closes screen", parent::isFinishing);
                assertEquals("reset font", false, prefs.contains("sp_fontSize"));
                assertEquals("reset keeps favorite", TEST_URL, prefs.getString("favoriteURL", ""));
                assertEquals("saved site kept", true, prefs.getBoolean("fixture.invalid_tracking", false));
                screen = openScreen(browser, Settings_Clear.class);
                fragment = rows(screen);
                clear = screen.findViewById(R.id.btn_clear_now);
            } else runOnMainSync(() -> current.findPreference(key).performClick());
            assertEquals("database isolation", !"database".equals(name),
                    db.listBookmark(browser, false, 0).stream().anyMatch(row -> TEST_URL.equals(row.getUrl())));
        }
        assertEquals("site cleared", false, sites.isWhite(TEST_URL));
        db.addHistory(new Record("Fixture", TEST_URL, System.currentTimeMillis(), 0));
        var finalRows = fragment;
        runOnMainSync(() -> {
            finalRows.findPreference("delete_history").performClick();
            finalRows.findPreference("auto_delete_exit").performClick();
        });
        press(KeyEvent.KEYCODE_BACK);
        expect("back before exit", browser::hasWindowFocus);
        assertEquals("history before exit", true, db.listHistory(browser).stream().anyMatch(row -> TEST_URL.equals(row.getUrl())));
        runOnMainSync(browser::finish);
        expect("auto delete on finish", browser::isDestroyed);
        assertEquals("history after exit", 0, db.listHistory(browser).size());
        db.close();
        prefs.edit().remove("delete_history").remove("auto_delete_exit").remove("favoriteURL").commit();
    }

    private void auditFilters(Activity browser, NinjaWebView web, SharedPreferences prefs) throws Exception {
        var screen = openScreen(browser, Settings_Activity.class);
        runOnMainSync(() -> screen.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON));
        var list = (ListPreference) rows(screen).findPreference("ab_hosts");
        var blocker = new AdBlock(browser);
        var file = new java.io.File(browser.getFilesDir(), "hosts.txt");
        for (int i = 0; i < 3; i++) {
            int index = i;
            runOnMainSync(() -> list.setValueIndex(index));
            expect("active list " + i, 60000, () -> AdBlock.isCurrent(prefs) && file.length() > 0);
            try (var lines = java.nio.file.Files.lines(file.toPath())) {
                String domain = lines.filter(line -> !line.startsWith("#")).findFirst().orElseThrow();
                assertEquals("blocking " + domain, true, blocker.isAd("https://sub." + domain + "/x"));
            }
        }
        runOnMainSync(() -> list.callChangeListener("custom"));
        expect("custom URL opens", () -> !screen.hasWindowFocus());
        press(KeyEvent.KEYCODE_BACK);
        SystemClock.sleep(250);
        if (!screen.hasWindowFocus()) press(KeyEvent.KEYCODE_BACK);
        expect("custom URL cancellation", screen::hasWindowFocus);
        for (String sample : new String[]{"||ads.fixture.invalid^\n127.0.0.1\tbanner.fixture.invalid\n", "<html>Error</html>"}) {
            try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) {
                server.setSoTimeout(6000);
                String url = "http://127.0.0.1:" + server.getLocalPort() + "/list";
                runOnMainSync(() -> list.setValue(url));
                try (var socket = server.accept()) {
                    var request = new java.io.BufferedReader(new java.io.InputStreamReader(socket.getInputStream()));
                    for (String line; (line = request.readLine()) != null && !line.isEmpty();) { }
                    String payload = "HTTP/1.1 200 OK\r\nContent-Length: " + sample.length()
                            + "\r\nConnection: close\r\n\r\n" + sample;
                    socket.getOutputStream().write(payload.getBytes(StandardCharsets.US_ASCII));
                }
                if (sample.startsWith("<")) {
                    expect("bad list reported", () -> screen.getString(R.string.rokid_list_failed).equals(list.getSummary()));
                } else expect("custom list applied", () -> AdBlock.isCurrent(prefs));
                assertEquals("host file", true, blocker.isAd("https://banner.fixture.invalid/"));
                assertEquals("adblock syntax", true, blocker.isAd("https://ads.fixture.invalid/"));
                assertEquals("unrelated host", false, blocker.isAd(TEST_URL));
            }
        }
        runOnMainSync(() -> list.setValueIndex(0));
        expect("restored default list", 60000, () -> AdBlock.isCurrent(prefs));
        press(KeyEvent.KEYCODE_BACK);
        de.baumann.browser.browser.BannerBlock.init(browser);
        expect("rules file", 20000, () -> new java.io.File(browser.getFilesDir(), "banners.txt").length() > 0);
        runOnMainSync(() -> web.loadDataWithBaseURL(TEST_URL,
                "<button id='onetrust-reject-all-handler' onclick='document.title=\"Rejected\"'>Reject all</button>",
                "text/html", "utf-8", TEST_URL));
        expect("cookie rejection", () -> "\"Rejected\"".equals(evaluate(web, "document.title")));
    }

    private void auditAudio() throws Exception {
        boolean live = "microphone".equals(audit);
        var model = live ? WhisperModel.Variant.FAST : WhisperModel.Variant.valueOf(audit);
        var done = new CountDownLatch(1);
        var result = new AtomicReference<>("");
        // Open and immediately cancel the live recorder. Only fixture audio is transcribed.
        try (var speech = live ? new OfflineVoiceSearch(getTargetContext()) :
                SpeechFixture.createRecorder(getTargetContext(), java.util.Arrays.copyOf(speechSamples(), 64000))) {
            runOnMainSync(() -> speech.start(model, 10, new OfflineVoiceSearch.Listener() {
                @Override public void onModelProgress(long bytes, long total) {}
                @Override public void onModelError() { result.set("download failed"); done.countDown(); }
                @Override public void onError() { result.set("audio error"); done.countDown(); }
                @Override public void onListening(boolean fallback) {
                    if (live || fallback) {
                        speech.cancel();
                        result.set(fallback ? "unexpected fallback" : "ready");
                        done.countDown();
                    }
                }
                @Override public void onTranscribing() {}
                @Override public void onResult(String transcript) { result.set(transcript); done.countDown(); }
            }));
            if (!done.await(160, TimeUnit.SECONDS)) throw new AssertionError("Voice timeout");
            if (live) assertEquals("recorder ready", "ready", result.get());
            else if (!result.get().toLowerCase(java.util.Locale.ROOT).contains("fellow america")) {
                throw new AssertionError("Fixture failed: " + result.get());
            }
            assertEquals("loaded chosen model", true, speech.isLoaded(model));
        }
    }

    private void runModelChecks() {
        Bundle result = new Bundle();
        int code = Activity.RESULT_CANCELED;
        try {
            assertEquals("isolated test package", "dev.rokid.browser.modeltest", getTargetContext().getPackageName());
            Activity activity = startActivitySync(browserLaunchIntent());
            var model = WhisperModel.Variant.FAST;
            var prefs = androidx.preference.PreferenceManager.getDefaultSharedPreferences(activity);
            assertEquals("clean model storage", false, WhisperModel.isDownloaded(activity, model));
            assertEquals("no microphone permission", android.content.pm.PackageManager.PERMISSION_DENIED,
                    activity.checkSelfPermission(Manifest.permission.RECORD_AUDIO));
            chooseMenuAction(activity, activity.getString(R.string.rokid_voice_model));
            chooseOpenMenuAction(activity, activity.getString(model.label));
            chooseOpenMenuAction(activity, activity.getString(R.string.rokid_model_download));
            expect("live percentage and MB", 60000, () -> modelProgress(activity) > 0);
            saveScreenshot("rokid_direct_download.png");
            press(KeyEvent.KEYCODE_BACK);
            originalMenu(activity);
            assertEquals("cancel retains partial", true, WhisperModel.hasPartial(activity, model));
            chooseOpenMenuAction(activity, activity.getString(model.label));
            chooseOpenMenuAction(activity, activity.getString(R.string.rokid_model_resume));
            expect("verified download", 300000, () -> {
                modelProgress(activity);
                return WhisperModel.isDownloaded(activity, model) && voiceDialog(activity) == null;
            });
            RecyclerView rows = originalMenu(activity);
            expect("downloaded model active", 15000, () -> {
                String label = selectedMenuText(rows, (AdapterMenuOverflow) rows.getAdapter());
                return label != null && label.contains(activity.getString(R.string.rokid_model_active));
            });
            assertEquals("no microphone permission after download", android.content.pm.PackageManager.PERMISSION_DENIED,
                    activity.checkSelfPermission(Manifest.permission.RECORD_AUDIO));
            chooseOpenMenuAction(activity, activity.getString(model.label));
            saveScreenshot("rokid_model_actions.png");
            chooseOpenMenuAction(activity, activity.getString(R.string.rokid_model_delete));
            press(KeyEvent.KEYCODE_DPAD_CENTER);
            assertEquals("cancel keeps file", true, WhisperModel.isDownloaded(activity, model));
            chooseOpenMenuAction(activity, activity.getString(R.string.rokid_model_delete));
            chooseOpenMenuAction(activity, activity.getString(R.string.rokid_model_delete));
            expect("deleted model", () -> !WhisperModel.isDownloaded(activity, model));
            assertEquals("no leftover partial", false, WhisperModel.hasPartial(activity, model));
            assertEquals("default after deleting last model", model, WhisperModel.selected(prefs));
            chooseOpenMenuAction(activity, activity.getString(model.label));
            RecyclerView actions = originalMenu(activity);
            assertEquals("download offered again", activity.getString(R.string.rokid_model_download),
                    selectedMenuText(actions, (AdapterMenuOverflow) actions.getAdapter()));
            code = Activity.RESULT_OK;
            result.putString("stream", "\nPASS: direct model download, progress, cancel, resume, activation without microphone, cancel deletion, delete and download again option\n");
        } catch (Throwable failure) {
            result.putString("stream", "\nFAIL: " + android.util.Log.getStackTraceString(failure) + "\n");
        }
        finish(code, result);
    }

    private int modelProgress(Activity activity) throws Exception {
        var dialog = (android.app.Dialog) voiceDialog(activity);
        if (dialog == null) return -1;
        var message = new AtomicReference<String>();
        int[] value = {-1};
        runOnMainSync(() -> {
            TextView text = dialog.findViewById(android.R.id.message);
            message.set(text.getText().toString());
            android.widget.ProgressBar bar = dialog.findViewById(R.id.rokid_model_download_bar);
            if (bar.isShown() && message.get().contains("MB") && message.get().contains("%")) {
                value[0] = bar.getProgress();
            }
        });
        if (activity.getString(R.string.rokid_model_download_error).equals(message.get())) {
            throw new AssertionError(message.get());
        }
        return value[0];
    }

    private void runMenuChecks() {
        Bundle result = new Bundle();
        SharedPreferences prefs = androidx.preference.PreferenceManager.getDefaultSharedPreferences(getTargetContext());
        var previous = prefs.getAll();
        String url = "https://menu-test.invalid/" + System.nanoTime();
        String title = "Menu fixture";
        int resultCode = Activity.RESULT_CANCELED;
        try {
            prefs.edit().putBoolean("sp_close_tab_confirm", true).putString("sp_fontSize", "100")
                    .putString("glasses_voice_model", "FAST").remove("urlForPosting")
                    .remove(NinjaWebView.TRANSPARENT).remove("glasses_page_zoom").remove("glasses_pin_toolbar")
                    .remove("glasses_screen_awake_seconds").remove("glasses_voice_timeout_seconds")
                    .putBoolean("sp_screenOn", hardwareMenu).putBoolean(NinjaWebView.DEFAULT_DESKTOP_PREF, false).commit();
            Activity activity = startActivitySync(browserLaunchIntent());
            NinjaWebView web = launchWebView(activity);
            var loads = new java.util.concurrent.atomic.AtomicInteger();
            runOnMainSync(() -> {
                web.setWebViewClient(new NinjaWebViewClient(web) {
                    @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                        if (request.isForMainFrame() && request.getUrl().toString().equals(url)) {
                            loads.incrementAndGet();
                            String html = "<title>" + title + "</title><p>needle</p><p>another needle</p>";
                            return new WebResourceResponse("text/html", "UTF-8", new java.io.ByteArrayInputStream(
                                    html.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
                        }
                        return super.shouldInterceptRequest(view, request);
                    }
                });
                web.loadUrl(url);
            });
            expect("menu fixture loaded", () -> ("\"" + title + "\"").equals(evaluate(web, "document.title")));
            verifyGroupedMenu(activity);
            verifyTransparentMode(activity, web);
            chooseMenuAction(activity, activity.getString(R.string.menu_save_bookmark));
            expect("saved bookmark exists", () -> recordExists(activity, url, RecordUnit.TABLE_BOOKMARK));
            chooseMenuAction(activity, activity.getString(R.string.menu_save_bookmark));
            chooseMenuAction(activity, activity.getString(R.string.rokid_bookmarks));
            chooseOpenMenuAction(activity, title + "\nmenu-test.invalid");
            expect("bookmark reopened", () -> loads.get() >= 2);
            chooseMenuAction(activity, activity.getString(R.string.menu_fav));
            assertEquals("favorite address", url, prefs.getString("favoriteURL", ""));
            chooseMenuAction(activity, activity.getString(R.string.menu_openFav));
            expect("favorite reopened", () -> loads.get() >= 3);
            chooseMenuAction(activity, activity.getString(R.string.menu_reload));
            expect("reload requested the page", () -> loads.get() >= 4);
            expect("menu page ready", () -> finishedLoading(web));
            chooseMenuAction(activity, "Page zoom\n100%");
            chooseOpenMenuAction(activity, "150%");
            assertEquals("custom mobile zoom", 150, web.pageZoom());
            changeLayout(activity, web, true);
            assertEquals("desktop starts at default zoom", 100, web.pageZoom());
            checkWidth(web, true, 100, new StringBuilder());
            chooseMenuAction(activity, "Page zoom\n100%");
            chooseOpenMenuAction(activity, "75%");
            changeLayout(activity, web, true);
            assertEquals("reselecting desktop keeps zoom", 75, web.pageZoom());
            changeLayout(activity, web, false);
            assertEquals("returning to mobile keeps zoom", 75, web.pageZoom());
            chooseMenuAction(activity, "Page zoom\n75%");
            chooseOpenMenuAction(activity, "100%");
            ClipboardManager clipboard = activity.getSystemService(ClipboardManager.class);
            if (!hardwareMenu || !clipboard.hasPrimaryClip()) {
                android.util.Log.i("LensAudit", "Testing clipboard");
                var savedClip = new AtomicReference<android.content.ClipData>();
                runOnMainSync(() -> savedClip.set(clipboard.getPrimaryClip()));
                try {
                    chooseMenuAction(activity, activity.getString(R.string.menu_shareClipboard));
                    runOnMainSync(() -> assertEquals("copied address", url,
                            clipboard.getPrimaryClip().getItemAt(0).getText().toString()));
                } finally {
                    runOnMainSync(() -> {
                        if (savedClip.get() == null) clipboard.clearPrimaryClip();
                        else clipboard.setPrimaryClip(savedClip.get());
                    });
                }
            }

            chooseMenuAction(activity, activity.getString(R.string.menu_other_searchSite));
            assertKeyboard(activity);
            var matches = new java.util.concurrent.atomic.AtomicInteger();
            runOnMainSync(() -> web.setFindListener((ordinal, total, complete) -> {
                if (complete) matches.set(total);
            }));
            sendStringSync("needle");
            pressAddressGo();
            assertEquals("find query", "needle", ((android.widget.EditText) activity.findViewById(R.id.searchOnSite_input))
                    .getText().toString());
            expect("Find returned both matches", () -> matches.get() == 2);
            press(KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_CENTER);
            if (activity.findViewById(R.id.searchOnSiteLayout).isShown()) throw new AssertionError("Find did not close");
            runOnMainSync(() -> web.setFindListener(null));

            int currentSize = 100;
            for (String value : activity.getResources().getStringArray(R.array.setting_values_font)) {
                int size = Integer.parseInt(value);
                chooseMenuAction(activity, activity.getString(R.string.rokid_font) + "\n" + currentSize + "%");
                chooseOpenMenuAction(activity, value + "%");
                runOnMainSync(() -> assertEquals("WebView text zoom", size, web.getSettings().getTextZoom()));
                currentSize = size;
            }

            for (WhisperModel.Variant model : WhisperModel.Variant.values()) {
                chooseMenuAction(activity, activity.getString(R.string.rokid_voice_model));
                chooseOpenMenuAction(activity, activity.getString(model.label));
                if (WhisperModel.isDownloaded(activity, model)) {
                    chooseOpenMenuAction(activity, activity.getString(R.string.rokid_model_use));
                    assertEquals("saved voice model", model, WhisperModel.selected(prefs));
                } else {
                    press(KeyEvent.KEYCODE_BACK);
                    originalMenu(activity);
                    press(KeyEvent.KEYCODE_BACK);
                }
            }

            chooseMenuAction(activity, activity.getString(R.string.rokid_address));
            assertKeyboard(activity);
            press(KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_BACK);
            verifyMenuDownload(activity, web, title, url);
            chooseMenuAction(activity, activity.getString(R.string.dialog_postOnWebsite));
            assertKeyboard(activity);
            press(KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_BACK);

            chooseMenuAction(activity, activity.getString(R.string.menu_share_link));
            expect("Share opened the system chooser", () -> !activity.hasWindowFocus());
            pressSystemBack();
            expect("Back returned from Share", activity::hasWindowFocus);
            if (hardwareMenu) {
                // A separate preview install must not hand test URLs to the regular browser.
                runOnMainSync(() -> web.setAlbumTitle(title, "about:blank"));
                try {
                    chooseMenuAction(activity, activity.getString(R.string.menu_shareOpenWith));
                    expect("Open with no handler stayed in the preview", activity::hasWindowFocus);
                } finally {
                    runOnMainSync(() -> web.setAlbumTitle(title, url));
                }
            } else {
                chooseMenuAction(activity, activity.getString(R.string.menu_shareOpenWith));
                // Android may launch the only available handler directly, including
                // its first-run screen. Wait for that screen before sending Back.
                expect("Open with switched windows", () -> !activity.hasWindowFocus());
                pressSystemBack();
                expect("Back returned from Open with", activity::hasWindowFocus);
            }
            if (activity.getPackageManager().hasSystemFeature(android.content.pm.PackageManager.FEATURE_PRINTING)) {
                chooseMenuAction(activity, activity.getString(R.string.menu_save_pdf));
                expect("PDF opened the print dialog", () -> !activity.hasWindowFocus());
                pressSystemBack();
            }

            int count = BrowserContainer.size();
            chooseMenuAction(activity, activity.getString(R.string.main_menu_new_tab));
            assertEquals("background tab count", count + 1, BrowserContainer.size());
            assertEquals("background tab keeps current page", web, launchWebView(activity));
            chooseMenuAction(activity, activity.getString(R.string.rokid_tab_label) + "\n" + (count + 1));
            chooseOpenMenuAction(activity, activity.getString(R.string.main_menu_new_tabOpen));
            assertEquals("foreground tab count", count + 2, BrowserContainer.size());
            expect("foreground tab switched", () -> web != launchWebView(activity));
            chooseMenuAction(activity, activity.getString(R.string.menu_closeTab));
            press(KeyEvent.KEYCODE_DPAD_CENTER);
            assertEquals("cancel close keeps tabs", count + 2, BrowserContainer.size());
            chooseMenuAction(activity, activity.getString(R.string.menu_closeTab));
            chooseOpenMenuAction(activity, activity.getString(R.string.menu_closeTab));
            assertEquals("confirm close removes one tab", count + 1, BrowserContainer.size());
            chooseMenuAction(activity, activity.getString(R.string.rokid_tab_label) + "\n" + (count + 1));
            chooseOpenMenuAction(activity, "✓ " + title + "\nmenu-test.invalid");
            assertEquals("tab picker returns to fixture", web, launchWebView(activity));

            ActivityMonitor settings = addMonitor(Settings_Activity.class.getName(), null, false);
            chooseMenuAction(activity, activity.getString(R.string.setting_label));
            Activity settingsActivity = waitForMonitorWithTimeout(settings, 5000);
            if (settingsActivity == null) throw new AssertionError("Settings did not open");
            expect("Settings gained focus", settingsActivity::hasWindowFocus);
            press(KeyEvent.KEYCODE_DPAD_RIGHT);
            View focus = settingsActivity.getCurrentFocus();
            press(KeyEvent.KEYCODE_DPAD_RIGHT);
            if (focus == null || focus == settingsActivity.getCurrentFocus()) {
                throw new AssertionError("A horizontal swipe did not move Settings focus");
            }
            press(KeyEvent.KEYCODE_BACK);

            chooseMenuAction(activity, activity.getString(R.string.rokid_scroll));
            if (activity.findViewById(R.id.browser_toolbar).isShown()) throw new AssertionError("Scroll kept the toolbar visible");
            chooseMenuAction(activity, activity.getString(R.string.app_help));
            expect("Help opened the browser documentation", () -> launchWebView(activity).getAlbumUrl()
                    .startsWith("https://codeberg.org/Gaukler_Faun/FOSS_Browser/wiki"));
            chooseMenuAction(activity, activity.getString(R.string.menu_closeTab));
            chooseOpenMenuAction(activity, activity.getString(R.string.menu_closeTab));

            chooseMenuAction(activity, activity.getString(R.string.menu_restart));
            press(KeyEvent.KEYCODE_DPAD_CENTER);
            assertEquals("cancel restart keeps current tab", web, launchWebView(activity));
            ActivityMonitor restarted = addMonitor(BrowserActivity.class.getName(), null, false);
            chooseMenuAction(activity, activity.getString(R.string.menu_restart));
            chooseOpenMenuAction(activity, activity.getString(R.string.menu_restart));
            Activity restored = waitForMonitorWithTimeout(restarted, 8000);
            if (restored == null || restored == activity) throw new AssertionError("Browser did not restart");
            assertEquals("restart restores tabs", count + 1, BrowserContainer.size());
            assertEquals("restart restores foreground URL", url, launchWebView(restored).getAlbumUrl());
            chooseMenuAction(restored, activity.getString(R.string.menu_quit));
            expect("Quit finished the activity", restored::isFinishing);

            result.putString("stream", "\nPASS: grouped menu, selection contrast, swipes across headings, desktop zoom reset, bookmark and favorite round trips, Reload, Find, all text sizes, transparent backgrounds, all voice model selections, "
                    + "Address, Save As and Downloads, Post keyboard, Share, Open with, conditional printing, "
                    + "foreground and background tabs, Close confirmation, Settings navigation, Restart and Quit\n");
            resultCode = Activity.RESULT_OK;
        } catch (Throwable failure) {
            result.putString("stream", "\nFAIL: " + android.util.Log.getStackTraceString(failure) + "\n");
        } finally {
            RecordAction records = new RecordAction(getTargetContext());
            records.open(true);
            try {
                records.deleteURL(url, RecordUnit.TABLE_HISTORY);
                records.deleteURL(url, RecordUnit.TABLE_BOOKMARK);
            } finally {
                records.close();
            }
            SharedPreferences.Editor restore = prefs.edit();
            for (String key : new String[]{"sp_close_tab_confirm", "sp_fontSize", "glasses_voice_model", "urlForPosting",
                    "glasses_page_zoom", "glasses_pin_toolbar", "glasses_screen_awake_seconds", "glasses_voice_timeout_seconds",
                    "sp_screenOn", NinjaWebView.DEFAULT_DESKTOP_PREF, NinjaWebView.TRANSPARENT, "favoriteURL", "openTabs", "restoreOnRestart"}) {
                Object value = previous.get(key);
                if (value instanceof Integer number) restore.putInt(key, number);
                else if (value instanceof Boolean flag) restore.putBoolean(key, flag);
                else if (value instanceof String text) restore.putString(key, text);
                else restore.remove(key);
            }
            restore.commit();
        }
        finish(resultCode, result);
    }

    private void verifyLicenses(Activity settings) throws Exception {
        runOnMainSync(() -> {
            RecyclerView list = settings.findViewById(androidx.preference.R.id.recycler_view);
            View row = list.getLayoutManager().findViewByPosition(0);
            TextView title = row.findViewById(android.R.id.title);
            assertEquals("first setting", settings.getString(R.string.rokid_about), title.getText().toString());
            if (!row.requestFocus()) throw new AssertionError("About is not focusable");
        });
        Activity about = openAboutPage();
        saveScreenshot("rokid_about.png");
        Activity licenses = openAboutPage();
        saveScreenshot("rokid_licenses.png");
        View window = licenses.getWindow().getDecorView();
        assertLicenseMargin();
        menuSwipe(window, 32, 580);
        assertSelectedLicense(licenses, R.string.rokid_source_save);
        menuSwipe(window, 580, 32);
        assertSelectedLicense(licenses, R.string.rokid_agpl);
        press(KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_RIGHT);
        assertSelectedLicense(licenses, R.string.rokid_third_party);
        assertLicenseMargin();
        press(KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_LEFT);
        String[] notices = {"GNU AFFERO GENERAL PUBLIC LICENSE", "Copyright (c) 2022 OpenAI",
                "Apache License", "LLVM Exceptions"};
        for (int i = 0; i < notices.length; i++) {
            if (i == 1) {
                press(KeyEvent.KEYCODE_DPAD_RIGHT);
                verifySourceExport(licenses);
            }
            if (i > 0) press(KeyEvent.KEYCODE_DPAD_RIGHT);
            Activity page = openAboutPage();
            android.widget.ScrollView reader = (android.widget.ScrollView)
                    ((android.view.ViewGroup) page.findViewById(android.R.id.content)).getChildAt(0);
            android.view.ViewGroup content = (android.view.ViewGroup) reader.getChildAt(0);
            TextView body = (TextView) content.getChildAt(content.getChildCount() - 1);
            if (!body.getText().toString().contains(notices[i])) throw new AssertionError(notices[i]);
            press(KeyEvent.KEYCODE_DPAD_RIGHT);
            if (reader.getScrollY() <= 0) throw new AssertionError("License did not scroll");
            if (i == 0) assertLicenseMargin();
            press(KeyEvent.KEYCODE_DPAD_LEFT);
            assertEquals("reverse license swipe", 0, reader.getScrollY());
            press(KeyEvent.KEYCODE_BACK);
            expect("return to licenses", licenses::hasWindowFocus);
        }
        press(KeyEvent.KEYCODE_BACK);
        expect("return to About", about::hasWindowFocus);
        press(KeyEvent.KEYCODE_BACK);
        expect("return to Settings", settings::hasWindowFocus);
    }

    private void assertLicenseMargin() {
        SystemClock.sleep(350);
        android.graphics.Bitmap screen = getUiAutomation().takeScreenshot();
        try {
            assertEquals("empty HUD margin", android.graphics.Color.BLACK, screen.getPixel(5, screen.getHeight() / 2));
        } finally {
            screen.recycle();
        }
    }

    private void assertSelectedLicense(Activity activity, int label) {
        runOnMainSync(() -> {
            ArrayList<View> matches = new ArrayList<>();
            activity.getWindow().getDecorView().findViewsWithText(matches, activity.getString(label), View.FIND_VIEWS_WITH_TEXT);
            if (matches.stream().noneMatch(View::isSelected)) throw new AssertionError(activity.getString(label));
        });
    }

    private void verifySourceExport(Activity licenses) throws Exception {
        var resolver = licenses.getContentResolver();
        Uri downloads = android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI;
        java.util.Set<Long> existing = new java.util.HashSet<>();
        String filter = "_display_name LIKE 'Lens Navigator-%-source%.zip' AND is_pending=0";
        try (var files = resolver.query(downloads, new String[]{"_id"}, filter, null, null)) {
            while (files.moveToNext()) existing.add(files.getLong(0));
        }
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        AtomicReference<Uri> exported = new AtomicReference<>();
        expect("source ZIP available in Downloads", () -> {
            try (var files = resolver.query(downloads, new String[]{"_id"}, filter, null, null)) {
                while (files.moveToNext()) {
                    long id = files.getLong(0);
                    if (!existing.contains(id)) {
                        exported.set(android.content.ContentUris.withAppendedId(downloads, id));
                        return true;
                    }
                }
            }
            return false;
        });
        try (var original = licenses.getAssets().open("source.zip");
             var saved = resolver.openInputStream(exported.get())) {
            var expected = new java.io.DataInputStream(original);
            byte[] buffer = new byte[8192];
            byte[] reference = new byte[8192];
            for (int count; (count = saved.read(buffer)) != -1;) {
                expected.readFully(reference, 0, count);
                for (int i = 0; i < count; i++) {
                    if (buffer[i] != reference[i]) throw new AssertionError("Exported ZIP differs from APK source");
                }
            }
            if (expected.read() != -1) throw new AssertionError("Truncated source ZIP");
        } finally {
            resolver.delete(exported.get(), null, null);
        }
    }

    private Activity openAboutPage() throws Exception {
        ActivityMonitor monitor = addMonitor(AboutActivity.class.getName(), null, false);
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        Activity page = waitForMonitorWithTimeout(monitor, 5000);
        if (page == null) throw new AssertionError("About page did not open");
        expect("About gained focus", page::hasWindowFocus);
        return page;
    }

    private void verifyMenuDownload(Activity activity, NinjaWebView web, String title, String originalUrl) throws Exception {
        String name = "lens-menu-audit-" + System.nanoTime() + ".txt";
        String body = "Lens Navigator download fixture";
        DownloadManager downloads = activity.getSystemService(DownloadManager.class);
        var downloadId = new java.util.concurrent.atomic.AtomicLong(-1);
        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) {
            String url = "http://127.0.0.1:" + server.getLocalPort() + "/" + name;
            Thread response = new Thread(() -> {
                try (var socket = server.accept()) {
                    var request = new java.io.BufferedReader(new java.io.InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII));
                    for (String line; (line = request.readLine()) != null && !line.isEmpty();) { }
                    String payload = "HTTP/1.1 200 OK\r\nContent-Type: text/plain\r\nContent-Length: "
                            + body.length() + "\r\nConnection: close\r\n\r\n" + body;
                    socket.getOutputStream().write(payload.getBytes(StandardCharsets.US_ASCII));
                } catch (java.io.IOException failure) {
                    android.util.Log.d("BrowserSmokeTest", "Download fixture stopped", failure);
                }
            }, "menu-download-fixture");
            response.setDaemon(true);
            response.start();
            runOnMainSync(() -> web.setAlbumTitle(title, url));
            chooseMenuAction(activity, activity.getString(R.string.menu_save_as));
            assertKeyboard(activity);
            pressAddressGo();
            assertKeyboard(activity);
            pressAddressGo();
            expect("Save As finished downloading the fixture", 15000, () -> {
                try (var cursor = downloads.query(new DownloadManager.Query())) {
                    while (cursor != null && cursor.moveToNext()) {
                        if (!name.equals(cursor.getString(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE)))) continue;
                        downloadId.set(cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_ID)));
                        return cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                                == DownloadManager.STATUS_SUCCESSFUL;
                    }
                }
                return false;
            });
            try (var input = activity.getContentResolver().openInputStream(downloads.getUriForDownloadedFile(downloadId.get()))) {
                var bytes = new java.io.ByteArrayOutputStream();
                byte[] buffer = new byte[256];
                for (int read; (read = input.read(buffer)) != -1;) bytes.write(buffer, 0, read);
                assertEquals("downloaded bytes", body, bytes.toString("US-ASCII"));
            }
            chooseMenuAction(activity, activity.getString(R.string.menu_download));
            if (!hardwareMenu) {
                expect("Android Downloads opened", () -> !activity.hasWindowFocus());
                pressSystemBack();
                expect("Back returned from Android Downloads", activity::hasWindowFocus);
                java.lang.reflect.Method fallback = BrowserActivity.class.getDeclaredMethod("showDownloadedFiles");
                fallback.setAccessible(true);
                runOnMainSync(() -> {
                    try {
                        fallback.invoke(activity);
                    } catch (ReflectiveOperationException failure) {
                        throw new AssertionError("Could not open the glasses Downloads list", failure);
                    }
                });
            }
            chooseOpenMenuAction(activity, name);
            expect("download picker dismissed", activity::hasWindowFocus);
            expect("download opened in a new tab", () -> launchWebView(activity) != web);
            expect("download preview contains the saved text", 12000, () ->
                    evaluate(launchWebView(activity), "document.body.innerText").contains(body));
            chooseMenuAction(activity, activity.getString(R.string.menu_closeTab));
            chooseOpenMenuAction(activity, activity.getString(R.string.menu_closeTab));
        } finally {
            if (downloadId.get() >= 0) downloads.remove(downloadId.get());
            runOnMainSync(() -> web.setAlbumTitle(title, originalUrl));
        }
    }

    private boolean recordExists(Activity activity, String url, String table) {
        RecordAction records = new RecordAction(activity);
        records.open(false);
        try {
            return records.checkUrl(url, table);
        } finally {
            records.close();
        }
    }

    @FunctionalInterface
    private interface Condition {
        boolean isMet() throws Exception;
    }

    private void expect(String label, Condition condition) throws Exception {
        expect(label, 5000, condition);
    }

    private void expect(String label, long timeoutMs, Condition condition) throws Exception {
        long deadline = SystemClock.uptimeMillis() + timeoutMs;
        do {
            waitForIdleSync();
            if (condition.isMet()) return;
            SystemClock.sleep(100);
        } while (SystemClock.uptimeMillis() < deadline);
        throw new AssertionError(label);
    }

    private void runNavigationChecks() {
        Bundle result = new Bundle();
        int resultCode = Activity.RESULT_CANCELED;
        try {
            Activity activity = startActivitySync(browserLaunchIntent());
            NinjaWebView web = launchWebView(activity);
            assertGoogleHome(activity, web);
            verifyHistory(activity, web);
            verifyGlassesMouse(activity, web);
            verifyMouseWhileTyping(activity, web, false);
            verifyMouseWhileTyping(activity, web, true);
            verifyMouseExitSequence(activity, web, rokidTouchpad());
            result.putString("stream", "\nPASS: YouTube navigation and History recovery, failed pages excluded from History, "
                    + "mouse mode and full-screen typing, pointer restored after closing the keyboard and after Go, "
                    + "full-screen scrolling, double-tap to the toolbar, then exit\n");
            resultCode = Activity.RESULT_OK;
        } catch (Throwable failure) {
            result.putString("stream", "\nFAIL: " + android.util.Log.getStackTraceString(failure) + "\n");
        }
        finish(resultCode, result);
    }

    private void verifyHistory(Activity activity, NinjaWebView web) throws Exception {
        SharedPreferences prefs = androidx.preference.PreferenceManager.getDefaultSharedPreferences(activity);
        String redirects = CustomItemsUtils.KEY_REDIRECTS;
        String retired = "retired_default_youtube_redirect";
        String previousRules = prefs.getString(redirects, null);
        boolean previouslyRetired = prefs.getBoolean(retired, false);
        String path = "/watch?v=history-fixture-" + System.nanoTime() + "&t=42";
        String direct = "https://www.youtube.com" + path;
        String oldHistoryUrl = "https://m.invidious.nerdvpn.de" + path;
        String recovered = "https://m.youtube.com" + path;
        String failed = "https://127.0.0.1:1" + path;
        var finished = new java.util.concurrent.LinkedBlockingQueue<String>();
        var original = new AtomicReference<android.webkit.WebViewClient>();
        var client = new NinjaWebViewClient(web) {
            @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                String url = request.getUrl().toString();
                if (request.isForMainFrame() && (url.equals(direct) || url.equals(recovered))) {
                    return new WebResourceResponse("text/html", "UTF-8", new java.io.ByteArrayInputStream(
                            "<title>History fixture</title>".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
                }
                return super.shouldInterceptRequest(view, request);
            }

            @Override public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                if (url.contains(path)) finished.add(url);
            }
        };
        RecordAction records = new RecordAction(activity);
        try {
            prefs.edit().remove(retired).putString(redirects, """
                    [{"source":"://youtube.com","target":"invidious.nerdvpn.de"},
                     {"source":"youtube.com","target":"invidious.nerdvpn.de"},
                     {"source":"old.example","target":"new.example"}]
                    """).commit();
            records.open(true);
            records.addHistory(new Record("Webpage not available", oldHistoryUrl, System.currentTimeMillis(), 0));
            runOnMainSync(() -> {
                web.stopLoading();
                original.set(web.getWebViewClient());
                web.setWebViewClient(client);
                web.loadUrl(direct);
            });
            assertEquals("Go keeps the original YouTube host", direct, finished.poll(10, TimeUnit.SECONDS));
            if (!CustomItemsUtils.getRedirects(prefs)
                    .equals(List.of(new CustomItemsUtils.CustomItem("old.example", "new.example")))) {
                throw new AssertionError("Upgrading did not preserve only the custom redirect");
            }
            if (!records.checkUrl(direct, RecordUnit.TABLE_HISTORY)) {
                throw new AssertionError("A successful page was missing from History");
            }

            chooseMenuAction(activity, activity.getString(R.string.rokid_history));
            chooseOpenMenuAction(activity, "YouTube\nm.youtube.com");
            assertEquals("old YouTube history opens with its original path and query", recovered,
                    finished.poll(10, TimeUnit.SECONDS));
            assertEquals("recovered history displays the page", "\"History fixture\"", evaluate(web, "document.title"));

            runOnMainSync(() -> web.loadUrl(failed));
            assertEquals("failed page finished", failed, finished.poll(10, TimeUnit.SECONDS));
            runOnMainSync(() -> {
                if (!client.hasError()) throw new AssertionError("Expected a WebView load error");
            });
            if (records.checkUrl(failed, RecordUnit.TABLE_HISTORY)) {
                throw new AssertionError("A failed page was added to History");
            }
        } finally {
            runOnMainSync(() -> {
                web.stopLoading();
                // Starting another page also dismisses the error overlay from this client.
                web.loadUrl("about:blank");
            });
            waitForIdleSync();
            runOnMainSync(() -> web.setWebViewClient(original.get()));
            for (String url : List.of(direct, oldHistoryUrl, recovered, failed)) {
                records.deleteURL(url, RecordUnit.TABLE_HISTORY);
            }
            records.close();
            var restore = prefs.edit().putString(redirects, previousRules);
            if (previouslyRetired) restore.putBoolean(retired, true);
            else restore.remove(retired);
            restore.commit();
        }
    }

    private void runVoiceCheck() {
        Bundle result = new Bundle();
        int resultCode = Activity.RESULT_CANCELED;
        try {
            SpeechFixture.assertTranscriptCleanup();
            getUiAutomation().grantRuntimePermission(getTargetContext().getPackageName(), Manifest.permission.RECORD_AUDIO);
            Activity activity = startActivitySync(browserLaunchIntent());
            NinjaWebView web = launchWebView(activity);
            verifyWebsiteDictation(activity, web);
            SpeechFixture.assertFastModelInstalled(getTargetContext());
            if (!offlineVoiceOnly) {
                SharedPreferences prefs = androidx.preference.PreferenceManager.getDefaultSharedPreferences(activity);
                String key = "glasses_pin_toolbar";
                boolean hadPin = prefs.contains(key);
                boolean pin = prefs.getBoolean(key, false);
                try {
                    prefs.edit().putBoolean(key, false).commit();
                    submitVoiceSearch(activity, web, java.util.Arrays.copyOf(speechSamples(), 64_000));
                    verifySearchResultsReturn(activity, web);
                } finally {
                    var restore = prefs.edit();
                    if (hadPin) restore.putBoolean(key, pin);
                    else restore.remove(key);
                    restore.commit();
                }
            }
            result.putString("stream", offlineVoiceOnly
                    ? "\nPASS: Saved Whisper model transcribes after a cold launch in airplane mode\n"
                    : "\nPASS: Website dictation and voice search. Double-tap restores the toolbar with Menu selected, then exits.\n");
            resultCode = Activity.RESULT_OK;
        } catch (Throwable failure) {
            result.putString("stream", "\nFAIL: " + android.util.Log.getStackTraceString(failure) + "\n");
        }
        finish(resultCode, result);
    }

    private void runSpeakerVoiceCheck() {
        Bundle result = new Bundle();
        int resultCode = Activity.RESULT_CANCELED;
        try {
            Activity activity = startActivitySync(browserLaunchIntent());
            assertGoogleHome(activity, launchWebView(activity));
            List<String> expected = List.of("the blue bicycle is parked beside the library",
                    "please put the green notebook on the kitchen table",
                    "could you send me the meeting notes tomorrow morning",
                    "search for the opening hours of the science museum");
            int first = speakerClip == null ? 1 : Integer.parseInt(speakerClip);
            int last = speakerClip == null ? 2 : first;
            if (first < 1 || last > expected.size()) throw new IllegalArgumentException("Invalid speaker clip");
            List<String> mismatches = new ArrayList<>();
            for (int clip = first; clip <= last; clip++) {
                runOnMainSync(() -> activity.findViewById(R.id.rokid_omnibox_mic).performClick());
                awaitVoiceDialogFocus(activity);
                awaitModelDownload(activity);
                Bundle ready = new Bundle();
                ready.putString("stream", "\nSPEAKER_READY " + clip + "\n");
                sendStatus(1, ready);
                long decodeMs = awaitVoiceResult(activity);
                String transcript = addressText(activity);
                Bundle decoded = new Bundle();
                decoded.putString("stream", "\nSPEAKER_RESULT " + clip + " " + decodeMs + " ms | " + transcript + "\n");
                sendStatus(2, decoded);
                String normalized = transcript.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z ]", "").trim();
                if (!expected.get(clip - 1).equals(normalized)) mismatches.add("Clip " + clip + ": " + transcript);
                runOnMainSync(() -> ((BrowserActivity) activity).hideSearch());
                waitForIdleSync();
            }
            if (!mismatches.isEmpty()) throw new AssertionError("Speaker transcript mismatch: " + mismatches);
            result.putString("stream", "\nPASS: Completed " + (last - first + 1) + " live microphone speaker trials\n");
            resultCode = Activity.RESULT_OK;
        } catch (Throwable failure) {
            result.putString("stream", "\nFAIL: " + android.util.Log.getStackTraceString(failure) + "\n");
        }
        finish(resultCode, result);
    }

    private NinjaWebView launchWebView(Activity activity) {
        AtomicReference<NinjaWebView> web = new AtomicReference<>();
        runOnMainSync(() -> web.set(findWeb(activity.findViewById(R.id.main_content))));
        if (web.get() == null) throw new AssertionError("No WebView on launch");
        return web.get();
    }

    private void verifyIcon(Activity activity) {
        android.graphics.drawable.Drawable icon = activity.getApplicationInfo().loadIcon(activity.getPackageManager());
        android.graphics.Bitmap bitmap = android.graphics.Bitmap.createBitmap(96, 96, android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas canvas = new android.graphics.Canvas(bitmap);
        icon.setBounds(0, 0, 96, 96);
        icon.draw(canvas);
        for (int x : new int[]{1, 26, 41, 55, 69, 94}) {
            if (android.graphics.Color.alpha(bitmap.getPixel(x, 40)) != 0) throw new AssertionError("Filled icon at " + x);
        }
        if (android.graphics.Color.green(bitmap.getPixel(48, 48)) < 180) throw new AssertionError("Missing globe stroke");
        bitmap.recycle();
    }

    private void verifyHud(Activity activity, NinjaWebView web) throws Exception {
        for (boolean touch : new boolean[]{true, false}) {
            setInTouchMode(touch);
            if (!touch) {
                press(KeyEvent.KEYCODE_TAB);
                runOnMainSync(web::requestFocus);
            }
            SystemClock.sleep(500);
            int[] bounds = hudGeometry(activity);
            android.graphics.Bitmap screen = getUiAutomation().takeScreenshot();
            if (screen == null || (!touch && !web.hasFocus())) throw new AssertionError("HUD focus check failed");
            int margin = screen.getPixel(4, bounds[0] - 3);
            int inside = screen.getPixel(4, bounds[0] + bounds[2] - 5);
            int lit = 0;
            for (int y = bounds[1]; y < bounds[1] + bounds[3]; y++) {
                for (int x = 0; x < screen.getWidth(); x++) {
                    if (android.graphics.Color.green(screen.getPixel(x, y)) > 180) lit++;
                }
            }
            screen.recycle();
            if (((margin | inside) & 0xffffff) != 0 || lit < 100) {
                throw new AssertionError("HUD pixels in touch mode " + touch + " " + Integer.toHexString(margin)
                        + " " + Integer.toHexString(inside) + ", lit " + lit);
            }
        }
    }

    private void verifyGoogleHomeToolbar(Activity activity, NinjaWebView web) throws Exception {
        assertGoogleHome(activity, web);
        useSpeechFixture(activity, new short[0]);
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        assertToolbarSelection(activity, R.id.rokid_omnibox_mic);
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        awaitVoiceDialogFocus(activity);
        awaitModelDownload(activity);
        press(KeyEvent.KEYCODE_BACK);
        awaitVoiceCancellation(activity);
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
                    R.id.rokid_omnibox_back, R.id.rokid_omnibox_refresh, R.id.rokid_omnibox_mouse,
                    R.id.rokid_omnibox_full_screen};
            android.graphics.Rect bounds = new android.graphics.Rect();
            int previousRight = 0;
            for (int id : controls) {
                View control = activity.findViewById(id);
                if (activity.isFinishing() || !control.getGlobalVisibleRect(bounds)
                        || bounds.left < previousRight || control.isSelected() != (id == selected)) {
                    failure.set(activity.getResources().getResourceEntryName(id) + " selected=" + control.isSelected()
                            + " shown=" + control.isShown() + " expectedId=" + selected + " bounds=" + bounds);
                    return;
                }
                previousRight = bounds.right;
            }
        });
        if (failure.get() != null) throw new AssertionError("Unexpected toolbar layout or selection at " + failure.get());
    }

    private void loadNavigationPage(NinjaWebView web) {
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
                    <input id=secret type=password style="display:block;width:300px;height:48px" autocomplete=off>
                    <div style="height:900px"></div><p id=destination>Destination</p>
                    """, "text/html", "UTF-8", null);
        });
        SystemClock.sleep(800);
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
            sendStringSync("example");
            // Wrap back past Go to Tools and choose .com.
            press(KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_CENTER);
            press(KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_CENTER);
            assertEquals("website address before Go", "example.com", addressText(activity));
            press(KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_CENTER);
            if (!request.await(8, TimeUnit.SECONDS)) throw new AssertionError("Go did not request the typed address");
            assertEquals("Go opens a typed website directly", firstPage, requestedUrl.get());
            assertEquals("Go loaded the typed website", firstPage, finishedPages.poll(8, TimeUnit.SECONDS));

            runOnMainSync(() -> web.loadUrl(secondPage));
            assertEquals("test loaded the second page", secondPage, finishedPages.poll(8, TimeUnit.SECONDS));
            press(KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_RIGHT);
            assertToolbarSelection(activity, R.id.rokid_omnibox_back);
            press(KeyEvent.KEYCODE_DPAD_CENTER);
            assertEquals("Back restores the previous page", firstPage, finishedPages.poll(8, TimeUnit.SECONDS));
            chooseMenuAction(activity, activity.getString(R.string.rokid_forward));
            assertEquals("Forward reopens the second page", secondPage, finishedPages.poll(8, TimeUnit.SECONDS));
            chooseMenuAction(activity, activity.getString(R.string.rokid_previous_page));
            assertEquals("menu Back restores the previous page", firstPage, finishedPages.poll(8, TimeUnit.SECONDS));
            press(KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_RIGHT,
                    KeyEvent.KEYCODE_DPAD_RIGHT);
            int requestsBeforeRefresh = pageRequests.get();
            press(KeyEvent.KEYCODE_DPAD_RIGHT);
            assertToolbarSelection(activity, R.id.rokid_omnibox_refresh);
            press(KeyEvent.KEYCODE_DPAD_CENTER);
            assertEquals("Refresh reloads the current page", firstPage, finishedPages.poll(8, TimeUnit.SECONDS));
            if (pageRequests.get() <= requestsBeforeRefresh) throw new AssertionError("Refresh did not request the page again");

            verifyDefaultWebsiteView(activity, web, firstPage, secondPage, finishedPages);
        } finally {
            runOnMainSync(() -> web.setWebViewClient(originalClient.get()));
        }
    }

    private void verifyDefaultWebsiteView(Activity activity, NinjaWebView web, String currentPage, String nextPage,
                                          java.util.concurrent.BlockingQueue<String> finishedPages) throws Exception {
        String viewSetting = activity.getString(R.string.rokid_default_website_view);
        assertEquals("mobile website by default", "true", evaluate(web, "navigator.userAgent.includes('Android')"));
        chooseMenuAction(activity, viewSetting);
        saveScreenshot("rokid_default_website_view.png");
        chooseOpenMenuAction(activity, activity.getString(R.string.rokid_website_view_desktop));
        assertEquals("the current page reloaded in desktop view", currentPage, finishedPages.poll(8, TimeUnit.SECONDS));
        assertWebsiteUserAgent(web, "Windows NT");
        var prefs = androidx.preference.PreferenceManager.getDefaultSharedPreferences(activity);
        assertEquals("desktop saved as the default", "true", String.valueOf(prefs.getBoolean(NinjaWebView.DEFAULT_DESKTOP_PREF, false)));
        finishedPages.clear();
        runOnMainSync(() -> web.loadUrl(nextPage));
        assertEquals("a new page loaded with the default view", nextPage, finishedPages.poll(8, TimeUnit.SECONDS));
        assertWebsiteUserAgent(web, "Windows NT");
        chooseMenuAction(activity, viewSetting);
        press(KeyEvent.KEYCODE_DPAD_UP);
        chooseOpenMenuAction(activity, activity.getString(R.string.rokid_website_view_mobile));
        assertEquals("the current page reloaded in mobile view", nextPage, finishedPages.poll(8, TimeUnit.SECONDS));
        assertWebsiteUserAgent(web, "Android");
        assertEquals("mobile saved as the default", "false", String.valueOf(prefs.getBoolean(NinjaWebView.DEFAULT_DESKTOP_PREF, true)));
    }

    private void assertWebsiteUserAgent(NinjaWebView web, String platform) throws Exception {
        String result = "";
        for (int attempt = 0; attempt < 40; attempt++) {
            result = evaluate(web, "navigator.userAgent");
            if (result.contains(platform)) return;
            SystemClock.sleep(100);
        }
        throw new AssertionError("Expected website user agent with " + platform + " but saw " + result);
    }

    private void saveScreenshot(String name) throws Exception {
        if (!saveScreenshots) return;
        SystemClock.sleep(300);
        var screenshot = getUiAutomation().takeScreenshot();
        if (screenshot == null) throw new AssertionError("Could not capture " + name);
        var directory = getTargetContext().getExternalFilesDir(null);
        if (directory == null) throw new AssertionError("Screenshot storage unavailable");
        try (var output = new java.io.FileOutputStream(new java.io.File(directory, name))) {
            if (!screenshot.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, output)) {
                throw new AssertionError("Could not save " + name);
            }
        } finally {
            screenshot.recycle();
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
            SystemClock.sleep(key == KeyEvent.KEYCODE_DPAD_CENTER
                    ? android.view.ViewConfiguration.getDoubleTapTimeout() + 80 : 180);
        }
    }

    private void pressSystemBack() throws Exception {
        android.app.UiAutomation automation = getUiAutomation(android.app.UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES);
        expect("external window ready for Back", () -> {
            var root = automation.getRootInActiveWindow();
            return root != null && root.getPackageName() != null
                    && !getTargetContext().getPackageName().contentEquals(root.getPackageName());
        });
        automation.waitForIdle(450, 5000);
        long down = SystemClock.uptimeMillis();
        boolean pressed = automation.injectInputEvent(new KeyEvent(down, down, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK, 0), true);
        boolean released = automation.injectInputEvent(new KeyEvent(down, SystemClock.uptimeMillis(),
                KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK, 0), true);
        if (!pressed || !released) throw new AssertionError("Could not go back from the system screen");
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
        for (int i = 0; i < 25; i++) {
            waitForIdleSync();
            if (keyboard.get(browser) != null) return;
            SystemClock.sleep(60);
        }
        throw new AssertionError("Keyboard did not appear");
    }

    private void assertImeHidden(View view) {
        java.util.concurrent.atomic.AtomicBoolean visible = new java.util.concurrent.atomic.AtomicBoolean();
        runOnMainSync(() -> visible.set(view.getRootWindowInsets().isVisible(WindowInsets.Type.ime())));
        if (visible.get()) throw new AssertionError("The system keyboard was visible");
    }

    private void verifySearchResultsReturn(Activity activity, NinjaWebView web) throws Exception {
        for (int attempt = 0; attempt < 20 && !activity.hasWindowFocus(); attempt++) SystemClock.sleep(100);
        runOnMainSync(() -> {
            if (!activity.hasWindowFocus()) throw new AssertionError("Search results did not regain focus");
            if (activity.findViewById(R.id.browser_toolbar).isShown()) {
                throw new AssertionError("Voice search did not enter full screen");
            }
        });
        var pointer = mousePointer(activity);
        assertPointerAttached(pointer, true);
        String results = currentUrl(web);
        int touchpad = rokidTouchpad();
        doubleTouchpadTap(activity, touchpad);
        SystemClock.sleep(160);
        assertToolbarSelection(activity, R.id.rokid_omnibox_menu);
        assertPointerAttached(pointer, false);
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        originalMenu(activity);
        press(KeyEvent.KEYCODE_BACK);
        assertEquals("restoring the menu keeps the search results", results, currentUrl(web));
        doubleTouchpadTap(activity, touchpad);
        assertExiting(activity, "Double-tap after returning to the toolbar");
    }

    private void verifyDisplayPositionRestored(Intent launch, int expectedDisplayOffset) throws Exception {
        Activity reopened = startActivitySync(new Intent(launch));
        if (displayOffset(reopened) != expectedDisplayOffset) throw new AssertionError("Display position did not restore");
        runOnMainSync(reopened::finish);
    }

    private void verifyMouseExitSequence(Activity activity, NinjaWebView web, int rokidTouchpad) throws Exception {
        SharedPreferences prefs = androidx.preference.PreferenceManager.getDefaultSharedPreferences(activity);
        boolean hadPin = prefs.contains("glasses_pin_toolbar");
        boolean pin = prefs.getBoolean("glasses_pin_toolbar", false);
        try {
            prefs.edit().putBoolean("glasses_pin_toolbar", true).commit();
            loadMousePage(web);
            View mouse = activity.findViewById(R.id.rokid_omnibox_mouse);
            runOnMainSync(mouse::performClick);
            assertToolbarSelection(activity, R.id.rokid_omnibox_mouse);

            doubleTouchpadTap(activity, rokidTouchpad);
            assertToolbarSelection(activity, R.id.appBar);
            assertEquals("double-tap released the mouse", activity.getString(R.string.rokid_mouse_on),
                    mouse.getContentDescription().toString());

            for (int i = 0; i < 6; i++) press(KeyEvent.KEYCODE_DPAD_RIGHT);
            assertToolbarSelection(activity, R.id.rokid_omnibox_full_screen);
            press(KeyEvent.KEYCODE_DPAD_CENTER);
            verifyFullPage(activity, web);
            var pointer = mousePointer(activity);
            assertPointerAttached(pointer, true);
            assertEquals("double-taps did not click a website control", "null", evaluate(web, "target.dataset.taps"));
            assertEquals("opening full screen retains the scroll position", "0", evaluate(web, "Math.round(scrollY)"));
            verticalTouchpadSwipe(activity, 100, 360);
            String down = evaluate(web, "Math.round(scrollY)");
            if (Integer.parseInt(down) <= 0) throw new AssertionError("Down swipe left full-screen scroll at " + down);
            verticalTouchpadSwipe(activity, 360, 100);
            assertEquals("full page scrolls up", "0", evaluate(web, "Math.round(scrollY)"));

            chooseMenuAction(activity, activity.getString(R.string.rokid_address));
            assertKeyboard(activity);
            assertPointerAttached(pointer, false);
            typeA();
            assertEquals("address before Go from full screen", "a", addressText(activity));
            pressAddressGo();
            assertGoogleResults(web, "a");
            assertPointerAttached(pointer, true);

            doubleTouchpadTap(activity, rokidTouchpad);
            assertToolbarSelection(activity, R.id.rokid_omnibox_menu);
            assertPointerAttached(pointer, false);
            doubleTouchpadTap(activity, rokidTouchpad);
            assertExiting(activity, "Double-tap on the toolbar");
        } finally {
            var restore = prefs.edit();
            if (hadPin) restore.putBoolean("glasses_pin_toolbar", pin);
            else restore.remove("glasses_pin_toolbar");
            restore.commit();
        }
    }

    private int rokidTouchpad() {
        return java.util.Arrays.stream(InputDevice.getDeviceIds()).filter(id -> {
            InputDevice device = InputDevice.getDevice(id);
            return device != null && device.getName().startsWith("ROKID,PSOC-TP");
        }).findFirst().orElse(-1);
    }

    private void doubleTouchpadTap(Activity activity, int rokidTouchpad) {
        if (rokidTouchpad < 0) {
            SystemClock.sleep(90);
            runOnMainSync(() -> {
                long now = SystemClock.uptimeMillis();
                dispatchCenterClick(activity, now);
                dispatchCenterClick(activity, now + 100);
            });
        } else {
            runOnMainSync(() -> {
                long now = SystemClock.uptimeMillis();
                activity.dispatchKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK,
                        0, 0, rokidTouchpad, 158, 0, InputDevice.SOURCE_KEYBOARD));
                activity.dispatchKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK,
                        0, 0, rokidTouchpad, 158, 0, InputDevice.SOURCE_KEYBOARD));
            });
        }
        waitForIdleSync();
    }

    private void assertExiting(Activity activity, String action) {
        waitForIdleSync();
        java.util.concurrent.atomic.AtomicBoolean exited = new java.util.concurrent.atomic.AtomicBoolean();
        runOnMainSync(() -> exited.set(activity.isFinishing()));
        if (!exited.get()) throw new AssertionError(action + " did not exit the browser immediately");
    }

    private void verifyAddressScroll(Activity activity, NinjaWebView web) throws Exception {
        evaluate(web, "window.scrollTo(0, 0)");
        touchpadGesture(activity, 370, 120);
        SystemClock.sleep(180);
        verifyFullPage(activity, web);
        verifyPaintedCorners(activity, web);
        assertEquals("entering the page keeps the current position", "0", evaluate(web, "Math.round(scrollY)"));
        verticalTouchpadSwipe(activity, 100, 360);
        if (!"true".equals(evaluate(web, "Math.abs(scrollY - innerHeight / 2) < 1"))) {
            throw new AssertionError("Expected half a page " + evaluate(web, "[scrollY,innerHeight]"));
        }
        verticalTouchpadSwipe(activity, 360, 100);
        assertEquals("swiping up scrolls back to the start", "0", evaluate(web, "Math.round(scrollY)"));
        chooseMenuAction(activity, activity.getString(R.string.rokid_page_zoom) + "\n100%");
        press(KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_CENTER);
        SystemClock.sleep(350);
        assertEquals("zoom out", "75", String.valueOf(web.pageZoom()));
        verifyFullPage(activity, web);
        chooseMenuAction(activity, activity.getString(R.string.rokid_page_zoom) + "\n75%");
        press(KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_CENTER);
        SystemClock.sleep(350);
        assertEquals("normal zoom", "100", String.valueOf(web.pageZoom()));
        chooseMenuAction(activity, activity.getString(R.string.rokid_pin_toolbar));
        assertToolbarSelection(activity, View.NO_ID);
        verifyBrowserSize(activity);
        chooseMenuAction(activity, activity.getString(R.string.rokid_auto_hide));
        verifyFullPage(activity, web);
        verifyNestedScrolling(web);
        press(KeyEvent.KEYCODE_BACK);
        assertToolbarSelection(activity, R.id.appBar);
        verifyBrowserSize(activity);
        loadNavigationPage(web);
    }

    private void verifyNestedScrolling(NinjaWebView web) throws Exception {
        evaluate(web, """
                document.body.innerHTML = '<div id="panel" style="height:100vh;overflow:auto">' +
                  '<div style="height:220vh"></div></div>';
                """);
        SystemClock.sleep(200);
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        assertEquals("scroll nested panel", "true", evaluate(web, "document.getElementById('panel').scrollTop > 0"));
        press(KeyEvent.KEYCODE_DPAD_UP);
        String panel = evaluate(web, "document.getElementById('panel').scrollTop");
        if (Double.parseDouble(panel) > 0.5) throw new AssertionError("Panel stayed at " + panel);
    }

    private void verifyPaintedCorners(Activity activity, NinjaWebView web) throws Exception {
        evaluate(web, """
                document.documentElement.style.colorScheme='dark';
                document.body.insertAdjacentHTML('beforeend',
                '<div id="frame" style="position:fixed;inset:0;border:8px solid white;pointer-events:none;z-index:2147483647"></div>')
                """);
        try {
            // Wait for the compositor, which may still be drawing the previous frame.
            for (int attempt = 0; attempt < 10; attempt++) {
                SystemClock.sleep(150);
                int[] bounds = hudGeometry(activity);
                android.graphics.Bitmap screen = getUiAutomation().takeScreenshot();
                int corners = 0;
                for (int y : new int[]{bounds[0] + 4, bounds[0] + bounds[2] - 5}) {
                    for (int x : new int[]{4, screen.getWidth() - 5}) {
                        if (android.graphics.Color.green(screen.getPixel(x, y)) > 40) corners++;
                    }
                }
                screen.recycle();
                if (corners == 4) return;
            }
            throw new AssertionError("Page frame did not reach every corner " +
                    evaluate(web, "document.getElementById('frame').getBoundingClientRect().toJSON()"));
        } finally {
            evaluate(web, "document.getElementById('frame').remove()");
        }
    }

    private void verifyFullPage(Activity activity, NinjaWebView web) throws Exception {
        runOnMainSync(() -> {
            View hud = activity.findViewById(R.id.main);
            View page = activity.findViewById(R.id.main_content);
            android.graphics.Insets bars = hud.getRootWindowInsets().getInsets(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.ime());
            fullPageSize = page.getWidth() + "×" + page.getHeight() + " px";
            if (activity.findViewById(R.id.appBar).isShown()
                    || page.getLeft() != bars.left || page.getTop() != bars.top
                    || page.getRight() != hud.getWidth() - bars.right
                    || page.getBottom() != hud.getHeight() - bars.bottom) {
                throw new AssertionError("Page must fill the usable display " + page + " in " + hud);
            }
        });
        verifyMobileViewport(web);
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
        // The native transform makes visualViewport.height unreliable. Verify
        // the layout height here and its actual painted corners separately.
        org.json.JSONArray visible = new org.json.JSONArray(evaluate(web, "[visualViewport.width, innerHeight]"));
        float zoom = web.pageZoom() / 100f;
        if (!fillsViewport.get() || Math.abs(visible.getDouble(0) * zoom - viewportSize[0]) > 2
                || Math.abs(visible.getDouble(1) * zoom - viewportSize[1]) > 2) {
            throw new AssertionError("Unexpected visible page " + visible + " at " + zoom
                    + " for " + java.util.Arrays.toString(viewportSize) + " web " + web.getHeight()
                    + " " + evaluate(web, "[innerHeight,visualViewport.scale,document.body.clientHeight]"));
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
        runOnMainSync(() -> web.loadDataWithBaseURL("https://wide-mobile.test/", """
                <!doctype html><meta name=viewport content="width=device-width,initial-scale=1">
                <body style="margin:0"><main style="width:960px">Wide mobile page</main>
                """, "text/html", "UTF-8", null));
        SystemClock.sleep(800);
        assertEquals("fixed mobile page width", "960", evaluate(web, "document.querySelector('main').offsetWidth"));
        assertPageFitsWidth(web);
    }

    private void assertPageFitsWidth(NinjaWebView web) throws Exception {
        double visibleWidth = 0;
        double pageWidth = 0;
        for (int attempt = 0; attempt < 20; attempt++) {
            var widths = new org.json.JSONArray(evaluate(web, "[visualViewport.width, document.documentElement.scrollWidth]"));
            visibleWidth = widths.getDouble(0);
            pageWidth = widths.getDouble(1);
            if (visibleWidth + 1 >= pageWidth) return;
            SystemClock.sleep(150);
        }
        throw new AssertionError("Only " + visibleWidth + " CSS pixels fit across a " + pageWidth + " CSS pixel page");
    }

    private void holdSelect() {
        long down = SystemClock.uptimeMillis();
        sendKeySync(new KeyEvent(down, down, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER, 0));
        SystemClock.sleep(android.view.ViewConfiguration.getLongPressTimeout() + 80);
        sendKeySync(new KeyEvent(down, SystemClock.uptimeMillis(), KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_CENTER, 0));
        SystemClock.sleep(300);
    }

    private int verifyDisplayAdjustment(Activity activity) throws Exception {
        press(KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_RIGHT);
        assertToolbarSelection(activity, R.id.rokid_omnibox_menu);
        openDisplayPosition(activity, true);
        if (!activity.findViewById(R.id.display_adjustment).isShown()) {
            throw new AssertionError("Display position did not open from the original menu");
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
        openDisplayPosition(activity, false);
        press(KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_BACK);
        if (activity.findViewById(R.id.display_adjustment).isShown() || displayOffset(activity) != 8) {
            throw new AssertionError("Back did not cancel the temporary movement");
        }
        press(KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_LEFT);
        return 8;
    }

    private RecyclerView originalMenu(Activity activity) throws Exception {
        java.lang.reflect.Field overflow = BrowserActivity.class.getDeclaredField("dialog_overflow");
        overflow.setAccessible(true);
        for (int attempt = 0; attempt < 20; attempt++) {
            waitForIdleSync();
            android.app.Dialog menu = (android.app.Dialog) overflow.get(activity);
            if (menu != null) {
                AtomicReference<RecyclerView> ready = new AtomicReference<>();
                runOnMainSync(() -> {
                    RecyclerView rows = menu.findViewById(R.id.recyclerView);
                    // After Android Downloads returns, the fallback picker can be laid out
                    // before its window can receive the first selection key.
                    if (menu.isShowing() && rows != null && rows.hasWindowFocus()
                            && rows.getAdapter() instanceof AdapterMenuOverflow) {
                        ready.set(rows);
                    }
                });
                if (ready.get() != null) return ready.get();
            }
            SystemClock.sleep(50);
        }
        throw new AssertionError("The toolbar did not open the browser menu rows");
    }

    private void chooseMenuAction(Activity activity, String title) throws Exception {
        expect("Browser regained focus before " + title, activity::hasWindowFocus);
        press(KeyEvent.KEYCODE_MENU);
        chooseOpenMenuAction(activity, title);
    }

    private void chooseOpenMenuAction(Activity activity, String title) throws Exception {
        RecyclerView rows = originalMenu(activity);
        AdapterMenuOverflow adapter = (AdapterMenuOverflow) rows.getAdapter();
        int initialSelection = adapter.getSelection();
        for (int i = 0; i < initialSelection; i++) {
            sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_UP);
            waitForIdleSync();
        }
        List<String> visited = new ArrayList<>();
        for (int i = 0; i < adapter.getItemCount(); i++) {
            expect("selected row " + i + " while finding " + title, () -> selectedMenuText(rows, adapter) != null);
            String label = selectedMenuText(rows, adapter);
            visited.add(label);
            if (title.equals(label) || (label != null && label.startsWith(title + "\n"))) {
                press(KeyEvent.KEYCODE_DPAD_CENTER);
                return;
            }
            sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_DOWN);
            waitForIdleSync();
        }
        throw new AssertionError("Missing menu action " + title + " in " + visited);
    }

    private void openDisplayPosition(Activity activity, boolean verifySwipes) throws Exception {
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        RecyclerView rows = originalMenu(activity);
        AdapterMenuOverflow adapter = (AdapterMenuOverflow) rows.getAdapter();
        if (verifySwipes) {
            assertEquals("first menu action", activity.getString(R.string.menu_openFav),
                    selectedMenuText(rows, adapter).split("\n")[0]);
            menuSwipe(rows, 42, 280);
            if (adapter.getSelection() != 1) throw new AssertionError("Long menu swipe did not move one row");
            menuSwipe(rows, 280, 42);
            if (adapter.getSelection() != 0) throw new AssertionError("Reverse menu swipe did not move one row");
        }
        for (int i = 0; i < adapter.getItemCount(); i++) {
            if ("Display position".equals(selectedMenuText(rows, adapter))) {
                press(KeyEvent.KEYCODE_DPAD_CENTER);
                return;
            }
            press(KeyEvent.KEYCODE_DPAD_DOWN);
        }
        throw new AssertionError("Display position was missing from the original menu");
    }

    private String selectedMenuText(RecyclerView rows, AdapterMenuOverflow adapter) {
        AtomicReference<String> label = new AtomicReference<>();
        runOnMainSync(() -> {
            RecyclerView.ViewHolder holder = rows.findViewHolderForAdapterPosition(adapter.getSelection());
            if (holder != null && holder.itemView.isSelected()) {
                TextView title = holder.itemView.findViewById(R.id.gridTitle);
                TextView value = holder.itemView.findViewById(R.id.menuValue);
                label.set(title.getText().toString() + (value != null && value.isShown() ? "\n" + value.getText() : ""));
            }
        });
        return label.get();
    }

    private void menuSwipe(View rows, int start, int end) {
        long down = SystemClock.uptimeMillis();
        for (int i = 0; i < 3; i++) {
            int action = i == 0 ? MotionEvent.ACTION_DOWN : i == 1 ? MotionEvent.ACTION_MOVE : MotionEvent.ACTION_UP;
            float y = start + (end - start) * i / 2f;
            runOnMainSync(() -> {
                MotionEvent event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, 64f, y, 0);
                event.setSource(InputDevice.SOURCE_TOUCHPAD);
                rows.dispatchTouchEvent(event);
                event.recycle();
            });
            SystemClock.sleep(35);
        }
        SystemClock.sleep(90);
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
            int margin = Math.round(32 * density);
            size[0] = page.getWidth();
            size[1] = hud.getWidth() - insets.left - insets.right;
            size[2] = page.getHeight();
            size[3] = height - hud.getResources().getDimensionPixelSize(R.dimen.browser_bar_height) - 2 * margin;
        });
        if (size[0] != size[1] || size[2] != size[3]) {
            throw new AssertionError("Unexpected browser size " + java.util.Arrays.toString(size));
        }
        browserSize = size[0] + "×" + size[2] + " px";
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
        try (java.io.InputStream wav = getContext().getAssets().open("jfk.wav");
             java.io.ByteArrayOutputStream data = new java.io.ByteArrayOutputStream()) {
            byte[] buffer = new byte[8_192];
            int count;
            while ((count = wav.read(buffer)) != -1) data.write(buffer, 0, count);
            java.nio.ByteBuffer bytes = java.nio.ByteBuffer.wrap(data.toByteArray())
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

    private void verifyTimingSettings(Activity activity, SharedPreferences prefs) throws Exception {
        runOnMainSync(() -> prefs.edit().remove("glasses_voice_timeout_seconds")
                .remove("glasses_screen_awake_seconds").remove("sp_screenOn").apply());
        chooseMenuAction(activity, "Timing settings");
        chooseOpenMenuAction(activity, "Voice search timeout\n10 seconds");
        chooseOpenMenuAction(activity, "15 seconds");
        assertEquals("saved voice timeout", "15", String.valueOf(prefs.getInt("glasses_voice_timeout_seconds", 0)));

        chooseMenuAction(activity, "Timing settings");
        chooseOpenMenuAction(activity, "Screen timeout\nDevice default");
        chooseOpenMenuAction(activity, "5 seconds");
        assertEquals("saved display duration", "5", String.valueOf(prefs.getInt("glasses_screen_awake_seconds", 0)));
        assertScreenAwake(activity, true, "after choosing the screen duration");
        SystemClock.sleep(5_500);
        assertScreenAwake(activity, false, "after the chosen idle time elapsed");
        android.graphics.Bitmap screen = getUiAutomation().takeScreenshot();
        if (screen == null) throw new AssertionError("Could not capture the idle display");
        try {
            // Skip system indicators and sample the display across the idle window.
            for (int y = 50; y < screen.getHeight() - 50; y += 17) {
                for (int x = 8; x < screen.getWidth(); x += 17) {
                    if (screen.getPixel(x, y) != android.graphics.Color.BLACK) {
                        throw new AssertionError("The display was still lit after five seconds at " + x + ", " + y);
                    }
                }
            }
        } finally {
            screen.recycle();
        }
        press(KeyEvent.KEYCODE_BACK);
        assertScreenAwake(activity, true, "after waking with a key");
        if (activity.isFinishing()) throw new AssertionError("The wake key reached the underlying browser");
        SystemClock.sleep(5_500);
        assertScreenAwake(activity, false, "after timing out again");
        clickPointer(null, 240, 320, false);
        assertScreenAwake(activity, true, "after waking with a tap");

        chooseMenuAction(activity, "Timing settings");
        chooseOpenMenuAction(activity, "Screen timeout\n5 seconds");
        RecyclerView options = originalMenu(activity);
        assertEquals("restored screen selection", "5 seconds",
                selectedMenuText(options, (AdapterMenuOverflow) options.getAdapter()));
        chooseOpenMenuAction(activity, "1 minute");
        assertEquals("saved one-minute timeout", "60", String.valueOf(prefs.getInt("glasses_screen_awake_seconds", 0)));
        chooseMenuAction(activity, "Timing settings");
        chooseOpenMenuAction(activity, "Screen timeout\n1 minute");
        chooseOpenMenuAction(activity, "Keep awake");
        SystemClock.sleep(5_500);
        assertScreenAwake(activity, true, "with Keep awake selected");
        chooseMenuAction(activity, "Timing settings");
        chooseOpenMenuAction(activity, "Screen timeout\nKeep awake");
        for (int i = 0; i < 8; i++) press(KeyEvent.KEYCODE_DPAD_UP);
        chooseOpenMenuAction(activity, "Device default");
        assertScreenAwake(activity, false, "with the device default");
    }

    private void assertScreenAwake(Activity activity, boolean expected, String stage) {
        AtomicReference<Boolean> held = new AtomicReference<>();
        runOnMainSync(() -> held.set(
                (activity.getWindow().getAttributes().flags & WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) != 0));
        if (held.get() != expected) throw new AssertionError("Unexpected screen hold " + stage);
    }

    private void verifyWebsiteDictation(Activity activity, NinjaWebView web) throws Exception {
        runOnMainSync(() -> web.loadDataWithBaseURL("https://dictation.test/", """
                <!doctype html><meta name=viewport content="width=device-width, initial-scale=1">
                <body style="background:black;color:white;font:18px sans-serif">
                <form onsubmit="document.body.dataset.submitted='yes';return false">
                <label for=message>Message</label><br>
                <textarea id=message style="width:92%;height:65px">Note: </textarea><br>
                <label for=other>Another field</label><br><input id=other>
                </form>
                """, "text/html", "UTF-8", null));
        SystemClock.sleep(800);
        runOnMainSync(web::requestFocus);
        assertEquals("dictation fixture focused", "\"message\"", evaluate(web,
                "(() => { document.getElementById('message').focus(); return document.activeElement.id; })()"));
        for (int attempt = 0; attempt < 20; attempt++) {
            java.util.concurrent.atomic.AtomicBoolean opened = new java.util.concurrent.atomic.AtomicBoolean();
            runOnMainSync(() -> opened.set(web.openGlassesEditor()));
            if (opened.get()) break;
            SystemClock.sleep(100);
        }
        assertKeyboard(activity);
        evaluate(web, "message.setSelectionRange(message.value.length, message.value.length)");
        press(KeyEvent.KEYCODE_DPAD_LEFT);
        saveScreenshot("rokid_website_dictation.png");
        useSpeechFixture(activity, speechSamples());
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        if (voiceDialog(activity) == null) throw new AssertionError("Website keyboard microphone did not start");
        awaitModelDownload(activity);
        websiteDecodeMs = awaitVoiceResult(activity);
        String words = evaluate(web, "message.value");
        if (!words.startsWith("\"Note: ") || !words.toLowerCase(java.util.Locale.ROOT).contains("fellow america")) {
            throw new AssertionError("Website dictation did not insert at the caret: " + words);
        }
        assertEquals("dictation stays in the original field", "\"\"", evaluate(web, "other.value"));
        assertEquals("dictation doesn't submit a form", "null", evaluate(web, "document.body.dataset.submitted"));
        assertKeyboard(activity);
        runOnMainSync(() -> ((BrowserActivity) activity).closeGlassesKeyboard());
    }

    private void verifyVoiceSearch(Activity activity, NinjaWebView web) throws Exception {
        String beforeRecording = currentUrl(web);
        useSpeechFixture(activity, new short[0]);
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
        assertScreenAwake(activity, true, "while listening");
        awaitVoiceDialogFocus(activity);
        press(KeyEvent.KEYCODE_BACK);
        awaitVoiceCancellation(activity);
        assertScreenAwake(activity, false, "after canceling voice search");
        assertEquals("canceled microphone did not navigate", beforeRecording, currentUrl(web));
        runOnMainSync(() -> ((BrowserActivity) activity).hideSearch());
        waitForIdleSync();

        // Provide quiet PCM at the microphone read boundary and exercise the toolbar's normal search flow.
        short[] quietSpeech = speechSamples();
        for (int i = 0; i < quietSpeech.length; i++) quietSpeech[i] /= 96;
        // Start after the default 10 seconds but before the selected 15 seconds.
        int silenceSamples = 168_000;
        short[] delayedSpeech = new short[silenceSamples + quietSpeech.length];
        System.arraycopy(quietSpeech, 0, delayedSpeech, silenceSamples, quietSpeech.length);
        submitVoiceSearch(activity, web, delayedSpeech);
        assertScreenAwake(activity, false, "after submitting voice search");
    }

    private void submitVoiceSearch(Activity activity, NinjaWebView web, short[] speech) throws Exception {
        String beforeRecording = currentUrl(web);
        useSpeechFixture(activity, speech);
        runOnMainSync(() -> activity.findViewById(R.id.rokid_omnibox_mic).performClick());
        if (voiceDialog(activity) == null) throw new AssertionError("Toolbar microphone did not start");
        searchDecodeMs = awaitVoiceResult(activity);
        assertKeyboard(activity);
        assertScreenAwake(activity, true, "while reviewing the transcript");
        assertEquals("dictation waits for Go", beforeRecording, currentUrl(web));
        String query = addressText(activity);
        if (!query.toLowerCase(java.util.Locale.ROOT).contains("fellow america")) {
            throw new AssertionError("Voice input recognized unexpected words: " + query);
        }
        pressAddressGo();
        assertSearchResults(web, query, Uri.parse(BrowserUnit.queryWrapper(activity, query)));
    }

    private void awaitVoiceDialogFocus(Activity activity) throws Exception {
        for (int attempt = 0; attempt < 80; attempt++) {
            var dialog = (android.app.Dialog) voiceDialog(activity);
            if (dialog != null) {
                var focused = new java.util.concurrent.atomic.AtomicBoolean();
                runOnMainSync(() -> focused.set(dialog.getWindow().getDecorView().hasWindowFocus()));
                if (focused.get()) return;
            }
            SystemClock.sleep(50);
        }
        throw new AssertionError("The microphone dialog did not receive focus");
    }

    private void awaitModelDownload(Activity activity) throws Exception {
        String failure = activity.getString(R.string.rokid_model_download_error);
        String preparing = activity.getString(R.string.rokid_voice_preparing);
        String verifying = activity.getString(R.string.rokid_model_verifying);
        boolean captured = false;
        for (int attempt = 0; attempt < 2400; attempt++) {
            var dialog = (android.app.Dialog) voiceDialog(activity);
            if (dialog == null) throw new AssertionError("Microphone closed during model setup");
            AtomicReference<String> message = new AtomicReference<>();
            java.util.concurrent.atomic.AtomicInteger percent = new java.util.concurrent.atomic.AtomicInteger(-1);
            runOnMainSync(() -> {
                TextView text = dialog.findViewById(android.R.id.message);
                if (text != null) message.set(text.getText().toString());
                android.widget.ProgressBar bar = dialog.findViewById(R.id.rokid_model_download_bar);
                if (bar != null && bar.isShown()) percent.set(bar.getProgress());
            });
            String current = message.get();
            if (failure.equals(current)) throw new AssertionError(current);
            if (percent.get() >= 10 && percent.get() < 95 && !captured) {
                saveScreenshot("rokid_model_download.png");
                captured = true;
            }
            if (current != null && percent.get() < 0 && !preparing.equals(current) && !verifying.equals(current)) return;
            SystemClock.sleep(250);
        }
        throw new AssertionError("Whisper model download timed out");
    }

    private void awaitVoiceCancellation(Activity activity) throws Exception {
        for (int attempt = 0; attempt < 40 && voiceDialog(activity) != null; attempt++) SystemClock.sleep(50);
        if (voiceDialog(activity) != null) throw new AssertionError("The microphone dialog did not cancel");
    }

    private void useSpeechFixture(Activity activity, short[] speech) throws Exception {
        java.lang.reflect.Field recorderField = BrowserActivity.class.getDeclaredField("voiceSearch");
        recorderField.setAccessible(true);
        OfflineVoiceSearch fixture = SpeechFixture.createRecorder(activity, speech);
        AtomicReference<IllegalAccessException> error = new AtomicReference<>();
        runOnMainSync(() -> {
            try {
                OfflineVoiceSearch recorder = (OfflineVoiceSearch) recorderField.get(activity);
                recorderField.set(activity, fixture);
                recorder.close();
            } catch (IllegalAccessException failure) {
                fixture.close();
                error.set(failure);
            }
        });
        if (error.get() != null) throw error.get();
    }

    private long awaitVoiceResult(Activity activity) throws Exception {
        long transcribingSince = 0;
        String processing = activity.getString(R.string.rokid_voice_processing);
        for (int attempt = 0; attempt < 480; attempt++) {
            var dialog = (android.app.Dialog) voiceDialog(activity);
            if (dialog == null) {
                waitForIdleSync();
                if (transcribingSince == 0) throw new AssertionError("Voice input ended before transcription started");
                return SystemClock.elapsedRealtime() - transcribingSince;
            }
            if (transcribingSince == 0) {
                var message = new AtomicReference<CharSequence>();
                runOnMainSync(() -> {
                    TextView text = dialog.findViewById(android.R.id.message);
                    if (text != null) message.set(text.getText());
                });
                if (processing.contentEquals(message.get() == null ? "" : message.get())) {
                    transcribingSince = SystemClock.elapsedRealtime();
                }
            }
            SystemClock.sleep(250);
        }
        throw new AssertionError("Voice transcription timed out");
    }

    private void assertGoogleResults(NinjaWebView web, String query) {
        assertSearchResults(web, query, Uri.parse(BrowserUnit.googleSearchUrl(query)));
    }

    private void assertSearchResults(NinjaWebView web, String query, Uri expected) {
        String parameter = expected.getQueryParameter("query") == null ? "q" : "query";
        Uri target = Uri.EMPTY;
        for (int i = 0; i < 20; i++) {
            SystemClock.sleep(250);
            target = Uri.parse(currentUrl(web));
            if (expected.getHost().equals(target.getHost()) && expected.getPath().equals(target.getPath())
                    && query.equals(target.getQueryParameter(parameter))) break;
        }
        assertEquals("search opens selected engine", expected.getHost(), target.getHost());
        assertEquals("opens results path", expected.getPath(), target.getPath());
        assertEquals("search reaches engine unchanged", query, target.getQueryParameter(parameter));
    }

    // A callback queued on the old document can be dropped during a navigation.
    private boolean finishedLoading(NinjaWebView web) {
        AtomicReference<Boolean> ready = new AtomicReference<>(false);
        runOnMainSync(() -> ready.set(web.getProgress() == 100));
        return ready.get();
    }

    private String currentUrl(NinjaWebView web) {
        AtomicReference<String> value = new AtomicReference<>("");
        runOnMainSync(() -> value.set(web.getUrl() == null ? "" : web.getUrl()));
        return value.get();
    }

    private void verifyGlassesMouse(Activity activity, NinjaWebView web) throws Exception {
        loadMousePage(web);
        View mouse = activity.findViewById(R.id.rokid_omnibox_mouse);
        runOnMainSync(mouse::performClick);
        assertToolbarSelection(activity, R.id.rokid_omnibox_mouse);
        assertEquals("mouse mode button", activity.getString(R.string.rokid_mouse_off),
                mouse.getContentDescription().toString());
        saveScreenshot("rokid_mouse_mode.png");
        touchpadGesture(activity, 120, 120);
        SystemClock.sleep(android.view.ViewConfiguration.getDoubleTapTimeout() + 120);
        assertEquals("one touchpad tap clicks the centered page target", "\"1\"", evaluate(web, "target.dataset.taps"));

        runOnMainSync(() -> {
            long up = SystemClock.uptimeMillis();
            long down = up - android.view.ViewConfiguration.getLongPressTimeout() - 20;
            dispatchTouchpad(activity, down, down, MotionEvent.ACTION_DOWN, 120);
            dispatchTouchpad(activity, down, up, MotionEvent.ACTION_UP, 120);
        });
        assertEquals("holding the touchpad does not click", "\"1\"", evaluate(web, "target.dataset.taps"));
        verticalTouchpadSwipe(activity, 100, 360);
        assertEquals("one swipe scrolls down once", "true", evaluate(web, "Math.abs(scrollY - innerHeight / 2) < 1"));
        verticalTouchpadSwipe(activity, 360, 100);
        assertEquals("one swipe scrolls up", "0", evaluate(web, "scrollY"));
        assertEquals("swipes do not click", "\"1\"", evaluate(web, "target.dataset.taps"));

        press(KeyEvent.KEYCODE_BACK);
        assertEquals("Back exits mouse mode", activity.getString(R.string.rokid_mouse_on),
                mouse.getContentDescription().toString());
        runOnMainSync(mouse::performClick);
        runOnMainSync(() -> {
            long now = SystemClock.uptimeMillis();
            dispatchCenterClick(activity, now);
            dispatchCenterClick(activity, now + 100);
        });
        assertToolbarSelection(activity, R.id.appBar);
        assertEquals("double-click from a button does not click the site", "\"1\"", evaluate(web, "target.dataset.taps"));
    }

    private void dispatchCenterClick(Activity activity, long time) {
        activity.dispatchKeyEvent(new KeyEvent(time, time, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER, 0));
        activity.dispatchKeyEvent(new KeyEvent(time, time + 25, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_CENTER, 0));
    }

    private void loadMousePage(NinjaWebView web) {
        runOnMainSync(() -> web.loadDataWithBaseURL("https://mouse.test/", """
                <!doctype html><meta name=viewport content="width=device-width, initial-scale=1">
                <body style="margin:0;background:black;height:2000px">
                <button id=target style="position:fixed;left:50%;top:50%;transform:translate(-50%,-50%);width:150px;height:80px"
                    onclick="this.dataset.taps=Number(this.dataset.taps||0)+1">Click target</button>
                """, "text/html", "UTF-8", null));
        SystemClock.sleep(750);
    }

    private void verifyMouseWhileTyping(Activity activity, NinjaWebView web, boolean fullScreen) throws Exception {
        runOnMainSync(() -> web.loadDataWithBaseURL("https://mouse.test/typing", """
                <!doctype html><meta name=viewport content="width=device-width, initial-scale=1">
                <body style="margin:0;background:black;color:white;font:18px sans-serif">
                <div style="position:fixed;left:50%;top:50%;transform:translate(-50%,-50%)">
                <label for=message>Message</label><br><input id=message style="width:180px;height:40px">
                </div></body>
                """, "text/html", "UTF-8", null));
        SystemClock.sleep(750);
        var pointer = mousePointer(activity);
        int button = fullScreen ? R.id.rokid_omnibox_full_screen : R.id.rokid_omnibox_mouse;
        runOnMainSync(() -> activity.findViewById(button).performClick());
        assertPointerAttached(pointer, true);
        touchpadGesture(activity, 120, 120);
        assertKeyboard(activity);
        assertPointerAttached(pointer, false);
        typeA();
        assertEquals("keyboard still types into the clicked field", "\"a\"", evaluate(web, "message.value"));
        if (fullScreen) saveScreenshot("rokid_mouse_keyboard.png");
        // Website fields also have Mic after Go. Select Tools, then .co. and keep typing.
        press(KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_LEFT,
                KeyEvent.KEYCODE_DPAD_CENTER);
        press(KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_RIGHT,
                KeyEvent.KEYCODE_DPAD_CENTER);
        assertEquals("website suffix includes the trailing dot", "\"a.co.\"", evaluate(web, "message.value"));
        press(KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_DPAD_CENTER);
        assertEquals("typing continues after the suffix", "\"a.co.u\"", evaluate(web, "message.value"));
        press(KeyEvent.KEYCODE_BACK);
        assertPointerAttached(pointer, true);
        press(KeyEvent.KEYCODE_BACK);
        assertPointerAttached(pointer, false);
    }

    private android.graphics.drawable.Drawable mousePointer(Activity activity) throws ReflectiveOperationException {
        var mouseField = BrowserActivity.class.getDeclaredField("glassesMouse");
        mouseField.setAccessible(true);
        var pointerField = mouseField.getType().getDeclaredField("cursor");
        pointerField.setAccessible(true);
        return (android.graphics.drawable.Drawable) pointerField.get(mouseField.get(activity));
    }

    private void assertPointerAttached(android.graphics.drawable.Drawable pointer, boolean expected) {
        var attached = new java.util.concurrent.atomic.AtomicBoolean();
        runOnMainSync(() -> attached.set(pointer.getCallback() != null));
        if (attached.get() != expected) {
            throw new AssertionError("Expected the mouse pointer to be " + (expected ? "visible" : "hidden"));
        }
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
        // Dispatch a single recorded gesture together so a busy renderer cannot
        // turn the short swipe into a long press between instrumentation calls.
        runOnMainSync(() -> {
            long up = SystemClock.uptimeMillis();
            long down = up - (fromX == toX ? 25 : 60);
            dispatchTouchpad(activity, down, down, MotionEvent.ACTION_DOWN, fromX);
            if (fromX != toX) {
                dispatchTouchpad(activity, down, down + 35, MotionEvent.ACTION_MOVE, (fromX + toX) / 2f);
            }
            dispatchTouchpad(activity, down, up, MotionEvent.ACTION_UP, toX);
        });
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
                """.replace("%s", id));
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

    private void assertEquals(String label, Object expected, Object actual) {
        if (!java.util.Objects.equals(expected, actual)) {
            throw new AssertionError(label + " expected " + expected + " but got " + actual);
        }
    }
}
