package com.globalquran.tv

import java.net.HttpURLConnection
import java.net.URL

/**
 * Where this app talks to. APP_ID is the app version the admin hides translations and reciters per ("Where it shows"); API_KEY identifies this front end in the usage pages
 * (an identification key, not a secret; it goes to the API host only).
 */
object GQConfig {
    const val API = "https://api.globalquran.com"
    const val AUTH = "https://api-login.globalquran.com"
    const val AUDIO = "https://audio.globalquran.com"
    const val ASSETS = "https://cdn.globalquran.com"
    /** Which device this is, for sign-in (the account lists it as "Android TV"). */
    const val APP_ID = "androidtv"
    /** The app version for the lists: one "TV" entry shared by both TV apps, so what the admin shows or hides for the TV applies to Apple TV and Android TV alike. */
    const val LIST_APP = "tv"
    const val API_KEY = "gq_androidtv_c543f104d136c121a26632e05f76ccf2"

    fun open(url: String, method: String = "GET"): HttpURLConnection {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = method; c.connectTimeout = 15000; c.readTimeout = 30000
        if (url.startsWith("$API/")) c.setRequestProperty("X-API-Key", API_KEY)
        return c
    }
}
