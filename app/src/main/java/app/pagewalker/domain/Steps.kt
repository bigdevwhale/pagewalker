package app.pagewalker.domain

import java.time.Instant
import java.time.ZoneId
import kotlin.math.min

/**
 * Steps from the phone's counter and from Health Connect, into steps per day and per hour.
 * The rules come from Lipovka, where they were worn in on real phones:
 * - the counter starts again from zero only after a reboot; a smaller value without one is a glitch and brings nothing;
 * - no reading brings more steps than could be walked since the last one (4 a second, plus room for a late batch);
 * - a long gap between readings is spread over the hours (and days) it covers;
 * - Health Connect records are read raw: band apps rewrite the same steps on every sync, so overlaps inside one app
 *   are dropped, and different apps aren't added up – the day takes the one that counted most.
 */
object Steps {
    const val MAX_PER_DAY = 70_000
    const val MAX_PER_SECOND = 4
    const val LATE_STEPS = 1_000

    fun delta(lastValue: Long, lastAt: Long, value: Long, at: Long, bootAt: Long): Long {
        val d = when {
            lastValue < 0 -> 0
            value >= lastValue -> value - lastValue
            bootAt > lastAt -> value
            else -> 0
        }
        if (lastAt <= 0) return d
        val most = LATE_STEPS + (at - lastAt).coerceAtLeast(0) / 1000 * MAX_PER_SECOND
        return min(d, most)
    }

    /** [steps] walked between [from] and [to] (epoch ms), shared out by time: day → 24 hourly counts. */
    fun spread(steps: Long, from: Long, to: Long, zone: ZoneId = ZoneId.systemDefault()): Map<Long, IntArray> {
        if (steps <= 0) return emptyMap()
        val a = min(from, to)
        val out = sortedMapOf<Long, IntArray>()
        if (to - a < 60_000) {
            val t = Instant.ofEpochMilli(to).atZone(zone)
            out.getOrPut(t.toLocalDate().toEpochDay()) { IntArray(24) }[t.hour] += min(steps, MAX_PER_DAY.toLong()).toInt()
            return out
        }
        val span = (to - a).toDouble()
        var given = 0L
        var t = a
        while (t < to) {
            val z = Instant.ofEpochMilli(t).atZone(zone)
            val next = minOf(to, z.withMinute(0).withSecond(0).withNano(0).plusHours(1).toInstant().toEpochMilli())
            val share = if (next >= to) steps - given else (steps * ((next - t) / span)).toLong()
            if (share > 0) out.getOrPut(z.toLocalDate().toEpochDay()) { IntArray(24) }[z.hour] += share.toInt()
            given += share
            t = next
        }
        // no day can hold more than a person can walk
        for ((_, h) in out) {
            val sum = h.sum()
            if (sum > MAX_PER_DAY) for (i in h.indices) h[i] = (h[i].toLong() * MAX_PER_DAY / sum).toInt()
        }
        return out
    }

    /** One steps record from Health Connect. */
    data class Span(val origin: String, val start: Long, val end: Long, val count: Long)

    /** Steps per day (with hours) from raw Health Connect records; see the rules above. */
    fun healthDays(spans: List<Span>, zone: ZoneId = ZoneId.systemDefault()): Map<Long, IntArray> {
        val best = mutableMapOf<Long, IntArray>()
        for ((_, mine) in spans.filter { it.count > 0 }.groupBy { it.origin }) {
            val days = mutableMapOf<Long, IntArray>()
            var covered = Long.MIN_VALUE
            for (r in mine.distinct().sortedWith(compareBy<Span>({ it.start }, { -it.end }, { -it.count }))) {
                if (r.start < covered && r.end <= covered) continue
                val (from, n) = if (r.start < covered) covered to r.count * (r.end - covered) / (r.end - r.start).coerceAtLeast(1) else r.start to r.count
                for ((day, h) in spread(n, from, r.end, zone)) {
                    val acc = days.getOrPut(day) { IntArray(24) }
                    for (i in 0 until 24) acc[i] += h[i]
                }
                covered = maxOf(covered, r.end)
            }
            for ((day, h) in days) if (h.sum() > (best[day]?.sum() ?: -1)) best[day] = h
        }
        return best
    }

    /** Adds counter steps to the days they fell on. */
    fun addPhone(w: World, add: Map<Long, IntArray>): World {
        if (add.isEmpty()) return w
        val days = w.days.toMutableMap()
        for ((d, h) in add) {
            val old = days[d] ?: Day()
            val ph = IntArray(24) { (old.ph.getOrNull(it) ?: 0) + h[it] }
            days[d] = old.copy(phone = ph.sum(), ph = ph.toList())
        }
        return w.copy(days = days)
    }

    /** Health Connect's days, taken where they hold more than before (watches hand steps over late, never fewer). */
    fun setHealth(w: World, totals: Map<Long, IntArray>): World {
        val days = w.days.toMutableMap()
        var changed = false
        for ((d, h) in totals) {
            if (w.start >= 0 && d < w.start) continue
            val old = days[d] ?: Day()
            val sum = min(h.sum(), MAX_PER_DAY)
            if (sum > old.health) { days[d] = old.copy(health = sum, hh = h.toList()); changed = true }
        }
        return if (changed) w.copy(days = days) else w
    }
}
