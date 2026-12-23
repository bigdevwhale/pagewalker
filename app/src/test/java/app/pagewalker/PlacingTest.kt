package app.pagewalker

import app.pagewalker.domain.Origin
import app.pagewalker.domain.Place
import app.pagewalker.domain.Placing
import app.pagewalker.domain.Route
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Stages on the maker's own map (#24). */
class PlacingTest {
    private val dir = listOf(File("src/main/assets/routes"), File("app/src/main/assets/routes")).first { it.isDirectory }
    private fun read(id: String) = Route.parse(File(dir, "$id/route.json").readText(), Origin.USER, id)

    @Test fun onlyTheEndsAreAMust() {
        val all = listOf(Place(0.0, 0f to 0f), Place(2.0, null), Place(5.0, null), Place(10.0, 1f to 0f))
        assertTrue(Placing.ready(all))
        val (pts, at) = Placing.lay(all)!!
        assertEquals(listOf(0, 1, 2, 3), at)
        assertEquals(0.2f, pts[1].first, 1e-5f)
        assertEquals(0.5f, pts[2].first, 1e-5f)
        assertTrue(Placing.ready(all.map { it.copy(at = null) }))
        assertNull(Placing.lay(all.map { it.copy(at = null) }))
        assertFalse(Placing.ready(listOf(all[0], all[1])))
    }

    @Test fun aStageBetweenStandsOnTheBend() {
        // an L of two equal legs: halfway by km is the corner's other side
        val (pts, at) = Placing.lay(listOf(Place(0.0, 0f to 0f, listOf(1f to 0f)), Place(7.5, null), Place(10.0, 1f to 1f)))!!
        assertEquals(listOf(0, 2, 3), at)
        assertEquals(1f to 0f, pts[1])
        assertEquals(1f, pts[2].first, 1e-5f); assertEquals(0.5f, pts[2].second, 1e-5f)
    }

    @Test fun everyBuiltInMapComesBackTheSame() {
        for (d in dir.listFiles()!!.filter { it.isDirectory }) {
            val r = read(d.name)
            val m = r.map ?: continue
            val (pts, at) = Placing.lay(Placing.of(r)) ?: continue
            assertEquals(d.name, m.points.subList(r.stages.first().pt, r.stages.last().pt + 1), pts)
            assertEquals(d.name, r.stages.map { it.pt - r.stages.first().pt }, at)
        }
    }

    @Test fun mapAndEditionsAreWritten() {
        val r = read("dover").copy(shorter = listOf(100))
        val back = Route.parse(Route.write(r), Origin.USER, "x")
        assertEquals(r.map!!.image, back.map!!.image)
        assertEquals(r.map!!.points.size, back.map!!.points.size)
        assertEquals(r.stages.map { it.pt }, back.stages.map { it.pt })
        assertEquals(listOf(1, 100), back.editions)
        assertEquals(1, back.usual)
        // chosen none: only the complete one, however long; not chosen at all: by the length
        val long = read("around80")
        assertEquals(listOf(1, 10, 100), Route.parse(Route.write(long), Origin.USER, "x").editions)
        assertEquals(10, long.usual)
        assertEquals(listOf(1), Route.parse(Route.write(long.copy(shorter = emptyList())), Origin.USER, "x").editions)
        assertEquals(1, long.copy(shorter = listOf(100)).usual)
    }
}
