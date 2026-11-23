package com.globalquran.tv

import android.app.Application

class GQApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Surah.load(this); Api.init(this); MushafFonts.init(this); Account.init(this); Store.init(this)
    }
}
