<p align="center"><img src="docs/logo.png" width="128" alt="Pagewalker"></p>

<h1 align="center">Pagewalker</h1>

<p align="center">A step counter that walks you along routes from books and real trails.<br>
<a href="https://bigdevwhale.github.io/stillcraft/apps/pagewalker/">Website</a> · <a href="https://play.google.com/store/apps/details?id=app.pagewalker">Google Play</a> · <a href="https://github.com/bigdevwhale/pagewalker/releases/latest/download/Pagewalker.apk">Download APK</a> · <a href="README.ru.md">Русский</a></p>

Pick a book from the shelf, and your everyday steps become the kilometres of its road. Walk to work, to the shop, around the park, and meanwhile Dorothy follows the yellow brick road to the Emerald City, the blacksmith Vakula flies to St Petersburg on the devil's back, three men in a boat row up the Thames, and Phileas Fogg goes round the world. Every stage opens a page: a picture, a passage from the book and a few lines about what the place is like today.

<p align="center">
<img src="docs/screenshots/en/1-path.png" width="200" alt="On the way">
<img src="docs/screenshots/en/2-shelf.png" width="200" alt="The shelf">
<img src="docs/screenshots/en/4-stage.png" width="200" alt="A stage">
</p>

## What's inside

- **25 routes of every length.** From a 3 km walk with Little Red-Cap to 40 000 km around the world with Phileas Fogg. Novels (Dickens, Stevenson, Verne, Dumas, Twain, Turgenev, Lermontov), tales and legends (Homer's *Odyssey*, the Grimms, Oz, Gogol's *Christmas Eve*), chronicles (Chaucer, Radishchev, Bashō) and real trails (the West Highland Way, Hadrian's Wall, the Tour du Mont Blanc, the Camino, the Kumano Kodo).
- **Editions for the long roads.** The full edition in real kilometres, or the abridged one at 1:10 and the pocket one at 1:100.
- **The hero's shadow.** A second bookmark on the map shows where the hero would be at their own pace. Overtake Phileas Fogg or fall behind – nobody minds; if he gets ahead, he waits for you at the next stage.
- **A page for every stage.** A picture, a quote from the book, and «In real life»: what is in that place now.
- **The walking diary.** A streak of lanterns for the days you reach your goal, the last 30 days, a calendar, the hours and weekdays you walk most, your records.
- **Postcards.** A finished stage, a finished route or your week, as a postcard to send or keep in the gallery.
- **Your own routes.** Make one in the app with your own pictures, or open a `.pagewalk` file someone sent you. See [docs/ROUTE_FORMAT.md](docs/ROUTE_FORMAT.md).
- **A home-screen widget and a light theme.** The painting of where you are, steps today and how far to the next stage; dark, light or as the phone has it.
- **Steps from the phone, a watch or a band.** The phone's step counter, plus Health Connect if you like. When both count, the day takes the larger number, so nothing is counted twice.

<p align="center">
<img src="docs/screenshots/en/3-book.png" width="200" alt="A book">
<img src="docs/screenshots/en/5-diary.png" width="200" alt="The walking diary">
<img src="docs/screenshots/en/6-ticket.png" width="200" alt="The reader's ticket">
</p>

## Install

Download [Pagewalker.apk](https://github.com/bigdevwhale/pagewalker/releases/latest/download/Pagewalker.apk) to a phone with Android 9 or newer, open it and allow installs from that source when Android asks.

## Privacy

No ads, no account, no analytics. Your steps never leave the phone. The app goes online only to check for new routes in this repository. See [PRIVACY.md](PRIVACY.md).

## Build

JDK 17+ (Android Studio's JBR will do) and the Android SDK.

```
git clone https://github.com/bigdevwhale/pagewalker.git
cd pagewalker
./gradlew assembleDebug                         # app.pagewalker.dev
./gradlew assembleDebug -Pdemo -Pdemolang=en    # app.pagewalker.demo: a path already under way
```

Kotlin and Jetpack Compose. Routes live in `app/src/main/assets/routes/<id>/`; `tools/check_routes.py` checks them. The pictures were made by an image model (`tools/gen_art.py`, prompts in `art/prompts/`) and cut by `tools/cut.py`.

Quotes come from public-domain texts and translations; where no public-domain Russian or English translation was at hand, the passage was translated for the app.

## License

MIT. Font Literata (SIL OFL).

Pagewalker is one of the [StillCraft](https://bigdevwhale.github.io/stillcraft/) apps.
