param(
    [int]$Port = 5580,
    [switch]$UpdateScreenshots,
    [switch]$NavigationOnly,
    [switch]$KeyboardOnly,
    [switch]$MenuOnly,
    [switch]$ModelsOnly,
    [switch]$SettingsAudit,
    [switch]$FavoritesOnly,
    [switch]$MediaSearchOnly,
    [switch]$PlaybackOnly,
    [switch]$RenderingOnly,
    [switch]$LocalLayout,
    [switch]$WorldSites,
    [int]$FirstSite = 0,
    [int]$EndSite = 125,
    [ValidateSet('both', 'M', 'D')][string]$SiteMode = 'both',
    [int]$ParallelSites = 3,
    [int[]]$SiteIndices,
    [int]$SiteTimeoutMs = 12000,
    [int]$SettleMs = 0,
    [switch]$SimulateMissingLayers,
    [ValidatePattern('^https://[a-zA-Z0-9.-]+/[a-zA-Z0-9_./-]*$')][string]$ExtraPage,
    [ValidateSet(50,75,100,120,150)][int]$SiteZoom = 100,
    [switch]$AlternateSearch,
    [switch]$SettingsOnly,
    [switch]$LicensesOnly,
    [switch]$VoiceOnly,
    [switch]$VerifyOfflineVoice
)

$ErrorActionPreference = 'Stop'
$sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { "$env:LOCALAPPDATA\Android\Sdk" }
$originalSdk = $env:ANDROID_HOME
$adb = Join-Path $sdk 'platform-tools\adb.exe'
$emulator = Join-Path $sdk 'emulator\emulator.exe'
$avd = 'Rokid_Starter_Preview'
$serial = "emulator-$Port"
$repo = Split-Path -Parent $PSScriptRoot
$screenshots = @('rokid_default_website_view.png', 'rokid_website_dictation.png', 'rokid_mouse_mode.png', 'rokid_mouse_keyboard.png')
$downloadScreenshot = 'rokid_model_download.png'
if ($NavigationOnly) { $screenshots = @('rokid_mouse_mode.png', 'rokid_mouse_keyboard.png') }
if ($VoiceOnly) { $screenshots = @('rokid_website_dictation.png') }
if ($LicensesOnly) { $screenshots = @('rokid_about.png', 'rokid_licenses.png') }
$screenshotDir = '/sdcard/Android/data/dev.rokid.browser/files'

function Get-PreviewProcesses {
    Get-CimInstance Win32_Process | Where-Object {
        $_.Name -match '^(emulator|qemu-system-.*)\.exe$' -and $_.CommandLine -match $avd
    }
}

function Confirm-Preview {
    (& $adb -s $serial emu avd name 2>$null) -contains $avd
}

$modelPackage = 'dev.rokid.browser.modeltest'
$removeModelTest = $false
# Navigation asserts a fresh Google launch. A saved session can legitimately reopen another page.
$isolated = $NavigationOnly -or $ModelsOnly -or $SettingsAudit -or $FavoritesOnly -or $MediaSearchOnly -or $KeyboardOnly -or $WorldSites -or $PlaybackOnly
if ($NavigationOnly) { $screenshotDir = "/sdcard/Android/data/$modelPackage/files" }
if ($KeyboardOnly) {
    $screenshots = @('rokid_keyboard_settings.png', 'rokid_keyboard_en.png', 'rokid_keyboard_ar.png', 'rokid_keyboard_he.png')
    $screenshotDir = "/sdcard/Android/data/$modelPackage/files"
}
if ($ModelsOnly) {
    $screenshots = @('rokid_direct_download.png', 'rokid_model_actions.png')
    $screenshotDir = "/sdcard/Android/data/$modelPackage/files"
}
if ($FavoritesOnly) {
    $screenshots = @('rokid_grouped_menu.png', 'rokid_page_actions.png')
    $screenshotDir = "/sdcard/Android/data/$modelPackage/files"
}
$started = $null
$originalAirplaneMode = $null
$enabledWifi = $false
Push-Location $repo
try {
    $env:ANDROID_HOME = $sdk
    $gradleArgs = @(':app:assembleDebug', ':app:assembleDebugAndroidTest', '--console=plain')
    if ($isolated) { $gradleArgs += '-PisolatedModelTest' }
    & .\gradlew.bat @gradleArgs
    if ($LASTEXITCODE) { throw 'Build failed' }

    if (Get-PreviewProcesses) {
        Write-Output "Waiting for the active $avd session to finish."
        while (Get-PreviewProcesses) { Start-Sleep -Seconds 5 }
    }
    if ((& $adb devices) -match "^$serial\s") { throw "Requested emulator port $Port is already in use." }
    $launchArgs = @('-avd', $avd, '-port', $Port, '-no-window', '-no-audio', '-no-boot-anim', '-no-snapshot-load')
    $started = Start-Process $emulator -ArgumentList $launchArgs -WindowStyle Hidden -PassThru
    for ($attempt = 0; $attempt -lt 60; $attempt++) {
        if (((& $adb devices) -match "^$serial\s+device$") -and (Confirm-Preview) -and
                ((& $adb -s $serial shell getprop sys.boot_completed) -eq '1')) { break }
        Start-Sleep -Seconds 2
    }
    if (!(Confirm-Preview) -or ((& $adb -s $serial shell getprop sys.boot_completed) -ne '1')) {
        throw 'The verified shared preview did not finish booting.'
    }
    $users = (& $adb -s $serial shell pm list users) -join ' '
    if ($users -notmatch 'UserInfo\{0:' -or $users -match 'UserInfo\{[1-9]') {
        throw 'Expected a single owner profile on the Rokid preview.'
    }
    $profile = (& $adb -s $serial shell dumpsys user) -join ' '
    if ($profile -notmatch 'android.os.usertype.full.SYSTEM|isPrimary=true|FLAG_PRIMARY') { throw 'No personal user' }
    $package = if ($isolated) { $modelPackage } else { 'dev.rokid.browser' }
    $meta = Get-Content app/build/outputs/apk/debug/output-metadata.json -Raw | ConvertFrom-Json
    if ($meta.applicationId -ne $package) { throw "Unexpected app package for $package" }
    if ($isolated) {
        $existing = & $adb -s $serial shell pm list packages --user 0 $modelPackage
        if ($LASTEXITCODE -or $existing) { throw "Expected a fresh $modelPackage test install." }
        $removeModelTest = $true
    }
    & $adb -s $serial install --user 0 -r 'app\build\outputs\apk\debug\Lens Navigator.apk'
    if ($LASTEXITCODE) { throw 'Browser installation failed' }
    & $adb -s $serial install --user 0 -r app\build\outputs\apk\androidTest\debug\app-debug-androidTest.apk
    if ($LASTEXITCODE) { throw 'Test installation failed' }
    if ($VerifyOfflineVoice -or $MenuOnly -or $RenderingOnly -or ($isolated -and !$KeyboardOnly -and !$PlaybackOnly)) {
        $originalAirplaneMode = (& $adb -s $serial shell cmd connectivity airplane-mode).Trim()
        if ($originalAirplaneMode -notin @('enabled', 'disabled')) {
            throw 'Could not determine the preview airplane mode state.'
        }
        & $adb -s $serial shell cmd connectivity airplane-mode disable
        if ($LASTEXITCODE) { throw 'Could not turn off airplane mode for the online checks.' }
        $enabledWifi = [bool](& $adb -s $serial shell cmd wifi status | Select-String 'Wifi is disabled')
        if ($enabledWifi) { & $adb -s $serial shell svc wifi enable }
        # A cold boot can report connected Wi-Fi before installing the IPv4 route.
        if (!$enabledWifi -and !(& $adb -s $serial shell ip route get 10.0.2.2 2>$null | Select-String 'dev ')) {
            try {
                & $adb -s $serial shell svc wifi disable
                Start-Sleep -Seconds 2
            } finally {
                & $adb -s $serial shell svc wifi enable
            }
        }
        $online = $false
        for ($attempt = 0; $attempt -lt 20; $attempt++) {
            $online = [bool](& $adb -s $serial shell dumpsys connectivity | Select-String 'Active default network: \d+')
            if ($online -and (& $adb -s $serial shell ip route get 10.0.2.2 2>$null | Select-String 'dev ')) { break }
            $online = $false
            Start-Sleep -Seconds 1
        }
        if (!$online) { throw 'The preview did not connect for the online checks.' }
    }
    $modes = if ($MediaSearchOnly) { @('mediaSearch') } elseif ($FavoritesOnly) { @('saveFavorite', 'openFavorite') } elseif ($SettingsAudit) { @('profiles', 'customize', 'clear', 'seed', 'restore', 'reopen', 'filters', 'timers') } elseif ($ModelsOnly) { @('Models') } elseif ($LicensesOnly) { @('Licenses') } elseif ($VoiceOnly) { @('Voice') } elseif ($NavigationOnly) { @('Navigation') } elseif ($RenderingOnly) { @('Rendering') } elseif ($SettingsOnly) { @('Settings') } elseif ($MenuOnly) { @('Settings', 'Menu') } else { @('Navigation', 'Smoke') }
    $failedModes = @()
    if ($LocalLayout) { $modes = @('Rendering') }
    if ($RenderingOnly -and $MenuOnly) { $modes = @('Rendering', 'Settings', 'Menu') }
    if ($KeyboardOnly) { $modes = @('keyboard') }
    if ($PlaybackOnly) { $modes = @('playback') }
    if ($WorldSites) {
        # Restart instrumentation between batches to release heavy pages and renderers.
        $siteCount = (Get-Content 'app/src/androidTest/assets/world-sites.tsv').Count
        $indices = if ($SiteIndices) { $SiteIndices } else { $FirstSite..($EndSite - 1) }
        if ($indices | Where-Object { $_ -lt 0 -or $_ -ge $siteCount }) { throw 'Invalid site index' }
        if ($ExtraPage) { $indices = @($indices) + $siteCount }
        $modes = @(
            foreach ($layout in $(if ($SiteMode -eq 'both') { 'D','M' } else { $SiteMode })) {
                for ($start = 0; $start -lt $indices.Count; $start += 25) {
                    $batch = @($indices)[$start..([Math]::Min($start + 24, $indices.Count - 1))]
                    [pscustomobject]@{ Layout = $layout; Sites = $batch -join ',' }
                }
            }
        )
    }
    foreach ($mode in $modes) {
        $instrumentArgs = @()
        if ($WorldSites) {
            Write-Output "Checking $($mode.Layout) sites $($mode.Sites)"
            $instrumentArgs += @('-e', 'audit', 'world', '-e', 'include', $mode.Sites,
                    '-e', 'mode', $mode.Layout, '-e', 'parallel', "$ParallelSites", '-e', 'settle', "$SettleMs",
                    '-e', 'timeout', "$SiteTimeoutMs", '-e', 'zoom', "$SiteZoom",
                    '-e', 'simulate', "$([bool]$SimulateMissingLayers)")
            if ($ExtraPage) { $instrumentArgs += @('-e', 'page', $ExtraPage) }
        }
        if ($SettingsAudit -or $FavoritesOnly -or $MediaSearchOnly -or $KeyboardOnly -or $PlaybackOnly) { $instrumentArgs += @('-e', 'audit', $mode) }
        if ($UpdateScreenshots) { $instrumentArgs += @('-e', 'saveScreenshots', 'true') }
        if ($mode -eq 'Navigation') { $instrumentArgs += @('-e', 'navigationOnly', 'true') }
        if ($mode -eq 'Rendering' -and $AlternateSearch) { $instrumentArgs += @('-e', 'alternateSearch', 'true') }
        if ($mode -eq 'Rendering' -and $LocalLayout) { $instrumentArgs += @('-e', 'localLayout', 'true') }
        if ($mode -eq 'Rendering') { $instrumentArgs += @('-e', 'renderingOnly', 'true') }
        if ($mode -eq 'Settings') { $instrumentArgs += @('-e', 'settingsOnly', 'true') }
        if ($mode -eq 'Models') { $instrumentArgs += @('-e', 'modelsOnly', 'true') }
        if ($mode -eq 'Menu') { $instrumentArgs += @('-e', 'menuOnly', 'true') }
        if ($mode -eq 'Voice') { $instrumentArgs += @('-e', 'voiceOnly', 'true') }
        if ($mode -eq 'Licenses') { $instrumentArgs += @('-e', 'licensesOnly', 'true') }
        $result = & $adb -s $serial shell am instrument --user 0 -w @instrumentArgs "${package}.test/de.baumann.browser.BrowserSmokeTest"
        $result | Write-Output
        if ($LASTEXITCODE -or -not ($result -match '^PASS:')) {
            if (Confirm-Preview) {
                & $adb -s $serial shell dumpsys window | Select-String 'mCurrentFocus|mFocusedApp'
                & $adb -s $serial logcat -d -t 60 -s LensSpeech:I
                & $adb -s $serial logcat -d -b crash -t 65
            }
            if (!$SettingsAudit -and !$FavoritesOnly -and !($RenderingOnly -and $MenuOnly)) { throw "Browser $mode test failed" }
            $failedModes += $mode
        }
    }
    if ($failedModes) { throw "Failed browser audits $failedModes" }
    if ($VerifyOfflineVoice) {
        & $adb -s $serial shell cmd connectivity airplane-mode enable
        if ($LASTEXITCODE) { throw 'Could not enable airplane mode on the preview.' }
        $offline = $false
        for ($attempt = 0; $attempt -lt 20; $attempt++) {
            $offline = [bool](& $adb -s $serial shell dumpsys connectivity | Select-String 'Active default network: none')
            if ($offline) { break }
            Start-Sleep -Seconds 1
        }
        if (!$offline) { throw 'The preview still has a default network.' }
        $result = & $adb -s $serial shell am instrument --user 0 -w -e offlineVoiceOnly true dev.rokid.browser.test/de.baumann.browser.BrowserSmokeTest
        $result | Write-Output
        if ($LASTEXITCODE -or -not ($result -match '^PASS:')) { throw 'Offline voice check failed.' }
    }
    if ($UpdateScreenshots) {
        foreach ($name in $screenshots) {
            & $adb -s $serial pull "$screenshotDir/$name" (Join-Path $repo "wiki/$name")
            if ($LASTEXITCODE) { throw "Could not pull $name" }
        }
        if (!$NavigationOnly -and !$LicensesOnly -and !$FavoritesOnly -and !$KeyboardOnly) {
            & $adb -s $serial shell test -s "$screenshotDir/$downloadScreenshot"
            if (!$LASTEXITCODE) {
                & $adb -s $serial pull "$screenshotDir/$downloadScreenshot" (Join-Path $repo "wiki/$downloadScreenshot")
                if ($LASTEXITCODE) { throw "Could not pull $downloadScreenshot" }
            }
        }
    }
} finally {
    if ($started) {
        if (Confirm-Preview) {
            if ($enabledWifi) { & $adb -s $serial shell svc wifi disable }
            if ($originalAirplaneMode -in @('enabled', 'disabled')) {
                $restoreAirplane = if ($originalAirplaneMode -eq 'enabled') { 'enable' } else { 'disable' }
                & $adb -s $serial shell cmd connectivity airplane-mode $restoreAirplane
            }
            if ($UpdateScreenshots) {
                $cleanup = if ($LicensesOnly) { $screenshots } else { $screenshots + $downloadScreenshot }
                foreach ($name in $cleanup) { & $adb -s $serial shell rm -f "$screenshotDir/$name" }
            }
            if ($removeModelTest) {
                if ($WorldSites -and (& $adb -s $serial shell "test -f /sdcard/Android/data/$modelPackage/files/world/results.jsonl && echo ready") -contains 'ready') {
                    $destination = Join-Path $repo ('build/world-' + (Get-Date -Format 'yyyyMMdd-HHmmss'))
                    New-Item -ItemType Directory -Force -Path $destination | Out-Null
                    & $adb -s $serial pull "/sdcard/Android/data/$modelPackage/files/world/." $destination
                    if ($LASTEXITCODE) { Write-Warning "Could not retrieve all website captures" }
                    else { Write-Output "Local WebView measurements and screenshots in $destination" }
                }
                & $adb -s $serial shell pm uninstall --user 0 "${modelPackage}.test"
                & $adb -s $serial shell pm uninstall --user 0 $modelPackage
            }
            $otherApp = & $adb -s $serial shell dumpsys activity processes |
                Select-String 'ActiveInstrumentation\{' | Where-Object { $_ -notmatch 'dev\.rokid\.browser\.test/' }
            if ($otherApp) {
                Write-Output "Leaving $avd running for another instrumentation session."
                $started = $null
            } else {
                & $adb -s $serial emu kill
            }
        }
        for ($attempt = 0; $started -and $attempt -lt 30; $attempt++) {
            if (!(Get-PreviewProcesses)) { break }
            Start-Sleep -Seconds 1
        }
        if (!$started) { Write-Output "Shared preview still in use." } elseif (Get-PreviewProcesses) {
            Write-Warning "The $avd process is still running. Inspect serial $serial before using it again."
        } else {
            Write-Output "$avd stopped. Its saved disk was preserved."
        }
    }
    $env:ANDROID_HOME = $originalSdk
    Pop-Location
}
