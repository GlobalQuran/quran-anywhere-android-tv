package com.globalquran.tv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.globalquran.tv.Store
import com.globalquran.tv.Surah

private enum class Filter(val title: String) { All("All 114"), Makkan("Makkan"), Madinan("Madinan"), Juz("By juz") }

/** Surahs: a page of its own with filters and a panel for the surah under the remote. */
@Composable
fun SurahsScreen() {
    val tv = LocalTV.current
    var filter by remember { mutableStateOf(Filter.All) }
    var juz by remember { mutableIntStateOf(1) }
    var focused by remember { mutableIntStateOf(0) }
    var picking by remember { mutableStateOf(false) }
    val list = when (filter) {
        Filter.All -> Surah.all
        Filter.Makkan -> Surah.all.filter { it.t != "D" }
        Filter.Madinan -> Surah.all.filter { it.t == "D" }
        Filter.Juz -> Surah.all.filter { it.j == juz }.ifEmpty { Surah.all.lastOrNull { it.j < juz }?.let { listOf(it) } ?: emptyList() }
    }
    val shown = if (focused in 1..114) focused else Store.s
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(pt(20))) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(pt(26))) {
                TText("Surahs", 54, weight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(pt(12))) {
                    Filter.entries.forEach { f ->
                        Focusable({ filter = f }, Modifier.height(pt(56)), kind = Kind.Tab) {
                            Box(Modifier.fillMaxHeight().then(if (filter == f) Modifier.background(if (tv.night) Color(0xFFEFE9D6) else Color(0xFF1B2425), RoundedCornerShape(50)) else Modifier).padding(horizontal = pt(28)), contentAlignment = Alignment.Center) {
                                TText(f.title, 26, color = if (filter == f) (if (tv.night) Color(0xFF131B1C) else Color.White) else tv.mut, weight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
                if (filter == Filter.Juz) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(pt(14))) {
                    Focusable({ juz = maxOf(1, juz - 1) }, Modifier.size(pt(56))) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { TText("−", 30, weight = FontWeight.Bold) } }
                    TText("Juz $juz", 28, weight = FontWeight.SemiBold)
                    Focusable({ juz = minOf(30, juz + 1) }, Modifier.size(pt(56))) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { TText("+", 30, weight = FontWeight.Bold) } }
                }
            }
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(pt(36))) {
                LazyVerticalGrid(GridCells.Fixed(4), Modifier.weight(1f).fillMaxHeight(), horizontalArrangement = Arrangement.spacedBy(pt(22)), verticalArrangement = Arrangement.spacedBy(pt(22)), contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = pt(12), horizontal = pt(8))) {
                    items(list, key = { it.n }) { m -> SurahTile(m.n, onFocus = { f -> if (f) focused = m.n }) }
                }
                Detail(shown) { picking = true }
            }
        }
        if (picking) VersePicker(shown) { picking = false }
    }
}

@Composable
private fun Detail(n: Int, choose: () -> Unit) {
    val tv = LocalTV.current; val m = Surah.get(n)
    Column(Modifier.width(pt(560)).height(pt(780)).clip(RoundedCornerShape(pt(30))).background(tv.card).border(0.5.dp, tv.line, RoundedCornerShape(pt(30))).padding(pt(30)), horizontalAlignment = Alignment.CenterHorizontally) {
        SurahName(n, 120, modifier = Modifier.padding(top = pt(14)))
        TText(m.en, 40, weight = FontWeight.Bold, modifier = Modifier.padding(top = pt(6)))
        TText(m.me, 28, color = tv.mut, italic = true, family = FontFamily.Serif, modifier = Modifier.padding(top = pt(4), bottom = pt(24)))
        Row(Modifier.fillMaxWidth().padding(horizontal = pt(20)).padding(bottom = pt(26)), horizontalArrangement = Arrangement.SpaceBetween) {
            fact("${m.c}", "Verses"); fact("${m.j}", "Juz"); fact(m.place, "Place")
        }
        Focusable({ Store.listen(n, 1) }, Modifier.fillMaxWidth().height(pt(84)), kind = Kind.Gold) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                GlyphIcon(Glyph.Play, 32, Color(0xFF1A1608)); Spacer(Modifier.width(pt(14))); TText("Listen from verse 1", 30, color = Color(0xFF1A1608), weight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(pt(16)))
        Focusable(choose, Modifier.fillMaxWidth().height(pt(84))) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { TText("Choose a verse", 30, weight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun fact(v: String, l: String) {
    val tv = LocalTV.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) { TText(v, 36, weight = FontWeight.Bold); TText(l, 19, color = tv.mut, weight = FontWeight.SemiBold, tracking = 1.6, upper = true) }
}

/** A grid of verse numbers: choose where to begin. */
@Composable
private fun VersePicker(surah: Int, close: () -> Unit) {
    val tv = LocalTV.current; val m = Surah.get(surah)
    BackHandler { close() }
    val start = remember { FocusRequester() }
    androidx.compose.runtime.LaunchedEffect(Unit) { runCatching { start.requestFocus() } }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = if (tv.night) 0.72f else 0.45f)), contentAlignment = Alignment.Center) {
        Column(Modifier.width(pt(1500)).clip(RoundedCornerShape(pt(36))).background(if (tv.night) Color(0xFF1A2426) else Color(0xFFF7F5EC)).padding(pt(44)), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(pt(22))) {
            TText("${m.en} · choose a verse", 40, weight = FontWeight.Bold)
            LazyVerticalGrid(GridCells.Fixed(10), Modifier.height(pt(600)), horizontalArrangement = Arrangement.spacedBy(pt(14)), verticalArrangement = Arrangement.spacedBy(pt(14)), contentPadding = androidx.compose.foundation.layout.PaddingValues(pt(8))) {
                items((1..m.c).toList()) { v ->
                    Focusable({ close(); Store.listen(surah, v) }, Modifier.height(pt(80)), radius = 18, requester = if (v == (if (surah == Store.s) Store.a else 1)) start else null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { TText("$v", 30, weight = FontWeight.Bold) }
                    }
                }
            }
            Focusable(close, Modifier.height(pt(76))) { Box(Modifier.padding(horizontal = pt(54)).fillMaxHeight(), contentAlignment = Alignment.Center) { TText("Cancel", 30, weight = FontWeight.Bold) } }
        }
    }
}
