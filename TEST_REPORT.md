# Test Report — Invisible Locker V3.1

## 1. Build Verification (Executed)
- **Full Debug APK Build (`compile_applet`)**: **PASSED**
  - Verified Kotlin compilation, vibrant animated Jetpack Compose V3.1 UI, KSP Room v2 (`MIGRATION_1_2` + non-destructive `upsertSession` transaction) code generation, Navigation Compose `@Serializable` route processing, `SessionKeepAliveService` (`specialUse` FGS), `BootRecoveryReceiver` (`BOOT_COMPLETED`, `USER_UNLOCKED`, `QUICKBOOT_POWERON`, `MY_PACKAGE_REPLACED`), `LockerDeviceAdminReceiver` manifest merging, bilingual resources (`values` + `values-bn`), and adaptive launcher icon packaging.

---

## 2. Executed Local Unit & Robolectric Tests (23 / 23 PASSED)
Command executed cleanly in this build environment:
```bash
gradle :app:testDebugUnitTest --no-daemon
```

| Test Suite | Tests | Result | Verified Behaviors |
| --- | --- | --- | --- |
| `TimerLogicTest` | 3 | **PASSED** | All 8 presets (`15m, 30m, 1h, 2h, 4h, 8h, 12h, 24h`), custom hours/minutes min/max validation, deadline calculation, countdown & duration formatting |
| `VaultDomainLogicTest` | 2 | **PASSED** | Vault display states (`READY`, `LOCKED`, `RESTORING`, `NEEDS_ATTENTION`), editability rules, and persisted `EnforcementMode` / `SessionStatus` `fromPersisted()` mappings |
| `SessionCoordinatorTest` | 8 | **PASSED** | Enforces V3.1 Pre-Start Permission Gate (Accessibility, Device Admin, Notifications, Mode B Default Home Launcher) while confirming Battery Unrestricted stays **optional**; prevents overlapping active sessions; rolls back partial failures cleanly; supports `scheduledStartEpochMillis` and missing/uninstalled apps on restoration; transitions incomplete restorations (`RECOVERING` -> `FAILED`); rejects early `safeEndSession()` before `deadlineEpochMillis`; preserves `appResults` across clock reconciliation and auto-heals empty `appResults` from vault |
| `ProtectionExemptionTest` | 4 | **PASSED** | Verifies Wi-Fi, Bluetooth, Mobile Data, Hotspot/Tethering, and Internet panels stay allowed; verifies Settings Home, App Info, Manage Applications, Device Admin, Accessibility, Home/Role pickers, and PackageInstaller stay blocked mid-session; verifies `GrantPermissionsActivity` prompts stay allowed while full Permission Controller screens stay blocked; verifies `SystemUI`, Bluetooth, NetworkStack, Phone/Telecom, Emergency, and Dialer packages stay permanently exempt |
| `ExampleRobolectricTest` | 5 | **PASSED** | Verifies `app_name` (`Invisible Locker`), multi-vault assignment & unlocked deletion via `RoomVaultRepository`, lossless Room `MIGRATION_1_2` schema migration, non-destructive `LockSessionDao.upsertSession` preserving `session_app_results`, and synchronous one-time onboarding persistence |
| `ExampleUnitTest` | 1 | **PASSED** | Baseline JVM test sanity check |

**Total Executed Unit & Robolectric Tests**: **23 / 23 PASSED**

---

## 3. Real-Device / Manual QA Checklist (Target Devices Android 7–16)
Because this build container provides no ADB or streaming emulator access to the agent, verify the following hardware/OS-specific behaviors on a physical Android device:
- [ ] Complete onboarding once, force-stop and reopen app (and reboot device) -> onboarding steps never appear again.
- [ ] Start a Mode B session with Invisible Locker Home as Default Launcher -> Focus Home immediately shows the exact count and icons of selected allowed focus apps + essential shortcuts, and tapping any allowed app launches it cleanly without bouncing back to `BlockingActivity`.
- [ ] Reboot device while a focus session is active -> immediately after Android finishes booting/unlocking, `BootRecoveryReceiver` restores `SessionKeepAliveService`, deadline alarm, and active guard without opening the app manually.
- [ ] Start a session without Battery Unrestricted granted -> Timer Setup allows starting normally (while still offering optional 1-tap Unrestricted setup).
