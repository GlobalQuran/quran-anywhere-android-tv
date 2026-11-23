package com.globalquran.tv.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.StrokeJoin
import com.globalquran.tv.Store
import com.globalquran.tv.StageBackground
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** Milliseconds, advancing every frame; reading it inside a Canvas redraws that Canvas each frame without recomposing anything. */
@Composable
fun rememberFrameTime(): State<Long> = produceState(0L) { while (true) androidx.compose.runtime.withFrameMillis { value = it } }

/** The light behind the verse, as chosen in Settings. */
@Composable
fun StageBackdrop(night: Boolean, modifier: Modifier = Modifier.fillMaxSize()) {
    when (Store.bg) {
        StageBackground.Ripples -> RipplesCanvas(night, modifier)
        StageBackground.Sky -> SkyCanvas(night, modifier)
        StageBackground.Aurora -> AuroraCanvas(night, modifier)
    }
}

private class Mote(var x: Float, var y: Float, val r: Float, val v: Float, val p: Float, val tw: Boolean)

/** The reader's Listen "Ripples": a breathing halo, rings of light spreading out, a lobed ring that follows the voice, and drifting motes. */
@Composable
fun RipplesCanvas(night: Boolean, modifier: Modifier = Modifier.fillMaxSize()) {
    val time = rememberFrameTime()
    val motes = remember { List(120) { Mote(Random.nextFloat(), Random.nextFloat(), 0.5f + Random.nextFloat() * 1.7f, 0.00002f + Random.nextFloat() * 0.00005f, Random.nextFloat() * 6.28f, Random.nextFloat() < 0.25f) } }
    var last = remember { longArrayOf(0L) }
    Canvas(modifier) {
        val now = time.value; val dt = min(64L, if (last[0] == 0L) 16L else now - last[0]).toFloat(); last[0] = now
        val amp = Store.player.level.toFloat(); val playing = Store.player.playing
        val ph = now.toFloat() * (if (playing) 1f else 0.3f)
        val w = size.width; val h = size.height
        val pu = max(0f, 1f - (android.os.SystemClock.uptimeMillis() - Store.pulse) / 1500f)
        val amp2 = amp + pu * pu * 0.45f
        val base = if (night) Color(222, 190, 96) else Color(150, 122, 40)
        fun c(a: Float) = base.copy(alpha = a.coerceIn(0f, 1f))
        val cx = w / 2; val cy = h / 2; val R = min(w, h) * 0.5f; val un = max(1f, w / 800f) * 0.8f
        // the breathing halo
        val br = 0.5f + 0.5f * sin(ph * 0.0012f)
        val hal = ((if (night) 0.17f else 0.13f) + br * 0.05f + amp2 * 0.3f) * 1.1f
        drawRect(Brush.radialGradient(listOf(c(hal), c(((if (night) 0.06f else 0.045f) + amp2 * 0.05f) * 1.1f), c(0f)), center = Offset(cx, cy), radius = R * (1.05f + amp2 * 0.25f)))
        // rings of light spreading out
        for (k in 0 until 8) {
            val fr = (ph * 0.000045f + k / 8f) % 1f
            val r = R * 0.14f + fr * max(w, h) * 0.5f * (1 + amp2 * 0.12f)
            val al = (1 - fr).pow(1.3f) * (if (night) 0.5f else 0.4f) * (0.6f + amp2 * 1.1f)
            drawCircle(c(al), r, Offset(cx, cy), style = Stroke((1.4f + (1 - fr) * 1.6f) * un))
        }
        if (pu > 0f) {   // a new verse: one more ring goes out
            val fr = 1 - pu; val r = R * 0.2f + fr * max(w, h) * 0.62f
            drawCircle(c(pu * pu * (if (night) 0.8f else 0.65f)), r, Offset(cx, cy), style = Stroke((2 + pu * 5) * un))
        }
        // the lobed ring that follows the voice (8- and 16-fold, never six-pointed)
        val n = 128; val baseR = R * (0.3f + 0.02f * sin(ph * 0.0012f)); val p2 = (PI * 2).toFloat()
        for (pass in 0 until 2) {
            val path = Path()
            for (i in 0..n) {
                val t = (i % n) / n.toFloat(); val an = t * p2 - PI.toFloat() / 2
                val s = sin(t * p2 * 8 + ph * 0.003f) * 0.12f * (0.4f + amp2) + sin(t * p2 * 16 - ph * 0.002f) * 0.06f * amp2
                val r = baseR * (1 + pass * 0.16f) + s * R * (0.22f - pass * 0.08f) * (0.5f + amp2)
                val x = cx + cos(an) * r; val y = cy + sin(an) * r
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            drawPath(path, c((if (night) 0.6f else 0.5f) * (if (pass == 1) 0.55f else 1f) * (0.6f + amp2 * 0.9f)), style = Stroke((if (pass == 1) 1f else 2f) * un, join = StrokeJoin.Round))
        }
        // motes drifting up, a few twinkling
        for (m in motes) {
            m.y -= m.v * dt
            if (m.y < -0.02f) { m.y = 1.02f; m.x = Random.nextFloat() }
            val tw = if (m.tw) max(0f, sin(ph * 0.004f + m.p)).pow(6) else 0f
            val al = ((0.22f + 0.5f * (0.5f + 0.5f * sin(ph * 0.002f + m.p))) * (if (night) 0.9f else 0.6f) + tw * 0.6f + amp2 * 0.2f) * 0.6f
            drawCircle(c(al), m.r * un * (1 + tw * 1.5f), Offset(m.x * w, m.y * h))
        }
    }
}

private fun hash01(i: Int, k: Int): Float {
    var s = (i * 7919L + k * 104729L + 1); s = (s xor (s ushr 30)) * -4658895280553007687L; s = (s xor (s ushr 27)) * -7723592293110705685L
    return (((s xor (s ushr 31)) and 0x7fffffffL) % 100000L) / 100000f
}

/** "Night sky": stars that twinkle, a slow drift, and a faint glow that swells with the voice. */
@Composable
fun SkyCanvas(night: Boolean, modifier: Modifier = Modifier.fillMaxSize()) {
    val time = rememberFrameTime()
    Canvas(modifier) {
        val t = time.value / 1000f; val w = size.width; val h = size.height; val amp = Store.player.level.toFloat()
        drawRect(Brush.radialGradient(listOf((if (night) Color(0xFF2A4A6B) else Color(0xFFFFF3CD)).copy(alpha = 0.35f + amp * 0.3f), Color.Transparent), center = Offset(w * 0.5f, h * 1.05f), radius = h * 0.9f))
        for (i in 0 until 220) {
            val x = ((hash01(i, 1) + t * (0.0006f + hash01(i, 5) * 0.0008f)) % 1f) * w
            val y = hash01(i, 2) * h * 0.9f; val r = (0.8f + hash01(i, 3) * 2.2f) * 0.8f
            val tw = 0.45f + 0.55f * sin(t * (0.6f + hash01(i, 4) * 1.8f) + hash01(i, 6) * 6.28f)
            val col = if (night) Color(0xFFF6EBC8) else Color(0xFF8A7027)
            drawCircle(col.copy(alpha = ((if (night) 0.85f else 0.5f) * tw * (0.6f + amp)).coerceIn(0f, 1f)), r * 2, Offset(x, y))
        }
    }
}

/** "Aurora": soft ribbons of green, teal and violet that sway, brighter with the voice. */
@Composable
fun AuroraCanvas(night: Boolean, modifier: Modifier = Modifier.fillMaxSize()) {
    val time = rememberFrameTime()
    Canvas(modifier) {
        val t = time.value / 1000f; val w = size.width; val h = size.height; val amp = Store.player.level.toFloat()
        val cols = listOf(0xFF4CDC9C, 0xFF2E9CC0, 0xFF8C6CE0)
        cols.forEachIndexed { k, hex ->
            val path = Path(); val base = h * (0.28f + 0.14f * k); val phase = t * (0.25f + 0.08f * k) + k * 2
            path.moveTo(0f, h)
            var x = 0f
            while (x <= w + 20) { path.lineTo(x, base + sin(x / w * 5 + phase) * h * 0.07f + sin(x / w * 11 - phase * 1.3f) * h * 0.03f); x += 20f }
            path.lineTo(w, h); path.close()
            drawPath(path, Brush.verticalGradient(listOf(Color(hex).copy(alpha = ((if (night) 0.34f else 0.22f) + amp * 0.25f).coerceIn(0f, 1f)), Color.Transparent), startY = base - h * 0.1f, endY = base + h * 0.45f))
        }
    }
}

/** The eight pictures of the reader's golden frame, cut exactly as the website's stylesheet cuts them, drawn once at the size of the page. */
object FrameArt {
    private val design = mapOf("tl" to (135 to 270), "tm" to (45 to 270), "tr" to (316 to 270), "ml" to (135 to 45), "mr" to (316 to 45), "bl" to (135 to 487), "bm" to (45 to 487), "br" to (316 to 487))
    private var imgs: Map<String, Bitmap>? = null
    private val cache = HashMap<String, Bitmap>()

    private fun load(ctx: Context): Map<String, Bitmap>? {
        imgs?.let { return it }
        val m = design.keys.associateWith { k -> runCatching { ctx.assets.open("img/frame_$k@4x.webp").use { BitmapFactory.decodeStream(it) } }.getOrNull() ?: return null }
        imgs = m; return m
    }

    fun banner(ctx: Context): Bitmap? = runCatching { ctx.assets.open("img/title_border@4x.webp").use { BitmapFactory.decodeStream(it) } }.getOrNull()

    fun image(ctx: Context, w: Int, h: Int, ins: Float, f: Float, night: Boolean): Bitmap? {
        val key = "${w}x$h$night"; cache[key]?.let { return it }
        val im = load(ctx) ?: return null
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); val g = android.graphics.Canvas(out)
        val paint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG).apply { alpha = if (night) 235 else 255 }
        val x0 = ins; val y0 = ins; val x1 = w - ins; val y1 = h - ins; val uf = f / 30f
        fun k(key: String) = im[key]!!.width.toFloat() / design[key]!!.first
        fun cut(key: String, sx: Float, sy: Float, sw: Float, sh: Float, dx: Float, dy: Float, dw: Float, dh: Float) {
            g.drawBitmap(im[key]!!, android.graphics.Rect(sx.toInt(), sy.toInt(), (sx + sw).toInt().coerceAtMost(im[key]!!.width), (sy + sh).toInt().coerceAtMost(im[key]!!.height)), RectF(dx, dy, dx + dw, dy + dh), paint)
        }
        fun W(key: String) = im[key]!!.width.toFloat()
        fun H(key: String) = im[key]!!.height.toFloat()
        cut("tl", 0f, 0f, 30 * k("tl"), 30 * k("tl"), x0, y0, f, f)
        cut("tr", W("tr") - 30 * k("tr"), 0f, 30 * k("tr"), 30 * k("tr"), x1 - f, y0, f, f)
        cut("bl", 0f, H("bl") - 30 * k("bl"), 30 * k("bl"), 30 * k("bl"), x0, y1 - f, f, f)
        cut("br", W("br") - 30 * k("br"), H("br") - 30 * k("br"), 30 * k("br"), 30 * k("br"), x1 - f, y1 - f, f, f)
        fun tileH(key: String, top: Boolean, xa: Float, xb: Float, ya: Float) {
            val kk = k(key); val tw = 45 * uf; var px = xa
            while (px < xb) { val ww = min(tw, xb - px); cut(key, 0f, if (top) 0f else H(key) - 30 * kk, W(key) * ww / tw, 30 * kk, px, ya, ww, f); px += tw }
        }
        fun tileV(key: String, left: Boolean, ya: Float, yb: Float, xa: Float) {
            val kk = k(key); val th = 45 * uf; var py = ya
            while (py < yb) { val hh = min(th, yb - py); cut(key, if (left) 0f else W(key) - 30 * kk, 0f, 30 * kk, H(key) * hh / th, xa, py, f, hh); py += th }
        }
        tileH("tm", true, x0 + f, x1 - f, y0); tileH("bm", false, x0 + f, x1 - f, y1 - f)
        tileV("ml", true, y0 + f, y1 - f, x0); tileV("mr", false, y0 + f, y1 - f, x1 - f)
        cache[key] = out; return out
    }
}
