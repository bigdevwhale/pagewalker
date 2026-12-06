package app.pagewalker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pagewalker.app
import app.pagewalker.domain.Kind
import app.pagewalker.domain.RunState
import app.pagewalker.domain.World
import app.pagewalker.domain.distU
import app.pagewalker.domain.stampDate
import app.pagewalker.domain.tr
import app.pagewalker.ui.kit.Caption
import app.pagewalker.ui.kit.Gap
import app.pagewalker.ui.kit.Glyph
import app.pagewalker.ui.kit.IconButton
import app.pagewalker.ui.kit.Ink
import app.pagewalker.ui.kit.MainButton
import app.pagewalker.ui.kit.Paper
import app.pagewalker.ui.kit.QuietButton
import app.pagewalker.ui.kit.RoutePic
import app.pagewalker.ui.kit.Rule
import app.pagewalker.ui.kit.Stamp
import app.pagewalker.ui.kit.Type

/** A stage opened like a page of the book: its picture, the words, the real place today, and the stamp. */
@Composable
fun StagePage(w: World, s: RunState, i: Int) {
    val ctx = LocalContext.current
    val store = ctx.app.store
    val r = s.route
    val st = r.stages[i]
    val at = s.reachedAt[i]
    LaunchedEffect(s.run.id, i) { if (at != null) store.opened(s.run.id, i + 1) }
    val opened = maxOf(w.opened[s.run.id] ?: 0, i + 1)
    val nextUnread = (opened until s.reached).firstOrNull()

    Paper {
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                // the painting, tall, sinking into the dusk where the words begin
                Box(Modifier.fillMaxWidth().aspectRatio(0.78f)) {
                    Scene(r, placeImage(r, i), Modifier.fillMaxSize(), veil = 0.75f, fadeFrom = 0.6f)
                    IconButton(Glyph.BACK, tr("Назад", "Back"), Modifier.statusBarsPadding().padding(6.dp).background(Ink.veil.copy(alpha = 0.45f), CircleShape)) { Ui.stage = null }
                    Column(Modifier.align(Alignment.BottomStart).padding(horizontal = 22.dp)) {
                        Caption(
                            (if (i == 0) tr("Начало пути", "The start") else tr("Этап $i из ${r.stages.size - 1}", "Stage $i of ${r.stages.size - 1}")) +
                                " · " + distU(s.stageKm(i)),
                            color = Ink.ribbon,
                        )
                        Gap(4.dp)
                        Text(st.title.text, style = Type.title.copy(fontSize = 32.sp, lineHeight = 37.sp, shadow = SHADOW))
                    }
                }
                Column(Modifier.padding(horizontal = 22.dp).padding(bottom = 16.dp)) {
                    Gap(14.dp)
                    app.pagewalker.ui.kit.Hint("stage", tr("Страница этапа: отрывок из книги и то, как это место выглядит сейчас. Кнопка «Открытка» – чтобы поделиться ею.",
                        "A stage page: a passage from the book and what the place is like today. «Postcard» lets you share it."),
                        Modifier.padding(bottom = 14.dp))
                    if (!st.text.isBlank) {
                        val quote = r.kind != Kind.GUIDE && st.text.text.trimStart().firstOrNull() in QUOTES
                        Text(st.text.text, style = if (quote) Type.quote else Type.body)
                        if (quote) {
                            Gap(6.dp)
                            Text("– " + (st.cite.text.ifBlank { r.author.text }), Modifier.fillMaxWidth(), style = Type.small.copy(fontStyle = FontStyle.Normal))
                        }
                    }
                    if (!st.note.isBlank) {
                        Gap(18.dp)
                        Rule()
                        Gap(12.dp)
                        Caption(if (r.kind == Kind.HOMEMADE || r.kind == Kind.GAME) tr("Заметка", "Note") else tr("На самом деле", "In real life"))
                        Gap(4.dp)
                        Text(st.note.text, style = Type.body.copy(fontSize = 16.sp, lineHeight = 23.sp, color = Ink.inkSoft))
                    }
                    Gap(16.dp)
                    if (at != null) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Stamp(if (i == 0) tr("ВЫДАНА", "ISSUED") else tr("ПРОЙДЕН", "REACHED"), stampDate(at))
                    }
                }
            }
            Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                QuietButton(tr("Открытка", "Postcard"), Modifier.width(130.dp)) { Ui.postcard = app.pagewalker.share.Card.Stage(s.run.id, i) }
                if (nextUnread != null) MainButton(tr("Следующий этап", "Next stage"), Modifier.weight(1f)) { Ui.stage = s.run.id to nextUnread }
                else MainButton(tr("Дальше в путь", "Back to the road"), Modifier.weight(1f)) { Ui.stage = null }
            }
        }
    }
}

private val QUOTES = setOf('«', '“', '‘', '"', '–', '—')
