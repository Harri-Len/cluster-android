package com.cluster.utility.notification

import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import com.cluster.R

class NotificationService(
    private val context : Context
) {
   private val notificationManager =  context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    fun showNotification(msg : String){
        val bigTextStyle = NotificationCompat.BigTextStyle()
            .bigText(msg)

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notifications_black_24dp)
            .setContentTitle("Transaction Successful")
            .setContentText(msg)
            .setStyle(bigTextStyle)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        notificationManager.notify(
            1, notification
        )
    }
    companion object {
        const val CHANNEL_ID = "channel_ID"
    }
}