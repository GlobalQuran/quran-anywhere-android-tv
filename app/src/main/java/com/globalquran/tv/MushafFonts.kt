package com.globalquran.tv

import android.content.Context
import android.graphics.Typeface
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.Typeface as ComposeTypeface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * The Madani mushaf: every word is one glyph in its own page's font. v2 is plain, v4 is the colour font with the tajweed colours baked in (COLR version 0).
 * A page's font is downloaded when a verse needs it (about 40-130 KB), decoded to .ttf, and kept in the cache folder.
 */
object MushafFonts {
    private val families = ConcurrentHashMap<String, FontFamily>()
    private fun key(page: Int, colour: Boolean) = (if (colour) "v4-p" else "v2-p") + page

    /** Makes sure a page's font is ready; false if it could not be loaded (no network, or no decoder). */
    suspend fun ensure(page: Int, colour: Boolean): Boolean = withContext(Dispatchers.IO) {
        val k = key(page, colour)
        if (families.containsKey(k)) return@withContext true
        runCatching {
            var ttf = Api.file("$k.ttf")
            if (ttf.length() == 0L) {
                val woff = Api.bytes("${GQConfig.ASSETS}/fonts/qcf/$k.woff2", "$k.woff2")
                val d = Woff2.toTtf(woff) ?: run { android.util.Log.w("GQFont", "$k: woff2 decode returned nothing (${woff.size} bytes)"); return@runCatching false }
                ttf.writeBytes(d)
            }
            families[k] = FontFamily(ComposeTypeface(Typeface.createFromFile(ttf)))
            true
        }.onFailure { android.util.Log.w("GQFont", "$k: $it") }.getOrDefault(false)
    }

    fun ready(page: Int, colour: Boolean) = families.containsKey(key(page, colour))
    fun family(page: Int, colour: Boolean): FontFamily? = families[key(page, colour)]

    // the bundled fonts
    lateinit var amiri: FontFamily; private set
    lateinit var fontin: FontFamily; private set
    fun init(ctx: Context) {
        amiri = FontFamily(ComposeTypeface(Typeface.createFromAsset(ctx.assets, "fonts/AmiriQuran-Regular.ttf")))
        fontin = FontFamily(ComposeTypeface(Typeface.createFromAsset(ctx.assets, "fonts/Fontin-Bold.ttf")))
    }
}
