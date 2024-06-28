package com.cluster.pos.converter

import com.cluster.core.data.NullOnEmptyConverterFactory
import com.cluster.pos.extension.toJson
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import org.jpos.iso.ISOException
import org.jpos.iso.ISOMsg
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
    fun convertToHttpPayload(request : ISOMsg) : JsonElement {
        return request.toJson()
    }
}

@Serializable
data class ISOMsgResponse(
    val fields: Map<String, String>
)

@Serializable
data class TransactionDebitResponse(
    @SerialName("Code")
    val code : String?,
    @SerialName("Message")
    val message : String?,
    @SerialName("IsSuccessful")
    val isSuccessful : Boolean
)

fun ISOMsgResponse.toISOMsg(): ISOMsg {
    val isoMsg = ISOMsg()
    try {
        isoMsg.mti = fields["MTI"]
        fields.forEach { (key, value) ->
            if (key != "MTI") {
                isoMsg.set(key.toInt(), value)
            }
        }
    } catch (e: ISOException) {
        e.printStackTrace()
    }
    return isoMsg
}
