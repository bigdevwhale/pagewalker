package app.pagewalker.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pagewalker.domain.Place
import app.pagewalker.domain.Placing
import app.pagewalker.domain.Pt
import app.pagewalker.domain.tr
import app.pagewalker.ui.kit.Art
import app.pagewalker.ui.kit.Glyph
import app.pagewalker.ui.kit.IconButton
import app.pagewalker.ui.kit.Ink
import app.pagewalker.ui.kit.MainButton
import app.pagewalker.ui.kit.Paper
import app.pagewalker.ui.kit.Type

/**
 * Putting the stages on the maker's own map (#24): tap where the named stage is, and the next one is asked for; drag a
 * lantern to move it. The road is drawn at once, the way the walker will see it. Only the start and the end are a
 * must: a stage in between that isn't placed stands on the road by its kilometres.
 */
@Composable
fun MapPlacer(img: ImageBitmap?, names: List<String>, places: List<Place>, put: (Int, Pt) -> Unit, clear: () -> Unit, close: () -> Unit) {
    val ctx = LocalContext.current
    BackHandler { close() }
    var now by remember { mutableIntStateOf(places.indexOfFirst { it.at == null }.coerceAtLeast(0)) }
    val live by rememberUpdatedState(places)
    val doPut by rememberUpdatedState(put)
    val lit = remember { Art.get(ctx, "lamp_on") }
    val row = rememberLazyListState()
    LaunchedEffect(now) { if (now in names.indices) row.animateScrollToItem((now - 1).coerceAtLeast(0)) }
    Paper {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(Glyph.BACK, tr("Назад", "Back")) { close() }
                Text(tr("Этапы на карте", "Stages on the map"), Modifier.weight(1f), style = Type.head)
                if (places.any { it.at != null }) app.pagewalker.ui.kit.TextAction(tr("Сбросить", "Clear"), color = Ink.inkSoft) { clear(); now = 0 }
            }
            Text(
                if (places.all { it.at != null }) tr("Все этапы на месте. Фонарь можно передвинуть пальцем.", "Every stage is in place. Drag a lantern to move it.")
                else tr("Коснитесь карты там, где «${names[now]}». Фонарь можно передвинуть пальцем.", "Tap the map where “${names[now]}” is. Drag a lantern to move it."),
                Modifier.padding(horizontal = 18.dp), style = Type.body.copy(fontSize = 16.sp, lineHeight = 21.sp), maxLines = 3, overflow = TextOverflow.Ellipsis,
            )
            Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
                val ratio = img?.let { it.width.toFloat() / it.height } ?: 0.5625f
                Canvas(
                    Modifier.aspectRatio(ratio).clip(RoundedCornerShape(10.dp)).background(Ink.paperDeep).testTag("placer").pointerInput(Unit) {
                        val near = 26.dp.toPx()
                        fun of(p: Offset): Pt = (p.x / size.width).coerceIn(0f, 1f) to (p.y / size.height).coerceIn(0f, 1f)
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            down.consume()
                            // a lantern's body is above its foot, so the finger is measured against the middle of it
                            val held = live.withIndex().filter { it.value.at != null }
                                .map { (i, p) -> i to (Offset(p.at!!.first * size.width, p.at.second * size.height - 10.dp.toPx()) - down.position).getDistance() }
                                .filter { it.second < near }.minByOrNull { it.second }?.first
                            var moved = Offset.Zero
                            var last = down.position
                            val from = held?.let { live[it].at!! }
                            val ended = drag(down.id) { c ->
                                moved += c.position - last; last = c.position; c.consume()
                                if (held != null && moved.getDistance() > viewConfiguration.touchSlop)
                                    doPut(held, of(Offset(from!!.first * size.width, from.second * size.height) + moved))
                            }
                            if (!ended) return@awaitEachGesture
                            // a touched lantern is chosen; a moved one doesn't take the turn from a stage still waiting for its place
                            if (held != null) { if (moved.getDistance() <= viewConfiguration.touchSlop || live.all { it.at != null }) now = held }
                            else if (moved.getDistance() <= viewConfiguration.touchSlop) {
                                val i = now
                                doPut(i, of(down.position))
                                // on to the next stage without a place, going round to the skipped ones
                                val open = live.indices.filter { it != i && live[it].at == null }
                                now = open.firstOrNull { it > i } ?: open.firstOrNull() ?: i
                            }
                        }
                    },
                ) {
                    img?.let { drawImage(it, dstSize = IntSize(size.width.toInt(), size.height.toInt())) }
                    fun pt(p: Pt) = Offset(p.first * size.width, p.second * size.height)
                    val laid = Placing.lay(places)
                    if (laid != null) {
                        val line = smooth(laid.first.map(::pt))
                        val dots = PathEffect.dashPathEffect(floatArrayOf(0.1f, 9.dp.toPx()))
                        drawPath(line, Color.Black.copy(alpha = 0.45f), style = Stroke(5.dp.toPx(), cap = StrokeCap.Round, pathEffect = dots))
                        drawPath(line, Color(0xFFF3E6CF), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, pathEffect = dots))
                    }
                    places.forEachIndexed { i, p ->
                        val o = (p.at ?: laid?.let { it.first[it.second[i]] } ?: return@forEachIndexed).let(::pt)
                        if (p.at != null) {
                            if (i == now) drawCircle(Brush.radialGradient(listOf(Color(0xFFFFC870).copy(alpha = 0.8f), Color.Transparent), o, 30.dp.toPx()), 30.dp.toPx(), o)
                            lit?.let { lamp(it, o, 30.dp.toPx(), cold = i != now) }
                        } else {
                            drawCircle(Color.Black.copy(alpha = 0.45f), 6.dp.toPx(), o)
                            drawCircle(Color(0xFFF3E6CF), 4.dp.toPx(), o)
                        }
                    }
                }
            }
            LazyRow(Modifier.fillMaxWidth(), state = row, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(names) { i, n ->
                    val on = i == now
                    Text((if (places[i].at != null) "✓ " else "") + n,
                        Modifier.clip(RoundedCornerShape(18.dp)).background(if (on) Ink.ink else Color.Transparent).border(1.dp, if (on) Ink.ink else Ink.paperEdge, RoundedCornerShape(18.dp))
                            .semantics { selected = on }.clickable(role = Role.Tab) { now = i }.padding(horizontal = 12.dp, vertical = 8.dp),
                        style = Type.body.copy(fontSize = 14.sp, color = if (on) Ink.paper else Ink.ink), maxLines = 1)
                }
            }
            MainButton(tr("Готово", "Done"), Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp)) { close() }
        }
    }
}
