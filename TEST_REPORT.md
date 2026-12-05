# Test Report — Invisible Locker V3

## 1. Build Verification (Executed)
- **Full Debug APK Build (`compile_applet`)**: **PASSED**
  - Verified Kotlin compilation, vibrant animated Jetpack Compose V3 UI, KSP Room v2 (`MIGRATION_1_2`) code generation, Navigation Compose `@Serializable` route processing, `SessionKeepAliveService` (`specialUse` FGS) & `LockerDeviceAdminReceiver` manifest merging, bilingual resources (`values` + `values-bn`), and adaptive launcher icon packaging.

---

## 2. Executed Local Unit & Robolectric Tests (20 / 20 PASSED)
Command executed cleanly in this build environment:
```bash
gradle :app:testDebugUnitTest --no-daemon
```

| Test Suite | Tests | Result | Verified Behaviors |
| --- | --- | --- | --- |
| `TimerLogicTest` | 3 | **PASSED** | All 8 presets (`15m, 30m, 1h, 2h, 4h, 8h, 12h, 24h`), custom hours/minutes min/max validation, deadline calculation, countdown & duration formatting |
| `VaultDomainLogicTest` | 2 | **PASSED** | Vault display states (`READY`, `LOCKED`, `RESTORING`, `NEEDS_ATTENTION`), editability rules, and persisted `EnforcementMode` / `SessionStatus` `fromPersisted()` mappings |
| `SessionCoordinatorTest` | 7 | **PASSED** | Enforces V3 Strict Pre-Start Permission Gate (Accessibility, Device Admin, Notifications, Mode B Default Home Launcher) while confirming Battery Unrestricted stays **optional**; prevents overlapping active sessions; rolls back partial failures cleanly; supports `scheduledStartEpochMillis` and missing/uninstalled apps on restoration; transitions incomplete restorations (`RECOVERING` -> `FAILED`); rejects early `safeEndSession()` before `deadlineEpochMillis` and restores cleanly after `deadlineEpochMillis` |
| `ProtectionExemptionTest` | 4 | **PASSED** | Verifies Wi-Fi, Bluetooth, Mobile Data, Hotspot/Tethering, and Internet panels stay allowed; verifies Settings Home, App Info, Manage Applications, Device Admin, Accessibility, Home/Role pickers, and PackageInstaller stay blocked mid-session; verifies `GrantPermissionsActivity` prompts stay allowed while full Permission Controller screens stay blocked; verifies `SystemUI`, Bluetooth, NetworkStack, Phone/Telecom, Emergency, and Dialer packages stay permanently exempt |
| `ExampleRobolectricTest` | 3 | **PASSED** | Verifies `app_name` (`Invisible Locker`), multi-vault assignment & unlocked deletion via `RoomVaultRepository`, and lossless Room `MIGRATION_1_2` schema migration (with all indices verified) |
| `ExampleUnitTest` | 1 | **PASSED** | Baseline JVM test sanity check |

**Total Executed Unit & Robolectric Tests**: **20 / 20 PASSED**

---

## 3. Real-Device / Manual QA Checklist (Target Devices Android 7–16)
Because this build container provides no ADB or streaming emulator access to the agent, verify the following hardware/OS-specific behaviors on a physical Android device:
- [ ] Attempt to start a session with any required permission missing -> Timer Setup Pre-Start Gate blocks start and launches the exact permission screen (including App Info -> Battery -> Unrestricted).
- [ ] Start a Mode A session -> ONLY profile-selected allowed apps + Calls/Wi-Fi/Bluetooth/Data/Keyboard work; all other installed apps and Android Settings/Uninstaller redirect to `BlockingActivity`.
- [ ] Start a Mode B session with Invisible Locker Home as Default Launcher -> Home screen displays ONLY allowed session apps + essential shortcuts, hides Home Settings switch, and blocks Role/Default Home settings until countdown expires.
- [ ] Keep screen locked / backgrounded during timer -> `SessionKeepAliveService` persistent notification stays active and prevents OEM battery killer from stopping Accessibility Guard.
- [ ] Confirm once-per-day non-intrusive Donate popup (`supportkori.com/muhammedomor`) appears post-onboarding, links cleanly, and respects "Skip" for 24 hours.
