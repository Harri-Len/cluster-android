package com.cluster.core.util.notification

import android.content.Context
import android.content.Intent
import com.cluster.core.work.BackgroundSoundService

private var soundIntent: Intent? = null

fun ringOut(context: Context) {
    soundIntent = Intent(context, BackgroundSoundService::class.java)
    context.startService(soundIntent)
}

fun stopSound(context: Context) {
    soundIntent?.let { intent ->
        context.stopService(intent)
    }
}