package app.pagewalker.data

import android.content.Context
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * The whole walker in one file (#17): walker.json with the steps, runs and formulars, and next to it the routes that
 * are not built in (opened from files, downloaded, made in the app) and the editor's drafts with their pictures. So a
 * move – to a new phone, or from the APK to the Google Play build – takes everything along.
 *
 * A backup is a zip; the plain walker.json of the older versions is still read.
 */
object Backup {
    private const val WORLD = "walker.json"
    private val DIRS = listOf("routes", "drafts")
    private const val MAX_BYTES = 400L * 1024 * 1024

    fun write(ctx: Context, world: String, out: OutputStream) {
        ZipOutputStream(out.buffered()).use { zip ->
            zip.putNextEntry(ZipEntry(WORLD)); zip.write(world.toByteArray()); zip.closeEntry()
            for (d in DIRS) {
                val root = File(ctx.filesDir, d)
                root.walkTopDown().filter { it.isFile && !it.name.endsWith(".tmp") }.forEach { f ->
                    zip.putNextEntry(ZipEntry("$d/" + f.relativeTo(root).invariantSeparatorsPath))
                    f.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        }
    }

    /** What a backup holds: the world's JSON, and a folder with the routes and drafts unpacked (null for an old JSON backup). */
    class Unpacked(val world: String, val files: File?)

    /** Reads a backup; null if it isn't one. The routes and drafts land in a folder in the cache, to be moved in by [moveIn]. */
    fun read(ctx: Context, input: InputStream): Unpacked? {
        val data = input.buffered()
        data.mark(4)
        val head = ByteArray(2).also { data.read(it) }
        data.reset()
        if (!(head[0] == 'P'.code.toByte() && head[1] == 'K'.code.toByte())) {
            return Unpacked(data.readBytes().decodeToString(), null)
        }
        val tmp = File(ctx.cacheDir, "restore-${System.nanoTime()}").apply { mkdirs() }
        var world: String? = null
        var size = 0L
        ZipInputStream(data).use { zip ->
            var e = zip.nextEntry
            while (e != null) {
                val name = e.name.replace('\\', '/').trimStart('/')
                if (!e.isDirectory && !name.contains("..")) {
                    if (name == WORLD) world = zip.readBytes().decodeToString()
                    else if (DIRS.any { name.startsWith("$it/") }) {
                        val f = File(tmp, name)
                        f.parentFile?.mkdirs()
                        f.outputStream().use { out ->
                            val buf = ByteArray(16 * 1024)
                            while (true) {
                                val n = zip.read(buf)
                                if (n < 0) break
                                size += n
                                if (size > MAX_BYTES) { tmp.deleteRecursively(); return null }
                                out.write(buf, 0, n)
                            }
                        }
                    }
                }
                e = zip.nextEntry
            }
        }
        val w = world ?: run { tmp.deleteRecursively(); return null }
        return Unpacked(w, tmp)
    }

    /**
     * Moves the unpacked routes and drafts into the app's files: a route or draft of the same name is replaced, the
     * others on the phone stay. Drafts point at their pictures by full path – those are set to this install's folder.
     */
    fun moveIn(ctx: Context, u: Unpacked) {
        val from = u.files ?: return
        try {
            for (d in DIRS) {
                val src = File(from, d)
                if (!src.isDirectory) continue
                val dst = File(ctx.filesDir, d).apply { mkdirs() }
                for (item in src.listFiles().orEmpty()) {
                    val to = File(dst, item.name)
                    to.deleteRecursively()
                    if (!item.renameTo(to)) item.copyRecursively(to, overwrite = true)
                }
            }
            val drafts = File(ctx.filesDir, "drafts")
            val here = "file://" + drafts.absolutePath + "/"
            drafts.listFiles().orEmpty().filter { it.isFile && it.name.endsWith(".json") }.forEach { f ->
                val text = f.readText()
                val fixed = text.replace(Regex("file://[^\"]*?/files/drafts/")) { here }
                if (fixed != text) f.writeText(fixed)
            }
        } finally {
            from.deleteRecursively()
        }
    }
}
