# Invisible Locker V3.1

Offline-first, vibrant animated Android Allowlist Focus & Digital Wellbeing application built with Kotlin, Jetpack Compose, Material 3, Room, DataStore, and WorkManager.

## V3.1 Key Capabilities
- **Allowlist Focus Mode (Core Paradigm Shift)**:
  - During an active focus session, **ONLY** the apps selected in your active Focus Profile remain usable — **all other non-essential apps are blocked**.
  - **Mode A (Allowlist App Guard)**: Keeps your normal launcher while blocking all unselected apps via `InvisibleLockerAccessibilityService`.
  - **Mode B (Dedicated Focus Home Launcher)**: Sets `LauncherActivity` (`CATEGORY_HOME`) as Default Launcher and switches into a **Dedicated Focus Home Screen** showing **only** your allowed session apps, essential Call/Wi-Fi/Bluetooth shortcuts, and live countdown until deadline expiry. Switching Home launcher / Role settings is locked mid-session.
  - **V3.1 Reliability Fix**: Eliminated a SQLite `REPLACE` cascade-delete issue in Room `LockSessionDao` so allowed focus apps are never cleared during clock reconciliation and always display and launch smoothly on Dedicated Focus Home Mode.
- **Instant Boot Recovery & One-Time Onboarding**:
  - Automatically resumes active focus sessions, Keep-Alive service, and deadline alarms immediately upon device startup (`BOOT_COMPLETED`, `USER_UNLOCKED`, `QUICKBOOT_POWERON`, `MY_PACKAGE_REPLACED`) and app process start.
  - Strictly one-time initial onboarding: once completed, the setup wizard will never reappear on cold start, process kill, reboot, or app updates.
- **Strict Pre-Start Permission Gate**:
  - Before any session can start, Invisible Locker verifies **Accessibility Service**, **Device Admin Uninstall Protection**, **Notifications**, and (in Mode B) **Default Home Launcher**.
  - **Battery Unrestricted & Background Usage** (`PowerManager.isIgnoringBatteryOptimizations` + `!ActivityManager.isBackgroundRestricted`) is **optional (recommended)** — users can enter and start sessions even without granting it.
  - Missing required permissions block session launch with 1-tap Grant actions inside Timer Setup.
- **Background Reliability & Keep-Alive Engine**:
  - Runs `SessionKeepAliveService` (`foregroundServiceType="specialUse"`) throughout active timers so OEM battery managers do not terminate the Accessibility guard.
  - Opens App Info -> Battery (`ACTION_APPLICATION_DETAILS_SETTINGS`) directly so users can select **Unrestricted** background usage cleanly without restricted permissions.
- **Strict Non-Cancellable Timer & Mandatory Settings Lock**:
  - Active timers cannot be cancelled early before `deadlineEpochMillis`.
  - **Android Settings, Role/Default-Home pickers, and Package Installer** are **always locked** during every active timer (with safe connectivity panels allowed).
  - Uses Device Admin (`LockerDeviceAdminReceiver` / `BIND_DEVICE_ADMIN`) — no Device Owner, no Root, no ADB.
- **Always-Allowed Essential Exemptions**:
  - **Wi-Fi**, **Bluetooth**, **Mobile Data**, **Default Caller / Dialer**, **Emergency Calls**, **Quick Settings (`SystemUI`)**, **Active Keyboards (`IME`)**, **WebView/Resolver/DocumentsUI helpers**, and runtime **Permission Prompts (`GrantPermissionsActivity`)** always stay functional.
- **Full Bilingual UI, Privacy Policy, Terms & Support**:
  - Complete **English / বাংলা** support, animated onboarding with full Terms & Privacy Policy, in-app Legal & Developer Info screens, and a non-intrusive once-per-day support dialog.
  - **Developer**: Muhammed Omor (`muhammedomor.dev@gmail.com`)
  - **Source Code**: https://github.com/omor-com/InvisibleLocker
  - **Support / Donate**: https://www.supportkori.com/muhammedomor

## Google Play Policy Compliance
- Uses narrow `<queries>` intent filters (`MAIN/LAUNCHER`, `MAIN/HOME`, and `ACTION_DIAL`) — never requests `QUERY_ALL_PACKAGES`, `SYSTEM_ALERT_WINDOW`, or `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`.
- `canRetrieveWindowContent="false"` — inspects only window package/class transitions (`typeWindowStateChanged`) and never reads typed text, passwords, notifications, or screen contents.
- `SessionKeepAliveService` declares `foregroundServiceType="specialUse"` with `PROPERTY_SPECIAL_USE_FGS_SUBTYPE`.

## Building APK via GitHub Actions & AndroidForge
1. **Direct GitHub Actions (`.github/workflows/build-android.yml`)**:
   - Push this project to GitHub and open **Actions** -> **Build Invisible Locker V3.1 APK** -> **Run workflow**.
   - Download the **InvisibleLocker-V3.1-APKs** artifact (`InvisibleLocker-V3.1-debug.apk`).
   - To also build Play Store release artifacts (`InvisibleLocker-V3.1-release.apk` / `InvisibleLocker-V3.1-release.aab`), configure `KEYSTORE_BASE64`, `STORE_PASSWORD`, and `KEY_PASSWORD` in GitHub Repository Secrets.
2. **Professional-X/AndroidForge (`InvisibleLocker-V3.1-AndroidForge.zip`)**:
   - Upload `InvisibleLocker-V3.1-AndroidForge.zip` to AndroidForge and choose **Debug** (`assembleDebug`) for an immediately installable APK.

## Local CLI Commands
```bash
gradle :app:assembleDebug
gradle :app:testDebugUnitTest
```
