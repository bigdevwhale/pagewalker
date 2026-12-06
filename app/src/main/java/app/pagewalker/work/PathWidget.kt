package app.pagewalker.work

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path as GPath
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Bundle
import android.text.TextPaint
import android.text.TextUtils
import android.widget.RemoteViews
import androidx.core.content.res.ResourcesCompat
import app.pagewalker.MainActivity
import app.pagewalker.R
import app.pagewalker.app
import app.pagewalker.data.Pictures
import app.pagewalker.domain.distU
import app.pagewalker.domain.leftU
import app.pagewalker.domain.num
import app.pagewalker.domain.tr
import app.pagewalker.ui.placeImage

/**
 * The road on the home screen (#2): the painting of where the walker is, the book in hand above, today's steps and
 * how far it is to the next stage below, with a thin lamplit line filling up to it. Drawn as one picture, so it looks
 * like the app and not like a notification; a tap opens the app.
 */
class PathWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        for (id in ids) draw(context, manager, id)
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) { draw(context, manager, id) }

    companion object {
        private val DUSK = 0xFF14161B.toInt(); private val VEIL = 0xFF0D0F13.toInt()
        private val IVORY = 0xFFEDE5D4.toInt(); private val SOFT = 0xFFB4AB9A.toInt(); private val LAMP = 0xFFE0AE62.toInt()

        /** Draws every widget on the home screen again; called when the steps or the route change. */
        fun refresh(context: Context) = runCatching {
            val m = AppWidgetManager.getInstance(context)
            for (id in m.getAppWidgetIds(ComponentName(context, PathWidget::class.java))) draw(context, m, id)
        }

        private fun draw(context: Context, m: AppWidgetManager, id: Int) = runCatching {
            val o = m.getAppWidgetOptions(id)
            // in portrait a widget is its minimum width by its maximum height
            val wDp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).takeIf { it > 0 } ?: 250
            val hDp = (o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: 120).coerceAtMost(wDp * 3 / 2)
            val rv = RemoteViews(context.packageName, R.layout.widget_path)
            val (bmp, said) = picture(context, wDp, hDp)
            rv.setImageViewBitmap(R.id.widget_image, bmp)
            rv.setContentDescription(R.id.widget_image, said)
            val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            rv.setOnClickPendingIntent(R.id.widget_image, open)
            m.updateAppWidget(id, rv)
        }

        /** The widget's picture for [wDp] by [hDp], and what it says, for TalkBack. */
        fun picture(context: Context, wDp: Int, hDp: Int): Pair<Bitmap, String> {
            val k = minOf(context.resources.displayMetrics.density, 2.5f)
            val w = (wDp * k).toInt().coerceAtLeast(60); val h = (hDp * k).toInt().coerceAtLeast(40)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            fun dp(v: Float) = v * k
            fun font(r: Int): Typeface = ResourcesCompat.getFont(context, r) ?: Typeface.SERIF

            val a = context.app
            val world = a.store.now()
            val snap = a.snapshot()
            val st = snap.of(world.inHand?.id)
            val begun = world.start >= 0

            // the card: rounded, the painting cropped to fill it, dusk falling at the top and the bottom
            val r = dp(20f)
            val card = RectF(0f, 0f, w.toFloat(), h.toFloat())
            c.save(); c.clipPath(GPath().apply { addRoundRect(card, r, r, GPath.Direction.CW) })
            c.drawColor(DUSK)
            st?.let { s -> Pictures.get(a.library, s.route, placeImage(s.route, s.current), 900) }?.let { pic ->
                val scale = maxOf(w.toFloat() / pic.width, h.toFloat() / pic.height)
                val sw = (w / scale).toInt(); val sh = (h / scale).toInt()
                val sx = (pic.width - sw) / 2; val sy = ((pic.height - sh) * 0.4f).toInt()
                c.drawBitmap(pic, Rect(sx, sy, sx + sw, sy + sh), card, Paint(Paint.FILTER_BITMAP_FLAG))
            }
            c.drawRect(card, Paint().apply { shader = LinearGradient(0f, 0f, 0f, h * .35f, (VEIL and 0xFFFFFF) or (0x99 shl 24), 0, Shader.TileMode.CLAMP) })
            c.drawRect(card, Paint().apply { shader = LinearGradient(0f, h * .35f, 0f, h.toFloat(), 0, (VEIL and 0xFFFFFF) or (0xE6 shl 24), Shader.TileMode.CLAMP) })
            c.restore()
            c.drawRoundRect(RectF(dp(.5f), dp(.5f), w - dp(.5f), h - dp(.5f)), r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = (LAMP and 0xFFFFFF) or (0x55 shl 24); strokeWidth = dp(1f) })

            val pad = dp(if (hDp < 90) 12f else 16f)
            val room = w - 2 * pad
            val label = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = font(R.font.literata_semibold); color = LAMP; textSize = dp(11f); letterSpacing = .1f; setShadowLayer(dp(4f), 0f, dp(1f), 0xCC000000.toInt()) }
            val big = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = font(R.font.literata_display); color = IVORY; textSize = dp(if (hDp >= 100) 28f else 22f); setShadowLayer(dp(6f), 0f, dp(1f), 0xCC000000.toInt()) }
            val of = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = font(R.font.literata_regular); color = SOFT; textSize = dp(13f) }
            val small = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = font(R.font.literata_italic); color = IVORY; textSize = dp(13f); setShadowLayer(dp(4f), 0f, dp(1f), 0xCC000000.toInt()) }
            fun fit(t: String, p: TextPaint) = TextUtils.ellipsize(t, p, room, TextUtils.TruncateAt.END).toString()

            if (!begun || st == null) {
                val t = if (!begun) tr("Откройте Книгоходцев, чтобы начать путь", "Open Pagewalker to set out")
                else tr("Выберите книгу на полке", "Choose a book on the shelf")
                c.drawText(fit(t, small), pad, h / 2f + small.textSize / 3, small)
                return bmp to t
            }

            // the book in hand, at the top
            c.drawText(fit(st.route.title.text.uppercase(), label), pad, pad + label.textSize * .85f, label)

            // at the bottom, up from the edge: the line, the bar, the number
            val line = when {
                st.finished -> tr("Маршрут пройден", "The route is walked")
                else -> tr("${leftU(st.toNext)} до «${st.route.stages[st.next!!].title.text}»", "${leftU(st.toNext)} to “${st.route.stages[st.next!!].title.text}”")
            }
            val steps = world.steps(a.store.today())
            var y = h - pad
            val showLine = hDp >= 80
            if (showLine) { c.drawText(fit(line, small), pad, y - small.descent(), small); y -= small.textSize + dp(8f) }
            // the stretch to the next stage, a thin lamplit line
            val bar = dp(4f)
            val from = st.stageKm(st.current); val to = st.next?.let { st.stageKm(it) } ?: st.total
            val f = if (st.finished || to <= from) 1f else ((st.km - from) / (to - from)).toFloat().coerceIn(0f, 1f)
            val track = RectF(pad, y - bar, w - pad, y)
            c.drawRoundRect(track, bar / 2, bar / 2, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = (IVORY and 0xFFFFFF) or (0x40 shl 24) })
            if (f > 0f) c.drawRoundRect(RectF(pad, y - bar, pad + maxOf(bar, room * f), y), bar / 2, bar / 2, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = LAMP })
            y -= bar + dp(8f)
            val n = num(steps)
            val tail = " " + tr("шагов сегодня", "steps today")
            val need = big.measureText(n) + of.measureText(tail)
            if (need > room) { val s = maxOf(.7f, room / need); big.textSize *= s; of.textSize *= s }
            c.drawText(n, pad, y - big.descent(), big)
            val nx = pad + big.measureText(n)
            if (nx + of.measureText(tail) <= w - pad) c.drawText(tail, nx, y - big.descent(), of.apply { color = IVORY; setShadowLayer(dp(4f), 0f, dp(1f), 0xCC000000.toInt()) })
            return bmp to "${st.route.title.text}. ${tr("Сегодня", "Today")} $n ${tr("шагов", "steps")}. $line"
        }
    }
}
