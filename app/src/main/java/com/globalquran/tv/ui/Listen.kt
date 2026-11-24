package com.globalquran.tv.ui

import android.view.KeyEvent as AKeyEvent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Image
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.ColorFilter
import com.globalquran.tv.Store
import com.globalquran.tv.VerseContent
import kotlinx.coroutines.delay

/**
 * Listen: the first thing you see when audio starts. The verse large on the Ripples stage (or on the book page, when Settings says so), with Back, Previous, Play/Pause and Next.
 * The buttons fade away after a few seconds so the verse is alone; any press brings them back. While they are hidden, left and right on the remote turn the verse.
 */
@Composable
fun ListenScreen() {
    val tv = LocalTV.current
    var controls by remember { mutableStateOf(true) }
    var touch by remember { mutableLongStateOf(0L) }
    val play = remember { FocusRequester() }; val stage = remember { FocusRequester() }
    fun wake() { touch = System.nanoTime(); if (!controls) { controls = true } }
    // Back hides the buttons first; Back again (already hidden) goes Home. The app's one Back handler (Screens.kt) asks this; a BackHandler here would lose to it, being registered earlier.
    val controlsNow by rememberUpdatedState(controls)
    DisposableEffect(Unit) {
        Store.listenBack = { if (controlsNow) { controls = false; true } else false }
        onDispose { Store.listenBack = null }
    }
    LaunchedEffect(controls) { runCatching { if (controls) play.requestFocus() else stage.requestFocus() } }
    LaunchedEffect(touch) { delay(6000); if (Store.playing && controls) controls = false }
    val a by animateFloatAsState(if (controls) 1f else 0f, tween(350), label = "controls")

    Box(
        Modifier.fillMaxSize().onPreviewKeyEvent { e ->
            if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when (e.nativeKeyEvent.keyCode) {
                AKeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, AKeyEvent.KEYCODE_MEDIA_PLAY, AKeyEvent.KEYCODE_MEDIA_PAUSE -> { Store.toggle(); wake(); true }
                AKeyEvent.KEYCODE_MEDIA_NEXT, AKeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> { Store.step(1); wake(); true }
                AKeyEvent.KEYCODE_MEDIA_PREVIOUS, AKeyEvent.KEYCODE_MEDIA_REWIND -> { Store.step(-1); wake(); true }
                AKeyEvent.KEYCODE_DPAD_LEFT -> if (!controls) { Store.step(-1); wake(); true } else { touch = System.nanoTime(); false }
                AKeyEvent.KEYCODE_DPAD_RIGHT -> if (!controls) { Store.step(1); wake(); true } else { touch = System.nanoTime(); false }
                AKeyEvent.KEYCODE_DPAD_CENTER, AKeyEvent.KEYCODE_ENTER -> if (!controls) { Store.toggle(); wake(); true } else { touch = System.nanoTime(); false }
                AKeyEvent.KEYCODE_DPAD_UP, AKeyEvent.KEYCODE_DPAD_DOWN -> if (!controls) { wake(); true } else { touch = System.nanoTime(); false }
                else -> false
            }
        },
    ) {
        StageBackdrop(tv.night, Modifier.fillMaxSize().alpha(if (tv.night) 1f else 0.75f))
        // while the buttons are away, this takes the remote
        Box(Modifier.fillMaxSize().focusRequester(stage).focusable())
        val c = Store.content
        Box(Modifier.fillMaxSize().padding(bottom = pt(250), top = pt(60), start = pt(90), end = pt(90)), contentAlignment = Alignment.Center) {
            when {
                c != null -> if (Store.listenKind == com.globalquran.tv.ListenKind.Book) BookPage(c) else VerseStage(c)
                Store.verseFailed -> TText("Couldn't load the verse. Check your connection.", 36, color = tv.mut)
                else -> TText("…", 60, color = tv.mut)
            }
        }
        // Back
        Box(Modifier.padding(start = pt(90), top = pt(60)).alpha(a)) {
            Focusable({ Store.closeListen() }, Modifier.height(pt(70)), canFocus = controls, requester = null) {
                Row(Modifier.padding(horizontal = pt(30)).fillMaxHeight(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(pt(12))) {
                    GlyphIcon(Glyph.Back, 30, tv.ink); TText("Home", 28, weight = FontWeight.SemiBold)
                }
            }
        }
        // the bottom: who is reading, where, progress, and the buttons
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = pt(90), vertical = pt(50)), verticalArrangement = Arrangement.spacedBy(pt(22))) {
            Column(Modifier.alpha(a), verticalArrangement = Arrangement.spacedBy(pt(22))) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TText(voiceLine(), 26, color = tv.mut, maxLines = 1, modifier = Modifier.weight(1f))
                    TText("Verse ${Store.a} of ${Store.meta.c}", 26, color = tv.mut)
                }
                ProgressTrack(Store.player.progress)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(pt(34), Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
                    round(Glyph.Prev, 96, controls) { Store.step(-1); touch = System.nanoTime() }
                    Focusable({ Store.toggle(); touch = System.nanoTime() }, Modifier.size(pt(120)), kind = Kind.Gold, radius = 100, requester = play, canFocus = controls) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { GlyphIcon(if (Store.playing) Glyph.Pause else Glyph.Play, 52, Color(0xFF1A1608)) }
                    }
                    round(Glyph.Next, 96, controls) { Store.step(1); touch = System.nanoTime() }
                }
            }
        }
        if (!controls) ProgressTrack(Store.player.progress, Modifier.align(Alignment.BottomCenter).padding(horizontal = pt(90), vertical = pt(50)).alpha(0.7f))
    }
}

@Composable
private fun round(g: Glyph, size: Number, canFocus: Boolean, onClick: () -> Unit) {
    val tv = LocalTV.current
    Focusable(onClick, Modifier.size(pt(size)), radius = 100, canFocus = canFocus) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { GlyphIcon(g, 40, tv.ink) } }
}

private fun voiceLine(): String {
    val v = Store.voiceIds
    var s = Store.recName(v.first)
    if (v.second.isNotEmpty()) s += " · translation voice: " + (Store.allRecs.firstOrNull { it.id == v.second }?.name ?: v.second)
    return s
}

/** The verse by verse stage. */
@Composable
private fun VerseStage(c: VerseContent) {
    val tv = LocalTV.current
    val compact = c.fontSize <= 66
    Column(Modifier.fillMaxSize().alpha(if (Store.shown) 1f else 0f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        SurahName(c.surah, if (compact) 70 else 112, modifier = Modifier.reveal(c.token, 0))
        Box(Modifier.padding(top = pt(if (compact) 4 else 10), bottom = pt(if (compact) 18 else 30)).reveal(c.token, 50)) { ReferenceLine(c.reference, 26) }
        ArabicLine(c, Modifier.fillMaxWidth().padding(horizontal = pt(60)))
        if (c.translit.isNotEmpty()) TText(c.translit, if (compact) 28 else 34, color = tv.goldText, italic = true, family = FontFamily.Serif, align = TextAlign.Center, maxLines = 3, modifier = Modifier.padding(top = pt(18), start = pt(100), end = pt(100)).reveal(c.token, 350))
        if (c.translation.isNotEmpty()) {
            CompositionLocalProvider(LocalLayoutDirection provides if (c.translationRtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
                TText(c.translation, if (compact) 28 else 40, align = TextAlign.Center, maxLines = if (compact) 4 else 3, lineHeight = if (compact) 38 else 54, modifier = Modifier.padding(top = pt(14), start = pt(100), end = pt(100)).reveal(c.token, 400))
            }
        }
    }
}

/** The reader's own book page: paper, the golden frame, the calligraphic title banner, the verse, and the Ripples inside the frame. Only when chosen in Settings. */
@Composable
private fun BookPage(c: VerseContent) {
    val tv = LocalTV.current; val ctx = LocalContext.current
    val night = tv.night
    val paper = if (night) Triple(Color(0xFF192022), Color(0xFF263032), Color(0xFF2E383A)) else Triple(Color(0xFFE6E6E2), Color(0xFFF4F4F1), Color(0xFFFBFBF9))
    val ink = if (night) Color(0xFFEFE9D6) else Color(0xFF131313); val trc = if (night) Color(0xFFB9C1BF) else Color(0xFF4C4C4C); val cite = if (night) Color(0xFFCFB35A) else Color(0xFF8A7027)
    val nameC = if (night) Color(0xFFF6E4A6) else Color(0xFFB8932A)
    var size by remember { mutableStateOf(IntSize.Zero) }
    val frame = remember(size, night) { if (size.width > 0) com.globalquran.tv.ui.FrameArt.image(ctx, size.width, size.height, 20f, 50f, night) else null }
    val banner = remember { com.globalquran.tv.ui.FrameArt.banner(ctx) }
    val m = 148.dp / 2 + 0.dp
    Box(Modifier.width(pt(1500)).height(pt(630)).onSizeChanged { size = it }.clip(RoundedCornerShape(pt(8))).background(Brush.horizontalGradient(listOf(paper.first, paper.second, paper.third, paper.third)))) {
        Box(Modifier.fillMaxSize().padding(pt(70)).alpha(0.7f)) { RipplesCanvas(night) }
        frame?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds) }
        Column(Modifier.fillMaxSize().padding(horizontal = pt(148), vertical = pt(100)).alpha(if (Store.shown) 1f else 0f), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.width(pt(520)).height(pt(520 * 184 / 1288f)).reveal(c.token, 0), contentAlignment = Alignment.Center) {
                banner?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds, colorFilter = if (night) ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix().apply { setToScale(0.75f, 0.75f, 0.75f, 1f) }) else null) }
                SurahName(c.surah, 52, color = nameC)
            }
            Box(Modifier.padding(top = pt(14), bottom = pt(18))) { ReferenceLine(c.reference, 24) }
            ArabicLine(c, Modifier.fillMaxWidth().padding(horizontal = pt(10)), size = minOf(c.fontSize * 0.62f, 80f))
            if (c.translit.isNotEmpty()) TText(c.translit, 26, color = cite, italic = true, family = FontFamily.Serif, align = TextAlign.Center, maxLines = 3, modifier = Modifier.padding(top = pt(14)))
            if (c.translation.isNotEmpty()) TText(c.translation, if (c.translation.length > 260) 26 else 32, color = trc, family = FontFamily.Serif, align = TextAlign.Center, maxLines = 6, modifier = Modifier.padding(top = pt(16)).reveal(c.token, 350))
        }
    }
}
