# BlueRank — Project Tracker

**Current milestone:** v0.1 — Project skeleton + observation
**Last updated:** 2026-05-10 by session 2

## Last session summary
- What was done: Stage 3 complete (persistence layer).
  - Room: `EventLogEntry` (id, timestamp_ms, event_type, device_address,
    device_name, details), `EventLogDao` with `insertAndTrim` capped at
    5,000 rows (id-based trim — clock-change-safe), `BlueRankDatabase`
    (`bluerank.db`, version 1, exportSchema=false for v0.1), and
    `DatabaseModule` providing both via Hilt.
  - DataStore: `SettingsRepository` with real read/write for
    `service_enabled` and read-only stubs for `onboarding_complete`
    (v0.4) and `priority_list_v1` (v0.3). Single top-level
    `preferencesDataStore` delegate enforces one accessor per process.
  - Service wiring: `BluetoothEventReceiver` refactored to emit
    `BluetoothEvent` records via a sink (Logcat lines kept).
    `PriorityEnforcerService` injects `EventLogDao`, runs each insert
    through `insertAndTrim` on a service-scoped
    `SupervisorJob + Dispatchers.IO` scope (cancelled in `onDestroy`),
    keeping the broadcast thread free of disk I/O.
  - Branding: `logo.png` moved to `branding/logo.png` and committed;
    will be wired into the launcher icon at v0.4.
  - `./gradlew :app:assembleDebug` → BUILD SUCCESSFUL after each chunk.
- Next concrete step: Stage 4 — minimal UI. `MainActivity` (Compose
  entry), `HomeScreen` (master toggle bound to
  `SettingsRepository.serviceEnabled` + scrolling event log from
  `EventLogDao.recent`), `HomeViewModel`, Material 3 theme files
  (light + dark). `BootReceiver` then reads `service_enabled` and
  conditionally starts the service.
- Blockers: none.
- Decisions made this session (full list in "Decisions log"):
  Room exportSchema=false + fallbackToDestructiveMigration for v0.1
  (revisit at v1.0); event-log trim by autoincrement id (not
  timestamp); insertAndTrim runs every event (human-pace cost
  negligible); `BluetoothEvent` kept free of Room/Android types so
  v0.2 rule engine can subscribe to the same shape; service uses a
  hand-rolled `SupervisorJob + IO` scope rather than `LifecycleService`
  (one fewer dep, scope is trivial); DataStore key
  `priority_list_v1` suffixed so a future JSON schema bump doesn't
  need a DataStore migration; `branding/` directory chosen over
  repo-root for non-shipped brand assets.

## Milestone status

### v0.1 — Project skeleton + observation

#### Stage 0 — Environment bootstrap
- [x] Detect OS, package manager, shell
- [x] Install JDK 17 (`jdk17-openjdk`)
- [x] Install Android Studio (`android-studio` from AUR via paru)
- [x] Install Android SDK cmdline-tools
- [x] Install platform-tools, platforms;android-35, build-tools;35.0.0,
      emulator, system-images;android-35;google_apis;x86_64
- [x] Create AVD `BlueRank_Pixel7Pro_API35`
- [x] Persist `JAVA_HOME` / `ANDROID_HOME` / PATH (in `~/.zshrc.d/android-dev.zsh`)
- [x] Verify `adb devices` works (emulator boots and registers)
- [x] Save `.bluerank-env-check.md` and add to `.gitignore`
- [x] First commit (`chore: initialize project tracker and handoff docs`)

#### Stage 1 — Project structure (Gradle scaffold, no Kotlin)
- [x] `settings.gradle.kts`
- [x] root `build.gradle.kts`
- [x] `gradle.properties`
- [x] `gradle/libs.versions.toml`
- [x] `gradle/wrapper/gradle-wrapper.properties` + jar + `gradlew` + `gradlew.bat`
- [x] `app/build.gradle.kts`
- [x] `app/src/main/AndroidManifest.xml`
- [x] Empty package tree under `app/src/main/java/com/bluerank/app/`
- [x] `app/src/main/res/values/strings.xml`
- [x] `app/src/main/res/values/themes.xml`
- [x] `app/src/main/res/xml/backup_rules.xml`
- [x] `app/src/main/res/xml/data_extraction_rules.xml`
- [x] `./gradlew help` smoke check passes
- [x] Update PROGRESS.md and stop for review

#### Stage 2 — Foreground service skeleton (Logcat-only events)
- [x] `BlueRankApplication` (Hilt, notification channel creation)
- [x] Manifest wiring for Application class + foreground service permissions
- [x] `PriorityEnforcerService` (foregroundServiceType="connectedDevice",
      LOW-importance notification, START_STICKY)
- [x] `BluetoothEventReceiver` parsing ACL_CONNECTED, ACL_DISCONNECTED,
      A2DP_CONNECTION_STATE_CHANGED, HEADSET_CONNECTION_STATE_CHANGED
- [x] `BootReceiver` (no-op for v0.1 beyond logging)
- [x] `./gradlew :app:assembleDebug` smoke check passes
- [x] Update PROGRESS.md and stop for review

#### Stage 3 — Persistence layer (Room + DataStore wiring)
- [x] `EventLogEntry` entity + `EventLogDao` (cap at 5,000 rows)
- [x] `BlueRankDatabase` Room class + Hilt module
- [x] DataStore wrapper for `service_enabled` (and stub for `priority_list_v1`,
      `onboarding_complete`)
- [x] Wire service to write events into Room
- [x] Update PROGRESS.md and stop for review

#### Stage 4 — Minimal UI
- [ ] `MainActivity` (Compose)
- [ ] `HomeScreen` — master toggle + scrolling event log
- [ ] `HomeViewModel` (consumes `SettingsRepository.serviceEnabled` +
      `EventLogDao.recent`)
- [ ] Theme files (Material 3, light + dark)
- [ ] `BootReceiver` reads `service_enabled` and conditionally starts
      the service (the deferred work flagged in stage 2)
- [ ] Update PROGRESS.md and stop for review

Note: `SettingsRepository` (DataStore wrapper) landed in stage 3, so
the original stage-4 line item for it is satisfied.

#### Stage 5 — CI + lint + README
- [ ] ktlint config
- [ ] detekt config
- [ ] `.github/workflows/ci.yml` (JDK 17, Gradle cache, ktlintCheck/detekt/test/lint/assembleDebug)
- [ ] `README.md` with build instructions
- [ ] Verify `./gradlew ktlintCheck detekt test lint assembleDebug` locally
- [ ] Mark v0.1 complete; update PROGRESS.md as final commit of session

## Decisions log (append-only)

- 2026-05-09: Stage 0 — chose AUR `android-studio` over manual tarball;
  user has `paru` and explicitly approved.
- 2026-05-09: Stage 0 — chose CLI-driven SDK install (cmdline-tools +
  `sdkmanager`) instead of Android Studio's first-run GUI wizard so the
  install was deterministic from a non-interactive session.
- 2026-05-09: Stage 0 — chose `google_apis x86_64` system image (not
  `google_apis_playstore`) because BlueRank doesn't need Play services
  in v0.1 and the non-Play image lets us run as `root` if ever needed
  for debugging. KVM accel verified.
- 2026-05-09: Stage 0 — persisted env vars in
  `~/.zshrc.d/android-dev.zsh` (modular pattern user already uses)
  rather than appending to `~/.zshrc` directly.
- 2026-05-09: Stage 1 — pinned toolchain versions:
  Kotlin 2.0.21, AGP 8.7.3, Gradle 8.10.2, Compose BOM 2024.12.01,
  Hilt 2.52, Room 2.6.1, KSP 2.0.21-1.0.28, Coroutines 1.9.0, JDK 17.
  Reason: matched-set known-good for Compose Multiplatform Compiler
  Plugin (since K2.0) + targetSdk 35.
- 2026-05-09: Stage 1 — bootstrapped Gradle wrapper from a tarball
  extracted to `~/.cache/bluerank-bootstrap/gradle-8.10.2` (not /tmp,
  which was full); the bootstrap dir can be deleted any time after
  the wrapper jar is committed.
- 2026-05-09: Stage 1 — deferred ktlint + detekt plugin application
  (and config files) to stage 5; their version-catalog aliases are in
  place so stage 5 only adds plugin applies + config files + CI.
- 2026-05-09: Stage 1 — backup rules (`backup_rules.xml` and
  `data_extraction_rules.xml`) explicitly exclude the future Room DB
  (`bluerank.db`/-wal/-shm) from auto-backup and cloud backup so
  device-name strings don't get mirrored off-device. Device transfer
  still includes the DB so a user's diagnostic log survives a phone
  swap.
- 2026-05-09: License — **Apache-2.0 + open core**. v1 core stays
  Apache-2.0 (patent grant matters for a BT app, plays nicely with
  Play Store). v2.0 paid features (location rules, time-of-day rules,
  per-app routing per SPEC) live in a private repo. LICENSE file lands
  with v0.2 (first real Kotlin code), not now — keeps stage 1 a clean
  scaffold-only commit set. NOTICE file at v1.0 if needed.
- 2026-05-09: Crash reporting — **Sentry, opt-in, integrated at v1.0
  closed beta** (not v0.1–v0.6). Picked Sentry over Firebase
  Crashlytics: vendor-neutral (no Firebase ecosystem creep), better
  privacy posture given app's positioning, generous free tier covers
  closed beta. Self-hostable later if needed. Until v1.0 the on-device
  event log + manual tester reports are the only feedback channel,
  per CLAUDE.md ("no third-party analytics or crash reporting in v1").
- 2026-05-09: App icon — **DIY**. User will design. Decision lives
  in v0.6 milestone; nothing to do before then.
- 2026-05-09: Stage 2 — `BluetoothEventReceiver` is registered
  *dynamically* by `PriorityEnforcerService`, not in the manifest.
  Reason: keeps the receiver alive only while the service is alive,
  which honours the master switch and avoids the
  `RECEIVE_BOOT_COMPLETED`-style "always on" pattern. Aligns with
  CLAUDE.md "no background work outside the foreground service."
- 2026-05-09: Stage 2 — `BootReceiver` is the only static manifest
  receiver because `BOOT_COMPLETED` is delivered exclusively to
  manifest-registered receivers. Filters both `BOOT_COMPLETED` and
  `LOCKED_BOOT_COMPLETED`; `directBootAware=false` because we need
  user-encrypted storage (DataStore + Room) before the service can do
  anything useful. Body is logging-only in v0.1; stage 4 will read
  `service_enabled` and conditionally start the service.
- 2026-05-09: Stage 2 — chose `RECEIVER_NOT_EXPORTED` for the dynamic
  `BluetoothEventReceiver` registration via
  `ContextCompat.registerReceiver`. BT broadcasts are protected so
  `EXPORTED` would also work, but `NOT_EXPORTED` declares intent on
  API 33+ and matches the principle of least privilege.
- 2026-05-09: Stage 2 — used `ContextCompat.registerReceiver` rather
  than the raw API to centralise the API-33 flag handling.
- 2026-05-09: Stage 2 — placeholder vector
  `app/src/main/res/drawable/ic_notification.xml` (Material BT glyph,
  white-on-transparent) is the status-bar icon until v0.6 launcher
  icon work; the launcher icon attribute still uses the platform
  default (`@android:drawable/sym_def_app_icon`).
- 2026-05-10: Stage 3 — Room `exportSchema=false` paired with
  `fallbackToDestructiveMigration()` for v0.1. We have no installed
  base, so the schema-export ceremony (committing JSON to `app/schemas/`,
  writing `Migration` objects, wiring `room.schemaLocation` KSP arg)
  buys nothing right now. Flip both before v1.0 internal testing,
  which is when the first user data we care about preserving will
  exist.
- 2026-05-10: Stage 3 — event-log trim by `(MAX(id) - keep)` rather
  than by timestamp. Autoincrement id is monotonic; a backwards
  wall-clock change (NTP correction, manual clock change) can't strand
  old rows or evict fresh ones.
- 2026-05-10: Stage 3 — `insertAndTrim` runs on every event rather
  than batched/throttled. BT events come at human pace (a few per
  minute, even during heavy device shuffling), the trim is one O(1)
  index lookup + bounded delete, and a transactional pair keeps the
  cap exact. Revisit only if future profiling shows a hot path.
- 2026-05-10: Stage 3 — `BluetoothEvent` deliberately holds no Room
  or Android-framework types. Keeps the receiver unit-testable and
  lets v0.2's `RuleEngine` subscribe to the same shape without a
  persistence dep, matching CLAUDE.md's "RuleEngine is a pure
  function" contract.
- 2026-05-10: Stage 3 — `PriorityEnforcerService` uses a hand-rolled
  `CoroutineScope(SupervisorJob() + Dispatchers.IO)` cancelled in
  `onDestroy()` instead of pulling in `LifecycleService`. Scope is
  trivial, lifecycle is exactly `onCreate..onDestroy`, and avoiding
  the extra dep keeps the dependency graph minimal.
- 2026-05-10: Stage 3 — DataStore key `priority_list_v1` is the
  string preference name, not just the property name. The `_v1`
  suffix lets us bump the JSON schema (e.g., add per-profile lists in
  v0.5) by introducing `priority_list_v2` and migrating in code,
  rather than running a DataStore migration.
- 2026-05-10: Branding — `logo.png` moved to `branding/logo.png` (a
  non-shipped asset directory). The repo root stays clean and the
  asset is parked for the v0.4 launcher-icon work.
- 2026-05-10: App icon milestone — pinning at **v0.4**, not v0.6.
  CLAUDE.md "App icon: placeholder until v0.4" is the authoritative
  source; the 2026-05-09 backlog/decision entries that said v0.6 are
  superseded by this entry. Backlog updated accordingly. The user
  having already provided `branding/logo.png` makes v0.4 feasible
  without spinning a separate design session.

## Backlog (not yet scheduled)

- Per CLAUDE.md / SPEC.md, the v0.2+ items below are tracked in SPEC.md
  rather than expanded here; we'll only break them down in PROGRESS.md
  when their session begins.
- v0.2: Add `LICENSE` (Apache-2.0) and per-file headers when first
  Kotlin code lands.
- v0.4: Wire `branding/logo.png` into the launcher icon — generate
  adaptive icon foreground/background + monochrome (themed icon,
  Android 13+); replace the platform-default icon currently set in
  the manifest.
- v1.0: Flip Room `exportSchema` to `true`, commit `app/schemas/`,
  wire the `room.schemaLocation` KSP arg, and replace
  `fallbackToDestructiveMigration()` with the first real `Migration`
  list. Must land before any user-facing build that we expect to
  upgrade in place.
- v1.0: Integrate Sentry SDK with opt-in toggle in Settings; private
  repo + open-core split for paid features.
- Privacy policy hosting decision (likely GitHub Pages once repo is
  public under Apache-2.0).
- Marketing site and Reddit announcement (v1.2).
- Per-app routing exploration (v2.0 paid tier candidate).

## Open questions for the user

- (none right now)
