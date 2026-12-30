# Tracking service lifecycle

This document separates deterministic app behavior from Android/OEM behavior that requires a real device.

## State-transition contract

| Event | Required behavior | User-intent precedence |
|---|---|---|
| Explicit user start | Start foreground service only when its ongoing notification can be shown; initialize a process-local monotonic anchor. | Explicit start may clear manual pause. |
| Boot/package-update receiver | Check onboarding, tracking enabled, auto-resume preference, manual pause, and notification visibility. | Receiver cannot clear manual pause; service rechecks boot opt-in. |
| Bluetooth connection recovery | Request recovery only if tracking was already enabled and not manually paused; otherwise show the optional prompt. | Connection callbacks never resume a paused tracker. |
| Sticky null-intent recreation | Resume only if tracking is enabled, statistics are not paused, and notifications remain visible. | Service rechecks persisted intent before recovery. |
| Process death/recreation | Close stale open session at the last persisted observation; initialize a new monotonic anchor. | Never back-fill the unobserved process-death gap. |
| Audio route/playback callback | Callback only nudges a fresh read of current AudioManager state. | Callback payload is not proof of route or playback. |
| Explicit pause | Persist `statsPaused=true`, close the open session, flush best-effort, unregister callbacks, and stop foreground service. | Always wins over subsequent automatic callbacks. |
| Notification visibility lost | Persist paused state, close session, flush, unregister callbacks, and stop. | No invisible background counting. |
| Unexpected service destruction | Close session at the last observed boundary, flush best-effort, remove heartbeat and unregister callbacks. | Do not invent time after destruction. |

## Audio route and playback classification

Bluetooth A2DP/BLE headset, wired headset/headphones, USB headset, and hearing aid are headphone candidates. HDMI, line, AUX, BLE speaker, USB device/accessory, and dock outputs are competing external routes. Exactly one headphone candidate and no competing output is required for a countable route. Multiple headphone devices, or a headphone plus a competing output, remain ambiguous. Device enumeration order does not affect classification.

Android reports available output devices, not guaranteed user-selected acoustic routing. The app cross-checks route state with `isMusicActive`, active playback-configuration usage, and communication mode. Calls and voice-communication modes are always unconfirmed and cannot be counted.

## Callback lifecycle

Device and playback callbacks are registered once per service instance. Registration and unregistration are idempotent; local ownership is reset even if Android throws during unregister. Both callbacks and heartbeat run on the main looper. Duplicate or delayed callbacks cannot directly add duration.

Positive playback confirmation requires two eligible observations separated by at least 750 ms of monotonic time. Negative playback observations freeze counting immediately. Duration is credited only to the previous observation and only across a bounded monotonic interval.

## Session and restart invariants

- At most one session may be open. A new session is created only when the reducer enters `COUNTING` and no open session exists.
- A process generation never compares monotonic timestamps with the previous one.
- System recovery uses a distinct action from explicit user start. The service rechecks `trackingEnabled`, `statsPaused`, notification visibility, and (for boot recovery) the boot opt-in; it never clears `statsPaused`.
- Explicit pause and notification loss remove the heartbeat and release the partial wake lock and callback registrations.

## Verification boundary

JVM tests cover route classification, estimator transitions, resume policy, and idempotent callback registration. Android instrumentation tests exercise service start/pause teardown, rejection of a delayed recovery after manual pause, and AudioManager callback registration on an API 33 emulator in CI (also executed on a physical Android 17 / ColorOS 17 device). Rejected commands that arrive via startForegroundService() still satisfy the startForeground() contract before stopping, preventing ForegroundServiceDidNotStartInTimeException. Emulators cannot reproduce physical Bluetooth pairing, wired insertion, USB DAC hot-plug, OEM process reclamation, ColorOS battery policies, or every reboot path. Those scenarios still require physical-device testing across supported OEMs.
