# audit-fixes: виправлення за аудитом 2026-12-07

Джерело: `docs/audits/app-audit-2026-12-07.md`. Тут для кожної знахідки є суть простими словами, що
змінити в коді, як перевірити, і порядок робіт. Фрагменти коду — це ескізи, а не готові патчі: перед
змінами їх треба звірити з поточним кодом.

## Goal

Захист не можна вимкнути чи обійти з розблокованого телефона за хвилину, і він не зупиняється мовчки.
Фото знімається навіть тоді, коли людина одразу тисне Home. Решта — продуктивність, сховище й
підготовка до релізу.

Критерії готовності:

- [ ] Пункти 1–9 чеклиста з аудиту на телефоні дають очікувану поведінку, а не ваду
- [ ] `./gradlew assembleDebug lintDebug` зелені після кожного кроку
- [ ] Змінені інваріанти оновлено в `CLAUDE.md` (кроки 7 і 12)

## Current state

Коротко, чому зараз погано (деталі й рядки є в аудиті):

| Id | Суть простими словами |
|----|-----------------------|
| C1 | «Екстрений виклик» дає 60 с повного телефона, і так без кінця. Цього досить, щоб зупинити PeekOwl у Налаштуваннях |
| C2 | Блокування живе лише в пам'яті й потребує камери. Убитий процес або відкликана камера — і екрана PIN більше немає, а власник про це не знає |
| H1 | Перше розблокування після перезавантаження ніде не фіксується: сервіс стартує вже після нього |
| H2 | Якщо вимкнути екран і дочекатися кінця розкладу, блокування не повертається |
| H3 | Знімок прив'язаний до одного екземпляра екрана. Home або поворот у першу секунду — і фото немає |
| H4 | У спливному вікні чи розділеному екрані екран PIN лишається маленьким, а решта телефона відкрита (підозра) |
| H5 | Коли захист вимкнено, застосунок не закривається після розблокування телефона під час «поїздки» до Поділитися чи Налаштувань |
| M1 | 4-значний PIN перебирається за ніч; переведений годинник знімає паузу |
| M2 | Після перезавантаження сигнал беззвучний, а сповіщає про це лише тихий текст |
| M3 | Фото й мініатюри декодуються з повного JPEG, без кешу |
| M4 | Схема Room не експортується, тож міграції пишуться наосліп |
| M5 | Правила PIN, видалення й реакції на розблокування сидять в UI чи сервісі й не мають тестів |
| M6 | Для Play бракує розкриття, політики конфіденційності й підпису |
| L1 | Фото й журнал ростуть без меж, індексу немає |
| L2 | «Без фото» означає три різні причини; репетиція може залишити фото без рядка |
| L3 | Wake lock не звільняється після скасування відліку |
| L4 | На Android 10–12 мініатюра в «Останніх» показує фото |

## Open questions

Рішення власника. Під кожним питанням — рекомендація, з якою план і написано.

1. **Вікно «Екстреного виклику» (C1).** Скільки триває і скільки разів дається?
   *Рекомендація:* 15 с, один раз на сесію блокування. Сесія закінчується правильним PIN; справжній дзвінок
   дає ще одне вікно. Наслідок: власник, який забув PIN, не має виходу без `adb` чи безпечного режиму.
2. **Забутий PIN.** Чи потрібен шлях відновлення?
   *Рекомендація:* поки ні. Записати в `docs/android.md`, що вихід — `adb shell am force-stop app.peekowl`
   або видалення в безпечному режимі (фото втрачаються). Будь-який «ключ відновлення» на телефоні — ще
   одна двері для того, хто тримає телефон.
3. **Пауза PIN (M1).** Чи дозволити паузі зростати? Це змінює інваріант «п'ять хибних PIN → 30 с».
   *Рекомендація:* так: 30 с → 1 хв → 5 хв → 15 хв → 1 год (стеля), а скидає її лише правильний PIN.
4. **Видалене фото в журналі (L2).** Позначати рядок «фото видалено власником» чи видаляти рядок разом із фото?
   *Рекомендація:* позначати. Розблокування відбулося, і журнал не повинен його губити.
5. **Роздільність фото (L1).** Чи вистачає ~1280 px по довшій стороні?
   *Рекомендація:* так, для впізнавання обличчя досить, і кожне фото займе ≈150–300 КБ замість кількох МБ.

## Steps

Одна гілка — одна тема, один коміт — одна логічна зміна. Рефакторинг іде окремим комітом перед
виправленням (`refactoring.md`). Після кожного кроку запускати `./gradlew assembleDebug lintDebug`.

### Гілка `fix/lock-bypass` — C2, H2, H1, C1

**Крок 1 — `refactor: extract the reaction to an unlock`**
Підготовка до H1 і H2, поведінка не змінюється.

- Новий `monitor/Unlocks.kt` з `object Unlocks { fun react(context: Context, now: Long) }`. У нього
  переходить тіло `MonitorService.onUnlock` і `soundAlarm` (`MonitorService.kt:80-98`), з тими самими
  викликами `AppLock.close()`, `Alarm`, `PhotoGuard` і записом у Room.
- Запис у Room іде через область, що живе довше за виклик. Сервіс передає свою `scope`; для
  `BroadcastReceiver` див. крок 4.
- `MonitorService.onUnlock()` викликає `Unlocks.react(this, System.currentTimeMillis())`.
- Перевірка: розблокування в кожному режимі поводиться як раніше (журнал, сигнал, екран PIN).

**Крок 2 — `fix: ask for the PIN even without the camera` (C2, частина 1)**
Блокування має залежати від того, чи можна показати PIN, а не від камери.

- У `Unlocks.react` і `BootReceiver.kt:18` замінити `PhotoGuard.isReady(...)` на
  `PhotoGuard.canAskForPin(...)`.
- `LockActivity.handle` уже знімає фото лише з `hasCamera` (`LockActivity.kt:77`), тож без камери
  буде екран PIN без фото.
- `isReady` лишається для вибору режиму на головному екрані й тексту сповіщення.
- Перевірка: відкликати камеру → розблокувати → екран PIN є, фото немає.

**Крок 3 — `fix: keep an existing lock outside the schedule` (H2)**

```kotlin
val stillLocked = settings.mode == Mode.PHOTO && settings.locked
val quiet = !stillLocked && (!settings.isScheduledNow() || PhotoGuard.ownerPauseLeft() > 0)
```

- Розклад і пауза власника вирішують лише, чи *починати* нове блокування, а не чи тримати наявне.
- Оновити документ `Settings.locked` (`Settings.kt:27`) лише якщо він стане неточним. Зараз він
  описує саме цю поведінку.
- Перевірка: пункт 6 чеклиста.

**Крок 4 — `fix: record the first unlock after a reboot` (H1)**
`BOOT_COMPLETED` приходить після першого розблокування, тож саме завантаження вважаємо розблокуванням.

```kotlin
override fun onReceive(context: Context, intent: Intent) {
    ...
    MonitorService.start(context, restricted = true)
    when (intent.action) {
        // Delivered after the first unlock, which the service was not running to hear.
        Intent.ACTION_BOOT_COMPLETED -> Unlocks.react(context, System.currentTimeMillis())
        else -> if (stillLocked && PhotoGuard.canAskForPin(context)) PhotoGuard.lock(context, at = 0)
    }
}
```

- Запис у Room із приймача — через `goAsync()` і `pendingResult.finish()` після вставки, бо процес
  може завершитися після `onReceive`.
- `MY_PACKAGE_REPLACED` — не розблокування, тож для нього лишається стара гілка.
- Перевірка: пункт 5 чеклиста. У журналі є рядок, у фото-режимі є екран PIN і фото.

**Крок 5 — `fix: restore the PIN screen after the process restarts` (C2, частина 2)**

- У `MonitorService.onCreate`, після реєстрації приймача:
  `if (settings.mode == Mode.PHOTO && settings.locked && PhotoGuard.canAskForPin(this)) PhotoGuard.lock(this, at = 0)`.
- Саме `onCreate`, а не `onStartCommand`: інакше кожен `MainActivity.onResume` перезапускав би блокування.
- Відома особливість. Після force stop власник відкриває застосунок, і `onResume` запускає сервіс,
  тож спершу з'явиться екран PIN блокування, а вже потім PIN застосунку. Це правильно: блокування ж
  не знято.
- Перевірка: `adb shell am kill app.peekowl`, поки застосунок у фоні й `locked == true` → після
  перезапуску сервісу екран PIN повертається. Пункт 2 чеклиста.

**Крок 6 — `feat: warn when photo mode cannot work` (C2, частина 3)**

- Новий канал `alerts` з `IMPORTANCE_DEFAULT`. Рядок `channel_alerts` в `values/` і `values-uk/`.
- У `Unlocks.react`: якщо `mode == PHOTO && !PhotoGuard.isReady(context)`, показати сповіщення
  «Фото-режим не працює повністю — відкрийте PeekOwl». Натискання відкриває `MainActivity`, де `Health`
  уже показує причину. Сповіщення знімається, коли `isReady` знову `true` (у `onStartCommand`).
- Дозволу `POST_NOTIFICATIONS` може не бути, тож перевіряти `areNotificationsEnabled()` і не падати.
- Перевірка: відкликати накладання → розблокувати → є сповіщення.

**Крок 7 — `fix: limit the emergency call window` (C1)**
Залежить від питання 1.

```kotlin
private const val EMERGENCY_GRACE_MS = 15_000L
private var graceUsed = false

fun allowEmergencyCall() {
    if (graceUsed) return // the dialer still opens; the PIN screen comes back on top
    graceUsed = true
    quietUntil = SystemClock.elapsedRealtime() + EMERGENCY_GRACE_MS
}
```

- `graceUsed = false` після правильного PIN (`LockActivity` → `onCorrect`) і тоді, коли `showWhenFree`
  бачить справжній дзвінок (`inCall == true`). Тоді обірваний екстрений дзвінок можна набрати знову.
- **Не** скидати його в `lock()`. Інакше вимкнути й увімкнути екран дасть нове вікно.
- Оновити `CLAUDE.md` → інваріант про дзвінки («вікно 15 с, один раз до PIN або дзвінка») і
  `docs/android.md` → вихід для власника, який забув PIN (питання 2).
- Перевірка: пункт 1 чеклиста. Друге натискання без дзвінка не прибирає екран. Справжній дзвінок на 112
  з екрана PIN не перекривається, поки триває.

### Гілка `fix/lock-photo` — H3

**Крок 8 — `fix: take the photo even if the PIN screen was left early`**

- `Settings`: `var pendingPhotoAt: Long` (0, якщо фото не чекає).
- `PhotoGuard.lock(context, at)`: якщо `at != 0L`, записати `pendingPhotoAt = at`.
- `LockActivity.handle`: `val at = intent.getLongExtra(EXTRA_AT, 0).takeIf { it != 0L } ?: settings.pendingPhotoAt`.
  Знімати, якщо `at != 0L`, є камера і `!Photos.file(this, at).exists()`, без умови
  `savedInstanceState == null`, тож поворот і повернення після Home теж знімають.
- `onImageSaved` для справжнього блокування: `pendingPhotoAt = 0`. Правильний PIN теж очищає
  `pendingPhotoAt`, бо фото власника не потрібне.
- Ще одне вимірювання. За п. 7 чеклиста виміряти час від `at` до появи файлу й записати його в
  `docs/android.md`. `WARM_UP_FRAMES` міняти лише тоді, коли вимірювання покаже, що темних кадрів при
  меншому числі немає.
- Перевірка: Home протягом секунди → після повернення екрана фото є. Поворот під час знімка → фото є.

### Гілка `fix/lock-window` — H4

**Крок 9 — `fix: keep the PIN screen full screen`**
Висока невизначеність: спершу пункт 4 чеклиста на поточній збірці. Якщо вада не відтворюється, крок
пропустити.

- `AndroidManifest.xml` → `LockActivity`: `android:resizeableActivity="false"`.
- Якщо One UI все одно пускає спливне вікно, у `LockActivity`:

  ```kotlin
  override fun onMultiWindowModeChanged(isInMultiWindowMode: Boolean, newConfig: Configuration) {
      super.onMultiWindowModeChanged(isInMultiWindowMode, newConfig)
      if (isInMultiWindowMode && !rehearsal && !countdown) {
          PhotoGuard.onLeft(this) // a new task opens full screen
          finishAndRemoveTask()
      }
  }
  ```

- Перевірка: пункт 4 чеклиста.

### Гілка `fix/app-lock-screen-off` — H5

**Крок 10 — `fix: close the app when the screen goes off`**

- `MainActivity`: приймач `ACTION_SCREEN_OFF` → `AppLock.close()`. Реєструвати в `onCreate` через
  `ContextCompat.registerReceiver(..., RECEIVER_NOT_EXPORTED)`, знімати в `onDestroy`. `SCREEN_OFF`
  надсилає `system_server`, тож експорт не потрібен. Але це перевірити в logcat, бо `USER_PRESENT`
  від SystemUI вимагав `RECEIVER_EXPORTED` (`MonitorService.kt:51`).
- Виклик `AppLock.close()` у сервісі лишити.
- Перевірка: пункт 8 чеклиста, і з увімкненим, і з вимкненим захистом. Повернення з «Поділитися» без
  вимкнення екрана, як і раніше, PIN не просить.

### Гілка `fix/testable-rules` — M5, потім `fix/pin-pause` — M1

**Крок 11 — `refactor: move the PIN attempt rule and deletion rule out of UI`**

- `data/PinAttempts.kt`: чиста функція
  `fun next(state: AttemptState, correct: Boolean, now: Long): AttemptState` і
  `fun pauseLeft(state, now): Long`. `Settings.checkPin` лише читає й записує стан і передає годинник.
- `data/` або `ui/`-незалежне правило `fun clearNeedsPin(photoCount: Int) = photoCount > 0`, яким
  користується `MainActivity.kt:170-174`. Оголошення має жити поза composable.
- `Unlocks` з кроку 1 розділити на чисте рішення `decide(...)` і виконання ефектів, якщо цього ще
  не зроблено.
- Тести за командою `wt`, бо політика тестування — `on-request`: правило спроб, `decide`, `inWindow`.

**Крок 12 — `fix: grow the PIN pause and ignore clock changes` (M1)**
Залежить від питання 3 і кроку 11.

- Стан: `failures`, `series`, `pausedUntilElapsed`, `pauseBoot`. Пауза = `30 s × 2^series`,
  стеля 1 год. `series` скидає лише правильний PIN.
- Час: `SystemClock.elapsedRealtime()`. Після перезавантаження (`Settings.Global.BOOT_COUNT`
  змінився) пауза починається заново на повну довжину поточної серії.
- Міграція налаштувань: старі ключі `pin_failures` / `pin_paused_until` прочитати один раз і видалити
  (`versioning.md`).
- Оновити інваріант у `CLAUDE.md`.
- Перевірка: тести з кроку 11. Переведений уперед годинник не знімає паузу.

### Гілка `fix/muted-alarm-notice` — M2

**Крок 13 — `fix: warn when the alarm is muted after a background start`**

- У `onStartCommand`: якщо `restricted && settings.mode == Mode.SIGNAL`, показати сповіщення в каналі
  `alerts` (з кроку 6) «Відкрийте PeekOwl, щоб увімкнути звук сигналу». Інакше прибрати його.
- `Health` не чіпати: застосунок, відкритий з видимої активності, сам знімає обмеження, тож у застосунку
  цієї проблеми ніколи не видно.
- Перевірка: пункт 9 чеклиста.

### Гілка `fix/room-schema` — M4

**Крок 14 — `build: export the Room schema`**

- `@Database(..., exportSchema = true)` і шлях схеми. **Перевірити**, що підтримує Room 3.0.3: Gradle
  plugin Room з `room { schemaDirectory("$projectDir/schemas") }` чи аргумент KSP `room.schemaLocation`.
  Не вгадувати, а дивитися документацію саме цієї версії.
- Закомітити `app/schemas/.../1.json`.

### Гілка `fix/photo-decoding` — M3, L1

**Крок 15 — виміряти.** Android Studio Profiler: пам'ять екрана фото й прокручування журналу зі
≥100 фото. Записати цифри.

**Крок 16 — `perf: decode photos at display size`**

- `PhotoScreen`: замість `sampleSize = 1` — `setTargetSize` за шириною вікна (`LocalWindowInfo`) зі
  збереженням пропорцій.
- `PhotoImage`: невеликий `LruCache` для мініатюр за ключем `(file, size)`. Його обсяг рахувати в
  байтах бітмап.

**Крок 17 — `perf: capture photos at a smaller resolution`** (L1, питання 5)

- `ImageCapture.Builder().setResolutionSelector(...)` з `ResolutionStrategy` близько 1280×960 і
  fallback до найближчого меншого, плюс `setJpegQuality(85)`. Звірити API з CameraX 1.7.0.
- Наявні фото не перестискати.

**Крок 18 — `fix: index the log by time`** (L1, після кроку 14)
`@Entity(indices = [Index("at")])`, версія 2, міграція `CREATE INDEX`, `2.json`.

### Гілка `fix/journal-consistency` — L2

**Крок 19 — `fix: never leave a rehearsal photo without its log row`**
Записувати подію репетиції до знімка або в області застосунку, а не в `lifecycleScope` активності
(`LockActivity.kt:115-118`).

**Крок 20 — `feat: mark photos deleted by the owner`** (питання 4, разом із кроком 18 або як версія 3)
Колонка `photoDeleted` (default `false`), міграція. `MainActivity` після `Photos.delete` позначає рядок.
`JournalScreen` показує «фото видалено» окремо від «без фото». Рядки в обох мовах.

### Дрібні виправлення

**Крок 21 — `fix: release the alarm wake lock on cancel`** (L3)
Поле `wakeLock` в `Alarm`; `release()` у `cancel()` і в `ring` перед `siren.play`, з перевіркою
`isHeld`.

**Крок 22 — `fix: hide the app from screenshots before Android 13`** (L4)
`if (SDK_INT < TIRAMISU) window.addFlags(FLAG_SECURE)` у `MainActivity.onCreate`.

### Реліз — M6 (окремо, коли буде рішення про Play)

**Крок 23 — документи й підпис**

- `docs/privacy.md`: що зберігається, що ніколи не залишає пристрій, як видалити дані.
- Відповіді для Data safety.
- Екран явного розкриття перед першим увімкненням фото-режиму: «застосунок фотографує того, хто
  розблоковує телефон».
- Тексти обґрунтування для `specialUse` FGS і `SYSTEM_ALERT_WINDOW`.
- `signingConfig` з `keystore.properties` поза репозиторієм.
- Перевірка: підписана release-збірка проходить пункти 1–5 чеклиста. Так заразом перевіряється R8.

## Contracts and data

| Що | Зміна | Крок |
|----|-------|------|
| `SharedPreferences` | новий `pending_photo_at` | 8 |
| `SharedPreferences` | нові ключі паузи PIN; `pin_failures` і `pin_paused_until` мігруються й видаляються | 12 |
| Room | версія 2 (індекс `at`), версія 3 або разом (`photoDeleted`) з міграціями | 18, 20 |
| Сповіщення | новий канал `alerts` | 6, 13 |
| Маніфест | `resizeableActivity="false"` для `LockActivity` | 9 |
| `CLAUDE.md` | інваріанти про дзвінки, «Екстрений виклик» і паузу PIN | 7, 12 |
| `docs/android.md` | вихід для власника, який забув PIN; виміряний час до знімка | 7, 8 |

Нові рядки в `res/values/strings.xml` і `res/values-uk/strings.xml`: кроки 6, 13, 20, 23.

## Tests

Політика `on-request`, тож тести пишуться за `wt` після кроку 11:

- `PinAttempts`: 5 хибних → пауза; серія росте; правильний PIN скидає; годинник не впливає; нове
  завантаження перезапускає паузу.
- `decide`: розклад × пауза власника × `locked` × режим (зокрема H2).
- `inWindow`: межі й перехід через північ.

Решту перевіряють на телефоні (чеклист аудиту). Автоматизувати це без інструментальних тестів не вийде.

## Risks and rollback

- **Власника замкне** (C1, C2, крок 5). Перед встановленням на телефон перевірити, що
  `adb shell am force-stop app.peekowl` знімає екран. Тримати під рукою безпечний режим.
- **Крок 5** показує екран PIN, щойно власник відкриває застосунок після force stop. Це очікувано, але
  може здивувати; варто сказати власнику заздалегідь.
- **Крок 9** на деяких оболонках може спричинити цикл «закрив → відкрив», якщо система одразу
  повертає нове завдання в спливне вікно. Відкат — прибрати `onMultiWindowModeChanged` і лишити атрибут.
- **Міграції Room і налаштувань** (кроки 12, 18, 20) перевіряти встановленням поверх наявної збірки
  з даними, без `pm clear`.
- Кожен крок — окремий коміт, тож відкат — `git revert` одного коміту.

## Estimate

| Гілка | Кроки | Оцінка |
|-------|-------|--------|
| `fix/lock-bypass` | 1–7 | M |
| `fix/lock-photo` | 8 | M |
| `fix/lock-window` | 9 | S |
| `fix/app-lock-screen-off` | 10 | S |
| `fix/testable-rules`, `fix/pin-pause` | 11–12 + тести | M |
| `fix/muted-alarm-notice` | 13 | S |
| `fix/room-schema` | 14 | S |
| `fix/photo-decoding` | 15–18 | M |
| `fix/journal-consistency` | 19–20 | S |
| дрібні | 21–22 | S |
| реліз | 23 | M |

Порядок за важливістю: `fix/lock-bypass` → `fix/lock-photo` → `fix/lock-window` →
`fix/app-lock-screen-off` → решта.
