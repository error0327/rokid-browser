param(
    [int]$Port = 5580
)

$ErrorActionPreference = 'Stop'
$sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { "$env:LOCALAPPDATA\Android\Sdk" }
$originalSdk = $env:ANDROID_HOME
$adb = Join-Path $sdk 'platform-tools\adb.exe'
$emulator = Join-Path $sdk 'emulator\emulator.exe'
$avd = 'Rokid_Starter_Preview'
$serial = "emulator-$Port"
$repo = Split-Path -Parent $PSScriptRoot

function Get-PreviewProcesses {
    Get-CimInstance Win32_Process | Where-Object {
        $_.Name -match '^(emulator|qemu-system-.*)\.exe$' -and $_.CommandLine -match $avd
    }
}

function Confirm-Preview {
    (& $adb -s $serial emu avd name 2>$null) -contains $avd
}

$started = $null
Push-Location $repo
try {
    $env:ANDROID_HOME = $sdk
    & .\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest --console=plain
    if ($LASTEXITCODE) { throw 'Build failed' }

    if (Get-PreviewProcesses) {
        Write-Output "Waiting for the active $avd session to finish."
        while (Get-PreviewProcesses) { Start-Sleep -Seconds 5 }
    }
    if ((& $adb devices) -match "^$serial\s") { throw "Requested emulator port $Port is already in use." }
    $launchArgs = @('-avd', $avd, '-port', $Port, '-no-window', '-no-audio', '-no-boot-anim', '-no-snapshot-load')
    $started = Start-Process $emulator -ArgumentList $launchArgs -WindowStyle Hidden -PassThru
    for ($attempt = 0; $attempt -lt 60; $attempt++) {
        if ((Confirm-Preview) -and ((& $adb -s $serial get-state 2>$null) -eq 'device') -and
                ((& $adb -s $serial shell getprop sys.boot_completed) -eq '1')) { break }
        Start-Sleep -Seconds 2
    }
    if (!(Confirm-Preview) -or ((& $adb -s $serial shell getprop sys.boot_completed) -ne '1')) {
        throw 'The verified shared preview did not finish booting.'
    }
    & $adb -s $serial install -r 'app\build\outputs\apk\debug\Lens Navigator.apk'
    if ($LASTEXITCODE) { throw 'Browser installation failed' }
    & $adb -s $serial install -r app\build\outputs\apk\androidTest\debug\app-debug-androidTest.apk
    if ($LASTEXITCODE) { throw 'Test installation failed' }
    $result = & $adb -s $serial shell am instrument -w dev.rokid.browser.test/de.baumann.browser.BrowserSmokeTest
    $result | Write-Output
    if ($LASTEXITCODE -or -not ($result -match '^PASS:')) {
        if (Confirm-Preview) {
            & $adb -s $serial shell dumpsys window | Select-String 'mCurrentFocus|mFocusedApp'
            & $adb -s $serial logcat -d -b crash -t 65
        }
        throw 'Browser smoke test failed'
    }
} finally {
    if ($started) {
        if (Confirm-Preview) { & $adb -s $serial emu kill }
        for ($attempt = 0; $attempt -lt 30; $attempt++) {
            if (!(Get-PreviewProcesses)) { break }
            Start-Sleep -Seconds 1
        }
        if (Get-PreviewProcesses) {
            Write-Warning "The $avd process is still running. Inspect serial $serial before using it again."
        } else {
            Write-Output "$avd stopped. Its saved disk was preserved."
        }
    }
    $env:ANDROID_HOME = $originalSdk
    Pop-Location
}
