package app.pagewalker.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import app.pagewalker.BuildConfig
import app.pagewalker.app
import app.pagewalker.domain.Engine
import app.pagewalker.domain.tr
import app.pagewalker.ui.kit.Glyph
import app.pagewalker.ui.kit.Icon
import app.pagewalker.ui.kit.Ink
import app.pagewalker.ui.kit.Paper
import app.pagewalker.ui.kit.Rule
import app.pagewalker.ui.kit.Still
import app.pagewalker.ui.kit.Type
import app.pagewalker.work.WalkService
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.launch

enum class Tab { PATH, SHELF, TICKET }

/** What is on screen, outside the stored world. */
object Ui {
    var tab by mutableStateOf(Tab.PATH)
    /** The route whose sheet is open. */
    var book by mutableStateOf<String?>(null)
    /** A catalogue entry's sheet. */
    var entry by mutableStateOf<String?>(null)
    /** The stage page open: run id and stage index. */
    var stage by mutableStateOf<Pair<String, Int>?>(null)
    var formular by mutableStateOf<String?>(null)
    /** The map sheet of a run. */
    var map by mutableStateOf<String?>(null)
    var settings by mutableStateOf(false)
    /** The walking diary page. */
    var diary by mutableStateOf(false)
    /** The queue of routes to walk next is open (#16). */
    var queue by mutableStateOf(false)
    /** The postcard shown before sending. */
    var postcard by mutableStateOf<app.pagewalker.share.Card?>(null)
    /** The route editor: "" for a new route, or the id of a homemade one. */
    var editor by mutableStateOf<String?>(null)
    var welcome by mutableStateOf(false)
    /** A short line at the foot of the screen. */
    var message by mutableStateOf<String?>(null)
    /** Bumped each time the app comes back on screen. */
    var resumes by mutableIntStateOf(0)

    fun reset() { book = null; entry = null; stage = null; formular = null; map = null; settings = false; editor = null; diary = false; postcard = null; queue = false }

    fun say(s: String) { message = s }
}

@Composable
fun Root() {
    val ctx = LocalContext.current
    val app = ctx.app
    val store = app.store
    val w by store.world.collectAsState()
    val routes by app.library.routes.collectAsState()
    val owner = LocalLifecycleOwner.current
    var clock by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // Counting: live while the app is open, through the quiet service while it is hidden.
    DisposableEffect(owner) {
        var job: kotlinx.coroutines.Job? = null
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_RESUME -> {
                    clock = System.currentTimeMillis()
                    Ui.resumes++
                    WalkService.stop(ctx)
                    app.scope.launch { runCatching { app.sync() } }
                    if (!BuildConfig.DEMO) job = app.scope.launch {
                        app.sensor.live().conflate().collect { v -> if (store.now().start >= 0) app.reading(v); delay(1500) }
                    }
                }
                Lifecycle.Event.ON_PAUSE -> {
                    job?.cancel(); job = null
                    store.now().inHand?.let { r -> app.snapshot().of(r.id)?.let { store.seen(r.id, it.km) } }
                    if (!BuildConfig.DEMO) WalkService.start(ctx)
                }
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs); job?.cancel() }
    }
    LaunchedEffect(Unit) { while (!Still.on) { delay(60_000); clock = System.currentTimeMillis() } }
    LaunchedEffect(Unit) { if (!Still.on) app.catalog.refresh() }

    val snap = remember(w, routes, clock / 60_000) { Engine.snapshot(w, routes, if (Still.on) clock else System.currentTimeMillis()) }
    // the route in hand walked to the end: the next in the queue is taken up (#16); the world changes and this runs again
    LaunchedEffect(snap) { if (!Still.on && app.store.advanceQueue(snap, routes)) Ui.say(tr("Маршрут пройден – дальше по очереди: ${app.store.now().inHand?.let { routes[it.route]?.title?.text } ?: ""}.", "Route walked – next in the queue: ${app.store.now().inHand?.let { routes[it.route]?.title?.text } ?: ""}.")) }

    Paper {
        if (Ui.welcome || !w.settings.onboarded || w.start < 0) {
            Welcome()
            return@Paper
        }
        Box(Modifier.fillMaxSize()) {
            when (Ui.tab) {
                Tab.PATH -> PathScreen(w, snap)
                Tab.SHELF -> Box(Modifier.navigationBarsPadding().padding(bottom = TABS_H)) { ShelfScreen(w, snap) }
                Tab.TICKET -> Box(Modifier.navigationBarsPadding().padding(bottom = TABS_H)) { TicketScreen(w, snap) }
            }
            Tabs(Modifier.align(Alignment.BottomCenter), clear = Ui.tab == Tab.PATH)
        }

        Ui.book?.let { id -> routes[id]?.let { BookSheet(it, w, snap) } ?: run { Ui.book = null } }
        Ui.entry?.let { EntrySheet(it) }
        Ui.formular?.let { id -> snap.of(id)?.let { FormularSheet(it) } ?: run { Ui.formular = null } }
        Ui.map?.let { id -> snap.of(id)?.let { MapSheet(it) } ?: run { Ui.map = null } }
        if (Ui.queue) QueueSheet(w, routes, snap)
        AnimatedVisibility(Ui.stage != null, enter = fadeIn(), exit = fadeOut()) {
            Ui.stage?.let { (run, i) -> snap.of(run)?.let { StagePage(w, it, i) } }
        }
        AnimatedVisibility(Ui.diary, enter = slideInVertically { it / 6 } + fadeIn(), exit = fadeOut()) { DiaryScreen(w, snap) }
        AnimatedVisibility(Ui.settings, enter = slideInVertically { it / 6 } + fadeIn(), exit = fadeOut()) { SettingsScreen(w) }
        AnimatedVisibility(Ui.editor != null, enter = slideInVertically { it / 6 } + fadeIn(), exit = fadeOut()) { Ui.editor?.let { Editor(it) } }

        Ui.postcard?.let { PostcardSheet(it, w, snap) }

        Ui.message?.let { m ->
            LaunchedEffect(m) { delay(3500); if (Ui.message == m) Ui.message = null }
            Box(Modifier.fillMaxSize().navigationBarsPadding().padding(bottom = 84.dp, start = 18.dp, end = 18.dp), contentAlignment = Alignment.BottomCenter) {
                Text(m, Modifier.background(Ink.ink, RoundedCornerShape(6.dp)).clickable { Ui.message = null }.padding(horizontal = 16.dp, vertical = 12.dp),
                    style = Type.body.copy(color = Ink.paper, fontSize = 15.sp, lineHeight = 21.sp))
            }
        }
    }

    BackHandler(Ui.stage != null || Ui.diary || Ui.settings || Ui.editor != null || Ui.tab != Tab.PATH) {
        when {
            Ui.stage != null -> Ui.stage = null
            Ui.editor != null -> Ui.editor = null
            Ui.diary -> Ui.diary = false
            Ui.settings -> Ui.settings = false
            else -> Ui.tab = Tab.PATH
        }
    }
}

/**
 * Three tabs as painted things lying on the evening table: boots for the road, a stack of books for the shelf,
 * the reader's card for the ticket. The chosen one is lit by the lamp, the others rest in the dusk.
 */
@Composable
private fun Tabs(modifier: Modifier, clear: Boolean) {
    val ctx = LocalContext.current
    val tabs = listOf(
        Triple(Tab.PATH, "tab_path", tr("В пути", "On the way")),
        Triple(Tab.SHELF, "tab_shelf", tr("Полка", "Shelf")),
        Triple(Tab.TICKET, "tab_ticket", tr("Билет", "Ticket")),
    )
    val dim = remember { androidx.compose.ui.graphics.ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix().apply { setToSaturation(0.25f) }) }
    Column(
        modifier.fillMaxWidth().background(
            androidx.compose.ui.graphics.Brush.verticalGradient(
                if (clear) listOf(androidx.compose.ui.graphics.Color.Transparent, Ink.veil.copy(alpha = 0.85f))
                else listOf(Ink.paper.copy(alpha = 0f), Ink.veil, Ink.veil),
            ),
        ).navigationBarsPadding(),
    ) {
        Row(Modifier.fillMaxWidth().height(TABS_H)) {
            for ((tab, art, label) in tabs) {
                val on = Ui.tab == tab
                val img = remember(art) { app.pagewalker.ui.kit.Art.get(ctx, art) }
                Column(
                    Modifier.weight(1f).fillMaxSize().semantics { selected = on }
                        .clickable(role = Role.Tab, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) { Ui.reset(); Ui.tab = tab },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                ) {
                    Box(Modifier.size(46.dp, 38.dp), contentAlignment = Alignment.Center) {
                        if (on) Box(Modifier.size(58.dp, 44.dp).background(
                            androidx.compose.ui.graphics.Brush.radialGradient(listOf(Ink.ribbon.copy(alpha = 0.38f), androidx.compose.ui.graphics.Color.Transparent)),
                        ))
                        if (img != null) androidx.compose.foundation.Image(img, null, Modifier.size(if (on) 36.dp else 32.dp),
                            alpha = if (on) 1f else 0.55f, colorFilter = if (on) null else dim)
                    }
                    Text(label, style = Type.small.copy(color = if (on) Ink.ribbon else Ink.ink.copy(alpha = 0.55f), fontSize = 12.sp, lineHeight = 14.sp))
                }
            }
        }
    }
}
