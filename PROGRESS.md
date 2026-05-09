# BlueRank — Project Tracker

**Current milestone:** v0.1 — Project skeleton + observation
**Last updated:** 2026-05-09 by session 1

## Last session summary
- What was done: Stage 0 (environment bootstrap) and Stage 1 (Gradle
  project scaffold). `./gradlew help` is BUILD SUCCESSFUL on Gradle
  8.10.2 with the AGP/Kotlin/Compose/KSP/Hilt plugin set, no warnings.
  No Kotlin source files yet — the package tree is in place via
  `.gitkeep` markers. Pushed to `origin/main`.
- Next concrete step: Stage 2 — implement BlueRankApplication, the
  PriorityEnforcerService skeleton (foreground, START_STICKY, LOW
  notification channel), BluetoothEventReceiver parsing, and
  BootReceiver. Logcat-only events, no Room yet.
- Blockers: none. (Note: host /tmp tmpfs is currently 100% full due to
  user data unrelated to BlueRank — flagged to user, not a blocker for
  this work since Gradle bootstrap was redirected to ~/.cache.)
- Decisions made this session (see "Decisions log" for full context):
  AUR android-studio + CLI-driven SDK install; google_apis x86_64
  system image for the AVD; env vars in a new ~/.zshrc.d/android-dev.zsh
  rather than editing ~/.zshrc; ktlint+detekt deferred to stage 5
  (plugins declared in version catalog but not applied yet); pinned
  Kotlin 2.0.21, AGP 8.7.3, Gradle 8.10.2, Compose BOM 2024.12.01,
  Hilt 2.52, Room 2.6.1.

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
- [ ] `BlueRankApplication` (Hilt, notification channel creation)
- [ ] Manifest wiring for Application class + foreground service permissions
- [ ] `PriorityEnforcerService` (foregroundServiceType="connectedDevice",
      LOW-importance notification, START_STICKY)
- [ ] `BluetoothEventReceiver` parsing ACL_CONNECTED, ACL_DISCONNECTED,
      A2DP_CONNECTION_STATE_CHANGED, HEADSET_CONNECTION_STATE_CHANGED
- [ ] `BootReceiver` (no-op for v0.1 beyond logging)
- [ ] Update PROGRESS.md and stop for review

#### Stage 3 — Persistence layer (Room + DataStore wiring)
- [ ] `EventLogEntry` entity + `EventLogDao` (cap at 5,000 rows)
- [ ] `BlueRankDatabase` Room class + Hilt module
- [ ] DataStore wrapper for `service_enabled` (and stub for `priority_list_v1`,
      `onboarding_complete`)
- [ ] Wire service to write events into Room
- [ ] Update PROGRESS.md and stop for review

#### Stage 4 — Minimal UI
- [ ] `MainActivity` (Compose)
- [ ] `HomeScreen` — master toggle + scrolling event log
- [ ] `HomeViewModel`
- [ ] Theme files (Material 3, light + dark)
- [ ] `PriorityRepository` (DataStore wrapper for `service_enabled`)
- [ ] Update PROGRESS.md and stop for review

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

## Backlog (not yet scheduled)

- Per CLAUDE.md / SPEC.md, the v0.2+ items below are tracked in SPEC.md
  rather than expanded here; we'll only break them down in PROGRESS.md
  when their session begins.
- v0.2: Add `LICENSE` (Apache-2.0) and per-file headers when first
  Kotlin code lands.
- v0.6: User-designed app icon (DIY); generate adaptive icon
  foreground/background + monochrome (themed icon, Android 13+).
- v1.0: Integrate Sentry SDK with opt-in toggle in Settings; private
  repo + open-core split for paid features.
- Privacy policy hosting decision (likely GitHub Pages once repo is
  public under Apache-2.0).
- Marketing site and Reddit announcement (v1.2).
- Per-app routing exploration (v2.0 paid tier candidate).

## Open questions for the user

- (none right now — Stage 1 will start once Stage 0 is approved)
