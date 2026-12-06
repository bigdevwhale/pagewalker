package app.pagewalker

import app.pagewalker.domain.Kind
import app.pagewalker.domain.Lang
import app.pagewalker.domain.Origin
import app.pagewalker.domain.Round
import app.pagewalker.domain.Route
import app.pagewalker.domain.dist
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

class IssuesTest {
    private val dir = listOf(File("src/main/assets/routes"), File("app/src/main/assets/routes")).first { it.isDirectory }

    /** #5: 30 metres short of the end is not «0,0 to go» and not «3,2 of 3,2». */
    @Test fun aFewMetresShortIsNotTheEnd() {
        Lang.ru = true; Lang.miles = false
        assertEquals("0,1", dist(0.03, Round.UP))
        assertEquals("3,1", dist(3.17, Round.DOWN))
        assertEquals("3,2", dist(3.17))
        assertEquals("3,2", dist(3.2, Round.DOWN))
        assertEquals("0,3", dist(0.3, Round.UP))
        assertEquals("0,0", dist(0.0, Round.UP))
        assertEquals("10", dist(9.96, Round.UP))
        assertEquals("9,9", dist(9.96, Round.DOWN))
        assertEquals("1 241", dist(1240.2, Round.UP))
    }

    /** #10: games have a shelf of their own; an unknown kind still lands on the homemade one. */
    @Test fun gamesHaveAShelf() {
        assertEquals(Kind.GAME, Kind.of("game"))
        assertEquals(Kind.HOMEMADE, Kind.of("board-game"))
    }

    /** Films and series have shelves of their own, next to the games. */
    @Test fun filmsAndSeriesHaveShelves() {
        assertEquals(Kind.FILM, Kind.of("film"))
        assertEquals(Kind.SERIES, Kind.of("series"))
        Lang.ru = true
        assertEquals("Кино", Kind.FILM.shelf)
        assertEquals("Сериалы", Kind.SERIES.shelf)
    }

    /** #11: every built-in route says when it came, and the date survives a write. */
    @Test fun routesKnowWhenTheyCame() {
        for (d in dir.listFiles()!!.filter { it.isDirectory }) {
            val r = Route.parse(File(d, "route.json").readText(), Origin.BUILTIN, d.name)
            assertTrue(d.name, r.added >= LocalDate.of(2026, 12, 1).toEpochDay())
            assertEquals(d.name, r.added, Route.parse(Route.write(r), Origin.USER, "").added)
        }
    }
}
