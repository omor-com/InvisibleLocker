# V1 to V2 Migration Guide — Invisible Locker

## 1. Enforcement Architecture Evolution
| Area | V1 | V2 |
| --- | --- | --- |
| Primary Blocking Mechanism | `DevicePolicyManager` (`DeviceAdminReceiver`) + In-App Shelf | `AccessibilityService` (`InvisibleLockerAccessibilityService`) + `BlockingActivity` |
| Launcher Integration | In-app App Shelf only | Mode A (Existing Launcher + App Guard) + Optional Mode B (`LauncherActivity` `CATEGORY_HOME`) |
| Elevated Privileges | Required Device Owner (`dpm`) | **No Device Owner, no Root, no ADB**; uses standard optional **Device Admin** (`LockerDeviceAdminReceiver`) for uninstall protection only |
| Timer Strictness | Manual unlock / early stop possible | **Strict Non-Cancellable Timer**: active sessions cannot be ended early before `deadlineEpochMillis` |
| Settings & Essentials Guard | Settings unrestricted | Locks Android Settings & App Uninstaller mid-session while preserving **Wi-Fi, Bluetooth, Mobile Data, Default Caller/Phone, Emergency, and Keyboards** |
| Vault App Membership | Unique single-vault package constraint | Independent per-vault app lists; cross-vault active session overlap checked at session start |
| Deletion Rule | Only empty unlocked vaults could be deleted | Any unlocked vault (empty or populated) can be deleted cleanly |
| Languages | English | Bilingual English + Bengali (`AppLanguage`) |
| Permission Visibility | Capability Status screen | Permission Center + `permission_statuses` Room table + Background Reliability Guide + Uninstall & Settings Guard |

### Removed V1 Components
- Device Owner (`dpm set-device-owner`) requirement and `CapabilityStatusScreen.kt` (superseded by `PermissionCenterScreen.kt`).
- Retained / Upgraded in V2: `LockerDeviceAdminReceiver` (`res/xml/device_admin_policies.xml` with zero destructive wipe/lock policies, used strictly for uninstall prevention).

---

## 2. Database Schema & `MIGRATION_1_2`
`InvisibleLockerDatabase` incremented from `version = 1` to `version = 2` with a lossless `MIGRATION_1_2`:

1. **`vault_apps` table**:
   - Added `addedAt INTEGER NOT NULL DEFAULT 0`.
   - Replaced unique index `index_vault_apps_packageName` with non-unique `CREATE INDEX IF NOT EXISTS index_vault_apps_packageName ON vault_apps(packageName)` so multiple unlocked vaults can reference the same package independently.
2. **`lock_sessions` table**:
   - Added `scheduledStartEpochMillis INTEGER` (nullable) to support scheduled future focus sessions.
3. **`session_app_results` table**:
   - Added `blockingStatus TEXT NOT NULL DEFAULT 'PENDING'`, `restorationStatus TEXT NOT NULL DEFAULT 'PENDING'`, and `lastCheckedAt INTEGER NOT NULL DEFAULT 0`.
4. **`permission_statuses` table (new)**:
   - Stores persisted verification status (`id`, `permissionName`, `currentStatus`, `lastVerifiedAt`).

---

## 3. Persisted Enum Compatibility (`fromPersisted`)
Existing V1 rows stored in Room or DataStore are mapped cleanly at read time without losing user history or active sessions:

- **`EnforcementMode.fromPersisted(raw)`**:
  - `"LAUNCHER_VAULT"` -> `EnforcementMode.ACCESSIBILITY_BLOCK`
  - `"DEVICE_OWNER_SUSPEND"` / `"DEVICE_OWNER_HIDE"` -> `EnforcementMode.ACCESSIBILITY_BLOCK`
  - `"ACCESSIBILITY_BLOCK"` -> `EnforcementMode.ACCESSIBILITY_BLOCK`
  - `"LAUNCHER_AND_ACCESSIBILITY"` -> `EnforcementMode.LAUNCHER_AND_ACCESSIBILITY`

- **`SessionStatus.fromPersisted(raw)`**:
  - `"APPLYING_LOCK"` -> `SessionStatus.APPLYING_BLOCK`
  - `"PARTIALLY_APPLIED"` -> `SessionStatus.RESTORING`
  - `"RECOVERY_REQUIRED"`, `"RESTORE_RETRY"`, `"RESTORATION_REQUIRED"` -> `SessionStatus.RECOVERING`
  - `"FAILED_VALIDATION"` -> `SessionStatus.FAILED`
  - `"COMPLETED"`, `"ACTIVE_LOCK"`, `"DRAFT"`, `"VALIDATING"` -> preserved directly

---

## 4. DataStore Preferences Compatibility
`UserPreferencesRepository` preserves existing preferences (`onboarding_completed`, `acknowledged_limitations`, `theme_preference`, `default_timer_minutes`, `notifications_enabled`) and adds:
- `app_language` (defaults to `ENGLISH`, supports `ENGLISH` / `BENGALI`)
- `launcher_mode` (defaults to `EXISTING_LAUNCHER`, supports `EXISTING_LAUNCHER` / `INVISIBLE_LAUNCHER`)
- `block_settings_during_session` (defaults to `true`)
- Any legacy V1 `preferred_enforcement_mode` string is read through `EnforcementMode.fromPersisted(...)`.
