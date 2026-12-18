package de.baumann.browser.browser;

import android.util.Log;
import android.webkit.WebView;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.stream.Collectors;

import de.baumann.browser.R;

/** Run inside the page's own origin, with no native network or file access. */
final class WebLayoutCompat {
    private static String script;

    private WebLayoutCompat() {}

    // WebView 95 doesn't provide document-start scripts. Commit covers visible
    // tabs early, finish also covers background tabs. The script is idempotent.
    static void apply(WebView view, String url) {
        if (url == null || !(url.startsWith("https://") || url.startsWith("http://"))
                || !view.getSettings().getJavaScriptEnabled()) return;
        if (script == null) {
            try (var reader = new BufferedReader(new InputStreamReader(
                    view.getResources().openRawResource(R.raw.web_layout_compat), StandardCharsets.UTF_8))) {
                script = reader.lines().collect(Collectors.joining("\n"));
            } catch (IOException e) {
                Log.w("WebLayoutCompat", "Could not load layout compatibility script", e);
                return;
            }
        }
        view.evaluateJavascript(script, null);
    }
}
