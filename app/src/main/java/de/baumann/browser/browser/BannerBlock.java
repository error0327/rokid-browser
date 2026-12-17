package de.baumann.browser.browser;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import androidx.preference.PreferenceManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.URL;
import java.net.URLConnection;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public final class BannerBlock {

    private static final String TAG = "BannerBlock";
    private static final String FILE_NAME = "banners.txt";
    private static final String RULES_URL = "https://firefox.settings.services.mozilla.com/v1/buckets/main/collections/cookie-banner-rules-list/records";
    private static final int BUFFER_SIZE = 8192;
    private static final long ONE_DAY_MS = 24 * 60 * 60 * 1000L;
    private static final long THREE_DAYS_MS = 3 * ONE_DAY_MS;

    private static volatile String configString = "";
    private static final AtomicBoolean isLoading = new AtomicBoolean();
    private static final AtomicBoolean isDownloading = new AtomicBoolean();
    private static final ExecutorService executor = Executors.newSingleThreadExecutor();

    private BannerBlock() {}

    public static void init(Context context) {
        Context appContext = context.getApplicationContext();
        SharedPreferences sp = PreferenceManager.getDefaultSharedPreferences(appContext);

        boolean isEnabled = false;
        for (Map.Entry<String, ?> entry : sp.getAll().entrySet()) {
            if (entry.getKey().endsWith("_deny_cookie_banners") && Boolean.TRUE.equals(entry.getValue())) {
                isEnabled = true;
                break;
            }
        }

        if (!isEnabled) {
            configString = "";
            return;
        }

        File file = new File(appContext.getFilesDir(), FILE_NAME);
        if (configString.isEmpty()) loadHosts(appContext);
        if (System.currentTimeMillis() - file.lastModified() > THREE_DAYS_MS) {
            downloadBanners(appContext);
        }
    }

    private static void loadHosts(final Context appContext) {
        if (!isLoading.compareAndSet(false, true)) return;

        executor.execute(() -> {
            try {
                File file = new File(appContext.getFilesDir(), FILE_NAME);
                if (!file.exists()) return;

                byte[] fileBytes = Files.readAllBytes(file.toPath());
                String jsonDataString = new String(fileBytes, StandardCharsets.UTF_8);
                JSONArray data = new JSONObject(jsonDataString).getJSONArray("data");
                configString = data.toString();
                Log.d(TAG, "Cookie banner rules loaded successfully.");
            } catch (Exception e) {
                Log.e(TAG, "Error loading banner hosts", e);
            } finally {
                isLoading.set(false);
            }
        });
    }

    public static void downloadBanners(Context context) {
        Context appContext = context.getApplicationContext();
        if (!isDownloading.compareAndSet(false, true)) return;

        executor.execute(() -> {
            File pending = new File(appContext.getFilesDir(), FILE_NAME + ".tmp");
            try {
                Log.d(TAG, "Downloading Mozilla cookie banner rules...");
                URLConnection ucon = new URL(RULES_URL).openConnection();
                ucon.setConnectTimeout(10000);
                ucon.setReadTimeout(5000);

                File bannerFile = new File(appContext.getFilesDir(), FILE_NAME);
                try (InputStream is = ucon.getInputStream();
                     BufferedInputStream inStream = new BufferedInputStream(is, BUFFER_SIZE);
                     FileOutputStream outStream = new FileOutputStream(pending)) {
                    byte[] buff = new byte[BUFFER_SIZE];
                    int len;
                    while ((len = inStream.read(buff)) != -1) {
                        outStream.write(buff, 0, len);
                    }
                    outStream.flush();
                }
                String json = new String(Files.readAllBytes(pending.toPath()), StandardCharsets.UTF_8);
                JSONArray data = new JSONObject(json).getJSONArray("data");
                if (data.length() == 0) throw new java.io.IOException("Empty banner rules");
                Files.move(pending.toPath(), bannerFile.toPath(), java.nio.file.StandardCopyOption.ATOMIC_MOVE);
                configString = data.toString();
                Log.i(TAG, "Mozilla cookie banner rules updated on storage.");
            } catch (Exception e) {
                Log.w(TAG, "Error updating Mozilla cookie banner rules", e);
            } finally {
                pending.delete();
                isDownloading.set(false);
            }
        });
    }

    public static String getBannerBlockScriptPageStarted() {
        String safeConfig = (configString == null || configString.isEmpty()) ? "[]" : configString;
        return "(function() {\n" +
                "  var curDom = window.location.hostname.replace(/^www\\./, '');\n" +
                "  if (!curDom) return;\n" +
                "  var config = JSON.parse(" + JSONObject.quote(safeConfig) + ");\n" +
                "  var match = (item) => !item.domains || item.domains.length === 0 || item.domains.some(d => curDom.endsWith('.' + d) || curDom === d);\n" +
                "  config.forEach(item => {\n" +
                "    if (match(item) && item.cookies && Array.isArray(item.cookies.optOut)) {\n" +
                "      item.cookies.optOut.forEach(c => {\n" +
                "        var domain = c.domain || '.' + curDom;\n" +
                "        document.cookie = c.name + '=' + c.value + '; path=/; domain=' + domain + '; max-age=31536000; SameSite=Lax';\n" +
                "      });\n" +
                "    }\n" +
                "  });\n" +
                "})();";
    }

    public static String getBannerBlockScriptPageFinished() {
        String safeConfig = (configString == null || configString.isEmpty()) ? "[]" : configString;
        return "(function() {\n" +
                "  if (window.__fossBannerBlockRunning) return;\n" +
                "  window.__fossBannerBlockRunning = true;\n" +
                "  var curDom = window.location.hostname.replace(/^www\\./, '');\n" +
                "  if (!curDom) return;\n" +
                "  var config = JSON.parse(" + JSONObject.quote(safeConfig) + ");\n" +
                "  var match = (item) => !item.domains || item.domains.length === 0 || item.domains.some(d => curDom.endsWith('.' + d) || curDom === d);\n" +
                "\n" +
                "  function queryAllDeep(selector, root) {\n" +
                "    root = root || document;\n" +
                "    var results = [];\n" +
                "    try { results.push(...root.querySelectorAll(selector)); } catch(e) {}\n" +
                "    var all = root.querySelectorAll('*');\n" +
                "    for (var i = 0; i < all.length; i++) {\n" +
                "      if (all[i].shadowRoot) {\n" +
                "        results.push(...queryAllDeep(selector, all[i].shadowRoot));\n" +
                "      }\n" +
                "    }\n" +
                "    return results;\n" +
                "  }\n" +
                "\n" +
                "  var knownRejectSelectors = [\n" +
                "    '#onetrust-reject-all-handler',\n" +
                "    '#CybotCookiebotDialogBodyButtonDecline',\n" +
                "    '#CybotCookiebotDialogBodyLevelButtonLevelOptinDeclineAll',\n" +
                "    '[data-testid=\"uc-deny-all-button\"]',\n" +
                "    'button[data-testid=\"uc-reject-all-button\"]',\n" +
                "    '.sp_choice_type_13',\n" +
                "    '#didomi-notice-disagree-button',\n" +
                "    '.qc-cmp2-summary-buttons button[mode=\"secondary\"]',\n" +
                "    '._brlbs-refuse-btn', '.brlbs-cmpnt-button-refuse',\n" +
                "    '.cm-btn-danger', '.klaro .cn-decline'\n" +
                "  ];\n" +
                "\n" +
                "  var rejectRegex = /^(alle ablehnen|ablehnen|alles ablehnen|nur notwendige( cookies)?|nur erforderliche( cookies)?|auswahl speichern|reject all|decline all|deny all|reject|decline|only essential|essential only|necessary only)$/i;\n" +
                "\n" +
                "  function handleCookieBanners() {\n" +
                "    for (var i = 0; i < config.length; i++) {\n" +
                "      var item = config[i];\n" +
                "      if (match(item) && item.click && item.click.presence && item.click.optOut) {\n" +
                "        if (queryAllDeep(item.click.presence).length > 0) {\n" +
                "          var targets = queryAllDeep(item.click.optOut);\n" +
                "          if (targets.length > 0) { targets.forEach(el => el.click()); return true; }\n" +
                "        }\n" +
                "      }\n" +
                "    }\n" +
                "    for (var s = 0; s < knownRejectSelectors.length; s++) {\n" +
                "      var btns = queryAllDeep(knownRejectSelectors[s]);\n" +
                "      for (var b = 0; b < btns.length; b++) {\n" +
                "        if (btns[b].offsetParent !== null) { btns[b].click(); return true; }\n" +
                "      }\n" +
                "    }\n" +
                "    var containers = queryAllDeep('[id*=\"cookie\" i], [class*=\"cookie\" i], [id*=\"consent\" i], [class*=\"consent\" i], [id*=\"cmp\" i], [id*=\"gdpr\" i], [id*=\"usercentrics\" i], [role=\"dialog\"]');\n" +
                "    for (var c = 0; c < containers.length; c++) {\n" +
                "      var clickables = queryAllDeep('button, a[role=\"button\"], input[type=\"button\"]', containers[c]);\n" +
                "      for (var k = 0; k < clickables.length; k++) {\n" +
                "        var txt = (clickables[k].innerText || clickables[k].value || '').trim().replace(/\\s+/g, ' ');\n" +
                "        if (txt.length > 0 && txt.length < 35 && rejectRegex.test(txt) && clickables[k].offsetParent !== null) {\n" +
                "          clickables[k].click();\n" +
                "          return true;\n" +
                "        }\n" +
                "      }\n" +
                "    }\n" +
                "    return false;\n" +
                "  }\n" +
                "  function hideAppInstallPrompts() {\n" +
                "    var hiddenAny = false;\n" +
                "    // 1. Store- und Deep-Links (auch wenn Container direkt im body liegt)\n" +
                "    var storeLinks = queryAllDeep('a[href*=\"://google.com\"], a[href*=\"://apple.com\"], a[href^=\"intent://\"], a[href*=\"onelink.me\"], a[href*=\"app.link\"], a[href*=\"adjust.com\"]');\n" +
                "    storeLinks.forEach(link => {\n" +
                "      var box = link.closest('div, section, aside, header, nav');\n" +
                "      while (box && box !== document.body && box !== document.documentElement && box.offsetHeight < 180 && box.innerText.length < 250) {\n" +
                "        var style = window.getComputedStyle(box);\n" +
                "        var rect = box.getBoundingClientRect();\n" +
                "        if (style.position === 'fixed' || style.position === 'sticky' || rect.top < 120 || rect.bottom > window.innerHeight - 20) {\n" +
                "          box.style.setProperty('display', 'none', 'important');\n" +
                "          hiddenAny = true;\n" +
                "          break;\n" +
                "        }\n" +
                "        box = box.parentElement;\n" +
                "      }\n" +
                "    });\n" +
                "    // 2. Schmale fixierte Smart-Banner oben/unten mit Schließen-Symbol (sprachunabhängig)\n" +
                "    var allBoxes = queryAllDeep('div, section, aside, header');\n" +
                "    for (var i = 0; i < allBoxes.length; i++) {\n" +
                "      var el = allBoxes[i];\n" +
                "      if (el.offsetHeight < 35 || el.offsetHeight > 115 || el.offsetWidth < window.innerWidth * 0.85) continue;\n" +
                "      var st = window.getComputedStyle(el);\n" +
                "      if (st.position !== 'fixed' && st.position !== 'sticky') continue;\n" +
                "      var rc = el.getBoundingClientRect();\n" +
                "      var atEdge = (rc.top <= 10) || (Math.abs(window.innerHeight - rc.bottom) <= 10);\n" +
                "      if (!atEdge) continue;\n" +
                "      var hasIcon = el.querySelector('img, svg') !== null;\n" +
                "      var hasAction = el.querySelector('a, button') !== null;\n" +
                "      var txt = (el.innerText || '').trim();\n" +
                "      if (hasIcon && hasAction && txt.length > 5 && txt.length < 160 && (txt.includes('×') || txt.includes('✕') || el.querySelector('[aria-label*=\"close\" i], [aria-label*=\"schließen\" i], [class*=\"close\" i]'))) {\n" +
                "        el.style.setProperty('display', 'none', 'important');\n" +
                "        hiddenAny = true;\n" +
                "      }\n" +
                "    }\n" +
                "    // 3. Bekannte Plattform-Komponenten\n" +
                "    var universalAppSelectors = [\n" +
                "      '.smartbanner', '#smartbanner', '.smart-banner', '[class*=\"smartbanner\" i]', '[id*=\"smartbanner\" i]',\n" +
                "      'shreddit-async-loader[bundlename*=\"app_selector\"]', 'xpromo-app-selector', 'faceplate-bottom-sheet',\n" +
                "      'ytm-mealbar-promo-renderer'\n" +
                "    ];\n" +
                "    universalAppSelectors.forEach(sel => {\n" +
                "      queryAllDeep(sel).forEach(el => {\n" +
                "        el.style.setProperty('display', 'none', 'important');\n" +
                "        hiddenAny = true;\n" +
                "      });\n" +
                "    });\n" +
                "    if (hiddenAny && document.body) {\n" +
                "      document.body.style.setProperty('overflow', 'auto', 'important');\n" +
                "      document.documentElement.style.setProperty('overflow', 'auto', 'important');\n" +
                "    }\n" +
                "  }\n" +
                "\n" +
                "  var cookieHandled = false;\n" +
                "  function runChecks() {\n" +
                "    if (!cookieHandled) {\n" +
                "      cookieHandled = handleCookieBanners();\n" +
                "    }\n" +
                "    hideAppInstallPrompts();\n" +
                "  }\n" +
                "\n" +
                "  runChecks();\n" +
                "\n" +
                "  var debounceTimer = null;\n" +
                "  var observer = new MutationObserver(function() {\n" +
                "    if (debounceTimer) return;\n" +
                "    debounceTimer = setTimeout(function() {\n" +
                "      debounceTimer = null;\n" +
                "      runChecks();\n" +
                "    }, 150);\n" +
                "  });\n" +
                "\n" +
                "  if (document.body) {\n" +
                "    observer.observe(document.body, { childList: true, subtree: true });\n" +
                "  }\n" +
                "\n" +
                "  setTimeout(function() {\n" +
                "    observer.disconnect();\n" +
                "  }, 6000);\n" +
                "})();";
    }
}
