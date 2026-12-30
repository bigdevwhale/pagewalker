package app.pagewalker.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import app.pagewalker.data.Drafts
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pagewalker.app
import app.pagewalker.data.Library
import app.pagewalker.data.Pictures
import app.pagewalker.domain.Basis
import app.pagewalker.domain.Kind
import app.pagewalker.domain.Origin
import app.pagewalker.domain.Place
import app.pagewalker.domain.Placing
import app.pagewalker.domain.Route
import app.pagewalker.domain.RouteMap
import app.pagewalker.domain.Stage
import app.pagewalker.domain.Txt
import app.pagewalker.domain.distU
import app.pagewalker.domain.tr
import app.pagewalker.ui.kit.Hint
import app.pagewalker.ui.kit.Caption
import app.pagewalker.ui.kit.Gap
import app.pagewalker.ui.kit.Glyph
import app.pagewalker.ui.kit.IconButton
import app.pagewalker.ui.kit.Ink
import app.pagewalker.ui.kit.MainButton
import app.pagewalker.ui.kit.Paper
import app.pagewalker.ui.kit.QuietButton
import app.pagewalker.ui.kit.RoutePic
import app.pagewalker.ui.kit.TextAction
import app.pagewalker.ui.kit.Type
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

/** One stage as it is being written. */
private class Draft(km: String = "", title: String = "", text: String = "", note: String = "", val image: String? = null,
    /** Kept from a route opened from a file: the editor doesn't show them. */
    val cite: String = "", val day: Double? = null, at: app.pagewalker.domain.Pt? = null, bends: List<app.pagewalker.domain.Pt> = emptyList()) {
    var km by mutableStateOf(km)
    var title by mutableStateOf(title)
    var text by mutableStateOf(text)
    var note by mutableStateOf(note)
    var pick by mutableStateOf<Uri?>(null)
    /** Where it stands on the map, and the bends of the road to the next stage (#24). */
    var at by mutableStateOf(at)
    var bends by mutableStateOf(bends)
}

/**
 * Making a route by hand: a title, a few words about it, and the stages – each with its kilometre, a name, a text and
 * a picture from the phone if wanted. It is saved as a homemade book and can be shared as a .pagewalk file.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun Editor(id: String) {
    val ctx = LocalContext.current
    val app = ctx.app
    val drafts = app.drafts
    // a new route gets its id at once, so its draft (#4) can be found again even after the app was closed
    val key = remember { id.ifEmpty { Route.OWN + java.lang.Long.toString(System.currentTimeMillis(), 36) } }
    SideEffect { if (Ui.editor == "") Ui.editor = key }
    val old = app.library[key]?.takeIf { it.origin == Origin.USER }
    val saved = remember { drafts[key] }
    var title by remember { mutableStateOf(saved?.title ?: old?.title?.text.orEmpty()) }
    var author by remember { mutableStateOf(saved?.author ?: old?.author?.text.orEmpty()) }
    var about by remember { mutableStateOf(saved?.about ?: old?.about?.text.orEmpty()) }
    var kind by remember { mutableStateOf(saved?.kind?.let { Kind.of(it) } ?: old?.kind ?: Kind.HOMEMADE) }
    var basis by remember { mutableStateOf(saved?.basis?.let { Basis.of(it) } ?: old?.basis ?: Basis.AUTHOR) }
    var days by remember { mutableStateOf(saved?.days ?: old?.heroDays?.let { fmtKm(it) }.orEmpty()) }
    var cover by remember { mutableStateOf(saved?.cover?.let { Uri.parse(it) }) }
    // the maker's own map (#24): a picked picture, the route's old one, or none
    var mapPick by remember { mutableStateOf(saved?.map?.takeIf { it.isNotEmpty() }?.let { Uri.parse(it) }) }
    var oldMap by remember { mutableStateOf(old?.map?.takeIf { saved == null || saved.map == null }) }
    var placing by remember { mutableStateOf(false) }
    var noteTitle by remember { mutableStateOf(saved?.noteTitle ?: old?.noteTitle?.text.orEmpty()) }
    var bare by remember { mutableStateOf(false) }
    var shorter by remember { mutableStateOf(if (saved != null) saved.shorter else old?.shorter) }
    val stages = remember {
        mutableStateListOf<Draft>().apply {
            when {
                saved != null && saved.stages.isNotEmpty() -> saved.stages.forEach { s -> add(Draft(s.km, s.title, s.text, s.note, s.image, s.cite, s.day,
                    if (s.x != null && s.y != null) s.x to s.y else null, s.bends.chunked(2).filter { it.size == 2 }.map { it[0] to it[1] }).also { it.pick = s.pick?.let(Uri::parse) }) }
                old != null -> Placing.of(old).let { on -> old.stages.forEachIndexed { i, it ->
                    add(Draft(fmtKm(it.km), it.title.text, it.text.text, it.note.text, it.image, it.cite.text, it.day, on[i].at, on[i].bends)) } }
                else -> { add(Draft("0", tr("Начало", "The start"))); add(Draft("", "")) }
            }
        }
    }
    fun doc() = Drafts.Doc(key, title, author, about, kind.id, basis.id, days, cover?.toString(),
        stages.map { Drafts.Stage(it.km, it.title, it.text, it.note, it.image, it.pick?.toString(), it.cite, it.day, it.at?.first, it.at?.second, it.bends.flatMap { b -> listOf(b.first, b.second) }) },
        // "" remembers that the route's own map was taken away
        map = mapPick?.toString() ?: "".takeIf { old?.map != null && oldMap == null }, shorter = shorter, noteTitle = noteTitle)
    fun kmOf(d: Draft) = d.km.replace(',', '.').toDoubleOrNull()
    /** The stages as places on the map; while some kilometres are not written yet, evenly. */
    fun places(): List<Place> = stages.map(::kmOf).let { kms ->
        val good = kms.all { it != null } && kms.zipWithNext().all { (a, b) -> b!! > a!! }
        stages.mapIndexed { i, d -> Place(if (good) kms[i]!! else i.toDouble(), d.at, d.bends) }
    }
    // kept as it is typed; and once more when the editor closes or the app goes to the background
    var dirty by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf(false) }
    var discard by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        snapshotFlow { doc() }.drop(1).collectLatest { d ->
            dirty = true
            delay(400)
            if (!done) withContext(Dispatchers.IO) { drafts.save(d) }
        }
    }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_STOP && dirty && !done) drafts.save(doc()) }
        owner.lifecycle.addObserver(obs)
        onDispose {
            owner.lifecycle.removeObserver(obs)
            if (dirty && !done) {
                drafts.save(doc())
                if (Ui.editor == null) Ui.say(draftSaved(old != null))
            }
        }
    }
    fun keepDraft() {
        drafts.save(doc()); done = true
        Ui.editor = null
        Ui.say(draftSaved(old != null))
    }

    var picking by remember { mutableIntStateOf(-1) }
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val at = picking
        val target = stages.getOrNull(at)
        picking = -1
        // copied into the draft at once: the gallery's link does not outlive the app
        if (uri != null) scope.launch {
            val kept = withContext(Dispatchers.IO) { drafts.keep(ctx, key, uri) } ?: uri
            when (at) {
                -2 -> cover = kept
                // another picture: the old places mean nothing on it, unless it's the same map in another size (#26)
                -3 -> {
                    val was = mapPick; val wasOld = oldMap
                    val same = withContext(Dispatchers.IO) {
                        Pictures.sameShape(was?.let { Pictures.decode(ctx, it, 400) } ?: old?.let { Pictures.get(app.library, it, wasOld?.image, 400) }, Pictures.decode(ctx, kept, 400))
                    }
                    if (!same) {
                        if (stages.any { it.at != null }) Ui.say(tr("Новая карта другой формы, поэтому этапы нужно отметить заново.", "The new map has another shape, so the stages need marking again."))
                        stages.forEach { it.at = null; it.bends = emptyList() }
                    }
                    mapPick = kept; oldMap = null; placing = true
                }
                else -> target?.pick = kept
            }
        }
    }
    fun pick(i: Int) { picking = i; picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }

    fun save(asIs: Boolean = false) {
        val list = stages.map { d ->
            Stage(km = d.km.replace(',', '.').toDoubleOrNull() ?: -1.0, title = Txt.of(d.title.trim()), text = Txt.of(d.text.trim()), note = Txt.of(d.note.trim()), image = d.image, cite = Txt.of(d.cite), day = d.day)
        }
        if (list.any { it.km < 0 }) { Ui.say(tr("У каждого этапа укажите километр.", "Give every stage its kilometre.")); return }
        val on = places()
        val hasMap = mapPick != null || oldMap != null
        if (hasMap && !Placing.ready(on)) { Ui.say(tr("Отметьте на карте хотя бы начало и конец пути.", "Mark at least the start and the end on the map.")); placing = true; return }
        // a picture with nothing marked on it: the road would lie over it as a serpentine, better ask (#26)
        if (hasMap && !asIs && on.none { it.at != null }) { bare = true; return }
        val laid = if (hasMap) Placing.lay(on) else null
        val r = Route(
            id = key,
            kind = kind, title = Txt.of(title.trim()), author = Txt.of(author.trim()), about = Txt.of(about.trim()),
            stages = if (laid == null) list else list.mapIndexed { i, s -> s.copy(pt = laid.second[i]) },
            map = if (hasMap) RouteMap(oldMap?.image, laid?.first.orEmpty()) else null, shorter = shorter, noteTitle = Route.noteTitle(noteTitle, old?.noteTitle ?: Txt.EMPTY),
            hero = old?.hero ?: Txt.EMPTY, by = old?.by.orEmpty(), source = old?.source.orEmpty(), basis = basis, heroDays = days.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 },
            cover = old?.cover, version = (old?.version ?: 0) + 1, added = old?.added?.takeIf { it > 0 } ?: (System.currentTimeMillis() / 86_400_000L), origin = Origin.USER, license = old?.license?.ifBlank { null } ?: "own",
        )
        val pics = stages.withIndex().mapNotNull { (i, d) -> d.pick?.let { i to it } }.toMap()
        when (val res = app.library.saveOwn(r, pics, cover, mapPick)) {
            is Library.Result.Ok -> { done = true; drafts.drop(key); Pictures.clear(); Ui.editor = null; Ui.book = res.route.id; Ui.tab = Tab.SHELF }
            is Library.Result.Bad -> Ui.say(res.why)
        }
    }

    Paper {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(Glyph.BACK, tr("Назад", "Back")) { Ui.editor = null }
                Text(if (old == null) tr("Новый маршрут", "New route") else tr("Изменить маршрут", "Edit route"), Modifier.weight(1f), style = Type.head)
                TextAction(tr("Черновик", "Draft")) { keepDraft() }
            }
            LazyColumn(Modifier.weight(1f).padding(horizontal = 18.dp)) {
                item {
                    Hint("editor", tr("Свой маршрут: название, затем этапы с километрами – от нуля и дальше. Картинки и тексты по желанию. Готовый маршрут можно отправить друзьям файлом.",
                        "Your own route: a title, then stages with their kilometres, starting from zero. Pictures and texts are optional. A finished route can be sent to friends as a file."),
                        Modifier.padding(bottom = 10.dp))
                    Field(title, { title = it }, tr("Название", "Title"))
                    Field(author, { author = it }, tr("Автор или подзаголовок", "Author or subtitle"))
                    Field(about, { about = it }, tr("О чём этот маршрут", "What this route is about"), lines = 3)
                    Gap(10.dp)
                    Caption(tr("Полка", "Shelf"))
                    Gap(6.dp)
                    Chips(listOf(Kind.HOMEMADE, Kind.NOVEL, Kind.GAME, Kind.FILM, Kind.SERIES, Kind.GUIDE, Kind.LEGEND, Kind.CHRONICLE), kind, { it.shelf }) { kind = it }
                    Gap(10.dp)
                    Caption(tr("Откуда километры", "Where the distance comes from"))
                    Gap(6.dp)
                    Chips(Basis.entries.toList(), basis, { it.note }) { basis = it }
                    Field(days, { days = it }, tr("Сколько дней шёл герой (если знаете)", "How many days the hero took (if known)"), number = true)
                    Gap(10.dp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(64.dp, 90.dp).clip(RoundedCornerShape(4.dp)).background(Ink.paperDeep).clickable { pick(-2) }, contentAlignment = Alignment.Center) {
                            when {
                                cover != null -> UriPic(cover!!, Modifier.fillMaxSize())
                                old?.cover != null -> RoutePic(old, old.cover, Modifier.fillMaxSize())
                                else -> Text("+", style = Type.head.copy(color = Ink.inkSoft))
                            }
                        }
                        Text(tr("Обложка – любая картинка из галереи", "Cover – any picture from your gallery"), Modifier.padding(start = 12.dp), style = Type.small)
                    }
                    Gap(16.dp)
                    Caption(tr("Как подписать заметки", "What to call the notes"))
                    Text(tr("Заголовок над заметкой на странице этапа. Можно выбрать или написать свой.", "The heading over the note on a stage's page. Choose one or write your own."), style = Type.small)
                    Gap(6.dp)
                    val usual = Route.noteLabel(key, kind)
                    Chips(Route.NOTE_TITLES.map { it.text }, noteTitle.trim().ifEmpty { usual }, { it }) { noteTitle = if (it == usual) "" else it }
                    Field(noteTitle, { noteTitle = it.take(Route.NOTE_MAX) }, tr("Своё название", "Your own name"))
                    Gap(16.dp)
                    Caption(tr("Этапы", "Stages"))
                    Text(tr("Первый этап – на нулевом километре, последний – конец пути. Километры считаются от начала.",
                        "The first stage is at km 0, the last is the end. Kilometres count from the start."), style = Type.small)
                }
                itemsIndexed(stages) { i, d ->
                    Column(Modifier.padding(vertical = 8.dp).fillMaxWidth().border(1.dp, Ink.paperEdge, RoundedCornerShape(6.dp)).padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(if (i == 0) tr("Начало", "Start") else tr("Этап $i", "Stage $i"), Modifier.weight(1f), style = Type.body.copy(color = Ink.ribbon))
                            if (stages.size > 2) TextAction(tr("Убрать", "Remove"), color = Ink.inkSoft) { stages.removeAt(i) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(Modifier.width(96.dp)) { Field(d.km, { d.km = it }, tr("км", "km"), number = true) }
                            Box(Modifier.weight(1f)) { Field(d.title, { d.title = it }, tr("Название", "Name")) }
                        }
                        Field(d.text, { d.text = it }, tr("Текст или цитата", "Text or quote"), lines = 3)
                        Field(d.note, { d.note = it }, noteTitle.trim().ifEmpty { Route.noteLabel(key, kind) } + tr(" (по желанию)", " (optional)"), lines = 2)
                        Gap(6.dp)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(84.dp, 56.dp).clip(RoundedCornerShape(4.dp)).background(Ink.paperDeep).clickable(role = Role.Button) { pick(i) }, contentAlignment = Alignment.Center) {
                                when {
                                    d.pick != null -> UriPic(d.pick!!, Modifier.fillMaxSize())
                                    d.image != null && old != null -> RoutePic(old, d.image, Modifier.fillMaxSize(), maxSide = 400)
                                    else -> Text("+", style = Type.head.copy(color = Ink.inkSoft))
                                }
                            }
                            Text(tr("Картинка этапа", "Stage picture"), Modifier.padding(start = 10.dp), style = Type.small)
                        }
                    }
                    // a stop thought of later goes in between (#15), its km halfway to the next one
                    if (i < stages.size - 1) Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        TextAction(tr("+ Вставить этап сюда", "+ Insert a stage here"), color = Ink.inkSoft) {
                            val a = stages[i].km.replace(',', '.').toDoubleOrNull()
                            val b = stages[i + 1].km.replace(',', '.').toDoubleOrNull()
                            val mid = if (a != null && b != null) ((a + b) / 2).let { if (it == Math.floor(it)) it.toInt().toString() else "%.1f".format(it).replace('.', ',') } else ""
                            stages.add(i + 1, Draft(km = mid))
                        }
                    }
                }
                item {
                    QuietButton(tr("+ Добавить этап", "+ Add a stage"), Modifier.fillMaxWidth()) { stages.add(Draft()) }
                    Gap(20.dp)
                    Caption(tr("Карта", "Map"))
                    val shown = mapPick != null || oldMap?.image != null
                    Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(84.dp, 84.dp).clip(RoundedCornerShape(4.dp)).background(Ink.paperDeep).clickable(role = Role.Button) { pick(-3) }, contentAlignment = Alignment.Center) {
                            when {
                                mapPick != null -> UriPic(mapPick!!, Modifier.fillMaxSize())
                                old != null && oldMap?.image != null -> RoutePic(old, oldMap!!.image, Modifier.fillMaxSize(), maxSide = 400)
                                else -> Text("+", style = Type.head.copy(color = Ink.inkSoft))
                            }
                        }
                        Column(Modifier.padding(start = 12.dp)) {
                            if (!shown) Text(tr("Любая картинка с картой из галереи. На ней вы отметите этапы, и по ней пойдёт ваша дорога.",
                                "Any picture of a map from your gallery. You mark the stages on it, and your road runs over it."), style = Type.small)
                            else {
                                val n = stages.count { it.at != null }
                                TextAction(if (n == 0) tr("Отметить этапы", "Mark the stages") else tr("Отметить этапы · $n из ${stages.size}", "Mark the stages · $n of ${stages.size}")) { placing = true }
                                TextAction(tr("Убрать карту", "Remove the map"), color = Ink.inkSoft) { mapPick = null; oldMap = null; stages.forEach { it.at = null; it.bends = emptyList() } }
                            }
                        }
                    }
                    Gap(20.dp)
                    val total = stages.lastOrNull()?.let(::kmOf) ?: 0.0
                    val on = shorter ?: Route.SHORTER.takeIf { total > 1500 }.orEmpty()
                    Caption(tr("Издания", "Editions"))
                    Text(tr("Полное издание есть всегда. Длинный путь можно выпустить и короче: те же этапы, но километров в 10 или в 100 раз меньше.",
                        "There is always the complete one. A long route can come out shorter too: the same stages, 10 or 100 times fewer kilometres."), style = Type.small)
                    Gap(8.dp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (e in Route.SHORTER) {
                            val sel = e in on
                            Text(edition(e).replaceFirstChar { it.uppercase() } + if (total > 0) " · " + distU(total / e) else "",
                                Modifier.clip(RoundedCornerShape(18.dp)).background(if (sel) Ink.ink else Color.Transparent)
                                    .border(1.dp, if (sel) Ink.ink else Ink.paperEdge, RoundedCornerShape(18.dp))
                                    .toggleable(sel, role = Role.Checkbox) { shorter = Route.SHORTER.filter { x -> if (x == e) !sel else x in on } }.padding(horizontal = 12.dp, vertical = 7.dp),
                                style = Type.body.copy(fontSize = 14.sp, color = if (sel) Ink.paper else Ink.ink))
                        }
                    }
                    Gap(16.dp)
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        QuietButton(tr("Черновик", "Draft"), Modifier.weight(1f)) { keepDraft() }
                        MainButton(tr("Поставить на полку", "Put on the shelf"), Modifier.weight(1.4f)) { save() }
                    }
                    Text(tr("Черновик сохраняется сам, пока вы пишете: можно спокойно выйти и вернуться. Идти по маршруту можно, когда он поставлен на полку.",
                        "The draft saves itself as you write, so you can leave and come back. The route can be walked once it is put on the shelf."),
                        Modifier.padding(top = 8.dp), style = Type.small)
                    if (saved != null || dirty) TextAction(tr("Удалить черновик", "Delete the draft"), color = Ink.inkSoft) { discard = true }
                    Gap(30.dp)
                }
            }
        }
    }

    if (placing) {
        val pic by produceState<ImageBitmap?>(null, mapPick, oldMap) {
            value = withContext(Dispatchers.IO) { (mapPick?.let { Pictures.decode(ctx, it, 1600) } ?: old?.let { Pictures.get(app.library, it, oldMap?.image, 1600) })?.asImageBitmap() }
        }
        MapPlacer(pic, stages.mapIndexed { i, d -> d.title.ifBlank { if (i == 0) tr("Начало", "Start") else tr("Этап $i", "Stage $i") } }, places(),
            // a moved stage straightens the road on both sides of it: the old bends led elsewhere
            put = { i, p -> stages[i].at = p; stages[i].bends = emptyList(); stages.getOrNull(i - 1)?.bends = emptyList() },
            clear = { stages.forEach { it.at = null; it.bends = emptyList() } }, close = { placing = false })
    }

    if (bare) AlertDialog(
        onDismissRequest = { bare = false },
        containerColor = Ink.paper,
        title = { Text(tr("На карте нет этапов", "No stages on the map"), style = Type.head) },
        text = { Text(tr("Вы ещё не отметили на карте ни одного этапа. Без отметок дорога ляжет поверх неё змейкой, а не по настоящим местам.",
            "You haven't marked any stage on the map yet. Without marks the road lies over it in zigzags, not where the places are."), style = Type.body) },
        confirmButton = { TextAction(tr("Отметить", "Mark them")) { bare = false; placing = true } },
        dismissButton = { TextAction(tr("Оставить так", "Leave it so"), color = Ink.inkSoft) { bare = false; save(asIs = true) } },
    )

    if (discard) AlertDialog(
        onDismissRequest = { discard = false },
        containerColor = Ink.paper,
        title = { Text(tr("Удалить черновик?", "Delete the draft?"), style = Type.head) },
        text = {
            Text(if (old != null) tr("Изменения пропадут, маршрут на полке останется прежним.", "The changes will be lost; the route on the shelf stays as it was.")
                else tr("Всё написанное пропадёт.", "Everything written will be lost."), style = Type.body)
        },
        confirmButton = { TextAction(tr("Удалить", "Delete")) { discard = false; done = true; drafts.drop(key); Ui.editor = null } },
        dismissButton = { TextAction(tr("Отмена", "Cancel"), color = Ink.inkSoft) { discard = false } },
    )
}

private fun draftSaved(editing: Boolean) = if (editing) tr("Черновик сохранён. Вернуться к нему – «Изменить» в карточке маршрута.", "Draft saved. Get back to it with «Edit» on the route's card.")
    else tr("Черновик сохранён: он ждёт на полке, в «Самодельных».", "Draft saved: it waits on the homemade shelf.")

private fun fmtKm(v: Double) = if (v % 1.0 == 0.0) v.toLong().toString() else String.format(Locale.ROOT, "%.2f", v).trimEnd('0').trimEnd('.')

@Composable
private fun Field(value: String, set: (String) -> Unit, label: String, lines: Int = 1, number: Boolean = false) {
    OutlinedTextField(
        value, set, Modifier.fillMaxWidth().padding(top = 6.dp),
        label = { Text(label, style = Type.small) },
        textStyle = Type.body.copy(fontSize = 16.sp),
        singleLine = lines == 1, minLines = lines,
        keyboardOptions = if (number) KeyboardOptions(keyboardType = KeyboardType.Decimal) else KeyboardOptions.Default,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Ink.ink, unfocusedBorderColor = Ink.paperEdge, cursorColor = Ink.ribbon,
            focusedLabelColor = Ink.ink, focusedContainerColor = Ink.ink.copy(alpha = 0.08f), unfocusedContainerColor = Ink.ink.copy(alpha = 0.04f), focusedTextColor = Ink.ink, unfocusedTextColor = Ink.ink, unfocusedLabelColor = Ink.inkSoft,
        ),
    )
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun <T> Chips(all: List<T>, on: T, label: (T) -> String, pick: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (x in all) {
            val sel = x == on
            Text(label(x).replaceFirstChar { it.uppercase() },
                Modifier.clip(RoundedCornerShape(18.dp)).background(if (sel) Ink.ink else Color.Transparent)
                    .border(1.dp, if (sel) Ink.ink else Ink.paperEdge, RoundedCornerShape(18.dp))
                    .clickable(role = Role.RadioButton) { pick(x) }.padding(horizontal = 12.dp, vertical = 7.dp),
                style = Type.body.copy(fontSize = 14.sp, color = if (sel) Ink.paper else Ink.ink))
        }
    }
}

@Composable
private fun UriPic(uri: Uri, modifier: Modifier) {
    val ctx = LocalContext.current
    val img by produceState<ImageBitmap?>(null, uri) { value = withContext(Dispatchers.IO) { Pictures.decode(ctx, uri, 400)?.asImageBitmap() } }
    img?.let { Image(it, null, modifier, contentScale = ContentScale.Crop) }
}
