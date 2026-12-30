package app.pagewalker.share

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import app.pagewalker.R
import app.pagewalker.app
import app.pagewalker.data.Pictures
import app.pagewalker.domain.Route
import app.pagewalker.domain.RunState
import app.pagewalker.domain.Snapshot
import app.pagewalker.domain.Stats
import app.pagewalker.domain.World
import app.pagewalker.domain.dayOf
import app.pagewalker.domain.daysWord
import app.pagewalker.domain.dist
import app.pagewalker.domain.distU
import app.pagewalker.domain.num
import app.pagewalker.domain.stampDate
import app.pagewalker.domain.stagesWord
import app.pagewalker.domain.tr
import app.pagewalker.domain.unit
import app.pagewalker.ui.placeImage
import java.io.File

/** What a postcard shows. */
sealed interface Card {
    /** A stage of a run, with the date it was reached stamped on it. */
    data class Stage(val run: String, val i: Int) : Card
    /** A route walked to the end. */
    data class Finish(val run: String) : Card
    /** The diary: the streak and the last month in bars. */
    data object Diary : Card
}

/**
 * Postcards to send: painted edge to edge, the words in the dusk at the foot, a library stamp in the corner.
 * 1080 × 1350, the shape messengers and feeds show whole.
 */
object Postcard {
    const val W = 1080
    const val H = 1350
    private const val PAD = 72f

    private val IVORY = Color.rgb(0xED, 0xE5, 0xD4)
    private val SOFT = Color.argb(0xB0, 0xED, 0xE5, 0xD4)
    private val LAMP = Color.rgb(0xE0, 0xAE, 0x62)
    private val STAMP = Color.rgb(0xD9, 0x9A, 0x86)
    private val DUSK = Color.rgb(0x14, 0x16, 0x1B)

    private class Fonts(ctx: Context) {
        val serif: Typeface? = ResourcesCompat.getFont(ctx, R.font.literata_regular)
        val italic: Typeface? = ResourcesCompat.getFont(ctx, R.font.literata_display_italic)
        val display: Typeface? = ResourcesCompat.getFont(ctx, R.font.literata_display)
        val semi: Typeface? = ResourcesCompat.getFont(ctx, R.font.literata_semibold)
    }

    fun draw(ctx: Context, card: Card, w: World, snap: Snapshot): Bitmap? = runCatching {
        when (card) {
            is Card.Stage -> snap.of(card.run)?.let { stage(ctx, it, card.i, w.settings.cardText) }
            is Card.Finish -> snap.of(card.run)?.takeIf { it.finished }?.let { finish(ctx, it) }
            Card.Diary -> diary(ctx, w, snap)
        }
    }.getOrNull()

    /** The words that go with the picture in a messenger. */
    fun caption(card: Card, snap: Snapshot, onCard: Boolean = true): String = when (card) {
        is Card.Stage -> snap.of(card.run)?.let { s -> (if (onCard) "" else passage(s.route, card.i)).let { p -> if (p.isEmpty()) "" else "\n\n" + p }.let { tail -> tr("«${s.route.title.text}»: ${s.route.stages[card.i].title.text}", "“${s.route.title.text}”: ${s.route.stages[card.i].title.text}") + tail } }.orEmpty()
        is Card.Finish -> snap.of(card.run)?.let { s -> tr("Пройден маршрут «${s.route.title.text}» – ${distU(s.total)} пешком", "Walked “${s.route.title.text}” – ${distU(s.total)} on foot") }.orEmpty()
        Card.Diary -> tr("Мой дневник шагов в Книгоходцах", "My walking diary in Pagewalker")
    }

    /** A stage's whole passage with its source, for the message (#28). */
    fun passage(r: Route, i: Int): String = r.stages[i].let { st ->
        if (st.text.isBlank) "" else st.text.text.trim() + if (st.cite.isBlank) "" else "\n– " + st.cite.text
    }

    // ——— the three cards ———

    private fun stage(ctx: Context, s: RunState, i: Int, words: Boolean): Bitmap {
        val r = s.route
        val st = r.stages[i]
        val (bmp, c) = canvas()
        val f = Fonts(ctx)
        painting(ctx, c, r, st.image ?: placeImage(r, i))
        dusk(c, if (words) 0.35f else 0.6f)
        val label = paint(f.serif, 26f, LAMP).apply { letterSpacing = 0.14f }
        val title = paint(f.display, 70f, IVORY)
        val body = paint(f.italic, 36f, IVORY)
        val text = (if (words) st.text.text else "").let { if (it.length > 220) it.take(220).substringBeforeLast(' ') + "…" else it }
        val tl = layout(st.title.text, title, 2)
        val bl = layout(text, body, 5)
        val below = if (text.isBlank()) 0f else bl.height + 20f
        var y = H - PAD - 30f - 36f - below - tl.height - 50f
        c.drawText((r.title.text + " · " + distU(s.stageKm(i))).uppercase(), PAD, y + 26f, label)
        y += 50f
        c.save(); c.translate(PAD, y); tl.draw(c); c.restore()
        y += tl.height + 20f
        if (below > 0f) { c.save(); c.translate(PAD, y); bl.draw(c); c.restore() }
        s.reachedAt[i]?.let { stamp(c, f, if (i == 0) tr("ВЫДАНА", "ISSUED") else tr("ПРОЙДЕН", "REACHED"), stampDate(it), W - PAD - 95f, PAD + 115f, 95f, -9f) }
        foot(c, f)
        return bmp
    }

    private fun finish(ctx: Context, s: RunState): Bitmap {
        val r = s.route
        val (bmp, c) = canvas()
        val f = Fonts(ctx)
        painting(ctx, c, r, placeImage(r, r.stages.size - 1))
        dusk(c, 0.3f)
        val label = paint(f.serif, 26f, LAMP).apply { letterSpacing = 0.14f }
        val title = paint(f.display, 76f, IVORY)
        val author = paint(f.italic, 34f, SOFT)
        val days = (dayOf(s.finishedAt!!) - dayOf(s.run.startedAt) + 1).toInt()
        val tl = layout(r.title.text, title, 3)
        val figH = 150f
        var y = H - PAD - 60f - figH - 40f - (if (r.author.isBlank) 0f else 50f) - tl.height - 50f
        c.drawText(tr("МАРШРУТ ПРОЙДЕН", "WALKED TO THE END"), PAD, y + 26f, label)
        y += 50f
        c.save(); c.translate(PAD, y); tl.draw(c); c.restore()
        y += tl.height
        if (!r.author.isBlank) { c.drawText(r.author.text, PAD, y + 40f, author); y += 50f }
        y += 40f
        rule(c, y)
        figures(c, f, y + 30f, listOf(
            dist(s.total) to unit(),
            days.toString() to daysWord(days),
            (r.stages.size - 1).toString() to stagesWord(r.stages.size - 1),
        ))
        stamp(c, f, tr("ПРОЙДЕН", "WALKED"), stampDate(s.finishedAt), W - PAD - 110f, PAD + 130f, 110f, 10f)
        foot(c, f)
        return bmp
    }

    private fun diary(ctx: Context, w: World, snap: Snapshot): Bitmap {
        val st = Stats.of(w, ctx.app.store.today())
        val (bmp, c) = canvas()
        val f = Fonts(ctx)
        val s = snap.of(w.inHand?.id) ?: snap.runs.values.maxByOrNull { it.run.startedAt }
        val r = s?.route ?: ctx.app.library.now().values.firstOrNull { it.cover != null }
        if (r != null) painting(ctx, c, r, if (s != null) placeImage(r, s.current) else r.cover)
        dusk(c, 0.3f, 1.4f)
        val label = paint(f.serif, 26f, LAMP).apply { letterSpacing = 0.14f }
        val big = paint(f.display, 190f, IVORY)
        val head = paint(f.display, 52f, IVORY)
        val small = paint(f.serif, 30f, SOFT)

        var y = PAD + 30f
        c.drawText(tr("ДНЕВНИК ШАГОВ", "WALKING DIARY"), PAD, y, label)
        y += 190f
        val n = st.streak.toString()
        c.drawText(n, PAD - 6f, y, big)
        val nx = PAD + big.measureText(n) + 24f
        c.drawText(daysWord(st.streak), nx, y - 92f, head)
        c.drawText(tr("подряд", "in a row"), nx, y - 30f, head)
        y += 56f
        c.drawText(tr("Лучшая серия – ${st.best} ${daysWord(st.best)} · от ${num(st.goal)} шагов в день",
            "Best streak – ${st.best} ${daysWord(st.best)} · ${num(st.goal)} steps a day"), PAD, y, small)

        // the last thirty days, as lamplit bars
        val top = H * 0.52f
        val bottom = H - PAD - 60f - 150f - 70f
        bars(c, st, PAD, top, W - PAD, bottom)
        val y2 = bottom + 40f
        rule(c, y2)
        val month = (st.today - 29..st.today).sumOf { st.km(it) }
        figures(c, f, y2 + 30f, listOf(
            dist(month) to tr("${unit()} за 30 дней", "${unit()} in 30 days"),
            num(st.average(30)) to tr("шагов в день", "steps a day"),
            dist(st.totalKm) to tr("${unit()} всего", "${unit()} in all"),
        ))
        foot(c, f)
        return bmp
    }

    // ——— drawing ———

    private fun canvas(): Pair<Bitmap, Canvas> {
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        return bmp to Canvas(bmp).also { it.drawColor(DUSK) }
    }

    private fun painting(ctx: Context, c: Canvas, r: Route, path: String?) {
        val pic = Pictures.get(ctx.app.library, r, path, 1700) ?: return
        val dst = RectF(0f, 0f, W.toFloat(), H.toFloat())
        val k = maxOf(dst.width() / pic.width, dst.height() / pic.height)
        val sw = dst.width() / k
        val sh = dst.height() / k
        val src = Rect(((pic.width - sw) / 2).toInt(), ((pic.height - sh) / 3).toInt(), ((pic.width + sw) / 2).toInt(), ((pic.height - sh) / 3 + sh).toInt())
        c.drawBitmap(pic, src, dst, Paint(Paint.FILTER_BITMAP_FLAG))
    }

    /** The dusk rising from [from] (share of the height) to the foot; [top] darkens the sky as well. */
    private fun dusk(c: Canvas, from: Float, top: Float = 0f) {
        c.drawRect(0f, 0f, W.toFloat(), H * 0.25f, Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, H * 0.25f, Color.argb(0x90, 0x0D, 0x0F, 0x13), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        })
        if (top > 0f) c.drawColor(Color.argb((top * 120).toInt(), 0x0D, 0x0F, 0x13))
        c.drawRect(0f, H * from, W.toFloat(), H.toFloat(), Paint().apply {
            shader = LinearGradient(0f, H * from, 0f, H.toFloat(),
                intArrayOf(Color.TRANSPARENT, Color.argb(0xC8, 0x0D, 0x0F, 0x13), DUSK), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        })
    }

    private fun bars(c: Canvas, st: Stats, left: Float, top: Float, right: Float, bottom: Float) {
        val days = (st.today - 29..st.today).toList()
        val most = maxOf(st.goal * 1.25f, days.maxOf { st.steps(it) }.toFloat())
        val gap = 8f
        val bw = (right - left - gap * (days.size - 1)) / days.size
        val h = bottom - top
        val on = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = LAMP }
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(0x40, 0xE0, 0xAE, 0x62) }
        val off = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(0x70, 0xED, 0xE5, 0xD4) }
        for ((k, d) in days.withIndex()) {
            if (d < st.first) continue
            val v = st.steps(d)
            val x = left + k * (bw + gap)
            val bh = maxOf(6f, h * v / most)
            val rect = RectF(x, bottom - bh, x + bw, bottom)
            if (v >= st.goal) c.drawRoundRect(RectF(rect.left - 5f, rect.top - 5f, rect.right + 5f, rect.bottom), 12f, 12f, glow)
            c.drawRoundRect(rect, 7f, 7f, if (v >= st.goal) on else off)
        }
        // the goal, a dotted line
        val gy = bottom - h * st.goal / most
        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SOFT; strokeWidth = 3f; pathEffect = android.graphics.DashPathEffect(floatArrayOf(4f, 12f), 0f); strokeCap = Paint.Cap.ROUND }
        c.drawLine(left, gy, right, gy, dot)
    }

    private fun figures(c: Canvas, f: Fonts, y: Float, items: List<Pair<String, String>>) {
        val value = paint(f.display, 64f, IVORY)
        val word = paint(f.serif, 28f, SOFT)
        val cw = (W - 2 * PAD) / items.size
        for ((k, it) in items.withIndex()) {
            val x = PAD + k * cw
            c.drawText(it.first, x, y + 64f, value)
            c.drawText(it.second, x, y + 110f, word)
        }
    }

    private fun rule(c: Canvas, y: Float) = c.drawRect(PAD, y, W - PAD, y + 2f, Paint().apply { color = Color.argb(0x55, 0xED, 0xE5, 0xD4) })

    /** A round library stamp, a little crooked, as if pressed by hand. */
    private fun stamp(c: Canvas, f: Fonts, top: String, middle: String, cx: Float, cy: Float, r: Float, tilt: Float) {
        c.save()
        c.rotate(tilt, cx, cy)
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = STAMP; style = Paint.Style.STROKE; strokeWidth = 6f; alpha = 0xE0 }
        c.drawCircle(cx, cy, r, ring)
        c.drawCircle(cx, cy, r - 14f, ring.apply { strokeWidth = 3f; alpha = 0xA0 })
        val t = paint(f.semi, r * 0.2f, STAMP).apply { textAlign = Paint.Align.CENTER; letterSpacing = 0.08f }
        val m = paint(f.semi, r * 0.3f, STAMP).apply { textAlign = Paint.Align.CENTER }
        c.drawText(top, cx, cy - r * 0.12f, t)
        c.drawText(middle, cx, cy + r * 0.3f, m)
        c.restore()
    }

    private fun foot(c: Canvas, f: Fonts) =
        c.drawText(tr("Книгоходцы · шаг за шагом по книгам и тропам", "Pagewalker · step by step through books and trails"), PAD, H - PAD + 10f,
            paint(f.serif, 24f, Color.argb(0xA0, 0xED, 0xE5, 0xD4)))

    private fun paint(tf: Typeface?, size: Float, color: Int) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = tf; textSize = size; this.color = color }

    private fun layout(t: String, p: TextPaint, maxLines: Int): StaticLayout =
        StaticLayout.Builder.obtain(t, 0, t.length, p, (W - 2 * PAD).toInt()).setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 1.12f).setMaxLines(maxLines).setEllipsize(TextUtils.TruncateAt.END).build()

    // ——— sending ———

    fun share(ctx: Context, bmp: Bitmap, caption: String) {
        val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
        val f = File(dir, "pagewalker.jpg")
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        send(ctx, f, "image/jpeg", caption)
    }

    /** Into the phone's gallery, in Pictures/Pagewalker. False if it could not be written. */
    fun save(ctx: Context, bmp: Bitmap): Boolean {
        if (Build.VERSION.SDK_INT < 29) return false
        val v = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "pagewalker-${System.currentTimeMillis()}.jpg")
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Pagewalker")
        }
        val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v) ?: return false
        return runCatching { ctx.contentResolver.openOutputStream(uri)!!.use { bmp.compress(Bitmap.CompressFormat.JPEG, 94, it) } }.getOrDefault(false)
    }

    fun send(ctx: Context, f: File, mime: String, text: String) {
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
        val send = Intent(Intent.ACTION_SEND).setType(mime)
            .putExtra(Intent.EXTRA_STREAM, uri).putExtra(Intent.EXTRA_TEXT, text)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri(null, uri)
        ctx.startActivity(Intent.createChooser(send, tr("Поделиться", "Share")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
