package app.pagewalker.ui

import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import app.pagewalker.ui.kit.Hint
import app.pagewalker.ui.kit.Glyph
import app.pagewalker.ui.kit.IconButton
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pagewalker.app
import app.pagewalker.data.Library
import app.pagewalker.domain.Engine
import app.pagewalker.domain.Origin
import app.pagewalker.domain.Route
import app.pagewalker.domain.RunState
import app.pagewalker.domain.Snapshot
import app.pagewalker.domain.World
import app.pagewalker.domain.daysWord
import app.pagewalker.domain.distU
import app.pagewalker.domain.doneU
import app.pagewalker.domain.stagesWord
import app.pagewalker.domain.stampDate
import app.pagewalker.domain.tr
import app.pagewalker.share.Postcard
import app.pagewalker.ui.kit.BookCover
import app.pagewalker.ui.kit.Caption
import app.pagewalker.ui.kit.Gap
import app.pagewalker.ui.kit.Ink
import app.pagewalker.ui.kit.MainButton
import app.pagewalker.ui.kit.PaperSheet
import app.pagewalker.ui.kit.QuietButton
import app.pagewalker.ui.kit.Rule
import app.pagewalker.ui.kit.TextAction
import app.pagewalker.ui.kit.Type
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** A route's card: what it is, how long it takes, and the one button that fits where the walker is with it. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun BookSheet(r: Route, w: World, snap: Snapshot) {
    val ctx = LocalContext.current
    val app = ctx.app
    val store = app.store
    val runs = snap.runs.values.filter { it.route.id == r.id }
    val finished = snap.runs.values.filter { it.finished }.map { it.run.id }.toSet()
    val open = runs.lastOrNull { !it.finished && !it.run.dropped }
    val walked = runs.filter { it.finished }
    val inHand = w.inHand?.let { snap.of(it.id) }
    val holding = inHand?.route?.id == r.id && inHand.finished.not()
    var scale by remember(r.id) { mutableIntStateOf(open?.scale ?: r.usual) }
    var confirm by remember { mutableStateOf(false) }
    var delete by remember { mutableStateOf(false) }
    // the .pagewalk file into a folder of one's choice (#23)
    val keep = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) app.scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching { ctx.contentResolver.openOutputStream(uri, "wt")!!.use { out -> app.library.export(r).inputStream().use { it.copyTo(out) } } }
                    .onFailure { runCatching { android.provider.DocumentsContract.deleteDocument(ctx.contentResolver, uri) } }.isSuccess
            }
            Ui.book = null
            Ui.say(if (ok) tr("Файл маршрута сохранён.", "The route's file is saved.") else tr("Не получилось сохранить файл.", "Couldn't save the file."))
        }
    }

    fun go(restart: Boolean) {
        if (restart) store.restart(r.id, scale, finished) else store.take(r.id, scale, finished)
        Ui.book = null
        Ui.tab = Tab.PATH
    }

    PaperSheet({ Ui.book = null }) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 18.dp)) {
            Row {
                BookCover(r, Modifier.size(96.dp, 138.dp))
                Column(Modifier.padding(start = 16.dp).weight(1f)) {
                    Caption(r.kind.one + " · " + r.grade.label)
                    Text(r.title.text, style = Type.head, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    if (!r.author.isBlank) Text(r.author.text, style = Type.small, maxLines = 2)
                    Gap(8.dp)
                    val km = r.km / scale
                    val days = snap.daysFor(km)
                    Text(distU(km) + " · ≈ $days " + daysWord(days), style = Type.body.copy(fontSize = 16.sp, lineHeight = 20.sp, color = Ink.ribbon))
                }
                IconButton(Glyph.SHARE, tr("Поделиться маршрутом", "Share the route"), Modifier.offset(x = 10.dp, y = (-6).dp)) {
                    app.scope.launch {
                        val f = withContext(Dispatchers.IO) { runCatching { app.library.export(r) }.getOrNull() }
                        if (f != null) Postcard.send(ctx, f, "application/octet-stream", tr("Маршрут «${r.title.text}» для «Книгоходцев»", "Route “${r.title.text}” for Pagewalker"))
                    }
                }
            }
            if (!r.about.isBlank) {
                Gap(14.dp)
                // a long description folds to six lines; a tap opens it whole, and the sheet scrolls (#9)
                var more by remember(r.id) { mutableStateOf(false) }
                var cut by remember(r.id) { mutableStateOf(false) }
                Text(r.about.text, Modifier.clickable(enabled = cut || more, role = Role.Button) { more = !more },
                    style = Type.body.copy(fontSize = 16.sp, lineHeight = 23.sp), maxLines = if (more) Int.MAX_VALUE else 6, overflow = TextOverflow.Ellipsis,
                    onTextLayout = { if (!more) cut = it.hasVisualOverflow })
                if (cut || more) TextAction(if (more) tr("Свернуть", "Less") else tr("Читать дальше", "Read more"), Modifier.offset(x = (-6).dp), color = Ink.ribbon) { more = !more }
            }
            Engine.heroDays(r)?.let { d ->
                val who = r.hero.text.ifBlank { tr("Герой", "The hero") }
                val time = if (d < 1) tr("${(d * 24).roundToInt().coerceAtLeast(1)} ч", "${(d * 24).roundToInt().coerceAtLeast(1)} h")
                else "${fmt(d)} ${daysWord(d.roundToInt())}"
                Gap(8.dp)
                Text(tr("$who: $time в пути. Тень героя пойдёт по карте рядом с вами, а уйдя вперёд, подождёт на ближайшей остановке.", "$who: $time on the road. The hero's shadow walks the map beside you and, if it gets ahead, waits at the next stop."), style = Type.small)
            }

            if (r.editions.size > 1 && open == null) {
                Gap(14.dp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (e in r.editions) {
                        val on = e == scale
                        Text(edition(e).replaceFirstChar { it.uppercase() } + " · " + distU(r.km / e),
                            Modifier.clip(RoundedCornerShape(18.dp)).background(if (on) Ink.ink else Color.Transparent)
                                .border(1.dp, if (on) Ink.ink else Ink.paperEdge, RoundedCornerShape(18.dp))
                                .clickable(role = Role.RadioButton) { scale = e }.padding(horizontal = 12.dp, vertical = 7.dp),
                            style = Type.body.copy(fontSize = 14.sp, color = if (on) Ink.paper else Ink.ink))
                    }
                }
            }

            Gap(14.dp)
            Hint("book", tr("Нажмите «Начать» – и ваши шаги пойдут по этому маршруту. Его всегда можно отложить: закладка сохранится.",
                "Tap «Start» and your steps will walk this route. You can always put it aside: the bookmark stays."))
            Gap(14.dp)
            when {
                holding -> {
                    MainButton(tr("Продолжить путь", "Keep walking"), Modifier.fillMaxWidth()) { Ui.book = null; Ui.tab = Tab.PATH }
                    Gap(8.dp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QuietButton(tr("Отложить", "Put aside"), Modifier.weight(1f)) {
                            store.putAside(); Ui.book = null
                            Ui.say(tr("Отложено с закладкой. Шаги пока идут только в общий счёт.", "Put aside with a bookmark. Steps only go to your total for now."))
                        }
                        QuietButton(tr("Начать заново", "Start again"), Modifier.weight(1f)) { confirm = true }
                    }
                }
                open != null -> {
                    MainButton(tr("Продолжить · пройдено ${doneU(open.km)}", "Carry on · ${doneU(open.km)} walked"), Modifier.fillMaxWidth()) { scale = open.scale; go(false) }
                    Gap(8.dp)
                    QuietButton(tr("Начать заново", "Start again"), Modifier.fillMaxWidth()) { confirm = true }
                }
                walked.isNotEmpty() -> MainButton(tr("Пройти ещё раз", "Walk it again"), Modifier.fillMaxWidth()) { go(false) }
                else -> MainButton(tr("Начать", "Start"), Modifier.fillMaxWidth()) { go(false) }
            }
            // another route is on the way: this one can wait its turn and start by itself when that one is walked (#16)
            val busy = inHand != null && !inHand.finished && !holding
            val place = w.queue.indexOfFirst { it.route == r.id }
            if (busy && place < 0) {
                Gap(8.dp)
                QuietButton(tr("В очередь – начнётся после «${inHand!!.route.title.text}»", "Queue it – starts after “${inHand!!.route.title.text}”"), Modifier.fillMaxWidth()) {
                    store.enqueue(r.id, open?.scale ?: scale); Ui.book = null
                    Ui.say(tr("В очереди ${w.queue.size + 1}-м. Начнётся сам, как только дойдёте до конца нынешнего, – лишние шаги не пропадут.",
                        "Number ${w.queue.size + 1} in the queue. It starts by itself once you finish the current one – no steps are lost."))
                }
            } else if (place >= 0) {
                Gap(8.dp)
                Caption(tr("В очереди ${place + 1}-м", "Number ${place + 1} in the queue"), color = Ink.ribbon)
                Row {
                    if (w.queue.size > 1) TextAction(tr("Открыть очередь", "Open the queue")) { Ui.book = null; Ui.queue = true }
                    TextAction(tr("Убрать из очереди", "Take out of the queue"), color = Ink.inkSoft) { store.dequeue(r.id) }
                }
            }

            // the quiet things, in one line at the foot
            val last = runs.lastOrNull()
            Gap(6.dp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (last != null) TextAction(tr("Формуляр", "Formular"), color = Ink.inkSoft) { Ui.formular = last.run.id }
                if (r.origin == Origin.USER) TextAction(if (app.drafts[r.id] != null) tr("Изменить · черновик", "Edit · draft") else tr("Изменить", "Edit"), color = Ink.inkSoft) { Ui.book = null; Ui.editor = r.id }
                TextAction(tr("Сохранить файл", "Save the file"), color = Ink.inkSoft) {
                    runCatching { keep.launch(fileName(r.title.text) + ".pagewalk") }.onFailure { Ui.say(tr("Не получилось сохранить файл.", "Couldn't save the file.")) }
                }
                if (r.origin != Origin.BUILTIN) TextAction(tr("Удалить", "Delete"), color = Ink.inkSoft) { delete = true }
            }
        }
    }

    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        containerColor = Ink.paper,
        title = { Text(tr("Начать заново?", "Start again?"), style = Type.head) },
        text = { Text(tr("Закладка вернётся на первую страницу. Пройденное останется в формуляре.", "The bookmark goes back to the first page. What you walked stays in the formular."), style = Type.body) },
        confirmButton = { TextAction(tr("Начать заново", "Start again")) { confirm = false; go(true) } },
        dismissButton = { TextAction(tr("Отмена", "Cancel"), color = Ink.inkSoft) { confirm = false } },
    )
    if (delete) AlertDialog(
        onDismissRequest = { delete = false },
        containerColor = Ink.paper,
        title = { Text(tr("Удалить маршрут?", "Delete the route?"), style = Type.head) },
        text = { Text(tr("Маршрут и его формуляры исчезнут с полки.", "The route and its formulars will leave the shelf."), style = Type.body) },
        confirmButton = { TextAction(tr("Удалить", "Delete")) { delete = false; Ui.book = null; store.forget(r.id); app.library.delete(r.id) } },
        dismissButton = { TextAction(tr("Отмена", "Cancel"), color = Ink.inkSoft) { delete = false } },
    )
}

/** A route's title as a file name. */
fun fileName(title: String) = title.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), " ").replace(Regex("\\s+"), " ").trim().trim('.').take(60).trim().ifEmpty { "route" }

private fun fmt(d: Double) = if (d % 1.0 == 0.0) d.toInt().toString() else String.format(java.util.Locale.ROOT, "%.1f", d).replace('.', if (app.pagewalker.domain.Lang.ru) ',' else '.')

/** A catalogue route not on the shelf yet. */
@Composable
fun EntrySheet(id: String) {
    val ctx = LocalContext.current
    val app = ctx.app
    val entries by app.catalog.entries.collectAsState()
    val e = entries.firstOrNull { it.id == id } ?: run { Ui.entry = null; return }
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    PaperSheet({ Ui.entry = null }) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 18.dp)) {
            Caption(e.kind.one + " · " + distU(e.km))
            Text(e.title.text, style = Type.head)
            if (!e.author.isBlank) Text(e.author.text, style = Type.small)
            Gap(16.dp)
            Box {
                MainButton(if (busy) tr("Скачиваю…", "Downloading…") else tr("Скачать на полку", "Download to the shelf"), Modifier.fillMaxWidth()) {
                    if (busy) return@MainButton
                    busy = true
                    scope.launch {
                        when (val res = app.catalog.download(e)) {
                            is Library.Result.Ok -> { Ui.entry = null; Ui.book = res.route.id }
                            is Library.Result.Bad -> Ui.say(res.why)
                        }
                        busy = false
                    }
                }
            }
        }
    }
}
