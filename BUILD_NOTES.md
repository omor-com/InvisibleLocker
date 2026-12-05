# Build Notes — Invisible Locker V3.1

## Toolchain & Identifiers
- **Application Name**: Invisible Locker (`V3.1`, `versionCode = 4`)
- **Application ID**: `com.invisiblelocker.app`
- **Namespace**: `com.example`
- **Compile SDK**: 36 (`minorApiLevel = 1`)
- **Target SDK**: 36
- **Min SDK**: 24
- **Java Toolchain**: Temurin JDK 21 (bytecode compatibility 11)
- **Gradle / AGP**: Gradle `9.3.1` / AGP `9.1.1` / Kotlin `2.4.21`
- **Database**: Room (`version = 2`, `MIGRATION_1_2` lossless upgrade with all table indices preserved; non-destructive `INSERT IGNORE` + `UPDATE` in `LockSessionDao.upsertSession`)

## V3.1 Manifest & Service Components
- `com.example.platform.accessibility.InvisibleLockerAccessibilityService` (`BIND_ACCESSIBILITY_SERVICE`, `canRetrieveWindowContent="false"` — O(1) Allowlist engine with vault-fallback protection blocking non-selected apps and always locking Android Settings / Home-Role switchers / Package Installer during active timers)
- `com.example.platform.restoration.SessionKeepAliveService` (`FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_SPECIAL_USE` + `PROPERTY_SPECIAL_USE_FGS_SUBTYPE` — keeps active session monitoring alive across OEM battery restrictions)
- `com.example.platform.devicepolicy.LockerDeviceAdminReceiver` (`BIND_DEVICE_ADMIN`, `res/xml/device_admin_policies.xml` minimal uninstall protection — no Device Owner, no root, no wipe)
- `com.example.feature.blocking.BlockingActivity` (vibrant V3.1 blocking guard showing live countdown, quick-launch shortcuts for allowed apps, and Wi-Fi/Data, Bluetooth, and Phone shortcuts)
- `com.example.feature.launcher.LauncherActivity` (`CATEGORY_HOME`, Mode B Dedicated Focus Home displaying ONLY allowed session apps + essential shortcuts while timer is active)
- `com.example.platform.alarms.DeadlineAlarmReceiver` & `BootRecoveryReceiver` (`BOOT_COMPLETED`, `USER_UNLOCKED`, `QUICKBOOT_POWERON`, `TIME_SET`, `TIMEZONE_CHANGED`, `MY_PACKAGE_REPLACED` with immediate `goAsync()` reconciliation + WorkManager fallback)

## GitHub Actions & AndroidForge Packaging Notes
- **`.github/workflows/build-android.yml`**: Ready-to-run workflow targeting `ubuntu-latest`, JDK 21, pre-installed Android SDK + SDK 36, automatic `debug.keystore` + `.env` bootstrap, full `:app:testDebugUnitTest` verification, `:app:assembleDebug`, and optional Play Store `:app:assembleRelease` / `:app:bundleRelease` when `KEYSTORE_BASE64`, `STORE_PASSWORD`, and `KEY_PASSWORD` secrets are configured.
- **`InvisibleLocker-V3.1-AndroidForge.zip`**: Contains root `gradlew` (Unix executable `0755`, LF line endings), `gradle/wrapper/`, `.github/workflows/build-android.yml`, `debug.keystore`, `.env.example`, `.env`, `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `app/`, and documentation files.
