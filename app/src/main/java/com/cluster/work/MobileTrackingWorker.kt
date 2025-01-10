package com.cluster.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.cluster.BuildConfig
import com.cluster.analytics.api.MobileTrackingService
import com.cluster.core.data.CoreDatabase
import com.cluster.core.data.NullOnEmptyConverterFactory
import com.cluster.core.data.model.DeviceTransactionInformation
import com.cluster.core.data.prefs.LocalStorage
import com.cluster.core.util.debugOnly
import com.cluster.core.util.delegates.defaultJson
import com.cluster.core.util.delegates.service
import com.cluster.core.util.safeRunIO
import com.cluster.core.util.safeRunSuspend
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.scalars.ScalarsConverterFactory
import java.util.concurrent.TimeUnit


class MobileTrackingWorker(
    context: Context, params: WorkerParameters,
    private val localStorage: LocalStorage,
) : CoroutineWorker(context, params) {

    private val contentType = "application/json".toMediaType()
    private val okHttpClient = run {
        val builder = OkHttpClient().newBuilder()
            .connectTimeout(2, TimeUnit.MINUTES)
            .readTimeout(2, TimeUnit.MINUTES)
            .writeTimeout(2, TimeUnit.MINUTES)

        debugOnly {
            val interceptor = HttpLoggingInterceptor()
            interceptor.level = HttpLoggingInterceptor.Level.BODY
            builder.addInterceptor(interceptor)
        }

        builder.build()
    }

    private val retrofit = Retrofit.Builder()
        .baseUrl("${BuildConfig.API_HOST}/CreditClubMiddlewareAPI/")
        .client(okHttpClient)
        .addConverterFactory(NullOnEmptyConverterFactory.create())
        .addConverterFactory(ScalarsConverterFactory.create())
        .addConverterFactory(defaultJson.asConverterFactory(contentType))
        .build()
    private val mobileTrackingService by retrofit.service<MobileTrackingService>()

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        logNetworkMetrics()
        logDeviceTransactionInfo()
        Result.success()
    }

    private suspend fun logNetworkMetrics() = coroutineScope {
        if(localStorage.networkMeasurement.isEmpty()) return@coroutineScope
        localStorage.networkMeasurement.asSequence().chunked(5).map { networkMeasurements ->
            val networkMeasurementList = networkMeasurements.toList()
            async {
                val (response) = safeRunIO {
                    mobileTrackingService.logNetworkMetrics(networkMeasurementList)
                }
                if (response?.isSuccessful == true) {
                    localStorage.networkMeasurement.removeAll(networkMeasurementList)
                }
            }
        }.toList().awaitAll()
    }

    private suspend fun logDeviceTransactionInfo() {
        val dao = CoreDatabase.getInstance(applicationContext).deviceTransactionInformationDao()
        val allInfo = dao.findAll()
        if (allInfo.isEmpty()) return

        val finishedTransactions = ArrayList<DeviceTransactionInformation>()
        val sessionId = localStorage.authResponse?.sessionId ?: "nothing"

        for (information in allInfo) {
            if (information.sessionID != sessionId) {
                val sum =
                    information.successCount + information.errorResponse + information.noInternet + information.noInternet
                if (information.requestCount > sum) {
                    information.noInternet += 1
                }
                finishedTransactions.add(information)
            }
        }

        if (finishedTransactions.isEmpty()) return

        val dataToSend = defaultJson.encodeToString(
            ListSerializer(DeviceTransactionInformation.serializer()),
            finishedTransactions,
        )

        val (response) = safeRunSuspend {
            val request = dataToSend.toRequestBody(contentType)
            mobileTrackingService.saveAgentMobileTrackingDetails(request)
        }

        if (response?.isSuccessful == true) {
            dao.deleteRange(
                allInfo[0].id,
                allInfo[allInfo.size - 1].id
            )
        }
    }
}