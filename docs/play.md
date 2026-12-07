# Google Play listing notes

What the Play Console asks for and the answers for PeekOwl. Privacy policy: `docs/privacy.md`.

## Data safety

- Data collected: none. Data is not sent off the device, so Play's "collected" does not apply.
- Data shared: none. Sharing a photo is a user-initiated action to an app the user picks.
- Photos and the unlock log are stored only on the device and can be deleted by the owner.
- Encryption in transit: not applicable, no network access.

## Prominent disclosure

Shown on the photo mode setup screen before any permission is asked (`setup_intro`): the app photographs
whoever unlocks the phone, without a preview or sound, and keeps the photos only on the phone.

## Permission declarations

- **Foreground service, special use.** Android delivers the unlock broadcast (`ACTION_USER_PRESENT`) only
  to a running, registered receiver; no other foreground service type covers listening for unlocks.
  The ongoing notification shows that protection is on.
- **Display over other apps.** Used only to open the PIN screen from the background right after an unlock;
  the app draws no overlay windows.
- **Camera.** Photo mode only, from a visible full-screen activity, with the owner's disclosure above.
- **Phone state.** Optional; only `TelecomManager.isInCall`, so the PIN screen never covers a call.

## Policy risks to answer in review

- Anti-theft "intruder photo" apps are allowed when the device owner installs and configures them and the
  behaviour is disclosed; PeekOwl is set up by the owner and shows a persistent notification.
- The app must not be marketed for monitoring another person's phone.

## Store listing

**Name:** PeekOwl

**Short description** (≤ 80 characters)
- en: Know when your phone was unlocked: a log, an alarm, or a photo and a PIN.
- uk: Дізнайтеся, коли розблокували ваш телефон: журнал, сигнал або фото й PIN.

**Full description, en**

PeekOwl watches your own phone for you. Every time it is unlocked, the owl reacts the way you chose:

- Silent: notes the time of each unlock.
- Signal: sounds an alarm, optionally after a few seconds in which you can cancel it with your PIN.
- Photo: takes a picture with the front camera of whoever unlocked the phone and asks for the app's PIN.

Photos and the log stay only on your phone: the app has no internet access, no account and no ads.
Deleting photos takes the app PIN. A schedule, an owner pause after your own PIN and a quick settings
tile let you decide when the owl is awake. The PIN screen never covers a call and keeps "Emergency call".

Install PeekOwl only on a phone you own. It is not meant for watching another person's phone.

**Full description, uk**

PeekOwl пильнує ваш власний телефон. Щоразу, коли його розблоковують, сова реагує так, як ви обрали:

- Тихий: записує час кожного розблокування.
- Сигнал: вмикає звук, за бажанням через кілька секунд, за які його можна скасувати PIN-кодом.
- Фото: знімає фронтальною камерою того, хто розблокував телефон, і просить PIN застосунку.

Знімки й журнал зберігаються лише на телефоні: без інтернету, облікового запису й реклами. Видалення
знімків потребує PIN застосунку. Розклад, пауза після вашого PIN і плитка швидких налаштувань дають
вирішувати, коли сова не спить. PIN-екран ніколи не перекриває дзвінок і має «Екстрений виклик».

Встановлюйте PeekOwl лише на власний телефон. Він не призначений для стеження за чужим телефоном.

**Category:** Tools. **Contact email:** the same address as in the privacy policy.

## Content rating and audience

- Content rating questionnaire: no violence, sexual content, gambling, user-generated content shared
  with others, or location sharing; the app uses the camera only for photos stored on the device.
- Target audience: 18 and over; not designed for children.
- Ads: none. In-app purchases: none.

## Releasing

1. `./gradlew bundleRelease` → `app/build/outputs/bundle/release/app-release.aab`, signed with the upload key.
2. In Play Console enrol in Play App Signing and register the upload key.
3. Upload the bundle to a closed testing track first.

Upload key certificate SHA-256:
`4D:D9:D2:B3:27:9E:A0:34:9C:4A:4A:28:FA:4D:66:DF:C8:FF:BC:CE:85:B6:76:16:9A:C0:9C:F6:72:44:6D:FF`

## Release signing

`app/build.gradle.kts` signs release builds when `keystore.properties` exists at the repository root
(ignored by git):

```properties
storeFile=/absolute/path/to/peekowl.jks
storePassword=…
keyAlias=peekowl
keyPassword=…
```

Without it the release build stays unsigned. Use Play App Signing; keep the upload key out of the
repository. The current key is `~/keys/peekowl/peekowl-upload.jks`; back it up with `keystore.properties`
in a password manager. A lost upload key can be reset through Play support, but only after enrolment.
