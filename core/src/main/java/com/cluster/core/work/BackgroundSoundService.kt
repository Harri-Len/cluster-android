package com.cluster.core.work

import android.app.Service
import android.content.Intent
import android.media.MediaPlayer
import android.os.IBinder
import com.cluster.core.R

class BackgroundSoundService : Service() {

    private var mediaPlayer: MediaPlayer? = null

    override fun onBind(p0: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        // Set looping
        continuousSoundSetup()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        mediaPlayer?.start()
        return super.onStartCommand(intent, flags, startId)
    }

    override fun onDestroy() {
        super.onDestroy()
        mediaPlayer?.stop()
        mediaPlayer?.release()
    }

    private fun continuousSoundSetup() {
        mediaPlayer =
            MediaPlayer.create(
                this,
                R.raw.pay_with_transfer_success_sound
            )
        mediaPlayer?.isLooping = false
    }
}
