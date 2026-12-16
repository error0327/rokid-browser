package de.baumann.browser.view;

/** Scrolls the page or the panel at its center. */
public final class GlassesPageNavigation {
    public static void scroll(NinjaWebView web, int direction) {
        int step = direction * Math.max(1, web.getHeight() / 2);
        if (!web.getSettings().getJavaScriptEnabled()) {
            web.scrollBy(0, step);
            return;
        }
        // Prefer the scrollable panel under the center of the page (feeds and dialogs).
        web.evaluateJavascript(String.format(java.util.Locale.ROOT, """
                (() => {
                  const sign = %d;
                  let node = document.elementFromPoint(innerWidth / 2, innerHeight / 2);
                  for (; node && node !== document.scrollingElement; node = node.parentElement) {
                    if (node.scrollHeight <= node.clientHeight + 1 ||
                        !/^(auto|scroll|overlay)$/.test(getComputedStyle(node).overflowY)) continue;
                    const before = node.scrollTop;
                    const next = before + sign * Math.round(Math.min(node.clientHeight, innerHeight) / 2);
                    node.scrollTop = next < 1 ? 0 : next;
                    if (node.scrollTop !== before) return;
                  }
                  // WebView can underreport visualViewport.height when Android scales
                  // a larger layout into the HUD. Use the painted page aspect ratio.
                  const height = innerHeight * Math.min(1, visualViewport.width / innerWidth);
                  const next = scrollY + sign * Math.round(height / 2);
                  window.scrollTo(scrollX, next < 1 ? 0 : next);
                })()
                """, direction), null);
    }

    private GlassesPageNavigation() {}
}
