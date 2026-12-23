package app.pagewalker

import android.app.Application
import android.content.Context
import android.os.SystemClock
import app.pagewalker.data.Catalog
import app.pagewalker.data.Drafts
import app.pagewalker.data.Library
import app.pagewalker.data.Store
import app.pagewalker.domain.Engine
import app.pagewalker.domain.Lang
import app.pagewalker.domain.Snapshot
import app.pagewalker.work.HealthSteps
import app.pagewalker.work.StepSensor
import app.pagewalker.work.PathWidget
import app.pagewalker.work.StepWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.time.LocalDate

open class App : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    lateinit var store: Store
        private set
    lateinit var library: Library
        private set
    val catalog by lazy { Catalog(library) }
    /** Routes being written in the editor (#4). */
    val drafts by lazy { Drafts(this) }
    val sensor by lazy { StepSensor(this) }
    val health by lazy { HealthSteps(this) }

    override fun onCreate() {
        super.onCreate()
        Lang.ru = resources.configuration.locales[0].language == "ru"
        library = Library(this).also { it.reload() }
        store = Store(this, scope)
        if (!BuildConfig.DEMO) background()
        // the home-screen widget follows the steps and the route in hand, a moment after they settle
        scope.launch(kotlinx.coroutines.Dispatchers.Default) {
            store.world.collectLatest { kotlinx.coroutines.delay(1500); PathWidget.refresh(this@App) }
        }
    }

    /** The regular reading of the steps; tests have no WorkManager and leave it out. */
    protected open fun background() { StepWorker.schedule(this) }

    /** Where everything stands; a finished route in hand hands over to the next in the queue first (#16). */
    fun snapshot(): Snapshot {
        var snap = Engine.snapshot(store.now(), library.now())
        var guard = 0
        while (guard++ < 20 && store.advanceQueue(snap, library.now())) snap = Engine.snapshot(store.now(), library.now())
        return snap
    }

    /** A reading of the phone's counter into the days. */
    fun reading(value: Long) = store.reading(value, System.currentTimeMillis(), System.currentTimeMillis() - SystemClock.elapsedRealtime())

    /**
     * Both sources, every time: the phone's counter and, if it was turned on, Health Connect for the last week
     * (watches and bands hand a day over only when they next sync). The day keeps the larger of the two.
     */
    suspend fun sync() {
        if (BuildConfig.DEMO || store.now().start < 0) return
        sensor.read(4_000)?.let { reading(it) }
        val from = store.now().settings.healthFrom
        if (from >= 0 && health.allowed()) {
            val today = LocalDate.now()
            val start = maxOf(LocalDate.ofEpochDay(maxOf(from, store.now().start)), today.minusDays(6))
            val got = health.days(start, today)
            got?.let { store.health(it) }
            // what Health Connect gave today, for «Sync now» in the settings (#19); -1 when it couldn't be read
            healthToday = got?.get(today.toEpochDay())?.sum() ?: if (got == null) -1 else 0
        }
    }

    /** Steps Health Connect gave for today at the last sync; -1 when it couldn't be read, null before the first. */
    @Volatile var healthToday: Int? = null
}

val Context.app: App get() = applicationContext as App
val Context.store: Store get() = app.store
