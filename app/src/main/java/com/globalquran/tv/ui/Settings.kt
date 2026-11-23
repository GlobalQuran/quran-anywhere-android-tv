package com.globalquran.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.globalquran.tv.Account
import com.globalquran.tv.ArabicFont
import com.globalquran.tv.ListenKind
import com.globalquran.tv.StageBackground
import com.globalquran.tv.Store
import com.globalquran.tv.ThemeChoice
import java.util.Locale

private enum class Pane(val title: String) { Arabic("Arabic text"), Translation("Translation"), Reciter("Reciter"), Voice("Translation voice"), Look("Look"), AccountPane("Account") }

private fun languageName(code: String): String = Locale(code).getDisplayLanguage(Locale.ENGLISH).ifEmpty { code.uppercase() }.replaceFirstChar { it.uppercase() }

/** Settings: Arabic text, Translation, Reciter, Translation voice, Look and Account. What changes here follows the signed-in account to the person's other devices. */
@Composable
fun SettingsScreen() {
    val tv = LocalTV.current
    var pane by remember { mutableStateOf(Pane.Arabic) }
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(pt(40))) {
        Column(Modifier.width(pt(480)).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(pt(10))) {
            TText("Settings", 54, weight = FontWeight.Bold, modifier = Modifier.padding(bottom = pt(14)))
            Pane.entries.forEach { p ->
                Focusable({ pane = p }, Modifier.fillMaxWidth().height(pt(78)), kind = if (pane == p) Kind.Tile else Kind.Plain, radius = 22, onFocus = { if (it) pane = p }) {
                    Row(Modifier.fillMaxSize().padding(horizontal = pt(26)), verticalAlignment = Alignment.CenterVertically) {
                        TText(p.title, 30, color = if (pane == p) tv.goldText else tv.ink, weight = FontWeight.SemiBold)
                    }
                }
            }
        }
        LazyColumn(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(pt(14)), contentPadding = PaddingValues(vertical = pt(10), horizontal = pt(8))) {
            when (pane) {
                Pane.Arabic -> arabic()
                Pane.Translation -> translation()
                Pane.Reciter -> reciter()
                Pane.Voice -> voice()
                Pane.Look -> look()
                Pane.AccountPane -> item { AccountPane() }
            }
        }
    }
}

@Composable
private fun OptionRow(title: String, on: Boolean, detail: String? = null, onClick: () -> Unit) {
    val tv = LocalTV.current
    Focusable(onClick, Modifier.fillMaxWidth().heightIn(min = pt(84)), radius = 22) {
        Row(Modifier.fillMaxWidth().padding(horizontal = pt(28), vertical = pt(16)), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(pt(18))) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(pt(4))) {
                TText(title, 30, weight = FontWeight.SemiBold, maxLines = 1)
                if (detail != null) TText(detail, 22, color = tv.mut, maxLines = 2)
            }
            GlyphIcon(if (on) Glyph.Check else Glyph.Circle, 34, if (on) tv.goldText else tv.dim)
        }
    }
}

@Composable
private fun PaneTitle(title: String, note: String? = null) {
    val tv = LocalTV.current
    Column(Modifier.padding(start = pt(6), bottom = pt(10)), verticalArrangement = Arrangement.spacedBy(pt(6))) {
        TText(title, 40, weight = FontWeight.Bold)
        if (note != null) TText(note, 24, color = tv.mut)
    }
}

@Composable
private fun Label(text: String, top: Int = 0) { TText(text, 26, color = LocalTV.current.mut, weight = FontWeight.SemiBold, modifier = Modifier.padding(start = pt(8), top = pt(top))) }

private fun androidx.compose.foundation.lazy.LazyListScope.arabic() {
    item { PaneTitle("Arabic text", "The Madani Mushaf is the Qur'an's own lettering, one glyph to each word, with the tajweed colours built in.") }
    items(ArabicFont.entries) { f -> OptionRow(f.title, Store.font == f, if (f == ArabicFont.Mushaf) "As printed in the Madani Mushaf" else "A clear naskh, coloured by the tajweed rules") { Store.pickFont(f) } }
    item { OptionRow("Tajweed colours", Store.tajweed, if (Store.tajweed) "On" else "Off") { Store.pickTajweed(!Store.tajweed) } }
    item { OptionRow("Transliteration", Store.translit, if (Store.translit) "Shown under the Arabic" else "Hidden") { Store.pickTranslit(!Store.translit) } }
    item {
        val tv = LocalTV.current
        Store.content?.let { c ->
            Box(Modifier.fillMaxWidth().padding(top = pt(8)).background(tv.card, RoundedCornerShape(pt(24))).padding(vertical = pt(22), horizontal = pt(20)), contentAlignment = Alignment.Center) { ArabicLine(c, size = 60, animate = false) }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.translation() {
    item { PaneTitle("Translation", "Shown under the Arabic. Its language also picks the voice when Translation voice is on Automatic.") }
    item { OptionRow("Off", Store.tr.isEmpty(), "Arabic only") { Store.pickTranslation("") } }
    if (Store.trs.isEmpty()) item { TText(if (Store.listsLoaded) "The list couldn't be loaded. Check your connection." else "Loading…", 26, color = LocalTV.current.mut, modifier = Modifier.padding(pt(16))) }
    items(Store.trs, key = { it.id }) { t -> OptionRow(t.name, Store.tr == t.id, languageName(t.lang)) { Store.pickTranslation(t.id) } }
}

private fun androidx.compose.foundation.lazy.LazyListScope.reciter() {
    item { PaneTitle("Reciter", "Choose Off to hear only the translation voice.") }
    item { OptionRow("Off", Store.reciter.isEmpty(), "No Arabic recitation") { Store.pickReciter("") } }
    if (Store.recs.isEmpty()) item { TText(if (Store.listsLoaded) "The list couldn't be loaded. Check your connection." else "Loading…", 26, color = LocalTV.current.mut, modifier = Modifier.padding(pt(16))) }
    items(Store.recs, key = { it.id }) { r -> OptionRow(r.name, Store.reciter == r.id) { Store.pickReciter(r.id) } }
}

private fun androidx.compose.foundation.lazy.LazyListScope.voice() {
    item { PaneTitle("Translation voice", "A voice that reads the translation after the Arabic. With the reciter Off, it is the only voice you hear.") }
    item { OptionRow("Off", Store.trRec.isEmpty()) { Store.pickTrRec("") } }
    item { OptionRow("Automatic", Store.trRec == "auto", "The voice for the translation's language: " + (if (Store.trVoice().isEmpty()) "none for this translation" else Store.recName(Store.trVoice()))) { Store.pickTrRec("auto") } }
    items(Store.trRecs, key = { it.id }) { r -> OptionRow(r.name, Store.trRec == r.id, languageName(r.lang)) { Store.pickTrRec(r.id) } }
}

private fun androidx.compose.foundation.lazy.LazyListScope.look() {
    item { PaneTitle("Look") }
    item { Label("Theme") }
    items(ThemeChoice.entries) { t -> OptionRow(t.title, Store.theme == t, if (t == ThemeChoice.Auto) "Follows the TV's setting" else null) { Store.pickTheme(t) } }
    item { Label("Listen view", 14) }
    items(ListenKind.entries) { k -> OptionRow(k.title, Store.listenKind == k, if (k == ListenKind.Verse) "The verse large, on the light" else "The framed book page") { Store.pickListenKind(k) } }
    item { Label("Background", 14) }
    items(StageBackground.entries) { b -> OptionRow(b.title, Store.bg == b) { Store.pickBackground(b) } }
}

@Composable
private fun AccountPane() {
    val tv = LocalTV.current
    val scope = rememberCoroutineScope()
    var confirmDelete by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(pt(14))) {
        PaneTitle("Account", "Optional. Signing in brings your reciter, translation, Arabic text and light or dark across from your other devices, and keeps them the same from now on.")
        if (Account.signedIn) {
            Card {
                TText(Account.email ?: "Signed in", 32, weight = FontWeight.SemiBold)
                TText("Your settings are in step with this account.", 24, color = tv.goldText)
            }
            Action("Sync now") { scope.launch { Account.pull(); Store.say("Synced") } }
            Action("Sign out") { Account.signOut() }
            if (!confirmDelete) Action("Delete my account…") { confirmDelete = true }
            else Card {
                TText("Delete your Global Quran account?", 30, weight = FontWeight.SemiBold)
                TText("This removes the account and its saved settings. It can't be undone.", 24, color = tv.mut)
                Row(horizontalArrangement = Arrangement.spacedBy(pt(14)), modifier = Modifier.padding(top = pt(10))) {
                    Box(Modifier.weight(1f)) { Action("Cancel") { confirmDelete = false } }
                    Box(Modifier.weight(1f)) { Action("Delete account") { scope.launch { if (!Account.deleteAccount()) Store.say("Couldn't delete the account"); confirmDelete = false } } }
                }
            }
        } else when (val f = Account.flow) {
            Account.Flow.Starting -> Card { TText("Getting a code…", 30) }
            is Account.Flow.Waiting -> {
                Card {
                    TText("On your phone or computer, go to", 26, color = tv.mut)
                    TText(f.uri, 40, color = tv.goldText, weight = FontWeight.Bold)
                    TText("and enter", 26, color = tv.mut, modifier = Modifier.padding(top = pt(8)))
                    TText(f.code, 96, weight = FontWeight.Bold, family = FontFamily.Monospace, tracking = 10)
                    TText("Waiting for you to approve…", 24, color = tv.mut, modifier = Modifier.padding(top = pt(8)))
                }
                Action("Cancel") { Account.cancelSignIn() }
            }
            else -> {
                when (f) {
                    Account.Flow.Unavailable -> Note("Sign-in isn't available yet. The app works fully without it.")
                    Account.Flow.Failed -> Note("Couldn't reach the sign-in service. Try again.")
                    Account.Flow.Expired -> Note("That code ran out. Get a new one.")
                    else -> {}
                }
                Action("Sign in", gold = true) { Account.startSignIn() }
            }
        }
    }
}

@Composable
private fun Note(t: String) { TText(t, 26, color = LocalTV.current.goldText, modifier = Modifier.padding(start = pt(6), bottom = pt(4))) }

@Composable
private fun Action(title: String, gold: Boolean = false, onClick: () -> Unit) {
    Focusable(onClick, Modifier.fillMaxWidth().height(pt(if (gold) 92 else 80)), kind = if (gold) Kind.Gold else Kind.Plain) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { TText(title, if (gold) 32 else 30, weight = FontWeight.Bold, color = if (gold) androidx.compose.ui.graphics.Color(0xFF1A1608) else LocalTV.current.ink, align = TextAlign.Center) }
    }
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    val tv = LocalTV.current
    Column(Modifier.fillMaxWidth().background(tv.card, RoundedCornerShape(pt(26))).border(0.5.dp, tv.line, RoundedCornerShape(pt(26))).padding(pt(32)), verticalArrangement = Arrangement.spacedBy(pt(10))) { content() }
}
