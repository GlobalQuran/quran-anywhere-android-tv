package com.globalquran.tv

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder

/**
 * The Global Quran API, the same endpoints the website and the other apps use, with a cache folder. Android can keep downloads, but this app has no offline mode (the
 * Apple TV app cannot, and the two keep the same features), so the cache only saves a second trip.
 */
object Api {
    private lateinit var dir: File
    private val qcfMem = HashMap<Int, List<List<MushafWord>>>()
    private val textMem = HashMap<String, List<String>>()

    fun init(ctx: Context) { dir = File(ctx.cacheDir, "gq").apply { mkdirs() } }
    fun file(name: String) = File(dir, name)

    /** Where a url's bytes are cached (and read from next time). */
    private suspend fun fetch(url: String, cacheName: String? = null): ByteArray = withContext(Dispatchers.IO) {
        cacheName?.let { n -> file(n).takeIf { it.length() > 0 }?.let { return@withContext it.readBytes() } }
        val c = GQConfig.open(url)
        if (c.responseCode != 200) throw java.io.IOException("HTTP ${c.responseCode}")
        val d = c.inputStream.use { it.readBytes() }
        cacheName?.let { runCatching { file(it).writeBytes(d) } }
        d
    }

    suspend fun bytes(url: String, cacheName: String) = fetch(url, cacheName)

    // the Madani mushaf glyph data: [ayah][word]
    suspend fun qcf(n: Int): List<List<MushafWord>> {
        qcfMem[n]?.let { return it }
        val a = JSONArray(String(fetch("${GQConfig.ASSETS}/quran_data/qcf/$n.json", "qcf-$n.json")))
        val v = (0 until a.length()).map { i -> val w = a.getJSONArray(i); (0 until w.length()).map { MushafWord.parse(w.getJSONArray(it)) } }
        qcfMem[n] = v; return v
    }

    /** Verse text by edition id (uthmani, tajweed markup, translations). */
    suspend fun surahText(n: Int, ids: List<String>): Map<String, List<String>> {
        val out = HashMap<String, List<String>>(); val missing = ArrayList<String>()
        for (id in ids) {
            val mem = textMem["$n|$id"]
            if (mem != null) { out[id] = mem; continue }
            val f = file("t-$n-${id.replace('/', '_')}.json")
            val cached = if (f.length() > 0) runCatching { JSONArray(f.readText()).let { a -> (0 until a.length()).map { a.getString(it) } } }.getOrNull() else null
            if (!cached.isNullOrEmpty()) { textMem["$n|$id"] = cached; out[id] = cached } else missing += id
        }
        if (missing.isNotEmpty()) {
            val joined = missing.joinToString("%7C") { URLEncoder.encode(it, "UTF-8") }
            val q = JSONObject(String(fetch("${GQConfig.API}/v1/surah/$n/$joined"))).getJSONObject("quran")
            for (id in missing) {
                val e = q.optJSONObject(id)
                val list = if (e == null) emptyList() else e.keys().asSequence().map { e.getJSONObject(it) }.sortedBy { it.getInt("ayah") }.map { it.getString("verse") }.toList()
                textMem["$n|$id"] = list; out[id] = list
                if (list.isNotEmpty()) runCatching { file("t-$n-${id.replace('/', '_')}.json").writeText(JSONArray(list).toString()) }
            }
        }
        return out
    }

    // lists (the app id lets the admin's "Where it shows" hide items from this app)
    suspend fun translations(): List<TranslationInfo> {
        val list = JSONObject(String(fetch("${GQConfig.API}/v2/list/translation?app=${GQConfig.LIST_APP}", "list-translation.json"))).getJSONObject("list")
        return list.keys().asSequence().mapNotNull { id ->
            val e = list.getJSONObject(id)
            if (e.optString("type") != "translation" || e.optString("format") != "text") null
            else TranslationInfo(id, e.optString("language_code"), e.optString("name").ifEmpty { e.optString("english_name", id) })
        }.sortedWith(compareBy({ it.lang }, { it.name })).toList()
    }

    suspend fun reciters(): List<ReciterInfo> {
        val list = JSONObject(String(fetch("${GQConfig.API}/v2/list/recitor?app=${GQConfig.LIST_APP}", "list-recitor.json"))).getJSONObject("list")
        val rank = listOf("mp3-128", "mp3-192", "mp3-64", "mp3-48", "mp3-40", "mp3-32"); val bad = setOf("inactive", "disabled")
        return list.keys().asSequence().mapNotNull { id ->
            val e = list.getJSONObject(id); val media = e.optJSONObject("media") ?: return@mapNotNull null
            val k = rank.firstOrNull { key -> media.optJSONObject(key)?.let { it.optString("status") !in bad } == true } ?: return@mapNotNull null
            ReciterInfo(id, e.optString("language_code"), e.optString("english_name").ifEmpty { e.optString("name", id) }, k.drop(4))
        }.toList()
    }
}

/** The .woff2 files the mushaf page fonts are published as, turned into .ttf by the bundled decoder (Android cannot read woff2). */
object Woff2 {
    private val ok = runCatching { System.loadLibrary("gqwoff2") }.isSuccess
    val available get() = ok
    external fun decode(data: ByteArray): ByteArray?
    fun toTtf(data: ByteArray): ByteArray? = if (ok) runCatching { decode(data) }.getOrNull() else null
}
