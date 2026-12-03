package app.pagewalker.data

import android.util.Log
import app.pagewalker.domain.Kind
import app.pagewalker.domain.Origin
import app.pagewalker.domain.Txt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * New routes from the network: catalog/index.json in the app's GitHub repository lists route files that can be
 * downloaded without updating the app. Nothing is sent but the request for the file.
 */
class Catalog(private val lib: Library) {
    data class Entry(val id: String, val title: Txt, val author: Txt, val kind: Kind, val km: Double, val version: Int, val file: String)

    private val _entries = MutableStateFlow<List<Entry>>(emptyList())
    val entries: StateFlow<List<Entry>> = _entries
    private var fetchedAt = 0L

    /** Entries not installed yet, or newer than the installed copy. */
    fun fresh(all: List<Entry> = _entries.value): List<Entry> = all.filter { e ->
        val have = lib[e.id]
        have == null || (have.origin != Origin.BUILTIN && have.version < e.version)
    }

    suspend fun refresh(force: Boolean = false) = withContext(Dispatchers.IO) {
        if (!force && System.currentTimeMillis() - fetchedAt < 6 * 3_600_000L && _entries.value.isNotEmpty()) return@withContext
        runCatching {
            val text = get(BASE + "index.json").decodeToString()
            val o = Json.parseToJsonElement(text).jsonObject
            (o["routes"] as? JsonArray).orEmpty().mapNotNull { e ->
                val x = e as? JsonObject ?: return@mapNotNull null
                fun s(k: String) = (x[k] as? JsonPrimitive)?.contentOrNull
                fun t(k: String) = when (val v = x[k]) {
                    is JsonPrimitive -> Txt.of(v.contentOrNull.orEmpty())
                    is JsonObject -> Txt((v["ru"] as? JsonPrimitive)?.contentOrNull.orEmpty(), (v["en"] as? JsonPrimitive)?.contentOrNull.orEmpty())
                    else -> Txt.EMPTY
                }
                Entry(s("id") ?: return@mapNotNull null, t("title"), t("author"), Kind.of(s("kind")),
                    (x["km"] as? JsonPrimitive)?.doubleOrNull ?: 0.0, s("version")?.toIntOrNull() ?: 1, s("file") ?: return@mapNotNull null)
            }
        }.onSuccess { _entries.value = it; fetchedAt = System.currentTimeMillis() }
            .onFailure { Log.i(TAG, "catalogue not reachable: ${it.message}") }
    }

    suspend fun download(e: Entry): Library.Result = withContext(Dispatchers.IO) {
        runCatching { lib.install(get(BASE + e.file).inputStream(), Origin.CATALOG) }
            .getOrElse { Library.Result.Bad(app.pagewalker.domain.tr("Нет связи. Попробуйте позже.", "No connection. Try again later.")) }
    }

    private fun get(url: String): ByteArray {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 30_000
        c.setRequestProperty("User-Agent", "Pagewalker")
        try {
            if (c.responseCode != 200) error("HTTP ${c.responseCode}")
            return c.inputStream.use { it.readBytes() }
        } finally {
            c.disconnect()
        }
    }

    companion object {
        private const val TAG = "Catalog"
        const val BASE = "https://raw.githubusercontent.com/bigdevwhale/pagewalker/main/catalog/"
    }
}
