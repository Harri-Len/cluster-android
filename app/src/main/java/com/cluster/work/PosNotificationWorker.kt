package com.cluster.work

import android.content.Context
import android.os.Bundle
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.cluster.core.data.CreditClubMiddleWareAPI
import com.cluster.core.data.prefs.LocalStorage
import com.cluster.core.util.CREDIT_CLUB_REQUEST_DATE_PATTERN
import com.cluster.core.util.safeRunSuspend
import com.cluster.core.util.toInstant
import com.cluster.pos.api.PosApiService
import com.cluster.pos.data.PosDatabase
import com.cluster.pos.model.newNibssNodeNameSet
import com.cluster.pos.models.mapper.convertToPosNotificationModel
import com.cluster.pos.util.executePosNotificationTransaction
import com.google.firebase.analytics.FirebaseAnalytics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import retrofit2.create
import java.time.Instant


class PosNotificationWorker(
    context: Context,
    params: WorkerParameters,
    private val localStorage: LocalStorage,
    private val posDatabase: PosDatabase,
    private val creditClubMiddleWareAPI: CreditClubMiddleWareAPI,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return try {
            withContext(Dispatchers.IO) {
                val posApiService: PosApiService = creditClubMiddleWareAPI.retrofit.create()
                val singlePosNotificationDao = posDatabase.singlePosNotificationDao()
                val agentCode = localStorage.agent?.agentCode
                val agentPhone = localStorage.agentPhone
                val institutionCode = localStorage.institutionCode
                val firebaseAnalytics = FirebaseAnalytics.getInstance(applicationContext)

                val threeMinutesAgo = Instant.now().minusSeconds(3 * 60)
                val posNotifications = singlePosNotificationDao.all().filter {
                    val instant = it.dateTimeOfTransaction!!.toInstant(CREDIT_CLUB_REQUEST_DATE_PATTERN)
                    instant.isBefore(threeMinutesAgo)
                }

                val nibssNodeNames = newNibssNodeNameSet()
                val jobs = posNotifications.map { notification ->
                    if (nibssNodeNames.contains(notification.nodeName)) {
                        notification.nodeName = null
                    }
                    async {
                        val (response) = executePosNotificationTransaction (
                                fetcher = {
                                    posApiService.initiateCardWithdrawalNotification(
                                        request = notification.convertToPosNotificationModel(),
                                        authToken = "Bearer ${localStorage.authorizationToken}"
                                    )
                                },
                                reFetcher = {
                                    posApiService.initiateCardWithdrawalNotification(
                                        request = notification.convertToPosNotificationModel(),
                                        authToken = "Bearer ${localStorage.authorizationToken}"
                                    )
                                },
                                isSettlementTime = true,
                                dialogProvider = null
                            )

                        if (response?.isSuccessful == true) {
                            singlePosNotificationDao.delete(notification)
                        }

                        firebaseAnalytics.logEvent("pos_notification_attempt", Bundle().apply {
                            putString("terminal_id", notification.terminalId)
                            putString("rrn", notification.retrievalReferenceNumber)
                            putString("agent_code", agentCode)
                            putString("agent_phone", agentPhone)
                            putString("institution_code", institutionCode)
                        })
                    }
                }

                jobs.awaitAll()
                Result.success()
            }
        } catch (exception: HttpException) {
            Result.retry()
        }
    }
}