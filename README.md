# Lens Navigator

Lens Navigator is a standalone browser for display-equipped Rokid glasses, with touchpad navigation and a built-in keyboard. The Android build produces `Lens Navigator.apk`.

This project is based on [FOSS Browser](https://codeberg.org/Gaukler_Faun/FOSS_Browser) by Gaukler Faun. The original project documentation follows.

### Licenses and source code

Open **Menu → Settings → About → Open-source licenses** for the credits, dated
changes, warranty notice, [GNU AGPL v3 or later](LICENSE.md) and
[third-party notices](THIRD_PARTY_NOTICES.md). Swipe to move between entries
or scroll a license. Double-tap to go back. All notices work offline.

Choose **Save source to Downloads** to get the matching source ZIP. You can
also open the APK as a ZIP and extract `assets/source.zip` without installing
it. See [build and distribution instructions](BUILDING.md). Run
`tools/Test-RokidBrowser.ps1 -LicensesOnly` to test this flow on the emulator.

[About on the glasses](wiki/rokid_about.png) · [Open-source licenses](wiki/rokid_licenses.png)

## Controls on the glasses

Lens Navigator opens Google with the address bar highlighted. The line above the toolbar shows what the touchpad does next.

By default, a manual exit returns you to Google on the next launch. If Android ends the browser process unexpectedly, Lens Navigator tries to restore your tabs once. If the process ends again before the restored page has been visible for 30 seconds, the next launch skips the entire saved session and opens Google. This also protects against a failing background tab. You can change the two tab startup options under **Settings → Behavior/UI**.

Hold to open the [grouped menu](wiki/rokid_grouped_menu.png). A solid green bar marks the selected action. Each swipe moves one action and skips section headings. Tap to choose. The right column shows the saved favorite’s domain, current tab count, page zoom, transparency, text size and website view.

| What you want to do | Touchpad controls |
| --- | --- |
| Search or open a site | Tap the address bar, enter a search or URL, then choose **Go**. Swipe backward from the first group to reach **Go** quickly. |
| Add a domain ending | Open **Tools** and tap **`.com`** or **`.co.`**. The keyboard inserts it at the cursor and stays open so you can type the country code or choose **Go**. |
| Dictate a search | Swipe forward from the address bar to the microphone and tap. Speak, pause, review the text and choose **Go**. |
| Dictate into a website | Open a text field. From the first keyboard group, swipe backward once to **Mic** and tap. Speak in English and pause to insert the transcript at the cursor. |
| Download a voice model | Open **Menu → Voice model**, choose a model and select **Download**. To switch after verification, choose **Download and use**. You can cancel and resume a partial download. |
| Use or remove a model | Choose a saved model, then **Use this model** or **Delete model**. Confirm deletion on the next screen. A partial download can also be deleted. |
| Change the timeouts | Hold and choose **Timing settings**. **Screen timeout** can blank the browser after 5, 10, 15, 20, 30, 45, or 60 seconds. Tap or swipe to return to your page. Choose **Keep awake** for continuous display or **Device default** to use the glasses’ screen timeout. **Voice search timeout** gives you time to start speaking and caps the length of your query. |
| Save and revisit one favorite | **Favorites &amp; bookmarks** is the first menu section. **Save as favorite** replaces the single favorite with the current web address. **Open favorite** shows its domain or **None saved**. Selecting it while already on that page reloads it. |
| Keep multiple pages | **Save as bookmark** adds a separate entry. **Open bookmarks** lets you pick a saved page. The [Page actions](wiki/rokid_page_actions.png) section follows these shortcuts. |
| Switch website layout | In **Menu → Default website view** or **Settings**, choose **Mobile** or **Desktop**. This reloads the current page and applies to new pages and tabs as you return to them. |
| See through page backgrounds | Choose **Transparent mode** in the menu or Settings. On pages with JavaScript enabled, ordinary page backgrounds go black (unlit) and text turns bright. Switch it off to restore the page without reloading. Pictures, video, embedded frames and custom drawings can still contain white. |
| Change one website | Open **Menu → Site controls** on a web page. The first change saves that host’s settings. Reload to apply changes that affect how the page loads. Remove the override in **Settings → Saved websites** to use the standard settings again. |
| Change the defaults | Open **Settings → Standard**. Saved sites keep their own settings. The first-party cookie switch applies to the foreground tab because Android WebView shares that switch across tabs. |
| Change the blocklist | Open **Settings → AdBlock** and choose a list or enter a custom address. A failed update keeps the previous list. Select the list again to retry. Cookie banner rejection uses a separate set of [Mozilla rules](https://firefox.settings.services.mozilla.com/v1/buckets/main/collections/cookie-banner-rules-list/records). |
| Clear data | In **Settings → Delete**, select the categories, then confirm. **Reset browser settings and menu** preserves bookmarks and saved website rules. **Clear on exit** repeats the selected actions on a normal exit. |
| Change the search engine | In **Settings → Search engine**, swipe to the provider and tap. This applies to address-bar searches including reviewed dictation. The home page remains Google. |
| Read in full screen | Choose **Full screen** on the toolbar. The head-controlled pointer appears automatically. Swipe forward to scroll down half a screen or backward to scroll up. With the toolbar set to auto-hide, searches and URLs opened with **Go** also start in full screen with the pointer ready. |
| Return to the toolbar or exit | Double-tap in full screen to show the toolbar with **Menu** selected. Tap once to open the menu. Double-tap on the toolbar to exit the browser. |
| Change the page size | Hold and choose **Page zoom**. Choose 75% or 50% for more content, 100% for the default, or 120% or 150% for a larger view. **Text size** adjusts only the lettering. |
| Keep the controls on screen | Hold and choose **Keep toolbar visible**. Choose **Hide toolbar while reading** to return to full screen. |
| Follow a link or use a form | In full screen, move your head to point and tap once to click. With the toolbar visible, choose **Mouse** first. The pointer hides while the glasses keyboard is open and returns when it closes or you choose **Go** in full screen. |
| Leave Mouse mode | Double-tap to release the mouse and return to the toolbar. |
| Return to a previous site | Choose the toolbar’s back arrow or hold and choose **Previous page**. **Forward** appears in the menu when available. |
| Use the browser menu | Hold or choose the three-line button for tabs, bookmarks, history, text size, display position, find on page and other browser actions. |
| Save and reopen a download | Choose **Save as …**, then use **Go** on the keyboard to confirm the name and extension. **Open downloads** lists completed Lens Navigator downloads on glasses without an Android Downloads screen. |
| Adjust the display | The toolbar and page move together when the toolbar is visible. Full screen uses the entire display. Choose **Display position**, swipe up or down, and tap to save. Hold to center or use Back to cancel. |

The toolbar order is **Address**, **Microphone**, **Menu**, **Back**, **Refresh**, **Mouse**, **Full screen**. A connected mouse can also click the page directly.

### Voice models

Fast English (82 MB) is the default. Whisper Small (190 MB) and Whisper Turbo (574 MB) are optional. **Active** means the model is loaded. A check mark identifies a selected model that still needs to load or download. Direct downloads show progress in percent and MB and require no microphone permission. Downloading a different model leaves the current one selected unless you choose **Download and use**. If you delete the selected model, Lens Navigator selects the smallest remaining download. If none remain, it returns to Fast English and downloads it on the next voice request. Verified models stay on the glasses across restarts and updates for offline English dictation. Lens Navigator loads the downloaded model in the background when you open the browser and reuses it across requests. A search is sent to your chosen provider when you choose **Go**.

[View Timing settings on the Rokid display](wiki/rokid_timing_settings.png).
[View mouse mode on the Rokid display](wiki/rokid_mouse_mode.png).
[View the keyboard with the mouse pointer hidden](wiki/rokid_mouse_keyboard.png).
[View the website keyboard with its microphone](wiki/rokid_website_dictation.png).
[View the default website view selector](wiki/rokid_default_website_view.png).
[Model status](wiki/rokid_voice_status.png) · [Download options](wiki/rokid_model_options.png) · [Live progress](wiki/rokid_direct_download.png) · [Saved model actions](wiki/rokid_model_actions.png)
[View the first-use model download](wiki/rokid_model_download.png).

See the [menu and display verification plan](tasks/menu-audit.md) for the zoom measurements, device checks and limitations.

## Build

Initialize the Whisper source with `git submodule update --init --recursive`. Build with Gradle, Android SDK 37, NDK 28.2.13676358, and CMake 3.22.1. The app verifies the pinned model on download, either from the menu or at first microphone use.

The emulator verifier is `tools/Test-RokidBrowser.ps1`. Use `-FavoritesOnly` to save a website, quit and open the favorite in a fresh process under a temporary test package. Use `-SettingsAudit` for the [isolated settings checks](tasks/menu-audit.md), including destructive tests against temporary data. Use `-ModelsOnly` to test downloading, canceling, resuming and deleting Fast English in a temporary app package on the shared emulator. Run the normal build again afterward for the standard package. Use `-MenuOnly` to check browser menu actions with a local page and download. The voice tests use recorded audio to exercise website dictation and quiet speech through the browser’s address bar and **Go**. Use `-VoiceOnly -VerifyOfflineVoice` to exercise model setup and repeat dictation after restarting the app in airplane mode.

## FOSS Browser upstream

<p align="center">
<img src="https://codeberg.org/Gaukler_Faun/FOSS_Browser/raw/branch/master/fastlane/metadata/android/en-US/images/featuresGraphic.png" alt="FOSS Browser" width="600"/>
</p>

<p align="center">
<a href="https://translate.codeberg.org/engage/foss-browser/">
<img src="https://translate.codeberg.org/widgets/foss-browser/-/strings/287x66-white.png" alt="Übersetzungsstatus" />
</a></p>


__[README](https://codeberg.org/Gaukler_Faun/FOSS_Browser/src/branch/master/README.md)__ | __[WIKI](https://codeberg.org/Gaukler_Faun/FOSS_Browser/wiki)__ | __[FAQs](https://codeberg.org/Gaukler_Faun/FOSS_Browser/src/branch/master/FAQs.md)__ | __[Releases](https://codeberg.org/Gaukler_Faun/FOSS_Browser/releases)__ | __[Changelog](https://codeberg.org/Gaukler_Faun/FOSS_Browser/src/branch/master/CHANGELOG.md)__ | __[ISSUES](https://codeberg.org/Gaukler_Faun/FOSS_Browser/issues)__ | __[Privacy](https://codeberg.org/Gaukler_Faun/FOSS_Browser/src/branch/master/PRIVACY.md)__ | __[License](https://codeberg.org/Gaukler_Faun/FOSS_Browser/src/branch/master/LICENSE.md)__ | __[Code of conduct](https://codeberg.org/Gaukler_Faun/FOSS_Browser/src/branch/master/CODE_OF_CONDUCT.md)__ | __[Help translating](https://translate.codeberg.org/projects/foss-browser/)__



> **FOSS Browser** is a lightweight, privacy-focused Android browser built on the Android WebView component. It prioritizes data protection, granular per-site control, and effortless one-handed usability—without the bloat of heavy custom rendering engines.



### Privacy & Security

FOSS Browser lets you configure a global **Standard Profile** and save custom rule sets for individual domains - allowing you to toggle JavaScript, cookies, AdBlock, fingerprint protection, and hardware permissions on a per-site basis.

**Key Privacy Features:**
* **Built-in AdBlock:** Automatically updates in the background using curated hosts lists (such as [Steven Black](https://github.com/StevenBlack/hosts) and HaGeZi) or your own custom blocklist URLs.
* **Cookie & Banner Control:** Block third-party cookies, automatically reject cookie consent banners, and hide intrusive "Install our app" prompts.
* **Anti-Tracking:** Strip tracking parameters (e.g., `?utm_...`, `?fbclid=...`) from URLs and enable browser fingerprint protection.
* **Data Control:** Automatically wipe browsing data (history, cookies, cache, DOM storage) on app exit, and optionally disable Android Autofill.
* **Search Freedom:** Choose from privacy-friendly search engines or define custom search URLs and automatic URL redirects.
* **Zero Telemetry:** FOSS Browser does not collect or share any user data. Read the full [Privacy Policy](/Gaukler_Faun/FOSS_Browser/src/branch/master/PRIVACY.md).

---

### UI & One-Handed Handling

Designed with **Material You**, FOSS Browser seamlessly adapts to your system's Day/Night theme and Android 12+ dynamic wallpaper colors. All controls are placed at the bottom of the screen for comfortable one-handed navigation.

**Additional Highlights:**
* **Smart Toolbar:** Auto-hides while scrolling and can be manually hidden with a long-press.
* **Keep Screen On:** Prevent the display from dimming while reading articles or listening to web streams.
* **Background Tabs:** Open links from external apps silently in background tabs.
* **Session Management:** Automatically restore open tabs after system restarts, and even enable a playful **Cat Mode** 😺.

---

### Bookmark Filters

Organize large bookmark collections using color-coded filters with custom names (e.g., *News*, *Work*, *Shopping*). **Long-press** the bookmark icon in the toolbar for instant access to your filtered favorites.

---

### Custom Gestures

Control the browser without reaching for menus by assigning nearly 20 different actions to **4-way swipe gestures** and **long-press shortcuts** on the toolbar buttons (such as switching tabs, reloading, navigating back/forward, or opening bookmarks).

---

### Local Backups

Export and restore all your bookmarks, browsing history, saved domain profiles, and app preferences locally - making it easy to migrate your setup to a new device or fresh installation.

---


[<img src="https://f-droid.org/badge/get-it-on.png" alt="Get it on F-Droid" height="50"/>](https://f-droid.org/packages/de.baumann.browser/)
[<img src="https://www.paypalobjects.com/de_DE/DE/i/btn/btn_donateCC_LG.gif" alt="Donate" height="50"/>](https://www.paypal.com/cgi-bin/webscr?cmd=_s-xclick&hosted_button_id=NP6TGYDYP9SHY)
