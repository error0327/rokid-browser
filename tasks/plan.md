# Lens Navigator

Planning snapshot for 6 December 2026. The target is one Android APK running directly on the display-equipped Rokid glasses. With the phone off and the glasses on Wi-Fi, the wearer should be able to search, open a result, read, fill in a field and go back using the temple touchpad alone. The keyboard works offline. Live websites still need internet access.

## What is here

The project root contains the [F-Droid release source](https://f-droid.org/packages/de.baumann.browser/) for FOSS Browser 25, version code 160. All 293 files matched the [downloaded archive](https://f-droid.org/repo/de.baumann.browser_160_src.tar.gz) byte for byte. Its locally calculated SHA-256 is `d1c4ce50c57c6c5a09701bd197f2ae17899770393554a7e80dc21e4fe4366fa3`. This records the download, without independently authenticating a signature. The [upstream repository](https://codeberg.org/Gaukler_Faun/FOSS_Browser) also lists tag 25.2. Git and direct archive requests to Codeberg timed out. Compare the newer fixes before settling the fork base. The F-Droid snapshot has no Git history.

- Java 17, minSdk 29 (Android 10), compile/target SDK 37, Android Gradle Plugin 9.3.3. The archive includes Gradle 9.5.0 wrapper settings but lacks wrapper scripts and JAR. Its ignored local.properties points to a Linux SDK. Restore verified build tooling and local SDK configuration before building.
- Keep the upstream notices. [LICENSE.md](../LICENSE.md) says AGPL-3.0-or-later while F-Droid lists GPL-3.0-or-later. Confirm licensing with upstream before distribution. Preserve the keyboard's MIT notice for reused code and provide matching source when distributing.
- In [BrowserActivity.java](../app/src/main/java/de/baumann/browser/activity/BrowserActivity.java), the toolbar opens a search dialog, explicitly requests the soft keyboard and submits through `handleFinalSearch`. Find-in-page separately requests a keyboard. [NinjaWebView.java](../app/src/main/java/de/baumann/browser/view/NinjaWebView.java) extends Android WebView. A working address bar alone proves nothing about typing into websites.

## First experience

Start with Search or address, Favorites and Settings. Keep a single active page visible. Let the wearer save a favorite from the page menu. Make saved sites one selection away and offer local bookmark matches during address entry. A search or URL leaves the device only when the wearer chooses Go. Audit upstream suggestions and background lookups before making that promise in the UI.

On a page, swipe to scroll one reading step. Tap for a short menu with Links and fields, Search or address, Save favorite, Find and Back. In Links and fields, use forward and reverse focus traversal, scroll the selected item into view and tap to activate it. Start with native WebView focus navigation. Test a long page, a form, a frame and a dynamic site. Provide an escape to the page menu even when a site traps focus. Double-tap or system Back unwinds the current layer before navigating page history. Confirm actual event delivery on the glasses.

Keep unused pixels black with visible focus on individual controls. Default to a dark reading view for bright pages where feasible, and keep the original page reachable for forms and pages that lose content. Web pages can draw white areas even in a black activity. Check for white flashes, inverted images, lost text and contrast through the lens. Follow [the shared Rokid rules](../../AGENTS.md) for vertical positioning, transparent icon artwork, focus and swipe deduplication.

## Keyboard experiment

**Try three choices at a time.** Show the text, three large choices and a small hint. The center is neutral. A backward swipe takes the adjacent left choice, tap takes the center, and a forward swipe takes the adjacent right choice. Each gesture chooses once and opens the next three choices, centered again. This is a proposed typing mode. Ordinary menus always use one adjacent move per swipe and tap to select.

| Stage for the letter R | Swipe back | Tap | Swipe forward |
| --- | --- | --- | --- |
| Pick a range | A–I | **J–R** | S–Z, space |
| Narrow it | JKL | MNO | **PQR** |
| Type | P | Q | **R** |

The keyboard returns to the first row after each character. Three choices over three steps give 27 slots, enough for A–Z and space. No timing, long press, head tracking or voice is needed to choose a letter. Typing “rokid” takes 15 intended gestures versus 28 with a wrapping A–Z strip starting at A, taking the shortest path and tapping for each letter. Both counts exclude opening, corrections and Go. This is a calculation, not a speed measurement.

Back inside a range goes up one level. Back at the keyboard root opens a short action menu with Go or Done, Delete, Resume, Shift, Numbers and symbols, Move cursor and Close. Adapt actions to the field. Offer dot, slash, .com and .org for addresses, @ for email, a digit layout for numbers and New line for multiline fields. Keep case, punctuation, repeated spaces, selection replacement and cursor edits exact. Closing the keyboard never submits a form. Show a clear shortcut hint for actions.

**Compare with grouped selection.** Use a wrapping row of A–E, F–J, K–O, P–T, U–Z and Tools. Swipe to highlight a group, tap to open, swipe to a letter and tap to insert. Return to the last group. This makes fewer assumptions about automatic selection. Check repeated taps such as the three center choices for N and repeated swipes such as the three backward choices for A. If the firmware merges them, try an explicit confirmation mode or remap the conflicting action. Choose based on errors, correction effort and elapsed time on real glasses.

## Reuse and privacy

| Candidate | What to reuse | Limits |
| --- | --- | --- |
| [Android TV Search Keyboard](https://github.com/halilozel1903/android-tv-search-keyboard) | First choice. MIT in-app library. Reuse the glyphs, case mapping, symbols, Unicode deletion logic and relevant tests from [TvKeyboardLayouts.kt](https://github.com/halilozel1903/android-tv-search-keyboard/blob/main/src/main/kotlin/com/halil/ozel/TvKeyboardLayouts.kt). | The full UI uses Compose for TV and directional focus. FOSS Browser uses Java views. Port small reviewed routines with attribution to keep the HUD light. Its search helper collapses repeated spaces and its query renderer displays text. Neither behavior belongs in arbitrary web fields. |
| [Simple Keyboard](https://github.com/rkkr/simple-keyboard) | Apache-2.0 Android keyboard with a minimal [manifest](https://github.com/rkkr/simple-keyboard/blob/master/app/src/main/AndroidManifest.xml). Useful layout reference. | A system input method based on a touchscreen layout. Requires substantial changes for one-axis input. |
| [Traditional T9](https://github.com/sspanak/tt9) | Later option for offline word prediction if testing shows spelling is too slow. | Assumes keypad choices and dictionaries. Review dictionary licensing, memory and the [app permissions](https://f-droid.org/en/packages/io.github.sspanak.tt9/) before reusing parts. |

The TV library's [manifest](https://github.com/halilozel1903/android-tv-search-keyboard/blob/main/src/main/AndroidManifest.xml) is empty. Its inspected keyboard files showed no obvious network, logging or microphone calls. This is a preliminary source review. Pin and review the selected revision, dependencies and merged manifest. The host browser already has network permission. Keep keyboard code free of network clients, analytics, clipboard monitoring, saved input and microphone access. Use dummy secrets when testing. Never show, suggest, learn, log or retain password text. A website can receive keystrokes while its own field is being edited.

Open the keyboard only for an intentionally activated editable field. Keep focus in the real editor while the overlay shows its own selection. Test Android's [InputConnection](https://developer.android.com/reference/android/view/inputmethod/InputConnection) for WebView edits and editor actions. Invalidate the session on focus change, navigation, tab switch or dismissal. Do not inject text through JavaScript, expose a page bridge or request a system accessibility service. If a provider cannot supply a reliable connection, report unsupported fields and evaluate an Android input method separately before expanding scope.

## Delivery order

Use the [implementation checklist](todo.md). First prove WebView and Wi-Fi work independently. Next prove one gesture produces one action and that both native and web fields accept edits. Then compare keyboards, finish navigation and verify the HUD. English letters, numbers and URL symbols are the proposed first test layout. Keep layout data separate for Arabic, Hebrew and other scripts. Voice dictation is optional later, with explicit activation and local processing only.
