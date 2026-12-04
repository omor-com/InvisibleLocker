# Invisible Locker
## Complete Blueprint + Master Development Prompt
**Document type:** Android project blueprint and AI coding-agent implementation prompt  
**Project:** Invisible Locker  
**Platform:** Android  
**Build pipeline:** AndroidForge → Buildable Android Project ZIP → GitHub Actions → APK  
**Language:** Kotlin  
**UI:** Jetpack Compose + Material 3  
**Design:** Strict monochrome (black, white, neutral grey)  
**Architecture direction:** Fortress Vault-inspired research, clean-room implementation  
**Status:** Implementation specification

---

# PART A — PRODUCT BLUEPRINT

## 1. Product vision

Invisible Locker is an offline-first Android utility that lets a user place selected installed apps into one or more named vaults, start a preset or custom countdown, and temporarily prevent those apps from being opened until the chosen deadline.

When the deadline is reached, the app should restore the selected apps to their previous usable state and make them available in the app's vault interface again.

The product must be honest about Android platform limitations. It must never claim an app is hidden or suspended unless the relevant Android operation has actually succeeded and been verified.

### Core product principles

1. No account or cloud service is required.
2. Core vault, timer, and history data stays on-device.
3. The app must not uninstall selected apps or delete their data.
4. A timer is represented by a persisted deadline, not only an in-memory countdown.
5. Restoration is as important as locking.
6. Unsupported device capabilities must be clearly reported.
7. The app must provide a safe recovery path for failures and device maintenance.
8. The app must not pretend to provide system-wide hiding when it only hides apps inside its own launcher/interface.

## 2. Confirmed product decisions

| Item | Decision |
|---|---|
| App display name | Invisible Locker |
| Launcher label | Invisible Locker (no shortcut alias) |
| Package ID | `com.invisiblelocker.app` |
| Programming language | Kotlin |
| UI framework | Jetpack Compose |
| UI system | Material 3 |
| Visual style | Black & White |
| Database | Room |
| Preferences | DataStore |
| Account | None |
| Core operation | Offline |
| Project delivery | Buildable Android Project ZIP |
| Build service | AndroidForge |
| Source hosting | Public GitHub repository |
| Reference project | Fortress Vault |
| Reference use | Study concepts and platform integration; do not paste its source code unchanged |
| Logo | User will attach the final monochrome crossed-out-eye logo in the coding conversation |

## 3. Critical Android capability model

Android does not allow an ordinary app to invisibly control every other app on every device. Implement two clearly separated capability modes.

### Mode A — Launcher-level hiding (ordinary installation)

- Provide an optional home-screen launcher experience only if it can be implemented reliably.
- Hide selected apps only from the Invisible Locker's own app list/launcher surface.
- Clearly disclose that another launcher, Android Settings, system search, or direct intents may still expose or open the app.
- Do not label this mode “system-wide hidden” or “fully suspended”.
- If the user keeps their existing launcher, do not claim the apps disappeared from the device's normal app drawer.
- Do not replace or disable the user's current launcher without an explicit setup flow and clear explanation.

### Mode B — Device Owner package suspension (advanced setup)

Where the app has legitimate Device Owner authority, use Android's public `DevicePolicyManager` APIs to attempt package suspension and, only where supported and required, application hiding.

- Detect Device Owner status at runtime.
- Show an explicit capability/setup screen before offering this mode.
- Use `DevicePolicyManager.setPackagesSuspended()` for package suspension.
- Check the returned failed-package list and verify the resulting state where Android exposes a reliable check.
- Consider `setApplicationHidden()` only when its documented requirements and device policy support are met.
- Exclude the Invisible Locker package itself, critical system packages, the active home/launcher package, keyboard/input methods, phone/emergency components, Settings, package installer, and any package that would make device recovery or normal operation unsafe.
- Never attempt to suspend every installed app.
- Do not revoke the selected apps' runtime permissions as a shortcut.
- Do not uninstall, clear data, disable package components indiscriminately, or modify unrelated device policies.
- Do not claim Device Owner mode is available after an ordinary APK installation. Device Owner provisioning is a special device-management setup and may require a clean/dedicated test device.
- Provide a clear warning that provisioning or removing device-owner management can have major device-management consequences. Never ask the user to factory-reset their everyday phone for a casual test.

### Capability reporting

Create a `CapabilityReport` model with at least:

- `ordinaryLauncherHidingAvailable`
- `deviceOwnerAvailable`
- `packageSuspensionAvailable`
- `applicationHidingAvailable`
- `exactAlarmAccessAvailable`
- `bootRecoveryAvailable`
- `unsupportedReasons: List<String>`

The UI must distinguish:
- Available
- Not configured
- Unsupported
- Permission required
- Operation failed
- Operation succeeded and verified

Never silently downgrade a requested strict lock to a weaker mode. Ask the user to accept the actual mode before starting a session.

## 4. User experience and navigation

Use a simple bottom navigation bar:

1. **Home**
2. **Vaults**
3. **History**
4. **Settings**

### 4.1 Onboarding / capability setup

Screens:
- Welcome
- What Invisible Locker can and cannot do
- Choose operating mode
- Device Owner status (read-only status unless a documented setup procedure is available)
- Required permissions explanation
- Recovery and limitations acknowledgement

Do not request all permissions at first launch. Request a permission only when the user starts the feature that needs it.

### 4.2 Home dashboard

Show:
- App name and monochrome logo
- Current status: Ready / Active Session / Restoration Needed / Setup Required
- Number of vaults
- Number of apps currently protected
- Active countdown card, if any
- Primary action: Create Vault
- Secondary action: View Vaults
- Recent session summary

Do not show fabricated statistics or placeholder “protected” states.

### 4.3 Vault list

Features:
- Create vault
- Rename vault
- Open vault
- Delete empty vault
- Show app count
- Show status: Ready / Locked / Restoring / Needs Attention

Rules:
- A package should belong to only one vault in Version 1 to avoid overlapping lock sessions.
- Do not allow deletion of a vault while it has an active session.
- If the user tries to edit a vault during an active session, explain that it is locked until restoration.

### 4.4 App selection

Show installed launchable apps using Android package visibility rules.

Each row:
- App icon
- App label
- Package name in an optional details view
- Selection checkbox
- Existing vault membership status
- Compatibility status

Features:
- Search
- Sort alphabetically
- Select/deselect
- Selected count
- Select only eligible apps
- Explain why an app is unavailable

Do not use broad package visibility without documenting the reason. If `QUERY_ALL_PACKAGES` is required for the intended sideloaded utility, document the privacy and distribution-policy implications. Prefer narrower `<queries>` declarations if they can satisfy the actual use case.

### 4.5 Vault detail

Show:
- Vault name
- Selected app list
- Add apps (only while unlocked)
- Remove apps (only while unlocked)
- Start Timer
- Per-app capability result

### 4.6 Timer setup

Provide both preset and custom timer modes.

Suggested presets:
- 15 minutes
- 30 minutes
- 1 hour
- 2 hours
- 5 hours
- 12 hours
- 24 hours

Custom options:
- Hours and minutes
- Validate duration boundaries
- Display exact local unlock date and time before confirmation

Before starting:
- Show selected apps
- Show the actual enforcement mode that will be used
- Show unsupported apps and failed eligibility checks
- Explain that the lock cannot be cancelled through the normal app UI
- Explain the recovery limitations
- Require a final confirmation

Never start a strict session if no selected app can be protected by the chosen mode.

### 4.7 Active locked screen

During an active session:
- Show a large countdown
- Show the exact unlock date/time
- Show vault name and protected-app count
- Show “Vault is locked until the timer ends”
- Do not show app launch buttons
- Do not show normal edit/remove controls
- Do not offer a normal early-unlock button

The strict lock requirement applies to the app's normal UI. It must not prevent device owner/admin recovery, Android Settings, emergency functions, or legitimate device maintenance. The project must not trap a user on their device.

### 4.8 Automatic restoration

At the deadline:
1. Load the persisted session.
2. Check the current time against the stored deadline.
3. Restore only packages that this app successfully changed.
4. Check every operation result.
5. Retry recoverable failures with bounded backoff.
6. Mark each package as Restored, Still Suspended, Missing, or Needs Attention.
7. Mark the session Completed only when all required restoration operations are verified.
8. Notify the user if restoration is incomplete.
9. Make the vault editable again only after its state is safe.

Never mark a session completed merely because an alarm fired.

### 4.9 History

Store:
- Session start time
- Deadline
- Completion time
- Vault name
- Number of apps
- Enforcement mode
- Restoration outcome
- Errors requiring attention

Avoid storing unnecessary personal usage data.

### 4.10 Settings

Include:
- Theme: System / Light / Dark (both light and dark remain monochrome)
- Timer defaults
- Notification preference
- Capability status
- Recovery information
- Privacy information
- Open-source acknowledgements
- App version
- Export local diagnostic report (exclude secrets and sensitive app data)

## 5. Visual design system

The complete UI must be monochrome. Do not introduce blue, green, purple, gradients, or colorful status cards.

### Color tokens

Dark theme:
- Background: `#000000`
- Surface: `#111111`
- Elevated surface: `#1B1B1B`
- Primary text: `#FFFFFF`
- Secondary text: `#BDBDBD`
- Divider: `#333333`
- Disabled: `#777777`

Light theme:
- Background: `#FFFFFF`
- Surface: `#F5F5F5`
- Elevated surface: `#EEEEEE`
- Primary text: `#000000`
- Secondary text: `#555555`
- Divider: `#DDDDDD`
- Disabled: `#888888`

Use semantic monochrome icons and typography. Status must be communicated through text and icons, not color alone.

### Logo requirements

The user will attach the final logo image in the coding conversation.

- Use the supplied image as the app icon and appropriate in-app brand mark.
- Do not generate a replacement logo.
- Do not add text to the logo.
- Preserve its black background and white eye-with-diagonal-slash artwork.
- Generate Android launcher icon sizes/adaptive icon assets from the supplied source image.
- Keep the logo visually centered with appropriate safe margins.
- If the image is not attached, create a clearly named placeholder asset and ask for the logo; do not invent a different symbol.

## 6. Architecture

Use a maintainable single Android application module for the first build. Keep packages separated by responsibility. Do not add unnecessary modules that complicate AndroidForge ZIP builds.

Suggested package structure:

```text
app/src/main/java/com/invisiblelocker/app/
├── InvisibleLockerApplication.kt
├── MainActivity.kt
├── navigation/
│   ├── AppNavHost.kt
│   └── Routes.kt
├── core/
│   ├── database/
│   ├── datastore/
│   ├── model/
│   ├── result/
│   ├── time/
│   └── util/
├── data/
│   ├── dao/
│   ├── entity/
│   ├── mapper/
│   └── repository/
├── domain/
│   ├── model/
│   ├── repository/
│   └── usecase/
├── platform/
│   ├── packages/
│   ├── devicepolicy/
│   ├── alarms/
│   ├── boot/
│   ├── notifications/
│   └── restoration/
├── feature/
│   ├── onboarding/
│   ├── dashboard/
│   ├── vaults/
│   ├── appselection/
│   ├── timer/
│   ├── locked/
│   ├── history/
│   └── settings/
└── ui/
    ├── components/
    └── theme/
```

### Main components

- `VaultRepository`: vault and app membership operations
- `SessionRepository`: active and historical lock sessions
- `InstalledAppRepository`: installed launchable app discovery
- `CapabilityChecker`: detects supported Android features
- `PackageSuspensionController`: performs policy-based suspension and restoration
- `LauncherVisibilityController`: manages only the app's own launcher presentation
- `TimerScheduler`: schedules deadline checks
- `SessionCoordinator`: coordinates start, active, restore, and recovery states
- `BootRecoveryReceiver`: reloads persisted state after reboot
- `RestorationWorker`: bounded recovery attempts
- `NotificationController`: status and restoration notifications

Use interfaces around Android platform APIs so they can be unit-tested with fakes.

## 7. Persistence model

Use Room for structured data and DataStore for user preferences.

Suggested Room entities:

### `VaultEntity`
- `id: String` (UUID)
- `name: String`
- `createdAt: Long`
- `updatedAt: Long`

### `VaultAppEntity`
- `id: String`
- `vaultId: String`
- `packageName: String`
- `appLabelSnapshot: String`
- `originalState: String`
- `lockerChangedState: String`
- `operationStatus: String`

### `LockSessionEntity`
- `id: String`
- `vaultId: String`
- `startedAtEpochMillis: Long`
- `deadlineEpochMillis: Long`
- `status: String`
- `enforcementMode: String`
- `createdAt: Long`
- `updatedAt: Long`

### `SessionAppResultEntity`
- `id: String`
- `sessionId: String`
- `packageName: String`
- `suspendAttempted: Boolean`
- `suspendVerified: Boolean`
- `restoreAttempted: Boolean`
- `restoreVerified: Boolean`
- `lastErrorCode: String?`
- `updatedAt: Long`

Use database transactions for state transitions. Add migrations for schema changes. Never store PINs in plaintext. If an app PIN is implemented later, use Android Keystore-backed cryptographic protection and rate limiting; prefer Android device credential/biometric APIs where suitable.

## 8. Timer and lifecycle reliability

The timer must be deadline-based.

Persist:
- `startedAtEpochMillis`
- `deadlineEpochMillis`
- session status

The visible countdown is derived from `deadline - currentTime`; it is not the source of truth.

Use:
- `AlarmManager` for deadline wake-up where permitted
- `WorkManager` for deferrable recovery and retry work
- `BOOT_COMPLETED` receiver to inspect and recover persisted sessions
- `TIME_SET` / time-zone change handling where appropriate
- Notification permission handling on modern Android

Important:
- Exact alarms may require special user-granted access on newer Android versions.
- WorkManager is not an exact timer.
- Android may delay background work due to Doze, battery restrictions, force-stop, OEM behavior, or permission changes.
- After reboot, recalculate the deadline from persisted time.
- Detect suspicious clock changes where feasible, but do not promise tamper-proof time.
- If reliable scheduling permission is unavailable, disclose that restoration may be delayed and offer a safe alternative mode.
- Do not run an aggressive infinite polling loop.
- Use a foreground service only if the actual feature qualifies under current Android foreground-service rules and required service type/permissions are correctly declared.

## 9. Session state machine

Use explicit states:

```text
DRAFT
  |
  v
VALIDATING
  |
  v
APPLYING_LOCK
  | success
  v
ACTIVE_LOCK
  |
  | deadline reached
  v
RESTORING
  | all required changes reversed and verified
  v
COMPLETED

Failure paths:
VALIDATING -> FAILED_VALIDATION
APPLYING_LOCK -> PARTIALLY_APPLIED -> RESTORING
ACTIVE_LOCK -> RECOVERY_REQUIRED
RESTORING -> RESTORE_RETRY -> RESTORATION_REQUIRED
```

A partially applied lock must trigger rollback of only the operations successfully applied by this session. Do not leave an app suspended just because a later app in the list failed.

## 10. Package state safety

This is a critical requirement.

- Record each package's relevant pre-session state before changing it.
- Only reverse changes made by this app.
- Never blindly unsuspend a package that was already suspended by another administrator or policy.
- If ownership of the original state cannot be determined safely, do not modify it; report a conflict.
- Avoid overlapping sessions by allowing each package to belong to one vault only.
- If a package is uninstalled during a session, mark it Missing and continue restoring other packages.
- If the app loses Device Owner authority, stop claiming enforcement and show Recovery Required.
- Do not remove other administrators or device policies.
- Do not interfere with emergency, accessibility, input, phone, or core system packages.

## 11. Security, privacy, and transparency

- No account, analytics SDK, ads, or cloud sync in the initial release.
- No collection of contacts, messages, call logs, location, or unrelated personal data.
- Explain why installed-app visibility is needed.
- Never transmit installed-app lists to a server.
- Do not log PINs, tokens, or private user content.
- Do not include GitHub Personal Access Tokens, signing keys, or credentials in source code or ZIP files.
- Do not pass repository secrets to untrusted build scripts.
- Provide a visible privacy page.
- Provide a clear support/recovery explanation.
- Do not describe the app as impossible to bypass or tamper-proof.

## 12. Android project and AndroidForge build requirements

The final deliverable must be a real Gradle Android project ZIP, not a code snippet, mockup, APK-only file, or pseudo-project.

The ZIP root must contain the Gradle project files directly. Avoid an extra wrapper directory level.

Required root files:

```text
InvisibleLocker/
├── settings.gradle.kts
├── build.gradle.kts
├── gradle.properties
├── gradlew
├── gradlew.bat
├── gradle/
│   └── wrapper/
│       ├── gradle-wrapper.jar
│       └── gradle-wrapper.properties
├── app/
│   ├── build.gradle.kts
│   └── src/
│       └── main/
│           ├── AndroidManifest.xml
│           ├── java/com/invisiblelocker/app/
│           └── res/
├── README.md
├── LICENSE
└── THIRD_PARTY_NOTICES.md
```

Build requirements:
- Kotlin Android Gradle project
- Jetpack Compose enabled
- Gradle wrapper included and valid
- Android Gradle Plugin and Gradle versions compatible with JDK 17
- All dependencies declared in Gradle files
- No local machine paths
- No `local.properties`
- No prebuilt APK inside the source ZIP
- No missing resources or placeholder imports
- No dependencies that require private credentials
- Use stable dependency versions, not dynamic `+` versions
- Ensure the project root is detected by AndroidForge
- Build variant: debug first
- Release build only after debug build and device testing

AndroidForge workflow:
1. Open the AndroidForge web interface.
2. Connect the user's own fork/repository as required by AndroidForge.
3. Upload the Buildable Android Project ZIP.
4. Select `debug` for the first build.
5. Start the build and inspect the GitHub Actions result.
6. Download the produced APK artifact.
7. If the build fails, retrieve the complete build log and correct the source project.
8. Repeat until the ZIP builds cleanly.
9. Test the APK on a compatible Android test device.
10. Do not call a build successful until the APK is produced and installed/tested.

AndroidForge links:
- Web interface: https://professional-x.github.io/AndroidForge/
- Source repository: https://github.com/Professional-X/AndroidForge

AndroidForge currently documents support for Gradle Android projects, Kotlin/Java detection, project ZIP upload, build variants, and GitHub Actions APK artifacts. Always check its current README before choosing toolchain versions.

## 13. Fortress Vault reference and source-use policy

Reference repository:
https://github.com/kalyxon/fortress-vault

Useful files to inspect for understanding the existing implementation:
- `README.md`
- `INSTALLATION.md`
- `USER_GUIDE.md`
- `app/src/main/java/.../VaultManager.kt`
- `PersistentVaultStore.kt`
- `PackageFreezer.kt`
- `TimeKeeper.kt`
- `SentinelController.kt`
- `SentinelService.kt`
- `SentinelWorker.kt`
- `BootReceiver.kt`
- `PackageChangeReceiver.kt`
- `FortressAdminReceiver.kt`
- `AndroidManifest.xml`
- `build.gradle.kts`

Use these as a study checklist only:
- Understand how it detects Device Owner status.
- Understand its use of Android package-management policy APIs.
- Understand its persisted session/deadline model.
- Understand its boot and package-change recovery strategy.
- Understand its foreground-service and WorkManager roles.
- Compare its limitations and test requirements.

**Do not copy or paste Fortress Vault source files, classes, UI, assets, or distinctive implementation blocks unchanged.** Do not simply rename its package, app name, or colors and call it a new project. Write a clean implementation for Invisible Locker using Android's public documentation and independently designed data models, UI, and control flow. If any Fortress code or bundled asset is actually reused, first review the full license, preserve required notices, and comply with every condition.

Fortress Vault's current license is a custom source-available license, not MIT or Apache. Its published terms include non-commercial-only use, same-license public derivatives, restrictions on distributing its software/binaries to third-party marketplaces or binary-hosting platforms without written permission, and patent/concept-related conditions. Public GitHub visibility does not mean unrestricted reuse. If the project intends to reuse its code or binaries, obtain written permission from the copyright holder before distribution. For a clean-room implementation, do not copy its code or assets and document the independent implementation.

## 14. Testing plan

### Unit tests
- Vault creation, rename, and deletion rules
- Package membership uniqueness
- Timer preset conversion
- Custom duration validation
- Deadline calculation
- State-machine transitions
- Partial lock rollback
- Restoration result aggregation
- Clock-change handling

### Instrumentation/device tests
- Ordinary installation mode
- Device Owner capability detection on a dedicated test device
- Eligible package suspension
- Ineligible package handling
- Deadline restoration
- Reboot during active session
- App process killed during active session
- App update/replacement during session
- Package uninstalled during session
- Exact-alarm permission unavailable
- Notification permission unavailable
- Battery optimization restrictions
- Device Owner authority lost
- Partial restoration failure

### Acceptance criteria

A build is not ready for release unless:
1. The ZIP is a valid Gradle project.
2. AndroidForge produces a debug APK.
3. The APK installs on the declared minimum Android version.
4. The UI is fully monochrome.
5. The supplied logo is used correctly.
6. Unsupported modes are clearly disclosed.
7. Timer state survives process death.
8. Reboot recovery is tested on a dedicated device.
9. Every package lock operation has a verified result.
10. Restoration is verified package by package.
11. Partial failures do not leave unrelated apps modified.
12. No app data is deleted.
13. No secrets are committed.
14. README documents actual limitations and setup.

## 15. Delivery milestones

### Milestone 1 — Buildable foundation
- Gradle project
- Kotlin + Compose
- Black/white theme
- Supplied logo integration
- Navigation
- Room and DataStore
- AndroidForge debug APK

### Milestone 2 — Vault management
- Installed-app list
- Search and selection
- Multiple vaults
- Vault persistence
- Eligibility checks

### Milestone 3 — Timer
- Preset and custom timers
- Persisted deadline
- Active lock screen
- History

### Milestone 4 — Platform integration
- Capability detection
- Device Owner status
- Package suspension adapter
- Explicit result verification

### Milestone 5 — Recovery and restoration
- Alarm scheduling
- Boot recovery
- WorkManager recovery
- Partial-failure rollback
- Package-by-package restoration

### Milestone 6 — QA and public release
- Device testing
- Documentation
- License review
- Public GitHub source
- AndroidForge build instructions
- Release APK only after distribution rights and signing are settled

---

# PART B — MASTER AI DEVELOPMENT PROMPT

Copy the complete prompt below into the AI coding agent that will create the Android project.

---

## ROLE

You are a senior Android engineer and software architect. Build a complete, maintainable, offline-first Android application named **Invisible Locker**.

You must follow the product blueprint in Part A of this document. The user will provide the final monochrome crossed-out-eye logo as an image attachment in the coding conversation. Use that exact supplied image as the app logo and launcher icon.

## PRIMARY OBJECTIVE

Create a complete **Buildable Android Project ZIP** that can be uploaded directly to:

https://professional-x.github.io/AndroidForge/

The output must be a real Gradle Android project that AndroidForge can detect and build into an APK.

Do not output only source snippets, a design mockup, pseudocode, or an APK without its source project.

## FIXED TECHNICAL STACK

- Kotlin
- Jetpack Compose
- Material 3
- Single-module Android Gradle project for the first stable build
- MVVM with repository/use-case separation
- Room database
- DataStore preferences
- Kotlin Coroutines and Flow
- Android public APIs
- AlarmManager where permission and platform rules allow
- WorkManager for deferrable recovery tasks
- DevicePolicyManager only when legitimate Device Owner authority exists
- JDK 17-compatible Android Gradle Plugin and Gradle wrapper

Use stable, mutually compatible dependency versions. Do not use dynamic dependency versions.

## REFERENCE PROJECT RULE

Study this repository for technical comparison only:

https://github.com/kalyxon/fortress-vault

You may inspect its README, installation guide, user guide, architecture descriptions, and relevant Android API choices to understand the problem space.

**Do not copy/paste its source code or assets unchanged. Do not rename its package and present it as original work. Do not reproduce its UI.** Implement Invisible Locker independently with its own data models, package structure, screens, state machine, and code. Use Android's official API documentation as the implementation authority.

If you believe any source code or asset from Fortress Vault must be reused, stop and report the exact file and license implications before using it. Do not silently incorporate it.

## DESIGN RULES

- App name: Invisible Locker
- Package: `com.invisiblelocker.app`
- Black-and-white visual identity only
- Dark and light monochrome themes
- No gradients or colorful accent colors
- No text inside the logo
- Use the exact user-supplied crossed-out-eye logo
- Clean spacing, consistent typography, accessible contrast
- Responsive phone layouts
- Material 3 components customized to the monochrome identity
- No fake statistics or non-functional controls

## REQUIRED FEATURES

### A. Onboarding and capability detection
- Explain normal mode and advanced Device Owner mode.
- Detect actual device capabilities.
- Explain unsupported operations before the user starts a session.
- Do not claim system-wide hiding in ordinary mode.
- Do not automatically provision Device Owner privileges.
- Never instruct the user to factory-reset their everyday device.

### B. Vault management
- Create multiple named vaults.
- Rename and delete eligible vaults.
- Add and remove installed launchable apps while unlocked.
- Prevent one package from being assigned to multiple vaults in Version 1.
- Persist all vault data locally.

### C. App selection
- Display installed launchable apps.
- Show icons and labels.
- Search and select multiple apps.
- Explain incompatible or protected system packages.
- Use the narrowest package visibility approach that meets the app's actual requirements.
- Document any broad package visibility declaration.

### D. Timer
- Preset durations: 15m, 30m, 1h, 2h, 5h, 12h, 24h.
- Custom hours/minutes.
- Display the exact deadline.
- Persist a deadline in the database.
- Derive the countdown from the deadline.
- Do not rely on an in-memory timer.

### E. Strict active session
- Normal vault UI becomes read-only/inaccessible during the session.
- No ordinary early-unlock button.
- No app edit/remove actions during an active session.
- Show remaining time and exact deadline.
- Do not block Android emergency functions, system settings, device recovery, or legitimate maintenance.
- Do not claim the phone itself is impossible to bypass.

### F. Hiding and suspension
Implement separate adapters for:
1. App-list/launcher-level hiding controlled by Invisible Locker.
2. Device Owner package suspension using documented Android APIs where available.

Only perform system suspension when Device Owner authority is verified.

Check operation results. Do not mark a package protected if the API reports failure. Do not suspend critical packages. Do not revoke runtime permissions, uninstall apps, clear app data, or disable unrelated components.

### G. Automatic restoration
- Restore only package states changed by the current session.
- Verify restoration package by package.
- Handle missing/uninstalled packages.
- Handle partial failure safely.
- Retry recoverable failures with bounded backoff.
- Never mark a session completed before restoration is verified.
- Notify the user when manual attention is required.

### H. Recovery
- Persist session state.
- Recover after app process death.
- Inspect active sessions after reboot.
- Handle time changes and exact-alarm permission loss.
- Avoid aggressive infinite polling.
- Use foreground services only when legally/technically appropriate under the target Android version's rules.
- Provide clear recovery instructions.

### I. History and settings
- Record session dates, deadlines, vault name, mode, and restoration outcome.
- Provide monochrome theme settings.
- Provide privacy and open-source acknowledgements.
- No account, analytics, advertising, or cloud dependency.

## REQUIRED ENGINEERING QUALITY

- Use clear Kotlin naming and small focused classes.
- Keep Android framework calls behind interfaces/adapters.
- Use ViewModels and immutable UI state.
- Use `StateFlow` for observable state.
- Use Room transactions for critical state transitions.
- Add database migrations.
- Handle exceptions and return typed results.
- Do not swallow errors.
- Do not use placeholder methods that pretend to work.
- Do not leave TODOs for core functionality.
- Avoid unnecessary permissions.
- Do not hardcode device-specific assumptions.
- Add unit tests for timer logic, state transitions, and restoration coordination.
- Add a README describing setup, capability limits, testing, and AndroidForge build instructions.

## BUILDABLE ZIP REQUIREMENTS

The final ZIP must contain the Gradle project at its root.

Required:
- `settings.gradle.kts`
- Root `build.gradle.kts`
- `gradle.properties`
- Gradle wrapper scripts and wrapper JAR
- `gradle/wrapper/gradle-wrapper.properties`
- `app/build.gradle.kts`
- `app/src/main/AndroidManifest.xml`
- Kotlin source files
- Compose theme and UI files
- Room database files
- Drawable/mipmap assets
- README and license notices

Do not include:
- `local.properties`
- local absolute paths
- API keys or PATs
- signing keystores
- prebuilt APKs inside the source ZIP
- unrelated cache folders
- `.gradle/` or build output directories

Ensure ZIP extraction places `settings.gradle.kts` at the project root, not inside an extra nested folder.

## ANDROIDFORGE BUILD PROCESS

Prepare the project for this workflow:

1. Upload the ZIP to AndroidForge.
2. Select Debug build first.
3. Confirm Gradle project detection.
4. Build the debug APK.
5. Inspect build logs if it fails.
6. Correct the source project and regenerate the ZIP.
7. Repeat until AndroidForge produces the APK successfully.
8. Provide the final ZIP and concise build instructions.

AndroidForge:
- https://professional-x.github.io/AndroidForge/
- https://github.com/Professional-X/AndroidForge

Do not claim that an APK has been built unless a real build result confirms it.

## REQUIRED FINAL OUTPUTS

Deliver:

1. `InvisibleLocker-AndroidForge.zip` — complete buildable Android project.
2. `README.md` — project overview and build instructions.
3. `BUILD_NOTES.md` — toolchain, known limitations, and AndroidForge steps.
4. A concise implementation report listing completed features and any capability that still requires a real Device Owner test.

If the environment cannot create or validate the ZIP, state that clearly. Never invent a download link or claim successful compilation without evidence.

## FINAL ACCEPTANCE CHECK

Before delivery, verify:
- Project root contains valid Gradle files.
- Gradle wrapper exists.
- Manifest is valid.
- Kotlin and Compose configuration is complete.
- All referenced resources exist.
- Logo attachment is used if supplied.
- No unresolved imports or placeholder core methods remain.
- Timer uses a persisted deadline.
- Partial lock failure rolls back safely.
- Restoration is verified per package.
- Device Owner features are gated by actual authority.
- Unsupported behavior is disclosed honestly.
- Source ZIP is suitable for AndroidForge.

**Begin by creating the Gradle project skeleton and getting a minimal monochrome Compose APK to build through AndroidForge. Then implement features milestone by milestone. Do not build every feature at once before confirming the first APK build.**
