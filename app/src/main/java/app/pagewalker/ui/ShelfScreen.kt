package app.pagewalker.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import app.pagewalker.ui.kit.Hint
import app.pagewalker.ui.kit.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pagewalker.app
import app.pagewalker.data.Catalog
import app.pagewalker.data.Drafts
import app.pagewalker.data.Library
import app.pagewalker.domain.Engine
import app.pagewalker.domain.Kind
import app.pagewalker.domain.Origin
import app.pagewalker.domain.Route
import app.pagewalker.domain.Snapshot
import app.pagewalker.domain.World
import app.pagewalker.domain.daysWord
import app.pagewalker.domain.distU
import app.pagewalker.domain.tr
import app.pagewalker.ui.kit.BookCover
import app.pagewalker.ui.kit.Caption
import app.pagewalker.ui.kit.Gap
import app.pagewalker.ui.kit.Glyph
import app.pagewalker.ui.kit.Icon
import app.pagewalker.ui.kit.Ink
import app.pagewalker.ui.kit.Type
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * «Полка». On top: search, the sections (all / novels / tales / …) and the length filter by the walker's own pace.
 * «Все» shows what is started first, then a row per section with «Все N ›» into it; a section or a search shows
 * every book at once in two columns, so nothing hides off to the side.
 */
@Composable
fun ShelfScreen(w: World, snap: Snapshot) {
    val ctx = LocalContext.current
    val app = ctx.app
    val routes by app.library.routes.collectAsState()
    val entries by app.catalog.entries.collectAsState()
    val allDrafts by app.drafts.all.collectAsState()
    var span by remember { mutableStateOf(Engine.Span.ALL) }
    var kind by remember { mutableStateOf<Kind?>(null) }
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var spans by remember { mutableStateOf(false) }
    var order by remember { mutableStateOf(Order.LENGTH) }
    var orders by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val grid = rememberLazyGridState()

    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val res = withContext(Dispatchers.IO) {
                // a picked file can vanish or refuse to open (a stale recent, a cloud file offline): say so, don't crash
                runCatching { ctx.contentResolver.openInputStream(uri)?.use { app.library.install(it, Origin.USER) } }.getOrNull()
                    ?: Library.Result.Bad(tr("Не удалось прочитать файл.", "Couldn't read the file."))
            }
            when (res) {
                is Library.Result.Ok -> { Ui.say(tr("Маршрут «${res.route.title.text}» на полке.", "“${res.route.title.text}” is on the shelf.")); Ui.book = res.route.id }
                is Library.Result.Bad -> Ui.say(res.why)
            }
        }
    }

    val inHand = w.inHand?.route
    val finished = snap.runs.values.filter { it.finished }.map { it.route.id }.toSet()
    val started = snap.runs.values.filter { !it.finished && !it.run.dropped }.map { it.route.id }.toSet()
    fun fits(r: Route) = span.fits(snap.daysFor(r.km / r.usual))
    val q = query.trim().lowercase()
    fun found(r: Route) = q.isEmpty() || listOf(r.title.ru, r.title.en, r.author.ru, r.author.en, r.about.text).any { it.lowercase().contains(q) }
    val shown = order.sort(routes.values.filter { fits(it) && found(it) })

    val fresh = app.catalog.fresh(entries)
    // new routes still being written (#4); a draft of a route already on the shelf opens from its card
    val drafts = allDrafts.filter { it.id !in routes }
    val kinds = listOf(Kind.NOVEL, Kind.LEGEND, Kind.CHRONICLE, Kind.GUIDE, Kind.GAME, Kind.FILM, Kind.SERIES, Kind.HOMEMADE)
    val flat = kind != null || q.isNotEmpty()
    fun tile(r: Route, m: Modifier) = @Composable { BookTile(r, snap, m, ribbon = r.id == inHand, done = r.id in finished, started = r.id in started, turn = w.queue.filter { it.route in routes }.indexOfFirst { it.route == r.id } + 1) }

    LazyVerticalGrid(
        GridCells.Fixed(2), Modifier.fillMaxSize().statusBarsPadding(), state = grid,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // the header: title and search, sections, length
        item(span = { GridItemSpan(maxLineSpan) }, key = "head") {
            Column {
                Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 6.dp, top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (searching) {
                        val focus = remember { FocusRequester() }
                        LaunchedEffect(Unit) { focus.requestFocus() }
                        BasicTextField(query, { query = it }, Modifier.weight(1f).focusRequester(focus).padding(vertical = 10.dp),
                            singleLine = true, textStyle = Type.head.copy(color = Ink.ink), cursorBrush = SolidColor(Ink.ribbon),
                            decorationBox = { inner ->
                                Box { if (query.isEmpty()) Text(tr("Книга, автор, место…", "Book, author, place…"), style = Type.head.copy(color = Ink.inkFaint)); inner() }
                            })
                        IconButton(Glyph.CLOSE, tr("Закрыть поиск", "Close search")) { searching = false; query = "" }
                    } else {
                        Text(tr("Полка", "Shelf"), Modifier.weight(1f), style = Type.title)
                        // the order of the books, in every row and section (#11)
                        Box {
                            Text(order.label + " ▾", Modifier.clip(RoundedCornerShape(18.dp)).clickable(role = Role.DropdownList) { orders = true }.padding(horizontal = 8.dp, vertical = 8.dp),
                                style = Type.body.copy(fontSize = 15.sp, color = Ink.ribbon))
                            DropdownMenu(orders, { orders = false }, containerColor = Ink.paperDeep) {
                                for (o in Order.entries) DropdownMenuItem(
                                    { Text(o.label, style = Type.body.copy(color = if (o == order) Ink.ribbon else Ink.ink)) },
                                    { order = o; orders = false; scope.launch { grid.scrollToItem(0) } },
                                )
                            }
                        }
                        IconButton(Glyph.SEARCH, tr("Поиск", "Search")) { searching = true }
                    }
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip(tr("Все", "All"), null, kind == null) { kind = null; scope.launch { grid.scrollToItem(0) } }
                    for (k in kinds) {
                        val n = routes.values.count { it.kind == k }
                        if (n == 0 && k != Kind.HOMEMADE) continue
                        Chip(k.shelf, n.takeIf { it > 0 }, kind == k) { kind = k; scope.launch { grid.scrollToItem(0) } }
                    }
                }
                Box(Modifier.padding(horizontal = 12.dp)) {
                    Row(Modifier.clip(RoundedCornerShape(18.dp)).clickable { spans = true }.padding(horizontal = 6.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (span == Engine.Span.ALL) tr("Любой длины", "Any length") else span.label, style = Type.body.copy(fontSize = 15.sp, color = Ink.ribbon))
                        Text(" ▾  ", style = Type.body.copy(fontSize = 13.sp, color = Ink.ribbon))
                        Text(tr("в вашем темпе: ${distU(snap.pace)} в день", "at your pace: ${distU(snap.pace)} a day"), style = Type.small.copy(fontSize = 13.sp))
                    }
                    DropdownMenu(spans, { spans = false }, containerColor = Ink.paperDeep) {
                        for (sp in Engine.Span.entries) DropdownMenuItem(
                            { Text(if (sp == Engine.Span.ALL) tr("Любой длины", "Any length") else sp.label, style = Type.body.copy(color = if (sp == span) Ink.ribbon else Ink.ink)) },
                            { span = sp; spans = false },
                        )
                    }
                }
                Hint("shelf", tr("Здесь все маршруты. Выберите раздел или найдите книгу поиском. Нажмите на обложку, чтобы начать путь.",
                    "All the routes live here. Pick a section or search for a book. Tap a cover to start walking."),
                    Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
            }
        }

        if (flat) {
            // a section or a search: everything at once, in two columns
            val list = shown.filter { kind == null || it.kind == kind }
            if (list.isEmpty() && kind != Kind.HOMEMADE) item(span = { GridItemSpan(maxLineSpan) }, key = "none") {
                Text(tr("Ничего не нашлось. Попробуйте другое слово или длину.", "Nothing found. Try another word or length."),
                    Modifier.padding(horizontal = 18.dp, vertical = 24.dp), style = Type.body.copy(color = Ink.inkSoft))
            }
            itemsIndexed(list, key = { _, r -> r.id }) { i, r ->
                Box(Modifier.padding(start = if (i % 2 == 0) 18.dp else 0.dp, end = if (i % 2 == 1) 18.dp else 0.dp, bottom = 16.dp)) {
                    tile(r, Modifier.fillMaxWidth())()
                }
            }
            if (kind == Kind.HOMEMADE) {
                drafts.forEachIndexed { j, d ->
                    val k = list.size + j
                    item(key = "draft-${d.id}") { Box(Modifier.padding(start = if (k % 2 == 0) 18.dp else 0.dp, end = if (k % 2 == 1) 18.dp else 0.dp, bottom = 16.dp)) { DraftTile(d, Modifier.fillMaxWidth()) } }
                }
                val k = list.size + drafts.size
                item(key = "make") { Box(Modifier.padding(start = if (k % 2 == 0) 18.dp else 0.dp, end = if (k % 2 == 1) 18.dp else 0.dp, bottom = 16.dp)) { MakeTile(Glyph.PLUS, tr("Создать маршрут", "Make a route"), Modifier.fillMaxWidth()) { Ui.editor = "" } } }
                item(key = "file") { Box(Modifier.padding(start = if (k % 2 == 1) 18.dp else 0.dp, end = if (k % 2 == 0) 18.dp else 0.dp, bottom = 16.dp)) { MakeTile(Glyph.FILE, tr("Открыть файл .pagewalk", "Open a .pagewalk file"), Modifier.fillMaxWidth()) { open.launch(arrayOf("*/*")) } } }
            }
        } else {
            // everything: what's started first, then a row per section
            val going = shown.filter { it.id == inHand || it.id in started }.sortedByDescending { it.id == inHand }
            if (going.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }, key = "going") {
                Column {
                    ShelfTitle(tr("Продолжить", "Carry on"), null) {}
                    TileRow(going) { r, m -> tile(r, m)() }
                }
            }
            if (fresh.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }, key = "fresh") {
                Column {
                    ShelfTitle(tr("Новые поступления", "New arrivals"), null) {}
                    LazyRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        items(fresh, key = { it.id }) { e -> EntryTile(e) }
                    }
                }
            }
            for (k in kinds) {
                val list = shown.filter { it.kind == k }
                if (list.isEmpty() && k != Kind.HOMEMADE) continue
                item(span = { GridItemSpan(maxLineSpan) }, key = "shelf-${k.id}") {
                    Column {
                        ShelfTitle(k.shelf, if (list.size > 2) list.size else null) { kind = k; scope.launch { grid.scrollToItem(0) } }
                        // a new order starts each row from its beginning
                        androidx.compose.runtime.key(order) {
                        LazyRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            items(list, key = { it.id }) { r -> tile(r, Modifier.width(TILE_W))() }
                            if (k == Kind.HOMEMADE) {
                                items(drafts, key = { "draft-" + it.id }) { d -> DraftTile(d, Modifier.width(TILE_W)) }
                                item { MakeTile(Glyph.PLUS, tr("Создать маршрут", "Make a route"), Modifier.width(TILE_W)) { Ui.editor = "" } }
                                item { MakeTile(Glyph.FILE, tr("Открыть файл .pagewalk", "Open a .pagewalk file"), Modifier.width(TILE_W)) { open.launch(arrayOf("*/*")) } }
                            }
                        }
                        }
                    }
                }
            }
        }
    }
}

/** How the books stand on the shelf. */
private enum class Order {
    LENGTH, TITLE, NEW;

    val label: String get() = when (this) {
        LENGTH -> tr("По длине", "By length")
        TITLE -> tr("По алфавиту", "A to Z")
        NEW -> tr("Сначала новые", "Newest first")
    }

    fun sort(list: List<Route>): List<Route> = when (this) {
        LENGTH -> list.sortedBy { it.km }
        TITLE -> {
            val c = java.text.Collator.getInstance(java.util.Locale(if (app.pagewalker.domain.Lang.ru) "ru" else "en"))
            list.sortedWith { a, b -> c.compare(a.title.text.trimStart('«', '"', '“'), b.title.text.trimStart('«', '"', '“')) }
        }
        NEW -> list.sortedWith(compareByDescending<Route> { it.added }.thenBy { it.km })
    }
}

/** A plain row of tiles (used for «Продолжить»). */
@Composable
private fun TileRow(list: List<Route>, tile: @Composable (Route, Modifier) -> Unit) {
    LazyRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        items(list, key = { it.id }) { r -> tile(r, Modifier.width(TILE_W)) }
    }
}

@Composable
private fun Chip(text: String, count: Int?, on: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(18.dp)).background(if (on) Ink.ink else Color.Transparent)
            .border(1.dp, if (on) Ink.ink else Ink.paperEdge, RoundedCornerShape(18.dp))
            .semantics { selected = on }.clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = Type.body.copy(fontSize = 15.sp, color = if (on) Ink.paper else Ink.ink))
        if (count != null) Text(" $count", style = Type.body.copy(fontSize = 13.sp, color = if (on) Ink.paper.copy(alpha = 0.6f) else Ink.inkFaint))
    }
}

/** A section's name, and «Все N ›» into it when the row runs past the screen. */
@Composable
private fun ShelfTitle(t: String, all: Int?, open: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp, top = 14.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Caption(t, Modifier.weight(1f))
        if (all != null) Text(tr("Все $all ›", "All $all ›"), Modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = open).padding(horizontal = 10.dp, vertical = 6.dp),
            style = Type.body.copy(fontSize = 15.sp, color = Ink.ribbon))
    }
}

private val TILE_W = 136.dp
private val TILE_H = 204.dp

@Composable
private fun BookTile(r: Route, snap: Snapshot, modifier: Modifier, ribbon: Boolean, done: Boolean, started: Boolean, turn: Int) {
    val days = snap.daysFor(r.km / r.usual)
    Column(modifier.clickable(role = Role.Button) { Ui.book = r.id }) {
        BookCover(r, Modifier.fillMaxWidth().aspectRatio(TILE_W / TILE_H), ribbon = ribbon || started, done = done, turn = turn)
        Gap(5.dp)
        Text(r.grade.label + " · " + distU(r.km), style = Type.small.copy(fontSize = 12.sp, lineHeight = 15.sp, color = Ink.ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            when {
                ribbon -> tr("в руках", "in hand")
                turn > 0 -> tr("в очереди $turn-м", "no. $turn in the queue")
                started -> tr("с закладкой", "bookmarked")
                done -> tr("пройден", "walked")
                else -> "≈ $days " + daysWord(days)
            },
            style = Type.small.copy(fontSize = 12.sp, lineHeight = 15.sp, color = if (ribbon || started || turn > 0) Ink.ribbon else Ink.inkFaint),
        )
    }
}

@Composable
private fun EntryTile(e: Catalog.Entry) {
    Column(Modifier.width(TILE_W).clickable(role = Role.Button) { Ui.entry = e.id }) {
        Box(Modifier.size(TILE_W, TILE_H).clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp)).background(Ink.cloth(e.kind)).padding(8.dp), contentAlignment = Alignment.Center) {
            Text(e.title.text, style = Type.head.copy(color = Ink.ink, fontSize = 15.sp, lineHeight = 17.sp, textAlign = TextAlign.Center), maxLines = 5)
        }
        Gap(5.dp)
        Text(distU(e.km), style = Type.small.copy(fontSize = 12.sp, color = Ink.ink))
        Text(tr("скачать", "download"), style = Type.small.copy(fontSize = 12.sp, color = Ink.ribbon))
    }
}

/** A route still being written: its name in pencil, and back to the editor on a tap. */
@Composable
private fun DraftTile(d: Drafts.Doc, modifier: Modifier) {
    Column(modifier.clickable(role = Role.Button) { Ui.editor = d.id }) {
        Box(Modifier.fillMaxWidth().aspectRatio(TILE_W / TILE_H).clip(RoundedCornerShape(4.dp)).background(Ink.paperDeep).border(1.5.dp, Ink.paperEdge, RoundedCornerShape(4.dp)).padding(10.dp), contentAlignment = Alignment.Center) {
            Text(d.title.ifBlank { tr("Без названия", "Untitled") }, style = Type.head.copy(color = Ink.inkSoft, fontSize = 15.sp, lineHeight = 18.sp, textAlign = TextAlign.Center), maxLines = 5, overflow = TextOverflow.Ellipsis)
        }
        Gap(5.dp)
        Text(tr("черновик", "draft"), style = Type.small.copy(fontSize = 12.sp, lineHeight = 15.sp, color = Ink.ribbon))
        val n = (d.stages.size - 1).coerceAtLeast(0)
        Text("$n " + app.pagewalker.domain.stagesWord(n), style = Type.small.copy(fontSize = 12.sp, lineHeight = 15.sp, color = Ink.inkFaint))
    }
}

@Composable
private fun MakeTile(g: Glyph, label: String, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.clickable(role = Role.Button, onClick = onClick)) {
        Box(Modifier.fillMaxWidth().aspectRatio(TILE_W / TILE_H).clip(RoundedCornerShape(4.dp)).border(1.5.dp, Ink.paperEdge, RoundedCornerShape(4.dp)).padding(8.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(g, color = Ink.inkSoft)
                Gap(8.dp)
                Text(label, style = Type.small.copy(fontSize = 13.sp, lineHeight = 16.sp, textAlign = TextAlign.Center))
            }
        }
    }
}
