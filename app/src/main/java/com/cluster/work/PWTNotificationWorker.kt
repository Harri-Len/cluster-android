package com.cluster.work

import android.content.Context
import androidx.work.WorkerParameters
import com.cluster.core.data.CreditClubMiddleWareAPI
import com.cluster.core.data.MIDDLEWARE_CLIENT
import com.cluster.core.data.api.NotificationService
import com.cluster.core.data.model.NotificationRequest
import com.cluster.core.data.prefs.LocalStorage
import com.cluster.core.util.debug
import com.cluster.core.util.safeRunIO
import com.cluster.core.util.safeRunSuspend
import com.cluster.utility.notification.PopUpNotificationService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import org.koin.core.component.inject
import org.koin.core.qualifier.named
import retrofit2.create

class PWTNotificationWorker(
    context: Context,
    params: WorkerParameters
): BaseWorker(context, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val creditClubMiddleWareAPI : CreditClubMiddleWareAPI by inject(named(MIDDLEWARE_CLIENT))
        val notificationService : NotificationService = creditClubMiddleWareAPI.retrofit.create()
        val popUpService = PopUpNotificationService(context = applicationContext)
        val localStorage : LocalStorage by inject()

        val jobs = async {
            val(response) =
                safeRunIO {
                    notificationService.getNotifications(
                        request = NotificationRequest(
                            localStorage.agentPhone,
                            localStorage.institutionCode,
                            20,
                            0
                        )
                    )
                }
            if(response?.response == null){
                Result.retry()
            } else {
                for(notificationResponse in response.response!!){
                    if(notificationResponse.isRead!! && notificationResponse.useCase == "PWT_Payment" && notificationResponse.type == 2){
                        withContext(Dispatchers.Unconfined){
                            notificationResponse.message?.let { popUpService.showNotification(it) }
                        }
                        val(readResponse, error) = safeRunSuspend {
                            notificationService.markAsRead(
                                agentPhoneNumber = localStorage.agentPhone,
                                institutionCode = localStorage.institutionCode,
                                reference = notificationResponse.reference
                            )
                        }

                        if(readResponse == null || error != null){
                            Result.retry()
                        } else {
                            debug("Notification read successfully")
                            Result.success()
                        }
                    }
                }
            }
        }

        jobs.await()
        Result.success()
    }
}