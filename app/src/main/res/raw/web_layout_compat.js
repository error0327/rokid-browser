(() => {
  if (!/^https?:$/.test(location.protocol)) return;

  if (!Element.prototype.checkVisibility) {
    Object.defineProperty(Element.prototype, 'checkVisibility', {
      configurable: true, writable: true,
      value(options = {}) {
        options = options || {};
        if (!this.getClientRects().length) return false;
        if ((options.visibilityProperty || options.checkVisibilityCSS) &&
            getComputedStyle(this).visibility !== 'visible') return false;
        for (let node = this; node; node = node.parentElement || node.parentNode?.host) {
          const style = getComputedStyle(node);
          if (node !== this && style.contentVisibility === 'hidden') return false;
          if ((options.opacityProperty || options.checkOpacity) && style.opacity === '0') return false;
        }
        return true;
      }
    });
  }
  if ('CSSLayerBlockRule' in window || !CSSStyleSheet.prototype.replaceSync || document.__lensCompat) return;
  const state = document.__lensCompat = {restored: 0, pending: 0};
  const seen = new WeakSet();

  // Older Blink drops @layer blocks, including all the layout utilities in
  // some CSS frameworks. Use Blink's parser for selectors, strings, braces
  // and nested responsive rules. Only copy discarded blocks back to the
  // original sheet, so relative URLs, media and disabled state still apply.
  function restore(sheet, source) {
    if (!/@layer\b/i.test(source)) return;
    const layers = new Map();
    const marker = 'lens-layer-' + Math.random().toString(36).slice(2) + '-';
    const css = source.replace(/\/\*[\s\S]*?\*\/|"(?:[^"\\]|\\.)*"|'(?:[^'\\]|\\.)*'|@layer\b([\w.,\s-]*)([;{])/gi,
      (text, names, end) => {
        if (!end) return text;
        const keys = names.split(',').map(name => name.trim() || Symbol());
        for (const key of keys) if (!layers.has(key)) layers.set(key, layers.size);
        return end === ';' ? '' : '@media ' + marker + layers.get(keys[0]) + '{';
      });
    if (!layers.size) return;
    const parsed = new CSSStyleSheet();
    parsed.replaceSync(css);
    const blocks = [];
    function collect(rules, prefix = '', suffix = '') {
      for (const rule of rules) {
        if (rule instanceof CSSMediaRule && rule.conditionText.startsWith(marker)) {
          const order = Number(rule.conditionText.slice(marker.length));
          const body = rule.cssText.slice(rule.cssText.indexOf('{'));
          blocks.push({order, css: prefix + '@media all ' + body + suffix});
        } else if (rule instanceof CSSMediaRule || rule instanceof CSSSupportsRule) {
          collect(rule.cssRules, prefix + rule.cssText.split('{', 1)[0] + '{', '}' + suffix);
        }
      }
    }
    collect(parsed.cssRules);
    // Approximate layer order within this sheet. Native cascade layers also
    // account for specificity across sheets and reverse order for !important.
    let index = 0;
    while (index < sheet.cssRules.length &&
           [CSSRule.IMPORT_RULE, CSSRule.NAMESPACE_RULE].includes(sheet.cssRules[index].type)) index++;
    const nested = new RegExp('@media ' + marker + '\\d+', 'g');
    for (const block of blocks.sort((a, b) => a.order - b.order)) {
      try {
        sheet.insertRule(block.css.replace(nested, '@media all'), index);
        index++;
        state.restored++;
      } catch {
        // A rejected rule must not suppress later layers.
      }
    }
  }

  // Limit work on the glasses. Never read opaque sheets, follow redirects,
  // resend credentials across origins, or use a native proxy to bypass CSP.
  let remaining = 2 * 1024 * 1024;
  let requests = 16;
  async function readCss(response) {
    const reader = response.body.getReader();
    const decoder = new TextDecoder();
    let source = '';
    while (true) {
      const {value, done} = await reader.read();
      if (done) return source + decoder.decode();
      if (value.byteLength > remaining) {
        await reader.cancel();
        return '';
      }
      remaining -= value.byteLength;
      source += decoder.decode(value, {stream: true});
    }
  }
  async function inspect(sheet) {
    if (!sheet || seen.has(sheet) || sheet.disabled || remaining <= 0) return;
    seen.add(sheet);
    state.pending++;
    try {
      const owner = sheet.ownerNode;
      if (!owner || !sheet.cssRules) return;
      let source;
      if (owner instanceof HTMLStyleElement) {
        source = owner.textContent;
        if (source.length > remaining) return;
        remaining -= source.length;
      } else if (owner instanceof HTMLLinkElement && sheet.href && requests > 0) {
        const url = new URL(sheet.href);
        if (!/^https?:$/.test(url.protocol) || owner.integrity || owner.crossOrigin === 'use-credentials') return;
        const local = url.origin === location.origin;
        if (!local && owner.crossOrigin === null) return;
        requests--;
        const response = await fetch(url, {
          mode: local ? 'same-origin' : 'cors', cache: local ? 'only-if-cached' : 'force-cache',
          credentials: 'same-origin', redirect: 'error', referrerPolicy: 'no-referrer'
        });
        if (!response.ok || !/^text\/css\b/i.test(response.headers.get('content-type')) ||
            Number(response.headers.get('content-length')) > remaining) {
          await response.body?.cancel();
          return;
        }
        source = await readCss(response);
      }
      if (!source || owner.sheet !== sheet) return;
      restore(sheet, source);
    } catch {
      // Cross-origin CSSOM restrictions, cache misses and blocked requests
      // leave the page's original stylesheet untouched.
    } finally {
      state.pending--;
    }
  }
  const scan = () => Array.from(document.styleSheets).forEach(inspect);
  scan();
  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', scan, {once: true});
  document.addEventListener('load', event => {
    if (event.target instanceof HTMLLinkElement) inspect(event.target.sheet);
  }, true);
  if (document.head) new MutationObserver(records => {
    for (const record of records) {
      if (record.target instanceof HTMLStyleElement) inspect(record.target.sheet);
      for (const node of record.addedNodes) if (node instanceof HTMLStyleElement) inspect(node.sheet);
    }
  }).observe(document.head, {childList: true, subtree: true});
})();
