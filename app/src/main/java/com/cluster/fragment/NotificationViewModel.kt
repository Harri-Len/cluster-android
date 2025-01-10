package com.cluster.fragment

import androidx.lifecycle.ViewModel
import com.cluster.core.data.api.NotificationService
import com.cluster.core.data.model.Notification
import com.cluster.core.data.model.NotificationRequest
import com.cluster.core.data.prefs.LocalStorage
import com.cluster.core.util.safeRunIO
import kotlinx.coroutines.flow.MutableStateFlow

class NotificationViewModel : ViewModel() {
    val notificationList = MutableStateFlow<List<Notification>>(emptyList())
    val totalNotification = MutableStateFlow(0)

    suspend fun getCurrentNotifications(
        notificationService: NotificationService,
        localStorage: LocalStorage
    ){
        val (response, error) = safeRunIO {
            notificationService.getNotifications(
                NotificationRequest(
                    localStorage.agentPhone,
                    localStorage.institutionCode,
                    20,
                    0
                )
            )
        }
        if (response != null){
            notificationList.value = response.response ?: emptyList()
            totalNotification.value = response.total ?: 0
        }
    }
}