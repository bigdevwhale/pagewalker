package app.pagewalker.data

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import java.io.File

/**
 * Routes being written (#4): the editor keeps what is typed here as it goes, so leaving the app – or the phone
 * closing it in the background – loses nothing. A draft is a small JSON file and the pictures picked for it, copied
 * at once (a gallery link stops working once the app is gone). A new route's draft stands on the homemade shelf
 * until it is put on the shelf for real; a draft of a route already there is picked up again by «Изменить».
 */
class Drafts(ctx: Context) {
    @Serializable
    data class Stage(val km: String = "", val title: String = "", val text: String = "", val note: String = "", val image: String? = null, val pick: String? = null,
        val cite: String = "", val day: Double? = null,
        /** Where the stage stands on the map, 0..1, and the bends of the road to the next one (#24). */
        val x: Float? = null, val y: Float? = null, val bends: List<Float> = emptyList())

    @Serializable
    data class Doc(
        val id: String,
        val title: String = "",
        val author: String = "",
        val about: String = "",
        val kind: String = "homemade",
        val basis: String = "author",
        val days: String = "",
        /** A picked cover, as a file uri in the draft's folder. */
        val cover: String? = null,
        val stages: List<Stage> = emptyList(),
        /** A picked map, as a file uri in the draft's folder; "" – the route's own map was taken away. */
        val map: String? = null,
        /** The shorter editions chosen by hand; null – by the length. */
        val shorter: List<Int>? = null,
        /** What the notes are called (#27). */
        val noteTitle: String? = null,
        val at: Long = 0,
    )

    private val dir = File(ctx.filesDir, "drafts").apply { mkdirs() }
    private val _all = MutableStateFlow<List<Doc>>(emptyList())
    /** Every draft, the latest first. */
    val all: StateFlow<List<Doc>> = _all

    init { reload() }

    operator fun get(id: String): Doc? = _all.value.firstOrNull { it.id == id }

    @Synchronized
    fun reload() {
        _all.value = dir.listFiles().orEmpty().filter { it.isFile && it.name.endsWith(".json") }.mapNotNull { f ->
            runCatching { Store.JSON.decodeFromString(Doc.serializer(), f.readText()) }.onFailure { Log.w(TAG, f.name, it) }.getOrNull()
        }.sortedByDescending { it.at }
    }

    @Synchronized
    fun save(d: Doc) {
        if (!SAFE.matches(d.id)) return
        val doc = d.copy(at = System.currentTimeMillis())
        val file = File(dir, "${d.id}.json")
        val tmp = File(dir, "${d.id}.json.tmp")
        tmp.writeText(Store.JSON.encodeToString(Doc.serializer(), doc))
        if (!tmp.renameTo(file)) { file.writeText(tmp.readText()); tmp.delete() }
        _all.value = (listOf(doc) + _all.value.filter { it.id != d.id }).sortedByDescending { it.at }
    }

    @Synchronized
    fun drop(id: String) {
        if (!SAFE.matches(id)) return
        File(dir, "$id.json").delete()
        File(dir, id).deleteRecursively()
        _all.value = _all.value.filter { it.id != id }
    }

    /** Copies a picture from the gallery into the draft's folder (long side 1600 px); its file uri, or null. */
    fun keep(ctx: Context, id: String, uri: Uri): Uri? = runCatching {
        if (!SAFE.matches(id)) return null
        val bmp = Pictures.decode(ctx, uri, 1600) ?: return null
        val to = File(File(dir, id).apply { mkdirs() }, "${System.currentTimeMillis()}.jpg")
        to.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 86, it) }
        Uri.fromFile(to)
    }.getOrNull()

    companion object {
        private const val TAG = "Drafts"
        private val SAFE = Regex("[a-z0-9][a-z0-9-]{0,63}")
    }
}
