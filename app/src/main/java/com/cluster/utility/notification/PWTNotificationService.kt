package com.cluster.utility.notification

import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import com.cluster.R

class PWTNotificationService(
    private val context : Context
) {
   private val notificationManager =  context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    fun showNotification(msg : String){
        val notification = NotificationCompat.Builder(context, PWT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notifications_black_24dp)
            .setContentTitle("Transaction Successful")
            .setContentText(msg)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        notificationManager.notify(
            1, notification
        )
    }
    companion object {
        const val PWT_CHANNEL_ID = "pwt_channel"
    }
}