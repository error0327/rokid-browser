# Lens Navigator

**A standalone web browser for Rokid display glasses.** Search by voice, point at links with your head, and scroll with the touchpad. The keyboard and speech recognition run on the glasses, so you can leave your phone in your pocket.

[**Download Lens Navigator**](https://github.com/error0327/rokid-browser/releases) · [Touchpad guide](#touchpad-guide) · [Offline dictation](#offline-dictation) · [Tab recovery](#tab-recovery) · [Build from source](#build-from-source)

![Lens Navigator showing CNN Science with the browser toolbar on the left and the head-controlled pointer in full screen on the right](wiki/lens-navigator.png)

*These screenshots were captured on Rokid glasses and converted to shades of green to approximate the view through the lenses.*

## First search

1. Open [GitHub Releases](https://github.com/error0327/rokid-browser/releases), choose the latest release and download the **APK** under **Assets**. Install it on your Rokid glasses. If you’re updating a debug-signed preview, Android requires the same signing key as your existing installation.
2. Open **Lens Navigator**. Google appears with the address bar selected. Tap to type a URL or search phrase, or swipe forward once and tap the microphone to speak in English.
3. Review the text and choose **Go**. With the toolbar set to auto-hide, the page opens full screen. Move your head to aim the pointer and tap to follow a link.

**Try this on an article.** Hold the touchpad, choose **Transparent mode**, then set **Page zoom** to **120%**. The page background goes dark and the text gets larger. Double-tap to bring back the toolbar.

## Touchpad guide

| Gesture | On the glasses |
| --- | --- |
| Swipe forward or backward | Move one item at a time. A long swipe still moves one step. Menu headings are skipped. |
| Tap | Choose the highlighted action, enter a character, or click with the pointer. |
| Hold | Open the grouped browser menu while reading. The first group contains your favorite and bookmarks. |
| Swipe while reading full screen | Move half a screen down or up, keeping some of the previous text in view. |
| Double-tap in full screen | Bring back the toolbar with **Menu** selected. Tap once to open it. |
| Double-tap with the toolbar visible | Release an active mouse pointer, or exit the browser when navigating the toolbar. |

The toolbar runs left to right from **Address** through **Microphone**, **Menu**, **Back**, **Refresh**, **Mouse**, and **Full screen**. Choose **Mouse** to point while keeping the toolbar visible. A connected mouse can also click the page directly.

| Favorites and tabs | Website keyboard | Voice models |
| :---: | :---: | :---: |
| <img src="wiki/rokid_grouped_menu.png" alt="Grouped menu with Open favorite highlighted and a tab count" width="236"> | <img src="wiki/rokid_website_dictation.png" alt="Letter groups, Tools and Mic below an active website text field" width="236"> | <img src="wiki/rokid_voice_status.png" alt="Fast English active, with Small and Turbo available for download" width="236"> |

## Typing on the glasses

Hold the touchpad and choose **Keyboard** at the top of **Display**. You can also open [Settings → Keyboard](wiki/rokid_keyboard_settings.png). Both menus let you choose the layout and enable English, العربية or עברית. Keep at least one language on. With two or more languages enabled, **⇄** shows the next language. Tap it to switch without leaving the field. The browser remembers the last language you used.

- **Fast Swipe** is the default. Swipe to a letter group and tap, then choose a letter. Open **Tools** for symbols and editing.
- **Full Keyboard** places the typing field above the keys. English uses Classic QWERTY. Move your head as you would with the mouse. The selected key turns solid green and the pointer stays hidden. Tap the temple once to type. Double-tap to close the keyboard without typing or submitting. You can also swipe one key at a time.

All three full layouts keep **0–9** visible, including Arabic. Keyboard languages do not change the speech model.

| English | العربية | עברית |
| :---: | :---: | :---: |
| <img src="wiki/rokid_keyboard_en.png" alt="English QWERTY keyboard" width="236"> | <img src="wiki/rokid_keyboard_ar.png" alt="Arabic keyboard with 0–9" width="236"> | <img src="wiki/rokid_keyboard_he.png" alt="Hebrew keyboard with final letters" width="236"> |

## Reading on a transparent display

- **Transparent mode** makes ordinary page backgrounds black. Those pixels stay unlit on the glasses, letting you see through the lens. Text stays bright, and icons drawn as background images keep their artwork. Fixed toolbars can shield their controls from scrolling text. Toggle the mode off to restore the page without reloading it.
- **Page zoom** changes the whole layout at 50%, 75%, 100%, 120% or 150%. **Text size** changes the lettering separately. If a site hides a feature on mobile, try [Default website view → Desktop](wiki/rokid_default_website_view.png). Switching from Mobile to Desktop resets page zoom to 100% and keeps your text size.
- **Display position** moves the page and toolbar together. Swipe up or down, tap to save, hold to center, or use Back to cancel. Full screen uses the entire display.
- **Keep toolbar visible** puts the controls within reach. **Hide toolbar while reading** gives the space back to the page. In [Timing settings](wiki/rokid_timing_settings.png), choose a screen timeout, **Keep awake**, or **Device default**.
- **Video and music** in the active tab keep the display awake during playback. When playback pauses or ends, the normal timeout applies again. Audio from other apps leaves the browser timer alone.
- **Full-screen video** hides the head pointer after 10 seconds without input. Tap or swipe once to reveal it without clicking or scrolling. The next gesture works normally. Moving your head alone leaves it hidden. Pausing the video brings it back.

Transparent mode needs JavaScript. Images, videos, embedded frames and custom drawings can still contain bright areas.

### Website compatibility

Mobile and Desktop use the same Android WebView. Desktop requests a wider layout and changes the browser identity. Both modes automatically check for missing CSS layer support when JavaScript is enabled. On older WebViews, Lens Navigator recovers layout rules from inline styles and readable stylesheets. It uses the browser cache for same-origin files and may request a public cross-origin stylesheet again when the page allows it.

The fallback approximates layer order within each stylesheet. Some styles remain inaccessible or depend on newer browser features. At 100% zoom the browser also checks for wide content after the first paint. Other zoom levels keep the selected magnification.

## Offline dictation

Open **Menu → Voice model** while connected to Wi-Fi. Choose **Download and use**, then wait for the model to show **Active**. Once downloaded, the model can transcribe English on the glasses without a network connection. Loading web pages and sending a search still require a connection.

| Speech model | Download | When to choose it |
| --- | ---: | --- |
| Fast English | 82 MB | The default and the quickest option for short queries on the tested glasses |
| Whisper Small | 190 MB | A larger model to try if you have room on the device |
| Whisper Turbo | 574 MB | The largest option, with longer processing times on the glasses |

**Search by voice.** Choose the toolbar microphone, speak, pause, and review the transcript. The browser sends the query to your selected search provider when you choose **Go**. Adjust **Voice search timeout** in **Timing settings**.

**Fill in a form.** Point at a text field and tap. Choose **Mic** on the full keyboard or swipe backward from the first Fast Swipe group to **Mic**. Dictation inserts text at the cursor. For website addresses, choose `.com` or `.co.` on the full keyboard or in **Tools** on Fast Swipe.

<details>
<summary>Manage downloads and switch models</summary>

Choose **Download** to save another model without switching. You can cancel and resume a partial download. The browser verifies the file and keeps it across restarts. A check mark shows the selected model while **Active** confirms that it has loaded.

To switch, select **Use this model**. **Delete model** asks for confirmation. If you delete the selected model, Lens Navigator selects the smallest remaining download. With no models left, the next voice request downloads Fast English.

[Download choices](wiki/rokid_model_options.png) · [Progress and file size](wiki/rokid_direct_download.png) · [Saved model actions](wiki/rokid_model_actions.png)

</details>

## Tabs, favorites and downloads

**Save as favorite** keeps one site at the top of the menu. **Open favorite** shows its domain and reloads the site if you are already there. Use **Save as bookmark** for a collection of pages.

Under [Page actions](wiki/rokid_page_actions.png), you can open a foreground or background tab, switch tabs, close the current one, or choose **Search on site** to find text. Swipe through matches and tap to close the search. **History**, **Previous page** and **Forward** help you retrace your steps.

Use **Share link** or **Copy to clipboard** to reuse an address. Choose **Save as …** and confirm the filename with **Go**. **Open downloads** lists completed browser downloads even on glasses without a separate Downloads app.

## Tab recovery

Two independent switches in **Settings → Behavior/UI** control startup. By default, **Reload last opened tabs** is off and **Restore tabs, when Lens Navigator gets killed by the system** is on.

| What happened | What opens next with the defaults |
| --- | --- |
| You used **Quit** or double-tapped to exit | Google |
| Android ended the browser process unexpectedly | The saved tabs, with the last active page in front |
| The process ended again during recovery | Google alone. The browser discards the saved session, including background tabs that might have caused the failure. |

Recovery gets one attempt. The browser resets that limit 30 seconds after the foreground page first appears. A later interruption can then restore tabs again. Recovery saves page addresses. Unsaved form entries, playback time and scroll position may be lost.

## Site settings and privacy

- **Settings → Search engine** changes the provider for typed and dictated searches. The home page stays Google.
- **Settings → Standard** sets the defaults for JavaScript, cookies, history, images, tracking protection and site permissions. **Menu → Site controls** overrides them for one host. Reload the page after changing loading rules. Remove exceptions in **Settings → Saved websites**.
- **Settings → AdBlock** lets you choose a blocklist or enter a custom address. A failed update keeps the previous list. Cookie banner rejection uses separate [Mozilla rules](https://firefox.settings.services.mozilla.com/v1/buckets/main/collections/cookie-banner-rules-list/records).
- **Settings → Delete** lets you choose which data to clear. **Clear on exit** applies your selections on a normal exit. Resetting browser settings and the menu preserves bookmarks and site rules.

## Build from source

Lens Navigator uses Android WebView and runs on the glasses. The APK requires Android 10 or later. On [GitHub Releases](https://github.com/error0327/rokid-browser/releases), choose the release that matches your APK and download its source ZIP with the pinned Whisper and ggml sources. Use that ZIP for a self-contained checkout, or clone with submodules.

```sh
git clone --recurse-submodules https://github.com/error0327/rokid-browser.git
cd rokid-browser
./gradlew :app:assembleDebug
```

On Windows, run `gradlew.bat :app:assembleDebug`. The output is `app/build/outputs/apk/debug/Lens Navigator.apk`.

[Build requirements and distribution](BUILDING.md) · [Hardware and emulator checks](tasks/menu-audit.md) · [Test script](tools/Test-RokidBrowser.ps1)

<details>
<summary>Run the glasses checks from PowerShell</summary>

The test script uses the saved `Rokid_Starter_Preview` emulator. The settings, favorites, playback (`-PlaybackOnly`) and model checks run under an isolated package. Rebuild the standard APK after running those tests.

The optional `-WorldSites` audit opens [125 public sites](app/src/androidTest/assets/world-sites.tsv) in both layouts under the isolated package. It uses network data and saves screenshots and measurements under `build/world-*`. Keep captures private because pages can display location and connection details. A completed audit can include network errors, consent prompts and timeouts. Review the screenshots alongside `results.jsonl`. The second command below simulates an engine dropping CSS layer blocks on a smaller sample. It uses zero-based indices.

```powershell
.\tools\Test-RokidBrowser.ps1 -WorldSites
.\tools\Test-RokidBrowser.ps1 -WorldSites -SimulateMissingLayers -SiteIndices 30,51,54,79,82,85,86 -SiteZoom 120 -SettleMs 6500
.\tools\Test-RokidBrowser.ps1 -LocalLayout
.\tools\Test-RokidBrowser.ps1 -MenuOnly
.\tools\Test-RokidBrowser.ps1 -FavoritesOnly
.\tools\Test-RokidBrowser.ps1 -SettingsAudit
.\tools\Test-RokidBrowser.ps1 -ModelsOnly
.\tools\Test-RokidBrowser.ps1 -VoiceOnly -VerifyOfflineVoice
.\tools\Test-RokidBrowser.ps1 -LicensesOnly
.\gradlew.bat :app:assembleDebug
```

</details>

## Credits and license

Lens Navigator adapts [FOSS Browser](https://codeberg.org/Gaukler_Faun/FOSS_Browser) by Gaukler Faun and contributors for Rokid glasses. Offline speech recognition uses [whisper.cpp](https://github.com/ggml-org/whisper.cpp). See the [GNU AGPL v3 or later](LICENSE.md) and [third-party notices](THIRD_PARTY_NOTICES.md).

On the glasses, open **Menu → Settings → About → Open-source licenses** for the [offline notices](wiki/rokid_licenses.png), dated changes and warranty information. Choose **Save source to Downloads** to export the matching source. The same ZIP is inside the APK at `assets/source.zip`.
