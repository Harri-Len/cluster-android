package com.cluster.work

import android.content.Context
import androidx.work.WorkerParameters
import com.cluster.core.data.CreditClubMiddleWareAPI
import com.cluster.core.data.MIDDLEWARE_CLIENT
import com.cluster.core.data.api.CardTransferService
import com.cluster.core.data.prefs.LocalStorage
import com.cluster.core.util.safeRunSuspend
import com.cluster.pos.data.PosDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.core.qualifier.named
import org.koin.core.component.inject
import com.cluster.pos.Platform
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import retrofit2.create

class CardTransferStatusUpdateWorker(
    context: Context,
    params: WorkerParameters
):BaseWorker(context = context, params = params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        if(!Platform.isPOS) return@withContext Result.failure()
        val creditClubMiddleWareAPI : CreditClubMiddleWareAPI by inject(named(MIDDLEWARE_CLIENT))
        val cardTransferService: CardTransferService = creditClubMiddleWareAPI.retrofit.create()
        val posDatabase : PosDatabase by inject()

        val cardTransferUpdateStatusDao = posDatabase.cardTransferUpdateStatusDao()
        val localStorage : LocalStorage by inject()
        val institutionCode = localStorage.institutionCode

        val jobs = cardTransferUpdateStatusDao.all().map { cardTransferRequest ->
            async {
                val(response) = safeRunSuspend {
                    cardTransferService.updateStatus(
                        geoLocation = localStorage.lastKnownLocation,
                        reference = cardTransferRequest.reference,
                        institutionCode = institutionCode!!,
                        responseCode = cardTransferRequest.responseCode
                    )
                }

                if(response!!.isUssdSuccess()){
                    cardTransferUpdateStatusDao.delete(cardTransferRequest)
                }
            }
        }

        jobs.awaitAll()
        Result.success()
    }
}