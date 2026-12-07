# Android notes and device checks

Test device: Galaxy S25+ (SM-S936B), Android 17. No emulator system image is installed.

## Platform facts

- No API tells which finger unlocked the phone or passed `BiometricPrompt` (checked 2026-12-07).
- Background audio is silently muted unless the foreground service was started while the app was
  visible: https://developer.android.com/about/versions/17/changes/bg-audio
- The camera must be used from a visible activity.
- With "display over other apps", the service can open `LockActivity` on unlock (seen in logcat,
  2026-12-07).

## Verified on the device

Home screen, photo rehearsal, PIN screen after a real unlock, deleting a photo with the PIN.

## Not verified yet

- Delayed alarm (countdown screen, cancel, screen switched off), chosen sound, schedule, quick settings tile,
  fingerprint (also after enrolling a new finger), "since your last visit".
- Language switch in settings, including the notification text after changing it.
- App entry PIN (also after settings, share and rehearsal trips), changing the PIN, owner pause, health card.
- PIN screen coming back after Home: the user reported the test passed, but logcat showed no relaunch.
- Alarm sound, and sound after reboot and reopening the app.
- Emergency call and incoming calls over the PIN screen; the 30 s pause after five wrong PINs.

## Working with the phone

`adb` is `~/Library/Android/sdk/platform-tools/adb`; wireless debugging is paired. The port changes, see
`adb mdns services`.

| Task | Command |
|------|---------|
| install | `adb install -r app/build/outputs/apk/debug/app-debug.apk` |
| start | `adb shell am start -n app.peekowl/.ui.MainActivity` |
| crashes / app log | `adb logcat -d -b crash` · `adb logcat -d -s PeekOwl:V` |
| stuck behind the PIN screen | `adb shell am force-stop app.peekowl` (keeps data) |

Without adb, boot into safe mode to remove the app.
