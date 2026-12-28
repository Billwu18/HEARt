# Tracking service lifecycle

This document records the service contract implemented by `TrackingService`.
It describes software behavior, not a claim that every OEM background policy or
physical audio route has been verified.

## State-transition contract

| Trigger | Required behavior |
|---|---|
| Explicit user start | Start only with a visible notification; clear the persisted manual-pause flag and initialize a fresh process-local monotonic anchor. |
| Sticky null-intent restart | Resume only when tracking is enabled, statistics are not manually paused, and notifications remain visible. |
| Process death/recreation | Close any stale open session at the last persisted observation; never back-fill the unobserved gap. |
| Audio-device/playback callback | Re-read current AudioManager state. Callback payloads are not treated as proof of playback or route. |
| Duplicate or delayed callback | May cause an observation refresh, but cannot count time with a zero/short elapsed interval or satisfy positive confirmation in a callback burst. |
| Explicit pause | Persist the paused intent, close the open session, flush best-effort, unregister callbacks, and stop the service. |
| Notification permission/switch lost | Stop counting and persist a paused state because the ongoing visible status is no longer available. |
| Unexpected service destruction | Settle only already-counted time, flush best-effort, and unregister callbacks; do not synthesize an active interval after destruction. |

## Positive observation confirmation

The estimator requires two valid positive observations before entering
`COUNTING`. In addition, the observations must be separated by at least 750 ms
of monotonic time. This prevents multiple callbacks delivered in a short burst
from masquerading as independent samples. A negative playback observation
still freezes counting immediately.

## Callback ownership

Both AudioManager callbacks and the heartbeat are serialized on the main
looper. Registration and unregistration are guarded by per-callback flags.
Callbacks only nudge the observation loop; every tick re-reads connected output
types, competing outputs, playback activity, and playback configurations.

## Verification boundary

JVM tests cover the pure estimator transition contract, including duplicate
positive observations. They cannot validate actual Bluetooth, wired, USB,
telephony, OEM process reclamation, reboot delivery, notification permission
revocation, or Android foreground-service restrictions. Those cases require
instrumentation and physical-device coverage. Do not treat this document as
evidence that those platform scenarios have passed.
