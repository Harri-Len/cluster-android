package com.cluster.core.util.notification

import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import com.cluster.core.R
import java.util.Random

class PopUpNotificationService(
    private val context : Context
) {
   private val notificationManager =  context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private val notificationId = Random().nextInt(9999 - 1000) + 1000

    fun showNotification(msg : String){
        val bigTextStyle = NotificationCompat.BigTextStyle().bigText(msg)

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notifications_black_24dp)
            .setContentTitle("Transfer Successful")
            .setContentText(msg)
            .setStyle(bigTextStyle)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        notificationManager.notify(notificationId, notification)
    }

    companion object {
        const val CHANNEL_ID = "channel_ID"
    }
}