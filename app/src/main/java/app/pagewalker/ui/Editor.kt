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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import app.pagewalker.domain.Route
import app.pagewalker.domain.Stage
import app.pagewalker.domain.Txt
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
private class Draft(km: String = "", title: String = "", text: String = "", note: String = "", val image: String? = null) {
    var km by mutableStateOf(km)
    var title by mutableStateOf(title)
    var text by mutableStateOf(text)
    var note by mutableStateOf(note)
    var pick by mutableStateOf<Uri?>(null)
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
    val old = app.library[id]?.takeIf { it.origin == Origin.USER }
    var title by remember { mutableStateOf(old?.title?.text.orEmpty()) }
    var author by remember { mutableStateOf(old?.author?.text.orEmpty()) }
    var about by remember { mutableStateOf(old?.about?.text.orEmpty()) }
    var kind by remember { mutableStateOf(old?.kind ?: Kind.HOMEMADE) }
    var basis by remember { mutableStateOf(old?.basis ?: Basis.AUTHOR) }
    var days by remember { mutableStateOf(old?.heroDays?.let { fmtKm(it) }.orEmpty()) }
    var cover by remember { mutableStateOf<Uri?>(null) }
    val stages = remember {
        mutableStateListOf<Draft>().apply {
            if (old != null) old.stages.forEach { add(Draft(fmtKm(it.km), it.title.text, it.text.text, it.note.text, it.image)) }
            else { add(Draft("0", tr("Начало", "The start"))); add(Draft("", "")) }
        }
    }
    var picking by remember { mutableIntStateOf(-1) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) { if (picking == -2) cover = uri else stages.getOrNull(picking)?.pick = uri }
        picking = -1
    }
    fun pick(i: Int) { picking = i; picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }

    fun save() {
        val list = stages.map { d ->
            Stage(km = d.km.replace(',', '.').toDoubleOrNull() ?: -1.0, title = Txt.of(d.title.trim()), text = Txt.of(d.text.trim()), note = Txt.of(d.note.trim()), image = d.image)
        }
        if (list.any { it.km < 0 }) { Ui.say(tr("У каждого этапа укажите километр.", "Give every stage its kilometre.")); return }
        val r = Route(
            id = old?.id ?: ("my-" + java.lang.Long.toString(System.currentTimeMillis(), 36)),
            kind = kind, title = Txt.of(title.trim()), author = Txt.of(author.trim()), about = Txt.of(about.trim()),
            stages = list, basis = basis, heroDays = days.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 },
            cover = old?.cover, version = (old?.version ?: 0) + 1, origin = Origin.USER, license = "own",
        )
        val pics = stages.withIndex().mapNotNull { (i, d) -> d.pick?.let { i to it } }.toMap()
        when (val res = app.library.saveOwn(r, pics, cover)) {
            is Library.Result.Ok -> { Pictures.clear(); Ui.editor = null; Ui.book = res.route.id; Ui.tab = Tab.SHELF }
            is Library.Result.Bad -> Ui.say(res.why)
        }
    }

    Paper {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(Glyph.BACK, tr("Назад", "Back")) { Ui.editor = null }
                Text(if (old == null) tr("Новый маршрут", "New route") else tr("Изменить маршрут", "Edit route"), Modifier.weight(1f), style = Type.head)
                TextAction(tr("Сохранить", "Save")) { save() }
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
                    Chips(listOf(Kind.HOMEMADE, Kind.NOVEL, Kind.GUIDE, Kind.LEGEND, Kind.CHRONICLE), kind, { it.shelf }) { kind = it }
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
                        Field(d.note, { d.note = it }, tr("Заметка (по желанию)", "Note (optional)"), lines = 2)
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
                }
                item {
                    QuietButton(tr("+ Добавить этап", "+ Add a stage"), Modifier.fillMaxWidth()) { stages.add(Draft()) }
                    Gap(14.dp)
                    MainButton(tr("Сохранить маршрут", "Save the route"), Modifier.fillMaxWidth()) { save() }
                    Gap(30.dp)
                }
            }
        }
    }
}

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
