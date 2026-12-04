# Invisible Locker

Offline-first monochrome Android focus vault and app locker built with Kotlin, Jetpack Compose, Material 3, Room, DataStore, and WorkManager.

## Key Features
- **Honest Two-Mode Capability Model**:
  - **Mode A (In-App Vault Hiding)**: Works on any ordinary installation. Hides selected apps inside Invisible Locker's own app shelf during active timers while clearly disclosing that system launchers and Android Settings remain accessible.
  - **Mode B / B+ (Device Owner Suspension / Hiding)**: Uses `DevicePolicyManager.setPackagesSuspended()` / `setApplicationHidden()` strictly when verified Device Owner authority is active on a managed/dedicated device.
- **Persisted Deadline Timers**: Stores `startedAtEpochMillis` and `deadlineEpochMillis` in Room rather than relying on in-memory countdowns.
- **Verified Package-by-Package Restoration**: Records each package's pre-session state, rolls back partial lock failures cleanly, handles uninstalled packages, and notifies if manual attention is needed.
- **Zero Cloud / Zero Tracking**: No accounts, analytics, ads, or network permissions.

## Google Play Policy Compliance
- Uses narrow `<queries>` intent filters (`MAIN/LAUNCHER` and `MAIN/HOME`) instead of `QUERY_ALL_PACKAGES`.
- Requests `POST_NOTIFICATIONS` only when the user enables notifications.
- Uses `SCHEDULE_EXACT_ALARM` with safe WorkManager + `setAndAllowWhileIdle` fallback.
- Excludes critical system packages, active launcher, keyboards, accessibility services, Settings, and emergency calling.

## Building
```bash
gradle :app:testDebugUnitTest
gradle :app:assembleDebug
```
Release APK / AAB builds can be generated with your Play signing configuration via Android Studio or Gradle (`assembleRelease` / `bundleRelease`).
