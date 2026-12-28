package de.baumann.browser.view;

import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import de.baumann.browser.activity.BrowserActivity;

import static android.content.ContentValues.TAG;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.util.Log;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.webkit.CookieManager;
import android.webkit.WebBackForwardList;
import android.webkit.WebHistoryItem;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.preference.PreferenceManager;
import androidx.webkit.WebSettingsCompat;
import androidx.webkit.WebMessageCompat;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import de.baumann.browser.R;
import de.baumann.browser.browser.AlbumController;
import de.baumann.browser.browser.BrowserController;
import de.baumann.browser.browser.ProfileList;
import de.baumann.browser.browser.NinjaDownloadListener;
import de.baumann.browser.browser.NinjaWebChromeClient;
import de.baumann.browser.browser.NinjaWebViewClient;
import de.baumann.browser.browser.WebAppInterface;
import de.baumann.browser.database.FaviconHelper;
import de.baumann.browser.database.Record;
import de.baumann.browser.database.RecordAction;
import de.baumann.browser.unit.BrowserUnit;
import de.baumann.browser.unit.HelperUtils;
import de.baumann.browser.unit.TrackingUtils;

public class NinjaWebView extends WebView implements AlbumController {
    public static final String TRANSPARENT = "glasses_transparent";
    public static final String PAGE_ZOOM = "glasses_page_zoom";
    public static final String DEFAULT_DESKTOP_PREF = "profileStandard_desktop";

    private String profile = "profileStandard";
    private static SharedPreferences sp;
    private static BrowserController browserController;

    private Context context;
    private NinjaWebViewClient webViewClient;
    private NinjaWebChromeClient webChromeClient;
    private NinjaDownloadListener downloadListener;
    private ProfileList profileList;
    private boolean desktopView;
    private boolean transparent;
    private androidx.webkit.ScriptHandler transparentScript;
    private AdapterTabs adapterTabRecycling;
    private AlbumController predecessor;

    private Bitmap favicon;
    private String currentAlbumTitle = "";
    private String currentAlbumUrl = "";
    private boolean foreground;
    private boolean needsReload;
    private int documentGeneration;
    private float fitScale = 1f;

    public void markForReload() { needsReload = true; }
    public boolean needsReload() { return needsReload; }

    public void disposeLostRenderer() {
        documentGeneration++;
        foreground = false;
        super.destroy();
    }
    private boolean isDocumentStartScriptAdded;

    public boolean fingerPrintProtection;
    public boolean history;
    public boolean adBlock;
    public boolean javaScript;
    public boolean saveData;
    public boolean camera;
    public boolean micro;
    public boolean location;
    private boolean isProtectionSetup;

    private boolean isFastScrollDragging;
    private int cachedMaxOffset;

    public NinjaWebView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public NinjaWebView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    public NinjaWebView(Context context) {
        super(context);
        sp = PreferenceManager.getDefaultSharedPreferences(context);
        String currentProfile = sp.getString("profile", "profileStandard");
        this.context = context;
        this.foreground = false;
        this.fingerPrintProtection = sp.getBoolean(currentProfile + "_fingerPrintProtection", false);
        this.history = sp.getBoolean(currentProfile + "_saveHistory", true);
        this.adBlock = sp.getBoolean(currentProfile + "_adBlock", true);
        this.javaScript = sp.getBoolean(currentProfile + "_javascript", true);
        this.saveData = sp.getBoolean(currentProfile + "_saveData", true);
        this.camera = sp.getBoolean(currentProfile + "_camera", false);
        this.micro = sp.getBoolean(currentProfile + "_microphone", false);
        this.location = sp.getBoolean(currentProfile + "_location", false);

        this.profileList = new ProfileList(this.context);
        this.webViewClient = new NinjaWebViewClient(this);
        this.webChromeClient = new NinjaWebChromeClient(this);
        this.downloadListener = new NinjaDownloadListener(this);

        initWebView();
    }

    private synchronized void initWebView() {
        setBackgroundColor(android.graphics.Color.BLACK);
        setDefaultFocusHighlightEnabled(false);
        setWebViewClient(webViewClient);
        setWebChromeClient(webChromeClient);
        setDownloadListener(downloadListener);
        if (context instanceof BrowserActivity activity
                && WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
            // One-way, no page data or native commands. A message can only renew
            // the visible tab's short display hold.
            String signal = java.util.UUID.randomUUID().toString();
            String videoSignal = signal + ":video";
            playbackEvents = PLAYBACK_EVENTS.replace("__SIGNAL__", signal);
            WebViewCompat.addWebMessageListener(this, "lensPlayback", Collections.singleton("*"),
                    (view, message, origin, mainFrame, reply) -> {
                        if (message.getType() != WebMessageCompat.TYPE_STRING) return;
                        String data = message.getData();
                        if (signal.equals(data) || videoSignal.equals(data)) {
                            activity.onMediaProgress(this, videoSignal.equals(data));
                        }
                    });
            if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                WebViewCompat.addDocumentStartJavaScript(this, playbackEvents, Collections.singleton("*"));
                playbackEvents = null;
            }
        }
    }

    // Capture non-bubbling media events, including players added after page load.
    // Only advancing playback renews the timeout. A stalled player cannot pin it.
    private String playbackEvents;
    private static final String PLAYBACK_EVENTS = """
            (() => {
              const channel = window.lensPlayback;
              if (!channel || channel.listening) return;
              channel.listening = true;
              const send = channel.postMessage.bind(channel);
              let lastAudio = -Infinity, lastVideo = -Infinity;
              const report = event => {
                const media = event.target;
                if (!event.isTrusted || !(media instanceof HTMLMediaElement) ||
                    media.paused || media.ended || media.seeking || media.readyState < 2 ||
                    (!media.matches('video') && (media.muted || media.volume === 0))) return;
                const now = performance.now();
                const rect = media.videoWidth && media.getBoundingClientRect();
                const video = rect && rect.width > 0 && rect.height > 0 && rect.bottom > 0 &&
                    rect.right > 0 && rect.top < innerHeight && rect.left < innerWidth &&
                    getComputedStyle(media).visibility === 'visible';
                if (now - (video ? lastVideo : lastAudio) < 500) return;
                if (video) lastVideo = now;
                else lastAudio = now;
                send(video ? '__SIGNAL__:video' : '__SIGNAL__');
              };
              document.addEventListener('playing', report, true);
              document.addEventListener('timeupdate', report, true);
            })()
            """;

    public void installLegacyPlaybackEvents() {
        // The glasses ship WebView 95, before document-start injection.
        if (playbackEvents != null && getSettings().getJavaScriptEnabled()) {
            evaluateJavascript(playbackEvents, null);
        }
    }

    @SuppressLint({"SetJavaScriptEnabled", "JavascriptInterface"})
    public synchronized void initPreferences(String url) {

        // Rokid immediately reclaims a waived renderer when the last visible tab detaches.
        setRendererPriorityPolicy(RENDERER_PRIORITY_IMPORTANT, false);
        // Der DRM-Workaround wird einmalig eingerichtet und bleibt immer aktiv
        if (!isProtectionSetup) {
            TrackingUtils.DrmWorkaround.setup(this);
            isProtectionSetup = true;
        }

        WebSettings webSettings = getSettings();
        webSettings.setDefaultTextEncodingName("utf-8");
        webSettings.setSafeBrowsingEnabled(true);
        webSettings.setSupportZoom(true);
        webSettings.setBuiltInZoomControls(true);
        webSettings.setDisplayZoomControls(false);
        webSettings.setSupportMultipleWindows(true);
        webSettings.setAllowFileAccess(true);
        webSettings.setTextZoom(Integer.parseInt(Objects.requireNonNull(sp.getString("sp_fontSize", "100"))));
        webSettings.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);

        initScrollbars();

        profile = sp.getString("profile", "profileStandard");

        if (profileList.isWhite(url)) {
            profile = HelperUtils.domain(url);
        }

        boolean dark = sp.getBoolean(profile + "_night", true);
        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
            WebSettingsCompat.setAlgorithmicDarkeningAllowed(webSettings, dark);
        } else if (android.os.Build.VERSION.SDK_INT < 33) {
            // The glasses ship with Android 12 and an older WebView.
            webSettings.setForceDark(dark ? WebSettings.FORCE_DARK_ON : WebSettings.FORCE_DARK_OFF);
        }

        configureUserAgentAndViewport(webSettings, sp.getBoolean(DEFAULT_DESKTOP_PREF, false));

        webSettings.setDomStorageEnabled(sp.getBoolean(profile + "_dom", true));
        webSettings.setMediaPlaybackRequiresUserGesture(sp.getBoolean(profile + "_saveData", true));
        webSettings.setBlockNetworkImage(!sp.getBoolean(profile + "_images", true));
        webSettings.setGeolocationEnabled(sp.getBoolean(profile + "_location", false));
        webSettings.setJavaScriptEnabled(sp.getBoolean(profile + "_javascript", true));
        if (transparent != sp.getBoolean(TRANSPARENT, false)) applyTransparency();
        webSettings.setJavaScriptCanOpenWindowsAutomatically(sp.getBoolean(profile + "_javascriptPopUp", false));

        fingerPrintProtection = sp.getBoolean(profile + "_fingerPrintProtection", false);
        history = sp.getBoolean(profile + "_saveHistory", true);
        adBlock = sp.getBoolean(profile + "_adBlock", true);
        javaScript = sp.getBoolean(profile + "_javascript", true);
        saveData = sp.getBoolean(profile + "_saveData", true);
        camera = sp.getBoolean(profile + "_camera", false);
        micro = sp.getBoolean(profile + "_microphone", false);
        location = sp.getBoolean(profile + "_location", false);

        try {
            CookieManager manager = CookieManager.getInstance();
            if (foreground) manager.setAcceptCookie(sp.getBoolean(profile + "_cookies", true));
            manager.setAcceptThirdPartyCookies(this, sp.getBoolean(profile + "_cookiesThirdParty", false));
        } catch (Exception e) {
            Log.i(TAG, "Error loading cookies: " + e);
        }

        this.addJavascriptInterface(new WebAppInterface(context), "AndroidInterface");
        TrackingUtils.FingerprintProtector.updateWebViewProtection(this, fingerPrintProtection);
    }


    private void initScrollbars() {
        setVerticalScrollBarEnabled(true);
        setHorizontalScrollBarEnabled(true);
        setScrollBarStyle(View.SCROLLBARS_INSIDE_OVERLAY);
        setScrollbarFadingEnabled(true);
        setScrollBarFadeDuration(300);

        float density = getResources().getDisplayMetrics().density;
        setScrollBarSize((int) (8 * density)); // 5dp Balken + 3dp Abstand = 8dp

        Drawable vThumb = ContextCompat.getDrawable(getContext(), R.drawable.bg_fastscroll_thumb);
        Drawable hThumb = ContextCompat.getDrawable(getContext(), R.drawable.bg_fastscroll_thumb);
        setVerticalScrollbarThumbDrawable(vThumb);
        setHorizontalScrollbarThumbDrawable(hThumb);
    }

    public void refreshDefaultWebsiteView() {
        // Reapply the active site's settings when returning from Settings or another tab.
        String url = getUrl();
        if (url != null && !needsReload && desktopView == sp.getBoolean(DEFAULT_DESKTOP_PREF, false)) {
            initPreferences(url);
        }
        // The menu sets the default for the current page and all other tabs.
        // Legacy per-site profiles can still customize content and privacy.
        if (transparent != sp.getBoolean(TRANSPARENT, false)) applyTransparency();
        if (getUrl() != null && desktopView != sp.getBoolean(DEFAULT_DESKTOP_PREF, false)) {
            reload();
        } else {
            getSettings().setTextZoom(Integer.parseInt(sp.getString("sp_fontSize", "100")));
            applyPageZoom();
        }
    }

    private void configureUserAgentAndViewport(WebSettings webSettings, boolean desktop) {
        String defaultAgent = WebSettings.getDefaultUserAgent(context);

        // Echte Major-Version aus dem System-WebView auslesen (z.B. "142"), Fallback auf "140"
        String chromeMajor = "140";
        Matcher matcher = Pattern.compile("Chrome/(\\d+)").matcher(defaultAgent);
        if (matcher.find()) {
            chromeMajor = matcher.group(1);
        }

        // Vereinheitlichter Standard-UA mit aktueller Major-Version (ohne Gerätemodell & ohne "; wv")
        String mobileUserAgent = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/" + chromeMajor + ".0.0.0 Mobile Safari/537.36";
        String desktopUserAgent = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/" + chromeMajor + ".0.0.0 Safari/537.36";

        desktopView = desktop;
        String userAgent = desktop ? desktopUserAgent : mobileUserAgent;
        if (!userAgent.equals(webSettings.getUserAgentString())) webSettings.setUserAgentString(userAgent);
        // Use the measured HUD viewport even on sites with no viewport tag.
        // Chromium's 980px overview would otherwise cancel manual zoom.
        webSettings.setUseWideViewPort(false);
        webSettings.setLoadWithOverviewMode(false);
        applyPageZoom();
    }

    // Unlit pixels are see-through in the lens. Use a removable stylesheet
    // so late content follows the same rules and toggling preserves forms.
    private static final String TRANSPARENT_STYLE = """
            (() => {
              if (document.__lensSheet) return;
              const sheet = new CSSStyleSheet();
              sheet.replaceSync(`
                /* Let WebView keep its normal darkening of dark SVG artwork. */
                :root { background: black !important }
                :root body, :root body *, :root body *::before, :root body *::after {
                  background-color: transparent !important;
                  color: white !important;
                  text-shadow: none !important;
                  box-shadow: none !important;
                }
                :root body :is(dialog,[role=dialog],[role=alertdialog],[aria-modal=true],[role=menu],select,option,[data-lens-bar]) { background-color: black !important }
                :root body :is(input,textarea,select) { outline: 1px solid #aaa !important }
                :root body :focus { outline: 2px solid white !important }
                :root body a { text-decoration: underline !important }
                :root body [data-lens-gradient] { background-image: none !important }
              `);
              document.adoptedStyleSheets = [...document.adoptedStyleSheets, sheet];
              document.__lensSheet = sheet;
              // A comment count can sit inside a button painted with an SVG.
              // Only remove gradients without artwork, even on text controls.
              const styleBackgrounds = nodes => {
                if (document.__lensSheet !== sheet || !document.body) return;
                const gradients = [];
                const bars = [];
                for (let i = 0; i < Math.min(nodes.length, 3000); i++) {
                  const node = nodes[i];
                  const style = getComputedStyle(node);
                  const image = style.backgroundImage;
                  if (image.includes('gradient(') && !image.includes('url(')) gradients.push(node);
                  // Tall consent panels also need to shield their text from the article below.
                  if ((style.position === 'sticky' || style.position === 'fixed') &&
                      style.pointerEvents !== 'none' && node.querySelector('button,a,[role=button],input,select') &&
                      (style.position === 'fixed' || node.offsetHeight <= innerHeight / 3)) {
                    bars.push(node);
                  }
                }
                gradients.forEach(node => node.setAttribute('data-lens-gradient', ''));
                bars.forEach(node => node.setAttribute('data-lens-bar', ''));
              };
              const start = () => {
                if (document.__lensSheet !== sheet || !document.body) return;
                styleBackgrounds(document.body.getElementsByTagName('*'));
                const observer = new MutationObserver(records => {
                  const controls = new Set();
                  const selector = 'a,button,input,select,textarea,[role=button]';
                  const includeControl = control => {
                    // Dialogs often arrive after initial paint, sometimes one child at a time.
                    for (let node = control; node && node !== document.body && !controls.has(node); node = node.parentElement) {
                      controls.add(node);
                    }
                  };
                  for (const record of records) for (const node of record.addedNodes) {
                    if (node.nodeType !== 1) continue;
                    if (node.matches(selector)) includeControl(node);
                    node.querySelectorAll(selector).forEach(includeControl);
                  }
                  styleBackgrounds([...controls]);
                });
                observer.observe(document.body, {childList: true, subtree: true});
                document.__lensObserver = observer;
              };
              if (document.readyState === 'loading') {
                document.addEventListener('DOMContentLoaded', start, {once: true});
              } else start();
            })()
            """;

    public void applyTransparency() {
        transparent = sp.getBoolean(TRANSPARENT, false);
        if (transparent && transparentScript == null
                && WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            transparentScript = WebViewCompat.addDocumentStartJavaScript(this,
                    "if (window === top) " + TRANSPARENT_STYLE, Collections.singleton("*"));
        } else if (!transparent && transparentScript != null) {
            transparentScript.remove();
            transparentScript = null;
        }
        if (!getSettings().getJavaScriptEnabled()) return;
        evaluateJavascript(transparent ? TRANSPARENT_STYLE : """
                if (document.__lensSheet) {
                  document.adoptedStyleSheets = document.adoptedStyleSheets.filter(s => s !== document.__lensSheet);
                  delete document.__lensSheet;
                  document.__lensObserver?.disconnect();
                  delete document.__lensObserver;
                  document.querySelectorAll('[data-lens-gradient]').forEach(node => node.removeAttribute('data-lens-gradient'));
                  document.querySelectorAll('[data-lens-bar]').forEach(node => node.removeAttribute('data-lens-bar'));
                }
                """, null);
    }

    public int pageZoom() {
        return sp.getInt(PAGE_ZOOM, 100);
    }

    public void setPageZoom(int percent) {
        sp.edit().putInt(PAGE_ZOOM, percent).apply();
        resetPageFit();
    }

    public void resetPageFit() {
        documentGeneration++;
        fitScale = 1f;
        applyPageZoom();
    }

    public void fitWideDocument() {
        if (pageZoom() != 100) return;
        // On older WebViews the new DOM can still report the previous page's
        // viewport until the resize from resetPageFit reaches the renderer.
        postVisualStateCallback(documentGeneration, new VisualStateCallback() {
            @Override public void onComplete(long generation) {
                waitForLayout(generation, 4, false);
            }
        });
    }

    public void schedulePageFit() {
        // An ad or a stalled subresource can delay onPageFinished long after
        // the article is visible. Also catch fixed widths added after first paint.
        long generation = documentGeneration;
        postDelayed(() -> {
            if (generation == documentGeneration && fitScale == 1f && isAttachedToWindow()) {
                fitWideDocument();
            }
        }, 1500);
        // Reflow can reveal a second fixed-width section. Check once more,
        // without chasing fluid overflow or moving the page after scrolling.
        postDelayed(() -> {
            if (generation != documentGeneration || !isAttachedToWindow()
                    || pageZoom() != 100 || getScrollX() != 0 || getScrollY() != 0) return;
            waitForLayout(generation, 0, true);
        }, 3500);
    }

    // A native scroll range can still describe the previous page on first paint.
    // Read both widths together from the current document when JS is available.
    private void waitForLayout(long generation, int retries, boolean recheck) {
        if (generation != documentGeneration || (!recheck && fitScale != 1f)) return;
        if (getSettings().getJavaScriptEnabled()) {
            String measure = "document.documentElement.scrollWidth / window.visualViewport.width";
            if (retries > 0) measure = "document.__lensCompat?.pending ? -1 : " + measure;
            evaluateJavascript(measure, value -> {
                if (generation != documentGeneration) return;
                if ("-1".equals(value) && retries > 0 && isAttachedToWindow()) {
                    postDelayed(() -> waitForLayout(generation, retries - 1, recheck), 100);
                    return;
                }
                if (value == null || "null".equals(value) || "-1".equals(value)) return;
                try {
                    fitMeasuredWidth(generation, Float.parseFloat(value), recheck);
                } catch (NumberFormatException ignored) {
                    // Navigation can replace the document before the measurement returns.
                }
            });
        } else {
            postVisualStateCallback(generation, new VisualStateCallback() {
                @Override public void onComplete(long id) {
                    if (id == documentGeneration && getWidth() > 0) {
                        fitMeasuredWidth(id, (float) computeHorizontalScrollRange() / getWidth(), recheck);
                    }
                }
            });
        }
    }

    private void fitMeasuredWidth(long generation, float ratio, boolean recheck) {
        if (generation != documentGeneration || pageZoom() != 100 || getWidth() == 0
                || (!recheck && fitScale != 1f) || !Float.isFinite(ratio)) return;
        if (ratio <= (recheck ? 1.05f : 1.004f)) return;
        // Bound the backing surface even for broken or unbounded pages.
        fitScale = Math.max(0.25f, fitScale / ratio);
        applyPageZoom();
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        if (width <= oldWidth || oldWidth == 0 || fitScale == 1f) return;
        // Chromium can compensate for a wider WebView by zooming straight
        // back in. Undo only the part that still leaves horizontal overflow.
        postVisualStateCallback(documentGeneration, new VisualStateCallback() {
            @Override public void onComplete(long generation) {
                correctResizeZoom(generation, width);
                // WebView can finish updating its scroll range after the first
                // frame. Check once more without chasing subsequent reflows.
                postDelayed(() -> correctResizeZoom(generation, width), 200);
            }
        });
    }

    private void correctResizeZoom(long generation, int width) {
        if (generation != documentGeneration || width != getWidth() || !isAttachedToWindow()
                || getScrollX() != 0 || getScrollY() != 0) return;
        int range = computeHorizontalScrollRange();
        if (range > width + 2) zoomBy(Math.max(0.25f, (float) width / range));
    }

    private void applyPageZoom() {
        // 480 CSS pixels in Mobile and 1200 in Desktop at 100% on the 480px HUD.
        float base = desktopView ? 0.4f : 1f;
        float viewportScale = base * fitScale * pageZoom() / (100f * getResources().getDisplayMetrics().density);
        if (getScaleX() != viewportScale) {
            setPivotX(0);
            setPivotY(0);
            setScaleX(viewportScale);
            setScaleY(viewportScale);
            requestLayout();
        }
    }

    public void addDefaultBookmark() {
        RecordAction action = new RecordAction(context);
        action.open(true);
        action.addBookmark(new Record("FOSS Browser - WIKI", "https://codeberg.org", 0, 0));
        action.close();

    }

    public void setProfileChanged() {
        sp.edit()
                .putString("profile", "profileChanged")
                .putBoolean("profileChanged_saveData", sp.getBoolean("profileStandard_saveData", true))
                .putBoolean("profileChanged_images", sp.getBoolean("profileStandard_images", true))
                .putBoolean("profileChanged_adBlock", sp.getBoolean("profileStandard_adBlock", true))
                .putBoolean("profileChanged_tracking", sp.getBoolean("profileStandard_tracking", false))
                .putBoolean("profileChanged_location", sp.getBoolean("profileStandard_location", false))
                .putBoolean("profileChanged_fingerPrintProtection", sp.getBoolean("profileStandard_fingerPrintProtection", false))
                .putBoolean("profileChanged_cookies", sp.getBoolean("profileStandard_cookies", true))
                .putBoolean("profileChanged_cookiesThirdParty", sp.getBoolean("profileStandard_cookiesThirdParty", false))
                .putBoolean("profileChanged_deny_cookie_banners", sp.getBoolean("profileStandard_deny_cookie_banners", true))
                .putBoolean("profileChanged_javascript", sp.getBoolean("profileStandard_javascript", true))
                .putBoolean("profileChanged_javascriptPopUp", sp.getBoolean("profileStandard_javascriptPopUp", false))
                .putBoolean("profileChanged_saveHistory", sp.getBoolean("profileStandard_saveHistory", true))
                .putBoolean("profileChanged_camera", sp.getBoolean("profileStandard_camera", false))
                .putBoolean("profileChanged_microphone", sp.getBoolean("profileStandard_microphone", false))
                .putBoolean("profileChanged_dom", sp.getBoolean("profileStandard_dom", true))
                .putBoolean("profileChanged_drm", sp.getBoolean("profileStandard_drm", true))
                .putBoolean("profileChanged_night", sp.getBoolean("profileStandard_night", true))
                .apply();
    }

    public synchronized HashMap<String, String> getRequestHeaders() {
        HashMap<String, String> requestHeaders = new HashMap<>();
        requestHeaders.put("DNT", "1");
        requestHeaders.put("Sec-GPC", "1");
        requestHeaders.put("X-Requested-With", "com.duckduckgo.mobile.android");

        // Referer auf Basis-Domain beschneiden (verrät keine Pfade oder Suchbegriffe an fremde Seiten)
        String currentUrl = this.getUrl();
        if (currentUrl != null && (currentUrl.startsWith("http://") || currentUrl.startsWith("https://"))) {
            try {
                Uri uri = Uri.parse(currentUrl);
                if (uri.getScheme() != null && uri.getHost() != null) {
                    requestHeaders.put("Referer", uri.getScheme() + "://" + uri.getHost() + "/");
                }
            } catch (Exception ignored) {
            }
        }

        if (saveData) {
            requestHeaders.put("Save-Data", "on");
        }
        return requestHeaders;
    }

    @Override
    public synchronized void stopLoading() {
        super.stopLoading();
    }

    @Override
    public synchronized void reload() {
        if (needsReload) {
            loadUrl(currentAlbumUrl);
            return;
        }
        String currentUrl = this.getUrl();

        if (currentUrl != null) {
            profileList = new ProfileList(context);
            profile = sp.getString("profile", "profileStandard");
            if (profileList.isWhite(currentUrl)) {
                profile = HelperUtils.domain(currentUrl);
            }
        }

        this.initPreferences(currentUrl);
        super.reload();
    }

    @Override
    public synchronized void goBack() {
        prepareHistoryNavigation(-1);
        super.goBack();
    }

    @Override
    public synchronized void goForward() {
        prepareHistoryNavigation(1);
        super.goForward();
    }

    private void prepareHistoryNavigation(int step) {
        WebBackForwardList backForwardList = this.copyBackForwardList();
        int targetIndex = backForwardList.getCurrentIndex() + step;

        if (targetIndex >= 0 && targetIndex < backForwardList.getSize()) {
            WebHistoryItem historyItem = backForwardList.getItemAtIndex(targetIndex);
            if (historyItem != null) {
                String targetUrl = historyItem.getUrl();
                String currentUrl = this.getUrl();

                // 1. Bei Domainwechsel zuerst auf Standard-Profil zurücksetzen
                if (currentUrl != null
                        && !Objects.equals(HelperUtils.domain(currentUrl), HelperUtils.domain(targetUrl))
                        && sp.getBoolean("sp_standard_always", true)) {
                    sp.edit().putString("profile", "profileStandard").apply();
                }

                // 2. Falls die Ziel-URL ein eigenes Whitelist-Profil hat, dieses aktivieren
                profileList = new ProfileList(context);
                profile = sp.getString("profile", "profileStandard");
                if (profileList.isWhite(targetUrl)) {
                    profile = HelperUtils.domain(targetUrl);
                }

                // 3. WebView-Einstellungen für das ermittelte Profil anwenden
                initPreferences(targetUrl);
            }
        }
    }

    @Override
    public synchronized void loadUrl(@NonNull String url) {
        needsReload = false;
        InputMethodManager imm = (InputMethodManager) this.context.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.hideSoftInputFromWindow(this.getWindowToken(), 0);
        }

        String urlToLoad = BrowserUnit.redirectURL(this, sp, url);

        if (!Objects.equals(HelperUtils.domain(this.getUrl()), HelperUtils.domain(urlToLoad))
                && sp.getBoolean("sp_standard_always", true)) {
            sp.edit().putString("profile", "profileStandard").apply();
        }

        favicon = null;

        profileList = new ProfileList(context);
        profile = sp.getString("profile", "profileStandard");
        if (profileList.isWhite(urlToLoad)) {
            profile = HelperUtils.domain(urlToLoad);
        }

        // 1. Erst HTTP-Warnung prüfen (auf der finalen urlToLoad, falls redirectURL schon auf https gehoben hat)
        if (urlToLoad.startsWith("http://") && sp.getBoolean("http_dialog", true)) {
            initPreferences(BrowserUnit.queryWrapper(context, urlToLoad));
            showHttpWarningDialog(urlToLoad);
            return;
        }

        // 2. Dann Tracking-Parameter bereinigen (inkl. Snackbar mit Undo)
        urlToLoad = TrackingUtils.cleanIfEnabled(this, urlToLoad);

        // 3. Seite einmalig sauber initialisieren und laden
        String wrappedUrl = BrowserUnit.queryWrapper(context, urlToLoad);
        initPreferences(wrappedUrl);
        super.loadUrl(wrappedUrl, getRequestHeaders());
    }

    private void showHttpWarningDialog(String url) {
        stopLoading();
        String message = context.getString(R.string.toast_unsecured);

        View dialogView = View.inflate(context, R.layout.dialog_menu, null);
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(context);
        builder.setPositiveButton(context.getString(R.string.app_cancel), (dialog, which) -> {
            dialog.cancel();
            loadUrl("about:blank");
        });
        builder.setView(dialogView);

        TextView overflowMessage = dialogView.findViewById(R.id.overflowMessage);
        overflowMessage.setText(message);
        overflowMessage.setVisibility(View.VISIBLE);

        String secure = url.replace("http://", "https://");

        AlertDialog dialog = builder.create();
        HelperUtils.setupCardView(HelperUtils.getActivity(context), dialogView, HelperUtils.domain(url), url, this, message, dialog, true);
        Objects.requireNonNull(dialog.getWindow()).setGravity(Gravity.BOTTOM);
        dialog.setCancelable(false);
        dialog.show();

        List<MenuItem> gridList = new LinkedList<>();
        gridList.add(new MenuItem("https://", R.drawable.icon_secure));
        gridList.add(new MenuItem("http://", R.drawable.icon_unsecure));
        gridList.add(new MenuItem(context.getString(R.string.app_never), R.drawable.icon_close));

        AdapterMenu gridAdapter = new AdapterMenu(context, gridList, (item, position) -> {
            dialog.cancel();
            switch (position) {
                case 0:
                    initPreferences(BrowserUnit.queryWrapper(context, secure));
                    super.loadUrl(BrowserUnit.queryWrapper(context, secure), getRequestHeaders());
                    break;
                case 1:
                    initPreferences(BrowserUnit.queryWrapper(context, url));
                    super.loadUrl(BrowserUnit.queryWrapper(context, url), getRequestHeaders());
                    break;
                case 2:
                    sp.edit().putBoolean("http_dialog", false).apply();
                    initPreferences(BrowserUnit.queryWrapper(context, url));
                    super.loadUrl(BrowserUnit.queryWrapper(context, url), getRequestHeaders());
                    break;
            }
        });

        HelperUtils.setupRecylerView(context, dialogView, gridAdapter);
    }

    @SuppressLint("SetJavaScriptEnabled")
    public void applyCustomSelectionStyle() {
        if (!getSettings().getJavaScriptEnabled()) return;

        int bgColor = HelperUtils.AppColors.colorSecondaryContainer;
        int r = Color.red(bgColor);
        int g = Color.green(bgColor);
        int b = Color.blue(bgColor);

        String selectionRgba = String.format(Locale.US, "rgba(%d, %d, %d, 0.45)", r, g, b);
        String tapRgba = String.format(Locale.US, "rgba(%d, %d, %d, 0.30)", r, g, b);

        String css = "::selection { background-color: " + selectionRgba + " !important; color: inherit !important; } " +
                "* { -webkit-tap-highlight-color: " + tapRgba + " !important; }";

        String js = "(function() {" +
                "  var inject = function() {" +
                "    var target = document.head || document.documentElement;" +
                "    if (!target) return;" +
                "    var style = document.getElementById('custom-selection-style');" +
                "    if (!style) {" +
                "      style = document.createElement('style');" +
                "      style.id = 'custom-selection-style';" +
                "    }" +
                "    style.textContent = '" + css + "';" +
                "    target.appendChild(style);" +
                "  };" +
                "  if (document.readyState === 'loading') {" +
                "    document.addEventListener('DOMContentLoaded', inject);" +
                "  } else {" +
                "    inject();" +
                "  }" +
                "})();";

        if (!isDocumentStartScriptAdded && WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            WebViewCompat.addDocumentStartJavaScript(this, js, Collections.singleton("*"));
            isDocumentStartScriptAdded = true;
        }
        evaluateJavascript(js, null);
    }

    private float dragStartY;
    private int dragStartScrollY;
    private long lastScrollTime;

    @Override
    protected void onScrollChanged(int l, int t, int oldl, int oldt) {
        super.onScrollChanged(l, t, oldl, oldt);
        lastScrollTime = SystemClock.uptimeMillis();
    }

    private float editorTouchX, editorTouchY;
    private boolean primaryMouseGesture;

    // The app creates its own connection when the user activates an editor.
    @Override
    public InputConnection onCreateInputConnection(EditorInfo outAttrs) {
        if (HelperUtils.getActivity(getContext()) instanceof BrowserActivity activity) {
            // A framework restart can be caused by the page changing its focused field.
            activity.invalidateWebKeyboard(this);
            return null;
        }
        return super.onCreateInputConnection(outAttrs);
    }

    public boolean openGlassesEditor() {
        if (!foreground || !hasFocus() || !onCheckIsTextEditor()) return false;
        if (!(HelperUtils.getActivity(getContext()) instanceof BrowserActivity activity)) return false;
        EditorInfo info = new EditorInfo();
        InputConnection connection = super.onCreateInputConnection(info);
        return connection != null && info.inputType != 0
                && activity.showGlassesKeyboard(this, connection, info, null);
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (GlassesPointer.isMouse(event)) {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                primaryMouseGesture = event.getButtonState() == MotionEvent.BUTTON_PRIMARY;
                editorTouchX = event.getX();
                editorTouchY = event.getY();
            }
            if (primaryMouseGesture) {
                // Keep the screen position even when the mouse source supplies only down/up.
                MotionEvent touch = MotionEvent.obtain(event.getDownTime(), event.getEventTime(),
                        action, event.getX(), event.getY(), event.getMetaState());
                touch.setSource(android.view.InputDevice.SOURCE_TOUCHSCREEN);
                try {
                    boolean handled = super.onTouchEvent(touch);
                    if (action == MotionEvent.ACTION_UP
                            && Math.hypot(event.getX() - editorTouchX, event.getY() - editorTouchY)
                            < 16 * getResources().getDisplayMetrics().density) {
                        postDelayed(this::openGlassesEditor, 100);
                    }
                    return handled;
                } finally {
                    touch.recycle();
                    if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) primaryMouseGesture = false;
                }
            }
        }
        float density = getResources().getDisplayMetrics().density;
        float touchWidth = 28 * density;

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                editorTouchX = event.getX();
                editorTouchY = event.getY();
                // 1. Prüfen: Ist der Scrollbalken aktuell überhaupt sichtbar? (z.B. 1,5 Sek. nach Scrollen)
                boolean isScrollbarVisible = (SystemClock.uptimeMillis() - lastScrollTime) < 1500;

                if (!GlassesPointer.isDirectPointer(event) && isScrollbarVisible && event.getX() >= getWidth() - touchWidth) {
                    int range = computeVerticalScrollRange();
                    int extent = computeVerticalScrollExtent();
                    int maxOffset = range - extent;

                    if (maxOffset > 0) {
                        int offset = computeVerticalScrollOffset();
                        float thumbHeight = Math.max(48 * density, ((float) extent / range) * getHeight());
                        float scrollableTrack = Math.max(1f, getHeight() - thumbHeight);
                        float thumbTop = ((float) offset / maxOffset) * scrollableTrack;
                        float thumbBottom = thumbTop + thumbHeight;
                        float hitPadding = 16 * density;

                        cachedMaxOffset = maxOffset;
                        isFastScrollDragging = true;

                        if (getParent() != null) {
                            getParent().requestDisallowInterceptTouchEvent(true);
                        }
                        if (getVerticalScrollbarThumbDrawable() != null) {
                            getVerticalScrollbarThumbDrawable().setTint(HelperUtils.AppColors.colorSecondary);
                        }

                        // Fall A: Finger trifft den Balken -> Sanftes relatives Ziehen ohne Sprung
                        if (event.getY() >= thumbTop - hitPadding && event.getY() <= thumbBottom + hitPadding) {
                            dragStartY = event.getY();
                            dragStartScrollY = offset;
                        }
                        // Fall B: Finger tippt auf die Schiene (z.B. unten) -> Sofort dorthin springen!
                        else {
                            float targetThumbTop = Math.max(0f, Math.min(scrollableTrack, event.getY() - (thumbHeight / 2f)));
                            int targetY = (int) ((targetThumbTop / scrollableTrack) * maxOffset);
                            scrollTo(getScrollX(), targetY);

                            // Danach nahtloses Weiterziehen ermöglichen
                            dragStartY = event.getY();
                            dragStartScrollY = targetY;
                        }
                        return true;
                    }
                }
                break;

            case MotionEvent.ACTION_MOVE:
                if (isFastScrollDragging && cachedMaxOffset > 0) {
                    lastScrollTime = SystemClock.uptimeMillis(); // Balken während des Ziehens wachhalten
                    float deltaY = event.getY() - dragStartY;
                    float thumbHeight = Math.max(48 * density, ((float) computeVerticalScrollExtent() / computeVerticalScrollRange()) * getHeight());
                    float scrollableTrack = Math.max(1f, getHeight() - thumbHeight);

                    int targetY = dragStartScrollY + (int) ((deltaY / scrollableTrack) * cachedMaxOffset);
                    targetY = Math.max(0, Math.min(cachedMaxOffset, targetY));

                    if (targetY != getScrollY()) {
                        scrollTo(getScrollX(), targetY);
                    }
                    return true;
                }
                break;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (isFastScrollDragging) {
                    isFastScrollDragging = false;
                    lastScrollTime = SystemClock.uptimeMillis(); // Fade-out-Timer neu starten
                    if (getVerticalScrollbarThumbDrawable() != null) {
                        getVerticalScrollbarThumbDrawable().setTintList(null);
                    }
                    return true;
                }
                if (event.getActionMasked() == MotionEvent.ACTION_UP
                        && Math.hypot(event.getX() - editorTouchX, event.getY() - editorTouchY) < 16 * density) {
                    postDelayed(this::openGlassesEditor, 100);
                }
                break;
        }
        return super.onTouchEvent(event);
    }

    @Override
    public boolean onGenericMotionEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (primaryMouseGesture && GlassesPointer.isMouse(event)
                && event.getActionButton() == MotionEvent.BUTTON_PRIMARY
                && (action == MotionEvent.ACTION_BUTTON_PRESS || action == MotionEvent.ACTION_BUTTON_RELEASE)) {
            return true;
        }
        return super.onGenericMotionEvent(event);
    }


    @Override
    public synchronized void activate() {
        requestFocus();
        foreground = true;
        if (adapterTabRecycling != null) {
            adapterTabRecycling.setActiveAlbum(this);
        }
    }

    @Override
    public synchronized void deactivate() {
        clearFocus();
        foreground = false;
    }

    @Override
    public synchronized void destroy() {
        documentGeneration++;
        stopLoading();
        onPause();
        clearHistory();
        setVisibility(GONE);
        removeAllViews();
        super.destroy();
    }

    @Override
    public String getAlbumTitle() {
        if (currentAlbumTitle != null && !currentAlbumTitle.isEmpty()) {
            return currentAlbumTitle;
        }
        return getTitle() != null ? getTitle() : "";
    }

    @Override
    public String getAlbumUrl() {
        if (currentAlbumUrl != null && !currentAlbumUrl.isEmpty()) {
            return currentAlbumUrl;
        }
        return getUrl() != null ? getUrl() : "";
    }

    public void setAlbumTitle(String title, String url) {
        updateRecyclingMeta(title, url);
    }

    public synchronized void updateTitle(int progress) {
        if (foreground) {
            browserController.updateProgress(progress);
        }
    }

    public synchronized void updateTitle(String title, String url) {
        updateRecyclingMeta(title, url);
    }

    private void updateRecyclingMeta(String title, String url) {
        this.currentAlbumTitle = title;
        this.currentAlbumUrl = url;
        if (adapterTabRecycling != null) {
            adapterTabRecycling.updateAlbumMeta(this);
        }
        if (foreground && browserController != null) {
            browserController.updateOmniBox();
        }
    }

    @Override
    public Bitmap getFavicon() {
        return favicon;
    }

    public void setFavicon(Bitmap favicon) {
        this.favicon = favicon;
        if (favicon != null && getUrl() != null) {
            try (FaviconHelper faviconHelper = new FaviconHelper(context)) {
                faviconHelper.addFavicon(this.context, getUrl(), favicon);
            }
        }
        if (adapterTabRecycling != null) {
            adapterTabRecycling.updateAlbumFavicon(this);
        }
        if (foreground && browserController != null) {
            browserController.updateOmniBox();
        }
    }

    public void resetFavicon() {
        this.favicon = null;
        if (adapterTabRecycling != null) {
            adapterTabRecycling.updateAlbumFavicon(this);
        }
        if (foreground && browserController != null) {
            browserController.updateOmniBox();
        }
    }

    public boolean isForeground() {
        return foreground;
    }

    public boolean isFingerPrintProtection() {
        return fingerPrintProtection;
    }

    public boolean isHistory() {
        return history;
    }

    public boolean isAdBlock() {
        return adBlock;
    }

    private boolean skipTrackingOnce;

    public void loadUrlWithoutTrackingFilter(@NonNull String url) {
        this.skipTrackingOnce = true;
        loadUrl(url);
    }

    public boolean consumeSkipTrackingOnce() {
        if (skipTrackingOnce) {
            skipTrackingOnce = false;
            return true;
        }
        return false;
    }


    public boolean isSaveData() {
        return saveData;
    }

    public String siteProfile() {
        return profile;
    }

    public static String getProfile() {
        return sp.getString("profile", "profileStandard");
    }

    public static BrowserController getBrowserController() {
        return browserController;
    }

    public void setBrowserController(BrowserController browserController) {
        NinjaWebView.browserController = browserController;
    }

    public void setAdapterTabRecycling(AdapterTabs adapterTabRecycling) {
        this.adapterTabRecycling = adapterTabRecycling;
    }
    public AlbumController getPredecessor() {
        return predecessor;
    }

    public void setPredecessor(AlbumController predecessor) {
        this.predecessor = predecessor;
    }

}
