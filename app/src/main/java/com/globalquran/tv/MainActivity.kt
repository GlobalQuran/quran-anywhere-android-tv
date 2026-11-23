package com.globalquran.tv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.globalquran.tv.ui.App

class MainActivity : ComponentActivity() {
    /** The test switches in the launch intent are honoured only in debuggable builds, never in the store release. */
    private val debuggable get() = (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (debuggable) Store.debug(intent?.extras)
        Store.start()
        setContent { App() }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        if (debuggable) Store.debug(intent.extras)
    }

    override fun onStop() { super.onStop(); Store.pause() }
}
