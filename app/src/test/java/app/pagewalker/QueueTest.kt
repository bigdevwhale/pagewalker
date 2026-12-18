package app.pagewalker

import app.pagewalker.domain.Day
import app.pagewalker.domain.Engine
import app.pagewalker.domain.Hold
import app.pagewalker.domain.Kind
import app.pagewalker.domain.Queued
import app.pagewalker.domain.Route
import app.pagewalker.domain.Run
import app.pagewalker.domain.Settings
import app.pagewalker.domain.Stage
import app.pagewalker.domain.Txt
import app.pagewalker.domain.World
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

/** The queue (#16): the next route starts the minute the last one is finished, and the steps after it are not lost. */
class QueueTest {
    private val zone = ZoneOffset.UTC
    private val day0 = LocalDate.of(2026, 11, 1).toEpochDay()
    private fun at(day: Long, hour: Int) = LocalDate.ofEpochDay(day).atTime(hour, 0).toInstant(zone).toEpochMilli()
    private fun route(id: String, km: Double) = Route(id, Kind.HOMEMADE, Txt.of(id), Txt.EMPTY, listOf(Stage(0.0, Txt.of("s")), Stage(km, Txt.of("e"))))
    /** 4.15 km over the day at 100 cm height. */
    private fun day() = Day(phone = 10_000, ph = List(24) { if (it in 8..17) 1000 else 0 })

    @Test fun theNextStartsAtTheFinishAndTakesTheRest() {
        val routes = mapOf("a" to route("a", 1.0), "b" to route("b", 50.0))
        var w = World(start = day0, days = mapOf(day0 to day()), settings = Settings(onboarded = true, height = 100),
            runs = listOf(Run("r1", "a", at(day0, 0))), hand = listOf(Hold("r1", at(day0, 0))), queue = listOf(Queued("b")))
        val now = at(day0 + 1, 0)
        val snap = Engine.snapshot(w, routes, now, zone)
        val (q, finish) = Engine.nextInQueue(w, snap, routes)!!
        assertEquals("b", q.route)
        // what Store.advanceQueue does
        w = w.copy(runs = w.runs + Run("r2", "b", finish), hand = w.hand + Hold("r2", finish), queue = emptyList())
        val after = Engine.snapshot(w, routes, now, zone)
        assertTrue(after.runs.getValue("r1").finished)
        // every step of the day went somewhere: 1 km to a, the rest to b
        assertEquals(4.15 - 1.0, after.runs.getValue("r2").km, 1e-6)
        assertNull(Engine.nextInQueue(w, after, routes))
    }

    @Test fun nothingHappensBeforeTheEnd() {
        val routes = mapOf("a" to route("a", 100.0), "b" to route("b", 5.0))
        val w = World(start = day0, days = mapOf(day0 to day()), settings = Settings(onboarded = true, height = 100),
            runs = listOf(Run("r1", "a", at(day0, 0))), hand = listOf(Hold("r1", at(day0, 0))), queue = listOf(Queued("b")))
        assertNull(Engine.nextInQueue(w, Engine.snapshot(w, routes, at(day0 + 1, 0), zone), routes))
    }

    @Test fun theLastPagesOfAFinishedRouteStayToRead() {
        val routes = mapOf("a" to route("a", 1.0), "b" to route("b", 50.0))
        var w = World(start = day0, days = mapOf(day0 to day()), settings = Settings(onboarded = true, height = 100),
            runs = listOf(Run("r1", "a", at(day0, 0))), hand = listOf(Hold("r1", at(day0, 0))), queue = listOf(Queued("b")), opened = mapOf("r1" to 1))
        val now = at(day0 + 1, 0)
        val (_, finish) = Engine.nextInQueue(w, Engine.snapshot(w, routes, now, zone), routes)!!
        w = w.copy(runs = w.runs + Run("r2", "b", finish), hand = w.hand + Hold("r2", finish), queue = emptyList())
        val snap = Engine.snapshot(w, routes, now, zone)
        // the finish page of a was never opened (#20)
        assertEquals("r1", app.pagewalker.ui.unreadBehind(w, snap, now)?.run?.id)
        assertNull(app.pagewalker.ui.unreadBehind(w.copy(opened = mapOf("r1" to 2)), snap, now))
        assertNull(app.pagewalker.ui.unreadBehind(w, snap, now + 8 * 86_400_000L))
        // the postcards go by the moment they were earned (#18): b's start page came the minute a was finished
        val cards = app.pagewalker.ui.postcards(snap)
        assertEquals(app.pagewalker.share.Card.Finish("r1"), cards.first())
        assertEquals(app.pagewalker.share.Card.Stage("r1", 0), cards.last())
    }
}
