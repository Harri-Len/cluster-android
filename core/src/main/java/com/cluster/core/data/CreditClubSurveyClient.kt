package com.cluster.core.data

import com.cluster.core.BuildConfig
import com.cluster.core.data.api.SurveyService
import com.cluster.core.util.delegates.defaultJson
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import org.koin.core.component.KoinComponent
import retrofit2.Retrofit
import retrofit2.converter.scalars.ScalarsConverterFactory

class CreditClubSurveyClient(private val okHttpClient: OkHttpClient) : KoinComponent {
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
            .addConverterFactory(json.asConverterFactory("application/json; charset=utf-8".toMediaType()))
            .build()
    }

    val service: SurveyService by lazy {
        retrofit.create(SurveyService::class.java)
    }

}