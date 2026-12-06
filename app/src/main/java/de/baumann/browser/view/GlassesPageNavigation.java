package de.baumann.browser.view;

import android.webkit.ValueCallback;

/** Selects and activates page elements without exposing an Android bridge to the page. */
public final class GlassesPageNavigation {
    private static final String MOVE = """
            (() => {
              const direction = %d;
              const marker = 'data-lens-navigator-selected';
              const selector = 'a[href], button, input:not([type=hidden]), select, textarea, ' +
                'summary, [contenteditable]:not([contenteditable=false]), ' +
                '[role=button], [role=link], [role=checkbox], [role=radio], [tabindex]';
              const items = Array.from(document.querySelectorAll(selector)).filter(element => {
                if (!(element instanceof HTMLElement) || element.matches(':disabled') ||
                    element.closest('[hidden], [inert], [aria-hidden=true], [aria-disabled=true]')) return false;
                return element.getClientRects().length > 0 && getComputedStyle(element).visibility === 'visible';
              });
              const selected = document.querySelector('[' + marker + ']');
              const index = items.indexOf(selected);
              if (selected) selected.removeAttribute(marker);
              if (items.length === 0) return 'native';
              const next = index < 0 ? (direction > 0 ? 0 : items.length - 1) : index + direction;
              if (next < 0 || next >= items.length) {
                if (selected === document.activeElement) selected.blur();
                return 'controls';
              }
              const target = items[next];
              if (target.tabIndex < 0 && !target.hasAttribute('tabindex')) {
                target.setAttribute('tabindex', '-1');
                target.addEventListener('blur', () => {
                  if (target.getAttribute('tabindex') === '-1') target.removeAttribute('tabindex');
                }, {once: true});
              }
              target.setAttribute(marker, '');
              target.focus({preventScroll: true});
              target.scrollIntoView({block: 'nearest', inline: 'nearest'});
              return 'selected';
            })()
            """;
    private static final String ACTIVATE = """
            (() => {
              const target = document.querySelector('[data-lens-navigator-selected]');
              if (!target) return 'native';
              if (target.matches(':disabled') ||
                  target.closest('[hidden], [inert], [aria-hidden=true], [aria-disabled=true]') ||
                  target.getClientRects().length === 0) return 'controls';
              target.focus({preventScroll: true});
              const editable = target.isContentEditable || target.matches(
                'textarea, input:is(:not([type]), [type=text], [type=search], [type=url], ' +
                '[type=tel], [type=email], [type=password], [type=number])');
              if (editable && !target.readOnly) return 'edit';
              if (target.matches('select, input:is([type=file], [type=date], [type=time], ' +
                  '[type=datetime-local], [type=month], [type=week], [type=color])')) return 'native';
              target.click();
              return 'clicked';
            })()
            """;

    public static void move(NinjaWebView web, int direction, ValueCallback<String> result) {
        evaluate(web, MOVE.formatted(direction), result);
    }

    public static void activate(NinjaWebView web, ValueCallback<String> result) {
        evaluate(web, ACTIVATE, result);
    }

    public static void clear(NinjaWebView web) {
        if (web != null && web.getSettings().getJavaScriptEnabled()) {
            web.evaluateJavascript("""
                    (() => {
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
