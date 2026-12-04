# Invisible Locker V2

Offline-first, pure monochrome (black & white) Android digital-wellbeing vault application built with Kotlin, Jetpack Compose, Material 3, Room, DataStore, and WorkManager.

## V2 Key Capabilities
- **Strict Non-Cancellable Focus Timer**:
  - Once an active focus session starts, the timer **cannot** be cancelled or ended early before its scheduled `deadlineEpochMillis`.
  - Presets: `15m`, `30m`, `1h`, `2h`, `4h`, `8h`, `12h`, `24h` plus Custom (`Hours` + `Minutes`) and optional scheduled delayed start.
  - Persists `startedAtEpochMillis`, `deadlineEpochMillis`, and `scheduledStartEpochMillis` in Room (`version = 2` with `MIGRATION_1_2`), reconciled via foreground ticker, `AlarmManager`, `WorkManager` (`RestorationWorker`), and `BootRecoveryReceiver`.
- **Device Admin Uninstall Protection + Mid-Session Settings Lock**:
  - Uses standard Android **Device Admin** (`LockerDeviceAdminReceiver` / `BIND_DEVICE_ADMIN`) — no Device Owner, no Root, no ADB — so users cannot directly delete/uninstall Invisible Locker while active.
  - **Mode A (Accessibility App Guard)**: Detects foreground app launches via `AccessibilityService` (`InvisibleLockerAccessibilityService`, `canRetrieveWindowContent="false"`) and displays `BlockingActivity`.
  - During an active session, **Android Settings & App Uninstaller** are also guarded (`blockSettingsDuringSession`) so protection cannot be disabled mid-countdown.
  - **Mode B (Optional Monochrome Home Launcher)**: Lightweight `LauncherActivity` (`CATEGORY_HOME`) that hides active vault apps inside Invisible Locker's own Home drawer until the timer expires.
- **Always-Allowed Essential Exemptions**:
  - **Wi-Fi**, **Bluetooth**, **Mobile Data**, **Default Caller / Phone Dialer**, **Emergency Calls**, **Quick Settings (`SystemUI`)**, **Input Keyboards**, and the **Active Launcher** are never blockable in vaults and remain accessible via quick-launch buttons even if Settings is guarded.
- **Vault Management & Bilingual UI**:
  - Multi-vault creation, renaming, deletion (when unlocked), independent per-vault app lists, search, Select All Eligible, Deselect All.
  - Instant in-app **English / বাংলা** switching and system/light/dark pure monochrome themes.

## Google Play Policy Compliance
- Uses narrow `<queries>` intent filters (`MAIN/LAUNCHER`, `MAIN/HOME`, and `ACTION_DIAL`) — never requests `QUERY_ALL_PACKAGES` or `SYSTEM_ALERT_WINDOW`.
- `POST_NOTIFICATIONS` is requested strictly on explicit user interaction.
- Accessibility Service inspects only window package/class transitions (`typeWindowStateChanged`) and never reads typed text, passwords, notifications, or screen contents.

## Building APK via GitHub Actions & AndroidForge
1. **Direct GitHub Actions (`.github/workflows/build-android.yml`)**:
   - Push this project to GitHub and open the **Actions** tab -> **Build Invisible Locker V2 APK** -> **Run workflow**.
   - Download the **InvisibleLocker-V2-APKs** artifact (`InvisibleLocker-V2-debug.apk`) directly to your phone.
   - To also build Play Store release artifacts (`app-release.apk` / `app-release.aab`), configure `KEYSTORE_BASE64`, `STORE_PASSWORD`, and `KEY_PASSWORD` in GitHub Repository Secrets.
2. **Professional-X/AndroidForge (`InvisibleLocker-V2-AndroidForge.zip`)**:
   - Upload `InvisibleLocker-V2-AndroidForge.zip` to [AndroidForge](https://github.com/Professional-X/AndroidForge) and choose **Debug** (`assembleDebug`) to produce a ready-to-install APK immediately with zero extra configuration (includes `gradlew` executable wrapper and `debug.keystore`).

## Local CLI Commands
```bash
gradle :app:assembleDebug
gradle :app:testDebugUnitTest --tests "com.example.TimerLogicTest" --tests "com.example.VaultDomainLogicTest" --tests "com.example.SessionCoordinatorTest" --tests "com.example.ExampleUnitTest"
```
