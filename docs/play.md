# Google Play Console answers

What the Play Console asks for and the answers for PeekOwl. Store texts: `docs/store/listing-en.md`,
`docs/store/listing-uk.md`. Graphics: `docs/store/assets/`. Privacy policy: `docs/privacy.md`,
`docs/privacy.uk.md`.

## Create app

| Field | Answer |
|-------|--------|
| App name | PeekOwl |
| Package name | `app.peekowl` (the `applicationId`; fixed after the first release) |
| Default language | Ukrainian (uk); add English (en-US) as a translation |
| App or game | App |
| Free or paid | Free (cannot be made paid after publishing) |
| Developer Program Policies | tick |
| Play App Signing terms | tick |
| US export laws | tick |

## App content

| Section | Answer |
|---------|--------|
| Privacy policy | https://appstead.github.io/peekowl-privacy/ (en; Ukrainian at `/uk.html`), built from `docs/privacy*.md` |
| App access | All functionality is available without special access. With a PIN set the app opens only with it; a fresh install has none. State this in the instructions field if a reviewer cannot get in. |
| Ads | No ads |
| Content rating | see below |
| Target audience | 18 and over; not designed for children |
| News app | No |
| COVID-19 contact tracing and status | No |
| Data safety | see below |
| Government app | No |
| Financial features | None |
| Health | None |

## Data safety

Play counts data as "collected" only when it leaves the device. PeekOwl has no internet permission, so:

| Question | Answer |
|----------|--------|
| Does the app collect or share any of the required user data types? | No |
| Is all data encrypted in transit? | not asked when nothing is collected |
| Can users request that data be deleted? | not asked when nothing is collected; the owner deletes photos and the log in the app, or by removing the app |
| Data safety section in the store | "No data collected", "No data shared" |

Photos and the unlock log stay in app-private storage and are excluded from backups. Sharing a photo is
an action by the user to an app the user picks, not collection by the developer.

## Content rating (IARC questionnaire)

- Category: utility, productivity, communication or other (not a game).
- Violence, sexual content, profanity, controlled substances, gambling: none.
- User-generated content shared with other users: none.
- Shares the user's location with others: no. Digital purchases: no. Unrestricted internet access: no.
- Expected result: rated for everyone; the audience stays 18+.

## Prominent disclosure

Shown on the setup screen of each photo mode before any permission is asked (`setup_intro`,
`setup_intro_silent`): the app photographs
whoever unlocks the phone, without a preview or sound, and keeps the photos only on the phone.

## Permission declarations

- **Foreground service, special use.** Android delivers the unlock broadcast (`ACTION_USER_PRESENT`) only
  to a running, registered receiver; no other foreground service type covers listening for unlocks.
  The ongoing notification shows that protection is on. Play may ask for a short video: enable photo mode,
  lock and unlock the phone, show the notification and the PIN screen.
- **Display over other apps.** Used only to open the PIN screen, or the invisible camera screen of silent
  photo mode, from the background right after an unlock;
  the app draws no overlay windows.
- **Camera.** Photo modes only, with the owner's disclosure above. Photo mode uses a visible full-screen
  activity; silent photo mode a transparent one that closes after the photo.
- **Usage access** (`PACKAGE_USAGE_STATS`). Optional, for the log of opened apps; off until the owner turns it
  on. Names and times only, kept on the phone. Check the current Play declaration for it before release.
- **Phone state.** Optional; only `TelecomManager.isInCall`, so the PIN screen never covers a call.

## Policy risks to answer in review

- Anti-theft "intruder photo" apps are allowed when the device owner installs and configures them and the
  behaviour is disclosed; PeekOwl is set up by the owner and shows a persistent notification.
- Silent photo mode and the log of opened apps look more like monitoring than photo mode does, and raise the
  risk of a rejection. The store texts do not mention them yet.
- The app must not be marketed for monitoring another person's phone; the listing says so.
- Play may still reject an app that photographs people without their knowledge, even with the disclosure.
  Keep the listing wording about the owner's own phone and theft protection.

## Releasing

1. `./gradlew bundleRelease` → `app/build/outputs/bundle/release/app-release.aab`, signed with the upload key.
2. In Play Console enrol in Play App Signing and register the upload key.
3. Upload the bundle to a closed testing track first. A personal developer account created after
   2023-11-13 needs a closed test with at least 12 testers for 14 days before production; check the
   current rule in the Console.
4. Raise `versionCode` in `app/build.gradle.kts` for every upload.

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
