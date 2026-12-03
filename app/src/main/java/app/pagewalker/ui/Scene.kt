package app.pagewalker.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import app.pagewalker.domain.Route
import app.pagewalker.domain.RunState
import app.pagewalker.ui.kit.Ink
import app.pagewalker.ui.kit.RoutePic
import app.pagewalker.ui.kit.Still
import java.time.LocalTime

/** The light of the walker's own hour, laid over the painting. */
enum class Hour { MORNING, DAY, EVENING, NIGHT;
    companion object {
        fun now(h: Int = LocalTime.now().hour) = when (h) {
            in 5..9 -> MORNING
            in 10..16 -> DAY
            in 17..20 -> EVENING
            else -> NIGHT
        }
    }
}

/** The picture of where the walker is: the last stage reached that has one, else the cover. */
fun placeImage(r: Route, stage: Int): String? =
    (stage downTo 0).firstNotNullOfOrNull { r.stages.getOrNull(it)?.image } ?: r.stages.firstNotNullOfOrNull { it.image } ?: r.cover

/**
 * A painting that fills the screen and breathes: a very slow drift (the walker moves through it), the colour of
 * the hour over it, a little haze crossing, and a veil darkening into the ground at the bottom for the words.
 */
@Composable
fun Scene(r: Route, image: String?, modifier: Modifier = Modifier, hour: Hour = Hour.now(), veil: Float = 0.62f, fadeFrom: Float = 0.42f, content: @Composable BoxScope.() -> Unit = {}) {
    val t = rememberInfiniteTransition(label = "scene")
    val drift by if (Still.on) androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0.5f) }
    else t.animateFloat(0f, 1f, infiniteRepeatable(tween(60_000, easing = LinearEasing), RepeatMode.Reverse), label = "drift")
    val haze by if (Still.on) androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0.3f) }
    else t.animateFloat(0f, 1f, infiniteRepeatable(tween(90_000, easing = LinearEasing)), label = "haze")

    Box(modifier.clipToBounds()) {
        RoutePic(
            r, image,
            Modifier.fillMaxSize().graphicsLayer {
                val k = 1.06f + 0.05f * drift
                scaleX = k; scaleY = k
                translationX = (drift - 0.5f) * size.width * 0.03f
                translationY = (0.5f - drift) * size.height * 0.015f
            }.drawWithContent {
                drawContent()
                when (hour) {
                    Hour.MORNING -> drawRect(Color(0xFFFFD9A0).copy(alpha = 0.12f), blendMode = BlendMode.Softlight)
                    Hour.DAY -> Unit
                    Hour.EVENING -> {
                        drawRect(Color(0xFFE08A4F).copy(alpha = 0.22f), blendMode = BlendMode.Softlight)
                        drawRect(Color(0xFF2A1A2E).copy(alpha = 0.18f))
                    }
                    Hour.NIGHT -> {
                        drawRect(Color(0xFF1B2A4A).copy(alpha = 0.45f), blendMode = BlendMode.Multiply)
                        drawRect(Color(0xFF0A0F1C).copy(alpha = 0.25f))
                    }
                }
            },
            maxSide = 1700,
        )
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            // haze: two soft banks drifting across the middle distance
            val hazeColor = if (hour == Hour.NIGHT) Color(0xFF9FB0D0) else Color(0xFFF3E6CF)
            for (k in 0..1) {
                val x = ((haze + k * 0.5f) % 1f) * w * 1.6f - w * 0.3f
                drawCircle(Brush.radialGradient(listOf(hazeColor.copy(alpha = 0.10f), Color.Transparent), Offset(x, h * (0.42f + 0.08f * k)), w * 0.55f),
                    w * 0.55f, Offset(x, h * (0.42f + 0.08f * k)))
            }
            // the top darkened a little for the status bar and the title
            drawRect(Brush.verticalGradient(listOf(Ink.veil.copy(alpha = 0.55f), Color.Transparent), 0f, h * 0.22f))
            // the ground fades into the dusk where the words lie
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, Ink.veil.copy(alpha = veil), Ink.paper), h * fadeFrom, h))
        }
        content()
    }
}

/**
 * The road as one line under the painting: stages as marks spaced by distance, the walked part in lamplight,
 * a glowing point where the walker is, and a hollow ring for the hero.
 */
@Composable
fun Trail(s: RunState, heroKm: Double?, modifier: Modifier = Modifier) {
    val d = LocalDensity.current.density
    val r = s.route
    Canvas(modifier) {
        val pad = 8 * d
        val y = size.height / 2
        val w = size.width - pad * 2
        fun x(km: Double) = pad + (km / s.total).toFloat().coerceIn(0f, 1f) * w
        drawLine(Ink.ink.copy(alpha = 0.35f), Offset(pad, y), Offset(pad + w, y), 1.6f * d, StrokeCap.Round,
            PathEffect.dashPathEffect(floatArrayOf(4 * d, 4 * d)))
        drawLine(Ink.ribbon, Offset(pad, y), Offset(x(s.km), y), 2.6f * d, StrokeCap.Round)
        var last = -1e9f
        for (i in r.stages.indices) {
            val o = Offset(x(s.stageKm(i)), y)
            if (o.x - last < 9 * d && i != r.stages.lastIndex) continue
            last = o.x
            val done = s.reachedAt[i] != null
            drawCircle(Ink.paper, 4.5f * d, o)
            drawCircle(if (done) Ink.ribbon else Ink.ink.copy(alpha = 0.55f), 4.5f * d, o, style = Stroke(1.5f * d))
            if (done) drawCircle(Ink.ribbon, 2.4f * d, o)
        }
        heroKm?.takeIf { it < s.total && !s.finished }?.let { drawCircle(Ink.ink.copy(alpha = 0.8f), 6.5f * d, Offset(x(it), y), style = Stroke(1.4f * d)) }
        if (!s.finished) {
            val o = Offset(x(s.km), y)
            drawCircle(Brush.radialGradient(listOf(Ink.ribbon.copy(alpha = 0.55f), Color.Transparent), o, 16 * d), 16 * d, o)
            drawCircle(Ink.ribbon, 5 * d, o)
        }
    }
}
