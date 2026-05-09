# Kickoff prompt for Claude Code

Save `CLAUDE.md` and `SPEC.md` to the root of an empty repo, then start a
Claude Code session in that directory and paste the prompt below as your
first message.

---

## The prompt

> I'm starting a new Android project called BlueRank. Please read CLAUDE.md
> and SPEC.md in this directory before doing anything else — they contain
> the architecture decisions, conventions, and the full milestone spec.
>
> For this first session, scaffold the v0.1 project structure described
> in SPEC.md section 7 ("v0.1 — Project skeleton + observation"). I want
> you to do this in stages, stopping for my review between each:
>
> **Stage 0: Environment check.** Before writing anything, verify my dev
> environment has everything needed and offer to install what's missing.
> Specifically:
>
> - Detect my OS (macOS, Linux, or Windows/WSL) and use the right package
>   manager.
> - Check for: JDK 17 (required, not 21+ — AGP compatibility), Android
>   command-line tools or Android Studio, the Android SDK with platform
>   API 35 and build-tools matching, an emulator or a connected physical
>   device with USB debugging, Git, and `adb` on PATH.
> - For each missing item, tell me what's missing, what command would
>   install it on my OS, and ASK before running anything that modifies my
>   system. Don't sudo without confirmation. Don't touch my shell rc files
>   without confirmation.
> - If `JAVA_HOME` is unset or points at a non-17 JDK, flag it and offer
>   to set it for the session (export in the current shell) vs persist it
>   (write to shell rc). Let me choose.
> - If Android SDK isn't installed, prefer recommending Android Studio
>   over command-line-tools-only since I'll want the IDE anyway. But if I
>   say I'm CLI-only, fall back to `cmdline-tools` + `sdkmanager`.
> - Verify a device is reachable: run `adb devices` and confirm at least
>   one device or emulator shows up. If not, tell me what to do (enable
>   USB debugging on the Pixel, or start an emulator) and wait.
> - At the end, print a summary: ✅ for what's good, ⚠️ for what I
>   declined to install (with the consequence), ❌ for blockers.
> - If anything is a blocker, stop here. Don't proceed to Stage 1 until
>   blockers are resolved.
>
> Save the check results to `.bluerank-env-check.md` in the repo root so
> we have a record. Add that file to `.gitignore` (or to `.git/info/exclude`
> if `.gitignore` doesn't exist yet) — it's local-machine-specific.
>
> Then create `PROGRESS.md` at the repo root using the structure described
> in CLAUDE.md ("Project tracker" section). Initialize it with the v0.1
> task list from SPEC.md section 7, all unchecked. This file is the
> source of truth for project state across sessions — read it first
> every session, update it as work progresses, write the session summary
> at session end.
>
> Commit `.gitignore`, `CLAUDE.md`, `SPEC.md`, and `PROGRESS.md` together
> as the first commit: `chore: initialize project tracker and handoff docs`.
>
> **Stage 1: Project structure only.** Create the Gradle files
> (`build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`,
> `gradle/libs.versions.toml`, `app/build.gradle.kts`), the empty package
> directory tree under `app/src/main/java/com/bluerank/app/`, the
> `AndroidManifest.xml`, and basic resources (`strings.xml`, `themes.xml`,
> `backup_rules.xml`, `data_extraction_rules.xml`). No Kotlin code yet.
> Commit (`chore: scaffold gradle project structure`), update PROGRESS.md
> to mark the relevant tasks done, and stop for review.
>
> **Stage 2: Foreground service skeleton.** After I approve stage 1,
> implement `BlueRankApplication`, `PriorityEnforcerService`, the
> `BluetoothEventReceiver` parsing logic, and `BootReceiver`. Make the
> service log raw events to Logcat only (no Room yet). Commit at logical
> sub-units (one for the Application class + manifest wiring, one for
> the service skeleton, one for the receiver), update PROGRESS.md, stop
> for review.
>
> **Stage 3: Persistence layer.** Add the Room database, DAO, entity, and
> Hilt module. Wire the service to write events to Room. Commit per
> logical unit (entity + DAO together, Hilt module separately, service
> wiring last), update PROGRESS.md, stop for review.
>
> **Stage 4: Minimal UI.** Add `MainActivity`, `HomeScreen`, `HomeViewModel`,
> theme files, and the `PriorityRepository` (DataStore wrapper for the
> `service_enabled` flag). Just enough UI to toggle the service and view
> the live event log. Commit per logical unit, update PROGRESS.md, stop
> for review.
>
> **Stage 5: CI.** Add `.github/workflows/ci.yml`, ktlint config, detekt
> config, and a `README.md` with build instructions. Verify CI passes
> locally (`./gradlew ktlintCheck detekt test lint assembleDebug`).
> Commit, update PROGRESS.md to mark v0.1 complete, write the session
> summary in PROGRESS.md, commit the PROGRESS.md update as the final
> commit of the session.
>
> Conventions to follow:
> - Kotlin DSL Gradle, version catalog
> - Conventional Commits: `feat:`, `fix:`, `chore:`, `refactor:`, `test:`,
>   `docs:`, `build:`, `ci:` — never bundle unrelated changes
> - Commit at every logical unit, not just at stage boundaries — small
>   commits are the safety net against memory loss
> - Always commit before stopping for review so I can see exactly what
>   changed
> - Always update PROGRESS.md before the session ends, and commit it last
> - Don't build anything that's scheduled for v0.2 or later
> - When in doubt about a product decision, ask me before coding
> - Don't add a LICENSE file yet — that decision is deferred
>
> Start with stage 0 now.

---

## Before you paste this

Make sure you have:

1. An empty Git repo (locally and on GitHub if you want CI to run)
2. Android Studio Ladybug or newer installed
3. JDK 17 available
4. Both `CLAUDE.md` and `SPEC.md` committed to the repo root

## What to expect

Claude Code should produce roughly one PR-sized chunk per stage. If it
tries to barrel through all five stages without stopping, interrupt and
remind it of the staging plan. If it tries to build v0.2 features
(rule engine, profile enforcement) during v0.1, redirect it back to the
spec.

## When stage 5 is done

You should be able to:

- Open the project in Android Studio and have it sync cleanly
- Build and install on your Pixel 7 Pro
- Toggle the master switch and see the foreground notification appear
- Connect your headset/car and watch events stream into the on-screen log
- Push to GitHub and watch CI pass

That's the end of v0.1. Use it for several days of normal driving. Come
back with the event log and we'll design the v0.2 rule engine based on
what your specific devices actually do.

## Future-session prompts

For v0.2 and beyond, the prompt is much shorter. Something like:

> Read CLAUDE.md, SPEC.md, and PROGRESS.md. Confirm the environment is
> still healthy per `.bluerank-env-check.md`. Then implement v0.2 (rule
> engine + profile enforcement) per the spec. Stage it: pure RuleEngine
> first with unit tests, then ProfileEnforcer, then wire it into the
> service, then manual testing checklist. Commit per logical unit, update
> PROGRESS.md as you go, write the session summary at the end.
