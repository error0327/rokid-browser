package de.baumann.browser;

import android.app.Activity;
import android.app.Instrumentation;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.net.http.SslError;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.webkit.HttpAuthHandler;
import android.webkit.JsPromptResult;
import android.webkit.JsResult;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.SslErrorHandler;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.widget.FrameLayout;

import androidx.preference.PreferenceManager;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import de.baumann.browser.browser.NinjaWebViewClient;
import de.baumann.browser.browser.NinjaWebChromeClient;
import de.baumann.browser.view.BrowserViewport;
import de.baumann.browser.view.NinjaWebView;

/** Read-only first-viewport checks in the isolated test application. */
final class WorldSites {
    private static final int WIDTH = 480, HEIGHT = 600;

    static void run(Instrumentation test, Activity activity, Bundle args) throws Exception {
        if (!"dev.rokid.browser.modeltest".equals(activity.getPackageName())) {
            throw new IllegalStateException("WorldSites requires the isolated test package");
        }
        var sites = new ArrayList<String[]>();
        try (var lines = new BufferedReader(new InputStreamReader(
                test.getContext().getAssets().open("world-sites.tsv"), StandardCharsets.UTF_8))) {
            String line;
            while ((line = lines.readLine()) != null) {
                if (line.trim().isEmpty() || line.startsWith("#")) continue;
                String[] fields = line.split("\t");
                if (fields.length != 3 || !fields[2].startsWith("https://")) {
                    throw new IllegalArgumentException("Expected continent, country and an HTTPS URL");
                }
                sites.add(fields);
            }
        }
        // A local reproduction URL can be tested without adding it to the public list.
        String extra = args.getString("page");
        if (extra != null) {
            if (!extra.startsWith("https://")) throw new IllegalArgumentException("Expected HTTPS");
            sites.add(new String[]{"", "", extra});
        }
        int start = Integer.parseInt(args.getString("start", "0"));
        int end = Math.min(sites.size(), Integer.parseInt(args.getString("end", "" + sites.size())));
        int parallel = Integer.parseInt(args.getString("parallel", "3"));
        int timeout = Integer.parseInt(args.getString("timeout", "12000"));
        int settle = Integer.parseInt(args.getString("settle", "0"));
        boolean simulate = Boolean.parseBoolean(args.getString("simulate", "false"));
        String include = args.getString("include", "");
        var indices = new java.util.HashSet<Integer>();
        if (!include.isEmpty()) for (String value : include.split(",")) indices.add(Integer.parseInt(value));
        int zoom = Integer.parseInt(args.getString("zoom", "100"));
        boolean transparent = Boolean.parseBoolean(args.getString("transparent", "true"));
        String mode = args.getString("mode", "both");
        if (start < 0 || end <= start || parallel < 1 || parallel > 8 || timeout < 1000
                || zoom < 50 || zoom > 150 || !mode.matches("M|D|both")) {
            throw new IllegalArgumentException("Invalid WorldSites parameters");
        }
        File dir = activity.getExternalFilesDir("world");
        if (dir == null || !dir.isDirectory()) throw new IllegalStateException("No world output directory");
        var active = new ArrayList<Page>();
        var finished = new LinkedBlockingQueue<Page>();
        var holder = new java.util.concurrent.atomic.AtomicReference<BrowserViewport>();
        test.runOnMainSync(() -> {
            holder.set(new BrowserViewport(activity, null));
            activity.addContentView(holder.get(), new FrameLayout.LayoutParams(WIDTH, HEIGHT));
        });
        BrowserViewport viewport = holder.get();
        try (var output = new FileOutputStream(new File(dir, "results.jsonl"), true)) {
            for (String layout : mode.equals("both") ? new String[]{"M", "D"} : new String[]{mode}) {
                PreferenceManager.getDefaultSharedPreferences(activity).edit()
                        .putBoolean(NinjaWebView.DEFAULT_DESKTOP_PREF, layout.equals("D"))
                        .putInt(NinjaWebView.PAGE_ZOOM, zoom).putBoolean(NinjaWebView.TRANSPARENT, transparent)
                        .putBoolean("profileStandard_saveHistory", false).apply();
                int next = start;
                while (next < end || !active.isEmpty()) {
                    while (next < end && active.size() < parallel) {
                        String[] site = sites.get(next);
                        if (!indices.isEmpty() && !indices.contains(next)) {
                            next++;
                            continue;
                        }
                        JSONObject row = new JSONObject().put("index", next++).put("mode", layout)
                                .put("continent", site[0]).put("country", site[1]).put("url", site[2])
                                .put("simulate", simulate).put("settle", settle)
                                .put("zoom", zoom).put("transparent", transparent);
                        Page page = new Page(viewport, finished, row, timeout);
                        active.add(page);
                        test.runOnMainSync(page::open);
                    }
                    if (active.isEmpty()) break;
                    Page page = finished.poll(timeout + 15000L, TimeUnit.MILLISECONDS);
                    if (page == null) throw new AssertionError("No response from the WebView UI thread");
                    active.remove(page);
                    page.save(dir, output);
                }
            }
        } finally {
            test.runOnMainSync(() -> {
                for (Page page : active) page.close();
                ((android.view.ViewGroup) viewport.getParent()).removeView(viewport);
            });
        }
    }

    // Reproduce the specific missing engine feature on modern emulators without
    // changing anything in the installed browser or the original network responses.
    private static final String DROP_LAYERS = """
            (() => {
              delete window.CSSLayerBlockRule;
              document.__dropped = document.__dropped || 0;
              for (const sheet of document.styleSheets) {
                try {
                  for (let i = sheet.cssRules.length - 1; i >= 0; i--) {
                    if (sheet.cssRules[i].constructor.name === 'CSSLayerBlockRule') {
                      sheet.deleteRule(i);
                      document.__dropped++;
                    }
                  }
                } catch { /* Opaque sheets are outside the test's scope. */ }
              }
            })()
            """;

    // Only aggregate measurements go into the log, with the original public input URL.
    private static final String MEASURE = """
            (() => {
              if (!document.body || !location.href.startsWith('https:')) return null;
              const root = document.documentElement, text = document.body.innerText || '';
              const width = visualViewport.width, height = innerHeight;
              let visible = 0, media = 0, oversizedSvg = 0;
              for (const node of document.querySelectorAll('a,button,input,h1,h2,h3,p,li,img,svg,video,canvas,iframe')) {
                const b = node.getBoundingClientRect();
                if (b.width < 2 || b.height < 2 || b.bottom <= 0 || b.top >= height ||
                    b.right <= 0 || b.left >= width) continue;
                const style = getComputedStyle(node);
                if (style.visibility !== 'visible' || style.opacity === '0') continue;
                visible++;
                if (node.matches('img,svg,video,canvas,iframe')) media++;
                if (node.matches('svg') && (b.width > width * .55 || b.height > height * .55)) oversizedSvg++;
                if (visible >= 250) break;
              }
              const challenge = /just a moment|checking your browser|verify you are human|access denied|attention required|request blocked|captcha/i
                .test(document.title + ' ' + text.slice(0, 300));
              return {ready: document.readyState, text: text.length, visible, media, oversizedSvg,
                viewport: Math.round(width), height: Math.round(height), scrollWidth: root.scrollWidth,
                scrollHeight: root.scrollHeight, sheets: document.styleSheets.length,
                linked: document.querySelectorAll('link[rel~=stylesheet]').length,
                layers: 'CSSLayerBlockRule' in window, restored: Number(document.__lensCompat?.restored) || 0,
                dropped: Number(document.__dropped) || 0, challenge, mobile: navigator.userAgent.includes('Mobile')};
            })()
            """;

    /** Each URL gets a fresh WebView, so late callbacks cannot be attributed to the next page. */
    private static final class Page {
        final Handler handler = new Handler(Looper.getMainLooper());
        final BrowserViewport viewport;
        final LinkedBlockingQueue<Page> finished;
        final JSONObject row;
        final int timeout;
        NinjaWebView web;
        long started;
        int http, error;
        boolean closed, lost, loaded, measuring;
        String status;
        JSONObject metrics;
        Bitmap image;

        Page(BrowserViewport viewport, LinkedBlockingQueue<Page> finished, JSONObject row, int timeout) {
            this.viewport = viewport;
            this.finished = finished;
            this.row = row;
            this.timeout = timeout;
        }

        void open() {
            started = SystemClock.elapsedRealtime();
            web = new NinjaWebView(viewport.getContext()) {
                @Override public synchronized void initPreferences(String url) {
                    super.initPreferences(url);
                    removeJavascriptInterface("AndroidInterface");
                    getSettings().setAllowFileAccess(false);
                    getSettings().setAllowContentAccess(false);
                }
            };
            web.setWebChromeClient(new NinjaWebChromeClient(web) {
                @Override public boolean onCreateWindow(WebView v, boolean dialog, boolean gesture, android.os.Message m) {
                    return false;
                }
                @Override public void onGeolocationPermissionsShowPrompt(String origin, android.webkit.GeolocationPermissions.Callback cb) {
                    cb.invoke(origin, false, false);
                }
                @Override public void onPermissionRequest(android.webkit.PermissionRequest request) {
                    request.deny();
                }
                @Override public boolean onJsAlert(WebView v, String u, String m, JsResult r) {
                    r.cancel(); return true;
                }
                @Override public boolean onJsConfirm(WebView v, String u, String m, JsResult r) {
                    r.cancel(); return true;
                }
                @Override public boolean onJsBeforeUnload(WebView v, String u, String m, JsResult r) {
                    r.cancel(); return true;
                }
                @Override public boolean onJsPrompt(WebView v, String u, String m, String d, JsPromptResult r) {
                    r.cancel(); return true;
                }
            });
            web.setDownloadListener((url, agent, disposition, type, bytes) -> finish("download"));
            web.setWebViewClient(new NinjaWebViewClient(web) {
                @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest request) {
                    if (!"https".equals(request.getUrl().getScheme())) return true;
                    return super.shouldOverrideUrlLoading(v, request);
                }
                @Override public void onReceivedSslError(WebView v, SslErrorHandler ssl, SslError problem) {
                    ssl.cancel();
                }
                @Override public void onReceivedHttpAuthRequest(WebView v, HttpAuthHandler auth, String host, String realm) {
                    auth.cancel();
                }
                @Override public void onReceivedHttpError(WebView v, WebResourceRequest request, WebResourceResponse response) {
                    if (request.isForMainFrame()) http = response.getStatusCode();
                }
                @Override public void onReceivedError(WebView v, WebResourceRequest request, WebResourceError failure) {
                    if (!request.isForMainFrame()) return;
                    error = failure.getErrorCode();
                    finish("network");
                }
                @Override public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail detail) {
                    lost = true;
                    finish("renderer");
                    return true;
                }
                @Override public void onPageCommitVisible(WebView v, String url) {
                    if (closed) return;
                    if (row.optBoolean("simulate")) v.evaluateJavascript(DROP_LAYERS, null);
                    super.onPageCommitVisible(v, url);
                    handler.postDelayed(Page.this::measure, 950);
                }
                @Override public void onPageFinished(WebView v, String url) {
                    if (closed) return;
                    if (row.optBoolean("simulate")) v.evaluateJavascript(DROP_LAYERS, null);
                    super.onPageFinished(v, url);
                    loaded = true;
                    handler.postDelayed(Page.this::measure, 550);
                }
            });
            viewport.addView(web, -1, -1);
            handler.postDelayed(() -> finish("timeout"), timeout);
            web.loadUrl(row.optString("url"));
        }

        void measure() {
            if (closed || measuring) return;
            measuring = true;
            web.evaluateJavascript(MEASURE, raw -> {
                if (closed) return;
                measuring = false;
                try {
                    metrics = new JSONObject(raw == null ? "null" : raw);
                    boolean content = metrics.optInt("text") >= 40 || metrics.optInt("visible") >= 3;
                    long elapsed = SystemClock.elapsedRealtime() - started;
                    if (http >= 400) finish("http");
                    else if (content && elapsed >= row.optInt("settle")
                            && (loaded || (elapsed > 3000 && !"loading".equals(metrics.optString("ready"))))) {
                        finish(metrics.optBoolean("challenge") ? "challenge" : "measured");
                    } else if (!content && loaded && elapsed > Math.max(5000, row.optInt("settle"))) finish("sparse");
                } catch (org.json.JSONException ignored) {
                    // Navigation may have replaced the document between scheduling and evaluation.
                }
                if (!closed) handler.postDelayed(this::measure, 500);
            });
        }

        void finish(String result) {
            if (closed) return;
            status = result;
            if (!lost && web.getWidth() > 0 && web.getHeight() > 0) {
                image = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888);
                Canvas canvas = new Canvas(image);
                canvas.scale(web.getScaleX(), web.getScaleY());
                web.draw(canvas);
            }
            close();
            finished.add(this);
        }

        void close() {
            if (closed) return;
            closed = true;
            handler.removeCallbacksAndMessages(null);
            viewport.removeView(web);
            if (lost) web.disposeLostRenderer();
            else web.destroy();
        }

        void save(File dir, FileOutputStream output) throws Exception {
            if (metrics != null) {
                var keys = metrics.keys();
                while (keys.hasNext()) {
                    String key = keys.next();
                    row.put(key, metrics.get(key));
                }
            }
            row.put("status", status).put("elapsedMs", SystemClock.elapsedRealtime() - started)
                    .put("http", http).put("error", error).put("loaded", loaded);
            if (row.optString("country").isEmpty()) row.put("url", "local reproduction");
            output.write((row + "\n").getBytes(StandardCharsets.UTF_8));
            if (image != null) {
                try (var file = new FileOutputStream(new File(dir, row.getString("mode") + row.getInt("index") + ".jpg"))) {
                    image.compress(Bitmap.CompressFormat.JPEG, 85, file);
                } finally {
                    image.recycle();
                }
            }
        }
    }
}
