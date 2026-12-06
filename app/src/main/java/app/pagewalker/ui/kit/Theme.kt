package app.pagewalker.ui.kit

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.pagewalker.R
import app.pagewalker.domain.Kind

/**
 * Dusk colours: the app lives inside paintings, so around them it is evening – a deep blue-black room, warm
 * lamplight for what matters, moonlit ivory for the words. Or, with the light theme (#1), a reading room by day:
 * warm paper, brown ink, the lamplight deepened to amber so it still reads. Names kept from the page: [paper] is
 * the ground, [ink] is what is written on it.
 */
object Ink {
    /** The light theme is on; read by every colour below, so the whole app follows it. */
    var light by mutableStateOf(false)

    private fun pick(dark: Long, day: Long) = Color(if (light) day else dark)

    val paper get() = pick(0xFF14161B, 0xFFF4EEE2)
    val paperDeep get() = pick(0xFF1E2128, 0xFFE9E0CF)
    val paperEdge get() = pick(0xFF363B46, 0xFFCFC2AA)
    val ink get() = pick(0xFFEDE5D4, 0xFF2B2620)
    val inkSoft get() = pick(0xFFB4AB9A, 0xFF5F574B)
    val inkFaint get() = pick(0xFF7A756B, 0xFF8F8677)
    /** Lamplight: the one warm accent. */
    val ribbon get() = pick(0xFFE0AE62, 0xFFA2641C)
    val indigo get() = pick(0xFF8EA2C6, 0xFF4A5F86)
    val sage get() = pick(0xFFA3B993, 0xFF5D7A4C)
    val ochre get() = ribbon
    val stamp get() = pick(0xFFD99A86, 0xFFA5503A)
    val shadow get() = pick(0x66000000, 0x33000000)
    /** Over paintings: the veil under words (dark at dusk, paper by day). */
    val veil get() = pick(0xFF0D0F13, 0xFFF4EEE2)
    /** A dusk that stays dusk in both themes: over the painted map, whose road and lamps are light. */
    val dusk = Color(0xFF0D0F13)
    /** Text on [ribbon]. */
    val onRibbon get() = pick(0xFF14161B, 0xFFFFF8EC)

    /** The cloth of a binding, by shelf. */
    fun cloth(k: Kind) = when (k) {
        Kind.NOVEL -> Color(0xFF34405A)
        Kind.GUIDE -> Color(0xFF5C3A33)
        Kind.CHRONICLE -> Color(0xFF4A3B2E)
        Kind.LEGEND -> Color(0xFF34493A)
        Kind.GAME -> Color(0xFF4B3A55)
        Kind.FILM -> Color(0xFF5B2F35)
        Kind.SERIES -> Color(0xFF2F4A55)
        Kind.HOMEMADE -> Color(0xFF5A4C3A)
    }
}

object Type {
    val display = FontFamily(
        Font(R.font.literata_display, FontWeight.SemiBold),
        Font(R.font.literata_display, FontWeight.Bold),
        Font(R.font.literata_display_italic, FontWeight.Normal, FontStyle.Italic),
    )
    val serif = FontFamily(
        Font(R.font.literata_regular),
        Font(R.font.literata_italic, style = FontStyle.Italic),
        Font(R.font.literata_semibold, FontWeight.SemiBold),
        Font(R.font.literata_semibold, FontWeight.Bold),
    )

    val title get() = TextStyle(fontFamily = display, fontWeight = FontWeight.SemiBold, fontSize = 28.sp, lineHeight = 33.sp, color = Ink.ink)
    val head get() = TextStyle(fontFamily = display, fontWeight = FontWeight.SemiBold, fontSize = 21.sp, lineHeight = 26.sp, color = Ink.ink)
    val label get() = TextStyle(fontFamily = serif, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.6.sp, color = Ink.inkSoft)
    val body get() = TextStyle(fontFamily = serif, fontSize = 16.sp, lineHeight = 25.sp, color = Ink.ink)
    val quote get() = TextStyle(fontFamily = display, fontStyle = FontStyle.Italic, fontSize = 19.sp, lineHeight = 28.sp, color = Ink.ink)
    val small get() = TextStyle(fontFamily = serif, fontSize = 13.sp, lineHeight = 18.sp, color = Ink.inkSoft)
    val number get() = TextStyle(fontFamily = display, fontWeight = FontWeight.SemiBold, fontSize = 26.sp, lineHeight = 30.sp, color = Ink.ink)
}

@Composable
fun PagewalkerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = (if (Ink.light) lightColorScheme(
            primary = Ink.ribbon, onPrimary = Ink.onRibbon, surfaceContainerHighest = Ink.paperDeep, secondary = Ink.indigo, background = Ink.paper, surface = Ink.paper,
            onBackground = Ink.ink, onSurface = Ink.ink, surfaceVariant = Ink.paperDeep, outline = Ink.paperEdge,
            surfaceContainerLow = Ink.paper, surfaceContainer = Ink.paper, surfaceContainerHigh = Ink.paper,
        ) else darkColorScheme(
            primary = Ink.ribbon, onPrimary = Ink.paper, surfaceContainerHighest = Ink.paperDeep, secondary = Ink.indigo, background = Ink.paper, surface = Ink.paper,
            onBackground = Ink.ink, onSurface = Ink.ink, surfaceVariant = Ink.paperDeep, outline = Ink.paperEdge,
            surfaceContainerLow = Ink.paper, surfaceContainer = Ink.paper, surfaceContainerHigh = Ink.paper,
        )),
        content = content,
    )
}
