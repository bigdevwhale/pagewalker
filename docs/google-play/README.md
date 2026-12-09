# Google Play — всё для ручной публикации

Тексты лежат в `listing/<язык>/*.txt` (копируйте как есть), графика — в `graphics/`, пост о выходе — в `post/`.
Ниже — что вписать в каждое поле Play Console и в каком порядке.

## 0. Перед стартом

- **Нужен AAB, не APK.** Релизный workflow уже кладёт в GitHub Release `Pagewalker-v<версия>.aab` рядом с
  `Pagewalker.apk`. Для первой загрузки — **`Pagewalker-v1.5.1.aab`** из v1.5.1 (1.5.0 — медленные герои идут, «сколько осталось», вставка этапов,
  тихая заметка, #6, #13, #14, #15; 1.5.1 — не падает, если часы переведены назад раньше начала маршрута).
- **Языки.** AAB собирается без разбиения по языкам (`bundle.language.enableSplit = false`), иначе Play
  ставит только язык телефона и переключение языка в настройках перестаёт работать. Не удаляйте этот блок.
- **Размер.** APK весит около 46 МБ (картины всех маршрутов в assets) — в пределах лимита Play (200 МБ на
  скачивание), Play Asset Delivery не нужен.
- **Регистрация имени пакета.** Play Console при создании приложения пишет «You can't use this package
  name because it hasn't been registered». Порядок
  ([справка Google](https://support.google.com/googleplay/android-developer/answer/16761053)):
  1. Play Console → **Android developer verification** → **Package names** → **Register package name** → `app.pagewalker`.
  2. **Select key** → ключ с SHA-256 `077a677c53ebc8a4cde3ba6f796d6275075b112a5cba21bb5a529f500b2ee5a8`
     (сертификат CN=Pagewalker, O=StillCraft — им подписаны все релизы, проверено по `Pagewalker.apk` из v1.3.0 и `Pagewalker-v1.5.0.aab` из v1.5.0).
  3. **Upload APK** → скопировать сниппет и запустить workflow **Package registration proof**
     (Actions → Run workflow → вставить сниппет). Он соберёт релизный APK с файлом
     `assets/adi-registration.properties`, подпишет тем же ключом и проверит отпечаток; APK — в артефактах запуска.
  4. Дождаться письма о регистрации, потом создавать приложение.
- **Подпись (Play App Signing).** При первой загрузке выберите **«Использовать свой ключ»** и загрузите ключ
  из того же keystore через PEPK (инструкция в самом диалоге). Тогда APK из GitHub и версия из Play
  обновляют друг друга. Если оставить «Google создаст ключ подписи», они друг на друга не встанут.
- **versionCode** берётся из номера запуска workflow (`github.run_number`), он только растёт — Play это устраивает.
- **Новый личный аккаунт разработчика** (создан после ноября 2023): перед выходом в production нужен
  закрытый тест — минимум 12 тестировщиков, которые не выходят из теста 14 дней подряд. Если аккаунт уже
  прошёл это требование с другими приложениями StillCraft, можно сразу в production.
- **Политика конфиденциальности** — `PRIVACY.md` в корне (на двух языках, с разделом о Health Connect и Limited Use).
  После push ссылка: `https://github.com/bigdevwhale/pagewalker/blob/main/PRIVACY.md` — та же, что открывается из
  приложения и с экрана разрешений Health Connect.
- **Видео для фоновой службы.** Play требует ролик на YouTube (можно «доступ по ссылке») для разрешения
  `FOREGROUND_SERVICE_HEALTH`, см. раздел 4. Он готов: `video/foreground-health.mp4` (74 с, снят на Mi 9 в
  отладочной сборке, по-английски): «Count in the background» включён → приложение свёрнуто, в шторке тихое
  уведомление «Today 0.0 km» → телефон в движении, уведомление растёт до 0.2 km (×6, чужие уведомления размыты) →
  нажатие открывает приложение, служба останавливается, уведомления нет → «331 steps today». Загрузите его на
  YouTube и вставьте ссылку.
- **Автозагрузка из CI** (`.github/workflows/play.yml`) — после каждого успешного Release берёт AAB из
  релиза и отправляет в Play. «What's new»: en-US — из текста релиза (раздел версии в `CHANGELOG.md`),
  ru-RU — из скрытого блока `<!-- tg ... -->` того же раздела, обрезается до 500 символов. Если такой релиз
  на треке уже есть, обновляются только заметки. До первой ручной загрузки workflow не нужен, поэтому:
  1. В репозитории Settings → Environments → создать **`google-play`** с Required reviewer (вы) —
     иначе job запустится без подтверждения сразу после релиза.
  2. Play Console → Users and permissions → пригласить `play-publisher@intense-context-514611-h3.iam.gserviceaccount.com`
     с правом выпускать релизы для Pagewalker.
  3. В Google Cloud у пула `github` (Workload Identity Federation) разрешить репозиторию
     `bigdevwhale/pagewalker` действовать от имени этого сервисного аккаунта — как для остальных приложений.
  Пока это не сделано, отклоняйте запуск «Google Play» после релиза (или он упадёт на авторизации — без вреда).
  По умолчанию workflow выкладывает в **production**; пока идёт закрытый тест, запускайте его вручную
  с треком `alpha` (closed testing). Графику листинга потом можно перезаливать workflow **Google Play listing**
  (`play-listing.yml`).

## 1. Создание приложения

| Поле | Значение |
|---|---|
| App name | `Pagewalker: Walk Through Books` |
| Default language | English (United States) – en-US |
| App or game | **App** |
| Free or paid | Free |
| Declarations | обе галочки (Developer Program Policies, US export laws) |

**App, а не Game.** Книги, картины и серии фонарей — оформление; суть — шагомер. Его найдут по «step counter»,
«pedometer», «walking»; среди игр он бы потерялся.

**Название.** «Walk Through Books» — ровно 30 символов: что делает приложение, и слово «walk», по которому ищут.
«Step counter» есть в коротком и полном описании. В ru-RU — «Книгоходцы: шагомер по книгам» (29):
то же русское имя, что на иконке телефона, на баннере и в посте.

## 2. Store listing → Main store listing

| Поле | en-US | ru-RU (Add translations → Russian) |
|---|---|---|
| App name (≤30) | `listing/en-US/title.txt` | `listing/ru-RU/title.txt` |
| Short description (≤80) | `listing/en-US/short_description.txt` | `listing/ru-RU/short_description.txt` |
| Full description (≤4000) | `listing/en-US/full_description.txt` | `listing/ru-RU/full_description.txt` |
| App icon 512×512 | `graphics/icon-512.png` | та же |
| Feature graphic 1024×500 | `graphics/feature-graphic-en.png` | `graphics/feature-graphic-ru.png` |
| Phone screenshots (2–8) | `graphics/screenshots-en/1…6.png` | `graphics/screenshots-ru/1…6.png` |
| Tablet screenshots | можно не загружать (только телефон, портрет) | — |
| Video | пусто | — |

Длины: названия 30 и 29, короткие описания 69 и 66, полные около 2400 символов.

Скриншоты 1080×1920 собирает `tools/play.py` из снимков README (`docs/screenshots/<язык>/*.png`, 1080×2340,
снято с телефона на демо-сборке `-Pdemo`): Play не берёт картинки длиннее двух ширин, поэтому экран уходит за нижний
край под подписью. Оформление — сумерки приложения: сине-чёрная комната, сверху её освещает размытая картина маршрута,
подпись Literata цвета слоновой кости и строка курсивом цветом лампы. Порядок: в пути, этап, полка, книга, дневник,
билет. Баннер и пост — Дороти встречает Трусливого Льва («Волшебник страны Оз»), картина уходит в сумерки слева под
названием. Иконка — раскрытая книга с дорогой на синем: средние две трети адаптивной иконки, квадрат без скругления
(Play скругляет сам). Как пересобрать:

```bash
python tools/play.py   # графика для Play (нужен pip install pillow)
```

Какие экраны, с какими подписями и при какой картине идут в магазин — список `PAGES` в `tools/play.py`.

## 3. Store settings

| Поле | Значение |
|---|---|
| App category | App → **Health & Fitness** |
| Tags (до 5) | **Activity tracker**, **Health & fitness**, **Workout**, **Books & reference**, **Entertainment** |
| Email address | *ваш публичный email* — обязательно, его увидят все |
| Website | `https://bigdevwhale.github.io/stillcraft/apps/pagewalker/` |
| Phone | пусто |
| External marketing | можно оставить включённым |

**Категория.** Приходят за шагомером — в Health & Fitness, как Кругосветка и Липовка. Альтернатива —
**Books & Reference**, но там ищут читалки, а книгу здесь не читают, а проходят. Категорию можно сменить позже.

**Теги.** Activity tracker и Health & fitness — шагомер; Workout — туда Play относит шагомеры для ходьбы;
Books & reference — романы, сказки и цитаты; Entertainment — путешествие по книгам. Если тега Books & reference нет
в списке для Health & Fitness — ставьте Lifestyle. Weight loss и Running не подходят: про похудение и бег приложение
не говорит.

**Имя разработчика** (Settings → Developer account) — **StillCraft**, одинаковое для всех приложений:
тогда Play сам покажет под карточкой «Другие приложения этого разработчика».

## 4. App content (Policy → App content)

**Privacy policy** — URL выше.

**App access** — *All functionality is available without any access restrictions.* (Аккаунтов нет.)

**Ads** — *No, my app does not contain ads.*

**Content rating** (анкета IARC)
- Email — ваш; категория — **All Other App Types** (это не игра).
- Насилия, страха, сексуального контента, ненормативной лексики, алкоголя, табака и наркотиков — **No**. В книгах
  есть приключения (Одиссей, мушкетёры, «Похищенный»), но на картинах и в отрывках нет крови и жестокости —
  это иллюстрации классики, как в детском издании.
- **Gambling / simulated gambling** — **No**: ничего не покупается и не выигрывается.
- **Users interact / share content** — **No**: открытки и файлы маршрутов уходят через системное «Поделиться»,
  общения между пользователями в приложении нет. **Shares location** — **No**.
- **Digital purchases** — No. **Web browser / unrestricted internet** — No (сеть — только каталог маршрутов).
- Ожидаемый результат: Everyone / PEGI 3 / 0+.

**Target audience and content**
- Target age: **13–15, 16–17, 18 and over** (политика: приложение не для детей младше 13).
  Младше 13 не отмечать: иначе действует политика Families с отдельными требованиями, в том числе к Health Connect.
- *Could your store listing unintentionally appeal to children?* → **No**: классические романы и настоящие тропы
  в живописи, без мультяшных героев. Сказки («Красная Шапочка», «Оз») есть, но в той же живописи для взрослых;
  если Google не согласится, ответ меняется на Yes без последствий для 13+.

**News apps** — No. **COVID-19** — My app is not a publicly available COVID-19 app.
**Government apps** — No.
**Financial features** — *My app doesn't provide any financial features.*

**Health apps** — отметьте **Activity and fitness** (шагомер) и **Health Connect**; медицинские функции
и прочее — не отмечать.

**Data safety**

Разработчику не уходит ничего: нет серверов, аналитики, отчётов о сбоях. Шаги, полка и дневник лежат на телефоне.
Единственный трафик — каталог маршрутов с GitHub (`catalog/index.json` и выбранные файлы), без данных пользователя.
- *Does your app collect or share any of the required user data types?* → **No**.
- Итог в карточке: «No data collected», «No data shared with third parties».
- Шаги с датчика и из Health Connect читаются и хранятся на телефоне — по определению Google это не сбор.
  Резервная копия, открытки и файлы `.pagewalk` пользователь отправляет сам. Системное резервное копирование Android
  делает система, его не декларируем.

**Health Connect permissions** (App content → Health Connect, появится после загрузки AAB с `health.READ_STEPS`)
- `READ_STEPS` — *Activity and fitness*. Обоснование:
  > Pagewalker turns the user's steps into a walk along a route from a book or a real trail. If the user turns on
  > Health Connect in settings, the app reads only step counts (a watch, a band, Samsung Health or Mi Fitness put
  > them there) and, when the phone also counts, takes the larger number for the day, so steps walked with the phone
  > left on the desk still move the user along the route. Steps stay on the device; nothing is written to Health
  > Connect or shared.
- `READ_HEALTH_DATA_IN_BACKGROUND` — чтобы шаги из Health Connect учитывались, пока приложение закрыто (периодическая
  работа WorkManager раз в 15 минут; на ней же обновляется виджет), так же, как со встроенным счётчиком шагов.
- Ссылка на политику: PRIVACY.md (раздел о Health Connect и Limited Use в нём есть); в приложении она
  открывается с экрана разрешений Health Connect (`HealthPrivacy`).

**Advertising ID** — *No* (рекламы и SDK аналитики нет, разрешения `AD_ID` в сборке нет).

**Foreground service permissions** (появится после загрузки AAB: targetSdk 36 и `FOREGROUND_SERVICE_HEALTH`)
- *What tasks require your app to use the FOREGROUND_SERVICE_HEALTH permission?* → отметить только
  **Step counter** (Health data sync и Exercise tracker — нет). Описание, если просят:
  > Pagewalker is a pedometer: the user's real steps, read from the phone's step counter sensor, walk them along
  > a route from a book. Android only delivers live step counts to an app the user can see, and some phones freeze
  > periodic work for hours, so when the user leaves the app a health foreground service with a visible, silent
  > ongoing notification (today's distance and the way to the next stage) keeps reading the step counter. It runs
  > only if the user granted Physical activity and «Count in the background» is on in settings, stops as soon as the
  > app is opened again, and steps never leave the device.
- Ссылка на видео — см. раздел 0.
- Служба стартует сама, когда приложение уходит в фон, но только при включённом «Считать в фоне» — это стоит
  показать в конце ролика.

**Прочие разрешения** — особых деклараций не нужно: `ACTIVITY_RECOGNITION` (шагомер), `POST_NOTIFICATIONS`,
`INTERNET`, `RECEIVE_BOOT_COMPLETED` не относятся к чувствительным, как и `WAKE_LOCK` и `ACCESS_NETWORK_STATE`,
которые добавляет WorkManager. Точных будильников (exact alarm), геолокации, камеры и `QUERY_ALL_PACKAGES` нет
(в `<queries>` — только пакет Health Connect).

## 5. Pricing & distribution

- Countries / regions: все доступные.
- Free, без встроенных покупок.

## 6. Релиз

1. Testing → **Closed testing** (для нового аккаунта; иначе сразу Production или Internal testing) → Create new release.
2. Загрузить `Pagewalker-v1.5.1.aab` из GitHub Release. В диалоге подписи — **свой ключ** (см. раздел 0).
3. Release name — `1.5.1`. Release notes:

```
<en-US>
(listing/en-US/release_notes.txt)
</en-US>
<ru-RU>
(listing/ru-RU/release_notes.txt)
</ru-RU>
```

   В `release_notes.txt` сейчас «First release on Google Play» и главное из 1.5.0 (383 и 364 символа из 500).
4. Review release → Start rollout. Первая проверка Google обычно занимает от нескольких дней до недели;
   с фоновой службой и Health Connect — может дольше.
5. После установки из Play проверьте: Настройки → Язык → Русский/English — экран переключается сразу; шаги
   считаются, в том числе со свёрнутым приложением, и тихое уведомление исчезает при возвращении; Health Connect
   подключается; полка подтягивает каталог; открытка отправляется и сохраняется в галерею; файл `.pagewalk`
   открывается из мессенджера; виджет добавляется.

## Следующие версии

- Ничего отдельно писать не нужно: `play.yml` берёт «What's new» из раздела версии в `CHANGELOG.md`
  (en-US — видимый текст, ru-RU — блок `<!-- tg -->`). Релиз уходит в Play после подтверждения в
  окружении `google-play`.
- Новые маршруты из каталога (`catalog/`) приходят без релиза — в Play для них ничего делать не нужно.
- Скриншоты переснимать, только если поменялись показанные экраны: новые снимки в `docs/screenshots` →
  `python tools/play.py`, затем workflow **Google Play listing**.

## После публикации

Добавьте в README бейдж и ссылку `https://play.google.com/store/apps/details?id=app.pagewalker`, строку
«Get it on Google Play» — в заметки релиза (`release.yml`, как в Deskling, Glow и Windup), ссылку — на страницу сайта.
Пост о выходе — `post/en.md`, `post/ru.md` с картинками `graphics/post-en.png`, `graphics/post-ru.png`.
