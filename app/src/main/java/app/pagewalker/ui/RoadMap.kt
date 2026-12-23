package app.pagewalker.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.sp
import app.pagewalker.app
import app.pagewalker.data.Pictures
import app.pagewalker.domain.RunState
import app.pagewalker.domain.distU
import app.pagewalker.domain.tr
import app.pagewalker.ui.kit.Art
import app.pagewalker.ui.kit.Ink
import app.pagewalker.ui.kit.Still
import app.pagewalker.ui.kit.Type
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.hypot
import kotlin.math.max

/**
 * The painted map of the route with the road laid over it as if by hand: ahead, a trail of faint footprints;
 * behind, a warm glow of lamplight where the walker has been. Stages stand as little lanterns – lit once reached,
 * cold ahead. A pulsing light is the walker, a pale ring the hero. Tapping a lantern opens its stage (if reached).
 */
@Composable
fun RoadMap(s: RunState, heroKm: Double?, modifier: Modifier = Modifier, onStage: (Int) -> Unit) {
    val ctx = LocalContext.current
    val lib = ctx.app.library
    val r = s.route
    val img by produceState<ImageBitmap?>(null, r.dir, r.map?.image) {
        val path = r.map?.image
        value = if (Still.on) Pictures.get(lib, r, path, 1600)?.asImageBitmap()
        else withContext(Dispatchers.IO) { Pictures.get(lib, r, path, 1600)?.asImageBitmap() }
    }
    val lit = remember { Art.get(ctx, "lamp_on") }
    val cold = remember { Art.get(ctx, "lamp_off") }
    val text = rememberTextMeasurer()
    DENS = androidx.compose.ui.platform.LocalDensity.current.density
    val pulse by if (Still.on) remember { mutableFloatStateOf(0.5f) }
    else rememberInfiniteTransition(label = "walker").animateFloat(0f, 1f, infiniteRepeatable(tween(1800), RepeatMode.Reverse), label = "pulse")
    val road = r.road
    val next = s.next
    val label = tr("Карта маршрута: пройдено ${app.pagewalker.domain.doneU(s.km)} из ${distU(s.total)}", "Route map: ${app.pagewalker.domain.doneU(s.km)} of ${distU(s.total)} walked")

    Box(modifier.background(Ink.paperDeep).semantics { contentDescription = label }) {
        Canvas(
            Modifier.fillMaxSize().pointerInput(r.id, s.reached) {
                detectTapGestures { p ->
                    val f = frame(img, size.width.toFloat(), size.height.toFloat())
                    fun at(i: Int): Offset { val (x, y) = road.point(r.stages[i].km); return Offset(f.left + x * f.width, f.top + y * f.height - 12.dp()) }
                    val hit = r.stages.indices.minByOrNull { (at(it) - p).getDistance() } ?: return@detectTapGestures
                    if ((at(hit) - p).getDistance() < 30.dp()) onStage(hit)
                }
            },
        ) {
            val f = frame(img, size.width, size.height)
            clipRect {
                img?.let { drawImage(it, dstOffset = IntOffset(f.left.toInt(), f.top.toInt()), dstSize = IntSize(f.width.toInt(), f.height.toInt())) }
                // evening over the map, deeper at the edges, so the lights read
                drawRect(Ink.dusk.copy(alpha = 0.22f))
                drawRect(Brush.radialGradient(listOf(Color.Transparent, Ink.dusk.copy(alpha = 0.55f)), Offset(size.width / 2, size.height / 2), max(size.width, size.height) * 0.75f))

                fun pt(p: Pair<Float, Float>) = Offset(f.left + p.first * f.width, f.top + p.second * f.height)

                // ahead: footprints
                val all = smooth(road.points.map(::pt))
                drawPath(all, Color.Black.copy(alpha = 0.35f), style = Stroke(5.dp(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(0.1f, 9.dp()))))
                drawPath(all, Color(0xFFF3E6CF).copy(alpha = 0.85f), style = Stroke(3.dp(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(0.1f, 9.dp()))))
                // behind: lamplight
                val walked = smooth(road.upTo(s.routeKm).map(::pt))
                drawPath(walked, Ink.ribbon.copy(alpha = 0.18f), style = Stroke(16.dp(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(walked, Ink.ribbon.copy(alpha = 0.35f), style = Stroke(7.dp(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(walked, Color(0xFFFFE2A8), style = Stroke(2.4f.dp(), cap = StrokeCap.Round, join = StrokeJoin.Round))

                // the hero, a pale ring
                heroKm?.let { hk ->
                    if (hk < s.total && !s.finished) {
                        val o = pt(road.point(hk * s.scale))
                        drawCircle(Color(0xFFEDE5D4).copy(alpha = 0.9f), 9.dp(), o, style = Stroke(1.6f.dp(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp(), 2.5f.dp()))))
                    }
                }

                // lanterns standing at the stages
                for ((i, st) in r.stages.withIndex()) {
                    val o = pt(road.point(st.km))
                    val done = s.reachedAt[i] != null
                    if (done) drawCircle(Brush.radialGradient(listOf(Color(0xFFFFC870).copy(alpha = 0.55f), Color.Transparent), o, 26.dp()), 26.dp(), o)
                    drawOval(Color.Black.copy(alpha = 0.35f), Offset(o.x - 8.dp(), o.y - 2.5f.dp()), Size(16.dp(), 5.dp()))
                    (if (done) lit else cold)?.let { lamp(it, o, 30.dp(), cold = !done) }
                    if (i == next) label(text, st.title.text, Offset(o.x, o.y - 14.dp()), size.width)
                }

                // the walker: a light that breathes
                if (!s.finished) {
                    val o = pt(road.point(s.routeKm))
                    val rr = (14 + 6 * pulse).dp()
                    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFD58A).copy(alpha = 0.7f), Color.Transparent), o, rr), rr, o)
                    drawCircle(Color(0xFFFFF1D0), 4.5f.dp(), o)
                    drawCircle(Ink.ribbon, 4.5f.dp(), o, style = Stroke(1.5f.dp()))
                }
            }
        }
    }
}

/** A lantern standing with its foot at [foot]. */
internal fun DrawScope.lamp(img: ImageBitmap, foot: Offset, h: Float, cold: Boolean) {
    val w = h * img.width / img.height
    drawImage(img, dstOffset = IntOffset((foot.x - w / 2).toInt(), (foot.y - h * 0.92f).toInt()), dstSize = IntSize(w.toInt(), h.toInt()),
        alpha = if (cold) 0.75f else 1f, colorFilter = if (cold) COLD else null)
}

/** A line through the points, softened into curves (Catmull-Rom), so the road looks walked, not ruled. */
internal fun smooth(p: List<Offset>): Path = Path().apply {
    if (p.isEmpty()) return@apply
    moveTo(p[0].x, p[0].y)
    for (i in 0 until p.size - 1) {
        val p0 = p[maxOf(0, i - 1)]
        val p1 = p[i]
        val p2 = p[i + 1]
        val p3 = p[minOf(p.size - 1, i + 2)]
        cubicTo(p1.x + (p2.x - p0.x) / 6, p1.y + (p2.y - p0.y) / 6, p2.x - (p3.x - p1.x) / 6, p2.y - (p3.y - p1.y) / 6, p2.x, p2.y)
    }
}

private fun DrawScope.label(tm: TextMeasurer, t: String, at: Offset, maxW: Float) {
    val style = Type.small.copy(color = Ink.ink, fontSize = 13.sp, lineHeight = 15.sp)
    val m = tm.measure(t, style)
    val pad = 5.dp()
    var x = at.x + 14.dp()
    if (x + m.size.width + pad * 2 > maxW) x = at.x - 14.dp() - m.size.width - pad * 2
    val y = at.y - m.size.height / 2f
    drawRoundRect(Ink.veil.copy(alpha = 0.78f), Offset(x, y - pad), Size(m.size.width + pad * 2, m.size.height + pad * 2),
        androidx.compose.ui.geometry.CornerRadius(10.dp()))
    drawText(m, topLeft = Offset(x + pad, y))
}

/** Where the picture lies in the box: scaled to cover it, centred. Without a picture, the box itself. */
private fun frame(img: ImageBitmap?, w: Float, h: Float): Rect {
    if (img == null) return Rect(w * 0.06f, h * 0.04f, w * 0.94f, h * 0.96f)
    val k = max(w / img.width, h / img.height)
    val iw = img.width * k
    val ih = img.height * k
    return Rect((w - iw) / 2, (h - ih) / 2, (w + iw) / 2, (h + ih) / 2)
}

private fun Int.dp(): Float = this * DENS
private fun Float.dp(): Float = this * DENS

@Volatile private var DENS = 3f

/** Unlit lanterns: the brass gone grey-blue in the dusk. */
private val COLD = androidx.compose.ui.graphics.ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix(floatArrayOf(
    0.33f, 0.33f, 0.33f, 0f, -10f,
    0.33f, 0.33f, 0.33f, 0f, -4f,
    0.36f, 0.36f, 0.36f, 0f, 12f,
    0f, 0f, 0f, 1f, 0f,
)))
