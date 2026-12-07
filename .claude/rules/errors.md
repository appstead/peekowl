---
paths:
  - "**/*.{kt,kts}"
  - "**/src/**/*.xml"
---

# Error handling

## Never lose an error

- No empty `catch`. Catch the specific exception where something useful can be done; otherwise let it
  propagate with context (`IllegalStateException("saving photo $at", cause)`).
- Log each error once, where it is handled: `Log.w("PeekOwl", "Photo not taken", error)`.
- `catch (e: Exception)` in a coroutine must rethrow `CancellationException`; the same goes for
  `runCatching`.
- No `!!` or unchecked casts on values that come from the system, intents or storage.

## Expected vs unexpected

- Expected: permission refused or revoked, no front camera, camera busy, no dialer, photo not yet
  written. Handle them, keep the app usable and tell the user what they can do.
- Unexpected: bugs. Let them crash in debug rather than hide them behind a default value.

## Android specifics

- A permission can disappear at any time: check right before use, not only at setup.
- `startActivity` for external intents can throw `ActivityNotFoundException`.
- Background starts (service, activity) can be refused by the platform without an exception: verify on
  the device and read `adb logcat`.
- A failure in the service or a receiver must not stop unlock monitoring silently.
- Release what you acquire on every path: camera (`unbindAll`), receivers, `Ringtone`, handlers.
