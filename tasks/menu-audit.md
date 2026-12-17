# Lens Navigator menu audit

Tested 17 December 2026 on the 480 × 640 RG glasses over wireless ADB and the saved Rokid_Starter_Preview emulator. The glasses use WebView 95. The hardware automation ran under a separate application ID so fixture sites, test preferences, permission grants and test downloads stayed separate from the everyday browser.

## Plan and repeatable checks

1. Reproduce the layout failure on real search results and on a responsive site. Check the requested browser identity, actual visual viewport and return to the starting size. Use `tools/Test-RokidBrowser.ps1 -RenderingOnly` for this online test. If Google presents a CAPTCHA, record that result as blocked. Run `-RenderingOnly -AlternateSearch` for a separate check against DuckDuckGo HTML results. The search check requires multiple results before measuring zoom.
2. Run `tools/Test-RokidBrowser.ps1 -MenuOnly`. Verify the settings routes, model indicators, a dynamic white panel, text sizes and the actions below. The menu fixture uses a local text download and temporary bookmarks. Check that toggling transparency off restores the original page style.
3. Run `tools/Test-RokidBrowser.ps1` for navigation, display, timing, keyboard and prerecorded speech checks and `-LicensesOnly` for offline notices and source export.
4. For a hardware pass, use an isolated test package on the verified owner profile. Use the same instrumentation modes with `hardwareMenu=true`. Leave the real clipboard, bookmarks and download history intact. Confirm the update in the normal package and remove only the test install.

## Favorites and menu order in 0.1.31

- On the glasses and the preview emulator, saved a test page after changing its address without a reload. The old implementation saved the earlier tab address. The updated browser reopened the full address including its query and fragment after Quit and a cold launch. Selecting the same favorite again reloaded the document.
- Run `tools/Test-RokidBrowser.ps1 -FavoritesOnly` for the isolated emulator test. It also checks the empty state, replacement and first eight menu actions. The [first menu screen](../wiki/rokid_grouped_menu.png) and [Page actions](../wiki/rokid_page_actions.png) show the test installation on the glasses.
- On the regular glasses installation, updated the browser without replacing the existing favorite. Opened that site from Google, quit, relaunched and verified the saved domain, page content and same-page reload message. Removed the temporary packages from the sole owner profile.
- The regular emulator build passed the menu and settings checks. After wireless debugging reconnected, the isolated glasses build passed the site profiles, menu customization, search choices, filters, data clearing, tab recovery and timeout checks that were pending in 0.1.30. Resetting browser preferences kept the test favorite.

## Additional checks for 0.1.30

Wireless debugging disconnected after the voice checks. Verification of the settings fixes on the physical glasses resumed in 0.1.31. The initial zoom and menu results follow in their own section.

| Target | Verified |
| --- | --- |
| RG glasses over wireless ADB, temporary package | Selected Download and use for Small and Turbo, observed progress and active status, then decoded the same English recording with Fast English, Small and Turbo. The respective decoding times were approximately 0.6, 5.3 and 30 seconds. Opened the microphone and immediately canceled. No private speech was used for the transcription tests. |
| Preview, profiles | Switched all 17 standard settings off and on and changed all 17 for a single test site. Verified WebView settings, request headers, tracking cleanup, permission flags and simulated protected-media requests. Verified single and bulk site removal preserved the defaults. No real website received camera, location or microphone access. |
| Preview, filtering | Loaded Standard, Strict and Classic, checked subdomain matching, opened and canceled the custom editor, loaded a local test list, rejected a malformed response and confirmed the previous list still blocked. Checked Mozilla rule retrieval and rejection of a sample cookie prompt. |
| Preview, menu and search | Changed a menu row, verified persistence and opened Settings with every optional entry hidden. Checked host and encoded query for all eight search choices. These checks do not measure the providers’ availability. |
| Preview, deletion | Canceled before deleting. Exercised all six categories and checked history, cookies, location permissions, bookmarks, site rules, font reset and clearing history on exit. Cache clearing was invoked without measuring the disk cache. |
| Preview, recovery | Saved a fixture tab, relaunched after process termination, checked the active URL and repeated after a clean exit with reload enabled. Verified that a clean exit with reload disabled removed the saved tabs. |
| Preview, rendering | Google showed a CAPTCHA. DuckDuckGo HTML results and Example Domain both passed the alternate run. At 50%, 75%, 100%, 120% and 150%, the mobile viewport measured 960, 640, 480, 400 and 320 CSS pixels. Desktop measured 2400, 1600, 1200, 1000 and 800. Both returned to Mobile at 480. |
| Preview, regular APK | Installed and launched 0.1.30 under the only personal profile. The Settings and menu suites passed, including grouped navigation, text sizes, model selection, transparent mode, clipboard, file actions, share and post UI, tab management, restart and quit. No external message was sent. |
| Preview, timing | Selected all four voice and nine screen timeout choices. Checked saved values and the screen hold flag. Timed two five-second blackouts and wake-up by key and tap. Longer durations were selected without waiting out each timer. |

Run `tools/Test-RokidBrowser.ps1 -SettingsAudit` for the preview checks. The script requires a fresh isolated package, removes it on exit and preserves the standard installation. The instrumentation refuses to run these checks under the normal application ID. Rebuild without `-PisolatedModelTest` before delivering the APK.

## Earlier glasses and preview checks

### Zoom results on the glasses

The original Desktop setting changed the user agent but a responsive page stayed at 320 CSS pixels at 150% in both modes. The new setting changes both the browser identity and the layout width. Fewer CSS pixels across the lens means larger page content. These are rounded measurements of `visualViewport.width`, with a 5% tolerance for WebView scaling.

| Zoom | Google results, Mobile | Google results, Desktop | Example Domain, Mobile | Example Domain, Desktop |
| --- | ---: | ---: | ---: | ---: |
| 50% | 960 | 2400 | 960 | 2400 |
| 75% | 640 | 1600 | 640 | 1600 |
| 100% | 480 | 1200 | 480 | 1200 |
| 120% | 400 | 1000 | 400 | 1000 |
| 150% | 320 | 824 | 320 | 800 |

Both pages returned to 480 in Mobile and 1200 in Desktop at 100%. Switching Desktop back to Mobile restored the Android identity. Sites can serve the same content in either mode. Wide fixed layouts may need horizontal scrolling when enlarged.

### Coverage and limits

| Area | Check |
| --- | --- |
| Page and toolbar | Address, Go, Back, Forward, Refresh, Scroll, toolbar pinning, full screen, mouse, history, nested scrolling and search results. |
| Display | Text size 75%, 90%, 100%, 110%, 125%, 150% and 175% checked against the active WebView setting. Position, center and restore, adjacent swipes, HUD focus, icon transparency, wide page fitting, visible page corners and timeout wake-up. |
| Transparent mode | A dynamically added white panel became transparent over black. The sampled screen pixel was RGB zero. Turning the mode off restored white. On the normal install, the Google sign-in control also went from a white gradient to an unlit background with legible text. The reversible stylesheet requires JavaScript. It also checks up to 3,000 elements for gradient backgrounds when applied. Images, video, canvas, embedded frames and strongly overridden site styles can remain bright. Optical visibility needs wearer confirmation. |
| Voice | Fast English weights on the glasses matched the pinned checksum. Tested website dictation and voice search using recorded English audio. Checked all three model selections against installed files. The initial pass had Small and Turbo only on the emulator. The follow-up hardware pass above downloaded both to the isolated app on the glasses. |
| Tabs and saved pages | Foreground and background tabs, tab selection, close confirmation and cancellation, bookmarks, favorites, Find, reload, restart, quit and help. |
| File and sharing actions | Save As, download bytes and reopen, post editor, system share chooser and Open with fallback. No link was sent or posted. Clipboard round trip is emulator-only. Printing needs Android printing support. |
| Settings | Open display controls from Settings, toggle and restore tab preferences, move through the blocklist picker, select DuckDuckGo and verify encoded terms. Open profile, saved-site, menu customization and delete screens and return. The follow-up preview tests above cover deletion, restoration and site settings. Third-party permission grants remain outside these tests. |
| About | Read four offline notices, export the source ZIP, compare its bytes with the embedded copy and remove the test export. |

The mobile and desktop user agent strings tell sites which browser layout to serve. The menu now manages them automatically. Cat mode only decorated messages and missing site icons. The home shortcut needed a compatible Android launcher. These controls and phone-only theme, overview and gesture editors were removed. The glasses returned no Android handlers for creating or opening ZIP and HTML documents. Backup and import are hidden there. Devices without a print service hide PDF export.
