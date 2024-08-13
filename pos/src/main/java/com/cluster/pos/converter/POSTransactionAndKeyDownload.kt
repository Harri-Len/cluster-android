package com.cluster.pos.converter

import com.cluster.pos.converter.model.TransactionDebitResponse
import kotlinx.serialization.json.JsonElement
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path

interface POSTransactionAndKeyDownload {
    @POST("cards/api/process/{mti}")
    suspend fun sendRequest(
        @Path("mti") mti : String,
        @Header("Authorization") authorization : String,
        @Header("Route") route : String,
        @Body request: JsonElement
    ) : TransactionDebitResponse?
}