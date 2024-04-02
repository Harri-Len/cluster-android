package com.cluster.pos.models.view

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cluster.core.util.safeRunIO
import com.cluster.pos.data.PosDatabase
import com.cluster.pos.models.SinglePosNotification
import kotlinx.coroutines.launch

class NotificationViewModel(application: Application) : AndroidViewModel(application) {

    val singlePosNotificationDao = PosDatabase.getInstance(application).singlePosNotificationDao()

    internal fun deleteNotification(posNotification: SinglePosNotification) {
        viewModelScope.launch {
            safeRunIO {
                singlePosNotificationDao.delete(posNotification)
            }
        }
    }
}