package de.baumann.browser.unit;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.text.TextUtils;
import android.view.View;
import android.webkit.WebView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.util.Consumer;
import androidx.preference.PreferenceManager;
import androidx.webkit.ScriptHandler;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;

import com.google.android.material.snackbar.Snackbar;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.WeakHashMap;

import de.baumann.browser.R;
import de.baumann.browser.browser.ProfileList;
import de.baumann.browser.view.NinjaWebView;

public class TrackingUtils {

    private static final String[] REDIRECT_KEYS = {
            "url", "u", "q", "target", "dest", "destination", "redir", "redirect", "redirect_uri", "to", "link"
    };

    private static final String[] TRACKER_PREFIXES = {
            "utm_", "mtm_", "pk_", "hsa_", "mc_", "vero_", "oly_", "wt_", "itm_", "ns_", "cmp_", "pf_rd_", "pd_rd_"
    };

    private static final Set<String> TRACKER_KEYS = Set.of(
            "fbclid", "gclid", "gclsrc", "dclid", "wbraid", "gbraid", "msclkid",
            "twclid", "ttclid", "li_fat_id", "igshid", "igsh", "si", "feature",
            "yclid", "_openstat", "wickedid", "zanpid", "ref_src", "ref_url",
            "rdt", "share_id", "_hsenc", "_hsmi", "mkt_tok"
    );

    private static boolean isTrackingFilterDisabled(@NonNull Context context, @NonNull String url) {
        SharedPreferences sp = PreferenceManager.getDefaultSharedPreferences(context);
        ProfileList listStandard = new ProfileList(context);
        String profile = sp.getString("profile", "profileStandard");
        if (listStandard.isWhite(url)) {
            profile = HelperUtils.domain(url);
        }
        return !sp.getBoolean(profile + "_tracking", false);
    }

    // Für loadUrl / shouldOverrideUrlLoading -> Snackbar mit Undo
    @NonNull
    public static String cleanIfEnabled(@NonNull NinjaWebView webView, @NonNull String urlToLoad) {
        if (webView.consumeSkipTrackingOnce() || isTrackingFilterDisabled(webView.getContext(), urlToLoad)) {
            return urlToLoad;
        }

        List<String> removed = new ArrayList<>();
        String cleanUrl = clean(urlToLoad, removed, 0);
        if (removed.isEmpty() || cleanUrl.equals(urlToLoad)) {
            return urlToLoad;
        }

        showUndoSnackbar(webView, () -> webView.loadUrlWithoutTrackingFilter(urlToLoad));
        return cleanUrl;
    }

    // Für shareLink -> Snackbar mit Undo; öffnet das Teilen-Menü erst danach
    public static void shareWithTrackingCheck(@NonNull View anchorView,
                                              @NonNull String url,
                                              @NonNull Consumer<String> shareAction) {
        if (isTrackingFilterDisabled(anchorView.getContext(), url)) {
            shareAction.accept(url);
            return;
        }

        List<String> removed = new ArrayList<>();
        String cleanUrl = clean(url, removed, 0);
        if (removed.isEmpty() || cleanUrl.equals(url)) {
            shareAction.accept(url);
            return;
        }

        View parent = findValidParent(anchorView);
        if (parent == null) {
            shareAction.accept(cleanUrl);
            return;
        }

        final boolean[] undone = {false};

        Snackbar snackbar = Snackbar.make(parent, R.string.tracking, 1800)
                .setAction(android.R.string.cancel, v -> {
                    undone[0] = true;
                    shareAction.accept(url);
                })
                .addCallback(new Snackbar.Callback() {
                    @Override
                    public void onDismissed(Snackbar transientBottomBar, int event) {
                        if (!undone[0]) {
                            shareAction.accept(cleanUrl);
                        }
                    }
                });

        HelperUtils.makeSnackbarRound(snackbar);
        snackbar.show();
    }

    private static void showUndoSnackbar(@NonNull View view, @NonNull Runnable onUndo) {
        View parent = findValidParent(view);
        if (parent == null) return;

        Snackbar snackbar = Snackbar.make(parent, R.string.tracking, Snackbar.LENGTH_LONG)
                .setAction(android.R.string.cancel, v -> onUndo.run());
        HelperUtils.makeSnackbarRound(snackbar);
        snackbar.show();
    }

    @Nullable
    private static View findValidParent(@NonNull View view) {
        if (view.isAttachedToWindow() && view.getParent() != null) {
            return view;
        }
        Context ctx = view.getContext();
        while (ctx instanceof ContextWrapper) {
            if (ctx instanceof Activity) {
                return ((Activity) ctx).findViewById(android.R.id.content);
            }
            ctx = ((ContextWrapper) ctx).getBaseContext();
        }
        return null;
    }

    // Generische Bereinigung (Redirects + Parameter)
    @NonNull
    private static String clean(@Nullable String url, @NonNull List<String> removed, int depth) {
        if (url == null || depth > 3) {
            return url == null ? "" : url;
        }
        try {
            Uri uri = Uri.parse(url);
            if (uri.isOpaque()) return url;

            String scheme = uri.getScheme();
            if (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme)) {
                return url;
            }

            String rawQuery = uri.getEncodedQuery();
            if (rawQuery == null || rawQuery.isEmpty()) return url;

            String host = uri.getHost() != null ? uri.getHost().toLowerCase(Locale.ROOT) : "";
            String path = uri.getPath() != null ? uri.getPath().toLowerCase(Locale.ROOT) : "";

            boolean looksLikeRedirect = path.isEmpty() || path.equals("/")
                    || path.contains("url") || path.contains("redirect") || path.contains("redir")
                    || path.contains("out") || path.contains("away") || path.contains("exit")
                    || path.contains("click") || path.contains("track") || path.endsWith(".php")
                    || host.startsWith("l.") || host.startsWith("lm.") || host.startsWith("out.")
                    || host.startsWith("go.") || host.startsWith("click.") || host.startsWith("track.");

            if (looksLikeRedirect) {
                for (String key : REDIRECT_KEYS) {
                    String target = uri.getQueryParameter(key);
                    if (target != null && (target.startsWith("http://") || target.startsWith("https://"))) {
                        removed.add("redirect");
                        return clean(target, removed, depth + 1);
                    }
                }
            }

            int beforeCount = removed.size();
            StringBuilder cleanQuery = new StringBuilder();
            for (String param : rawQuery.split("&")) {
                if (param.isEmpty()) continue;
                int eqIdx = param.indexOf('=');
                String decodedKey = Uri.decode(eqIdx >= 0 ? param.substring(0, eqIdx) : param);

                if (isTracker(decodedKey)) {
                    removed.add(decodedKey);
                } else {
                    if (!TextUtils.isEmpty(cleanQuery)) cleanQuery.append('&');
                    cleanQuery.append(param);
                }
            }

            if (removed.size() == beforeCount) return url;

            int queryStart = url.indexOf('?');
            if (queryStart < 0) return url;

            int fragmentStart = url.indexOf('#', queryStart);
            String baseUrl = url.substring(0, queryStart);
            String fragment = fragmentStart >= 0 ? url.substring(fragmentStart) : "";

            return !TextUtils.isEmpty(cleanQuery)
                    ? baseUrl + "?" + cleanQuery + fragment
                    : baseUrl + fragment;
        } catch (Exception e) {
            return url;
        }
    }

    private static boolean isTracker(@NonNull String key) {
        String k = key.toLowerCase(Locale.ROOT);
        for (String prefix : TRACKER_PREFIXES) {
            if (k.startsWith(prefix)) return true;
        }
        return TRACKER_KEYS.contains(k);
    }

    public static class FingerprintProtector {

        private static final WeakHashMap<WebView, ScriptHandler> ACTIVE_HANDLERS = new WeakHashMap<>();

        private static final String FP_PROTECTION_JS = """
            (function() {
                if (window.__fossFpProtected) return;
                window.__fossFpProtected = true;

                // Hilfsfunktion: Tarnt überschriebene Funktionen als [native code]
                const maskNative = (fn, name) => {
                    try {
                        const nativeStr = `function ${name || fn.name || ''}() { [native code] }`;
                        Object.defineProperty(fn, 'toString', {
                            value: () => nativeStr,
                            writable: false,
                            configurable: true
                        });
                    } catch (e) {}
                    return fn;
                };
                // 1. WebRTC & MediaDevices blockieren
                const blockedRtc = maskNative(function() {
                    throw new DOMException("WebRTC is disabled for privacy.", "NotSupportedError");
                }, 'RTCPeerConnection');

                ['RTCPeerConnection', 'webkitRTCPeerConnection', 'mozRTCPeerConnection'].forEach(rtc => {
                    if (window[rtc]) {
                        try { Object.defineProperty(window, rtc, { value: blockedRtc, writable: false }); } catch (e) {}
                    }
                });

                if (navigator.mediaDevices && navigator.mediaDevices.enumerateDevices) {
                    try {
                        Object.defineProperty(navigator.mediaDevices, 'enumerateDevices', {
                            value: maskNative(() => Promise.resolve([]), 'enumerateDevices'),
                            writable: false
                        });
                    } catch (e) {}
                }
                // 2. Canvas-Schutz (2D)
                const shift = {
                    r: (Math.floor(Math.random() * 5) + 1) * (Math.random() < 0.5 ? -1 : 1),
                    g: (Math.floor(Math.random() * 5) + 1) * (Math.random() < 0.5 ? -1 : 1),
                    b: (Math.floor(Math.random() * 5) + 1) * (Math.random() < 0.5 ? -1 : 1)
                };
                const origToDataURL = HTMLCanvasElement.prototype.toDataURL;
                const origToBlob = HTMLCanvasElement.prototype.toBlob;
                const origGetImageData = CanvasRenderingContext2D.prototype.getImageData;

                const applyNoise = (data) => {
                    for (let i = 0; i < data.length; i += 4) {
                        if (data[i + 3] > 0) {
                            data[i] = Math.min(255, Math.max(0, data[i] + shift.r));
                            data[i + 1] = Math.min(255, Math.max(0, data[i + 1] + shift.g));
                            data[i + 2] = Math.min(255, Math.max(0, data[i + 2] + shift.b));
                        }
                    }
                };

                const getNoisifiedCanvas = function(sourceCanvas) {
                    const { width, height } = sourceCanvas;
                    if (!width || !height || width >= 1000 || height >= 1000) return sourceCanvas;
                    try {
                        const copy = document.createElement('canvas');
                        copy.width = width;
                        copy.height = height;
                        const ctx = copy.getContext('2d');
                        if (!ctx) return sourceCanvas;
                        ctx.drawImage(sourceCanvas, 0, 0);
                        const imgData = origGetImageData.call(ctx, 0, 0, width, height);
                        applyNoise(imgData.data);
                        ctx.putImageData(imgData, 0, 0);
                        return copy;
                    } catch (e) {
                        return sourceCanvas;
                    }
                };

                Object.defineProperty(HTMLCanvasElement.prototype, 'toDataURL', {
                    value: maskNative(function() { return origToDataURL.apply(getNoisifiedCanvas(this), arguments); }, 'toDataURL')
                });
                Object.defineProperty(HTMLCanvasElement.prototype, 'toBlob', {
                    value: maskNative(function() { return origToBlob.apply(getNoisifiedCanvas(this), arguments); }, 'toBlob')
                });
                Object.defineProperty(CanvasRenderingContext2D.prototype, 'getImageData', {
                    value: maskNative(function() {
                        const imgData = origGetImageData.apply(this, arguments);
                        applyNoise(imgData.data);
                        return imgData;
                    }, 'getImageData')
                });

                                // 3. WebGL GPU spoofen & readPixels verrauschen
                const spoofWebGL = target => {
                    if (!target) return;
                    const origParam = target.prototype.getParameter;
                    target.prototype.getParameter = maskNative(function(p) {
                        if (p === 37445) return "Google Inc. (ARM)";
                        if (p === 37446) return "ANGLE (ARM, Mali-G78, OpenGL ES 3.2)";
                        return origParam.apply(this, arguments);
                    }, 'getParameter');

                    const origReadPixels = target.prototype.readPixels;
                    target.prototype.readPixels = maskNative(function() {
                        origReadPixels.apply(this, arguments);
                        const pixels = arguments[6]; // Uint8Array Buffer
                        if (pixels && pixels instanceof Uint8Array && pixels.length > 0) {
                            for (let i = 0; i < pixels.length; i += 16) {
                                pixels[i] = Math.min(255, Math.max(0, pixels[i] + shift.r));
                            }
                        }
                    }, 'readPixels');
                };
                spoofWebGL(window.WebGLRenderingContext);
                spoofWebGL(window.WebGL2RenderingContext);

                // 4. AudioBuffer-Fix
                if (window.AudioBuffer) {
                    const origGetChannelData = AudioBuffer.prototype.getChannelData;
                    AudioBuffer.prototype.getChannelData = maskNative(function() {
                        const res = origGetChannelData.apply(this, arguments);
                        if (res && res.length > 0 && !res.__fpNoised) {
                            res.__fpNoised = true;
                            for (let i = 0; i < res.length; i += 100) {
                                res[i] += (Math.random() - 0.5) * 0.0000001;
                            }
                        }
                        return res;
                    }, 'getChannelData');
                }

                // 5. Screen (Layout-sicher: nur leicht gerundet statt hart überschrieben)
                const roundTo10 = val => Math.round(val / 10) * 10;
                const origWidth = window.screen.width;
                const origHeight = window.screen.height;
                [['width', roundTo10(origWidth)], ['availWidth', roundTo10(origWidth)],
                 ['height', roundTo10(origHeight)], ['availHeight', roundTo10(origHeight)],
                 ['colorDepth', 24]].forEach(([k, v]) => {
                    try { Object.defineProperty(window.screen, k, { get: () => v }); } catch (e) {}
                });

                // 6. Hardware, realistische Battery-API & Privacy-Header
                try { Object.defineProperty(navigator, 'deviceMemory', { get: () => 4 }); } catch (e) {}
                try { Object.defineProperty(navigator, 'hardwareConcurrency', { get: () => 4 }); } catch (e) {}

                if (navigator.getBattery) {
                    const fakeBattery = {
                        charging: true,
                        chargingTime: 0,
                        dischargingTime: Infinity,
                        level: 1.0,
                        addEventListener: () => {},
                        removeEventListener: () => {}
                    };
                    try {
                        Object.defineProperty(navigator, 'getBattery', {
                            value: maskNative(() => Promise.resolve(fakeBattery), 'getBattery')
                        });
                    } catch (e) {}
                }

                try { Object.defineProperty(navigator, 'sendBeacon', { value: maskNative(() => true, 'sendBeacon') }); } catch (e) {}
                try { Object.defineProperty(navigator, 'globalPrivacyControl', { get: () => true }); } catch (e) {}
                try { Object.defineProperty(navigator, 'doNotTrack', { get: () => "1" }); } catch (e) {}
                try { Object.defineProperty(window, 'doNotTrack', { get: () => "1" }); } catch (e) {}
            })();
        """;

        // Bei jedem Laden der Einstellungen/Profile aufrufen
        public static void updateWebViewProtection(@NonNull WebView view, boolean enabled) {
            if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                return;
            }

            ScriptHandler existingHandler = ACTIVE_HANDLERS.get(view);
            if (enabled) {
                if (existingHandler == null) {
                    ScriptHandler handler = WebViewCompat.addDocumentStartJavaScript(view, FP_PROTECTION_JS, Set.of("*"));
                    ACTIVE_HANDLERS.put(view, handler);
                }
            } else if (existingHandler != null) {
                existingHandler.remove();
                ACTIVE_HANDLERS.remove(view);
            }
        }

        // Fallback für ältere WebView-Versionen (in onPageStarted aufrufen)
        public static void injectFallback(@NonNull WebView view, boolean enabled) {
            if (enabled && !WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                view.evaluateJavascript(FP_PROTECTION_JS, null);
            }
        }
    }

    public static class DrmWorkaround {

        // On the Android 12L RG-glasses firmware the ClearKey HAL cannot start.
        // Even a capability check in a background tab can stall all WebView navigation.
        private static final boolean BROKEN_MEDIA_DRM = Build.VERSION.SDK_INT == 32
                && "Rokid".equalsIgnoreCase(Build.MANUFACTURER) && "RG-glasses".equals(Build.MODEL);

        private static final String DRM_BLOCK_JS = """
            (function() {
                if (window.__drmWorkaroundApplied) return;
                window.__drmWorkaroundApplied = true;
                try { delete window.MediaKeys; delete window.WebKitMediaKeys; } catch (e) {}
                if (navigator.requestMediaKeySystemAccess) {
                    try {
                        Object.defineProperty(navigator, 'requestMediaKeySystemAccess', {
                            value: function() {
                                return Promise.reject(new DOMException('DRM disabled', 'NotSupportedError'));
                            }
                        });
                    } catch (e) {}
                }
            })();
        """;

        private static final Set<String> TARGET_ORIGINS = Set.of(
                "https://*.ntv.de",
                "https://*.n-tv.de",
                "https://*.rtl.de"
        );

        public static void setup(@NonNull WebView view) {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                WebViewCompat.addDocumentStartJavaScript(view, DRM_BLOCK_JS,
                        BROKEN_MEDIA_DRM ? Set.of("*") : TARGET_ORIGINS);
            }
        }

        public static void injectFallback(@NonNull WebView view, @Nullable String url) {
            if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)
                    && url != null && (BROKEN_MEDIA_DRM || url.contains("ntv.de") || url.contains("n-tv.de") || url.contains("rtl.de"))) {
                view.evaluateJavascript(DRM_BLOCK_JS, null);
            }
        }
    }
}
