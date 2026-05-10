# BlueRank — Project Tracker

**Current milestone:** v0.1 complete — moving into v0.2 (rule engine
+ profile enforcement)
**Last updated:** 2026-05-10 by session 2

## Last session summary
- What was done: Stages 3, 4, and 5 complete — **v0.1 ships**.
  - Stage 3 — persistence layer.
    - Room: `EventLogEntry` (id, timestamp_ms, event_type,
      device_address, device_name, details), `EventLogDao` with
      `insertAndTrim` capped at 5,000 rows (id-based trim —
      clock-change-safe), `BlueRankDatabase` (`bluerank.db`, version 1,
      exportSchema=false for v0.1), and `DatabaseModule` providing both
      via Hilt.
    - DataStore: `SettingsRepository` with real read/write for
      `service_enabled` and read-only stubs for `onboarding_complete`
      (v0.4) and `priority_list_v1` (v0.3). Single top-level
      `preferencesDataStore` delegate enforces one accessor per
      process.
    - Service wiring: `BluetoothEventReceiver` refactored to emit
      `BluetoothEvent` records via a sink (Logcat lines kept).
      `PriorityEnforcerService` injects `EventLogDao`, runs each
      insert through `insertAndTrim` on a service-scoped
      `SupervisorJob + Dispatchers.IO` scope (cancelled in
      `onDestroy`), keeping the broadcast thread free of disk I/O.
  - Stage 4 — minimal UI.
    - Compose theme: `BlueRankTheme` (dynamic color on API 31+,
      brand-derived static light/dark schemes below) with default
      Material 3 typography.
    - `HomeViewModel` exposes `serviceEnabled` (StateFlow<Boolean>)
      and the latest 200 `events` (StateFlow<List<EventLogEntry>>),
      both `WhileSubscribed(5_000)`. `setServiceEnabled` writes the
      DataStore flag and starts/stops the foreground service.
    - `HomeScreen`: TopAppBar + ListItem master switch + LazyColumn
      of timestamped event rows, with empty state. Toggle-on
      requests `BLUETOOTH_CONNECT`/`BLUETOOTH_SCAN`/`POST_NOTIFICATIONS`
      via `RequestMultiplePermissions`; all-denied surfaces a
      snackbar and keeps the toggle off.
    - `MainActivity` (`@AndroidEntryPoint` ComponentActivity,
      edge-to-edge), wired as MAIN/LAUNCHER in the manifest.
    - `BootReceiver` now `@AndroidEntryPoint`, injects
      `SettingsRepository`, reads `service_enabled` via `goAsync()` +
      a per-delivery coroutine, and starts the foreground service iff
      the flag is true. Acts only on `BOOT_COMPLETED`
      (`LOCKED_BOOT_COMPLETED` ignored to avoid double-start).
  - Stage 5 — CI + lint + README.
    - ktlint (jlleitschuh 12.1.2) and detekt (1.23.7) applied in
      `app/build.gradle.kts`; catalog aliases lifted into the root
      build's plugins block.
    - `.editorconfig` at repo root: 120-col max, trailing commas
      enforced, ktlint `function-naming` disabled (Compose
      PascalCase).
    - `config/detekt/detekt.yml`: builds on default config; disables
      `style.MagicNumber`, `naming.FunctionNaming`, and the entire
      `formatting:` ruleset (delegated to ktlint to avoid
      double-enforcement). `complexity.LongMethod` now ignores
      @Composable; `style.UnusedPrivateMember` ignores @Preview.
    - One refactor: `BluetoothEventReceiver.profileEvent` now takes
      a `DeviceMeta(address, name)` record so the param count stays
      under detekt's `LongParameterList` threshold without bumping
      the rule. Two `@Suppress("TooGenericExceptionCaught")`
      annotations added with explanatory comments on the deliberate
      safety-boundary catches in `PriorityEnforcerService.persistEvent`
      and `BootReceiver.onReceive`.
    - `.github/workflows/ci.yml`: ubuntu-latest, JDK 17 (Temurin),
      `gradle/actions/setup-gradle@v3`, runs ktlintCheck → detekt →
      test → lint → assembleDebug as separate steps so failures
      pinpoint the broken gate. Concurrency cancels in-flight runs
      on the same ref. Reports uploaded as artifacts on failure.
    - `README.md` with what BlueRank is, prerequisites, build
      commands, the architecture diagram, and pointers to
      CLAUDE.md / SPEC.md / PROGRESS.md.
    - `./gradlew ktlintCheck detekt test lint assembleDebug` →
      BUILD SUCCESSFUL.
  - Branding: `logo.png` moved to `branding/logo.png` and committed;
    will be wired into the launcher icon at v0.4.
- Next concrete step: kick off **v0.2 — rule engine + profile
  enforcement**. First sub-step: read SPEC.md for the v0.2
  acceptance criteria and break it down into stages here.
- Blockers: none. App not yet installed/run on hardware — code was
  verified via the full lint + test + build chain only. Manual
  install on the user's Pixel 7 Pro before v0.2 work would be a good
  smoke before any rule-engine logic gets layered on, but isn't
  blocking.
- Decisions made this session (full list in "Decisions log"):
  Room exportSchema=false + fallbackToDestructiveMigration for v0.1
  (revisit at v1.0); event-log trim by autoincrement id (not
  timestamp); insertAndTrim runs every event; `BluetoothEvent` kept
  free of Room/Android types; service uses a hand-rolled
  `SupervisorJob + IO` scope rather than `LifecycleService`;
  DataStore key `priority_list_v1` suffixed for forward JSON
  versioning; `branding/` chosen over repo-root for brand assets;
  app-icon milestone pinned at v0.4 (overrides the 2026-05-09 v0.6
  entry); Compose theme uses Material You dynamic color on API 31+;
  master switch OFF uses `stopService` (not an `ACTION_STOP`
  intent) to avoid a start-just-to-stop bounce; v0.1 stage 4 ships a
  bare one-shot permission request at toggle-on (full UX is v0.4);
  UI feed capped at 200 rows even though the DB cap is 5,000;
  `BootReceiver` only acts on `BOOT_COMPLETED` post-unlock; ktlint
  owns formatting end-to-end and detekt's `formatting:` rules are
  deactivated to avoid double-enforcement; Compose-aware overrides
  in detekt for FunctionNaming, LongMethod, and UnusedPrivateMember
  (@Preview); two deliberate `Throwable` catches kept (with
  `@Suppress` + comments) at process-boundary points.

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
- [x] `MainActivity` (Compose)
- [x] `HomeScreen` — master toggle + scrolling event log
- [x] `HomeViewModel` (consumes `SettingsRepository.serviceEnabled` +
      `EventLogDao.recent`)
- [x] Theme files (Material 3, light + dark)
- [x] `BootReceiver` reads `service_enabled` and conditionally starts
      the service (the deferred work flagged in stage 2)
- [x] Update PROGRESS.md and stop for review

Note: `SettingsRepository` (DataStore wrapper) landed in stage 3, so
the original stage-4 line item for it was satisfied early.

#### Stage 5 — CI + lint + README
- [x] ktlint config
- [x] detekt config
- [x] `.github/workflows/ci.yml` (JDK 17, Gradle cache, ktlintCheck/detekt/test/lint/assembleDebug)
- [x] `README.md` with build instructions
- [x] Verify `./gradlew ktlintCheck detekt test lint assembleDebug` locally
- [x] Mark v0.1 complete; update PROGRESS.md as final commit of session

### v0.2 — Rule engine + profile enforcement

To be broken down at the start of the v0.2 work session against
SPEC.md. High-level (per CLAUDE.md):

- Pure-function `RuleEngine` taking (currently-connected devices,
  user's priority list) → list of policy actions. Exhaustively unit
  tested.
- 500ms debounce before the engine reacts to overlapping
  ACL/A2DP/HEADSET events.
- `ProfileEnforcer` thin shim around `BluetoothA2dp.setConnectionPolicy`
  / `BluetoothHeadset.setConnectionPolicy` (POLICY_FORBIDDEN for
  lower-ranked devices, POLICY_ALLOWED for the winner).
- Rule actions logged to Room alongside BT events.
- `LICENSE` (Apache-2.0) lands with this milestone (decision
  2026-05-09).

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
- 2026-05-10: Stage 4 — Compose theme uses Material You
  `dynamicLightColorScheme` / `dynamicDarkColorScheme` on API 31+.
  Below 31 we fall back to a brand-derived static light/dark pair
  defined in `ui/theme/Color.kt`. No `material-color-utilities`
  dependency — the static palette was hand-tuned to roughly match
  M3 tonal-palette steps for the BlueRank logo blue. Custom
  Typography lands in v0.4 polish.
- 2026-05-10: Stage 4 — master switch OFF calls `context.stopService`
  directly rather than dispatching `PriorityEnforcerService.ACTION_STOP`
  via `startService`. If the service isn't running (cold app, fresh
  install), `stopService` is a no-op; `startService` would briefly
  start the service just to stop it, flashing the foreground
  notification. The `ACTION_STOP` path stays for future
  notification-tap-to-stop affordance.
- 2026-05-10: Stage 4 — runtime permissions are requested with a
  single `RequestMultiplePermissions` call at toggle-on
  (BLUETOOTH_CONNECT, BLUETOOTH_SCAN on API 31+; POST_NOTIFICATIONS
  on API 33+). All-denied = snackbar + toggle stays off. No
  rationale dialog, no settings deep-link, no per-permission
  explanation — that's v0.4's onboarding scope. Reason this isn't
  pure "scaffold-only": without the request the toggle would be a
  lie (the receiver gets no broadcasts and the notification can't
  post), which is worse than a barebones permission ask.
- 2026-05-10: Stage 4 — `HomeViewModel` exposes the latest **200**
  events to the UI even though the DB cap is 5,000. The full log
  is for diagnostics (export will land in v0.6); the live feed
  doesn't need to scroll a multi-thousand-row LazyColumn. Bumped
  if a tester reports "I want to see more without exporting."
- 2026-05-10: Stage 4 — both `serviceEnabled` and `events` use
  `stateIn(viewModelScope, WhileSubscribed(5_000), …)`. The 5s
  timeout matches the AndroidX Compose recipe and survives short
  config changes (rotation, multi-window resize) without
  re-subscribing the underlying DataStore / Room flows.
- 2026-05-10: Stage 4 — `BootReceiver` ignores
  `LOCKED_BOOT_COMPLETED` even though the manifest still filters
  for it. The receiver is `directBootAware=false`, so we're never
  invoked pre-unlock; LOCKED_BOOT_COMPLETED is re-delivered
  alongside BOOT_COMPLETED post-unlock and acting on both would
  double-start the service. The filter stays in the manifest as a
  hint that we'll need to handle it the day we go direct-boot-aware
  (not currently planned).
- 2026-05-10: Stage 5 — ktlint owns formatting end-to-end. The
  `org.jlleitschuh.gradle.ktlint` plugin is the source of truth;
  detekt's `formatting:` ruleset (which wraps the same engine) is
  deactivated in `config/detekt/detekt.yml`. Reason: running both
  caused spurious indentation diffs because each tool interprets
  trailing-comma config slightly differently. Single-source of
  truth eliminates the conflict.
- 2026-05-10: Stage 5 — Compose-aware detekt overrides:
  `naming.FunctionNaming` off (PascalCase composables),
  `complexity.LongMethod` ignores @Composable (slot APIs +
  remembered state push past the 60-line default without being
  refactorable), `style.UnusedPrivateMember` ignores @Preview
  (tooling-invoked). Reason: these are Compose ecosystem
  conventions; flagging them produces only noise.
- 2026-05-10: Stage 5 — kept the two `catch (t: Throwable)` blocks
  at `PriorityEnforcerService.persistEvent` and
  `BootReceiver.onReceive`, with `@Suppress` + explanatory comments.
  Both are process-boundary safety nets where any uncaught failure
  would crash a system-level thread (broadcast dispatcher / boot
  receiver). Refactoring to typed catches isn't possible here
  because the failure surface is open-ended (Room SQLite, IO,
  OOM, etc.). The suppressions document intent rather than hide
  a real lint smell.
- 2026-05-10: Stage 5 — `.editorconfig` enforces 120-col max line
  length and explicit trailing-comma rules. Kept narrow: just the
  rules where ktlint defaults disagree with project convention,
  rather than a full style override.
- 2026-05-10: Stage 5 — CI workflow runs each gate as a named
  step (ktlintCheck / detekt / test / lint / assembleDebug) rather
  than a single `check` task, so a failed run shows exactly which
  gate broke at a glance in the GitHub Actions UI. Reports are
  uploaded only on failure to keep happy-path runs cheap.
- 2026-05-10: v0.1 complete. Manual install on the user's Pixel 7
  Pro is the recommended first action of the v0.2 session — the
  app builds and the Compose previews render, but no real-device
  validation has happened. Defer if the user wants to start v0.2
  immediately and smoke-test with the rule engine in place.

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
