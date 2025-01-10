package com.cluster.pos.converter

import com.cluster.core.data.NullOnEmptyConverterFactory
import com.cluster.pos.BuildConfig
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import org.koin.core.component.KoinComponent
import retrofit2.Retrofit
import retrofit2.converter.scalars.ScalarsConverterFactory

class TcpToHttpClient(private val okHttpClient: OkHttpClient) : KoinComponent {
    val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        prettyPrint = true
        allowSpecialFloatingPointValues = true
        useArrayPolymorphism = true
        encodeDefaults = true
    }

    @OptIn(ExperimentalSerializationApi::class)
    private val retrofit: Retrofit by lazy {
         Retrofit.Builder()
            .baseUrl(BuildConfig.API_HOST)
            .client(okHttpClient)
            .addConverterFactory(NullOnEmptyConverterFactory.create())
            .addConverterFactory(ScalarsConverterFactory.create())
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
    }

    val service: POSTransactionAndKeyDownload by lazy {
        retrofit.create(POSTransactionAndKeyDownload::class.java)
    }

}
