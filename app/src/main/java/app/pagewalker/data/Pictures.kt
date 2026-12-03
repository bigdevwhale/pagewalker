package app.pagewalker.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import app.pagewalker.domain.Route
import java.io.InputStream

/** Route pictures, decoded no bigger than needed and kept in a small cache. */
object Pictures {
    private val cache = object : LruCache<String, Bitmap>(48 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    fun get(lib: Library, r: Route, path: String?, maxSide: Int): Bitmap? {
        if (path.isNullOrBlank()) return null
        val key = "${r.dir}|$path|$maxSide|${r.version}"
        cache.get(key)?.let { return it }
        val bmp = sampled({ lib.open(r, path) }, maxSide) ?: return null
        cache.put(key, bmp)
        return bmp
    }

    fun clear() = cache.evictAll()

    fun decode(ctx: Context, uri: Uri, maxSide: Int): Bitmap? = sampled({ ctx.contentResolver.openInputStream(uri) }, maxSide)

    private fun sampled(open: () -> InputStream?, maxSide: Int): Bitmap? = runCatching {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        (open() ?: return null).use { BitmapFactory.decodeStream(it, null, o) }
        if (o.outWidth <= 0) return null
        var s = 1
        while (maxOf(o.outWidth, o.outHeight) / (s * 2) >= maxSide) s *= 2
        open()?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = s }) }
    }.getOrNull()
}
