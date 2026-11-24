package com.globalquran.tv

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.security.KeyStore
import java.time.Instant
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Optional sign-in by code (the TV shows a code, the person approves it on a phone or computer), and the synced settings and place.
 * Same device token the phone apps use. Nothing here is required: the app works fully signed out.
 */
object Account {
    sealed interface Flow {
        data object Idle : Flow
        data object Starting : Flow
        data class Waiting(val code: String, val uri: String, val expires: Instant) : Flow
        data object Expired : Flow
        data object Unavailable : Flow      // the login service has no TV sign-in yet
        data object Failed : Flow
    }

    private lateinit var prefs: SharedPreferences
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    var flow by mutableStateOf<Flow>(Flow.Idle); private set
    var signedIn by mutableStateOf(false); private set
    var email by mutableStateOf<String?>(null); private set
    /** Called with the account's synced document once it has been read (see Store.adopt). */
    var onRemote: ((JSONObject) -> Unit)? = null

    private var access: Pair<String, Instant>? = null
    private var pollJob: Job? = null
    private var lastStatus = 0

    fun init(ctx: Context) {
        prefs = ctx.getSharedPreferences("gq-account", Context.MODE_PRIVATE)
        signedIn = refreshToken() != null; email = prefs.getString("email", null)
    }

    // sign in
    fun startSignIn() {
        pollJob?.cancel(); flow = Flow.Starting
        pollJob = scope.launch {
            val r = send("POST", "/api/gq/app/device/start", JSONObject().put("app", GQConfig.APP_ID), null)
            val device = r?.second?.optString("device_code").orEmpty(); val code = r?.second?.optString("user_code").orEmpty()
            if (r == null || r.first != 200 || device.isEmpty() || code.isEmpty()) { flow = if (lastStatus == 404 || lastStatus == 405) Flow.Unavailable else Flow.Failed; return@launch }
            val uri = r.second.optString("verification_uri").ifEmpty { "globalquran.com/watch" }
            val life = r.second.optDouble("expires_in", 600.0); val interval = maxOf(r.second.optDouble("interval", 5.0), 2.0)
            val expires = Instant.now().plusSeconds(life.toLong())
            flow = Flow.Waiting(code, uri, expires)
            while (isActive && Instant.now() < expires) {
                delay((interval * 1000).toLong())
                val p = send("POST", "/api/gq/app/device/poll", JSONObject().put("device_code", device), null) ?: continue
                if (p.first == 200 && p.second.optString("status") == "approved" && p.second.optString("refresh_token").isNotEmpty()) {
                    setRefreshToken(p.second.getString("refresh_token"))
                    p.second.optString("token").takeIf { it.isNotEmpty() }?.let { access = it to Instant.now().plusSeconds(p.second.optLong("expires_in", 900)) }
                    adopt(p.second.optJSONObject("user"))
                    signedIn = true; flow = Flow.Idle; pull(); return@launch
                }
                if (p.second.optString("status") == "expired" || p.first == 410) break
            }
            if (isActive) flow = Flow.Expired
        }
    }

    fun cancelSignIn() { pollJob?.cancel(); flow = Flow.Idle }

    private fun adopt(user: JSONObject?) { user?.optString("email")?.takeIf { it.isNotEmpty() }?.let { email = it; prefs.edit().putString("email", it).apply() } }

    fun signOut() {
        val r = refreshToken(); clear()
        if (r != null) scope.launch { send("POST", "/api/gq/app/logout", JSONObject().put("refresh_token", r), null) }
    }

    suspend fun deleteAccount(): Boolean {
        val t = token() ?: return false
        val r = send("POST", "/api/gq/account/delete", JSONObject().put("confirm", true), t) ?: return false
        if (r.first != 200) return false
        clear(); return true
    }

    private fun clear() {
        prefs.edit().remove("refresh").remove("email").apply(); access = null; signedIn = false; email = null
    }

    // tokens
    private suspend fun token(): String? {
        access?.let { if (Instant.now().plusSeconds(60) < it.second) return it.first }
        val refresh = refreshToken() ?: return null
        val r = send("POST", "/api/gq/app/refresh", JSONObject().put("refresh_token", refresh), null) ?: return null
        if (r.first == 401) { clear(); return null }
        val t = r.second.optString("token")
        if (r.first != 200 || t.isEmpty()) return null
        access = t to Instant.now().plusSeconds(r.second.optLong("expires_in", 900)); adopt(r.second.optJSONObject("user"))
        return t
    }

    // the synced document: {bm, pos, set:{...}}. The whole document is kept; only the keys this app owns change.
    suspend fun pull() {
        if (!signedIn) return
        syncDoc()?.let { onRemote?.invoke(it) }
    }

    /** Writes the given settings (and place) into the account's document, leaving every other key as it was. */
    suspend fun push(set: Map<String, String>, pos: String) {
        if (!signedIn) return
        val doc = syncDoc() ?: return
        val t = token() ?: return
        val s = doc.optJSONObject("set") ?: JSONObject()
        for ((k, v) in set) s.put(k, v)
        doc.put("set", s); doc.put("pos", pos)
        send("PUT", "/api/gq/sync", JSONObject().put("data", doc), t)   // the server reads body.data
    }

    private suspend fun syncDoc(): JSONObject? {
        val t = token() ?: return null
        val r = send("GET", "/api/gq/sync", null, t) ?: return null
        if (r.first != 200) return null
        return r.second.optJSONObject("data") ?: r.second
    }

    // network
    private suspend fun send(method: String, path: String, body: JSONObject?, token: String?): Pair<Int, JSONObject>? = withContext(Dispatchers.IO) {
        runCatching {
            val c = GQConfig.open(GQConfig.AUTH + path, method)
            c.setRequestProperty("Content-Type", "application/json")
            token?.let { c.setRequestProperty("Authorization", "Bearer $it") }
            if (body != null) { c.doOutput = true; c.outputStream.use { it.write(body.toString().toByteArray()) } }
            val code = c.responseCode; lastStatus = code
            val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            code to (runCatching { JSONObject(text) }.getOrNull() ?: JSONObject())
        }.getOrNull()
    }

    // the device token lives encrypted with a key in the Android Keystore, never in plain preferences
    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey("gq-tv-refresh", null) as? SecretKey)?.let { return it }
        val g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        g.init(KeyGenParameterSpec.Builder("gq-tv-refresh", KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        return g.generateKey()
    }

    private fun setRefreshToken(v: String) {
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        val enc = c.doFinal(v.toByteArray())
        prefs.edit().putString("refresh", Base64.encodeToString(c.iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(enc, Base64.NO_WRAP)).apply()
    }

    private fun refreshToken(): String? = runCatching {
        val p = prefs.getString("refresh", null)?.split(":") ?: return null
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, Base64.decode(p[0], Base64.NO_WRAP))) }
        String(c.doFinal(Base64.decode(p[1], Base64.NO_WRAP)))
    }.getOrNull()
}
