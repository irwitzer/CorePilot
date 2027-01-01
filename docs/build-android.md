# Build OwlSwitch for Android

OwlSwitch uses Kotlin, Jetpack Compose and a Rust library. The Android Gradle project builds the native library and generates the Kotlin bindings. Start in the repository root.

## Requirements

- Install JDK 21, [Android SDK tools](https://developer.android.com/studio) and [rustup](https://rustup.rs/). Set `JAVA_HOME` and `ANDROID_HOME`. Put `sdkmanager` and `adb` on your PATH.
- Use the versions in [the tool list](../.build-tool-versions) and [Android build file](../android/app/build.gradle.kts). In Android Studio, install the matching SDK platform, build tools and side-by-side NDK. From a shell you can use the following commands.

```sh
sdkmanager "platforms;android-37.2" "build-tools;37.0.0" "ndk;30.0.16248370" "platform-tools"
sdkmanager --licenses
export ANDROID_NDK_HOME="$ANDROID_HOME/ndk/30.0.16248370"
rustup toolchain install 1.100.1 --profile minimal
rustup override set 1.100.1
rustup target add aarch64-linux-android x86_64-linux-android
cargo install cargo-ndk --version 4.1.2
```

These examples use a POSIX shell. On Windows set the environment variables for your shell and use `gradlew.bat`.

## Build and install

```sh
cd android
./gradlew :app:assembleArm64-v8aDebug
adb -s SERIAL install -r app/build/outputs/apk/arm64-v8a/debug/app-arm64-v8a-debug.apk
```

Replace `SERIAL` with the intended device from `adb devices`. Debug builds use `com.oppzippy.openscq30.debug`. Updating in place requires the same signing key. Keep your local debug key if you need repeatable updates.

The [manual Android workflow](https://github.com/irwitzer/OwlSwitch/actions/workflows/build.yml) produces a temporary ARM64 debug APK. Its runner can use a different key on each run. It does not publish releases.

## Optional Google Drive backups

Local backups work without Google services. For direct Drive access, use a device with Google Play services and [configure an Android OAuth client](https://developers.google.com/workspace/guides/create-credentials) in a Google Cloud project you control.

1. Enable the Google Drive API. Configure Google Auth Platform branding, audience and contact details. If the external app is in testing, add the Google accounts that will test it.
2. In Data Access, add [drive.file](https://developers.google.com/workspace/drive/api/guides/api-specific-auth). Register the installed application ID and its signing certificate SHA-1 as an Android client. Run `./gradlew :app:signingReport` from `android` for local builds. Register each package and signing certificate combination separately. Keep the same Cloud project across installations. No client secret belongs in the APK.
3. In Backup & restore, select Google Drive and connect the account. The [Android authorization flow](https://developer.android.com/identity/authorization) runs only when Drive is requested. New copies go in the visible OwlSwitch folder in My Drive. A pre-existing folder created outside the app may be invisible to this scope. Use Restore backup for older files via Android’s file picker.
4. Test manual and weekly copies separately. Each schedule checks for changes when the app is open. If access expires, choose Authorize again. Disconnecting stops the Drive schedule and requests revocation. Copies stay in Drive. Account grants and weekly passwords do not travel with the archive.

## Checks

The [checks workflow](https://github.com/irwitzer/OwlSwitch/actions/workflows/test.yml) runs for pushes and pull requests to `main`. From the repository root, run the [standalone checks](adding-devices.md#checks-for-a-standalone-checkout). For UI tests, use a disposable x86_64 emulator. From `android`, run `./gradlew :app:connectedX86_64DebugAndroidTest` with that emulator as the only connected test target. Hardware validation follows the [Bluetooth test plan](bluetooth-tests.md).

The optional [browser prototype](../interface/index.html) is an earlier German interaction study with simulated data. Open a local copy in a browser. It has no Bluetooth access. With Chrome and Playwright installed, run `node tests/interface.cjs` from the repository root.

The maintainer’s Windows workspace also uses `python -I -B tests/check.py` to validate the surrounding directories. A standalone checkout needs only the repository checks above.
