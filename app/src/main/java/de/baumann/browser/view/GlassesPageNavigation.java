package de.baumann.browser.view;

import android.webkit.ValueCallback;

/** Selects and activates page elements without exposing an Android bridge to the page. */
public final class GlassesPageNavigation {
    // Use the painted viewport, not DOM order. A sticky header or a modal may cover a
    // perfectly valid link, and inline links can span several lines.
    private static final String VISIBLE = """
            const marker = 'data-lens-navigator-selected';
            const selected = document.querySelector('[' + marker + ']');
            const visibleRect = element => {
              if (!(element instanceof HTMLElement) || element.matches(':disabled') ||
                  element.closest('[hidden], [inert], [aria-hidden=true], [aria-disabled=true]')) return null;
              for (const r of element.getClientRects()) {
                const l = Math.max(0, r.left), t = Math.max(0, r.top);
                const w = Math.min(innerWidth, r.right) - l, h = Math.min(innerHeight, r.bottom) - t;
                if (w < 4 || h < 4) continue;
                const style = getComputedStyle(element);
                if (style.visibility !== 'visible' || style.opacity === '0') return null;
                for (const f of [0.5, 0.2, 0.8]) {
                  const hit = document.elementFromPoint(l + w * f, t + h / 2);
                  if (element.contains(hit)) return r;
                }
              }
              return null;
            };
            """;

    private static final String MOVE = "(() => {" + VISIBLE + """
              document.querySelector('[data-lens-navigator-ring]')?.remove();
              const direction = %d;
              const selector = 'a[href], button, input:not([type=hidden]), select, textarea, summary, ' +
                '[contenteditable]:not([contenteditable=false]), [role=button], [role=link], ' +
                '[role=checkbox], [role=radio], [role=tab], [role=switch], [role=menuitem], ' +
                '[tabindex]:not([tabindex="-1"])';
              const items = [];
              const rtl = getComputedStyle(document.documentElement).direction === 'rtl';
              for (const element of document.querySelectorAll(selector)) {
                const rect = visibleRect(element);
                if (rect) items.push({element, rect});
              }
              // Text and native inputs on one line have slightly different baselines.
              items.sort((a,b) => a.rect.top - b.rect.top);
              let row = -Infinity;
              for (const item of items) {
                if (item.rect.top - row > 6) row = item.rect.top;
                item.row = row;
              }
              items.sort((a,b) => a.row - b.row ||
                (rtl ? b.rect.right - a.rect.right : a.rect.left - b.rect.left));
              const index = items.findIndex(item => item.element === selected);
              if (selected) {
                selected.removeAttribute(marker);
                if (selected === document.activeElement) selected.blur();
              }
              if (!items.length) return 'empty';
              const next = index < 0 ? (direction > 0 ? 0 : items.length - 1) : index + direction;
              if (next < 0 || next >= items.length) return 'controls';
              const target = items[next].element;
              target.setAttribute(marker, '');
              // An inline anchor wrapping block children may paint no outline of its own.
              // Draw a non-interactive frame around its visible fragment, without focusing
              // it (focus can reveal skip links, open autocomplete, or scroll the page).
              const r = items[next].rect;
              const frame = document.createElement('div');
              frame.setAttribute('data-lens-navigator-ring', '');
              frame.setAttribute('aria-hidden', 'true');
              const x = Math.max(0, r.left - 2), y = Math.max(0, r.top - 2);
              Object.assign(frame.style, {
                position:'fixed', pointerEvents:'none', zIndex:'2147483647',
                left:x+'px', top:y+'px', boxSizing:'border-box',
                width:(Math.min(innerWidth, r.right+2)-x)+'px',
                height:(Math.min(innerHeight, r.bottom+2)-y)+'px',
                border:'3px solid #70ff8a', borderRadius:'5px', background:'transparent',
                boxShadow:'0 0 0 2px black, inset 0 0 0 1px black'
              });
              document.documentElement.appendChild(frame);
              return 'selected';
            })()
            """;
    private static final String ACTIVATE = "(() => {" + VISIBLE + """
              const target = selected;
              if (!target || !visibleRect(target)) return 'controls';
              const editable = target.isContentEditable || target.matches(
                'textarea, input:is(:not([type]), [type=text], [type=search], [type=url], ' +
                '[type=tel], [type=email], [type=password], [type=number])');
              if (editable && !target.readOnly) {
                target.focus({preventScroll: true});
                document.querySelector('[data-lens-navigator-ring]')?.remove();
                target.scrollIntoView({block:'center', inline:'nearest'});
                return 'edit';
              }
              if (target.matches('select, input:is([type=file], [type=date], [type=time], ' +
                  '[type=datetime-local], [type=month], [type=week], [type=color])')) {
                target.focus({preventScroll: true});
                return 'native';
              }
              const before = location.href;
              target.click();
              return before === location.href && visibleRect(target) ? 'clicked' : 'controls';
            })()
            """;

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

    public static void move(NinjaWebView web, int direction, ValueCallback<String> result) {
        evaluate(web, String.format(java.util.Locale.ROOT, MOVE, direction), result);
    }

    public static void activate(NinjaWebView web, ValueCallback<String> result) {
        evaluate(web, ACTIVATE, result);
    }

    public static void clear(NinjaWebView web) {
        if (web != null && web.getSettings().getJavaScriptEnabled()) {
            web.evaluateJavascript("""
                    (() => {
                      document.querySelector('[data-lens-navigator-ring]')?.remove();
                      const target = document.querySelector('[data-lens-navigator-selected]');
                      if (target) {
                        target.removeAttribute('data-lens-navigator-selected');
                        if (target === document.activeElement) target.blur();
                      }
                    })()
                    """, null);
        }
    }

    private static void evaluate(NinjaWebView web, String script, ValueCallback<String> result) {
        if (!web.getSettings().getJavaScriptEnabled()) {
            result.onReceiveValue("native");
            return;
        }
        web.evaluateJavascript(script, value -> {
            if (value == null || value.length() < 2 || value.charAt(0) != '"') {
                result.onReceiveValue("native");
            } else {
                result.onReceiveValue(value.substring(1, value.length() - 1));
            }
        });
    }

    private GlassesPageNavigation() {}
}
