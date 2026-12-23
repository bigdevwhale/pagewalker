package app.pagewalker.data

import android.content.Context
import app.pagewalker.domain.Counter
import app.pagewalker.domain.Hold
import app.pagewalker.domain.Lang
import app.pagewalker.domain.Run
import app.pagewalker.domain.Settings
import app.pagewalker.domain.Steps
import app.pagewalker.domain.World
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

/**
 * The walker's world is one small JSON document (walker.json), written after every change.
 * A copy of the previous version is kept as walker.bak in case a write is cut short.
 */
class Store(private val ctx: Context, private val scope: CoroutineScope) {
    private val file = File(ctx.filesDir, "walker.json")
    private val bak = File(ctx.filesDir, "walker.bak")
    private val lock = Mutex()
    private val _world = MutableStateFlow(load().also { Lang.miles = it.settings.miles })
    val world: StateFlow<World> = _world

    fun now() = _world.value
    fun today(): Long = LocalDate.now().toEpochDay()

    private fun load(): World {
        for (f in listOf(file, bak)) {
            val w = runCatching { JSON.decodeFromString(World.serializer(), f.readText()) }.getOrNull()
            if (w != null) return w
        }
        return World()
    }

    @Synchronized
    fun update(change: (World) -> World) {
        val w = change(_world.value)
        if (w == _world.value) return
        Lang.miles = w.settings.miles
        _world.value = w
        scope.launch(Dispatchers.IO) { save(w) }
    }

    private suspend fun save(w: World) = lock.withLock {
        val text = JSON.encodeToString(World.serializer(), w)
        if (file.exists()) file.copyTo(bak, overwrite = true)
        val tmp = File(ctx.filesDir, "walker.tmp")
        tmp.writeText(text)
        if (!tmp.renameTo(file)) { file.writeText(text); tmp.delete() }
    }

    fun replace(w: World) = update { w }

    fun export(): String = JSON.encodeToString(World.serializer(), _world.value)

    fun import(text: String): Boolean {
        val w = runCatching { JSON.decodeFromString(World.serializer(), text) }.getOrNull() ?: return false
        replace(w); return true
    }

    // ——— actions ———

    fun settings(change: (Settings) -> Settings) = update { it.copy(settings = change(it.settings)) }

    fun begin(height: Int, miles: Boolean) = update { w ->
        w.copy(start = if (w.start < 0) today() else w.start, settings = w.settings.copy(onboarded = true, height = height, miles = miles))
    }

    /**
     * Takes a route in hand: the unfinished run of it if there is one, else a new run. What was in hand before keeps its
     * place (its bookmark) and waits. [finished] are the ids of runs already walked to the end.
     */
    fun take(routeId: String, scale: Int, finished: Set<String>, at: Long = System.currentTimeMillis()): String {
        var id = ""
        update { w ->
            val open = w.runs.lastOrNull { it.route == routeId && !it.dropped && it.id !in finished && it.scale == scale }
            val run = open ?: Run(newId(w), routeId, at, scale)
            id = run.id
            val runs = if (open == null) w.runs + run else w.runs
            val queue = w.queue.filter { it.route != routeId }   // taken up by hand: no longer waiting its turn
            if (w.hand.lastOrNull()?.run == run.id) w.copy(runs = runs, queue = queue)
            else w.copy(runs = runs, hand = w.hand + Hold(run.id, at), queue = queue)
        }
        return id
    }

    /** Puts a route in the queue (#16), or takes it out; a route stands there once. */
    fun enqueue(routeId: String, scale: Int) = update { w ->
        w.copy(queue = w.queue.filter { it.route != routeId } + app.pagewalker.domain.Queued(routeId, scale))
    }
    fun dequeue(routeId: String) = update { w -> w.copy(queue = w.queue.filter { it.route != routeId }) }

    /** Moves a queued route one place earlier. */
    fun queueUp(routeId: String) = update { w ->
        val i = w.queue.indexOfFirst { it.route == routeId }
        if (i <= 0) w else w.copy(queue = w.queue.toMutableList().apply { add(i - 1, removeAt(i)) })
    }

    /** Puts the queue in this order (#22); a route not named keeps its turn after the named ones. */
    fun queueOrder(ids: List<String>) = update { w ->
        w.copy(queue = w.queue.sortedBy { q -> ids.indexOf(q.route).let { if (it < 0) ids.size else it } })
    }

    /**
     * Takes up the next queued route if the one in hand is finished (#16). Returns true if it did, so the caller
     * works the snapshot out again (the new route may be short enough to be finished already).
     */
    fun advanceQueue(snap: app.pagewalker.domain.Snapshot, routes: Map<String, app.pagewalker.domain.Route>): Boolean {
        val (q, at) = app.pagewalker.domain.Engine.nextInQueue(_world.value, snap, routes) ?: return false
        val finished = snap.runs.values.filter { it.finished }.map { it.run.id }.toSet()
        dequeue(q.route)
        take(q.route, q.scale, finished, at)
        return true
    }

    /** Puts the route in hand aside: steps go to no route until another is taken. */
    fun putAside(at: Long = System.currentTimeMillis()) = update { w ->
        if (w.hand.lastOrNull()?.run.isNullOrEmpty()) w else w.copy(hand = w.hand + Hold("", at))
    }

    /** Starts a route again from the first page: the old unfinished run is put aside for good (it stays in the formular). */
    fun restart(routeId: String, scale: Int, finished: Set<String>): String {
        update { w ->
            val runs = w.runs.map { if (it.route == routeId && !it.dropped && it.id !in finished) it.copy(dropped = true) else it }
            w.copy(runs = runs)
        }
        return take(routeId, scale, finished)
    }

    fun opened(run: String, n: Int) = update { w -> if ((w.opened[run] ?: 0) >= n) w else w.copy(opened = w.opened + (run to n)) }
    fun seen(run: String, km: Double) = update { w -> w.copy(seenKm = w.seenKm + (run to km)) }
    fun told(run: String, n: Int) = update { w -> if ((w.told[run] ?: 0) >= n) w else w.copy(told = w.told + (run to n)) }
    fun hintSeen(id: String) = settings { if (id in it.hints) it else it.copy(hints = it.hints + id) }

    /** Forgets a route's runs (when a homemade route is deleted). */
    fun forget(routeId: String) = update { w ->
        val ids = w.runs.filter { it.route == routeId }.map { it.id }.toSet()
        if (ids.isEmpty()) w
        else w.copy(runs = w.runs.filter { it.id !in ids }, hand = w.hand.map { if (it.run in ids) it.copy(run = "") else it },
            opened = w.opened - ids, seenKm = w.seenKm - ids, told = w.told - ids)
    }

    /**
     * A reading of the phone's step counter: what it gained since the last one goes to the hours it was walked in.
     * The first reading only sets the baseline – steps from before don't count.
     */
    fun reading(value: Long, at: Long, bootAt: Long) = update { w ->
        val c = w.counter
        val d = Steps.delta(c.value, c.at, value, at, bootAt)
        val from = if (c.at > 0) c.at else at
        val add = Steps.spread(d, from, at, ZoneId.systemDefault()).filterKeys { w.start >= 0 && it >= w.start }
        Steps.addPhone(w, add).copy(counter = Counter(value, at))
    }

    fun health(days: Map<Long, IntArray>) = update { Steps.setHealth(it, days) }

    /** Steps added by hand (debug and demo builds). */
    fun addSteps(n: Int, hour: Int = java.time.LocalTime.now().hour) = update { w ->
        val h = IntArray(24).also { it[hour] = n }
        Steps.addPhone(w, mapOf(today() to h))
    }

    private fun newId(w: World): String {
        var n = w.runs.size + 1
        while (w.runs.any { it.id == "r$n" }) n++
        return "r$n"
    }

    companion object {
        val JSON = Json { ignoreUnknownKeys = true; encodeDefaults = false }
    }
}
