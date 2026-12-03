package app.pagewalker.ui.kit

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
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
 * lamplight for what matters, moonlit ivory for the words. Names kept from the page: [paper] is the ground,
 * [ink] is what is written on it.
 */
object Ink {
    val paper = Color(0xFF14161B)
    val paperDeep = Color(0xFF1E2128)
    val paperEdge = Color(0xFF363B46)
    val ink = Color(0xFFEDE5D4)
    val inkSoft = Color(0xFFB4AB9A)
    val inkFaint = Color(0xFF7A756B)
    /** Lamplight: the one warm accent. */
    val ribbon = Color(0xFFE0AE62)
    val indigo = Color(0xFF8EA2C6)
    val sage = Color(0xFFA3B993)
    val ochre = Color(0xFFE0AE62)
    val stamp = Color(0xFFD99A86)
    val shadow = Color(0x66000000)
    /** Over paintings: the dark veil under words. */
    val veil = Color(0xFF0D0F13)

    /** The cloth of a binding, by shelf. */
    fun cloth(k: Kind) = when (k) {
        Kind.NOVEL -> Color(0xFF34405A)
        Kind.GUIDE -> Color(0xFF5C3A33)
        Kind.CHRONICLE -> Color(0xFF4A3B2E)
        Kind.LEGEND -> Color(0xFF34493A)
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

    val title = TextStyle(fontFamily = display, fontWeight = FontWeight.SemiBold, fontSize = 28.sp, lineHeight = 33.sp, color = Ink.ink)
    val head = TextStyle(fontFamily = display, fontWeight = FontWeight.SemiBold, fontSize = 21.sp, lineHeight = 26.sp, color = Ink.ink)
    val label = TextStyle(fontFamily = serif, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.6.sp, color = Ink.inkSoft)
    val body = TextStyle(fontFamily = serif, fontSize = 16.sp, lineHeight = 25.sp, color = Ink.ink)
    val quote = TextStyle(fontFamily = display, fontStyle = FontStyle.Italic, fontSize = 19.sp, lineHeight = 28.sp, color = Ink.ink)
    val small = TextStyle(fontFamily = serif, fontSize = 13.sp, lineHeight = 18.sp, color = Ink.inkSoft)
    val number = TextStyle(fontFamily = display, fontWeight = FontWeight.SemiBold, fontSize = 26.sp, lineHeight = 30.sp, color = Ink.ink)
}

@Composable
fun PagewalkerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Ink.ribbon, onPrimary = Ink.paper, surfaceContainerHighest = Ink.paperDeep, secondary = Ink.indigo, background = Ink.paper, surface = Ink.paper,
            onBackground = Ink.ink, onSurface = Ink.ink, surfaceVariant = Ink.paperDeep, outline = Ink.paperEdge,
            surfaceContainerLow = Ink.paper, surfaceContainer = Ink.paper, surfaceContainerHigh = Ink.paper,
        ),
        content = content,
    )
}
