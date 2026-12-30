# HEARt

**English** | [简体中文](README.zh-CN.md)

HEARt (听刻) is a **local-first Android listening-habit app**. It uses public
system APIs to estimate headphone playback time, helps you review your listening
rhythm by day and by week, and can optionally invite you to take a 30-second
break. It does not record audio, use the network, or require an account. It
does not present estimates as acoustic measurements or medical advice.

> Current version: **0.17.7** (`versionCode 50`), for Android 12 and later.
> The interface is available in English and Simplified Chinese. Source and
> tests are reproducible; signing keys and APK binaries are not committed.

## English interface

| Today · light | Calendar · Material You dark |
|:---:|:---:|
| [![HEARt Today screen in light theme](docs/images/en/today-light.png)](docs/images/en/today-light.png) | [![HEARt Calendar screen in Material You dark theme](docs/images/en/calendar-dark-material-you.png)](docs/images/en/calendar-dark-material-you.png) |
| **Today · Material You dark** | **Appearance & display · Material You dark** |
| [![HEARt Today screen in Material You dark theme](docs/images/en/today-dark-material-you.png)](docs/images/en/today-dark-material-you.png) | [![HEARt appearance settings in Material You dark theme](docs/images/en/appearance-dark-material-you.png)](docs/images/en/appearance-dark-material-you.png) |

These are real English-interface screenshots from the **v0.17.5** device build.
The normal-state screens shown here are unchanged in v0.17.7. They were captured
on a Xiaomi MIX 2 running Android 15. Today in light mode uses the fixed teal
theme; the other three use Material You + Dark. Device system bars are retained.
Values are the test device's estimates at that moment, not a typical usage
target. The screenshots show UI and visible copy; they do not prove that every
notification, audio route, or OEM behavior passed on that device.

## What it does

- **Today** — one primary number, “Estimated headphone playback time”; optional
  experimental data can be expanded underneath it.
- **Calendar** — month view of software-estimated listening, with daily details
  for sessions, coverage windows, and self-reported breaks.
- **Weekly letter** — a recent-7-days summary, an optional weekly time budget, a
  local reminder, and plain-text sharing.
- **Listening reminders** — off by default. Optional pause invitations,
  continuous-listening thresholds, and a flow that arms a break first and starts
  the 30 seconds only after media actually pauses.
- **Volume calibration (experimental)** — save a per-headphone subjective anchor
  using conversation-reference speech or a 1 kHz tone. Profiles are grouped by
  device and do not contain Bluetooth addresses.
- **Data control** — local JSON export/import, clear, and per-session corrections;
  Android cloud backup is disabled.
- **Recovery and retry** — recover a valid local snapshot from backup or an
  interrupted rollback, keep a corrupt primary for diagnosis, and show an
  in-app retry banner when a save fails.
- **Accessibility and appearance** — 48 dp primary touch targets, TalkBack
  semantics, light/dark themes, and fixed, Monet, or custom accent colors.

## Scope and safety

> HEARt only makes estimates. It is not wearing detection, a sound level meter,
> a sound-dose meter, a hearing test, or a medical device. System media volume
> steps are not ear-level sound pressure. “Conversation equivalent,” check-in
> ranges, and estimated dB are experimental engineering indicators, not safety
> thresholds, diagnoses, or medical advice.

This snapshot has passed the JVM tests, debug/release builds, and lint. The
repository does not contain the signing key. If you experience ear discomfort,
stop listening and consult an appropriate professional.

See [project scope](THE_FIRST_DAY.md),
[estimation methods and limits](docs/estimation-boundaries.md), and
[volume calibration](docs/calibration.md) for details.

## Permissions and privacy

The core design is **offline by default, with data kept on the device**.
The manifest does not request `INTERNET`, `RECORD_AUDIO`, location, or usage
access. The app declares seven permissions:

| Permission | Purpose |
|---|---|
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE` | Visible ongoing timing notification and foreground service |
| `POST_NOTIFICATIONS` | Ongoing status, reminders, and break notifications |
| `RECEIVE_BOOT_COMPLETED` | Optional auto-resume after restart and local reminder rescheduling |
| `BLUETOOTH_CONNECT` | Read the connected audio product name only when “record headphone name” is enabled; no pairing or scanning and no stored address |
| `POST_PROMOTED_NOTIFICATIONS` | Request Android 16+ Live Updates; the system decides whether to show them |
| `WAKE_LOCK` | Keep the timing math alive while actively counting with the screen off |

See [permissions and privacy](docs/privacy-and-permissions.md). Export your data
before uninstalling if you want to keep it. Exported files may include a
headphone name and check-ins you chose to record; store them carefully.

## Build

Requirements: **JDK 17**, **Android SDK Platform 36** (with suitable Android SDK
Build-Tools), and `ANDROID_HOME` or `ANDROID_SDK_ROOT` pointing to the SDK.

```bash
# macOS / Linux
./gradlew testDebugUnitTest
./gradlew assembleDebug
./gradlew lintDebug
```

```powershell
# Windows PowerShell
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleDebug
.\gradlew.bat lintDebug
```

The debug APK is written to `app/build/outputs/apk/debug/`. A release build is
made with `./gradlew assembleRelease`, which outputs an **unsigned** release
APK. Sign it with Android SDK `zipalign` and `apksigner` using your own release
key; never commit a debug or signing key. The first build downloads Gradle and
Maven dependencies; the running app does not need the network. The Gradle
wrapper points to a Tencent Cloud mirror, and `settings.gradle.kts` lists
Aliyun mirrors before the official repositories. No `local.properties`, signing
key, or CI secret is included.

Signed release builds are distributed through
[GitHub Releases](https://github.com/Billwu18/HEARt/releases).

## Tests

This snapshot contains **34 pure-JVM test classes and 216 test methods**,
covering the estimation state machine, reminder/break/pause policies,
duration and volume math, calibration validation, JSON import/export,
statistics, retention, copy and localization, and theme constraints. Tests do
not require an emulator. Live-notification promotion, real audio routes, OEM
behavior, and full user flows still need device verification; unit tests are
not a substitute.

```bash
./gradlew testDebugUnitTest
```

## Project layout

```text
app/src/main/java/com/tingke/listening/
├── audio/     Calibration reference playback, 1 kHz tone, and anti-counting gate
├── data/      Models, state machine, estimates, storage, export, reminders, i18n
├── service/   Foreground timing service, notifications, headset and weekly reminders
├── ui/        Compose screens, components, theme, and accessibility
├── MainActivity.kt
└── TingkeApplication.kt
```

```mermaid
flowchart LR
    Sys["Android audio / notification / alarm APIs"] --> Svc["TrackingService\nTiming and state machine"]
    Svc --> Store["TingkeStore\nSingle state store"]
    Store --> Data["Private JSON\nAtomic replace + backup"]
    Store --> UI["Compose UI\nToday / Calendar / Settings"]
    UI --> Codec["ExportCodec\nLocal JSON export/import"]
    Alarm["AlarmManager / broadcasts"] --> Svc
    UI --> Voice["Calibration audio and tone\nAnti-counting gate"]
```

For module boundaries, see the [architecture notes](docs/architecture.md). Code
identifiers such as `TingkeStore`, the `com.tingke.listening` application ID,
and the `tingke-export` format key remain stable for upgrade and data
compatibility; the public product name is **HEARt**.

## Documentation

The README is available in English and Chinese. The linked technical documents
are currently written in Chinese.

- [Project scope and known limits](THE_FIRST_DAY.md)
- [Architecture](docs/architecture.md)
- [Tracking service lifecycle](docs/service-lifecycle.md)
- [Permissions and privacy](docs/privacy-and-permissions.md)
- [Estimation methods and limits](docs/estimation-boundaries.md)
- [Volume calibration](docs/calibration.md)
- [Data format and migration](docs/data-format.md)
- [Timekeeping and session accounting](docs/timekeeping.md)
- [Local diagnostic log and export](docs/diagnostics.md)
- [v0.17.7 build verification](docs/verification-v0.17.7.md)
- [v0.17.7 release notes](docs/releases/v0.17.7.md)
- [Third-party components and asset licenses](THIRD_PARTY_NOTICES.md)
- [Contributing](CONTRIBUTING.md) · [Security](SECURITY.md)
- [Changelog](CHANGELOG.md)

## License and credits

Original code and project documentation are licensed under the
[Apache License 2.0](LICENSE). Copyright and attribution are in
[NOTICE](NOTICE): `Copyright 2026 @Billwu18`. Redistributed binaries must retain
`LICENSE`, `NOTICE`, and the applicable notices under Apache-2.0 section 4 and
the third-party licenses.

AndroidX, Compose, Material Components, Material Icons, test libraries, and the
bundled reference speech have their own sources and licenses. See
[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md). Apache-2.0 does not grant
trademark rights in “听刻 / HEARt”.
