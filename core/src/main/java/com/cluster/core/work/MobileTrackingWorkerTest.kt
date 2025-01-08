package com.cluster.core.work

import android.content.Context
import com.cluster.core.BuildConfig
import com.cluster.core.data.ClusterObjectBox
import com.cluster.core.data.CoreDatabase
import com.cluster.core.data.NullOnEmptyConverterFactory
import com.cluster.core.data.api.MobileTrackingService
import com.cluster.core.data.model.DeviceTransactionInformation
import com.cluster.core.data.model.NetworkMeasurement
import com.cluster.core.data.prefs.LocalStorage
import com.cluster.core.util.debugOnly
import com.cluster.core.util.delegates.defaultJson
import com.cluster.core.util.delegates.service
import com.cluster.core.util.safeRunSuspend
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import io.objectbox.kotlin.boxFor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.InternalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.scalars.ScalarsConverterFactory
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MobileTrackingWorkerTest(
    private val localStorage: LocalStorage,
    clusterObjectBox: ClusterObjectBox
){
    private val metricsBox = clusterObjectBox.boxStore.boxFor<NetworkMeasurement>()
    private var monitorMobileTrackingJob : Job? = null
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

    fun doWork(delay: Long) {
        cancelMonitoringJob()
        monitorMobileTrackingJob = CoroutineScope(Dispatchers.IO + SupervisorJob()).launch {
            while (isActive) {
                logNetworkMetrics()
                delay(delay)
            }
        }
    }

    private suspend fun logNetworkMetrics() = coroutineScope {
        if(metricsBox.isEmpty) return@coroutineScope
        metricsBox.all.asSequence().chunked(5).map { networkMeasurements ->
            val networkMeasurementList = networkMeasurements.toList()
            async {
                val (response) = safeRunSuspend {
                    mobileTrackingService.logNetworkMetrics(networkMeasurementList)
                }
                if (response?.isSuccessful == true) {
                    metricsBox.remove(networkMeasurementList)
                }
            }
        }.toList().awaitAll()
    }

    fun cancelMonitoringJob() {
        monitorMobileTrackingJob?.cancel()
    }
}