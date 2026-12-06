# Lens Navigator implementation checklist

See the [design, sources and constraints](plan.md). These tasks start after planning. Each checkpoint should leave a usable build. For emulator runs, verify the saved Rokid_Starter_Preview AVD and its serial, coordinate shared use and shut it down gracefully when free, including after failures. Verify process exit. Reserve physical checks for an authorized glasses session.

## Prototype progress

- Built the F-Droid 25 base as `Lens Navigator.apk` with the package `dev.rokid.browser`.
- Added the grouped keyboard with one swipe per selection for the address bar, Find and webpage fields.
- Verified address entry, Go to Example Domain, a local webpage text field, a masked dummy password, blur, duplicate directional reports and hidden system keyboard on the shared Android 15 preview.
- Added the Rokid navigation menu, a dark browser theme, a transparent launcher icon and saved vertical display position. The three-choice layout and comparison still need implementation. Device-specific WebView and touchpad behavior need verification on physical glasses.

Run `powershell -File tools/Test-RokidBrowser.ps1` from the project root to build and run the emulator smoke test.

## 1. Establish a working browser baseline

- [ ] Compare F-Droid 25 with upstream 25.2. Record source provenance, keep license notices, exclude generated reports and machine settings. Restore a trusted wrapper and configure the installed SDK. Use a distinct app ID and produce Lens Navigator.apk.
- [ ] Run the Gradle debug build and smoke-test launch, an offline page and an HTTPS page on the 480 × 640 emulator. Record provider and Android versions.
- [ ] Verify Android 10+, a working and sufficiently current WebView, Wi-Fi and HTTPS on glasses with the phone off. If WebView is absent or unsafe, assess a bundled engine and its resource costs before proceeding to live browsing.

No dependencies. Scope covers the wrapper, Gradle configuration and app identity.

## 2. Prove field editing early

- [ ] From the address dialog, insert text, delete, replace a selection and submit using the existing browser search handler with no system keyboard.
- [ ] On a local form, use a minimal in-app input panel to type and edit a search box, textarea and masked dummy password. Verify website focus remains in the intended field, Enter behaves correctly and no duplicate keyboard appears.
- [ ] Change focus or navigate during input. Verify stale edits are rejected and Close leaves the form unsubmitted. Test both with and without a configured Android keyboard where supported.

Depends on 1. Scope covers BrowserActivity, NinjaWebView, a focused-editor adapter and a form fixture.

**Checkpoint** — Demonstrate a search and web form edit with no phone, external keyboard or system keyboard setup. Document provider-specific failures.

## 3. Make the temple controls predictable

- [ ] Route key and touch reports to one gesture handler shared by dialogs and the main activity. Give the active panel first chance at Back.
- [ ] Replay forward, backward, held, duplicate-axis and two successive distinct swipes. Expect exactly one adjacent menu step per physical swipe. Check tap and double-tap for stray selections.
- [ ] Observe rapid repeated swipes and taps on hardware without recording typed characters. Confirm whether a double-tap consumes the first tap.

Depends on 1. Scope covers the input handler, activity, dialog and event tests.

## 4. Compare two working keyboard layouts

- [ ] Pin the TV keyboard source and preserve MIT attribution. Adapt the glyph and editing helpers with tests for case, Unicode deletion, literal spaces and punctuation. Confirm the keyboard adds no network or audio access.
- [ ] Build the three-choice and grouped layouts from the same character data. Exercise all 26 letters, space, case, numbers, symbols, cursor movement, delete, undoing a partial choice and Go. Test repeated sequences including A and N.
- [ ] Type “rokid”, “weather”, “example.com”, a mixed-case dummy password and a query with a deliberate typo on each layout. Compare time, gestures, wrong characters and corrections. Select the better layout after wearer feedback.

Depends on 2 and 3. Scope covers layout data, the keyboard panel, gesture state, tests and notices.

**Checkpoint** — Open the keyboard from Search, Find and a webpage. Confirm an intentional tap opens it, the first character lands once, passwords remain masked and dismissing returns to the same field or page.

## 5. Complete one browsing session

- [ ] Make Search, Favorites, Settings and page actions reachable by temple controls. Test manual URL entry, local bookmark matching and opening a saved favorite without typing.
- [ ] Scroll, highlight links or fields, activate one and return to the prior reading position. Check forward and reverse traversal, long pages, dynamic content, frames and escape from a focus trap.
- [ ] Verify that address entry generates no network suggestions before Go. Check dummy password input against logs, history, saved state, clipboard and keyboard suggestions.

Depends on 4. Scope covers the browser menu, WebView navigation, favorites, suggestions and session tests.

## 6. Verify the display and standalone build

- [ ] Save and restore vertical position, including Center. Keep page controls and keyboard within the usable area. Check empty HUD pixels remain RGB zero in touch and focused modes, with visible control highlights and working actions.
- [ ] Inspect icon transparency in the packaged APK and launcher. Check dark and bright pages, loading transitions, long URLs and keyboard readability through the lens.
- [ ] Run unit tests and assemble Lens Navigator.apk. Repeat the complete search → result → form → Back flow on the shared emulator and authorized glasses with phone off. Record launch, rendering, power or heat concerns and any unverified cases.

Depends on 5. Scope covers HUD styling, positioning, launcher resources and regression checks.

**Release checkpoint** — Resolve upstream licensing, review permissions and source notices, verify the APK filename and confirm the implementation commit reached the intended project remote. Keep release publication separate.
