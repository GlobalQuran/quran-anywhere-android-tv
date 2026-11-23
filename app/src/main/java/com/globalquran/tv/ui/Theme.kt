package com.globalquran.tv.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import kotlinx.coroutines.delay
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.globalquran.tv.ArabicWord
import com.globalquran.tv.MushafFonts
import com.globalquran.tv.VerseContent

/** The design is drawn at 1920 x 1080 "points"; a TV lays out 960 x 540 dp, so one point is half a dp. */
fun pt(v: Number): Dp = (v.toFloat() / 2f).dp
fun tsp(v: Number): TextUnit = (v.toFloat() / 2f).sp

/** The colours of the two looks (the values of the mockups, which follow the reader's). Night is the default. */
class TVPalette(
    val night: Boolean, val bgA: Color, val bgB: Color, val stageA: Color, val stageB: Color,
    val ink: Color, val mut: Color, val dim: Color, val gold: Color, val goldText: Color,
    val card: Color, val cardFocus: Color, val line: Color, val outline: Color, val tj: Map<Char, Color>,
) {
    fun tajweed(rule: Char?): Color? = rule?.let { RULE_KEY[it] }?.let { tj[it] }
    fun page(stage: Boolean) = Brush.radialGradient(listOf(if (stage) stageA else bgA, if (stage) stageB else bgB), center = Offset.Unspecified, radius = 1500f)
    companion object { val RULE_KEY = mapOf('h' to 'h', 's' to 'h', 'l' to 'h', 'n' to 'n', 'p' to 'p', 'm' to 'm', 'o' to 'o', 'q' to 'q', 'c' to 'c', 'f' to 'c', 'w' to 'w', 'i' to 'c', 'a' to 'w', 'u' to 'w', 'd' to 'w', 'b' to 'w', 'g' to 'c') }
}

val NightPalette = TVPalette(true, Color(0xFF243133), Color(0xFF131B1C), Color(0xFF0C141A), Color(0xFF03060B),
    Color(0xFFEFE9D6), Color(0xFFB9C1BF), Color(0xFF8D9A98), Color(0xFFD5B75B), Color(0xFFF3D98A),
    Color.White.copy(alpha = 0.07f), Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.12f), Color.White,
    mapOf('h' to Color(0xFF8C9896), 'n' to Color(0xFFE6C84A), 'p' to Color(0xFFFFA04A), 'm' to Color(0xFFFF4A4A), 'o' to Color(0xFFFF5C5C), 'q' to Color(0xFF5CC0FF), 'c' to Color(0xFF4CDC5C), 'w' to Color(0xFF8C8CFF)))
val DayPalette = TVPalette(false, Color(0xFFFBFAF4), Color(0xFFE9E7DC), Color(0xFFFBFAF4), Color(0xFFE4E2D6),
    Color(0xFF1B2425), Color(0xFF4C4C4C), Color(0xFF6D7473), Color(0xFFA58A3A), Color(0xFF86691A),
    Color.White.copy(alpha = 0.7f), Color.White, Color(0xFF283232).copy(alpha = 0.14f), Color(0xFF1B2425),
    mapOf('h' to Color(0xFF9AA3A0), 'n' to Color(0xFFC0A000), 'p' to Color(0xFFFF8000), 'm' to Color(0xFFC00000), 'o' to Color(0xFFE00000), 'q' to Color(0xFF20A0FF), 'c' to Color(0xFF00B000), 'w' to Color(0xFF4040E0)))

val LocalTV = staticCompositionLocalOf { NightPalette }

/** Text in points: `TText("Hello", 32)` is 32 pt, which is 16 sp on the TV. */
@Composable
fun TText(
    text: String, size: Number, modifier: Modifier = Modifier, color: Color = LocalTV.current.ink, weight: FontWeight? = null, family: FontFamily? = null,
    align: TextAlign? = null, maxLines: Int = Int.MAX_VALUE, italic: Boolean = false, tracking: Number = 0, lineHeight: Number? = null, upper: Boolean = false,
) {
    BasicText(
        if (upper) text.uppercase() else text, modifier, maxLines = maxLines, overflow = TextOverflow.Ellipsis,
        style = TextStyle(color = color, fontSize = tsp(size), fontWeight = weight, fontFamily = family, textAlign = align ?: TextAlign.Unspecified,
            fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal, letterSpacing = tsp(tracking), lineHeight = lineHeight?.let { tsp(it) } ?: TextUnit.Unspecified,
            platformStyle = PlatformTextStyle(includeFontPadding = false)),
    )
}

enum class Kind { Plain, Gold, Tile, Tab }

/** A focusable control. On Android TV the focus is a clear outline (6 px) with a small lift; Select presses it. */
@Composable
fun Focusable(
    onClick: () -> Unit, modifier: Modifier = Modifier, kind: Kind = Kind.Plain, radius: Number = 99, requester: FocusRequester? = null,
    onFocus: ((Boolean) -> Unit)? = null, canFocus: Boolean = true, content: @Composable BoxScope.(Boolean) -> Unit,
) {
    val tv = LocalTV.current
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.04f else 1f, tween(160), label = "lift")
    val shape = if (radius.toInt() >= 90) CircleShape.let { RoundedCornerShape(50) } else RoundedCornerShape(pt(radius))
    val fill: Brush = when {
        kind == Kind.Gold -> Brush.verticalGradient(if (focused) listOf(Color(0xFFF3D98A), Color(0xFFD5B75B)) else listOf(Color(0xFFD5B75B), Color(0xFFAB8C38)))
        kind == Kind.Tab -> Brush.verticalGradient(listOf(if (focused) tv.cardFocus else Color.Transparent, if (focused) tv.cardFocus else Color.Transparent))
        else -> Brush.verticalGradient(listOf(if (focused) tv.cardFocus else tv.card, if (focused) tv.cardFocus else tv.card))
    }
    Box(
        modifier
            .then(if (requester != null) Modifier.focusRequester(requester) else Modifier)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .background(fill, shape)
            .border(if (focused) 3.dp else 0.5.dp, if (focused) tv.outline else tv.line, shape)
            .onFocusChanged { focused = it.isFocused; onFocus?.invoke(it.isFocused) }
            .then(if (canFocus) Modifier.clickable(remember { MutableInteractionSource() }, null, onClick = onClick) else Modifier),
        content = { content(focused) },
    )
}

/** A few small icons drawn by hand (the transport buttons), so no icon library is needed. */
enum class Glyph { Play, Pause, Prev, Next, Back, Check, Circle, Waveform }

@Composable
fun GlyphIcon(g: Glyph, size: Number, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(pt(size))) {
        val w = this.size.width; val h = this.size.height
        when (g) {
            Glyph.Play -> drawPath(Path().apply { moveTo(w * .22f, h * .12f); lineTo(w * .88f, h * .5f); lineTo(w * .22f, h * .88f); close() }, color)
            Glyph.Pause -> { drawRect(color, Offset(w * .2f, h * .14f), Size(w * .2f, h * .72f)); drawRect(color, Offset(w * .6f, h * .14f), Size(w * .2f, h * .72f)) }
            Glyph.Prev -> { drawRect(color, Offset(w * .14f, h * .16f), Size(w * .12f, h * .68f)); drawPath(Path().apply { moveTo(w * .88f, h * .16f); lineTo(w * .3f, h * .5f); lineTo(w * .88f, h * .84f); close() }, color) }
            Glyph.Next -> { drawRect(color, Offset(w * .74f, h * .16f), Size(w * .12f, h * .68f)); drawPath(Path().apply { moveTo(w * .12f, h * .16f); lineTo(w * .7f, h * .5f); lineTo(w * .12f, h * .84f); close() }, color) }
            Glyph.Back -> drawPath(Path().apply { moveTo(w * .66f, h * .14f); lineTo(w * .3f, h * .5f); lineTo(w * .66f, h * .86f) }, color, style = Stroke(width = w * .12f, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
            Glyph.Check -> {
                drawCircle(color, w * .46f, style = Fill)
                drawPath(Path().apply { moveTo(w * .28f, h * .52f); lineTo(w * .44f, h * .68f); lineTo(w * .74f, h * .34f) }, Color(0xFF1A1608), style = Stroke(width = w * .09f, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
            }
            Glyph.Circle -> drawCircle(color, w * .44f, style = Stroke(width = w * .07f))
            Glyph.Waveform -> listOf(.1f to .3f, .26f to .6f, .42f to .9f, .58f to .6f, .74f to .75f, .9f to .35f).forEach { (x, f) -> drawRect(color, Offset(w * x - w * .04f, h * (.5f - f / 2)), Size(w * .08f, h * f)) }
        }
    }
}

/** A part of the verse arrives the way it does in the reader's Listen view: it rises a little and settles with a long soft ease. */
fun Modifier.reveal(token: Long, delayMs: Int, duration: Int = 700, rise: Float = 10f): Modifier = composed {
    val a = remember(token) { Animatable(0f) }
    LaunchedEffect(token) { a.snapTo(0f); delay(delayMs.toLong()); a.animateTo(1f, tween(duration, easing = CubicBezierEasing(0.22f, 0.61f, 0.36f, 1f))) }
    graphicsLayer { alpha = a.value; translationY = (1f - a.value) * rise * density }
}

/** The colour font draws its black into the glyph; at night that is flipped (the hues are kept), as the reader does with invert + hue-rotate. */
fun Modifier.nightFlip(): Modifier = this.drawWithContent {
    val paint = Paint().apply {
        colorFilter = ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
            0.574f, -1.430f, -0.144f, 0f, 255f,
            -0.426f, -0.430f, -0.144f, 0f, 255f,
            -0.426f, -1.430f, 0.856f, 0f, 255f,
            0f, 0f, 0f, 1f, 0f)))
    }
    drawIntoCanvas { c -> c.saveLayer(Rect(0f, 0f, size.width, size.height), paint); drawContent(); c.restore() }
}

/** The Arabic of the verse: the mushaf's one-glyph words (in their page fonts, with the tajweed colours when the colour font is ready), or Amiri Quran with the tajweed colours. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArabicLine(c: VerseContent, modifier: Modifier = Modifier, size: Number? = null, animate: Boolean = true, centered: Boolean = true) {
    val sz = size ?: c.fontSize
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(pt(sz.toFloat() * 0.18f), if (centered) Alignment.CenterHorizontally else Alignment.End), verticalArrangement = Arrangement.spacedBy(pt(sz.toFloat() * 0.1f))) {
            c.words.forEach { w -> Word(w, c, sz, if (animate) Modifier.reveal(c.token, minOf(w.id, 40) * 45) else Modifier) }
        }
    }
}

@Composable
private fun Word(w: ArabicWord, c: VerseContent, size: Number, modifier: Modifier) {
    val tv = LocalTV.current
    val line = tsp(size.toFloat() * 1.5f)
    val ls = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)
    if (w.page > 0) {
        val colour = c.colourFont
        val fam = MushafFonts.family(w.page, colour) ?: MushafFonts.family(w.page, !colour)
        val m = if (colour && tv.night) modifier.nightFlip() else modifier
        BasicText(w.text, m, style = TextStyle(fontFamily = fam, fontSize = tsp(size), color = if (colour) Color.Black else tv.ink, lineHeight = line, lineHeightStyle = ls, platformStyle = PlatformTextStyle(includeFontPadding = false)))
    } else {
        val t: AnnotatedString = buildAnnotatedString { w.tajweed.forEach { r -> withStyle(SpanStyle(color = tv.tajweed(r.rule) ?: tv.ink)) { append(r.text) } } }
        BasicText(t, modifier, style = TextStyle(fontFamily = MushafFonts.amiri, fontSize = tsp(size), color = tv.ink, lineHeight = line, lineHeightStyle = ls, platformStyle = PlatformTextStyle(includeFontPadding = false)))
    }
}

/** The reference between two gold rules: AL-BAQARA · 2:240 */
@Composable
fun ReferenceLine(text: String, size: Number = 28) {
    val tv = LocalTV.current
    androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(pt(26))) {
        Rule(false); TText(text, size, color = tv.goldText, tracking = size.toFloat() * 0.16f, maxLines = 1); Rule(true)
    }
}

@Composable
private fun Rule(flip: Boolean) {
    val tv = LocalTV.current
    Canvas(Modifier.size(pt(180), pt(12))) {
        val y = size.height / 2
        drawLine(Brush.horizontalGradient(if (flip) listOf(tv.gold, Color.Transparent) else listOf(Color.Transparent, tv.gold)), Offset(0f, y), Offset(size.width, y), strokeWidth = 2f)
        val x = if (flip) 0f else size.width
        rotate(45f, Offset(x, y)) { drawRect(tv.gold, Offset(x - 4.5f * density, y - 4.5f * density), Size(9f * density, 9f * density)) }
    }
}

/** A thin line showing how far through the verse the voice is. */
@Composable
fun ProgressTrack(value: Double, modifier: Modifier = Modifier) {
    val tv = LocalTV.current
    Canvas(modifier.fillMaxWidth().height(pt(6))) {
        drawRoundRect(tv.line, cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2))
        drawRoundRect(Brush.horizontalGradient(listOf(tv.gold, tv.goldText)), size = Size(maxOf(size.height, (size.width * value).toFloat()), size.height), cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2))
    }
}
