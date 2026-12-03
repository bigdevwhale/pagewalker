package app.pagewalker.domain

import java.time.LocalDate

/**
 * The walker's diary in numbers: the streak of days walked to the daily goal, the days and hours, the records.
 * Worked out from the stored steps alone, so it needs nothing kept of its own.
 */
data class Stats(
    val goal: Int,
    val first: Long,
    val today: Long,
    /** Steps per day, from [first] to [today]. */
    val days: IntArray,
    /** Km per step. */
    val stride: Double,
    /** Days in a row walked to the goal, today included if it is already walked. */
    val streak: Int,
    /** Today has reached the goal (else the streak still waits for it). */
    val todayCounts: Boolean,
    val best: Int,
    /** Steps by hour of day over the last four weeks. */
    val hours: IntArray,
    /** Average steps by weekday (Monday first) over the last eight full weeks. */
    val weekdays: DoubleArray,
) {
    fun steps(day: Long): Int = if (day < first || day > today) 0 else days[(day - first).toInt()]
    fun km(day: Long): Double = steps(day) * stride
    fun ok(day: Long): Boolean = steps(day) >= goal
    val todaySteps: Int get() = steps(today)
    val totalSteps: Long get() = days.fold(0L) { a, b -> a + b }
    val totalKm: Double get() = totalSteps * stride
    /** Days walked to the goal, ever. */
    val goalDays: Int get() = days.count { it >= goal }
    /** Days counted so far (today included). */
    val dayCount: Int get() = days.size
    val bestDay: Long? get() = days.indices.maxByOrNull { days[it] }?.takeIf { days[it] > 0 }?.let { first + it }
    /** Average steps a day over the last [n] days, today left out. */
    fun average(n: Int): Int {
        val from = maxOf(first, today - n)
        if (from >= today) return todaySteps
        return ((from until today).sumOf { steps(it).toLong() } / (today - from)).toInt()
    }
    /** The busiest two hours of the day, as their first hour; null without data. */
    val peakHour: Int? get() {
        if (hours.sum() == 0) return null
        return (0 until 23).maxByOrNull { hours[it] + hours[it + 1] }
    }

    companion object {
        const val GOAL = 6000

        fun of(w: World, today: Long): Stats {
            val first = if (w.start in 0..today) w.start else today
            val days = IntArray((today - first + 1).toInt()) { w.steps(first + it) }
            val goal = w.settings.goal
            fun ok(d: Long) = d >= first && days[(d - first).toInt()] >= goal
            var run = 0
            var d = today - 1
            while (ok(d)) { run++; d-- }
            val todayCounts = ok(today)
            var best = 0
            var cur = 0
            for (x in days) { cur = if (x >= goal) cur + 1 else 0; best = maxOf(best, cur) }
            val hours = IntArray(24)
            for (day in maxOf(first, today - 27)..today) {
                val h = w.day(day).hours
                if (h.size == 24) for (i in 0 until 24) hours[i] += h[i]
            }
            val sums = DoubleArray(7)
            val counts = IntArray(7)
            for (day in maxOf(first, today - 56) until today) {
                val k = LocalDate.ofEpochDay(day).dayOfWeek.value - 1
                sums[k] += w.steps(day).toDouble(); counts[k]++
            }
            val weekdays = DoubleArray(7) { if (counts[it] > 0) sums[it] / counts[it] else 0.0 }
            return Stats(goal, first, today, days, w.settings.stride / 1000.0, run + if (todayCounts) 1 else 0, todayCounts,
                best, hours, weekdays)
        }
    }

    override fun equals(other: Any?) = other is Stats && other.first == first && other.today == today && other.goal == goal && other.days.contentEquals(days)
    override fun hashCode() = days.contentHashCode() * 31 + today.hashCode()
}
