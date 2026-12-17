# Building Lens Navigator from the included source

Extract `assets/source.zip` from the APK with a ZIP tool or choose **Settings →
About → Open-source licenses → Save source to Downloads**. Unpack the source
ZIP into a short writable path. No GitHub account or Git checkout is needed.

Install JDK 17 and the Android SDK with platform 37, NDK 28.2.13676358 and
CMake 3.22.1. Set `ANDROID_HOME` to the SDK directory. The wrapper downloads
Gradle and the dependencies declared in the Gradle scripts on the first build.
The native source for whisper.cpp v1.8.3 (2eeeba56e9edd762b4b38467bab96c2517163158)
and ggml is included. Voice models are optional downloads at runtime.

Run `gradlew.bat :app:assembleDebug` on Windows or
`sh gradlew :app:assembleDebug` on macOS or Linux. The debug APK is
`app/build/outputs/apk/debug/Lens Navigator.apk`. Install it with the Android
package installer. Android requires the same signing key to update an existing
installation. To keep a differently signed installation and its data, change
`applicationId` in `app/build.gradle` before building and install alongside it.

See LICENSE.md and THIRD_PARTY_NOTICES.md for terms and credits. When
redistributing a modified build, update the dated modification notice and
include any new build inputs in the source archive. For downloads, provide
the matching ZIP from `app/build/outputs/source/` alongside the APK at no
additional charge and explain that the APK also contains it.
