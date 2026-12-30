# The route format

A route is a `route.json` and the pictures it names. To share one, zip them together with `route.json` at the top and give the file the `.pagewalk` extension. Pagewalker opens such files from a file manager or a messenger, and the «Open a .pagewalk file» tile on the Homemade shelf.

The easiest way to make one is in the app itself: Shelf → Homemade → «Make a route», then the share button on the book sends a `.pagewalk` file and «Save the file» puts it in a folder of your choice. The editor also takes your own map: pick a picture and tap where each stage is. This page is for those who want to write the file by hand.

## route.json

```json
{
  "format": 1,
  "id": "my-river-walk",
  "version": 1,
  "kind": "homemade",
  "title": { "ru": "Вдоль реки", "en": "Along the river" },
  "author": "Anna",
  "about": { "ru": "…", "en": "…" },
  "cover": "cover.jpg",
  "distance": { "km": 12, "basis": "real" },
  "hero": "Anna",
  "hero_days": 2,
  "map": { "image": "map.jpg", "points": [[0.1, 0.9], [0.5, 0.5], [0.9, 0.1]] },
  "stages": [
    { "km": 0,  "title": "The old bridge", "text": "…", "note": "…", "image": "img/01.jpg", "pt": 0 },
    { "km": 5,  "title": "The mill", "text": "…", "image": "img/02.jpg", "pt": 1 },
    { "km": 12, "title": "The river mouth", "text": "…", "pt": 2 }
  ]
}
```

Any text can be a plain string or `{ "ru": "…", "en": "…" }`; the app shows the one in the phone's language.

| Field | Required | What it is |
|---|---|---|
| `id` | yes | Lowercase letters, digits and dashes, up to 64. A file with the same `id` replaces the route on the shelf. |
| `version` | no | A whole number, 1 by default. Raise it when you change a route you've shared. |
| `added` | no | The day the route came out, `YYYY-MM-DD`: the shelf's «newest first» order. Without it a route counts from the day it was installed. |
| `kind` | no | `novel`, `legend`, `chronicle`, `guide`, `game` (routes through video and board games), `film`, `series` or `homemade` (the default): which shelf it stands on. Older app versions put a kind they don't know (`game` before 1.3.0, `film` and `series` before 1.4.0) on the homemade shelf. |
| `title` | yes | The name on the cover. |
| `author`, `about` | no | Under the title, and the text on the book's page. |
| `license`, `source` | no | Where the text comes from, e.g. `public-domain` and a link. |
| `cover` | no | A picture for the cover. Without one the app draws a plain cover. |
| `distance.basis` | no | Where the kilometres come from: `real` (the real road), `text` (worked out from the book) or `author` (as the author decided). |
| `hero`, `hero_days` | no | Who walked it and in how many days. With both, the hero's shadow walks the map. |
| `map` | no | A picture and the road on it: `points` are `[x, y]` from 0 to 1, from the top left corner. |
| `editions` | no | The editions to choose from: `[1, 10, 100]` for the complete one, abridged 1:10 and pocket 1:100. The complete one is always there. Without this field a route over 1500 km has all three, a shorter one only the complete (since 1.8.0). |
| `note_title` | no | The heading over the stages' notes, up to 40 characters: «Around here», «In the film». Without it, «Note» for homemade and game routes and those made in the app, «In real life» for the rest (since 1.9.0). |
| `stages` | yes | At least two. The first is at `km` 0; each next one is further than the one before. The last stage's `km` is the length of the route. |

A stage:

| Field | Required | What it is |
|---|---|---|
| `km` | yes | Where the stage is, from the start. |
| `title` | yes | The name of the place. |
| `text` | no | The passage for this stage, up to 4000 characters. |
| `cite` | no | Where the passage is from: «Chapter XIII». |
| `note` | no | A note under the text, e.g. what is there now. |
| `image` | no | The stage's picture. |
| `day` | no | On which day of the journey the hero was here; makes the shadow more exact. |
| `pt` | no | The index of the map point where the stage is. |

Pictures: JPEG, PNG or WebP. About 1000 px wide is plenty.
