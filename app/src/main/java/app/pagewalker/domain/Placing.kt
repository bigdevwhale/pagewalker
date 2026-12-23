package app.pagewalker.domain

import kotlin.math.hypot

typealias Pt = Pair<Float, Float>

/**
 * Stages put on a map by hand (#24). Each stage has a place or none yet, and may carry the bends of the road between
 * it and the next one (routes opened from files have them; the editor keeps them until a neighbour is moved).
 */
data class Place(val km: Double, val at: Pt?, val bends: List<Pt> = emptyList())

object Placing {
    /** Enough to draw the road: nothing placed (it lays itself out), or both ends – the stages between find their own place. */
    fun ready(all: List<Place>): Boolean = all.none { it.at != null } || all.first().at != null && all.last().at != null

    /**
     * The map's points and, for each stage, the index of its point. A stage without a place stands on the road between
     * its neighbours, as far along it as its km says. Null when there is nothing to draw a road from.
     */
    fun lay(all: List<Place>): Pair<List<Pt>, List<Int>>? {
        if (all.size < 2 || all.first().at == null || all.last().at == null) return null
        val points = mutableListOf<Pt>()
        val index = MutableList(all.size) { 0 }
        points += all.first().at!!
        var a = 0
        while (a < all.size - 1) {
            val b = (a + 1 until all.size).first { all[it].at != null }
            val line = listOf(all[a].at!!) + (a until b).flatMap { all[it].bends } + all[b].at!!
            val cum = line.indices.runningFold(0f) { s, i -> if (i == 0) s else s + dist(line[i - 1], line[i]) }.drop(1)
            val span = all[b].km - all[a].km
            // the stages between, as distances along the line
            val marks = (a + 1 until b).map { i -> i to (cum.last() * (if (span > 0) (all[i].km - all[a].km) / span else 0.5).coerceIn(0.0, 1.0)).toFloat() }
            var m = 0
            for (i in 1 until line.size) {
                while (m < marks.size && marks[m].second <= cum[i]) {
                    val (stage, d) = marks[m++]
                    val seg = cum[i] - cum[i - 1]
                    val f = if (seg > 0f) (d - cum[i - 1]) / seg else 0f
                    index[stage] = points.size
                    points += (line[i - 1].first + (line[i].first - line[i - 1].first) * f) to (line[i - 1].second + (line[i].second - line[i - 1].second) * f)
                }
                points += line[i]
            }
            index[b] = points.size - 1
            a = b
        }
        return points to index
    }

    /** The stages' places read back from a route: null where the map doesn't say. */
    fun of(r: Route): List<Place> {
        val pts = r.map?.points.orEmpty()
        return r.stages.mapIndexed { i, s ->
            val next = r.stages.getOrNull(i + 1)?.pt ?: -1
            Place(s.km, pts.getOrNull(s.pt), if (s.pt in pts.indices && next in pts.indices && next > s.pt + 1) pts.subList(s.pt + 1, next).toList() else emptyList())
        }
    }

    private fun dist(a: Pt, b: Pt) = hypot(b.first - a.first, b.second - a.second)
}
