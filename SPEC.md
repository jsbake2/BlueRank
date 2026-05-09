# SPEC.md

The complete spec for BlueRank. Claude Code should refer to this whenever
a question about scope, behavior, or acceptance arises. If something isn't
in here, ask the user before building it.

---

## 1. Product

### 1.1 One-line description

BlueRank lets you rank your paired Bluetooth devices and automatically
routes audio to the highest-ranked device that's currently connectable —
so your headset never loses to your car (or vice versa) again.

### 1.2 Target user

Pixel and stock-Android users who own multiple Bluetooth audio devices
(typically: a car/head-unit, a headset, earbuds) and are frustrated by
unpredictable auto-connect behavior. Power users who want deterministic
control without rooting their phone.

### 1.3 Core user story

> As someone with a car Bluetooth and a headset, when both are in range,
> I want my headset to win — every time, automatically, without me touching
> the phone while driving.

### 1.4 Non-goals

- Cross-platform (iOS, desktop) — Android only
- Cloud sync of priority lists
- Companion device coordination
- Fine-grained per-app routing (route Spotify to A, podcasts to B)
- Any feature requiring root or accessibility service

---

## 2. The priority rule, precisely

### 2.1 Single-rank model (v1)

Each device in the priority list has a single integer rank. Index 0 is
highest priority. Lower index always wins over higher index.

**When event "device X connected (profile P)" arrives:**

1. Look up X's rank. If X is not in the priority list, ignore (let Android
   handle it normally).
2. For every other device Y currently connected on profile P:
   - If Y's rank is lower (i.e., Y is higher priority): set
     `setConnectionPolicy(X, P, POLICY_FORBIDDEN)`. X loses.
   - If Y's rank is higher (i.e., X is higher priority): set
     `setConnectionPolicy(Y, P, POLICY_FORBIDDEN)`. Y loses.
3. Devices not in the priority list are never demoted by us — we only
   manage policies for devices the user explicitly ranked.

**When event "device X disconnected (profile P)" arrives:**

1. Find the highest-ranked device in the priority list that is *paired but
   not currently policy-forbidden on P*.
2. For all lower-ranked devices on profile P, restore
   `setConnectionPolicy(POLICY_ALLOWED)` so they're available as fallback
   if the higher-ranked device goes out of range.

### 2.2 Per-profile rank (v0.5)

The data model from day one supports two ranks per device: `mediaRank`
(controls A2DP) and `callRank` (controls HFP/HSP). v1 ships with a single
combined "rank" exposed in the UI; v0.5 splits the UI to expose both.

### 2.3 Debounce

Events arrive in clusters when two devices connect/disconnect near each
other. The RuleEngine waits 500ms after the last event before deciding,
to avoid flapping. A trailing-edge debounce, not leading-edge.

### 2.4 Devices not in the priority list

Default behavior: ignore. We never touch policies for devices the user
hasn't ranked. This is important — users have BT keyboards, fitness
trackers, smart watches, and we should never interfere with those.

---

## 3. Data model

### 3.1 Persistent storage

**DataStore (Preferences) — key: `priority_list_v1`**

- Value: ordered list of MAC addresses (pipe-separated string for v1)
- Position = rank (index 0 highest)
- Reasoning: Preferences DataStore is enough; we don't need ProtoStore for
  this scale. Migrate to ProtoStore if/when we add per-profile ranks with
  named groups.

**DataStore — key: `service_enabled`**

- Boolean. Whether the user has turned the master switch on.

**DataStore — key: `onboarding_complete`**

- Boolean. Whether the user has finished the first-run flow.

**Room — `event_log` table**

```kotlin
@Entity(tableName = "event_log")
data class EventLogEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val deviceAddress: String,
    val deviceName: String?,
    val type: String,        // ACL_CONNECTED, A2DP_CONNECTED, POLICY_APPLIED, etc.
    val profile: String?,    // A2DP, HEADSET, null
    val note: String?,       // Engine reasoning for actions
)
```

- Capped at 5,000 rows
- Trim on insert (cheap query, runs every event)

**Room — `device_metadata` table** (v0.3+)

```kotlin
@Entity(tableName = "device_metadata")
data class DeviceMetadata(
    @PrimaryKey val address: String,
    val cachedName: String,        // last-known name when device unavailable
    val mediaRank: Int? = null,    // null = use combined rank
    val callRank: Int? = null,     // null = use combined rank
    val combinedRank: Int? = null, // single-rank fallback for v1 UI
    val lastSeen: Long,
)
```

### 3.2 No off-device data

The app never makes network calls in v1. Privacy policy will reflect this.

---

## 4. UI surfaces

### 4.1 Screens (v1 scope)

1. **Onboarding** — three-screen carousel: what it does, permission grants,
   battery optimization request
2. **Home / Priority List** — drag-to-reorder list of paired devices, with
   master enable/disable switch at top
3. **Device Detail** — per-device settings (rank, optional per-profile
   override, "exclude from BlueRank")
4. **Settings** — about, privacy policy link, event log access, "reset
   everything"
5. **Event Log** — read-only list, filterable by device

### 4.2 Visual design

- Material 3 with dynamic color (`Material You`) on Android 12+
- Light + dark themes both required
- No custom design system in v1 — Material 3 defaults are fine
- App icon: deferred to v0.6, use Android Studio default until then

### 4.3 Notification

- Channel: `bluerank_service`, IMPORTANCE_LOW
- Title: "BlueRank is active"
- Subtitle: dynamic — "Headset has priority" / "Car is highest-ranked
  device in range" / etc.
- Tap → opens MainActivity
- Persistent (`setOngoing(true)`)

---

## 5. Permissions UX

The single biggest reason apps like this feel broken is permission
mishandling. Treat this as a first-class feature, not a chore.

### 5.1 Permission flow

Triggered during onboarding, NOT on first BT event. Order:

1. Show explanation screen: "BlueRank needs to see your Bluetooth devices.
   We never access your location or your contacts."
2. Request `BLUETOOTH_CONNECT` and `BLUETOOTH_SCAN` together.
3. If user denied with "don't ask again", show recovery screen with
   button that opens app settings.
4. Request `POST_NOTIFICATIONS` (API 33+). Explain: "We show a quiet
   notification while running because Android requires it for background
   services."
5. Request battery optimization exemption via `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`.
   Explain why. If user declines, app still works but warn that the
   service may get killed.

### 5.2 Permission state must be reactive

The UI checks permission state every time the app comes to foreground
(via `LifecycleEventObserver.ON_RESUME`). If a permission was revoked
in system settings, the home screen shows a banner with a fix-it button.

---

## 6. Edge cases the engine must handle

- Bluetooth turned off, then back on → reconcile state on `STATE_ON`
- Phone reboots → `BootReceiver` restarts the service if enabled
- User unpairs a device that's in the priority list → remove from list
  silently
- Device renamed in system settings → update `cachedName` on next event
- Two devices in the priority list connect simultaneously → debounce,
  then resolve in rank order
- Device connects on one profile but not the other (e.g., car connects
  HFP only because A2DP timed out) → handle each profile independently
- User disables service while devices are policy-forbidden → restore
  POLICY_ALLOWED for all managed devices before stopping
- App is uninstalled → policies persist on the BT subsystem. We document
  this; no programmatic fix is possible. Onboarding mentions it.

---

## 7. Milestones

Each milestone is a separate Claude Code session (or a few). Don't
build ahead. Each has acceptance criteria — when those pass, the
milestone is done.

### v0.1 — Project skeleton + observation

**Goal:** Foreground service runs, listens to BT events, logs them. UI
shows the live log. No rule engine yet. The point is to verify the event
stream is reliable on real hardware.

**Build:**
- Gradle project structure with version catalog
- Hilt setup
- AndroidManifest with all permissions and service declaration
- `BlueRankApplication` with notification channel creation
- `PriorityEnforcerService` (foreground, listens, logs only)
- `BluetoothEventReceiver` parsing ACL_CONNECTED, ACL_DISCONNECTED,
  A2DP_CONNECTION_STATE_CHANGED, HEADSET_CONNECTION_STATE_CHANGED
- Room database with `event_log` table + DAO
- DataStore wrapper for `service_enabled`
- One-screen Compose UI: switch + scrolling log
- `BootReceiver` (no-op for now beyond logging)
- README.md with build instructions
- `.github/workflows/ci.yml` running tests + assembleDebug

**Acceptance:**
- App installs on Pixel 7 Pro with Android 15
- Permission grants work on first launch
- Toggling the switch starts/stops the service; notification appears/
  disappears
- Connecting a Bluetooth device produces visible log entries within 2s
- App can be killed via swipe and the service keeps running
- After reboot with switch on, service auto-starts within 30s of unlock
- CI passes

### v0.2 — Rule engine + profile enforcement

**Goal:** The app actually does its job for a single rank model.

**Build:**
- `RuleEngine`: pure-function evaluation, takes `(priorityList, currentlyConnected, event)` → `List<PolicyAction>`
- `ProfileEnforcer`: applies PolicyAction list via `BluetoothA2dp.setConnectionPolicy` and `BluetoothHeadset.setConnectionPolicy`
- 500ms trailing-edge debouncer between event arrival and engine evaluation
- State reconciliation on Bluetooth `STATE_ON`
- Restore POLICY_ALLOWED for all managed devices when service stops
- Hardcoded test priority list (read from DataStore but no UI to edit yet)
- Engine logs reasoning to event log (`note` field)
- Unit tests for RuleEngine: ≥15 cases covering single-device, two-device,
  three-device, debounce edge, devices-not-in-list, profile mismatch

**Acceptance:**
- With test list set to [headset, car], headset wins in real driving
  conditions ≥9 of 10 trials
- Removing headset from range, car becomes available within ~3s
- Returning headset to range, headset wins again
- Disabling the service via switch restores all devices to normal Android
  behavior (no leftover POLICY_FORBIDDEN)
- Unit tests all green
- No crashes, no SecurityExceptions in 1 hour of use

### v0.3 — Priority list UI

**Goal:** Real users can configure their priority list.

**Build:**
- Home screen: master switch + drag-to-reorder list of devices
- Device list sourced from `getBondedDevices()`, joined with our
  `device_metadata` table (so unpaired-but-cached devices show as
  "(not currently paired)")
- Drag-to-reorder using `Modifier.draggable` or a Compose reorderable lib
  (research: `sh.calvin.reorderable` or roll our own — pick simplest)
- Empty state: "Pair a Bluetooth device to start ranking"
- Per-row chip showing live status: connected (green), in range (blue),
  forbidden (gray)
- Long-press → device detail screen (read-only for v0.3)
- Settings screen with link to event log

**Acceptance:**
- Drag-to-reorder feels native (no layout flicker, smooth animation)
- Reorder persists across app restart and reboot
- Adding a new device (pair via system settings, return to BlueRank)
  shows it in the list within 2s
- Removing a device (unpair) removes it from the list
- Master switch shows correct state after permission revocation

### v0.4 — Onboarding, permissions UX, battery optimization

**Goal:** A non-technical user can install and configure the app
without help.

**Build:**
- Three-screen onboarding carousel
- Permission rationale screens with retry paths
- Battery optimization request flow
- "Permissions are not granted" banner on home if state degrades
- Settings → "Re-run onboarding" for testing
- First app icon (still a placeholder, but a real one — not Android Studio
  default green robot)

**Acceptance:**
- Fresh install → first screen is onboarding
- Every permission denial has a recovery path
- Revoking a permission in system settings shows a banner within 2s of
  app foreground
- Battery opt request completes; declining doesn't break the app
- A non-technical friend can install and complete setup unaided

### v0.5 — Per-profile priority

**Goal:** Users can have car for calls, headset for media (or any combination).

**Build:**
- Device detail screen: separate sliders/dropdowns for media rank and call rank
- "Use single rank for both" default to preserve v0.4 behavior
- RuleEngine extension: evaluate A2DP and HFP independently
- Migration: existing combined rank → both media and call rank set to same value
- UI affordance to "split" or "combine" ranks per device

**Acceptance:**
- A device set to media-rank-1 / call-rank-3 wins media but loses calls
  to a higher-ranked call device
- Migration from v0.4 priority lists is lossless
- Splitting then re-combining a device's ranks doesn't lose data
- Unit tests cover ≥10 mixed-profile scenarios

### v0.6 — Polish + edge cases

**Goal:** Production-ready quality.

**Build:**
- Real app icon (commission or design — flag to user)
- Light/dark theme polish
- Accessibility audit (TalkBack, large text, color contrast)
- Edge case hardening from Section 6 of this spec
- Crash-free baseline (manual testing on Pixel 7 Pro for ≥1 week)
- Privacy policy (hosted somewhere — flag to user; GitHub Pages is fine
  if we open-source)
- Play Store store listing copy + screenshots
- Internal testing track APK build

**Acceptance:**
- TalkBack can navigate every screen
- All Section 6 edge cases pass manual test
- One week of daily use without a crash or wrong-device incident
- Play Store internal testing review approves the app

### v1.0 — Internal testing release

**Goal:** Up on Play Store internal testing track. ≤10 testers.

**Build:**
- Release signing config
- ProGuard/R8 rules verified (BT classes need keep rules — research)
- Crash reporting opt-in (still optional — flag to user; Sentry vs
  Crashlytics decision)
- Feedback channel (GitHub issues if open-sourced; Google Form if not)

**Acceptance:**
- App appears in Play Store for invited testers
- ≥5 testers complete onboarding successfully
- ≥48 hours of multi-tester use without P0 bugs

### v1.1 — Closed beta

**Goal:** ≤200 testers via Play Store closed track.

**Build:**
- Triage workflow for tester feedback
- Bug fixes from internal testing
- Localization stub: extract all strings, English only for now

**Acceptance:**
- Tester retention ≥50% week-over-week
- Crash-free sessions ≥99.5%
- No Play Store policy violations flagged

### v1.2 — Public release

**Goal:** Open the app to the public.

**Build:**
- Production track release
- Marketing site (single page, GitHub Pages — flag to user)
- Reddit r/GooglePixel and r/Android announcement (flag to user)

**Acceptance:**
- App is publicly searchable on Play Store
- ≥100 installs in first week without major incidents

### v2.0 — Paid tier (post-launch)

**Goal:** Sustainable revenue without compromising the free experience.

**Build:**
- Play Billing Library integration
- Real `LicenseRepository` implementation backing the v1 stub
- Paid features (TBD; candidates: location-based rules, time-of-day rules,
  per-app routing if Android allows it by then)

Acceptance criteria deferred — paid tier needs market research first.

---

## 8. CI/CD spec (v0.1)

`.github/workflows/ci.yml` runs on push and PR:

```yaml
- Checkout
- Set up JDK 17
- Set up Gradle with caching
- Run: ./gradlew ktlintCheck detekt test lint assembleDebug
- Upload debug APK as artifact
```

Add ktlint and detekt to project as v0.1 work. Configure detekt with a
moderately strict ruleset; we'll relax/tighten as we go.

Release builds NOT in CI for v0.1–v0.6. Manual signed builds via Android
Studio. Revisit for v1.0.

---

## 9. Decisions deferred to user

- **License**: Open source vs source-available vs closed. Decide before
  v1.0. Don't add a LICENSE file until decided.
- **Crash reporting**: Sentry vs Firebase Crashlytics vs none. Decide
  before v1.0.
- **App icon**: Design at v0.6. Commission or DIY?
- **Marketing site**: Build at v1.2. GitHub Pages vs custom domain?
- **Privacy policy hosting**: GitHub Pages vs other. Tied to license decision.
- **Paid features**: Defer to v2.0 spec session.
