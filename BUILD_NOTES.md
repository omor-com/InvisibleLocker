# Build Notes — Invisible Locker

## Toolchain
- **Compile SDK**: 36
- **Target SDK**: 36
- **Min SDK**: 24
- **Package / Application ID**: `com.invisiblelocker.app`
- **Architecture**: Single-module Android Gradle project (`:app`)

## Known Platform & Testing Notes
- **Ordinary Installation (Mode A)**: Verified on standard Android devices and emulators without Device Owner privileges.
- **Device Owner Mode (Mode B / B+)**: Requires an unprovisioned/dedicated managed device provisioned via standard Android Device Owner tooling (`dpm set-device-owner com.invisiblelocker.app/com.example.platform.devicepolicy.LockerDeviceAdminReceiver`). Never factory-reset an everyday personal device just to test Device Owner mode.
- **Exact Alarms**: On Android 12+, `SCHEDULE_EXACT_ALARM` may require user approval in system settings; when unavailable, Invisible Locker discloses the limitation and schedules WorkManager + inexact `setAndAllowWhileIdle` fallbacks.
