package app.pagewalker.domain

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlin.math.hypot

/** A text in one language or in two: route files written by people are usually in one. */
data class Txt(val ru: String = "", val en: String = "") {
    val text: String get() = if (Lang.ru) ru.ifBlank { en } else en.ifBlank { ru }
    val isBlank: Boolean get() = ru.isBlank() && en.isBlank()
    override fun toString() = text

    companion object {
        val EMPTY = Txt()
        fun of(s: String) = Txt(s, s)
    }
}

/** Which shelf a route stands on. */
enum class Kind(val id: String) {
    NOVEL("novel"), GUIDE("guide"), CHRONICLE("chronicle"), LEGEND("legend"), GAME("game"), FILM("film"), SERIES("series"), HOMEMADE("homemade");

    val shelf: String get() = when (this) {
        NOVEL -> tr("Романы", "Novels")
        GUIDE -> tr("Путеводители", "Guides")
        CHRONICLE -> tr("Хроники", "Chronicles")
        LEGEND -> tr("Сказки и легенды", "Tales and legends")
        GAME -> tr("Игры", "Games")
        FILM -> tr("Кино", "Films")
        SERIES -> tr("Сериалы", "Series")
        HOMEMADE -> tr("Самодельные", "Homemade")
    }

    /** One word for a book of this kind. */
    val one: String get() = when (this) {
        NOVEL -> tr("Роман", "Novel")
        GUIDE -> tr("Путеводитель", "Guide")
        CHRONICLE -> tr("Хроника", "Chronicle")
        LEGEND -> tr("Сказка", "Tale")
        GAME -> tr("Игра", "Game")
        FILM -> tr("Фильм", "Film")
        SERIES -> tr("Сериал", "Series")
        HOMEMADE -> tr("Самодельный", "Homemade")
    }

    companion object {
        fun of(s: String?) = entries.firstOrNull { it.id == s } ?: HOMEMADE
    }
}

/** Where the kilometres come from. */
enum class Basis(val id: String) {
    REAL("real"), TEXT("text"), AUTHOR("author");

    val note: String get() = when (this) {
        REAL -> tr("настоящая география", "real geography")
        TEXT -> tr("по тексту книги", "worked out from the text")
        AUTHOR -> tr("как задал составитель", "as the maker set it")
    }

    companion object {
        fun of(s: String?) = entries.firstOrNull { it.id == s } ?: AUTHOR
    }
}

/** The tourist-style grade on the spine, from the length. */
enum class Grade(val upTo: Double) {
    STROLL(15.0), HIKE(150.0), JOURNEY(1500.0), ODYSSEY(Double.MAX_VALUE);

    val label: String get() = when (this) {
        STROLL -> tr("Прогулка", "Stroll")
        HIKE -> tr("Поход", "Hike")
        JOURNEY -> tr("Путешествие", "Journey")
        ODYSSEY -> tr("Странствие", "Odyssey")
    }

    companion object {
        fun of(km: Double) = entries.first { km <= it.upTo }
    }
}

data class Stage(
    val km: Double,
    val title: Txt,
    val text: Txt = Txt.EMPTY,
    /** Who said it: «Ч. Диккенс, гл. XIII». */
    val cite: Txt = Txt.EMPTY,
    /** «На самом деле»: the real place today. */
    val note: Txt = Txt.EMPTY,
    val image: String? = null,
    /** On which day of the hero's journey he came here (0 = the start); null – spread evenly. */
    val day: Double? = null,
    /** Index into the map's points; -1 – laid out automatically. */
    val pt: Int = -1,
)

/** The endpaper: a picture and the road over it in 0..1 coordinates. */
data class RouteMap(val image: String?, val points: List<Pair<Float, Float>>)

enum class Origin { BUILTIN, CATALOG, USER }

data class Route(
    val id: String,
    val kind: Kind,
    val title: Txt,
    val author: Txt,
    val stages: List<Stage>,
    val basis: Basis = Basis.AUTHOR,
    val about: Txt = Txt.EMPTY,
    /** The person who put the route together. */
    val by: String = "",
    val license: String = "",
    val source: String = "",
    val cover: String? = null,
    val heroDays: Double? = null,
    /** Who the hero is, for the ghost line: «Дэвид». */
    val hero: Txt = Txt.EMPTY,
    val map: RouteMap? = null,
    val version: Int = 1,
    /** When it came to the shelf (epoch day), for «сначала новые»; 0 if unknown. */
    val added: Long = 0,
    val origin: Origin = Origin.BUILTIN,
    /** Where the files are: "routes/<id>" in the assets, or a folder path for installed ones. */
    val dir: String = "",
    /** The editions its maker chose (#24); null – by the length. */
    val shorter: List<Int>? = null,
    /** What the notes under the stages are called (#27); empty – by the kind of the route. */
    val noteTitle: Txt = Txt.EMPTY,
) {
    /** The heading over a stage's note. In a route someone made in the app it's a note, whatever shelf it stands on (#25). */
    val noteLabel: String get() = noteTitle.text.ifBlank { noteLabel(id, kind) }

    val km: Double get() = stages.lastOrNull()?.km ?: 0.0
    val grade: Grade get() = Grade.of(km)
    /** Very long routes come in shorter editions too, and any route if its maker says so. */
    val editions: List<Int> get() = listOf(1) + (shorter ?: SHORTER.takeIf { km > 1500 }.orEmpty())
    /** The edition offered first: very long routes are walked abridged. */
    val usual: Int get() = if (km > 1500 && 10 in editions) 10 else 1

    /** The road on the endpaper and where each stage sits on it. */
    val road: Road by lazy { Road.of(this) }

    companion object {
        private val JSON = Json { ignoreUnknownKeys = true; isLenient = true }

        /** Ids of routes made in the app begin with this. */
        const val OWN = "my-"

        fun noteLabel(id: String, kind: Kind): String =
            if (id.startsWith(OWN) || kind == Kind.HOMEMADE || kind == Kind.GAME) tr("Заметка", "Note") else tr("На самом деле", "In real life")

        /** Names for the notes, offered in the editor (#27). */
        val NOTE_TITLES = listOf(Txt("Заметка", "Note"), Txt("Что вокруг", "Around here"), Txt("В книге", "In the book"), Txt("В фильме", "In the film"), Txt("На самом деле", "In real life"))

        /** A typed name as it is kept: one of the offered ones in both languages, [old] when it wasn't touched. */
        fun noteTitle(typed: String, old: Txt): Txt = typed.trim().let { t ->
            if (t == old.text) old else NOTE_TITLES.firstOrNull { it.ru.equals(t, true) || it.en.equals(t, true) } ?: Txt.of(t)
        }

        /** The abridged editions there are: 1:10 and 1:100. */
        val SHORTER = listOf(10, 100)

        private fun txt(e: JsonElement?): Txt = when (e) {
            null, JsonNull -> Txt.EMPTY
            is JsonPrimitive -> Txt.of(e.contentOrNull.orEmpty())
            is JsonObject -> Txt((e["ru"] as? JsonPrimitive)?.contentOrNull.orEmpty(), (e["en"] as? JsonPrimitive)?.contentOrNull.orEmpty())
            else -> Txt.EMPTY
        }

        private fun str(e: JsonElement?): String? = (e as? JsonPrimitive)?.contentOrNull
        private fun dbl(e: JsonElement?): Double? = (e as? JsonPrimitive)?.doubleOrNull

        /** Reads a route.json; throws with a readable message if it isn't one. */
        fun parse(text: String, origin: Origin, dir: String): Route {
            val o = JSON.parseToJsonElement(text).jsonObject
            val id = str(o["id"])?.takeIf { ID.matches(it) } ?: error("id")
            val stages = (o["stages"] as? JsonArray ?: error("stages")).map { s ->
                val so = s.jsonObject
                Stage(
                    km = dbl(so["km"]) ?: error("km"),
                    title = txt(so["title"]),
                    text = txt(so["text"] ?: so["quote"]),
                    cite = txt(so["cite"]),
                    note = txt(so["note"]),
                    image = str(so["image"]),
                    day = dbl(so["day"]),
                    pt = (so["pt"] as? JsonPrimitive)?.contentOrNull?.toIntOrNull() ?: -1,
                )
            }
            val map = (o["map"] as? JsonObject)?.let { m ->
                RouteMap(str(m["image"]), (m["points"] as? JsonArray)?.map { p ->
                    val a = p.jsonArray
                    (dbl(a[0]) ?: 0.0).toFloat() to (dbl(a[1]) ?: 0.0).toFloat()
                }.orEmpty())
            }
            val dist = o["distance"] as? JsonObject
            val r = Route(
                id = id,
                kind = Kind.of(str(o["kind"])),
                title = txt(o["title"]),
                author = txt(o["author"]),
                stages = stages,
                basis = Basis.of(str(dist?.get("basis"))),
                about = txt(o["about"]),
                by = str(o["by"]).orEmpty(),
                license = str(o["license"]).orEmpty(),
                source = str(o["source"]).orEmpty(),
                cover = str(o["cover"]),
                heroDays = dbl(o["hero_days"]),
                hero = txt(o["hero"]),
                map = map,
                version = (o["version"] as? JsonPrimitive)?.contentOrNull?.toIntOrNull() ?: 1,
                added = str(o["added"])?.let { runCatching { java.time.LocalDate.parse(it).toEpochDay() }.getOrNull() } ?: 0,
                origin = origin,
                dir = dir,
                shorter = (o["editions"] as? JsonArray)?.let { a -> val named = a.mapNotNull { dbl(it)?.toInt() }; SHORTER.filter { it in named } },
                noteTitle = txt(o["note_title"]).let { Txt(it.ru.take(NOTE_MAX), it.en.take(NOTE_MAX)) },
            )
            check(r)?.let { error(it) }
            return r
        }

        /** The longest name for the notes. */
        const val NOTE_MAX = 40

        val ID = Regex("[a-z0-9][a-z0-9-]{0,63}")

        /** What is wrong with a route, in words for the person who made it; null if nothing. */
        fun check(r: Route): String? = when {
            r.title.isBlank -> tr("У маршрута нет названия.", "The route has no title.")
            r.stages.size < 2 -> tr("Нужно хотя бы два этапа: начало и конец.", "It needs at least two stages: the start and the end.")
            r.stages.first().km != 0.0 -> tr("Первый этап должен быть на нулевом километре.", "The first stage must be at km 0.")
            r.stages.zipWithNext().any { (a, b) -> b.km <= a.km } -> tr("Километры этапов должны расти.", "Each stage must be further than the one before.")
            r.km > 500_000 -> tr("Слишком длинный маршрут.", "The route is too long.")
            r.stages.any { it.title.isBlank } -> tr("У каждого этапа должно быть название.", "Every stage needs a title.")
            r.stages.any { it.text.text.length > 4000 } -> tr("Текст этапа слишком длинный.", "A stage text is too long.")
            else -> null
        }

        private fun round(v: Float) = Math.round(v * 10_000.0) / 10_000.0

        private fun put(t: Txt) = if (t.ru == t.en) JsonPrimitive(t.ru) else buildJsonObject { put("ru", t.ru); put("en", t.en) }

        /** A route.json for a route made in the app (the same format the app reads). */
        fun write(r: Route): String {
            val o = buildJsonObject {
                put("format", 1)
                put("id", r.id)
                put("kind", r.kind.id)
                put("title", put(r.title))
                if (!r.author.isBlank) put("author", put(r.author))
                if (!r.about.isBlank) put("about", put(r.about))
                if (r.by.isNotBlank()) put("by", r.by)
                put("license", r.license.ifBlank { "own" })
                if (r.source.isNotBlank()) put("source", r.source)
                r.cover?.let { put("cover", it) }
                put("distance", buildJsonObject { put("km", r.km); put("basis", r.basis.id) })
                r.heroDays?.let { put("hero_days", it) }
                if (!r.hero.isBlank) put("hero", put(r.hero))
                r.shorter?.let { put("editions", buildJsonArray { for (e in r.editions) add(JsonPrimitive(e)) }) }
                if (!r.noteTitle.isBlank) put("note_title", put(r.noteTitle))
                r.map?.let { m ->
                    put("map", buildJsonObject {
                        m.image?.let { put("image", it) }
                        if (m.points.isNotEmpty()) put("points", buildJsonArray { for ((x, y) in m.points) add(buildJsonArray { add(JsonPrimitive(round(x))); add(JsonPrimitive(round(y))) }) })
                    })
                }
                put("version", r.version)
                if (r.added > 0) put("added", java.time.LocalDate.ofEpochDay(r.added).toString())
                put("stages", buildJsonArray {
                    for (s in r.stages) add(buildJsonObject {
                        put("km", s.km)
                        put("title", put(s.title))
                        if (!s.text.isBlank) put("text", put(s.text))
                        if (!s.cite.isBlank) put("cite", put(s.cite))
                        if (!s.note.isBlank) put("note", put(s.note))
                        s.image?.let { put("image", it) }
                        s.day?.let { put("day", it) }
                        if (s.pt >= 0 && r.map != null) put("pt", s.pt)
                    })
                })
            }
            return Json { prettyPrint = true }.encodeToString(JsonObject.serializer(), o)
        }
    }
}

/**
 * The road drawn over the endpaper: a polyline in 0..1, with each stage's place on it as a distance along the line.
 * Where a stage is between two stages in km, it is between their places on the line in the same proportion.
 * Routes without a drawn map get a road laid out as a gentle serpentine from the bottom to the top.
 */
class Road(val points: List<Pair<Float, Float>>, private val stageAt: List<Float>, private val kms: List<Double>) {
    private val cum: FloatArray = FloatArray(points.size).also { c ->
        for (i in 1 until points.size) c[i] = c[i - 1] + hypot(points[i].first - points[i - 1].first, points[i].second - points[i - 1].second)
    }
    val length: Float get() = cum.lastOrNull() ?: 0f

    /** Distance along the line for a km of the route. */
    fun along(km: Double): Float {
        if (kms.isEmpty()) return 0f
        if (km <= 0) return stageAt.first()
        if (km >= kms.last()) return stageAt.last()
        val i = kms.indexOfLast { it <= km }.coerceIn(0, kms.size - 2)
        val f = ((km - kms[i]) / (kms[i + 1] - kms[i])).toFloat()
        return stageAt[i] + (stageAt[i + 1] - stageAt[i]) * f
    }

    /** The point at a distance along the line. */
    fun at(d: Float): Pair<Float, Float> {
        if (points.size < 2) return points.firstOrNull() ?: (0.5f to 0.5f)
        val t = d.coerceIn(0f, length)
        var i = cum.indexOfLast { it <= t }.coerceIn(0, points.size - 2)
        while (i < points.size - 2 && cum[i + 1] < t) i++
        val seg = (cum[i + 1] - cum[i]).takeIf { it > 0f } ?: 1f
        val f = (t - cum[i]) / seg
        val (ax, ay) = points[i]
        val (bx, by) = points[i + 1]
        return (ax + (bx - ax) * f) to (ay + (by - ay) * f)
    }

    fun point(km: Double) = at(along(km))

    /** The line from the start to a km, for the walked part. */
    fun upTo(km: Double): List<Pair<Float, Float>> {
        val d = along(km)
        val out = mutableListOf<Pair<Float, Float>>()
        for (i in points.indices) if (cum[i] < d) out += points[i]
        out += at(d)
        return out
    }

    companion object {
        fun of(r: Route): Road {
            val pts = r.map?.points.orEmpty()
            val kms = r.stages.map { it.km }
            if (pts.size >= 2 && r.stages.all { it.pt in pts.indices }) {
                val road = Road(pts, emptyList(), kms)
                return Road(pts, r.stages.map { road.cum[it.pt] }, kms)
            }
            // laid out: stages up a serpentine, spaced by km but never closer than a little
            val n = r.stages.size
            val total = kms.last().coerceAtLeast(0.001)
            val ys = MutableList(n) { i -> 0.9f - 0.8f * ((0.6 * kms[i] / total + 0.4 * i / (n - 1).coerceAtLeast(1))).toFloat() }
            val auto = ys.mapIndexed { i, y ->
                val x = when (i) {
                    0 -> 0.5f
                    n - 1 -> 0.5f
                    else -> if (i % 2 == 0) 0.28f else 0.72f
                }
                x to y
            }
            val smooth = mutableListOf<Pair<Float, Float>>()
            val idx = mutableListOf<Int>()
            for (i in auto.indices) {
                idx += smooth.size
                smooth += auto[i]
                if (i < auto.size - 1) {
                    val (ax, ay) = auto[i]
                    val (bx, by) = auto[i + 1]
                    val mid = (ay + by) / 2
                    smooth += (ax + (bx - ax) * 0.15f) to (ay + (mid - ay) * 0.6f)
                    smooth += (bx - (bx - ax) * 0.15f) to (by + (mid - by) * 0.6f)
                }
            }
            val road = Road(smooth, emptyList(), kms)
            return Road(smooth, idx.map { road.cum[it] }, kms)
        }
    }
}
