# Build Notes — Invisible Locker V2

## Toolchain & Identifiers
- **Application Name**: Invisible Locker (`V2.0`)
- **Application ID**: `com.invisiblelocker.app`
- **Namespace**: `com.example`
- **Compile SDK**: 36 (`minorApiLevel = 1`)
- **Target SDK**: 36
- **Min SDK**: 24
- **Java Toolchain**: Temurin JDK 21 (bytecode compatibility 11)
- **Gradle / AGP**: Gradle `9.3.1` / AGP `9.1.1` / Kotlin `2.4.21`
- **Database**: Room (`version = 2`, `MIGRATION_1_2` lossless upgrade)

## V2 Manifest & Service Components
- `com.example.platform.accessibility.InvisibleLockerAccessibilityService` (`BIND_ACCESSIBILITY_SERVICE`, `accessibility_service_config.xml` with `canRetrieveWindowContent="false"`)
- `com.example.platform.devicepolicy.LockerDeviceAdminReceiver` (`BIND_DEVICE_ADMIN`, `res/xml/device_admin_policies.xml` minimal uninstall protection — no Device Owner, no root, no wipe)
- `com.example.feature.blocking.BlockingActivity` (pure monochrome blocking guard for locked vault apps & guarded Settings/Uninstaller, with quick shortcuts to Wi-Fi/Data, Bluetooth, and Default Caller)
- `com.example.feature.launcher.LauncherActivity` (`CATEGORY_HOME`, optional Mode B monochrome Home launcher)
- `com.example.platform.alarms.DeadlineAlarmReceiver` & `BootRecoveryReceiver` (`BOOT_COMPLETED`, `TIME_SET`, `TIMEZONE_CHANGED`, `MY_PACKAGE_REPLACED`)

## GitHub Actions & AndroidForge Packaging Notes
- **`.github/workflows/build-android.yml`**: Ready-to-run workflow targeting `ubuntu-latest`, JDK 21, Android SDK 36, automatic `debug.keystore` + `.env` bootstrap, JVM unit tests, `:app:assembleDebug`, and optional Play Store `:app:assembleRelease` / `:app:bundleRelease` when `KEYSTORE_BASE64`, `STORE_PASSWORD`, and `KEY_PASSWORD` secrets are set.
- **`InvisibleLocker-V2-AndroidForge.zip`**: Contains root `gradlew` (Unix executable `0755`, LF line endings), `gradle/wrapper/`, `.github/workflows/build-android.yml`, `debug.keystore`, `.env.example`, `.env`, `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `app/`, and documentation files. Select **Debug** (`assembleDebug`) on AndroidForge for an immediately installable APK without custom keystore secrets.
- **Play Store Release Signing**: Configure `KEYSTORE_PATH` (or `KEYSTORE_BASE64` in GitHub Secrets), `STORE_PASSWORD`, and `KEY_PASSWORD` (`upload` alias) for `assembleRelease` / `bundleRelease`.
- **Robolectric Offline Note**: `ExampleRobolectricTest` compiles in offline environments, while executing it requires network access or cached Robolectric `android-all` SDK 36 artifacts.
