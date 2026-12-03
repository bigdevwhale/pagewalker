package app.pagewalker.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** The app speaks Russian or English; set from the app's locale on start. */
object Lang {
    @Volatile var ru = true
    /** Distances in miles instead of kilometres. */
    @Volatile var miles = false
}

fun tr(ru: String, en: String) = if (Lang.ru) ru else en

/** Russian plural: 1 день, 2 дня, 5 дней. */
fun plural(n: Int, one: String, few: String, many: String): String {
    val a = abs(n) % 100
    val b = a % 10
    return when {
        a in 11..14 -> many
        b == 1 -> one
        b in 2..4 -> few
        else -> many
    }
}

fun daysWord(n: Int) = if (Lang.ru) plural(n, "день", "дня", "дней") else if (n == 1) "day" else "days"
fun stagesWord(n: Int) = if (Lang.ru) plural(n, "этап", "этапа", "этапов") else if (n == 1) "stage" else "stages"
fun booksWord(n: Int) = if (Lang.ru) plural(n, "маршрут", "маршрута", "маршрутов") else if (n == 1) "route" else "routes"

/** 12 345 with a thin space, as in print. */
fun num(n: Int): String {
    val s = abs(n).toString().reversed().chunked(3).joinToString(" ").reversed()
    return if (n < 0) "−$s" else s
}

private const val MILE = 1.609344

/** A distance in the chosen unit, without the unit: «6,2», «48», «1 240». */
fun dist(km: Double): String {
    val v = if (Lang.miles) km / MILE else km
    val comma = if (Lang.ru) "," else "."
    return when {
        v < 10 -> {
            val t = (v * 10).roundToInt()
            "${t / 10}$comma${t % 10}"
        }
        else -> num(v.roundToInt())
    }
}

fun unit(): String = if (Lang.miles) tr("ми", "mi") else tr("км", "km")

/** «6,2 км». */
fun distU(km: Double) = dist(km) + " " + unit()

/** «2 декабря» / "2 December". */
fun date(day: Long): String {
    val d = LocalDate.ofEpochDay(day)
    return if (Lang.ru) "${d.dayOfMonth} " + RU_MONTHS[d.monthValue - 1]
    else "${d.dayOfMonth} " + d.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
}

/** «2.12.26» – the way a library stamp prints it. */
fun stampDate(ms: Long): String {
    val d = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate()
    return "%d.%02d.%02d".format(d.dayOfMonth, d.monthValue, d.year % 100)
}

fun dayOf(ms: Long): Long = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()

private val RU_MONTHS = listOf("января", "февраля", "марта", "апреля", "мая", "июня", "июля", "августа", "сентября", "октября", "ноября", "декабря")

fun roman(n: Int): String {
    val v = listOf(1000 to "M", 900 to "CM", 500 to "D", 400 to "CD", 100 to "C", 90 to "XC", 50 to "L", 40 to "XL", 10 to "X", 9 to "IX", 5 to "V", 4 to "IV", 1 to "I")
    var k = n
    val sb = StringBuilder()
    for ((a, s) in v) while (k >= a) { sb.append(s); k -= a }
    return sb.toString()
}
