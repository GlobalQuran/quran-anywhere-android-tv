package com.globalquran.tv

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player as M3Player
import androidx.media3.exoplayer.ExoPlayer
import kotlin.math.sin

/**
 * Plays a verse's voices one after the other (the Arabic reciter, then the translation voice) and reports a level for the rings of light.
 * (A real waveform tap needs the microphone permission on Android, so the rings move to a gentle synthetic pulse while the voice plays.)
 */
class Player(ctx: Context) {
    var playing by mutableStateOf(false); private set
    var progress by mutableDoubleStateOf(0.0); private set
    /** 0...1, smoothed, for the glow and the rings. */
    var level by mutableDoubleStateOf(0.0); private set
    var onVerseEnd: (() -> Unit)? = null
    var onProblem: ((String) -> Unit)? = null

    private val exo = ExoPlayer.Builder(ctx).build()
    private val main = Handler(Looper.getMainLooper())
    private var count = 1
    private var gen = 0

    private val tick = object : Runnable {
        override fun run() {
            val live = playing && exo.isPlaying
            val target = if (live) 0.32 + 0.22 * sin(System.nanoTime() / 1.4e8) * sin(System.nanoTime() / 4.1e8) else 0.0
            level += (target - level) * (if (target > level) 0.3 else 0.08); if (level < 0.002) level = 0.0
            if (live && exo.duration > 0) progress = ((exo.currentMediaItemIndex + exo.currentPosition.toDouble() / exo.duration) / count).coerceIn(0.0, 1.0)
            main.postDelayed(this, 33)
        }
    }

    init {
        exo.addListener(object : M3Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                if (state == M3Player.STATE_ENDED && playing) { progress = 1.0; val g = gen; main.post { if (g == gen && playing) onVerseEnd?.invoke() } }
            }
            override fun onPlayerError(error: PlaybackException) {
                if (!playing) return
                // one voice failed: go on with the next in the verse, else tell the person
                if (exo.hasNextMediaItem()) { exo.seekToNextMediaItem(); exo.prepare(); exo.play() }
                else { playing = false; onProblem?.invoke("This recitation file isn't available") }
            }
        })
        main.post(tick)
    }

    /** Start (or restart) a verse's queue of voices. */
    fun play(urls: List<String>) {
        gen++; progress = 0.0; count = urls.size.coerceAtLeast(1); playing = true
        exo.setMediaItems(urls.map { MediaItem.fromUri(it) }); exo.prepare(); exo.playWhenReady = true
    }

    fun pause() { gen++; playing = false; exo.pause() }
    fun release() { main.removeCallbacksAndMessages(null); exo.release() }
}
