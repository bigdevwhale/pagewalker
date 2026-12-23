package app.pagewalker.ui.kit

import app.pagewalker.domain.tr
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.graphics.drawscope.rotate as rotateBy
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pagewalker.app
import app.pagewalker.data.Pictures
import app.pagewalker.domain.Route
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Screens are drawn still for renders and screenshots. */
object Still { @Volatile var on = false }

/** App pictures from res/drawable-nodpi by name, decoded once. */
object Art {
    private val cache = HashMap<String, ImageBitmap?>()

    @SuppressLint("DiscouragedApi")
    @Synchronized fun get(ctx: Context, name: String): ImageBitmap? = cache.getOrPut(name) {
        val id = ctx.resources.getIdentifier(name, "drawable", ctx.packageName)
        if (id == 0) null else BitmapFactory.decodeResource(ctx.resources, id, BitmapFactory.Options().apply { inScaled = false })?.asImageBitmap()
    }
}

/** A route's picture, decoded off the main thread. */
@Composable
fun RoutePic(route: Route, path: String?, modifier: Modifier = Modifier, maxSide: Int = 1200, scale: ContentScale = ContentScale.Crop, alpha: Float = 1f) {
    val ctx = LocalContext.current
    val lib = ctx.app.library
    val img by produceState<ImageBitmap?>(null, route.dir, path, route.version) {
        value = if (Still.on) Pictures.get(lib, route, path, maxSide)?.asImageBitmap()
        else withContext(Dispatchers.IO) { Pictures.get(lib, route, path, maxSide)?.asImageBitmap() }
    }
    val i = img
    if (i != null) Image(i, null, modifier, contentScale = scale, alpha = alpha)
    else Box(modifier.background(Ink.paperDeep))
}

/** The dusk behind every screen: a faint lamplight glow from above, darkening to the edges. */
@Composable
fun Paper(content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(Ink.paper).background(
        Brush.radialGradient(listOf(Color(0x22E0AE62), Color.Transparent), center = androidx.compose.ui.geometry.Offset(0f, 0f), radius = 1600f),
    )) { content() }
}

@Composable
fun Modifier.noRipple(onClick: () -> Unit): Modifier = this.clickable(remember { MutableInteractionSource() }, null, onClick = onClick)

@Composable
private fun Modifier.tap(onClick: () -> Unit, role: Role = Role.Button) = this.clickable(role = role, onClick = onClick)

/** The one main action of a screen: a red ribbon button. */
@Composable
fun MainButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.heightIn(min = 52.dp).clip(RoundedCornerShape(26.dp)).background(Ink.ribbon).tap(onClick).padding(horizontal = 18.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = Type.body.copy(color = Ink.onRibbon, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center))
    }
}

/** A plain second action. */
@Composable
fun QuietButton(text: String, modifier: Modifier = Modifier, color: Color = Ink.ink, onClick: () -> Unit) {
    Box(
        modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(26.dp)).border(BorderStroke(1.dp, Ink.paperEdge), RoundedCornerShape(26.dp))
            .tap(onClick).padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = Type.body.copy(color = color, fontSize = 16.sp, textAlign = TextAlign.Center))
    }
}

/** A text link-like action. */
@Composable
fun TextAction(text: String, modifier: Modifier = Modifier, color: Color = Ink.ribbon, onClick: () -> Unit) {
    Text(text, modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(4.dp)).tap(onClick).padding(horizontal = 6.dp, vertical = 9.dp),
        style = Type.body.copy(color = color, fontSize = 16.sp))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaperSheet(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Ink.paper,
        contentColor = Ink.ink,
        shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp),
        dragHandle = { Box(Modifier.padding(vertical = 10.dp).size(40.dp, 4.dp).background(Ink.paperEdge, RoundedCornerShape(2.dp))) },
    ) { content() }
}

/** A thin rule like a printer's line. */
@Composable
fun Rule(modifier: Modifier = Modifier, color: Color = Ink.paperEdge) = Box(modifier.fillMaxWidth().height(1.dp).background(color))

/** Small capitals above a value. */
@Composable
fun Caption(text: String, modifier: Modifier = Modifier, color: Color = Ink.inkSoft) =
    Text(text.uppercase(), modifier, style = Type.label.copy(color = color))

/** A number with its words under it: «6,2 км / сегодня». */
@Composable
fun Figure(value: String, label: String, modifier: Modifier = Modifier, color: Color = Ink.ink) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = Type.number.copy(color = color), maxLines = 1)
        Text(label, style = Type.small.copy(textAlign = TextAlign.Center, fontSize = 13.sp, lineHeight = 16.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * A library stamp: a round ink stamp with a date in the middle. [faint] for stages not reached yet.
 */
@Composable
fun Stamp(top: String, middle: String, modifier: Modifier = Modifier, color: Color = Ink.stamp, tilt: Float = -8f, size: Dp = 74.dp) {
    Box(modifier.size(size).rotate(tilt), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(color.copy(alpha = 0.85f), radius = this.size.minDimension / 2 - 2f, style = Stroke(3f))
            drawCircle(color.copy(alpha = 0.6f), radius = this.size.minDimension / 2 - 9f, style = Stroke(1.5f))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(top, style = Type.label.copy(color = color, fontSize = 8.sp, letterSpacing = 0.6.sp), maxLines = 1)
            Text(middle, style = Type.label.copy(color = color, fontSize = 12.sp, letterSpacing = 0.sp), maxLines = 1)
        }
    }
}

/**
 * A book as it stands on the shelf: its cover picture, and a cloth band at the foot with the title in gilt.
 * Routes without a cover are plain cloth with the title on it.
 */
@Composable
fun BookCover(route: Route, modifier: Modifier = Modifier, ribbon: Boolean = false, done: Boolean = false, turn: Int = 0) {
    val cloth = Ink.cloth(route.kind)
    androidx.compose.foundation.layout.BoxWithConstraints(modifier.clip(RoundedCornerShape(6.dp)).background(cloth)) {
        val big = maxWidth >= 80.dp
        if (route.cover != null) RoutePic(route, route.cover, Modifier.fillMaxSize(), maxSide = 600)
        if (big) {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Ink.veil.copy(alpha = 0.92f))))
            // a long word («Кентерберийские») gets a smaller size rather than being cut in two
            val longest = route.title.text.split(' ', '-').maxOfOrNull { it.length } ?: 0
            val k = if (longest >= 13) 0.8f else if (longest >= 11) 0.9f else 1f
            val wide = maxWidth >= 130.dp
            Text(route.title.text.replace("-", "-​"), Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = 9.dp, vertical = 8.dp),
                style = Type.head.copy(color = Ink.ink, fontSize = (if (wide) 15f else 12f).times(k).sp, lineHeight = (if (wide) 18f else 14f).times(k).sp,
                    lineBreak = androidx.compose.ui.text.style.LineBreak.Heading),
                maxLines = 3, overflow = TextOverflow.Ellipsis)
        } else if (route.cover == null) {
            Text(route.title.text.take(1), Modifier.align(Alignment.Center), style = Type.head.copy(color = Ink.ink))
        }
        if (ribbon) Canvas(Modifier.align(Alignment.TopEnd).padding(end = 10.dp).width(12.dp).height(34.dp)) {
            val p = Path().apply { moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width, size.height); lineTo(size.width / 2, size.height * 0.8f); lineTo(0f, size.height); close() }
            drawPath(p, Ink.ribbon)
        }
        // waiting its turn (#21): a paper slip with its number in the queue, beside the ribbon of a started book
        if (turn > 0 && big) Box(Modifier.align(Alignment.TopEnd).padding(end = if (ribbon) 28.dp else 8.dp).size(24.dp, 34.dp), contentAlignment = Alignment.TopCenter) {
            Canvas(Modifier.fillMaxSize()) {
                val r = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx())
                drawRoundRect(Color.Black.copy(alpha = 0.35f), Offset(0f, 0f), Size(size.width, size.height + 1.5f.dp.toPx()), r)
                drawRoundRect(Color(0xFFF3E6CF), Offset(0f, -4.dp.toPx()), Size(size.width, size.height + 4.dp.toPx()), r)
            }
            Text("$turn", Modifier.padding(top = 7.dp), style = Type.body.copy(color = Color(0xFF4A3218), fontSize = 15.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold), maxLines = 1)
        }
        if (done && big) Stamp("", "✓", Modifier.align(Alignment.TopStart).padding(4.dp), color = Ink.ink, size = 30.dp)
    }
}

/** Simple line icons for the tabs, drawn so they stay sharp at any size. */
enum class Glyph { PATH, SHELF, TICKET, GEAR, PLUS, FILE, CLOSE, BACK, MAP, SHARE, SEARCH, GRIP }

@Composable
fun Icon(g: Glyph, modifier: Modifier = Modifier, color: Color = Ink.ink) {
    Canvas(modifier.size(24.dp)) {
        val w = size.width
        val s = Stroke(w * 0.075f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (g) {
            Glyph.PATH -> {
                val p = Path().apply {
                    moveTo(w * 0.2f, w * 0.9f); cubicTo(w * 0.1f, w * 0.6f, w * 0.75f, w * 0.65f, w * 0.6f, w * 0.38f)
                    cubicTo(w * 0.5f, w * 0.2f, w * 0.75f, w * 0.12f, w * 0.85f, w * 0.1f)
                }
                drawPath(p, color, style = Stroke(w * 0.075f, cap = StrokeCap.Round, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(w * 0.1f, w * 0.08f))))
                drawCircle(color, w * 0.07f, Offset(w * 0.85f, w * 0.1f))
            }
            Glyph.SHELF -> {
                drawLine(color, Offset(w * 0.08f, w * 0.88f), Offset(w * 0.92f, w * 0.88f), s.width, StrokeCap.Round)
                drawRect(color, Offset(w * 0.16f, w * 0.22f), Size(w * 0.16f, w * 0.62f), style = s)
                drawRect(color, Offset(w * 0.38f, w * 0.32f), Size(w * 0.16f, w * 0.52f), style = s)
                rotateBy(18f, Offset(w * 0.72f, w * 0.84f)) { drawRect(color, Offset(w * 0.62f, w * 0.26f), Size(w * 0.15f, w * 0.58f), style = s) }
            }
            Glyph.TICKET -> {
                drawRoundRect(color, Offset(w * 0.1f, w * 0.22f), Size(w * 0.8f, w * 0.56f), androidx.compose.ui.geometry.CornerRadius(w * 0.06f), style = s)
                drawLine(color, Offset(w * 0.24f, w * 0.42f), Offset(w * 0.56f, w * 0.42f), s.width, StrokeCap.Round)
                drawLine(color, Offset(w * 0.24f, w * 0.58f), Offset(w * 0.46f, w * 0.58f), s.width, StrokeCap.Round)
                drawCircle(color, w * 0.08f, Offset(w * 0.7f, w * 0.5f), style = s)
            }
            Glyph.GEAR -> {
                drawCircle(color, w * 0.14f, Offset(w / 2, w / 2), style = s)
                for (i in 0 until 8) rotateBy(i * 45f, Offset(w / 2, w / 2)) {
                    drawLine(color, Offset(w / 2, w * 0.1f), Offset(w / 2, w * 0.24f), s.width * 1.3f, StrokeCap.Round)
                }
                drawCircle(color, w * 0.28f, Offset(w / 2, w / 2), style = s)
            }
            Glyph.PLUS -> {
                drawLine(color, Offset(w / 2, w * 0.18f), Offset(w / 2, w * 0.82f), s.width, StrokeCap.Round)
                drawLine(color, Offset(w * 0.18f, w / 2), Offset(w * 0.82f, w / 2), s.width, StrokeCap.Round)
            }
            Glyph.FILE -> {
                val p = Path().apply { moveTo(w * 0.24f, w * 0.1f); lineTo(w * 0.6f, w * 0.1f); lineTo(w * 0.78f, w * 0.28f); lineTo(w * 0.78f, w * 0.9f); lineTo(w * 0.24f, w * 0.9f); close() }
                drawPath(p, color, style = s)
                drawLine(color, Offset(w * 0.51f, w * 0.4f), Offset(w * 0.51f, w * 0.74f), s.width, StrokeCap.Round)
                drawLine(color, Offset(w * 0.38f, w * 0.61f), Offset(w * 0.51f, w * 0.74f), s.width, StrokeCap.Round)
                drawLine(color, Offset(w * 0.64f, w * 0.61f), Offset(w * 0.51f, w * 0.74f), s.width, StrokeCap.Round)
            }
            Glyph.CLOSE -> {
                drawLine(color, Offset(w * 0.22f, w * 0.22f), Offset(w * 0.78f, w * 0.78f), s.width, StrokeCap.Round)
                drawLine(color, Offset(w * 0.78f, w * 0.22f), Offset(w * 0.22f, w * 0.78f), s.width, StrokeCap.Round)
            }
            Glyph.MAP -> {
                // a folded map, three panels, with a dotted road across
                val p = Path().apply {
                    moveTo(w * 0.1f, w * 0.24f); lineTo(w * 0.37f, w * 0.14f); lineTo(w * 0.63f, w * 0.24f); lineTo(w * 0.9f, w * 0.14f)
                    lineTo(w * 0.9f, w * 0.76f); lineTo(w * 0.63f, w * 0.86f); lineTo(w * 0.37f, w * 0.76f); lineTo(w * 0.1f, w * 0.86f); close()
                }
                drawPath(p, color, style = s)
                drawLine(color, Offset(w * 0.37f, w * 0.14f), Offset(w * 0.37f, w * 0.76f), s.width * 0.7f)
                drawLine(color, Offset(w * 0.63f, w * 0.24f), Offset(w * 0.63f, w * 0.86f), s.width * 0.7f)
                drawCircle(color, w * 0.06f, Offset(w * 0.76f, w * 0.4f))
            }
            Glyph.SHARE -> {
                drawLine(color, Offset(w * 0.5f, w * 0.12f), Offset(w * 0.5f, w * 0.6f), s.width, StrokeCap.Round)
                drawLine(color, Offset(w * 0.32f, w * 0.3f), Offset(w * 0.5f, w * 0.12f), s.width, StrokeCap.Round)
                drawLine(color, Offset(w * 0.68f, w * 0.3f), Offset(w * 0.5f, w * 0.12f), s.width, StrokeCap.Round)
                val p = Path().apply { moveTo(w * 0.3f, w * 0.44f); lineTo(w * 0.18f, w * 0.44f); lineTo(w * 0.18f, w * 0.88f); lineTo(w * 0.82f, w * 0.88f); lineTo(w * 0.82f, w * 0.44f); lineTo(w * 0.7f, w * 0.44f) }
                drawPath(p, color, style = s)
            }
            Glyph.SEARCH -> {
                drawCircle(color, w * 0.26f, Offset(w * 0.43f, w * 0.43f), style = s)
                drawLine(color, Offset(w * 0.62f, w * 0.62f), Offset(w * 0.86f, w * 0.86f), s.width * 1.2f, StrokeCap.Round)
            }
            Glyph.GRIP -> for (y in listOf(0.34f, 0.5f, 0.66f)) drawLine(color, Offset(w * 0.2f, w * y), Offset(w * 0.8f, w * y), s.width, StrokeCap.Round)
            Glyph.BACK -> {
                drawLine(color, Offset(w * 0.62f, w * 0.18f), Offset(w * 0.3f, w * 0.5f), s.width, StrokeCap.Round)
                drawLine(color, Offset(w * 0.3f, w * 0.5f), Offset(w * 0.62f, w * 0.82f), s.width, StrokeCap.Round)
            }
        }
    }
}

/** A round icon button with an accessible label. */
@Composable
fun IconButton(g: Glyph, label: String, modifier: Modifier = Modifier, color: Color = Ink.ink, onClick: () -> Unit) {
    Box(modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
        .semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
        Icon(g, color = color)
    }
}

/**
 * A one-time note for a screen, lit by a little lantern: what this screen is and what to do here. «Понятно» puts it
 * away for good (Settings → «Показать подсказки заново» brings them back).
 */
@Composable
fun Hint(id: String, text: String, modifier: Modifier = Modifier) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val store = ctx.app.store
    val w by store.world.collectAsState()
    androidx.compose.animation.AnimatedVisibility(id !in w.settings.hints, modifier, enter = androidx.compose.animation.fadeIn(), exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.shrinkVertically()) {
        val lamp = remember { Art.get(ctx, "lamp_on") }
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Ink.veil.copy(alpha = 0.88f))
                .border(1.dp, Ink.ribbon.copy(alpha = 0.45f), RoundedCornerShape(14.dp)).padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (lamp != null) androidx.compose.foundation.Image(lamp, null, Modifier.size(26.dp))
            Text(text, Modifier.weight(1f).padding(start = 10.dp), style = Type.body.copy(fontSize = 14.sp, lineHeight = 19.sp, color = Ink.ink))
            TextAction(tr("Понятно", "Got it")) { store.hintSeen(id) }
        }
    }
}

/** A small lit pill over a painting: an icon (or a picture) and a word, easy to find with the eye. */
@Composable
fun Pill(text: String, modifier: Modifier = Modifier, glyph: Glyph? = null, picture: androidx.compose.ui.graphics.ImageBitmap? = null, color: Color = Ink.ink, onClick: () -> Unit) {
    Row(
        modifier.clip(RoundedCornerShape(22.dp)).background(Ink.veil.copy(alpha = 0.62f)).border(1.dp, Ink.ribbon.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
            .clickable(role = Role.Button, onClick = onClick).padding(start = 10.dp, end = 14.dp).height(40.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (glyph != null) Icon(glyph, Modifier.size(20.dp), color = Ink.ribbon)
        if (picture != null) androidx.compose.foundation.Image(picture, null, Modifier.size(24.dp))
        Spacer(Modifier.width(7.dp))
        Text(text, style = Type.body.copy(color = color, fontSize = 15.sp, lineHeight = 18.sp), maxLines = 1)
    }
}

@Composable
fun Gap(h: Dp) = Spacer(Modifier.height(h))

@Composable
fun Row2(content: @Composable () -> Unit) = Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) { content() }
