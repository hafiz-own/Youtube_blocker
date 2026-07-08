# YouTube Limiter — Specification v1

## 1. Overview

**What it is:** A single-purpose Android app that replaces Samsung Digital Wellbeing's App Timer for YouTube, with one key difference: any manually-set time limit automatically reverts to 0 (blocked) once it's no longer needed, instead of persisting until someone remembers to change it back.

**Who it's for:** Own, on a Samsung Galaxy A15 shared with several other people ("fellows"). Any of them — not just Own — can set a temporary limit.

**Problem it solves:** Digital Wellbeing's App Timer is a persistent, freely-editable value. When someone raises it to watch something and doesn't lower it back afterward, YouTube stays unblocked indefinitely — defeating Own's default 0-minute self-imposed limit, sometimes for days at a time.

**What it is NOT:**
- Not a general-purpose screen time / focus app
- Not a parental-control tool — no PIN gate, no approval workflow. Anyone holding the phone can set a limit
- Not a Play Store app — sideloaded, single device, single user, no cloud sync, no accounts
- Not a replacement for Digital Wellbeing for any app other than YouTube

## 2. Core Behavior

**Default state:** `limitMinutes = 0` → YouTube is blocked.

**Setting a limit:** Anyone opens the app's single screen, types any positive integer number of minutes, taps Save. `limitMinutes` is set to that value; YouTube becomes accessible immediately.

**Revert condition — whichever happens first:**

| Trigger | Definition |
|---|---|
| Idle timeout | 10 consecutive minutes since YouTube last left the foreground |
| Usage cap | Cumulative time YouTube has actually been in the foreground since the limit was last set reaches `limitMinutes` |

The moment either condition is met, `limitMinutes` resets to 0 automatically. No confirmation, no notification required — it just happens.

**Blocking:** Whenever YouTube attempts to come to the foreground while `limitMinutes == 0`, an overlay takes over the screen, in the spirit of Digital Wellbeing's "app paused" flow (exact visual pending — see §7).

## 3. User Stories & Acceptance Criteria

**Story 1:** As anyone using the shared phone, I want YouTube blocked by default, so it isn't accessible without a deliberate action.
- [ ] On fresh install, and after every revert, `limitMinutes` reads 0
- [ ] Opening YouTube while `limitMinutes == 0` shows the block overlay within 1 second of the app attempting to foreground, before any YouTube content is visible

**Story 2:** As anyone who wants to use YouTube, I want to set my own time limit, so I'm not blocked from legitimate use.
- [ ] The main screen accepts any positive integer minute value via direct number entry
- [ ] Saving a nonzero value unblocks YouTube within 1 second, with no restart required

**Story 3:** As Own, I want the limit to return to 0 without anyone remembering to do it, so the loophole that caused this app to exist is closed.
- [ ] If YouTube is opened and then backgrounded for ≥10 minutes with `limitMinutes` still >0, the app sets it back to 0 within 60 seconds of the threshold being crossed
- [ ] If cumulative YouTube foreground time since the limit was set reaches `limitMinutes`, the app sets it to 0 and shows the block overlay immediately — even mid-session, without requiring YouTube to be closed and reopened
- [ ] After either revert path fires, re-opening YouTube immediately shows the block overlay (proves the state actually persisted, not just an in-memory flag lost on process death)

**Story 4:** As Own, I want this to survive normal phone use, so I don't have to babysit it.
- [ ] Monitoring (foreground detection + idle/usage tracking) continues to function after a phone reboot, without reopening the app manually
- [ ] Monitoring continues to function after the phone has been idle/screen-off for several hours (survives Doze / App Standby)

## 4. Technical Architecture

**Platform:** Native Android, Kotlin, Android Studio + Gradle. No backend, no network calls, fully local.

**Components:**

1. **`YTMonitorService` (AccessibilityService)**
   - Listens for `TYPE_WINDOW_STATE_CHANGED` events
   - On a *new* foreground entry where `packageName == "com.google.android.youtube"`: record `foregroundEnteredAt = now`. If `limitMinutes > 0`, compute `remainingMs = limitMinutes*60_000 - cumulativeActiveMs` and schedule an in-process delayed check (`Handler.postDelayed`) for `remainingMs` from now. This is the usage-cap trigger — it has to fire live while YouTube may still be in the foreground, so it lives in the service process rather than WorkManager
   - On YouTube leaving the foreground (any other package's `TYPE_WINDOW_STATE_CHANGED` fires): add `now - foregroundEnteredAt` to `cumulativeActiveMs`; cancel the pending in-process delayed check; record `lastExitAt = now`; schedule a one-shot `WorkManager` job for `lastExitAt + 10 minutes` — this is the idle-timeout trigger
   - If YouTube re-enters the foreground before that WorkManager job fires, cancel the job (idle streak broken) and repeat the foreground-entry logic
   - Also owns showing/hiding the block overlay

2. **`RevertWorker` (WorkManager one-shot `Worker`)**
   - Fired only by the idle-timeout schedule above
   - On execution: if `limitMinutes` is still >0 (i.e. wasn't already reverted or re-extended in the meantime), set it to 0

3. **`SettingsActivity`** (single screen — Compose or plain View, your call)
   - One number field + Save button
   - On save: writes `limitMinutes`, resets `cumulativeActiveMs = 0`
   - Reachable both from the launcher icon and from a button on the block overlay (§7)

4. **`BlockOverlayService`**
   - Shown via `WindowManager.addView` with `TYPE_APPLICATION_OVERLAY`, triggered by `YTMonitorService` whenever YouTube foregrounds with `limitMinutes == 0`, or the instant the usage-cap check fires mid-session
   - Exact visual TBD — see §7

## 5. Data Model

All state lives in one `SharedPreferences` file (`ytlimiter_prefs`) — no database:

| Key | Type | Default | Meaning |
|---|---|---|---|
| `limitMinutes` | Int | 0 | Current allowed minutes; 0 = blocked |
| `cumulativeActiveMs` | Long | 0 | Foreground time accrued on YouTube since limit was last set nonzero |
| `foregroundEnteredAt` | Long (epoch ms) | — | Set only while YouTube is currently foregrounded; used to compute the final slice on exit |
| `lastExitAt` | Long (epoch ms) | — | Last time YouTube left the foreground; anchor for the idle-timeout WorkManager job |

## 6. Permissions & OS-Level Requirements

| Requirement | Why | Notes |
|---|---|---|
| Accessibility Service | Foreground-app detection | On Android 13+, sideloaded APKs need "Allow restricted settings" enabled manually first (Settings → Apps → [app] → ⋮), or the toggle won't even appear |
| `SYSTEM_ALERT_WINDOW` | Draw the block overlay | Runtime permission, granted via a Settings intent |
| Ignore battery optimization | Keep the service alive | Not a manifest permission — must be granted manually in Settings, or One UI's Adaptive Battery will kill the service within hours |
| ~~`PACKAGE_USAGE_STATS`~~ — deliberately NOT used | — | All timing is derived from the AccessibilityService's own event stream, so there's no need for the separate Usage Access grant that Digital Wellbeing itself requires |

## 7. Block Overlay and app UI/UX
- We need to copy the UI of the samsung wellbeing, I've provided the screenshots of exact what we need to copy, it's not any complex UI. Just copy it. The screenshots are in the folder.
- We need to copy color theme and borders radius and everything from UI
- Inside app time changing activity, only scrollbar is required, things above as you can see in screenshot are not required

## 8. Non-Goals (v1)

- No support for apps other than YouTube (package `com.google.android.youtube`) — no browser-based YouTube, no YouTube Music
- No PIN, password, or approval gate on setting a limit — anyone with the phone can change it
- No usage statistics, history, or charts
- No multi-device sync — state lives only on this one phone
- No Play Store distribution — sideloaded APK only

## 9. Technical Risks

```
Risk: One UI kills the AccessibilityService or WorkManager job under aggressive battery
management, silently breaking enforcement
Likelihood: high — the best-documented failure mode across every third-party blocker
researched earlier in this build
Mitigation: manual battery-optimization exemption (§6) + remove from the "sleeping apps"
list; consider a persistent low-priority foreground-service notification as a keep-alive
anchor if service death shows up in testing

Risk: Android 13+ "restricted settings" blocks the Accessibility toggle from even
appearing for a sideloaded APK
Likelihood: high, on first install
Mitigation: document the manual unlock path (Settings → Apps → [app] → ⋮ → Allow
restricted settings) as a required first-run step, not a bug

Risk: the usage-cap timer (in-process Handler, §4.1) is lost if the AccessibilityService
process is killed mid-session
Likelihood: medium
Mitigation: the idle-timeout path (WorkManager) is the backstop — even if the live
cap-check is lost, the 10-minute idle revert still fires once YouTube is eventually
backgrounded
```

## 10. Open Questions

- [ ] Min/target SDK — defaulting to minSdk 26 / targetSdk latest stable unless you want it pinned differently

## 11. The workflow of building
- **You are not supposed to build it in one go. We need to break whole thing in steps by making a big implementation plan. Starting from scaffolding to working on activities to copy UI and then building features and everything should be broken down into very small executable steps. Each step should be executable and testable. I should be able to test each step and verify it works. If it does not work i should be able to revert it and we should try again**