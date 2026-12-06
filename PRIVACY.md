# Pagewalker — Privacy Policy

*Last updated: 6 December 2026*

Pagewalker is a step counter for Android in which your steps walk you along routes from books and real trails.
It is published as open source at <https://github.com/bigdevwhale/pagewalker>.

## What we collect

**Nothing.** Pagewalker has no accounts, no analytics, no advertising and no crash reporting.
We run no server, so nothing you do in the app ever reaches us.

## What stays on your device

The app keeps the following only in its private storage on your phone:

- your steps: the readings of the phone's own step counter and, if you connect it, the daily step totals from
  Health Connect, and the distance walked each day;
- your reading: the routes on your shelf, the route in hand, how far you have walked on each, your streaks, records
  and daily goal;
- routes you made yourself or opened from a `.pagewalk` file, with their pictures and drafts;
- your settings (language, theme, your height for the stride, the daily goal, notifications, counting in the background).

Steps are read from the phone's built-in step counter sensor. Only if you turn on Health Connect in settings and
allow it there, the app also reads your step count (the number of steps, nothing else) from Health Connect, where
your watch, band or health apps keep it. When both count, the day takes the larger number. The app only reads
steps: it writes nothing to Health Connect, reads no other health data, and never sends your steps anywhere. You can
withdraw the permission at any time in Health Connect.

The use of information received from Health Connect adheres to the
[Health Connect Permissions policy](https://support.google.com/googleplay/android-developer/answer/12991134),
including the Limited Use requirements.

The app does not use your location.

## The internet

The app goes online for one thing: to fetch the list of new routes, `catalog/index.json`, from this GitHub
repository (`raw.githubusercontent.com`), and the route files you choose to download. Nothing about you or your
steps is sent with these requests: no account, no device identifier. GitHub sees the request as it sees any web page
visit, under [GitHub's own privacy statement](https://docs.github.com/site-policy/privacy-policies/github-general-privacy-statement).

## Sharing

Nothing leaves the phone unless you send it yourself:

- **Postcards** and **route files** open the system share sheet; you choose the app and the person. A postcard can
  also be saved to Pictures/Pagewalker in your gallery.
- **Backup.** The settings write everything to one file in the place you pick, and read it back; where the file goes
  from there is up to you.
- **Community links** in settings (the StillCraft community, bug reports and ideas, support) open Telegram or your
  browser, only when you tap them; what you do there is governed by those services' own policies.
- **Device backup.** Android may include the app's data in your own device backup to your Google account, if you
  have that turned on in system settings.

## Permissions

- **Physical activity** — to read the phone's step counter.
- **Health Connect: steps** (only if turned on in settings) — to read your steps; and, where the phone offers it, to
  read them in the background, so you keep walking the route while the app is closed.
- **Notifications** — a new stage reached, and the quiet notification shown while steps are counted with the app in
  the background.
- **Foreground service (health)** — to keep counting steps while the app is minimized or the screen is locked; it can
  be turned off with «Count in the background» in settings.
- **Run at startup** — to keep counting after the phone restarts.
- **Internet** — only for new routes.

## Deleting your data

Everything is on your phone: uninstalling Pagewalker, or clearing its data in Android's settings, deletes it. Backup
files and postcards you saved yourself stay where you put them.

## Children

Pagewalker is not directed at children under 13.

## Changes

Any change to this policy will be published on this page with a new date.

## Contact

Questions: open an issue at <https://github.com/bigdevwhale/pagewalker/issues>.

---

# Книгоходцы (Pagewalker) — Политика конфиденциальности

*Обновлено: 6 декабря 2026*

«Книгоходцы» — шагомер под Android, в котором ваши шаги ведут вас по дорогам из книг и настоящим тропам.
Код открыт: <https://github.com/bigdevwhale/pagewalker>.

## Что мы собираем

**Ничего.** В приложении нет аккаунтов, аналитики, рекламы и отчётов о сбоях.
У нас нет сервера, поэтому ничего из того, что вы делаете в приложении, к нам не попадает.

## Что хранится на устройстве

Только в собственном хранилище приложения на телефоне:

- шаги: показания встроенного счётчика шагов телефона и, если вы его подключили, итоги шагов из Health Connect,
  и пройденное за каждый день;
- чтение: маршруты на полке, книга в руках, сколько пройдено по каждой, серии, рекорды и норма на день;
- маршруты, которые вы собрали сами или открыли из файла `.pagewalk`, с картинками и черновиками;
- настройки (язык, тема, рост для длины шага, норма на день, уведомления, счёт в фоне).

Шаги берутся со встроенного датчика шагов телефона. Только если вы включили в настройках Health Connect и разрешили
это там, приложение ещё и читает из Health Connect количество шагов (число шагов, и ничего больше), которое туда
складывают ваши часы, браслет или приложения для здоровья. Если считают оба, за день берётся большее число.
Приложение только читает шаги: ничего не записывает в Health Connect, не читает других данных о здоровье и никуда
не отправляет ваши шаги. Разрешение можно отозвать в любой момент в Health Connect.

Использование данных, полученных из Health Connect, соответствует
[правилам разрешений Health Connect](https://support.google.com/googleplay/android-developer/answer/12991134),
включая требования об ограниченном использовании (Limited Use).

Местоположение приложение не использует.

## Интернет

В сеть приложение ходит только за одним: за списком новых маршрутов `catalog/index.json` из этого репозитория на
GitHub (`raw.githubusercontent.com`) и за файлами маршрутов, которые вы решили скачать. С этими запросами ничего о
вас и ваших шагах не уходит: ни аккаунта, ни идентификатора устройства. GitHub видит запрос так же, как любое
посещение веб-страницы, и к нему применяется
[политика конфиденциальности GitHub](https://docs.github.com/site-policy/privacy-policies/github-general-privacy-statement).

## Передача

С телефона ничего не уходит, пока вы не отправите это сами:

- **Открытки** и **файлы маршрутов** отправляются через системное меню «Поделиться»; приложение и человека выбираете
  вы. Открытку можно также сохранить в галерею, в Pictures/Pagewalker.
- **Резервная копия.** В настройках всё записывается в один файл туда, куда вы укажете, и читается обратно; куда
  файл попадёт дальше — решаете вы.
- **Ссылки сообщества** в настройках (сообщество StillCraft, ошибки и идеи, поддержка) открывают Telegram или
  браузер, только когда вы нажмёте; дальше действуют правила этих сервисов.
- **Резервная копия устройства.** Android может включить данные приложения в вашу резервную копию в аккаунте
  Google, если это включено в настройках системы.

## Разрешения

- **Физическая активность** — чтобы читать счётчик шагов телефона.
- **Health Connect: шаги** (только если включено в настройках) — чтобы читать шаги, а где телефон это позволяет —
  и в фоне, чтобы вы шли по маршруту, пока приложение закрыто.
- **Уведомления** — новый этап и тихое уведомление, пока шаги считаются со свёрнутым приложением.
- **Фоновая служба (здоровье)** — чтобы шаги считались, когда приложение свёрнуто или экран заблокирован;
  выключается переключателем «Считать в фоне» в настройках.
- **Запуск при включении** — чтобы счёт продолжался после перезагрузки телефона.
- **Интернет** — только для новых маршрутов.

## Удаление данных

Всё хранится на телефоне: удаление приложения или очистка его данных в настройках Android удаляет всё. Файлы
резервных копий и открытки, которые вы сохранили сами, остаются там, куда вы их положили.

## Дети

«Книгоходцы» не предназначены для детей младше 13 лет.

## Изменения

Любые изменения этой политики будут опубликованы на этой странице с новой датой.

## Контакты

Вопросы: создайте issue на <https://github.com/bigdevwhale/pagewalker/issues>.
