package app.pagewalker.domain

import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/** Where one run stands now. Distances are in the run's own kilometres (an abridged edition has fewer). */
data class RunState(
    val run: Run,
    val route: Route,
    val km: Double,
    /** When each stage was reached (epoch ms), null if not yet; the start is reached when the run starts. */
    val reachedAt: List<Long?>,
    val finishedAt: Long?,
) {
    val scale: Int get() = run.scale
    val total: Double get() = route.km / scale
    fun stageKm(i: Int): Double = route.stages[i].km / scale
    val reached: Int get() = reachedAt.count { it != null }
    val finished: Boolean get() = finishedAt != null
    /** The next stage not reached yet, or null at the end. */
    val next: Int? get() = route.stages.indices.firstOrNull { reachedAt[it] == null }
    val toNext: Double get() = next?.let { (stageKm(it) - km).coerceAtLeast(0.0) } ?: 0.0
    /** The last stage reached. */
    val current: Int get() = (reached - 1).coerceAtLeast(0)
    /** The route's own km (full edition), for the road on the map. */
    val routeKm: Double get() = km * scale
}

/** All runs and the walker's totals at one moment. */
data class Snapshot(
    val runs: Map<String, RunState>,
    val totalKm: Double,
    val todayKm: Double,
    /** Km a day lately, for «≈ 9 days at your pace». */
    val pace: Double,
) {
    fun of(id: String?) = id?.let { runs[it] }
    fun daysFor(km: Double): Int = max(1, ceil(km / pace.coerceAtLeast(0.5)).toInt())
}

object Engine {
    private const val HOUR = 3_600_000L
    /** A millimetre: times are kept to the millisecond, so a stage handed over at its minute (#16) may fall a hair short. */
    private const val EPS = 1e-6
    const val DEFAULT_PACE = 5.0

    fun snapshot(w: World, routes: Map<String, Route>, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): Snapshot {
        val stride = w.settings.stride / 1000.0
        val km = HashMap<String, Double>()
        val reached = HashMap<String, Array<Long?>>()
        val finished = HashMap<String, Long>()
        val live = w.runs.filter { routes.containsKey(it.route) }.associateBy { it.id }
        for (r in live.values) reached[r.id] = arrayOfNulls<Long>(routes.getValue(r.route).stages.size).also { it[0] = r.startedAt }
        val holds = w.hand.sortedBy { it.from }
        var total = 0.0

        for ((day, d) in w.days.toSortedMap()) {
            if (w.start >= 0 && day < w.start) continue
            val hours = d.hours.takeIf { it.size == 24 } ?: List(24) { if (it == 12) d.total else 0 }
            val dayStart = LocalDate.ofEpochDay(day).atStartOfDay(zone).toInstant().toEpochMilli()
            for (h in 0 until 24) {
                val steps = hours[h]
                if (steps <= 0) continue
                val walked = steps * stride
                total += walked
                val hs = dayStart + h * HOUR
                val he = max(hs + 1, min(hs + HOUR, now))
                for (i in holds.indices) {
                    val from = max(hs, holds[i].from)
                    val to = min(he, holds.getOrNull(i + 1)?.from ?: Long.MAX_VALUE)
                    if (to <= from) continue
                    val run = live[holds[i].run] ?: continue
                    if (run.dropped || finished.containsKey(run.id)) continue
                    val route = routes.getValue(run.route)
                    val share = walked * (to - from) / (he - hs).toDouble()
                    val before = km[run.id] ?: 0.0
                    val after = before + share
                    val marks = reached.getValue(run.id)
                    for ((si, st) in route.stages.withIndex()) {
                        val at = st.km / run.scale
                        if (marks[si] == null && at <= after + EPS) {
                            val f = if (share > 0) ((at - before) / share).coerceIn(0.0, 1.0) else 1.0
                            marks[si] = from + ((to - from) * f).toLong()
                        }
                    }
                    val end = route.km / run.scale
                    if (after >= end - EPS) {
                        km[run.id] = end
                        finished[run.id] = marks.last() ?: to
                    } else km[run.id] = after
                }
            }
        }

        val states = live.values.associate { r ->
            val route = routes.getValue(r.route)
            r.id to RunState(r, route, km[r.id] ?: 0.0, reached.getValue(r.id).toList(), finished[r.id])
        }
        val today = java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate().toEpochDay()
        return Snapshot(states, total, w.steps(today) * stride, pace(w, today, stride))
    }

    /**
     * The next of the queue to take up (#16), if the run in hand has been walked to the end: the queued route and the
     * minute the last one was finished at – steps after that minute go to the new one. Queued routes no longer on the
     * shelf are passed over.
     */
    fun nextInQueue(w: World, snap: Snapshot, routes: Map<String, Route>): Pair<Queued, Long>? {
        val hand = w.inHand ?: return null
        val done = snap.of(hand.id)?.finishedAt ?: return null
        val q = w.queue.firstOrNull { it.route in routes } ?: return null
        return q to done
    }

    /** Km a day over the last two weeks of walking (today left out: it isn't over); a default before there are three days. */
    fun pace(w: World, today: Long, stridePerStepKm: Double): Double {
        val from = max(today - 14, if (w.start >= 0) w.start else today)
        val days = (from until today).map { w.steps(it) * stridePerStepKm }
        if (days.size < 3) return DEFAULT_PACE
        return days.average().coerceAtLeast(1.0)
    }

    /** The hero now: how far along, and the stage where he stands waiting for the walker (null while on the move). */
    data class Hero(val km: Double, val waits: Int?)

    fun heroKm(s: RunState, now: Long): Double? = hero(s, now)?.km

    /** The slowest a hero walks on average, whatever the book's own timetable. */
    const val HERO_MIN_KM_A_DAY = 2.0

    /**
     * Where the hero is now, travelling at his own pace from the day the run started (by the days given at the
     * stages if there are any, else evenly over [Route.heroDays]) – but never running away (#3): at every stage he
     * reaches before the walker he waits, and sets off again only when the walker gets there. So he is at most one
     * stop ahead, and catching him up always means something. Null for routes without a hero's timetable.
     */
    fun hero(s: RunState, now: Long): Hero? {
        val r = s.route
        val marks = mutableListOf(0.0 to 0.0)
        r.stages.forEach { st -> st.day?.let { if (st.km > marks.last().second || it > marks.last().first) marks += it to st.km } }
        r.heroDays?.let { if (marks.last().second < r.km) marks += it to r.km }
        if (marks.size < 2 || marks.last().second < r.km) return null
        // a book's year is too slow to walk beside (the Mole took 540 days over 30 km, #14): the timetable keeps its
        // shape but is squeezed so the hero makes at least HERO_MIN_KM_A_DAY on average
        val most = r.km / HERO_MIN_KM_A_DAY
        if (marks.last().first > most) { val f = most / marks.last().first; for (i in marks.indices) marks[i] = marks[i].first * f to marks[i].second }
        // the hero's own day at a km of the route, and the km at a day of his
        fun dayAt(km: Double): Double {
            val i = marks.indexOfLast { it.second <= km }.coerceIn(0, marks.size - 2)
            val (d0, k0) = marks[i]; val (d1, k1) = marks[i + 1]
            return if (k1 > k0) d0 + (d1 - d0) * ((km - k0) / (k1 - k0)).coerceIn(0.0, 1.0) else d1
        }
        fun kmAt(day: Double): Double {
            // a clock set back before the run began gives a day below zero: the hero has not left yet
            val i = marks.indexOfLast { it.first <= day }.coerceAtLeast(0)
            if (i >= marks.size - 1) return r.km
            val (d0, k0) = marks[i]; val (d1, k1) = marks[i + 1]
            return k0 + (k1 - k0) * (if (d1 > d0) ((day - d0) / (d1 - d0)).coerceIn(0.0, 1.0) else 1.0)
        }
        val dayMs = 86_400_000.0 / s.scale   // a day of his in real time: the abridged editions go faster
        var leave = s.run.startedAt.toDouble()
        for (i in 0 until r.stages.size - 1) {
            val k0 = r.stages[i].km; val k1 = r.stages[i + 1].km
            val d0 = dayAt(k0); val d1 = dayAt(k1)
            val arrive = leave + (d1 - d0) * dayMs
            if (now < arrive) {
                val day = d0 + (now - leave) / dayMs
                return Hero(kmAt(day).coerceIn(k0, k1) / s.scale, null)
            }
            val walkerThere = s.reachedAt.getOrNull(i + 1)
            if (walkerThere == null) return Hero(k1 / s.scale, if (i + 1 < r.stages.size - 1) i + 1 else null)
            leave = maxOf(arrive, walkerThere.toDouble())
            if (now < leave) return Hero(k1 / s.scale, i + 1)
        }
        return Hero(s.total, null)
    }

    /** How many days the hero took, for the book sheet. */
    fun heroDays(r: Route): Double? = r.heroDays ?: r.stages.lastOrNull()?.day

    // ——— reader's ranks ———

    val RANKS = listOf(0.0, 10.0, 50.0, 150.0, 500.0, 1500.0, 5000.0)

    fun rank(km: Double): Int = RANKS.indexOfLast { km >= it }.coerceAtLeast(0)

    fun rankName(i: Int): String = when (i) {
        0 -> tr("Записан в библиотеку", "New reader")
        1 -> tr("Читатель", "Reader")
        2 -> tr("Постоянный читатель", "Regular reader")
        3 -> tr("Книгочей", "Bookworm")
        4 -> tr("Книгоходец", "Pagewalker")
        5 -> tr("Почётный читатель", "Honoured reader")
        else -> tr("Хранитель полки", "Keeper of the shelf")
    }

    /** Time-to-walk filters on the shelf, by the walker's own pace. */
    enum class Span { ALL, EVENING, WEEKEND, MONTH, YEAR;
        val label: String get() = when (this) {
            ALL -> tr("Все", "All")
            EVENING -> tr("На вечер", "An evening")
            WEEKEND -> tr("На выходные", "A weekend")
            MONTH -> tr("На месяц", "A month")
            YEAR -> tr("На год", "A year")
        }
        fun fits(days: Int): Boolean = when (this) {
            ALL -> true
            EVENING -> days <= 1
            WEEKEND -> days in 2..3
            MONTH -> days in 4..31
            YEAR -> days > 31
        }
    }
}
