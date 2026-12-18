package app.pagewalker.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clip
import app.pagewalker.app
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pagewalker.domain.Engine
import app.pagewalker.domain.RunState
import app.pagewalker.domain.Snapshot
import app.pagewalker.domain.World
import app.pagewalker.domain.booksWord
import app.pagewalker.domain.date
import app.pagewalker.domain.dist
import app.pagewalker.domain.distU
import app.pagewalker.domain.doneU
import app.pagewalker.domain.leftU
import app.pagewalker.domain.percent
import app.pagewalker.domain.stampDate
import app.pagewalker.domain.tr
import app.pagewalker.domain.unit
import app.pagewalker.ui.kit.BookCover
import app.pagewalker.ui.kit.Caption
import app.pagewalker.ui.kit.Figure
import app.pagewalker.ui.kit.Gap
import app.pagewalker.ui.kit.Glyph
import app.pagewalker.ui.kit.IconButton
import app.pagewalker.ui.kit.Ink
import app.pagewalker.ui.kit.PaperSheet
import app.pagewalker.ui.kit.Rule
import app.pagewalker.ui.kit.Stamp
import app.pagewalker.ui.kit.Type

/** «Билет»: the reader's ticket with the totals and the rank, and the formulars of every route taken. */
@Composable
fun TicketScreen(w: World, snap: Snapshot) {
    val rank = Engine.rank(snap.totalKm)
    val nextAt = Engine.RANKS.getOrNull(rank + 1)
    val done = snap.runs.values.count { it.finished }
    // the route in hand, then the rest by when they were last walked: a finished one by its finishing day (#18)
    val runs = snap.runs.values.sortedWith(compareByDescending<app.pagewalker.domain.RunState> { it.run.id == w.inHand?.id }
        .thenByDescending { it.finishedAt ?: it.reachedAt.filterNotNull().maxOrNull() ?: it.run.startedAt })

    LazyColumn(Modifier.fillMaxSize().statusBarsPadding()) {
        item {
            Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 6.dp, top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Билет", "Ticket"), Modifier.weight(1f), style = Type.title)
                IconButton(Glyph.GEAR, tr("Настройки", "Settings")) { Ui.settings = true }
            }
            app.pagewalker.ui.kit.Hint("ticket", tr("Ваш читательский билет: звание растёт с километрами. Ниже – серия дней, дневник шагов и открытки с пройденных этапов.",
                "Your reader's ticket: the rank grows with the kilometres. Below are your streak, the walking diary and postcards from stages walked."),
                Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            // the ticket
            Column(
                Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth().shadow(2.dp, RoundedCornerShape(6.dp))
                    .background(Ink.paperDeep, RoundedCornerShape(6.dp)).border(1.dp, Ink.paperEdge, RoundedCornerShape(6.dp)).padding(16.dp),
            ) {
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Caption(tr("Читательский билет", "Reader's ticket"), color = Ink.ribbon)
                        Text(Engine.rankName(rank), style = Type.head)
                        Text(tr("Читает с ${date(w.start)}", "Reading since ${date(w.start)}"), style = Type.small)
                    }
                    Stamp(tr("ЧИТАТЕЛЬ", "READER"), roman(rank + 1), tilt = 10f, size = 76.dp)
                }
                Gap(12.dp)
                Rule()
                Gap(10.dp)
                Row(Modifier.fillMaxWidth()) {
                    Figure(dist(snap.totalKm), tr("${unit()} всего", "${unit()} in all"), Modifier.weight(1f))
                    Figure(done.toString(), booksWord(done) + tr(" пройдено", " walked"), Modifier.weight(1f))
                    Figure(dist(snap.pace), tr("${unit()} в день", "${unit()} a day"), Modifier.weight(1f))
                }
                if (nextAt != null) {
                    Gap(10.dp)
                    Text(tr("До звания «${Engine.rankName(rank + 1)}» – ${distU(nextAt - snap.totalKm)}", "${distU(nextAt - snap.totalKm)} to “${Engine.rankName(rank + 1)}”"),
                        Modifier.fillMaxWidth(), style = Type.small.copy(textAlign = TextAlign.Center))
                }
            }
            DiaryCard(w)
            if (postcards(snap).isNotEmpty()) {
                Caption(tr("Открытки", "Postcards"), Modifier.padding(start = 18.dp, top = 14.dp, bottom = 8.dp))
                PostcardStrip(snap)
            }
            Caption(tr("Формуляры", "Formulars"), Modifier.padding(start = 18.dp, top = 14.dp, bottom = 4.dp))
            if (runs.isEmpty()) Text(tr("Когда возьмёте первый маршрут, здесь появится его библиотечная карточка со штампами этапов.",
                "When you take your first route, its library card with the stage stamps will appear here."),
                Modifier.padding(horizontal = 18.dp), style = Type.small)
        }
        items(runs, key = { it.run.id }) { s -> FormularRow(s, w.inHand?.id == s.run.id) }
        item { Gap(16.dp) }
    }
}

/** The streak as a row of lanterns: the way into the diary. */
@Composable
private fun DiaryCard(w: World) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val st = androidx.compose.runtime.remember(w) { app.pagewalker.domain.Stats.of(w, ctx.app.store.today()) }
    Column(
        Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(Ink.paperDeep)
            .border(1.dp, Ink.paperEdge, RoundedCornerShape(6.dp)).clickable { Ui.diary = true }.padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Caption(tr("Серия", "Streak"), color = Ink.ribbon)
                Text(streakWords(st.streak), style = Type.head)
            }
            Text(tr("Дневник ›", "Diary ›"), style = Type.body.copy(color = Ink.ribbon, fontSize = 16.sp))
        }
        Gap(8.dp)
        Lanterns(st, Modifier.fillMaxWidth(), n = 7, size = 26)
    }
}

private fun roman(n: Int) = app.pagewalker.domain.roman(n)

@Composable
private fun FormularRow(s: RunState, inHand: Boolean) {
    Row(Modifier.fillMaxWidth().clickable { Ui.formular = s.run.id }.padding(horizontal = 18.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        BookCover(s.route, Modifier.size(42.dp, 60.dp))
        Column(Modifier.padding(start = 12.dp).weight(1f)) {
            Text(s.route.title.text, style = Type.body.copy(fontSize = 16.sp, lineHeight = 20.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                when {
                    s.finished -> tr("Пройден ${stampDate(s.finishedAt!!)}", "Walked ${stampDate(s.finishedAt!!)}")
                    inHand -> tr("В руках · ${doneU(s.km)} из ${distU(s.total)}", "In hand · ${doneU(s.km)} of ${distU(s.total)}")
                    s.run.dropped -> tr("Начат заново · было ${distU(s.km)}", "Restarted · had ${distU(s.km)}")
                    else -> tr("С закладкой · ${doneU(s.km)} из ${distU(s.total)}", "Bookmarked · ${doneU(s.km)} of ${distU(s.total)}")
                },
                style = Type.small.copy(fontSize = 13.sp, color = if (inHand) Ink.ribbon else Ink.inkSoft),
            )
        }
        Text("›", style = Type.head.copy(color = Ink.inkFaint))
    }
}

/**
 * The formular: a library card for one walk of a route, ruled like the real thing – every stage with the date it
 * was reached stamped beside it.
 */
@Composable
fun FormularSheet(s: RunState) {
    val r = s.route
    PaperSheet({ Ui.formular = null }) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 16.dp).padding(bottom = 18.dp)) {
            Column(Modifier.fillMaxWidth().background(Ink.paperDeep).border(1.dp, Ink.paperEdge).padding(14.dp)) {
                Caption(tr("Формуляр", "Formular"), color = Ink.ribbon)
                Text(r.title.text, style = Type.head)
                if (!r.author.isBlank) Text(r.author.text, style = Type.small)
                Gap(4.dp)
                Text(
                    tr("Выдан ${stampDate(s.run.startedAt)}", "Issued ${stampDate(s.run.startedAt)}") +
                        (s.finishedAt?.let { tr(" · возвращён ${stampDate(it)}", " · returned ${stampDate(it)}") } ?: "") +
                        if (s.scale > 1) " · " + edition(s.scale) else "",
                    style = Type.small,
                )
                Gap(10.dp)
                // ruled lines
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Text("№", Modifier.width(30.dp), style = Type.label)
                    Text(tr("Этап", "Stage").uppercase(), Modifier.weight(1f), style = Type.label)
                    Text(unit().uppercase(), Modifier.width(52.dp), style = Type.label.copy(textAlign = TextAlign.End))
                    Text(tr("Дата", "Date").uppercase(), Modifier.width(86.dp), style = Type.label.copy(textAlign = TextAlign.End))
                }
                Box(Modifier.fillMaxWidth().height(1.5.dp).background(Ink.ribbon.copy(alpha = 0.6f)))
                for ((i, st) in r.stages.withIndex()) {
                    val at = s.reachedAt[i]
                    Row(Modifier.fillMaxWidth().clickable(enabled = at != null) { Ui.formular = null; Ui.stage = s.run.id to i }.padding(vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(i.toString(), Modifier.width(30.dp), style = Type.small)
                        Text(st.title.text, Modifier.weight(1f), style = Type.body.copy(fontSize = 15.sp, lineHeight = 19.sp, color = if (at != null) Ink.ink else Ink.inkFaint),
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(dist(s.stageKm(i)), Modifier.width(52.dp), style = Type.small.copy(textAlign = TextAlign.End))
                        Box(Modifier.width(86.dp), contentAlignment = Alignment.CenterEnd) {
                            if (at != null) Text(stampDate(at), Modifier.border(1.5.dp, Ink.stamp.copy(alpha = 0.75f), RoundedCornerShape(3.dp)).padding(horizontal = 5.dp, vertical = 1.dp),
                                style = Type.label.copy(color = Ink.stamp, fontSize = 12.sp, letterSpacing = 0.sp))
                            else Text("–", style = Type.small.copy(color = Ink.inkFaint))
                        }
                    }
                    Canvas(Modifier.fillMaxWidth().height(1.dp)) { drawLine(Ink.ink.copy(alpha = 0.2f), Offset(0f, 0f), Offset(size.width, 0f), 1f) }
                }
                if (s.finished) {
                    Gap(14.dp)
                    app.pagewalker.ui.kit.QuietButton(tr("Открытка о пройденном маршруте", "Postcard of the finished route"), Modifier.fillMaxWidth()) {
                        Ui.postcard = app.pagewalker.share.Card.Finish(s.run.id)
                    }
                }
                if (!s.finished) {
                    Gap(10.dp)
                    Text(tr("Пройдено ${doneU(s.km)} из ${distU(s.total)} · ${percent(s)}", "${doneU(s.km)} of ${distU(s.total)} walked · ${percent(s)}"), style = Type.small)
                    // what is left, to the next stop and to the end (#13)
                    s.next?.let { n ->
                        Text(tr("До этапа «${s.route.stages[n].title.text}» ${leftU(s.toNext)}, до конца ${leftU(s.total - s.km)}",
                            "${leftU(s.toNext)} to “${s.route.stages[n].title.text}”, ${leftU(s.total - s.km)} to the end"), style = Type.small)
                    }
                }
            }
        }
    }
}
