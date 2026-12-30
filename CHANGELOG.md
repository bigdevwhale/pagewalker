# Changelog

<!--
Telegram: end each version's section with a hidden block for the StillCraft chat. Start it with a
line "<!-- tg", then 2-4 short lines in Russian for users (what is new, what is fixed), no markdown,
then close it like any HTML comment. The release notes carry it, and the chat bot posts those lines.
-->

## [1.9.0] - 2026-12-30

### Added
- **The passage in the message (#28).** Under a stage's postcard, choose where the text goes: on the card, or into the message sent with it, whole and with its source. It's copied too, for apps that take only the picture.
- **Your own name for the notes (#27).** In the editor: «Around here», «In the book», «In the film» or anything you like. It travels in the route's file (`note_title`).

### Fixed
- Notes in a route made in the app are headed «Note» on every shelf, not «In real life» (#25).
- Changing a route's map for the same one in another size keeps the marks of the stages. A map with nothing marked on it asks before the road is laid over it in zigzags (#26).

<!-- tg
Текст этапа теперь можно отправить подписью к открытке, а не печатать на ней: он уходит целиком и не закрывает картинку
В своём маршруте заметки можно назвать как угодно: «Что вокруг», «В книге», «В фильме»
Если заменить карту на такую же, но покрупнее, отметки этапов остаются. А если отметок нет, приложение напомнит о них
-->

## [1.8.0] - 2026-12-23

### Added
- **The queue on the shelf (#21).** A route waiting its turn carries a slip with its number on the cover, and says so under it.
- **Drag to reorder the queue (#22).** Take a route by the lines on the left and put it where you like; the «up» arrow is bigger too. A queued route's card opens the queue.
- **Save a route as a file (#23).** «Save the file» on a route's card puts its `.pagewalk` into a folder of your choice, next to the share button that sends it.
- **Your own map and editions (#24).** The editor takes any picture of a map: tap where each stage is, drag a lantern to move it, and the road runs through them. Only the start and the end are a must. A route can also come out abridged 1:10 and pocket 1:100, whatever its length.

### Fixed
- Editing a route opened from a file no longer drops its map, quotes' sources and the hero's days.

<!-- tg
Маршруты в очереди видно прямо на полке: на обложке листок с номером
Порядок очереди можно менять, перетаскивая маршруты
Файл маршрута можно сохранить в любую папку, а не только отправить
В редакторе появились своя карта с отметками этапов и сокращённые издания
-->

## [1.7.0] - 2026-12-18

### Fixed
- **The last pages of a route walked while away (#20).** When a route was finished in the background and the queue took up the next, the new route's first page opened and the finished one's last pages were never shown. Now they open first, and a ribbon on the path («… walked – N pages unread») keeps them in reach for a week.
- **Watches and bands that wouldn't connect (#19).** After the permission dialog the app asks Health Connect itself whether steps may be read (some phones give nothing back from the dialog when steps were allowed already), and connects at once when they are.

### Added
- **Sync steps now (#19).** «Watches and bands» shows today's steps from the phone and from Health Connect, a «Sync steps now» button, and a hint when Health Connect can't be read or has nothing for today.
- **Postcards and formulars by date (#18).** Postcards go by the moment they were earned, newest first; formulars put the route in hand first, then the rest by when they were last walked.

<!-- tg
Последние страницы маршрута, пройденного в фоне, больше не теряются, когда начинается следующий по очереди
Часы и браслеты подключаются надёжнее, а в настройках есть кнопка «Обновить шаги сейчас»
Открытки и формуляры идут по датам
-->

## [1.6.0] - 2026-12-12

### Added
- **A queue of routes (#16).** «Queue it» on a route's card puts it after the one in hand. When you walk a route to the end, the next one starts by itself at that very minute, and the steps after the finish already go to it. «Next: …» on the path opens the queue: move a route up or take it out.

### Changed
- **The backup takes everything along (#17).** It is now one zip with your steps and formulars, your own, opened and downloaded routes with their pictures, and the editor's drafts – so moving to a new phone or from the APK to the Google Play version loses nothing. Older JSON backups still restore.

### Fixed
- A route walked to the end could count as a hair short of its end once the next one was taken up at the same minute.

<!-- tg
Книгоходцы 1.6.0: маршруты можно ставить в очередь – следующий начнётся сам, как только дойдёте до конца нынешнего, и шаги после финиша не пропадут.
Резервная копия теперь забирает всё: свои и скачанные маршруты с картинками и черновики. Переходите с APK на Google Play – сохраните копию, поставьте приложение из Play и восстановите.
-->

## [1.5.1] - 2026-12-09

- The app no longer closes at every start when the phone's clock is set back before the day a route was begun: the hero simply waits at the start.

<!-- tg
Книгоходцы 1.5.1: если часы телефона перевели назад, раньше дня, когда начат маршрут, приложение больше не закрывается при запуске.
-->

## [1.5.0] - 2026-12-08

- The hero walks at least two km a day on average: the Mole took 540 days over 30 km and stood still beside you; the book's timetable keeps its shape, squeezed (#14).
- What is left: «of 1005 km · 6 %» on the path, and in the formular the way to the next stage and to the end (#13).
- Homemade routes: «+ Insert a stage here» between stages, its km halfway between its neighbours (#15).
- Settings → «Distance in the shade»: off, the background note is one still line that never pops up with updates; stage notes still come (#6).

<!-- tg
Крот и другие медленные герои больше не стоят на месте: каждый проходит хотя бы 2 км в день.
На экране пути теперь видно, сколько процентов пройдено, а в формуляре – сколько осталось до этапа и до конца.
В самодельный маршрут можно вставить этап между другими.
В настройках можно убрать расстояние из шторки, а уведомления об этапах останутся.
-->

## [1.4.0] - 2026-12-06

- Shelves for films and series: routes through cinema and TV get sections of their own, «Films» and «Series», `kind: "film"` and `kind: "series"`. Older versions put such routes on the homemade shelf.
- Opening a .pagewalk file that has gone missing or will not open no longer closes the app: the shelf says it couldn't read the file.

<!-- tg
Книгоходцы 1.4.0: на полке появились разделы «Кино» и «Сериалы» – маршруты по фильмам и сериалам встают туда сами при импорте.
Если файл маршрута не открывается, приложение больше не закрывается, а говорит, что прочитать файл не удалось.
-->

## [1.3.0] - 2026-12-06

- Your own route keeps a draft: everything typed in the editor saves itself as you go, so leaving the app loses nothing. A new route's draft waits on the homemade shelf; «Draft» and «Put on the shelf» are the two buttons now (#4).
- A few metres short of the end no longer reads «0.0 to go» or «3.2 of 3.2»: what is left rounds up and what is walked rounds down, on the road, the map, the ticket, the widget and the notification (#5).
- Onboarding ticks the notification permission once it is given, like the step permission (#8).
- A long description on a route's card opens in full with «Read more» (#9).
- A shelf for games: routes through video and board games get their own section, `kind: "game"` (#10).
- The shelf sorts by length, A to Z or newest first; routes carry the day they came out, `added` (#11).

<!-- tg
Книгоходцы 1.3.0: свой маршрут теперь сохраняется черновиком сам, пока вы пишете, и ждёт на полке в «Самодельных».
Пока до конца остаются метры, больше не показывается «0,0 км» – вместо этого «0,1».
На полке появились раздел «Игры» и сортировка: по длине, по алфавиту, сначала новые.
Длинное описание маршрута теперь открывается целиком, а галочка у уведомлений ставится как надо.
-->

## [1.2.1] - 2026-12-05

- *The Odyssey*: a new picture for the Sirens, with the rowers facing the stern and the oars on the gunwale, as on a real galley.

<!-- tg
Книгоходцы 1.2.1: в «Одиссее» перерисована картинка с сиренами – теперь гребцы гребут как положено.
-->

## [1.2.0] - 2026-12-05

- Two new routes: *The Three Musketeers* – d'Artagnan from Gascony to Paris and the ride for the queen's diamond studs to London and back (1,749 km); and *The Odyssey* – Odysseus's way home from Troy to Ithaca (6,980 km, with the abridged and pocket editions).

<!-- tg
Книгоходцы 1.2.0: два новых маршрута. «Три мушкетёра» – с д'Артаньяном из Гаскони в Париж и за подвесками королевы в Лондон и обратно.
И «Одиссея» – с Одиссеем от Трои до Итаки, цитаты в переводе Жуковского.
-->

## [1.1.0] - 2026-12-04

- The hero no longer runs far ahead: at each stage he reaches before you, he waits until you get there, then sets off again (#3).
- A home-screen widget: the painting of where you are, the book in hand, steps today and how far to the next stage (#2).
- A light theme: Settings → Look → dark, light or as the phone has it (#1).

<!-- tg
Книгоходцы 1.1.0: герой больше не убегает далеко вперёд – он ждёт вас на ближайшем этапе и идёт дальше, когда вы дойдёте.
Появился виджет на главный экран: картина этапа, шаги за сегодня и сколько осталось до следующей остановки.
Есть светлая тема: Настройки → Оформление.
-->

## [1.0.0] - 2026-12-03

First release.

- 23 routes from 3 to 40 000 km: novels, tales and legends, chronicles and real trails, each with a cover, a map and a picture for every stage.
- Your steps walk the route in hand; a stage opens a page with a quote from the book and «In real life» notes.
- Full, abridged (1:10) and pocket (1:100) editions for the long roads; the hero's shadow walks the map at their own pace.
- The walking diary: a streak of lanterns, the last 30 days, a calendar, hours and weekdays, records, a daily goal.
- Postcards of a stage, a route or your week, to send or save to the gallery.
- The shelf with sections, search and a length filter by your own pace; short hints on every screen.
- Make your own routes, or open and share `.pagewalk` files.
- Steps from the phone's step counter and Health Connect, never counted twice.
- No ads, no account; steps never leave the phone.

<!-- tg
Новое приложение – «Книгоходцы», шагомер, с которым вы идёте по дорогам из книг.
23 маршрута: с Копперфилдом в Дувр, со Стивенсоном по Севеннам, с Филеасом Фоггом вокруг света, по Вест-Хайленд-уэй и пути Святого Иакова.
На каждом этапе – картинка, отрывок из книги и рассказ о том, что там сейчас. Серии, дневник шагов и открытки, которыми можно поделиться.
-->
