package app.pagewalker.data

import android.content.Context
import android.net.Uri
import android.util.Log
import app.pagewalker.domain.Origin
import app.pagewalker.domain.Route
import app.pagewalker.domain.tr
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Every route the app knows: the built-in ones in the assets (assets/routes/<id>/route.json and its pictures), and the
 * installed ones in files/routes/<id>/ – downloaded from the catalogue, opened from a .pagewalk file, or made in the
 * app. A .pagewalk file is a zip with route.json at the top and the pictures it names.
 */
class Library(private val ctx: Context) {
    private val dir = File(ctx.filesDir, "routes").apply { mkdirs() }
    private val _routes = MutableStateFlow<Map<String, Route>>(emptyMap())
    val routes: StateFlow<Map<String, Route>> = _routes

    fun now() = _routes.value
    operator fun get(id: String) = _routes.value[id]

    @Synchronized
    fun reload() {
        val out = LinkedHashMap<String, Route>()
        val am = ctx.assets
        for (id in am.list("routes").orEmpty().sorted()) {
            runCatching {
                val text = am.open("routes/$id/route.json").bufferedReader().use { it.readText() }
                Route.parse(text, Origin.BUILTIN, "routes/$id")
            }.onSuccess { out[it.id] = it }.onFailure { Log.w(TAG, "asset $id", it) }
        }
        for (f in dir.listFiles().orEmpty().filter { it.isDirectory }.sortedBy { it.name }) {
            runCatching {
                val origin = if (File(f, ORIGIN).takeIf { it.exists() }?.readText()?.trim() == "catalog") Origin.CATALOG else Origin.USER
                val file = File(f, "route.json")
                // a route without a date counts as new from the day it came to this phone
                Route.parse(file.readText(), origin, f.absolutePath).let { r -> if (r.added > 0) r else r.copy(added = file.lastModified() / 86_400_000L) }
            }.onSuccess { if (it.id !in out) out[it.id] = it }.onFailure { Log.w(TAG, "file ${f.name}", it) }
        }
        _routes.value = out
    }

    /** A picture or other file of a route, or null. */
    fun open(r: Route, path: String): InputStream? = runCatching {
        if (path.contains("..")) return null
        if (r.origin == Origin.BUILTIN) ctx.assets.open("${r.dir}/$path") else File(r.dir, path).takeIf { it.isFile }?.inputStream()
    }.getOrNull()

    sealed interface Result {
        data class Ok(val route: Route) : Result
        data class Bad(val why: String) : Result
    }

    /** Unpacks a .pagewalk into files/routes/<id>; a newer copy of an installed route replaces it. */
    @Synchronized
    fun install(input: InputStream, origin: Origin): Result {
        val tmp = File(ctx.cacheDir, "unpack-${System.nanoTime()}").apply { mkdirs() }
        try {
            var size = 0L
            ZipInputStream(input.buffered()).use { zip ->
                var e: ZipEntry? = zip.nextEntry
                while (e != null) {
                    val name = e.name.replace('\\', '/').trimStart('/')
                    if (!e.isDirectory && SAFE.matches(name) && !name.contains("..")) {
                        val f = File(tmp, name)
                        f.parentFile?.mkdirs()
                        f.outputStream().use { out ->
                            val buf = ByteArray(16 * 1024)
                            while (true) {
                                val n = zip.read(buf)
                                if (n < 0) break
                                size += n
                                if (size > MAX_BYTES) return Result.Bad(tr("Файл слишком большой.", "The file is too big."))
                                out.write(buf, 0, n)
                            }
                        }
                    }
                    e = zip.nextEntry
                }
            }
            val json = File(tmp, "route.json")
            if (!json.isFile) return Result.Bad(tr("Это не маршрутная книжка: внутри нет route.json.", "This isn't a route file: there's no route.json inside."))
            val route = try {
                Route.parse(json.readText(), origin, "")
            } catch (t: Throwable) {
                return Result.Bad(t.message?.takeIf { it.length > 8 } ?: tr("В route.json ошибка.", "route.json has a mistake in it."))
            }
            if (now()[route.id]?.origin == Origin.BUILTIN) return Result.Bad(tr("Такой маршрут уже есть в приложении.", "This route is already in the app."))
            File(tmp, ORIGIN).writeText(if (origin == Origin.CATALOG) "catalog" else "user")
            val dst = File(dir, route.id)
            dst.deleteRecursively()
            if (!tmp.renameTo(dst)) { tmp.copyRecursively(dst, overwrite = true) }
            reload()
            return now()[route.id]?.let { Result.Ok(it) } ?: Result.Bad(tr("Не удалось сохранить маршрут.", "Couldn't save the route."))
        } catch (t: Throwable) {
            Log.w(TAG, "install", t)
            return Result.Bad(tr("Не получилось открыть файл.", "Couldn't open the file."))
        } finally {
            tmp.deleteRecursively()
        }
    }

    /**
     * Saves a route made in the app. [pictures] are stage index → a picture the walker chose (content uri); a stage
     * keeps its old picture when it has none here.
     */
    @Synchronized
    fun saveOwn(route: Route, pictures: Map<Int, Uri>, cover: Uri?, map: Uri? = null): Result {
        Route.check(route)?.let { return Result.Bad(it) }
        val dst = File(dir, route.id).apply { mkdirs() }
        File(dst, "img").mkdirs()
        var r = route
        val stages = r.stages.mapIndexed { i, s ->
            val uri = pictures[i] ?: return@mapIndexed s
            val name = "img/${i + 1}-${System.currentTimeMillis() % 100000}.jpg"
            if (copyPicture(uri, File(dst, name))) s.copy(image = name) else s
        }
        r = r.copy(stages = stages)
        if (cover != null) {
            val name = "cover-${System.currentTimeMillis() % 100000}.jpg"
            if (copyPicture(cover, File(dst, name))) r = r.copy(cover = name)
        }
        if (map != null) {
            val name = "map-${System.currentTimeMillis() % 100000}.jpg"
            if (!copyPicture(map, File(dst, name))) return Result.Bad(tr("Не удалось прочитать картинку карты.", "Couldn't read the map's picture."))
            r = r.copy(map = (r.map ?: app.pagewalker.domain.RouteMap(null, emptyList())).copy(image = name))
        }
        File(dst, "route.json").writeText(Route.write(r))
        File(dst, ORIGIN).writeText("user")
        // pictures no stage names any more
        val used = (r.stages.mapNotNull { it.image } + listOfNotNull(r.cover, r.map?.image)).toSet()
        File(dst, "img").listFiles()?.forEach { if ("img/${it.name}" !in used) it.delete() }
        dst.listFiles()?.forEach { if (it.isFile && (it.name.startsWith("cover") || it.name.startsWith("map")) && it.name !in used) it.delete() }
        reload()
        return now()[r.id]?.let { Result.Ok(it) } ?: Result.Bad(tr("Не удалось сохранить маршрут.", "Couldn't save the route."))
    }

    /** A picture from the phone, made smaller (long side 1600 px) and saved as JPEG. */
    private fun copyPicture(uri: Uri, to: File): Boolean = runCatching {
        val bmp = Pictures.decode(ctx, uri, 1600) ?: return false
        to.outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 86, it) }
        true
    }.getOrDefault(false)

    /** Packs an installed or built-in route into a .pagewalk file in the cache, for sharing. */
    fun export(r: Route): File {
        val out = File(ctx.cacheDir, "share").apply { mkdirs() }.let { File(it, "${r.id}.pagewalk") }
        ZipOutputStream(out.outputStream().buffered()).use { zip ->
            val files = (listOf("route.json") + listOfNotNull(r.cover, r.map?.image) + r.stages.mapNotNull { it.image }).distinct()
            for (f in files) {
                val input = open(r, f) ?: continue
                zip.putNextEntry(ZipEntry(f))
                input.use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
        return out
    }

    @Synchronized
    fun delete(id: String) {
        val r = now()[id] ?: return
        if (r.origin == Origin.BUILTIN) return
        File(dir, id).deleteRecursively()
        reload()
    }

    companion object {
        private const val TAG = "Library"
        private const val ORIGIN = ".origin"
        private const val MAX_BYTES = 40L * 1024 * 1024
        private val SAFE = Regex("[A-Za-z0-9_./-]{1,120}")
    }
}
