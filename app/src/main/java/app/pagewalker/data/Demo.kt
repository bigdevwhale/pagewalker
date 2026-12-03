package app.pagewalker.data

import app.pagewalker.BuildConfig
import app.pagewalker.domain.Day
import app.pagewalker.domain.Engine
import app.pagewalker.domain.Hold
import app.pagewalker.domain.Route
import app.pagewalker.domain.Run
import app.pagewalker.domain.Settings
import app.pagewalker.domain.World
import java.time.LocalDate
import java.time.ZoneId
import java.util.Random

/**
 * Walking already under way, for demo builds and screenshots: [BuildConfig.DEMO_DAYS] days of about 9 000 steps,
 * «Красная Шапочка» walked in the first days, then Dover taken in hand nine days ago. Today is half walked.
 */
object Demo {
    fun world(today: Long, routes: Map<String, Route>, days: Int = BuildConfig.DEMO_DAYS): World {
        val r = Random(7)
        val zone = ZoneId.systemDefault()
        fun at(day: Long, hour: Int) = LocalDate.ofEpochDay(day).atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()
        val start = today - days
        val map = HashMap<Long, Day>()
        for (d in start..today) {
            val h = IntArray(24)
            fun put(hours: IntRange, n: Int) {
                var rest = n
                while (rest > 0) { val k = hours.first + r.nextInt(hours.count()); val x = minOf(rest, 200 + r.nextInt(900)); h[k] += x; rest -= x }
            }
            if (d == today) put(7..12, 5200)
            else {
                val total = if (r.nextInt(8) == 0) 3000 + r.nextInt(2500) else 8000 + r.nextInt(6000)
                put(7..9, total / 4); put(18..20, total / 3); put(10..17, total - total / 4 - total / 3)
            }
            map[d] = Day(phone = h.sum(), ph = h.toList())
        }
        val runs = listOf(Run("r1", "redcap", at(start, 7)), Run("r2", "dover", at(today - 9, 7)))
        val hand = listOf(Hold("r1", at(start, 7)), Hold("r2", at(today - 9, 7)))
        var w = World(start = start, days = map, runs = runs, hand = hand,
            settings = Settings(onboarded = true, hints = if (BuildConfig.SHOTS) setOf("path", "shelf", "ticket", "diary", "map", "stage", "book", "editor") else setOf("path", "shelf", "ticket")))
        val snap = Engine.snapshot(w, routes, at(today, 13), zone)
        val opened = snap.runs.mapValues { (id, s) -> if (id == "r2") maxOf(1, s.reached - 1) else s.reached }
        val seen = snap.runs.mapValues { (id, s) -> if (id == "r2") maxOf(0.0, s.km - 4.0) else s.km }
        w = w.copy(opened = opened, told = snap.runs.mapValues { it.value.reached }, seenKm = seen)
        return w
    }
}
