package com.cluster.core.work

import android.content.Context
import com.cluster.core.data.api.NotificationService
import com.cluster.core.data.model.NotificationRequest
import com.cluster.core.data.model.NotificationResponse
import com.cluster.core.data.prefs.LocalStorage
import com.cluster.core.util.SafeRunResult
import com.cluster.core.util.debug
import com.cluster.core.util.notification.PopUpNotificationService
import com.cluster.core.util.notification.ringOut
import com.cluster.core.util.safeRunIO
import com.cluster.core.util.safeRunSuspend
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object PWTNotificationWorker {

    private var monitorConnectionJob : Job? = null
    private var notificationResponse : SafeRunResult<NotificationResponse?>? = null

    fun startRepeatingJob(
        context: Context,
        localStorage: LocalStorage,
        notificationService: NotificationService,
        delay : Long
    ) {
        val popUpService = PopUpNotificationService(context = context)
        cancelJob()
        monitorConnectionJob = CoroutineScope(Dispatchers.IO).launch {
            while (NonCancellable.isActive) {
                notificationResponse = safeRunIO {
                    notificationService.getNotifications(
                        request = NotificationRequest(
                            localStorage.agentPhone,
                            localStorage.institutionCode,
                            20,
                            0
                        )
                    )
                }
                if (notificationResponse?.data?.response == null) {
                    notificationResponse = safeRunIO {
                        notificationService.getNotifications(
                            request = NotificationRequest(
                                localStorage.agentPhone,
                                localStorage.institutionCode,
                                20,
                                0
                            )
                        )
                    }
                } else {
                    for (notificationResponse in notificationResponse?.data?.response!!) {
                        notificationResponse.let {
                            if (notificationResponse.isRead.not() && notificationResponse.useCase == PWTUseCase.PWT_USECASE.useCase) {
                                withContext(Dispatchers.Main) {
                                    if(localStorage.isNotificationSoundEnabledOrDisabled) { ringOut(context = context) }
                                    notificationResponse.message?.let{ popUpService.showNotification(it) }
                                }
                                val (readResponse, error) = safeRunSuspend {
                                    notificationService.markAsRead(
                                        agentPhoneNumber = localStorage.agentPhone,
                                        institutionCode = localStorage.institutionCode,
                                        reference = notificationResponse.reference
                                    )
                                }

                                if (readResponse == null || error != null) {
                                    notificationService.markAsRead(
                                        agentPhoneNumber = localStorage.agentPhone,
                                        institutionCode = localStorage.institutionCode,
                                        reference = notificationResponse.reference
                                    )
                                } else {
                                    debug("Notification read successfully")
                                }
                            }
                        }
                    }
                }

                delay(delay)
            }
        }
    }

    fun cancelJob(){
        monitorConnectionJob?.cancel()
    }
}

enum class PWTUseCase(val useCase : String){
    PWT_USECASE("PWT_Payment")
}