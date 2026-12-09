package app.pagewalker

import app.pagewalker.domain.Day
import app.pagewalker.domain.Engine
import app.pagewalker.domain.Grade
import app.pagewalker.domain.Hold
import app.pagewalker.domain.Kind
import app.pagewalker.domain.Route
import app.pagewalker.domain.Run
import app.pagewalker.domain.Settings
import app.pagewalker.domain.Stage
import app.pagewalker.domain.Txt
import app.pagewalker.domain.World
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class EngineTest {
    private val zone = ZoneOffset.UTC
    private val day0 = LocalDate.of(2026, 11, 1).toEpochDay()
    private fun at(day: Long, hour: Int) = LocalDate.ofEpochDay(day).atTime(hour, 0).toInstant(zone).toEpochMilli()

    private fun route(id: String, vararg kms: Double) = Route(id, Kind.HOMEMADE, Txt.of(id), Txt.EMPTY, kms.map { Stage(it, Txt.of("s$it")) })

    /** 1 000 steps an hour from 8 to 17 = 10 000 steps; stride at 100 cm height is 0.415 m → 4.15 km a day. */
    private fun day(): Day = Day(phone = 10_000, ph = List(24) { if (it in 8..17) 1000 else 0 })

    @Test fun stepsGoToTheRouteInHandAndStagesAreStamped() {
        val r = route("a", 0.0, 2.0, 6.0, 8.0)
        val w = World(start = day0, days = mapOf(day0 to day(), day0 + 1 to day()), settings = Settings(onboarded = true, height = 100),
            runs = listOf(Run("r1", "a", at(day0, 0))), hand = listOf(Hold("r1", at(day0, 0))))
        val s = Engine.snapshot(w, mapOf("a" to r), at(day0 + 2, 0), zone)
        val st = s.runs.getValue("r1")
        assertEquals(8.0, st.km, 1e-9)
        assertTrue(st.finished)
        assertEquals(4, st.reached)
        assertEquals(8.3, s.totalKm, 1e-9)
        // stage at 2 km: 2 / 0.415 = 4.82 hours of walking after 8:00, in the 12th hour
        assertEquals(12, java.time.Instant.ofEpochMilli(st.reachedAt[1]!!).atZone(zone).hour)
    }

    @Test fun puttingAsideKeepsTheBookmark() {
        val a = route("a", 0.0, 100.0)
        val b = route("b", 0.0, 100.0)
        val w = World(start = day0, days = mapOf(day0 to day()), settings = Settings(onboarded = true, height = 100),
            runs = listOf(Run("r1", "a", at(day0, 0)), Run("r2", "b", at(day0, 13))),
            hand = listOf(Hold("r1", at(day0, 0)), Hold("r2", at(day0, 13))))
        val s = Engine.snapshot(w, mapOf("a" to a, "b" to b), at(day0 + 1, 0), zone)
        assertEquals(5 * 0.415, s.runs.getValue("r1").km, 1e-9)
        assertEquals(5 * 0.415, s.runs.getValue("r2").km, 1e-9)
        assertFalse(s.runs.getValue("r1").finished)
    }

    @Test fun anEmptyHandWalksNowhere() {
        val a = route("a", 0.0, 100.0)
        val w = World(start = day0, days = mapOf(day0 to day()), settings = Settings(onboarded = true, height = 100),
            runs = listOf(Run("r1", "a", at(day0, 0))), hand = listOf(Hold("r1", at(day0, 0)), Hold("", at(day0, 10))))
        val s = Engine.snapshot(w, mapOf("a" to a), at(day0 + 1, 0), zone)
        assertEquals(2 * 0.415, s.runs.getValue("r1").km, 1e-9)
        assertEquals(4.15, s.totalKm, 1e-9)
    }

    @Test fun anAbridgedEditionIsShorter() {
        val a = route("a", 0.0, 20.0, 40.0)
        val w = World(start = day0, days = mapOf(day0 to day()), settings = Settings(onboarded = true, height = 100),
            runs = listOf(Run("r1", "a", at(day0, 0), scale = 10)), hand = listOf(Hold("r1", at(day0, 0))))
        val st = Engine.snapshot(w, mapOf("a" to a), at(day0 + 1, 0), zone).runs.getValue("r1")
        assertEquals(4.0, st.total, 1e-9)
        assertTrue(st.finished)
        assertNotNull(Engine.snapshot(w, mapOf("a" to a), at(day0 + 1, 0), zone))
    }

    @Test fun heroGhostFollowsTheTimetable() {
        val a = route("a", 0.0, 100.0).copy(heroDays = 10.0)
        val w = World(start = day0, runs = listOf(Run("r1", "a", at(day0, 0))), hand = listOf(Hold("r1", at(day0, 0))))
        val st = Engine.snapshot(w, mapOf("a" to a), at(day0 + 5, 0), zone).runs.getValue("r1")
        assertEquals(50.0, Engine.heroKm(st, at(day0 + 5, 0))!!, 1e-6)
        assertNull(Engine.heroKm(st.copy(route = route("b", 0.0, 100.0)), at(day0 + 5, 0)))
    }

    /** #14: the Mole took 540 days over 30 km; beside the walker he makes at least two km a day. */
    @Test fun aSlowHeroStillWalks() {
        val a = route("a", 0.0, 30.0).copy(heroDays = 540.0)
        val w = World(start = day0, runs = listOf(Run("r1", "a", at(day0, 0))), hand = listOf(Hold("r1", at(day0, 0))))
        val st = Engine.snapshot(w, mapOf("a" to a), at(day0 + 3, 0), zone).runs.getValue("r1")
        assertEquals(6.0, Engine.heroKm(st, at(day0 + 3, 0))!!, 1e-6)
    }

    /** A clock set back before the run began left the hero at day -1 and the app closing at every start. */
    @Test fun aClockSetBackLeavesTheHeroAtTheStart() {
        val a = route("a", 0.0, 100.0).copy(heroDays = 10.0)
        val w = World(start = day0, runs = listOf(Run("r1", "a", at(day0 + 25, 0))), hand = listOf(Hold("r1", at(day0 + 25, 0))))
        val st = Engine.snapshot(w, mapOf("a" to a), at(day0, 12), zone).runs.getValue("r1")
        assertEquals(0.0, Engine.heroKm(st, at(day0, 12))!!, 1e-6)
    }

    @Test fun heroWaitsAtTheNextStopAndGoesOnWhenTheWalkerComes() {
        // stages at 0, 20, 60, 100 km, ten days for all of it: 10 km a day
        val a = route("a", 0.0, 20.0, 60.0, 100.0).copy(heroDays = 10.0)
        val w = World(start = day0, settings = Settings(onboarded = true, height = 100),
            runs = listOf(Run("r1", "a", at(day0, 0))), hand = listOf(Hold("r1", at(day0, 0))))
        // the walker has not moved: on day 5 the hero stands waiting at the first stop, not at 50 km
        val idle = Engine.snapshot(w, mapOf("a" to a), at(day0 + 5, 0), zone).runs.getValue("r1")
        assertEquals(Engine.Hero(20.0, 1), Engine.hero(idle, at(day0 + 5, 0)))
        assertEquals(10.0, Engine.hero(idle, at(day0 + 1, 0))!!.km, 1e-6)
        // the walker reaches 20 km late on day 4 (10 000 steps × 0.415 m × 5 days = 20.75 km): he sets off again from there
        val days = (0L until 5L).associate { day0 + it to day() }
        val walked = Engine.snapshot(w.copy(days = days), mapOf("a" to a), at(day0 + 6, 0), zone).runs.getValue("r1")
        val h = Engine.hero(walked, at(day0 + 6, 0))!!
        assertNull(h.waits)
        assertTrue(h.km in 30.0..36.0)   // off on day 4 at about 16:00, ten km a day since
    }

    @Test fun gradesAndRanks() {
        assertEquals(Grade.of(3.2), route("a", 0.0, 3.2).grade)
        assertEquals(0, Engine.rank(0.0))
        assertEquals(2, Engine.rank(60.0))
    }
}
