package com.globalquran.tv

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/** One surah's facts (from the bundled surahs.json, the same file the reader uses). */
data class Surah(val n: Int, val ar: String, val en: String, val me: String, val c: Int, val g: Int, val t: String, val j: Int, val p: Int) {
    val place get() = if (t == "D") "Madinan" else "Makkan"
    companion object {
        var all: List<Surah> = (1..114).map { Surah(it, "", "Surah $it", "", 286, 1, "M", 1, 1) }
            private set
        fun load(ctx: Context) {
            runCatching {
                val a = JSONObject(ctx.assets.open("surahs.json").bufferedReader().use { it.readText() }).getJSONArray("surahs")
                val l = (0 until a.length()).map { val o = a.getJSONObject(it); Surah(o.getInt("n"), o.getString("ar"), o.getString("en"), o.getString("me"), o.getInt("c"), o.getInt("g"), o.optString("t", "M"), o.optInt("j", 1), o.optInt("p", 1)) }
                if (l.size == 114) all = l
            }
        }
        fun get(n: Int): Surah = all[(n - 1).coerceIn(0, all.size - 1)]
    }
}

/** One word of a verse in the Madani mushaf data: [glyph, uthmani, translation, transliteration, page, isEnd]. */
data class MushafWord(val glyph: String, val uthmani: String, val translit: String, val page: Int, val isEnd: Boolean) {
    companion object {
        fun parse(a: JSONArray) = MushafWord(a.optString(0), a.optString(1), if (a.isNull(3)) "" else a.optString(3), a.optInt(4), a.optInt(5) != 0)
    }
}

data class TranslationInfo(val id: String, val lang: String, val name: String)
data class ReciterInfo(val id: String, val lang: String, val name: String, val kbs: String)

enum class ThemeChoice(val key: String, val title: String) { Night("night", "Night"), Day("day", "Day"), Auto("auto", "Auto");
    companion object { fun of(k: String?) = entries.firstOrNull { it.key == k } } }
enum class ArabicFont(val key: String, val title: String) { Mushaf("mushaf", "Madani Mushaf"), Amiri("amiri", "Amiri Quran") }
enum class ListenKind(val key: String, val title: String) { Verse("verse", "Verse by verse"), Book("book", "Book");
    companion object { fun of(k: String?) = entries.firstOrNull { it.key == k } } }
/** The light behind the verse; the keys are the web reader's `lsbg` values. */
enum class StageBackground(val key: String, val title: String) { Ripples("2", "Ripples"), Sky("3", "Night sky"), Aurora("4", "Aurora");
    companion object { fun of(k: String?) = entries.firstOrNull { it.key == k } } }

data class TajweedRun(val text: String, val rule: Char?)
data class ArabicWord(val id: Int, val text: String, val page: Int, val tajweed: List<TajweedRun>)

/** The verse as it is shown now: everything already worked out so the screens only draw. */
data class VerseContent(
    val surah: Int, val ayah: Int, val surahName: String, val words: List<ArabicWord>, val translit: String, val translation: String,
    val translationRtl: Boolean, val translator: String, val fontSize: Int, val colourFont: Boolean, val token: Long,
) {
    val reference get() = "${surahName.uppercase()} · $surah:$ayah"
}

fun Int.pad3() = String.format(Locale.US, "%03d", this)

/** The API's tajweed markup, "[h:1[ٱ]", becomes coloured runs, one list per word. */
object Tajweed {
    fun words(markup: String, colour: Boolean): List<ArabicWord> {
        val runs = ArrayList<TajweedRun>(); val cur = StringBuilder(); var rule: Char? = null; val stack = ArrayList<Char>()
        fun flush() { if (cur.isNotEmpty()) { runs += TajweedRun(cur.toString(), if (colour) rule else null); cur.clear() } }
        var i = 0
        while (i < markup.length) {
            val ch = markup[i]
            if (ch == '[' && i + 1 < markup.length && markup[i + 1] in 'a'..'z') {
                var j = i + 2
                if (j < markup.length && markup[j] == ':') { j++; while (j < markup.length && markup[j].isDigit()) j++ }
                if (j < markup.length && markup[j] == '[') { flush(); stack += markup[i + 1]; rule = markup[i + 1]; i = j + 1; continue }
            }
            if (ch == ']') { flush(); if (stack.isNotEmpty()) stack.removeAt(stack.size - 1); rule = stack.lastOrNull(); i++; continue }
            if (ch == '[') { i++; continue }
            cur.append(ch); i++
        }
        flush()
        val words = ArrayList<MutableList<TajweedRun>>(); words.add(ArrayList())
        for (r in runs) {
            val parts = r.text.split(" ")
            parts.forEachIndexed { k, p ->
                if (k > 0) words.add(ArrayList())
                if (p.isNotEmpty()) words.last().add(TajweedRun(p, r.rule))
            }
        }
        return words.filter { it.isNotEmpty() }.mapIndexed { i, w -> ArabicWord(i, w.joinToString("") { it.text }, 0, w) }
    }
}
