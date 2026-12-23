package app.pagewalker.ui

import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.wrapContentSize
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.size
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pagewalker.app
import app.pagewalker.domain.Engine
import app.pagewalker.domain.Origin
import app.pagewalker.domain.RunState
import app.pagewalker.domain.Snapshot
import app.pagewalker.domain.World
import app.pagewalker.domain.dist
import app.pagewalker.domain.distU
import app.pagewalker.domain.stampDate
import app.pagewalker.domain.tr
import app.pagewalker.domain.unit
import app.pagewalker.domain.percent
import app.pagewalker.ui.kit.BookCover
import app.pagewalker.ui.kit.Caption
import app.pagewalker.ui.kit.Figure
import app.pagewalker.ui.kit.Gap
import app.pagewalker.ui.kit.Ink
import app.pagewalker.ui.kit.MainButton
import app.pagewalker.ui.kit.QuietButton
import app.pagewalker.ui.kit.Stamp
import app.pagewalker.ui.kit.Still
import app.pagewalker.ui.kit.Type
import app.pagewalker.ui.kit.TextAction
import app.pagewalker.ui.kit.PaperSheet
import androidx.compose.foundation.layout.navigationBarsPadding
import kotlinx.coroutines.delay

/** «В пути»: the route in hand on its endpaper, today's numbers, and the one thing to do next. */
@Composable
fun PathScreen(w: World, snap: Snapshot) {
    val run = w.inHand
    val s = snap.of(run?.id)
    when {
        s == null -> Choose(w, snap)
        else -> OnTheWay(w, snap, s)
    }
}

@Composable
private fun OnTheWay(w: World, snap: Snapshot, s: RunState) {
    val ctx = LocalContext.current
    val store = ctx.app.store
    val r = s.route
    val opened = (w.opened[s.run.id] ?: 0)
    val now = System.currentTimeMillis()
    val heroAt = remember(s, now / 60_000) { Engine.hero(s, now) }
    val hero = heroAt?.km

    // «while you were away»: what was walked since the walker last looked
    var away by remember { mutableStateOf<Double?>(null) }
    LaunchedEffect(s.run.id, Ui.resumes) {
        val seen = w.seenKm[s.run.id]
        val d = if (seen == null) 0.0 else s.km - seen
        store.seen(s.run.id, s.km)
        if (d >= 0.05 && !Still.on) { away = d; delay(7000); away = null }
    }
    // a route just walked to the end while the app was away, and the queue moved on (#20): its last pages are still
    // to read – they open first, and a ribbon keeps them in reach until they are read
    val behind = remember(w, snap) { unreadBehind(w, snap) }
    // the start page opens by itself the first time
    LaunchedEffect(s.run.id) {
        if (Still.on) return@LaunchedEffect
        if (behind != null) Ui.stage = behind.run.id to (w.opened[behind.run.id] ?: 0)
        else if (opened == 0) Ui.stage = s.run.id to 0
    }

    val hour = remember(now / 600_000) { Hour.now() }
    val stats = remember(w) { app.pagewalker.domain.Stats.of(w, store.today()) }
    Scene(r, placeImage(r, s.current), Modifier.fillMaxSize(), hour) {
        // what is in hand, small at the top
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 8.dp, top = 6.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f).clickable { Ui.book = r.id }.padding(vertical = 4.dp)) {
                Caption(r.kind.one + " · " + r.grade.label + if (s.scale > 1) " · " + edition(s.scale) else "", color = Ink.ink.copy(alpha = 0.75f))
                Text(r.title.text, style = Type.head.copy(fontSize = 19.sp, lineHeight = 23.sp, shadow = SHADOW), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            // the map and the streak: lit pills, easy to find over the painting
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                app.pagewalker.ui.kit.Pill(tr("Карта", "Map"), glyph = app.pagewalker.ui.kit.Glyph.MAP) { Ui.map = s.run.id }
                val lamp = remember { app.pagewalker.ui.kit.Art.get(ctx, if (stats.todayCounts) "lamp_on" else "lamp_off") }
                app.pagewalker.ui.kit.Pill("${stats.streak} " + app.pagewalker.domain.daysWord(stats.streak), picture = lamp, color = if (stats.streak > 0) Ink.ribbon else Ink.ink) { Ui.diary = true }
            }
        }
        app.pagewalker.ui.kit.Hint("path", tr("Это ваш путь. Каждый шаг с телефоном в кармане ведёт вас по маршруту. Дойдёте до этапа – откроется новая страница книги.",
            "This is your road. Every step with the phone in your pocket walks the route. Reach a stage and a new page of the book opens."),
            Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 104.dp, start = 16.dp, end = 16.dp))
        away?.let { d ->
            Text(
                tr("Пока вас не было: +${distU(d)}", "While you were away: +${distU(d)}"),
                Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 86.dp).background(Ink.veil.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
                    .border(1.dp, Ink.ribbon.copy(alpha = 0.5f), RoundedCornerShape(18.dp)).clickable { away = null }.padding(horizontal = 16.dp, vertical = 8.dp),
                style = Type.body.copy(color = Ink.ink, fontSize = 15.sp),
            )
        }

        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(bottom = TABS_H).padding(horizontal = 20.dp)) {
            if (s.finished) Caption(tr("Маршрут пройден ${stampDate(s.finishedAt!!)}", "Walked to the end on ${stampDate(s.finishedAt!!)}"), color = Ink.ribbon)
            else Caption(tr("Этап ${s.current} из ${r.stages.size - 1}", "Stage ${s.current} of ${r.stages.size - 1}"), color = Ink.ribbon)
            Text(r.stages[s.current].title.text, style = Type.title.copy(fontSize = 32.sp, lineHeight = 37.sp, shadow = SHADOW), maxLines = 2, overflow = TextOverflow.Ellipsis)
            // the hero's shadow, in words
            heroAt?.let { ha ->
                val hk = ha.km
                val who = r.hero.text.ifBlank { tr("Герой", "The hero") }
                val d = hk - s.km
                val line = when {
                    s.finished -> null
                    ha.waits != null && d > 0.05 -> tr("$who ждёт вас у этапа «${r.stages[ha.waits].title.text}» – ещё ${distU(d)}", "$who is waiting for you at “${r.stages[ha.waits].title.text}”, ${distU(d)} on")
                    hk >= s.total -> tr("$who уже у цели. Догоняйте!", "$who is already there. Catch up!")
                    d > 0.05 -> tr("$who впереди на ${distU(d)}", "$who is ${distU(d)} ahead")
                    d < -0.05 -> tr("Вы обгоняете: $who позади на ${distU(-d)}", "You are ahead: $who is ${distU(-d)} behind")
                    else -> tr("Вы идёте вровень: $who рядом", "You are level with $who")
                }
                if (line != null) Text(line, Modifier.padding(top = 2.dp), style = Type.small.copy(color = Ink.ink.copy(alpha = 0.8f)))
            }
            Trail(s, hero, Modifier.fillMaxWidth().height(40.dp).padding(top = 6.dp).clickable { Ui.formular = s.run.id })
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Figure(app.pagewalker.domain.num(stats.todaySteps), tr("шагов сегодня", "steps today"), Modifier.weight(1f))
                if (!s.finished) {
                    val n = s.next!!
                    Figure(dist(s.toNext, app.pagewalker.domain.Round.UP), tr("${unit()} до этапа «${r.stages[n].title.text}»", "${unit()} to “${r.stages[n].title.text}”"), Modifier.weight(1.4f), color = Ink.ribbon)
                }
                Figure(dist(s.km, app.pagewalker.domain.Round.DOWN), tr("из ${distU(s.total)} · ${percent(s)}", "of ${distU(s.total)} · ${percent(s)}"), Modifier.weight(1f))
            }
            // what comes next by itself (#16)
            val queued = w.queue.mapNotNull { q -> ctx.app.library[q.route] }
            if (queued.isNotEmpty()) Text(
                tr("Следом: «${queued.first().title.text}»", "Next: “${queued.first().title.text}”") + if (queued.size > 1) tr(" и ещё ${queued.size - 1}", " and ${queued.size - 1} more") else "",
                Modifier.padding(top = 6.dp).clickable { Ui.queue = true }, style = Type.small.copy(color = Ink.ink.copy(alpha = 0.8f)), maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            behind?.let { b ->
                val n = b.reached - (w.opened[b.run.id] ?: 0)
                Text(
                    tr("«${b.route.title.text}» пройден ${stampDate(b.finishedAt!!)} – не прочитано страниц: $n", "“${b.route.title.text}” walked ${stampDate(b.finishedAt!!)} – $n pages unread"),
                    Modifier.padding(top = 8.dp).fillMaxWidth().background(Ink.veil.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                        .border(1.dp, Ink.ribbon.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                        .clickable { Ui.stage = b.run.id to (w.opened[b.run.id] ?: 0) }.padding(horizontal = 14.dp, vertical = 8.dp),
                    style = Type.small.copy(color = Ink.ink), maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
            Gap(12.dp)
            val unread = (opened until s.reached).firstOrNull()
            when {
                unread != null -> MainButton(
                    if (unread == 0) tr("Открыть первую страницу", "Open the first page") else tr("Открыть этап «${r.stages[unread].title.text}»", "Open “${r.stages[unread].title.text}”"),
                    Modifier.fillMaxWidth(),
                ) { Ui.stage = s.run.id to unread }
                s.finished -> MainButton(tr("Выбрать следующий маршрут", "Choose the next route"), Modifier.fillMaxWidth()) { Ui.tab = Tab.SHELF }
                else -> QuietButton(tr("Перечитать «${r.stages[s.current].title.text}»", "Read “${r.stages[s.current].title.text}” again"), Modifier.fillMaxWidth()) { Ui.stage = s.run.id to s.current }
            }
            Gap(10.dp)
        }
        if (s.finished) Stamp(tr("ПРОЙДЕН", "WALKED"), stampDate(s.finishedAt!!), Modifier.align(Alignment.CenterEnd).padding(20.dp), size = 92.dp)
    }
}

/** The queue (#16): routes that start by themselves, one after another; drag one by its handle (#22), move it up or take it out. */
@Composable
fun QueueSheet(w: World, routes: Map<String, app.pagewalker.domain.Route>, snap: app.pagewalker.domain.Snapshot) {
    val store = LocalContext.current.app.store
    PaperSheet({ Ui.queue = false }) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 18.dp)) {
            Text(tr("Очередь", "Queue"), style = Type.head)
            Text(tr("Как только вы дойдёте до конца маршрута, следующий начнётся сам – шаги после финиша пойдут уже по нему. Добавить маршрут: «В очередь» в его карточке на полке.",
                "When you walk a route to the end, the next one starts by itself – the steps after the finish already go to it. To add a route, tap «Queue it» on its card on the shelf."), style = Type.small)
            Gap(10.dp)
            val list = w.queue.filter { it.route in routes }
            if (list.isEmpty()) Text(tr("Пока пусто.", "Empty for now."), style = Type.body)
            if (list.size > 1) Text(tr("Чтобы поменять порядок, потяните за полоски слева.", "To change the order, drag by the lines on the left."), Modifier.padding(bottom = 4.dp), style = Type.small.copy(color = Ink.ribbon))
            // the order under the finger; the store learns it when the row is let go
            var order by remember(list) { mutableStateOf(list) }
            var held by remember(list) { mutableStateOf<String?>(null) }
            var shift by remember(list) { mutableFloatStateOf(0f) }
            val heights = remember { HashMap<String, Int>() }
            fun drag(dy: Float) {
                shift += dy
                while (true) {
                    val i = order.indexOfFirst { it.route == held }
                    val below = order.getOrNull(i + 1)?.let { heights[it.route] }
                    val above = order.getOrNull(i - 1)?.let { heights[it.route] }
                    val to = if (i >= 0 && below != null && shift > below / 2f) i + 1 else if (i > 0 && above != null && -shift > above / 2f) i - 1 else break
                    shift += if (to > i) -below!!.toFloat() else above!!.toFloat()
                    order = order.toMutableList().apply { add(to, removeAt(i)) }
                }
            }
            order.forEachIndexed { i, q -> androidx.compose.runtime.key(q.route) {
                val r = routes.getValue(q.route)
                Row(Modifier.fillMaxWidth().zIndex(if (held == q.route) 1f else 0f).offset { IntOffset(0, if (held == q.route) shift.roundToInt() else 0) }
                    .onSizeChanged { heights[q.route] = it.height }
                    .background(if (held == q.route) Ink.paperDeep else androidx.compose.ui.graphics.Color.Transparent, RoundedCornerShape(10.dp)).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (list.size > 1) Box(Modifier.size(44.dp, 48.dp).semantics { contentDescription = tr("Перетащить «${r.title.text}»", "Drag “${r.title.text}”") }.pointerInput(list) {
                        detectVerticalDragGestures(
                            onDragStart = { held = q.route; shift = 0f },
                            onDragEnd = { val ids = order.map { it.route }; held = null; shift = 0f; store.queueOrder(ids) },
                            onDragCancel = { held = null; shift = 0f; order = list },
                        ) { c, dy -> c.consume(); drag(dy) }
                    }, contentAlignment = Alignment.CenterStart) { app.pagewalker.ui.kit.Icon(app.pagewalker.ui.kit.Glyph.GRIP, color = Ink.inkSoft) }
                    Text("${i + 1}.", style = Type.body.copy(color = Ink.ribbon), modifier = Modifier.width(28.dp))
                    Column(Modifier.weight(1f)) {
                        Text(r.title.text, style = Type.body, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Caption(distU(r.km / q.scale) + " · ≈ ${snap.daysFor(r.km / q.scale)} " + app.pagewalker.domain.daysWord(snap.daysFor(r.km / q.scale)))
                    }
                    if (i > 0) Text("↑", Modifier.size(44.dp, 48.dp).semantics { contentDescription = tr("Поднять «${r.title.text}»", "Move “${r.title.text}” up") }.clickable(role = Role.Button) { store.queueUp(q.route) }.wrapContentSize(),
                        style = Type.head.copy(color = Ink.ribbon, fontSize = 22.sp))
                    app.pagewalker.ui.kit.TextAction("✕", color = Ink.inkSoft) { store.dequeue(q.route) }
                }
            } }
        }
    }
}

/** The endpaper map of the run, opened from «Карта». */
@Composable
fun MapSheet(s: RunState) {
    val hero = remember(s) { Engine.heroKm(s, System.currentTimeMillis()) }
    PaperSheet({ Ui.map = null }) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 14.dp).padding(bottom = 16.dp)) {
            Text(s.route.title.text, Modifier.padding(horizontal = 6.dp), style = Type.head)
            Text(tr("Пройдено ${app.pagewalker.domain.doneU(s.km)} из ${distU(s.total)}", "${app.pagewalker.domain.doneU(s.km)} of ${distU(s.total)} walked"), Modifier.padding(horizontal = 6.dp), style = Type.small)
            Gap(10.dp)
            // the map as tall as the sheet allows: a sheet taller than the screen never settles and keeps jumping
            val maxH = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp - 260).dp
            // a map of someone's own (#24) keeps its shape: nothing of it is cut off
            val ctx = LocalContext.current
            val ratio by androidx.compose.runtime.produceState(0.5625f, s.route.dir, s.route.map?.image) {
                if (s.route.origin != Origin.BUILTIN) kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    app.pagewalker.data.Pictures.get(ctx.app.library, s.route, s.route.map?.image, 1600)?.let { it.width.toFloat() / it.height }
                }?.let { value = it }
            }
            Box(Modifier.align(Alignment.CenterHorizontally).heightIn(max = maxH).aspectRatio(ratio, matchHeightConstraintsFirst = true)) {
            RoadMap(s, hero, Modifier.fillMaxSize()
                .clip(RoundedCornerShape(10.dp))) { i ->
                if (s.reachedAt[i] != null) { Ui.map = null; Ui.stage = s.run.id to i }
                else Ui.say(tr("Этап «${s.route.stages[i].title.text}»: ещё ${app.pagewalker.domain.leftU(s.stageKm(i) - s.km)}", "“${s.route.stages[i].title.text}”: ${app.pagewalker.domain.leftU(s.stageKm(i) - s.km)} to go"))
            }
            app.pagewalker.ui.kit.Hint("map", tr("Фонари – это этапы. Пройденные горят: нажмите на фонарь, чтобы перечитать страницу. Светлая точка – это вы.",
                "The lanterns are the stages. Reached ones are lit: tap one to read its page again. The bright dot is you."), Modifier.padding(8.dp))
            }
        }
    }
}

/** A soft halo behind words over a painting: dark at dusk, paper-light by day. */
val SHADOW get() = if (Ink.light) androidx.compose.ui.graphics.Shadow(androidx.compose.ui.graphics.Color(0xE6F4EEE2), androidx.compose.ui.geometry.Offset(0f, 1f), 12f)
    else androidx.compose.ui.graphics.Shadow(androidx.compose.ui.graphics.Color(0xCC000000), androidx.compose.ui.geometry.Offset(0f, 2f), 10f)
val TABS_H = 70.dp

/** Nothing in hand: a few books to start with, and the way to the shelf. */
@Composable
private fun Choose(w: World, snap: Snapshot) {
    val ctx = LocalContext.current
    val routes = ctx.app.library.now()
    val done = snap.runs.values.filter { it.finished }.map { it.route.id }.toSet()
    val picks = routes.values.filter { it.origin != Origin.USER && it.id !in done }.sortedBy { it.km }.take(3)
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(bottom = TABS_H).padding(horizontal = 20.dp), verticalArrangement = Arrangement.Center) {
        Text(tr("Куда пойдём?", "Where shall we go?"), style = Type.title)
        Gap(6.dp)
        Text(
            if (w.runs.isEmpty()) tr("Выберите книгу – и ваши шаги пойдут по её дороге.", "Pick a book, and your steps will walk its road.")
            else tr("Сейчас у вас в руках ничего нет. Шаги идут только в общий счёт.", "Nothing is in hand now. Steps only go to your total."),
            style = Type.body,
        )
        Gap(22.dp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            for (r in picks) {
                Column(Modifier.weight(1f).clickable { Ui.book = r.id }) {
                    BookCover(r, Modifier.fillMaxWidth().aspectRatio(0.7f))
                    Gap(6.dp)
                    Text(r.grade.label + " · " + distU(r.km), style = Type.small.copy(fontSize = 13.sp), maxLines = 1)
                    Text(tr("≈ ${snap.daysFor(r.km)} ${app.pagewalker.domain.daysWord(snap.daysFor(r.km))}", "≈ ${snap.daysFor(r.km)} ${app.pagewalker.domain.daysWord(snap.daysFor(r.km))}"),
                        style = Type.small.copy(fontSize = 13.sp, color = Ink.inkFaint))
                }
            }
        }
        Gap(22.dp)
        QuietButton(tr("Все маршруты на полке", "All routes on the shelf"), Modifier.fillMaxWidth()) { Ui.tab = Tab.SHELF }
        Gap(8.dp)
        Text(tr("Сегодня: ${app.pagewalker.domain.num(w.steps(ctx.app.store.today()))} шагов · ${distU(snap.todayKm)}", "Today: ${app.pagewalker.domain.num(w.steps(ctx.app.store.today()))} steps · ${distU(snap.todayKm)}"), Modifier.fillMaxWidth(), style = Type.small.copy(textAlign = TextAlign.Center))
    }
}

fun edition(scale: Int) = when (scale) {
    10 -> tr("сокращённое 1:10", "abridged 1:10")
    100 -> tr("карманное 1:100", "pocket 1:100")
    else -> tr("полное", "complete")
}


/** The latest route walked to the end, other than the one in hand, whose pages are not all read yet (#20). */
fun unreadBehind(w: World, snap: Snapshot, now: Long = System.currentTimeMillis()): RunState? = snap.runs.values
    .filter { it.finished && it.run.id != w.inHand?.id && !it.run.dropped && (w.opened[it.run.id] ?: 0) < it.reached && now - it.finishedAt!! < 7 * 86_400_000L }
    .maxByOrNull { it.finishedAt!! }
