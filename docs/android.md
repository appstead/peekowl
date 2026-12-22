# Android notes and device checks

Test device: Galaxy S25+ (SM-S936B), Android 17. No emulator system image is installed.

## Platform facts

- No API tells which finger unlocked the phone or passed `BiometricPrompt` (checked 2026-12-07).
- Background audio is silently muted unless the foreground service was started while the app was
  visible: https://developer.android.com/about/versions/17/changes/bg-audio
- The camera must be used from a visible activity.
- A call ringing silently or on vibrate usually leaves `AudioManager.mode` at normal (AOSP Telecom,
  checked 2026-12-07). `PhotoGuard` also asks `TelecomManager.isInCall`, which needs the optional
  `READ_PHONE_STATE`.
- The front camera offers no 1280×960 JPEG, so CameraX fell back to 960×720 (seen 2026-12-09); 1920×1440 is
  offered (`dumpsys media.camera`).
- With "display over other apps", the service can open `LockActivity` on unlock (seen in logcat,
  2026-12-07).

- A killed process does not bring the service back: after `kill -9` of the app process (as the system
  does under memory pressure) `START_STICKY` scheduled no restart within 5 minutes (2026-12-07). Protection
  stays off until the app is opened, and the sticky-restart path in `MonitorService` does not run here.
- Starting a foreground service from the background is allowed only in the cases listed at
  https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start. For
  targetSdk 35+ `SYSTEM_ALERT_WINDOW` counts only with a visible overlay window, which the app never has;
  turning battery optimisation off for the app counts, and an inexact alarm does not (read 2026-12-09).
- `Watchdog` (an inexact alarm every 15 min) restarts a dead service when battery optimisation is off,
  and otherwise shows the "Android closed PeekOwl" alert. Unlocks before it fires are lost.

- Recording the screen by itself after an unlock is not possible for an ordinary app: `MediaProjection` needs
  the user's consent before every session and stops when the phone locks (read 2026-12-22):
  https://developer.android.com/media/grow/media-projection
- `UsageStatsManager` keeps the history of opened apps for a few days, so `AppLog` copies it when the screen
  goes off and when the app opens, without polling. It needs usage access, granted in system settings.

## Verified on the device

Home screen, photo rehearsal, PIN screen after a real unlock, deleting a photo with the PIN.

0.2.0 (2026-12-07): unlock → PIN screen in 70–90 ms → photo of 86 KB about 1.4 s after the unlock;
install over 0.1.0 migrated the database 1 → 3 on the first write.

Reported by the owner as working (2026-12-07): unlocking during a call with a sounding, vibrating and
silent ringer shows the PIN screen and takes the photo only after the call ends.

## Not verified yet

- Silent photo mode: a photo after a real unlock and after Home in the first second; how long touches are
  blocked; no visible flash; nothing taken during a call; the first unlock after a reboot.
- Log of opened apps: usage access, right apps under the right unlock on One UI (`KEYGUARD_SHOWN` events),
  apps opened while the service was dead, migration of an installed log to schema 4.
- `Watchdog`: `kill -9` of the app process, then within ~15 min a restart (battery optimisation off) or
  the alert (on); the alarm after a reboot and after the owner switches protection off; a real
  low-memory kill, not only `kill -9`.
- Delayed alarm (countdown screen, cancel, screen switched off), chosen sound, schedule, quick settings tile,
  fingerprint (also after enrolling a new finger), "since your last visit".
- Language switch in settings, including the notification text after changing it.
- App entry PIN (also after settings, share and rehearsal trips), changing the PIN, owner pause, health card.
- PIN screen coming back after Home: the user reported the test passed, but logcat showed no relaunch.
- Alarm sound, and sound after reboot and reopening the app.
- Emergency call from the PIN screen (15 s once); the growing pause after wrong PINs, also across a reboot.
- The first unlock after a reboot: logged, photographed and locked.
- The PIN screen after the system restarts the service (for example after revoking the camera), and the
  "photo mode is not fully working" and "alarm is silent" alerts.
- The PIN screen as a pop-up window or split screen: refused, or reopened full screen.
- A photo still taken after Home or a rotation in the first second; time from unlock to the photo file.
- The app asking for its PIN after the screen goes off, with protection off.
- Photo cap: with more than 500 MB of photos the oldest ones from before the last visit go, unseen ones stay
  (`PhotoQuota`); a photo's size at JPEG quality 80 (510 KB at 90).
- Photos at 1920×1440 (three shots, the biggest file kept): sharpness against the 0.2.0 sample (960×720,
  69 KB, blurred by motion), time from unlock to the first file, and migration of an installed log to schema 3.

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

A forgotten PIN has no way back by design: any recovery on the phone would also serve whoever holds it.
Force stop over adb removes the PIN screen and stops protection until the app is opened; removing the app
deletes the photos.
