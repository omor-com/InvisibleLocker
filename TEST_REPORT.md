# Test Report — Invisible Locker V2

## 1. Build Verification (Executed)
- **Full Debug APK Build (`compile_applet`)**: **PASSED**
  - Verified Kotlin compilation, Jetpack Compose UI, KSP Room v2 (`MIGRATION_1_2`) code generation, Navigation Compose `@Serializable` route processing, Device Admin (`LockerDeviceAdminReceiver`) manifest + XML policy merging, resource merging (`values` + `values-bn` + adaptive launcher icons + bundled fonts), and AndroidManifest validation.

---

## 2. Executed Local JVM Unit Tests (PASSED)
Command executed cleanly in this build environment:
```bash
gradle :app:testDebugUnitTest \
  --tests "com.example.TimerLogicTest" \
  --tests "com.example.VaultDomainLogicTest" \
  --tests "com.example.SessionCoordinatorTest" \
  --tests "com.example.ProtectionExemptionTest" \
  --tests "com.example.ExampleUnitTest"
```

| Test Suite | Tests | Result | Verified Behaviors |
| --- | --- | --- | --- |
| `TimerLogicTest` | 3 | **PASSED** | All 8 V2 presets (`15m, 30m, 1h, 2h, 4h, 8h, 12h, 24h`), custom hours/minutes min/max validation, deadline calculation, countdown & duration formatting |
| `VaultDomainLogicTest` | 2 | **PASSED** | Vault display states (`READY`, `LOCKED`, `RESTORING`, `NEEDS_ATTENTION`), editability rules, and V1->V2 `EnforcementMode` / `SessionStatus` `fromPersisted()` mappings |
| `SessionCoordinatorTest` | 6 | **PASSED** | Refuses starting App Guard when AccessibilityService is disabled; prevents overlapping active sessions across multiple vaults containing the same package; rolls back partial failures cleanly to `FAILED`; supports `scheduledStartEpochMillis` and missing/uninstalled apps on restoration; transitions incomplete restorations (`RECOVERING` -> `FAILED`); detects mid-session guard loss (Settings Guard), **rejects early `safeEndSession()` before `deadlineEpochMillis`**, and restores cleanly after `deadlineEpochMillis` |
| `ProtectionExemptionTest` | 3 | **PASSED** | Verifies Wi-Fi, Bluetooth, Mobile Data, Hotspot/Tethering, and Internet panels stay allowed; verifies Settings Home, App Info, Manage Applications, Device Admin, Accessibility, Security, and PackageInstaller are blocked mid-session; verifies `SystemUI`, Bluetooth, NetworkStack, Phone/Telecom, Emergency, and Dialer packages stay permanently exempt |
| `ExampleUnitTest` | 1 | **PASSED** | Baseline JVM test sanity check |

**Total Executed JVM Unit Tests**: **15 / 15 PASSED**

---

## 3. Robolectric Tests (`ExampleRobolectricTest`) — Offline Environment Limitation
- `ExampleRobolectricTest` compiles cleanly with KSP and Kotlin unit-test compilation (`compileDebugUnitTestKotlin` passed).
- Executing `gradle :app:testDebugUnitTest --tests "com.example.ExampleRobolectricTest"` in this isolated build container fails during Robolectric initialization at `MavenArtifactFetcher.java:129` (`IOException` via `HttpURLConnection`) because the container blocks outbound network access needed to download Robolectric's SDK 36 `android-all` artifact.
- **Included Robolectric Tests (Ready for networked CI / local Android Studio)**:
  1. Application name string resource verification (`Invisible Locker`)
  2. Multi-vault assignment & unlocked non-empty deletion via `RoomVaultRepository`
  3. Lossless Room `MIGRATION_1_2` test (populates V1 SQLite schema + legacy `RECOVERY_REQUIRED` / `LAUNCHER_VAULT` rows and verifies lossless upgrade to V2)

---

## 4. Real-Device / Manual QA Checklist (Pending Physical/Emulator Runner)
Because this build container provides no ADB or streaming emulator access to the agent, the following platform integration scenarios must be verified on target devices (Android 10–16):
- [ ] Activate **Device Admin Uninstall Protection** in Permission Center / Uninstall & Settings Guard -> verify uninstalling Invisible Locker is blocked until Device Admin is explicitly deactivated.
- [ ] Enable `Invisible Locker App Guard` in Android Accessibility Settings -> Permission Center immediately displays `Enabled` with verification timestamp.
- [ ] Start a timed vault session -> verify there is **no cancel/stop option** anywhere in Active Session, History, or Protection screens until the countdown expires.
- [ ] Launch a locked vault app or open Android Settings / App Uninstaller mid-session -> `BlockingActivity` displays monochrome guard screen with countdown and quick-launch buttons for **Wi-Fi / Data**, **Bluetooth**, and **Phone / Calls**.
- [ ] Verify Wi-Fi settings, Bluetooth settings, Mobile Data settings, Quick Settings shade, Incoming/Outgoing Phone Calls (Default Dialer), Emergency Dialer, and Keyboard remain accessible during an active session.
- [ ] Optional Mode B Home Launcher (`LauncherActivity`): set as default Home app -> active vault apps remain hidden in launcher drawer until deadline expires -> restored automatically at expiry.
- [ ] Reboot device & change system timezone while a session is active -> `BootRecoveryReceiver` + `RestorationWorker` preserve stored deadline and reconcile on wakeup.
- [ ] Switch language (`English` <-> `বাংলা`) across Home, Vaults, Timer Setup, Active Session, History, Permission Center, and Settings.
