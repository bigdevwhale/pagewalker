package app.pagewalker.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.sp
import app.pagewalker.app
import app.pagewalker.domain.Lang
import app.pagewalker.domain.Origin
import app.pagewalker.domain.Snapshot
import app.pagewalker.domain.Stats
import app.pagewalker.domain.World
import app.pagewalker.domain.date
import app.pagewalker.domain.daysWord
import app.pagewalker.domain.dist
import app.pagewalker.domain.distU
import app.pagewalker.domain.num
import app.pagewalker.domain.plural
import app.pagewalker.domain.stagesWord
import app.pagewalker.domain.tr
import app.pagewalker.domain.unit
import app.pagewalker.share.Card
import app.pagewalker.share.Postcard
import app.pagewalker.ui.kit.Art
import app.pagewalker.ui.kit.Caption
import app.pagewalker.ui.kit.Figure
import app.pagewalker.ui.kit.Gap
import app.pagewalker.ui.kit.Glyph
import app.pagewalker.ui.kit.IconButton
import app.pagewalker.ui.kit.Ink
import app.pagewalker.ui.kit.MainButton
import app.pagewalker.ui.kit.Paper
import app.pagewalker.ui.kit.PaperSheet
import app.pagewalker.ui.kit.QuietButton
import app.pagewalker.ui.kit.Rule
import app.pagewalker.ui.kit.RoutePic
import app.pagewalker.ui.kit.Still
import app.pagewalker.ui.kit.Type
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** «12 дней подряд». */
fun streakWords(n: Int) = "$n " + daysWord(n) + tr(" подряд", " in a row")

/**
 * The last [n] days as lanterns: lit where the day was walked to the goal, cold where it wasn't. Today's lantern,
 * still waiting, stands a little apart in a dashed ring.
 */
@Composable
fun Lanterns(st: Stats, modifier: Modifier = Modifier, n: Int = 7, size: Int = 30, letters: Boolean = true) {
    val ctx = LocalContext.current
    val lit = remember { Art.get(ctx, "lamp_on") }
    val cold = remember { Art.get(ctx, "lamp_off") }
    Row(modifier, horizontalArrangement = Arrangement.SpaceBetween) {
        for (d in st.today - n + 1..st.today) {
            val on = st.ok(d)
            val wait = d == st.today && !on
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size((size + 10).dp), contentAlignment = Alignment.Center) {
                    if (on) Box(Modifier.size((size + 10).dp).background(Brush.radialGradient(listOf(Color(0xFFFFC870).copy(alpha = 0.45f), Color.Transparent))))
                    if (wait) Canvas(Modifier.size((size + 6).dp)) {
                        drawCircle(Ink.ribbon.copy(alpha = 0.6f), style = androidx.compose.ui.graphics.drawscope.Stroke(1.5f * density, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4 * density, 3 * density))))
                    }
                    (if (on) lit else cold)?.let {
                        Image(it, null, Modifier.size(size.dp), alpha = if (on) 1f else 0.6f, colorFilter = if (on) null else COLD_LAMP)
                    }
                }
                if (letters) Text(weekday(d), style = Type.small.copy(fontSize = 11.sp, lineHeight = 13.sp, color = if (d == st.today) Ink.ribbon else Ink.inkFaint))
            }
        }
    }
}

private val COLD_LAMP = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.1f) })

private fun weekday(d: Long): String {
    val w = LocalDate.ofEpochDay(d).dayOfWeek
    return if (Lang.ru) listOf("пн", "вт", "ср", "чт", "пт", "сб", "вс")[w.value - 1] else w.getDisplayName(TextStyle.SHORT, Locale.ENGLISH).take(2)
}

/** «Дневник шагов»: the streak, the month in bars, the calendar, the hours and the records. */
@Composable
fun DiaryScreen(w: World, snap: Snapshot) {
    val ctx = LocalContext.current
    val store = ctx.app.store
    val st = remember(w) { Stats.of(w, store.today()) }
    Paper {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(Glyph.BACK, tr("Назад", "Back")) { Ui.diary = false }
                Text(tr("Дневник шагов", "Walking diary"), Modifier.weight(1f), style = Type.title.copy(fontSize = 26.sp, lineHeight = 30.sp))
                IconButton(Glyph.SHARE, tr("Открытка с дневником", "Diary postcard"), color = Ink.ribbon) { Ui.postcard = Card.Diary }
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
                app.pagewalker.ui.kit.Hint("diary", tr("Каждый день, когда вы проходите цель, загорается фонарь. Фонари подряд – это серия. Цель можно поменять внизу страницы.",
                    "Each day you walk to your goal lights a lantern. Lanterns in a row make a streak. You can change the goal at the bottom."),
                    Modifier.padding(vertical = 6.dp))
                // the streak
                Gap(6.dp)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(st.streak.toString(), style = Type.title.copy(fontSize = 64.sp, lineHeight = 64.sp, color = Ink.ribbon))
                    Column(Modifier.padding(start = 12.dp, bottom = 8.dp)) {
                        Text(daysWord(st.streak) + tr(" подряд", " in a row"), style = Type.head)
                        Text(tr("от ${num(st.goal)} шагов в день", "of ${num(st.goal)} steps or more"), style = Type.small)
                    }
                }
                Gap(10.dp)
                Lanterns(st, Modifier.fillMaxWidth(), n = 7, size = 34)
                Gap(8.dp)
                Text(streakHint(st), style = Type.body.copy(fontSize = 15.sp, lineHeight = 21.sp, color = Ink.inkSoft))
                if (st.best > 0) Text(tr("Лучшая серия – ${streakWords(st.best)}", "Best streak – ${streakWords(st.best)}"), style = Type.small)

                Section(tr("Последние 30 дней", "The last 30 days"))
                DayBars(st, Modifier.fillMaxWidth().height(150.dp))
                Gap(12.dp)
                val month = (st.today - 29..st.today).sumOf { st.km(it) }
                Row(Modifier.fillMaxWidth()) {
                    Figure(dist(month), tr("${unit()} за месяц", "${unit()} this month"), Modifier.weight(1f))
                    Figure(num(st.average(30)), tr("шагов в день", "steps a day"), Modifier.weight(1f))
                    Figure((st.today - 29..st.today).count { st.ok(it) }.toString(), tr("дней с целью", "goal days"), Modifier.weight(1f))
                }

                Section(tr("Календарь", "Calendar"))
                Calendar(st, Modifier.fillMaxWidth())

                Section(tr("Когда вы ходите", "When you walk"))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    HourDial(st, Modifier.size(150.dp))
                    Column(Modifier.padding(start = 16.dp).weight(1f)) {
                        st.peakHour?.let { h ->
                            Text(tr("Чаще всего", "Most often"), style = Type.small)
                            Text(partOfDay(h), style = Type.head.copy(color = Ink.ribbon))
                            Text(tr("с $h до ${h + 2} часов", "from $h to ${h + 2} o'clock"), style = Type.small)
                        } ?: Text(tr("Пока мало шагов, чтобы сказать.", "Too few steps to tell yet."), style = Type.small)
                    }
                }
                Gap(14.dp)
                WeekBars(st, Modifier.fillMaxWidth().height(96.dp))

                Section(tr("Рекорды", "Records"))
                st.bestDay?.let { d -> Record(tr("Лучший день", "Best day"), "${num(st.steps(d))} " + tr("шагов", "steps") + " · " + date(d)) }
                Record(tr("Всего шагов", "Steps in all"), num(st.totalSteps.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()))
                Record(tr("Пройдено", "Walked"), distU(snap.totalKm))
                Record(tr("Дней с целью", "Goal days"), "${st.goalDays} " + tr("из", "of") + " ${st.dayCount}")
                val stages = snap.runs.values.sumOf { (it.reached - 1).coerceAtLeast(0) }
                Record(tr("Этапов пройдено", "Stages reached"), "$stages")
                Record(tr("Маршрутов до конца", "Routes walked"), "${snap.runs.values.count { it.finished }}")

                // what these steps would have walked
                val routes = ctx.app.library.now().values.filter { it.origin != Origin.USER && it.km > 0 }.sortedBy { it.km }
                if (routes.isNotEmpty() && snap.totalKm > 0.5) {
                    Section(tr("Этими шагами можно было пройти", "These steps would have walked"))
                    for (r in routes.take(4)) {
                        val k = snap.totalKm / r.km
                        Record("«${r.title.text}»", if (k >= 1) times(k) else "${(k * 100).roundToInt()} %")
                    }
                }

                Section(tr("Цель на день", "Daily goal"))
                Text(tr("Сколько шагов зажигает фонарь дня.", "How many steps light the day's lantern."), style = Type.small)
                Gap(8.dp)
                val goals = listOf(4000, 6000, 8000, 10000)
                Choice(goals.map { num(it) }, goals.indexOf(st.goal).coerceAtLeast(0)) { i -> store.settings { it.copy(goal = goals[i]) } }
                Gap(20.dp)
                MainButton(tr("Открытка с дневником", "Diary postcard"), Modifier.fillMaxWidth()) { Ui.postcard = Card.Diary }
            }
        }
    }
}

private fun times(k: Double): String {
    val t = (k * 10).roundToInt()
    val s = if (t % 10 == 0) "${t / 10}" else "${t / 10}${if (Lang.ru) "," else "."}${t % 10}"
    return if (Lang.ru) "$s " + (if (t % 10 != 0) "раза" else plural(t / 10, "раз", "раза", "раз")) else "$s×"
}

private fun partOfDay(h: Int) = when (h) {
    in 5..10 -> tr("по утрам", "in the morning")
    in 11..15 -> tr("днём", "in the day")
    in 16..21 -> tr("по вечерам", "in the evening")
    else -> tr("по ночам", "at night")
}

private fun streakHint(st: Stats): String {
    val left = st.goal - st.todaySteps
    return when {
        st.todayCounts -> tr("Сегодняшний фонарь горит. Завтра – следующий.", "Today's lantern is lit. Tomorrow, the next.")
        st.streak > 0 -> tr("Ещё ${num(left)} шагов сегодня – и серия продолжится.", "${num(left)} more steps today keep the streak going.")
        else -> tr("Пройдите ${num(left)} шагов сегодня, чтобы зажечь первый фонарь.", "Walk ${num(left)} steps today to light the first lantern.")
    }
}

@Composable
private fun Section(title: String) {
    Gap(26.dp)
    Caption(title, color = Ink.ribbon)
    Gap(10.dp)
}

@Composable
private fun Record(name: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(name, Modifier.weight(1f), style = Type.body.copy(fontSize = 16.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(value, Modifier.padding(start = 12.dp), style = Type.body.copy(fontSize = 16.sp, color = Ink.ribbon))
    }
    Rule(color = Ink.paperEdge.copy(alpha = 0.6f))
}

/** Thirty days of steps, lamplit where the goal was reached, with the goal as a dotted line. */
@Composable
private fun DayBars(st: Stats, modifier: Modifier) {
    val tm = rememberTextMeasurer()
    val days = (st.today - 29..st.today).toList()
    val label = tr("Шаги за 30 дней, в среднем ${num(st.average(30))} в день", "Steps over 30 days, ${num(st.average(30))} a day on average")
    Canvas(modifier.semantics { contentDescription = label }) {
        val foot = 18.dp.toPx()
        val h = size.height - foot
        val most = maxOf(st.goal * 1.3f, days.maxOf { st.steps(it) }.toFloat())
        val gap = 3.dp.toPx()
        val bw = (size.width - gap * (days.size - 1)) / days.size
        for ((k, d) in days.withIndex()) {
            if (d < st.first) continue
            val v = st.steps(d)
            val bh = maxOf(2.dp.toPx(), h * v / most)
            val x = k * (bw + gap)
            val ok = v >= st.goal
            if (ok) drawRoundRect(Ink.ribbon.copy(alpha = 0.22f), Offset(x - 2.dp.toPx(), h - bh - 2.dp.toPx()), Size(bw + 4.dp.toPx(), bh + 2.dp.toPx()), CornerRadius(4.dp.toPx()))
            drawRoundRect(
                if (ok) Ink.ribbon else Ink.ink.copy(alpha = 0.28f),
                Offset(x, h - bh), Size(bw, bh), CornerRadius(3.dp.toPx()),
            )
            if (d == st.today) drawRoundRect(Ink.ink, Offset(x - 1.5f.dp.toPx(), h - bh - 1.5f.dp.toPx()), Size(bw + 3.dp.toPx(), bh + 1.5f.dp.toPx()), CornerRadius(4.dp.toPx()),
                style = androidx.compose.ui.graphics.drawscope.Stroke(1.2f.dp.toPx()))
        }
        val gy = h - h * st.goal / most
        drawLine(Ink.ink.copy(alpha = 0.55f), Offset(0f, gy), Offset(size.width, gy), 1.2f.dp.toPx(), StrokeCap.Round,
            PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 5.dp.toPx())))
        val style = Type.small.copy(fontSize = 11.sp, color = Ink.inkFaint)
        drawText(tm, date(days.first()), Offset(0f, h + 3.dp.toPx()), style)
        val t = tm.measure(tr("сегодня", "today"), style)
        drawText(t, topLeft = Offset(size.width - t.size.width, h + 3.dp.toPx()))
        val g = tm.measure(num(st.goal), style.copy(color = Ink.inkSoft))
        drawText(g, topLeft = Offset(0f, gy - g.size.height - 1.dp.toPx()))
    }
}

/** Weeks as columns, days as rows: a square per day, warmer the more was walked. */
@Composable
private fun Calendar(st: Stats, modifier: Modifier) {
    val tm = rememberTextMeasurer()
    androidx.compose.foundation.layout.BoxWithConstraints(modifier) {
        val cell = 18.dp
        val gap = 4.dp
        val left = 22.dp
        val todayDow = LocalDate.ofEpochDay(st.today).dayOfWeek.value - 1
        // only the weeks since the first day (but at least eight), as many as fit
        val since = ((st.today - st.first + 7 - todayDow + 6) / 7).toInt()
        val weeks = minOf(((maxWidth - left + gap) / (cell + gap)).toInt(), maxOf(6, since)).coerceAtLeast(4)
        val firstDay = st.today - todayDow - (weeks - 1) * 7
        Canvas(Modifier.fillMaxWidth().height(cell * 7 + gap * 6 + 18.dp)) {
            val c = cell.toPx()
            val g = gap.toPx()
            val top = 18.dp.toPx()
            val l = left.toPx()
            val small = Type.small.copy(fontSize = 10.sp, color = Ink.inkFaint)
            for (row in listOf(0, 2, 4, 6)) drawText(tm, weekday(firstDay + row), Offset(0f, top + row * (c + g)), small)
            var lastMonth = -1
            for (wk in 0 until weeks) {
                val x = l + wk * (c + g)
                val m = LocalDate.ofEpochDay(firstDay + wk * 7).monthValue
                if (m != lastMonth) {
                    if (lastMonth != -1 || wk == 0) drawText(tm, monthShort(m), Offset(x, 0f), small)
                    lastMonth = m
                }
                for (row in 0 until 7) {
                    val d = firstDay + wk * 7 + row
                    if (d > st.today) continue
                    val y = top + row * (c + g)
                    val v = st.steps(d)
                    val color = when {
                        d < st.first -> Ink.paperDeep
                        v == 0 -> Ink.paperEdge.copy(alpha = 0.55f)
                        v >= st.goal -> Ink.ribbon.copy(alpha = (0.65f + 0.35f * ((v - st.goal).toFloat() / st.goal).coerceIn(0f, 1f)))
                        else -> Ink.ribbon.copy(alpha = 0.12f + 0.35f * v / st.goal)
                    }
                    drawRoundRect(color, Offset(x, y), Size(c, c), CornerRadius(3.dp.toPx()))
                    if (d == st.today) drawRoundRect(Ink.ink, Offset(x, y), Size(c, c), CornerRadius(3.dp.toPx()), style = androidx.compose.ui.graphics.drawscope.Stroke(1.2f.dp.toPx()))
                }
            }
        }
    }
}

private fun monthShort(m: Int) = if (Lang.ru) listOf("янв", "фев", "мар", "апр", "май", "июн", "июл", "авг", "сен", "окт", "ноя", "дек")[m - 1]
else java.time.Month.of(m).getDisplayName(TextStyle.SHORT, Locale.ENGLISH)

/** The day as a clock face: a ray per hour, as long as the steps walked in it over the last four weeks. */
@Composable
private fun HourDial(st: Stats, modifier: Modifier) {
    val tm = rememberTextMeasurer()
    Canvas(modifier) {
        val cx = size.width / 2
        val cy = size.height / 2
        val r0 = size.minDimension * 0.17f
        val r1 = size.minDimension * 0.44f
        val most = (st.hours.maxOrNull() ?: 0).coerceAtLeast(1)
        drawCircle(Ink.paperEdge, r0, Offset(cx, cy), style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
        drawCircle(Ink.paperEdge.copy(alpha = 0.4f), r1, Offset(cx, cy), style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
        for (h in 0 until 24) {
            val a = (h + 0.5) / 24 * 2 * PI - PI / 2
            val k = st.hours[h].toFloat() / most
            val len = r0 + (r1 - r0) * k
            val dir = Offset(cos(a).toFloat(), sin(a).toFloat())
            val warm = Ink.ribbon.copy(alpha = 0.35f + 0.65f * k)
            drawLine(if (k > 0) warm else Ink.paperEdge, Offset(cx, cy) + dir * (r0 + 3.dp.toPx()), Offset(cx, cy) + dir * maxOf(len, r0 + 5.dp.toPx()),
                5.dp.toPx(), StrokeCap.Round)
        }
        val small = Type.small.copy(fontSize = 10.sp, color = Ink.inkFaint)
        for ((h, t) in listOf(0 to "0", 6 to "6", 12 to "12", 18 to "18")) {
            val a = h / 24.0 * 2 * PI - PI / 2
            val m = tm.measure(t, small)
            val p = Offset(cx, cy) + Offset(cos(a).toFloat(), sin(a).toFloat()) * (r0 - 9.dp.toPx())
            drawText(m, topLeft = p - Offset(m.size.width / 2f, m.size.height / 2f))
        }
    }
}

/** The average day of each weekday, Monday first. */
@Composable
private fun WeekBars(st: Stats, modifier: Modifier) {
    val tm = rememberTextMeasurer()
    Canvas(modifier) {
        val foot = 16.dp.toPx()
        val h = size.height - foot
        val most = maxOf(st.weekdays.maxOrNull() ?: 0.0, st.goal.toDouble()).toFloat()
        val bw = 22.dp.toPx()
        val step = size.width / 7
        val best = st.weekdays.indices.maxByOrNull { st.weekdays[it] }
        val small = Type.small.copy(fontSize = 11.sp, color = Ink.inkFaint)
        for (k in 0 until 7) {
            val v = st.weekdays[k].toFloat()
            val bh = maxOf(2.dp.toPx(), h * v / most)
            val x = step * k + (step - bw) / 2
            drawRoundRect(if (k == best && v > 0) Ink.ribbon else Ink.ink.copy(alpha = 0.3f), Offset(x, h - bh), Size(bw, bh), CornerRadius(4.dp.toPx()))
            val m = tm.measure(weekday(st.today - (LocalDate.ofEpochDay(st.today).dayOfWeek.value - 1) + k), small)
            drawText(m, topLeft = Offset(step * k + (step - m.size.width) / 2, h + 2.dp.toPx()))
        }
    }
}

// ——— postcards ———

/** The postcards gathered so far, newest first: every stage reached and every route walked to the end. */
/** Every postcard earned, the latest first by the moment it was earned (#18), whichever route it came from. */
fun postcards(snap: Snapshot): List<Card> = snap.runs.values.flatMap { s ->
    (if (s.finished) listOf(s.finishedAt!! to Card.Finish(s.run.id) as Card) else emptyList()) +
        s.route.stages.indices.mapNotNull { i -> s.reachedAt[i]?.let { it to Card.Stage(s.run.id, i) as Card } }
}.sortedWith(compareByDescending<Pair<Long, Card>> { it.first }.thenBy { it.second is Card.Stage }).map { it.second }

/** A postcard in miniature, for the ticket's strip. */
@Composable
fun PostcardThumb(card: Card, snap: Snapshot, modifier: Modifier = Modifier) {
    val (s, i) = when (card) {
        is Card.Stage -> snap.of(card.run) to card.i
        is Card.Finish -> snap.of(card.run).let { it to (it?.route?.stages?.size?.minus(1) ?: 0) }
        Card.Diary -> null to 0
    }
    s ?: return
    val r = s.route
    Box(modifier.clip(RoundedCornerShape(8.dp)).background(Ink.paperDeep).clickable { Ui.postcard = card }) {
        RoutePic(r, r.stages[i].image ?: placeImage(r, i), Modifier.fillMaxSize(), maxSide = 400)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.4f to Color.Transparent, 1f to Ink.veil.copy(alpha = 0.92f))))
        Column(Modifier.align(Alignment.BottomStart).padding(7.dp)) {
            if (card is Card.Finish) Text(tr("ПРОЙДЕН", "WALKED"), style = Type.label.copy(color = Ink.stamp, fontSize = 9.sp, letterSpacing = 1.sp))
            Text(if (card is Card.Finish) r.title.text else r.stages[i].title.text, style = Type.small.copy(color = Ink.ink, fontSize = 12.sp, lineHeight = 14.sp),
                maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** The ticket's strip of postcards. */
@Composable
fun PostcardStrip(snap: Snapshot) {
    val cards = remember(snap) { postcards(snap) }
    if (cards.isEmpty()) return
    LazyRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(cards, key = { it.toString() }) { PostcardThumb(it, snap, Modifier.size(92.dp, 115.dp)) }
    }
}

/** A postcard as it will be sent, with the two ways to send it. */
@Composable
fun PostcardSheet(card: Card, w: World, snap: Snapshot) {
    val ctx = LocalContext.current
    val bmp by produceState<android.graphics.Bitmap?>(null, card, w.settings.cardText) {
        value = if (Still.on) Postcard.draw(ctx, card, w, snap)
        else withContext(Dispatchers.Default) { Postcard.draw(ctx, card, w, snap) }
    }
    val img = remember(bmp) { bmp?.asImageBitmap() }
    // only a stage's card has a passage to move into the message (#28)
    val hasText = card is Card.Stage && snap.of(card.run)?.let { Postcard.passage(it.route, card.i).isNotEmpty() } == true
    val apart = hasText && !w.settings.cardText
    val words = Postcard.caption(card, snap, !apart)
    // some apps take the picture and drop the message, so the words wait in the clipboard too
    fun copy() = ctx.getSystemService(android.content.ClipboardManager::class.java)?.setPrimaryClip(android.content.ClipData.newPlainText("Pagewalker", words))
    PaperSheet({ Ui.postcard = null }) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            // as big as the screen allows, never taller (a sheet taller than the screen keeps jumping)
            val maxH = (LocalConfiguration.current.screenHeightDp - if (hasText) 286 else 230).dp
            Box(Modifier.heightIn(max = maxH).aspectRatio(Postcard.W / Postcard.H.toFloat(), matchHeightConstraintsFirst = true)
                .clip(RoundedCornerShape(10.dp)).background(Ink.paperDeep).border(1.dp, Ink.paperEdge, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                img?.let { Image(it, tr("Открытка", "Postcard"), Modifier.fillMaxSize()) }
                    ?: Text(tr("Рисую открытку…", "Drawing the postcard…"), style = Type.small)
            }
            Gap(14.dp)
            if (hasText) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("Текст", "Text"), style = Type.small)
                    for ((on, name) in listOf(true to tr("на открытке", "on the card"), false to tr("в сообщении", "in the message"))) {
                        val sel = w.settings.cardText == on
                        Text(name, Modifier.clip(RoundedCornerShape(18.dp)).background(if (sel) Ink.ink else Color.Transparent)
                            .border(1.dp, if (sel) Ink.ink else Ink.paperEdge, RoundedCornerShape(18.dp))
                            .clickable(role = Role.RadioButton) { ctx.app.store.settings { it.copy(cardText = on) } }.padding(horizontal = 14.dp, vertical = 8.dp),
                            style = Type.body.copy(fontSize = 14.sp, color = if (sel) Ink.paper else Ink.ink))
                    }
                }
                Gap(14.dp)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (android.os.Build.VERSION.SDK_INT >= 29) QuietButton(tr("В галерею", "To gallery"), Modifier.width(140.dp)) {
                    val b = bmp ?: return@QuietButton
                    if (apart) copy()
                    Ui.say(if (Postcard.save(ctx, b)) (if (apart) tr("Открытка в галерее, в папке Pagewalker, текст скопирован", "The postcard is in your gallery, in Pagewalker, the text is copied") else tr("Открытка в галерее, в папке Pagewalker", "The postcard is in your gallery, in Pagewalker")) else tr("Не удалось сохранить", "Could not save"))
                }
                MainButton(tr("Отправить", "Send"), Modifier.weight(1f)) {
                    val b = bmp ?: return@MainButton
                    if (apart) copy()
                    Postcard.share(ctx, b, words)
                }
            }
        }
    }
}
