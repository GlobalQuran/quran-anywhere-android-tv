package com.globalquran.tv

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

enum class Screen { Home, Surahs, Settings, Listen }

private val RTL_LANGS = setOf("ar", "fa", "ur", "he", "ps", "sd", "ug", "dv", "ku")

/**
 * All of the app's state and logic: where we are, what shows, what plays, the settings, and their sync with the account.
 * Intent extras such as `--ei s 2 --ei a 255 --es theme day --es screen listen` override the saved settings (handy for testing).
 */
object Store {
    private lateinit var p: SharedPreferences
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    lateinit var player: Player; private set

    // where we are
    var s by mutableStateOf(1); private set
    var a by mutableStateOf(1); private set
    /** false until something has been played, so Home can offer "Start" rather than "Resume". */
    var started by mutableStateOf(false); private set

    // what shows (the keys these use in the account's synced settings are the web reader's)
    var theme by mutableStateOf(ThemeChoice.Night); private set
    var tr by mutableStateOf("en.sahih"); private set               // "" = no translation
    private var trOthers = listOf<String>()                          // more translations chosen on other devices, kept as they were
    var font by mutableStateOf(ArabicFont.Mushaf); private set
    var tajweed by mutableStateOf(true); private set
    var translit by mutableStateOf(false); private set
    var listenKind by mutableStateOf(ListenKind.Verse); private set  // TV only: not synced
    var bg by mutableStateOf(StageBackground.Ripples); private set

    // what plays
    var reciter by mutableStateOf("ar.alafasy"); private set        // "" = off
    var trRec by mutableStateOf("auto"); private set                // "" off, "auto", or an id

    // data
    var trs by mutableStateOf(listOf<TranslationInfo>()); private set
    var recs by mutableStateOf(listOf<ReciterInfo>()); private set      // Arabic
    var trRecs by mutableStateOf(listOf<ReciterInfo>()); private set    // other languages
    var allRecs by mutableStateOf(listOf<ReciterInfo>()); private set
    var listsLoaded by mutableStateOf(false); private set

    // live
    var screen by mutableStateOf(Screen.Home)
    /** Listen sets this: it hides the player buttons and returns true if they were showing (Back then does nothing more). */
    var listenBack: (() -> Boolean)? = null
    var content by mutableStateOf<VerseContent?>(null); private set
    var shown by mutableStateOf(true); private set
    var toast by mutableStateOf<String?>(null); private set
    var verseFailed by mutableStateOf(false); private set
    var pulse by mutableStateOf(0L); private set   // uptime (ms) of the last new verse, for the ripple that goes out

    private var token = 0L
    private var loaded = false
    private var adopting = false
    private var toastJob: Job? = null
    private var pushJob: Job? = null
    private var showJob: Job? = null

    val meta get() = Surah.get(s)
    val playing get() = player.playing
    val translationInfo get() = trs.firstOrNull { it.id == tr }
    val trName get() = if (tr.isEmpty()) "Off" else translationInfo?.name ?: tr

    fun init(ctx: Context) {
        p = ctx.getSharedPreferences("gq", Context.MODE_PRIVATE)
        player = Player(ctx)
        player.onVerseEnd = { step(1, play = true) }
        player.onProblem = { say(it) }
        Account.onRemote = { adopt(it) }
        loadPrefs()
    }

    private fun loadPrefs() {
        s = p.getInt("s", 1).coerceIn(1, 114); a = p.getInt("a", 1).coerceIn(1, meta.c)
        started = p.getBoolean("started", false)
        ThemeChoice.of(p.getString("theme", null))?.let { theme = it }
        tr = p.getString("tr", "en.sahih")!!.let { if (it == "none") "" else it }
        trOthers = p.getString("trOthers", "")!!.split(",").filter { it.isNotEmpty() }
        ArabicFont.entries.firstOrNull { it.key == p.getString("font", null) }?.let { font = it }
        tajweed = p.getBoolean("tajweed", true); translit = p.getBoolean("tlit", false)
        ListenKind.of(p.getString("listenKind", null))?.let { listenKind = it }
        StageBackground.of(p.getString("lsbg", null))?.let { bg = it }
        reciter = p.getString("reciter", "ar.alafasy")!!.let { if (it == "off") "" else it }
        trRec = p.getString("trrec", "auto")!!.let { if (it == "off") "" else it }
        loaded = true
    }

    /** Test switches from the launch intent. They win over, and are not saved over, the stored settings for this run. */
    fun debug(x: Bundle?) {
        x ?: return
        if (x.getBoolean("reset")) { p.edit().clear().apply(); loaded = false; loadPrefs() }
        adopting = true
        if (x.containsKey("s")) s = x.getInt("s").coerceIn(1, 114)
        if (x.containsKey("a")) a = x.getInt("a").coerceIn(1, meta.c)
        if (x.containsKey("started")) started = x.getBoolean("started") || x.getInt("started", 0) == 1
        x.getString("theme")?.let { ThemeChoice.of(it)?.let { t -> theme = t } }
        x.getString("listenKind")?.let { ListenKind.of(it)?.let { t -> listenKind = t } }
        x.getString("lsbg")?.let { StageBackground.of(it)?.let { t -> bg = t } }
        x.getString("font")?.let { f -> ArabicFont.entries.firstOrNull { it.key == f }?.let { font = it } }
        x.getString("screen")?.let { screen = when (it) { "listen" -> Screen.Listen; "surahs" -> Screen.Surahs; "settings" -> Screen.Settings; else -> Screen.Home } }
        adopting = false
        scope.launch { show(quiet = true); if (x.getInt("autoplay", 0) == 1 && screen == Screen.Listen) playNow() }
    }

    // start
    fun start() {
        scope.launch {
            val l = async { loadLists() }
            show(quiet = true)
            l.await()
            Account.pull()
        }
    }

    private suspend fun loadLists() {
        runCatching { trs = Api.translations() }
        runCatching {
            val l = Api.reciters(); allRecs = l
            recs = l.filter { it.lang == "ar" }.sortedWith(compareBy({ it.id != "ar.alafasy" }, { it.name }))
            trRecs = l.filter { it.lang != "ar" }.sortedWith(compareBy({ it.lang }, { it.name }))
        }
        listsLoaded = true
    }

    fun say(m: String) {
        toast = m; toastJob?.cancel()
        toastJob = scope.launch { delay(2600); toast = null }
    }

    // settings: each is saved at once, and (signed in) pushed to the account two seconds after the last change
    private fun changed(redraw: Boolean = true) { if (loaded && !adopting) { schedulePush(); if (redraw) reshow() } }
    fun pickTheme(v: ThemeChoice) { theme = v; p.edit().putString("theme", v.key).apply(); changed(false) }
    fun pickTranslation(id: String) { tr = id; p.edit().putString("tr", id).apply(); changed(); if (playing) playNow() }
    fun pickFont(v: ArabicFont) { font = v; p.edit().putString("font", v.key).apply(); changed() }
    fun pickTajweed(v: Boolean) { tajweed = v; p.edit().putBoolean("tajweed", v).apply(); changed() }
    fun pickTranslit(v: Boolean) { translit = v; p.edit().putBoolean("tlit", v).apply(); changed() }
    fun pickListenKind(v: ListenKind) { listenKind = v; p.edit().putString("listenKind", v.key).apply() }
    fun pickBackground(v: StageBackground) { bg = v; p.edit().putString("lsbg", v.key).apply(); changed(false) }
    fun pickReciter(id: String) { reciter = id; p.edit().putString("reciter", id).apply(); changed(false); if (playing) playNow() }
    fun pickTrRec(id: String) { trRec = id; p.edit().putString("trrec", id).apply(); changed(false); if (playing) playNow() }

    // sync with the account (the web reader's keys; the TV writes only the ones it owns)
    private fun ownedSet(): Map<String, String> {
        val list = (listOf(tr).filter { it.isNotEmpty() } + trOthers.filter { it != tr }).joinToString(",")
        return mapOf("theme" to theme.key, "trs" to list, "tr" to tr, "reciter" to reciter, "rtr" to trRec, "font" to font.key,
            "tajweed" to if (tajweed) "1" else "0", "tlit" to if (translit) "1" else "0", "lsbg" to bg.key)
    }
    private val pos get() = "$s:$a"

    private fun schedulePush() {
        if (!Account.signedIn) return
        pushJob?.cancel()
        pushJob = scope.launch { delay(2000); Account.push(ownedSet(), pos) }
    }

    /** The account's document arrived: its settings replace this TV's (the person's choices follow them). With none saved yet, this TV's are saved instead. */
    private fun adopt(doc: JSONObject) {
        val set = doc.optJSONObject("set") ?: JSONObject()
        val owned = listOf("theme", "trs", "tr", "reciter", "rtr", "font", "tajweed", "tlit", "lsbg")
        if (owned.none { set.has(it) }) { pushJob?.cancel(); scope.launch { Account.push(ownedSet(), pos) }; return }
        adopting = true
        fun str(k: String) = if (set.has(k)) set.opt(k)?.toString() else null
        str("theme")?.let { ThemeChoice.of(it)?.let { t -> pickTheme(t) } }
        val trsStr = str("trs")
        if (trsStr != null) { val l = trsStr.split(",").filter { it.isNotEmpty() }; pickTranslation(l.firstOrNull() ?: ""); trOthers = l.drop(1); p.edit().putString("trOthers", trOthers.joinToString(",")).apply() }
        else str("tr")?.let { pickTranslation(it) }
        str("reciter")?.let { pickReciter(if (it == "off") "" else it) }
        str("rtr")?.let { pickTrRec(if (it == "off") "" else it) }
        str("font")?.let { f -> pickFont(ArabicFont.entries.firstOrNull { it.key == f } ?: ArabicFont.Mushaf) }
        str("tajweed")?.let { pickTajweed(it != "0") }
        str("tlit")?.let { pickTranslit(it == "1") }
        str("lsbg")?.let { pickBackground(StageBackground.of(it) ?: StageBackground.Ripples) }
        if (!started) {
            val q = doc.optString("pos").split(":").mapNotNull { it.toIntOrNull() }
            if (q.isNotEmpty() && q[0] in 1..114) { s = q[0]; a = (if (q.size > 1) q[1] else 1).coerceIn(1, meta.c); started = true; p.edit().putInt("s", s).putInt("a", a).putBoolean("started", true).apply() }
        }
        adopting = false
        reshow()
    }

    // what arrives on screen
    fun reshow() { showJob?.cancel(); showJob = scope.launch { show(quiet = true) } }

    suspend fun show(quiet: Boolean = false) {
        val my = ++token
        if (!quiet && content != null) shown = false
        verseFailed = false
        val i = a - 1; val m = meta
        var words: List<MushafWord>? = null
        if (font == ArabicFont.Mushaf || translit) words = runCatching { Api.qcf(s).getOrNull(i) }.getOrNull()
        val useMushaf = font == ArabicFont.Mushaf && words != null && Woff2.available

        val ids = ArrayList<String>()
        if (!useMushaf) ids += listOf("quran-uthmani", "quran-tajweed")
        if (tr.isNotEmpty()) ids += tr
        var text = emptyMap<String, List<String>>()
        if (ids.isNotEmpty()) {
            val r = runCatching { Api.surahText(s, ids) }
            if (r.isFailure) { if (my == token) { verseFailed = true; shown = true }; return }
            text = r.getOrThrow()
        }
        if (my != token) return

        val arabic: List<ArabicWord>; val plain: String; var colourFont = false
        if (useMushaf && words != null) {
            val pages = words.map { it.page }.toSet()
            val plainOk = pages.map { MushafFonts.ensure(it, false) }.all { it }
            if (tajweed) pages.forEach { MushafFonts.ensure(it, true) }
            colourFont = tajweed && pages.all { MushafFonts.ready(it, true) }
            if (plainOk || colourFont) {
                arabic = words.mapIndexed { n, w -> ArabicWord(n, w.glyph, w.page, emptyList()) }
                plain = words.filter { !it.isEnd }.joinToString(" ") { it.uthmani }
            } else {   // the page fonts could not be loaded: Amiri Quran with the tajweed markup instead
                val t = runCatching { Api.surahText(s, listOf("quran-uthmani", "quran-tajweed")) }.getOrNull() ?: emptyMap()
                val uth = t["quran-uthmani"]?.getOrNull(i).orEmpty()
                arabic = Tajweed.words(if (tajweed) t["quran-tajweed"]?.getOrNull(i) ?: uth else uth, tajweed); plain = uth
            }
        } else {
            val uth = text["quran-uthmani"]?.getOrNull(i).orEmpty()
            val tjv = text["quran-tajweed"]?.getOrNull(i) ?: uth
            arabic = Tajweed.words(if (tajweed) tjv else uth, tajweed); plain = uth
        }
        if (my != token) return

        val tl = if (translit) words?.filter { !it.isEnd }?.joinToString(" ") { it.translit }?.trim().orEmpty() else ""
        val trText = if (tr.isEmpty()) "" else text[tr]?.getOrNull(i).orEmpty()
        val info = translationInfo; val n = plain.length
        val fs = when { n <= 40 -> 132; n <= 90 -> 108; n <= 160 -> 84; n <= 260 -> 66; n <= 400 -> 54; n <= 600 -> 44; else -> 36 }
        val old = content
        val keep = quiet && old != null && old.surah == s && old.ayah == a
        if (!quiet && !shown) delay(300)
        if (my != token) return
        content = VerseContent(s, a, m.en, arabic, tl, trText, RTL_LANGS.contains(info?.lang ?: ""), info?.name ?: "", fs, colourFont, if (keep) old!!.token else System.nanoTime())
        pulse = android.os.SystemClock.uptimeMillis(); shown = true
    }

    // moving
    private fun go(ns: Int, na: Int, play: Boolean? = null) {
        val n = ns.coerceIn(1, 114); val v = na.coerceIn(1, Surah.get(n).c)
        s = n; a = v; p.edit().putInt("s", s).putInt("a", a).apply(); schedulePush()
        scope.launch { show() }
        if (play == true || (play == null && playing)) playNow()
    }

    fun step(dir: Int, play: Boolean = false) {
        var ns = s; var na = a + dir
        if (na > Surah.get(ns).c) { if (ns == 114) { pause(); return }; ns++; na = 1 }
        else if (na < 1) { if (ns == 1) return; ns--; na = Surah.get(ns).c }
        go(ns, na, if (play) true else null)
    }

    /** Opens a surah in Listen from its first verse (or the saved verse when it is the one in progress) and starts it. */
    fun listen(surah: Int, ayah: Int? = null) {
        val na = ayah ?: if (surah == s && started) a else 1
        screen = Screen.Listen
        go(surah, na, true)
    }
    fun resume() = listen(s, a)
    fun closeListen() { pause(); screen = Screen.Home }

    // audio
    private fun recUrl(id: String, global: Int): String {
        val kbs = allRecs.firstOrNull { it.id == id }?.kbs ?: "128"
        return "${GQConfig.AUDIO}/$id/mp3/${kbs}kbs/$global.mp3"
    }
    fun trVoice(): String {
        if (trRec == "auto") { val l = translationInfo?.lang ?: ""; return if (l.isEmpty()) "" else trRecs.firstOrNull { it.lang == l }?.id ?: "" }
        return trRec
    }
    /** The two voices that play for a verse: the Arabic reciter and the translation voice ("" = none; with neither chosen, Alafasy recites). */
    val voiceIds: Pair<String, String> get() { val t = trVoice(); return if (reciter.isEmpty() && t.isEmpty()) "ar.alafasy" to "" else reciter to t }
    private fun voices(vs: Int, va: Int): List<String> {
        val gl = Surah.get(vs).g + va - 1; val v = voiceIds
        return listOf(v.first, v.second).filter { it.isNotEmpty() }.map { recUrl(it, gl) }
    }
    fun playNow() {
        started = true; p.edit().putBoolean("started", true).apply()
        player.play(voices(s, a))
    }
    fun pause() = player.pause()
    fun toggle() { if (playing) pause() else playNow() }
    fun recName(id: String): String = when {
        id.isEmpty() -> "Off"
        id == "auto" -> trVoice().let { v -> if (v.isEmpty()) "Auto (this translation has no voice)" else "Auto: " + (allRecs.firstOrNull { it.id == v }?.name ?: v) }
        else -> allRecs.firstOrNull { it.id == id }?.name ?: id
    }
}
