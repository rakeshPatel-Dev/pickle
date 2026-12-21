package com.pickle.app.util

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.pickle.app.R
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

// Small send confirmation, independent of the notification channel.
// USAGE_ASSISTANCE_SONIFICATION follows system UI volume and stays silent in silent/vibrate mode.
@Singleton
class SendSound @Inject constructor(@ApplicationContext context: Context) {
    private val pool = SoundPool.Builder()
        .setMaxStreams(2)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    @Volatile
    private var loaded = false
    private val soundId: Int

    init {
        pool.setOnLoadCompleteListener { _, _, status -> loaded = status == 0 }
        soundId = pool.load(context, R.raw.send_sound, 1)
    }

    fun play() {
        if (loaded) pool.play(soundId, VOLUME, VOLUME, 1, 0, 1f)
    }

    private companion object {
        const val VOLUME = 1.0f
    }
}