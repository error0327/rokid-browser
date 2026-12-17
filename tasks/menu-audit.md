# Lens Navigator 0.1.27 menu audit

Tested 17 December 2026 on the 480 × 640 RG glasses over wireless ADB and the saved Rokid_Starter_Preview emulator. The glasses use WebView 95. The hardware automation ran under a separate application ID so fixture sites, test preferences, permission grants and test downloads stayed separate from the everyday browser.

## Plan and repeatable checks

1. Reproduce the layout failure on real search results and on a responsive site. Check the requested browser identity, actual visual viewport and return to the starting size. Use `tools/Test-RokidBrowser.ps1 -RenderingOnly` for this online test. Google can present consent or anti-automation pages on other networks.
2. Run `tools/Test-RokidBrowser.ps1 -MenuOnly`. Verify the settings routes, model indicators, a dynamic white panel, text sizes and the actions below. The menu fixture uses a local text download and temporary bookmarks. Check that toggling transparency off restores the original page style.
3. Run `tools/Test-RokidBrowser.ps1` for navigation, display, timing, keyboard and prerecorded speech checks and `-LicensesOnly` for offline notices and source export.
4. For a hardware pass, use an isolated test package on the verified owner profile. Use the same instrumentation modes with `hardwareMenu=true`. Leave the real clipboard, bookmarks and download history intact. Confirm the update in the normal package and remove only the test install.

## Zoom results on the glasses

The original Desktop setting changed the user agent but a responsive page stayed at 320 CSS pixels at 150% in both modes. The new setting changes both the browser identity and the layout width. Fewer CSS pixels across the lens means larger page content. These are rounded measurements of `visualViewport.width`, with a 5% tolerance for WebView scaling.

| Zoom | Google results, Mobile | Google results, Desktop | Example Domain, Mobile | Example Domain, Desktop |
| --- | ---: | ---: | ---: | ---: |
| 50% | 960 | 2400 | 960 | 2400 |
| 75% | 640 | 1600 | 640 | 1600 |
| 100% | 480 | 1200 | 480 | 1200 |
| 120% | 400 | 1000 | 400 | 1000 |
| 150% | 320 | 824 | 320 | 800 |

Both pages returned to 480 in Mobile and 1200 in Desktop at 100%. Switching Desktop back to Mobile restored the Android identity. Sites can serve the same content in either mode. Wide fixed layouts may need horizontal scrolling when enlarged.

## Coverage and limits

| Area | Check |
| --- | --- |
| Page and toolbar | Address, Go, Back, Forward, Refresh, Scroll, toolbar pinning, full screen, mouse, history, nested scrolling and search results. |
| Display | Text size 75%, 90%, 100%, 110%, 125%, 150% and 175% checked against the active WebView setting. Position, center and restore, adjacent swipes, HUD focus, icon transparency, wide page fitting, visible page corners and timeout wake-up. |
| Transparent mode | A dynamically added white panel became transparent over black. The sampled screen pixel was RGB zero. Turning the mode off restored white. On the normal install, the Google sign-in control also went from a white gradient to an unlit background with legible text. The reversible stylesheet requires JavaScript. It also checks up to 3,000 elements for gradient backgrounds when applied. Images, video, canvas, embedded frames and strongly overridden site styles can remain bright. Optical visibility needs wearer confirmation. |
| Voice | Fast English weights on the glasses matched the pinned checksum. Tested website dictation and voice search using recorded English audio. Checked all three model selections against installed files. Small and Turbo were absent on the glasses and present on the emulator. The test uses a speech sample in place of the microphone. It did not download the larger models. |
| Tabs and saved pages | Foreground and background tabs, tab selection, close confirmation and cancellation, bookmarks, favorites, Find, reload, restart, quit and help. |
| File and sharing actions | Save As, download bytes and reopen, post editor, system share chooser and Open with fallback. No link was sent or posted. Clipboard round trip is emulator-only. Printing needs Android printing support. |
| Settings | Open display controls from Settings, toggle and restore tab preferences, move through the blocklist picker, select DuckDuckGo and verify encoded terms. Open profile, saved-site, menu customization and delete screens and return. No deletion, restore, third-party permission grants or exhaustive per-site privacy tests. |
| About | Read four offline notices, export the source ZIP, compare its bytes with the embedded copy and remove the test export. |

The mobile and desktop user agent strings tell sites which browser layout to serve. The menu now manages them automatically. Cat mode only decorated messages and missing site icons. The home shortcut needed a compatible Android launcher. These controls and phone-only theme, overview and gesture editors were removed. The glasses returned no Android handlers for creating or opening ZIP and HTML documents. Backup and import are hidden there. Devices without a print service hide PDF export.
