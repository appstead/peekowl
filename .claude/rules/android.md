---
paths:
  - "**/*.{kt,kts}"
  - "**/src/**/*.xml"
---

# Android and Compose

Platform facts and device checks: `docs/android.md`. Screens and colors: `docs/design.md`.

## UI

- Screens match the Penpot design; a new screen or visible change is drawn there too.
- Colors only from `OwlColors`, text styles from the theme. The app is dark only.
- Every string in both `values/` and `values-uk/`.
- Touch targets at least 48 dp; images that carry no information have `contentDescription = null`.
- Screens must scroll when they do not fit (large font, small screen).

## Navigation and state

- `MainActivity` switches screens with the `Screen` enum; no navigation library.
- `LockActivity` is separate: it can be started from the background and must work without `MainActivity`.

## Background behaviour

- `MonitorService` hears `ACTION_USER_PRESENT`; manifest receivers do not get it.
- Anything that depends on background limits (sound, camera, starting activities, boot) is unverified
  until seen on the S25+.

## Storage

- Settings in `SharedPreferences` through `data/Settings.kt` only; no raw keys elsewhere.
- Photo file names are the event time (`Photos.file`); keep that link when changing the log.
