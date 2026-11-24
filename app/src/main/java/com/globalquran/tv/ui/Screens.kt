package com.globalquran.tv.ui

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.globalquran.tv.R
import com.globalquran.tv.Screen
import com.globalquran.tv.Store
import com.globalquran.tv.Surah
import com.globalquran.tv.ThemeChoice
import com.globalquran.tv.MushafFonts
import com.globalquran.tv.pad3

val SurahNames = FontFamily(Font(R.font.sura_names))

/** The whole app: a left rail (Home, Surahs, Settings) beside the page, or the full-screen Listen. */
@Composable
fun App() {
    val pal = when (Store.theme) { ThemeChoice.Night -> NightPalette; ThemeChoice.Day -> DayPalette; ThemeChoice.Auto -> if (isSystemInDarkTheme()) NightPalette else DayPalette }
    val view = LocalView.current
    view.keepScreenOn = Store.playing
    BackHandler(enabled = Store.screen != Screen.Home) { if (Store.screen == Screen.Listen) { if (Store.listenBack?.invoke() != true) Store.closeListen() } else Store.screen = Screen.Home }
    CompositionLocalProvider(LocalTV provides pal) {
        val listen = Store.screen == Screen.Listen
        Box(Modifier.fillMaxSize().background(pal.page(listen))) {
            if (listen) ListenScreen()
            else Row(Modifier.fillMaxSize()) {
                Rail()
                Box(Modifier.weight(1f).fillMaxHeight().padding(start = pt(40), end = pt(90), top = pt(60), bottom = pt(40))) {
                    when (Store.screen) { Screen.Surahs -> SurahsScreen(); Screen.Settings -> SettingsScreen(); else -> HomeScreen() }
                }
            }
            Store.toast?.let { t ->
                Box(Modifier.align(Alignment.BottomCenter).padding(bottom = pt(70)).clip(RoundedCornerShape(50)).background(if (pal.night) Color.Black.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.92f)).border(0.5.dp, pal.line, RoundedCornerShape(50)).padding(horizontal = pt(32), vertical = pt(16))) {
                    TText(t, 28, weight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun Rail() {
    val tv = LocalTV.current
    Column(Modifier.width(pt(170)).fillMaxHeight().padding(vertical = pt(60)), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(pt(84)).clip(RoundedCornerShape(pt(20))).background(Brush.verticalGradient(listOf(tv.gold, Color(0xFFAB8C38)))), contentAlignment = Alignment.Center) {
            TText("GQ", 36, color = Color(0xFF1A1608), weight = FontWeight.Bold, family = MushafFonts.fontin)
        }
        Spacer(Modifier.height(pt(60)))
        railItem(Icons.Filled.Home, "Home", Screen.Home)
        Spacer(Modifier.height(pt(18)))
        railItem(Icons.AutoMirrored.Filled.List, "Surahs", Screen.Surahs)
        Spacer(Modifier.weight(1f))
        railItem(Icons.Filled.Settings, "Settings", Screen.Settings)
    }
}

@Composable
private fun railItem(icon: ImageVector, label: String, s: Screen) {
    val tv = LocalTV.current
    val on = Store.screen == s
    Focusable({ Store.screen = s }, Modifier.size(pt(100)), kind = Kind.Tab, radius = 24) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Image(icon, label, Modifier.size(pt(44)), colorFilter = ColorFilter.tint(if (on) tv.goldText else tv.ink))
            TText(label, 18, color = if (on) tv.goldText else tv.mut, weight = FontWeight.SemiBold)
        }
    }
}

/** A calligraphic surah name: the font turns the text "001".."114" into the name. */
@Composable
fun SurahName(n: Int, size: Number, color: Color = LocalTV.current.goldText, modifier: Modifier = Modifier) {
    TText(n.pad3(), size, modifier, color = color, family = SurahNames, maxLines = 1)
}

// ---------------------------------------------------------------- Home

private val SHELF = listOf(1, 18, 36, 55, 67, 112)

@Composable
fun HomeScreen() {
    val tv = LocalTV.current
    val resume = remember { FocusRequester() }
    // the Resume button takes the remote first; asked a few times because the list is still being laid out in the first frames
    LaunchedEffect(Unit) { repeat(3) { kotlinx.coroutines.delay(250); runCatching { resume.requestFocus() } } }
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(pt(14)), contentPadding = PaddingValues(bottom = pt(60))) {
        item { Hero(resume) }
        item { TText("Surahs to open tonight", 38, weight = FontWeight.Bold, modifier = Modifier.padding(top = pt(10))) }
        item { Row(horizontalArrangement = Arrangement.spacedBy(pt(24)), modifier = Modifier.padding(vertical = pt(8))) { SHELF.forEach { SurahTile(it, Modifier.weight(1f)) }; } }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(pt(14)), modifier = Modifier.padding(top = pt(26))) {
                TText("All surahs", 38, weight = FontWeight.Bold)
                Box(Modifier.clip(RoundedCornerShape(50)).background(tv.card).padding(horizontal = pt(14), vertical = pt(4))) { TText("114", 24, color = tv.dim, weight = FontWeight.SemiBold) }
            }
        }
        items((1..114).chunked(6)) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(pt(24)), modifier = Modifier.padding(vertical = pt(8))) {
                row.forEach { SurahTile(it, Modifier.weight(1f)) }
                repeat(6 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun Hero(resume: FocusRequester) {
    val tv = LocalTV.current; val m = Store.meta; val c = Store.content
    Box(Modifier.fillMaxWidth().height(pt(470))) {
        Canvas(Modifier.align(Alignment.TopEnd).size(pt(620))) {
            val ctr = Offset(size.width / 2, size.height / 2)
            listOf(60f, 110f, 160f, 210f, 260f, 300f).forEachIndexed { i, r ->
                drawCircle(tv.gold.copy(alpha = (maxOf(0.06f, 0.5f - i * 0.08f) * if (tv.night) 1f else 0.7f)), r * density / 2f, ctr, style = Stroke(1.4f))
            }
        }
        Column(Modifier.fillMaxSize()) {
            TText((if (Store.started) "Continue where you stopped" else "Begin listening") + " · ${Store.s}:${Store.a}", 22, color = tv.goldText, weight = FontWeight.SemiBold, tracking = 3.2, upper = true)
            SurahName(Store.s, 112, modifier = Modifier.padding(top = pt(6)))
            if (c != null && c.surah == Store.s && c.ayah == Store.a) {
                Box(Modifier.width(pt(1250)).height(pt(210)).graphicsLayerOffscreen().drawWithContent {
                    drawContent()
                    drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black), startY = size.height * 0.8f, endY = size.height), blendMode = androidx.compose.ui.graphics.BlendMode.DstOut)
                }) { ArabicLine(c, size = minOf(64f, c.fontSize * 0.55f), animate = false, centered = false, modifier = Modifier.fillMaxWidth()) }
                if (c.translation.isNotEmpty()) TText(c.translation, 27, color = tv.mut, maxLines = 2, modifier = Modifier.width(pt(1250)).padding(top = pt(4)))
            } else TText(m.en + " · " + m.me, 34, color = tv.mut, modifier = Modifier.padding(vertical = pt(40)))
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(pt(24))) {
                Focusable({ Store.resume() }, Modifier.height(pt(92)), kind = Kind.Gold, requester = resume) {
                    Row(Modifier.padding(horizontal = pt(46)).fillMaxHeight(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(pt(16))) {
                        GlyphIcon(Glyph.Play, 36, Color(0xFF1A1608)); TText(if (Store.started) "Resume · ${m.en} ${Store.s}:${Store.a}" else "Start · ${m.en}", 32, color = Color(0xFF1A1608), weight = FontWeight.Bold)
                    }
                }
                if (Store.started && Store.a > 1) Focusable({ Store.listen(Store.s, 1) }, Modifier.height(pt(92))) {
                    Row(Modifier.padding(horizontal = pt(44)).fillMaxHeight(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(pt(16))) {
                        GlyphIcon(Glyph.Waveform, 36, tv.ink); TText("Start ${m.en} from verse 1", 32, weight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

private fun Modifier.graphicsLayerOffscreen() = this.then(Modifier.graphicsLayer(compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen))

/** One surah on the shelf or in the grid: its number, its calligraphic name, its facts. Select plays it. */
@Composable
fun SurahTile(n: Int, modifier: Modifier = Modifier, onFocus: ((Boolean) -> Unit)? = null, onClick: (() -> Unit)? = null) {
    val tv = LocalTV.current; val m = Surah.get(n)
    Focusable({ if (onClick != null) onClick() else Store.listen(n) }, modifier.height(pt(218)), kind = Kind.Tile, radius = 22, onFocus = onFocus) {
        Column(Modifier.fillMaxSize().padding(horizontal = pt(22), vertical = pt(20))) {
            Box(Modifier.size(pt(60)).border(1.dp, tv.gold, CircleShape), contentAlignment = Alignment.Center) { TText("$n", 24, color = tv.goldText, weight = FontWeight.Bold) }
            Spacer(Modifier.weight(1f))
            SurahName(n, 58)
            TText(m.en, 25, weight = FontWeight.Bold, maxLines = 1, modifier = Modifier.padding(top = pt(8)))
            TText("${m.c} verses · ${m.place}", 20, color = tv.mut, maxLines = 1)
        }
    }
}
