package com.cluster.pos.converter

import com.cluster.core.data.NullOnEmptyConverterFactory
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import org.koin.core.component.KoinComponent
import retrofit2.Retrofit
import retrofit2.converter.scalars.ScalarsConverterFactory

class TcpToHttpClient(private val okHttpClient: OkHttpClient) : KoinComponent {
    fun getRetrofitInstance(ip: String, port: String): Retrofit {
        return Retrofit.Builder()
            .baseUrl("http://${ip}:${port}/")
            .client(okHttpClient)
            .addConverterFactory(NullOnEmptyConverterFactory.create())
            .addConverterFactory(ScalarsConverterFactory.create())
            .addConverterFactory(Json.asConverterFactory("application/json".toMediaType()))
            .build()
    }

}
