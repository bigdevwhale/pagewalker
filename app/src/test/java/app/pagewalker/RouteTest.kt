package app.pagewalker

import app.pagewalker.domain.Origin
import app.pagewalker.domain.Route
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class RouteTest {
    private val dir = listOf(File("src/main/assets/routes"), File("app/src/main/assets/routes")).first { it.isDirectory }

    @Test fun everyBuiltInRouteParsesAndChecks() {
        val all = dir.listFiles()!!.filter { it.isDirectory }
        assertTrue(all.size >= 3)
        for (d in all) {
            val r = Route.parse(File(d, "route.json").readText(), Origin.BUILTIN, d.name)
            assertNull("${d.name}: ${Route.check(r)}", Route.check(r))
            assertEquals(d.name, r.id)
            assertEquals(0.0, r.stages.first().km, 0.0)
            for (s in r.stages) s.image?.let { assertTrue("${d.name}: $it", File(d, it).isFile) }
            r.cover?.let { assertTrue(File(d, it).isFile) }
            r.map?.let { m -> m.image?.let { assertTrue(File(d, it).isFile) }; for (s in r.stages) s.pt?.let { assertTrue(it in m.points.indices) } }
        }
    }

    @Test fun writeThenParseKeepsTheRoute() {
        val d = File(dir, "dover")
        val r = Route.parse(File(d, "route.json").readText(), Origin.BUILTIN, "dover")
        val back = Route.parse(Route.write(r), Origin.USER, "x")
        assertEquals(r.stages.size, back.stages.size)
        assertEquals(r.km, back.km, 1e-9)
        assertEquals(r.title.text, back.title.text)
    }

    @Test fun roadEndsAtTheLastStage() {
        val d = File(dir, "whw")
        val r = Route.parse(File(d, "route.json").readText(), Origin.BUILTIN, "whw")
        val end = r.road.point(r.km)
        val last = r.map!!.points[r.stages.last().pt!!]
        assertEquals(last.first.toDouble(), end.first.toDouble(), 1e-3)
        assertEquals(last.second.toDouble(), end.second.toDouble(), 1e-3)
    }
}
