# CLAUDE.md

Context for Claude Code working on BlueRank. Read this first every session.

## What this app is

BlueRank is an Android app that lets users define a priority list of their
paired Bluetooth devices and automatically routes audio to the highest-ranked
device that's currently in range. It exists because Android's auto-connect
behavior is unpredictable when a user has multiple devices (car + headset +
buds) within range simultaneously.

The user (project owner) has a Pixel 7 Pro and built this to scratch their
own itch, with the intent to ship publicly on the Play Store.

## Tech stack — non-negotiable choices

- **Kotlin 2.0**, no Java
- **Jetpack Compose** + **Material 3** for all UI
- **Hilt** for dependency injection
- **Room** for the event log
- **DataStore (Preferences)** for the user's priority list and settings
- **Coroutines + Flow** for async (no RxJava, no LiveData)
- **minSdk 26** (Android 8.0), **targetSdk 35** (Android 15)
- **Kotlin DSL** Gradle files (`.kts`), version catalog (`libs.versions.toml`)

If you think you need to deviate, stop and ask.

## Architectural conventions

### The foreground service is the heart of the app

All Bluetooth listening and policy enforcement happens in a single foreground
service: `PriorityEnforcerService`. It must:

- Declare `foregroundServiceType="connectedDevice"` in the manifest. This is
  required by Android 14+ and is the correct type for Play Store policy.
- Call `startForeground()` within ~5 seconds of `onCreate()` or Android
  kills the process with an ANR.
- Use a LOW-importance notification channel — visible but silent.
- Be restartable on boot via a `BootReceiver` (only if the user has enabled
  the service — respect their off-state).
- Return `START_STICKY` from `onStartCommand` so the OS revives it after
  resource pressure kills.

### Layering

```
UI (Compose, Material 3)
  └─ ViewModel (Hilt)
       └─ Repository (one per concern)
            ├─ DataStore (priority list, prefs)
            └─ Room (event log)

PriorityEnforcerService
  ├─ BluetoothEventReceiver (parses raw broadcasts)
  ├─ RuleEngine (pure-function, unit-testable)
  └─ ProfileEnforcer (executes RuleEngine decisions)
```

The RuleEngine is a pure function: given a list of currently-connected
devices and the user's priority list, return a list of policy actions to
take. This is what we unit-test. The ProfileEnforcer wraps the actual
Android API calls and is harder to test, so we keep it thin.

### Things to NEVER do

- ❌ **No `AccessibilityService`.** This is the #1 reason Bluetooth utility
  apps get rejected from Play Store. We don't need it for our use case.
- ❌ **No reflection / hidden `@hide` APIs.** Use `BluetoothA2dp.setConnectionPolicy`
  and `BluetoothHeadset.setConnectionPolicy` (public APIs since 31). If you
  find yourself reaching for reflection, stop and find another way.
- ❌ **No root requirement.** Must work on stock Pixel.
- ❌ **No background work outside the foreground service.** Android will
  kill anything else within minutes.
- ❌ **No network calls in v1.** The app should function with airplane mode
  on (apart from Bluetooth itself). When monetization launches, license
  checks will be the only network surface.
- ❌ **No third-party analytics or crash reporting in v1.** Privacy
  positioning is part of the product. Add Firebase Crashlytics only if
  the user explicitly says so, and only opt-in.
- ❌ **No forced disconnects as the primary mechanism.** Use connection
  policy changes (POLICY_FORBIDDEN). Forced disconnects flap and look
  buggy. Policies are persistent and clean.

### Things to ALWAYS do

- ✅ Wrap every BT API call in `try { ... } catch (SecurityException) { ... }`.
  Permission state can change at runtime.
- ✅ Check `BLUETOOTH_CONNECT` permission before any device interaction
  on API 31+.
- ✅ Add a 500ms debounce before the RuleEngine reacts. When two devices
  connect within a short window, we get overlapping ACL/A2DP events. Wait
  for the dust to settle, then decide. This is the difference between
  "feels reliable" and "feels janky."
- ✅ Log every BT event AND every action the engine takes to Room. Beta
  testers will report weird behavior; the log is how we debug.
- ✅ Cap the event log at 5,000 rows.
- ✅ Use `@RequiresPermission` annotations on functions that need BT perms.

## Permissions

- `BLUETOOTH_CONNECT` (runtime, API 31+) — required for everything
- `BLUETOOTH_SCAN` with `neverForLocation` flag (runtime, API 31+) — for
  the broadcast receivers
- `POST_NOTIFICATIONS` (runtime, API 33+) — for the foreground notification
- `FOREGROUND_SERVICE` (manifest)
- `FOREGROUND_SERVICE_CONNECTED_DEVICE` (manifest, API 34+)
- `RECEIVE_BOOT_COMPLETED` (manifest) — for restart after reboot

Pre-API-31 fallbacks (`BLUETOOTH`, `BLUETOOTH_ADMIN`) declared with
`maxSdkVersion="30"`.

## Monetization architecture (forward-looking)

The user wants a paid tier eventually. Architect now so we don't have to
refactor later:

- A `LicenseRepository` interface that v1 implements as `AlwaysFreeLicense`.
  Swap to a real implementation when the paid tier ships.
- A `Feature` enum (e.g., `MULTIPLE_PROFILES`, `LOCATION_RULES`) that gates
  features through a single `featureGate.isUnlocked(feature)` call.
- v1 ships with `isUnlocked` always returning true. No accounts, no billing,
  no network calls. The plumbing exists; it's just dormant.

When the paid tier ships (post v1.0), we add Play Billing Library and a
license-cache repository. No UI rewrite required.

## Testing strategy

- **Unit test** the RuleEngine exhaustively. Pure functions, easy.
- **Unit test** the priority-list repository's serialization edge cases.
- **Don't bother** unit-testing the BT API wrapper — it's a thin shim and
  the emulator can't validate it.
- **Manual test** on the user's Pixel 7 Pro with their actual car + headset.
  This is the only test that matters for end-to-end correctness.

## Build / CI

- Gradle wrapper checked in
- GitHub Actions workflow at `.github/workflows/ci.yml`
- CI runs: ktlint, detekt, unit tests, lint, assembleDebug
- No release signing in CI (yet) — manual signed builds via Android Studio
  for v0.x; revisit for v1.0

## Working style

- The user has "some" Android experience. Don't over-explain Kotlin or
  basic Compose; do explain Android-specific gotchas (foreground service
  rules, permission migration, OEM battery quirks).
- The user wants "Play Store from day one." Reject any approach that would
  fail Play Store review even if it's technically simpler.
- Per-milestone work: don't get ahead of the spec. If a feature isn't in
  the current milestone in SPEC.md, don't build it yet. Note it as a TODO
  for a future milestone instead.
- When in doubt about a product decision, ask the user before coding it.

## Project tracker (PROGRESS.md) — read and write every session

Because each Claude Code session starts with no memory of prior sessions,
`PROGRESS.md` is the source of truth for project state. Treat it as a
living document.

**At the start of every session:** read `PROGRESS.md` in full before
doing anything else. Use it to orient yourself: what milestone are we in,
what's done, what's blocked, what decisions were made.

**During the session:** update `PROGRESS.md` whenever any of these happen:
- A milestone task is completed (move from "In progress" to "Done")
- A new task is discovered (add to "In progress" or "Backlog")
- A decision is made that future sessions need to know about
- A blocker is hit
- The user changes scope or priorities

**At the end of every session:** update the "Last session summary"
section with: what was accomplished, what's the next concrete step,
what's blocked, any decisions made. This is what the next session will
read first.

**Structure of PROGRESS.md** (create on first session if missing):

```markdown
# BlueRank — Project Tracker

**Current milestone:** v0.X
**Last updated:** YYYY-MM-DD by [session N]

## Last session summary
- What was done:
- Next concrete step:
- Blockers:
- Decisions made:

## Milestone status
### v0.1 — Project skeleton + observation
- [x] Done item
- [ ] Pending item
- [ ] ...

### v0.2 — ...

## Decisions log (append-only)
- YYYY-MM-DD: Chose X over Y because [reason]
- YYYY-MM-DD: Deferred Z to v0.6 because [reason]

## Backlog (not yet scheduled)
- Idea 1
- Idea 2

## Open questions for the user
- Question 1
- Question 2
```

The decisions log is append-only. Never delete entries — future sessions
need to know what was decided AND why, even if a decision is later
reversed (in which case append a new entry overriding the old one).

If you find yourself making the same decision a previous session already
made, that's a signal you didn't read PROGRESS.md carefully. Re-read it.

## Commit discipline

Frequent commits are non-negotiable. They're the second line of defense
against session memory loss — if PROGRESS.md drifts from reality, the
commit history is the ground truth.

**Commit cadence:**
- Commit at every logical unit of work, not at the end of a session.
  A logical unit is "this change is independently reviewable and the
  build passes." Roughly: every 50–200 lines, or every 15–30 minutes of
  work, whichever comes first.
- Always commit before stopping for user review. The user should be able
  to see exactly what changed since the last review point.
- Always commit before switching contexts (e.g., finishing the rule
  engine and starting on the UI).
- Never bundle unrelated changes into a single commit.

**Commit message format (Conventional Commits):**
```
feat: short imperative summary

Optional longer body explaining the why.
References PROGRESS.md milestone if relevant: v0.2 task #3.
```

Prefixes: `feat:`, `fix:`, `chore:`, `refactor:`, `test:`, `docs:`,
`build:`, `ci:`, `style:`.

**At session end:**
- All work-in-progress committed (use `wip:` prefix if genuinely
  unfinished and you want to flag it)
- Working tree clean (`git status` shows nothing)
- PROGRESS.md updated and committed as the LAST commit of the session,
  so its timestamp matches reality

**If a session ends mid-task with an uncommittable mess:** stash it
(`git stash push -m "session N WIP: <description>"`) and note the stash
in PROGRESS.md. Don't leave the working tree dirty.

## Environment

- The first session ran a prerequisite check and saved results to
  `.bluerank-env-check.md`. Read it at the start of every new session
  to confirm the environment is still healthy.
- If `.bluerank-env-check.md` is missing or older than 30 days, re-run
  the prerequisite check (same scope as the original Stage 0).
- Never modify the user's system without confirmation. No sudo, no
  shell-rc edits, no global package installs without asking.
- If a build fails for environment reasons (wrong JDK, missing SDK
  component, ADB not on PATH), surface the diagnosis BEFORE attempting
  fixes. Don't guess-and-check.

## Roadmap reference

See `SPEC.md` for the full milestone breakdown with acceptance criteria.
At a glance:

- v0.1 — Foreground service + event log (observation only)
- v0.2 — Rule engine + profile enforcement
- v0.3 — Priority list UI
- v0.4 — Onboarding, permissions UX, battery opt
- v0.5 — Per-profile priority (media vs calls)
- v0.6 — Polish + edge cases
- v1.0 — Play Store internal testing
- v1.1 — Closed beta
- v1.2 — Public release
- v2.0 — Paid tier

## Open decisions (flag to user when relevant)

- **License**: not yet chosen. Don't add a LICENSE file or license headers
  until the user decides.
- **App icon**: placeholder until v0.4. Don't waste a session on icon
  design before then.
- **Crash reporting**: deferred. Don't add without explicit user approval.
