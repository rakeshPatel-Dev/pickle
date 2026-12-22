package com.pickle.app.util

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.pickle.app.R
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

// Soft keyboard clicks that loop while the typing indicator is on screen.
// USAGE_ASSISTANCE_SONIFICATION follows system UI volume and stays silent in silent/vibrate mode.
@Singleton
class TypingSound @Inject constructor(@ApplicationContext context: Context) {
    private val pool = SoundPool.Builder()
        .setMaxStreams(1)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private var loaded = false
    private var wantPlaying = false
    private var streamId = 0
    private val soundId: Int

    init {
        pool.setOnLoadCompleteListener { _, _, status ->
            synchronized(this) {
                loaded = status == 0
                if (loaded && wantPlaying) startLoopLocked()
            }
        }
        soundId = pool.load(context, R.raw.typing_sound, 1)
    }

    @Synchronized
    fun start() {
        wantPlaying = true
        if (loaded) startLoopLocked()
    }

    @Synchronized
    fun stop() {
        wantPlaying = false
        if (streamId != 0) {
            pool.stop(streamId)
            streamId = 0
        }
    }

    private fun startLoopLocked() {
        if (streamId == 0) streamId = pool.play(soundId, VOLUME, VOLUME, 1, -1, 1f)
    }

    private companion object {
        const val VOLUME = 1.0f
    }
}
