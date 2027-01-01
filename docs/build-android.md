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

## Checks

The [checks workflow](https://github.com/irwitzer/OwlSwitch/actions/workflows/test.yml) runs for pushes and pull requests to `main`. From the repository root, run the [standalone checks](adding-devices.md#checks-for-a-standalone-checkout). For UI tests, use a disposable x86_64 emulator. From `android`, run `./gradlew :app:connectedX86_64DebugAndroidTest` with that emulator as the only connected test target. Hardware validation follows the [Bluetooth test plan](bluetooth-tests.md).

The optional [browser prototype](../interface/index.html) is an earlier German interaction study with simulated data. Open a local copy in a browser. It has no Bluetooth access. With Chrome and Playwright installed, run `node tests/interface.cjs` from the repository root.

The maintainer’s Windows workspace also uses `python -I -B tests/check.py` to validate the surrounding directories. A standalone checkout needs only the repository checks above.
