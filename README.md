# BlueRank

An Android app that lets you define a priority list of paired Bluetooth
devices and automatically routes audio to the highest-ranked device that's
currently in range.

It exists because Android's auto-connect behaviour is unpredictable when
you have multiple devices (car + headset + buds) within range
simultaneously. Pin a ranking once; BlueRank takes care of the rest in the
background.

## Status

Pre-release. v0.1 ships the foreground service, persistent event log, and
a minimal UI — enough to observe and debug Bluetooth state on your own
device. The rule engine (v0.2) and priority-list UI (v0.3) are next on the
roadmap. See [`PROGRESS.md`](PROGRESS.md) and [`SPEC.md`](SPEC.md).

## Requirements

- **JDK 17** (Temurin or any OpenJDK-17 distribution)
- **Android Studio Ladybug or newer** (the project uses Kotlin 2.0 + the
  Compose Compiler Multiplatform plugin, both of which need recent IDE
  support)
- **Android SDK Platform 35** (Android 15) and **build-tools 35.0.0**
- A device or emulator running **API 26+** (Android 8.0 or newer). For
  manual end-to-end testing you need a real Bluetooth device — the
  emulator can't drive A2DP/HEADSET state changes.

`JAVA_HOME` and `ANDROID_HOME` (or `ANDROID_SDK_ROOT`) need to point at
the right places; the Gradle wrapper handles everything else.

## Building

```bash
./gradlew assembleDebug
```

The full check chain that CI runs:

```bash
./gradlew ktlintCheck detekt test lint assembleDebug
```

To auto-fix style violations before pushing:

```bash
./gradlew ktlintFormat
```

## Architecture

The project is single-module (`:app`) and intentionally minimal. The
foreground service `PriorityEnforcerService` owns all Bluetooth listening
and (in v0.2+) policy enforcement. The UI is a thin Compose layer on top
of a Hilt-injected `HomeViewModel` that wraps a Room event log
(`EventLogDao`) and a DataStore settings repository
(`SettingsRepository`).

```
ui/ (Compose, Material 3)
  └─ HomeViewModel (Hilt)
       ├─ SettingsRepository (DataStore)
       └─ EventLogDao (Room)

service/PriorityEnforcerService (foreground, connectedDevice type)
  ├─ BluetoothEventReceiver (parses raw broadcasts)
  ├─ → EventLogDao (writes events to Room)
  └─ (v0.2) RuleEngine + ProfileEnforcer
```

[`CLAUDE.md`](CLAUDE.md) carries the longer-form architecture notes,
non-negotiable design choices, and the list of things to never do (no
`AccessibilityService`, no reflection on hidden APIs, no third-party
analytics in v1, etc.). [`SPEC.md`](SPEC.md) carries the milestone
breakdown.

## CI

GitHub Actions runs `ktlintCheck`, `detekt`, `test`, `lint`, and
`assembleDebug` on every push to `main` and on every PR. Reports from
failing runs are uploaded as artifacts. See
[`.github/workflows/ci.yml`](.github/workflows/ci.yml).

## Privacy

BlueRank does not make network calls in v1. Bluetooth event metadata
(device name, MAC address, connection state) is logged on-device only,
capped at the most recent 5,000 rows, and excluded from Android's cloud
auto-backup so device-name strings don't leave the phone. See
[`app/src/main/res/xml/backup_rules.xml`](app/src/main/res/xml/backup_rules.xml).

Crash reporting is opt-in and won't ship before v1.0.

## License

Apache-2.0 will be added with the first real Kotlin code; see the
decisions log in `PROGRESS.md`. Long-term plan is open-core: v1 core stays
Apache-2.0; paid v2 features (location rules, time-of-day rules, per-app
routing) live in a private repo.
