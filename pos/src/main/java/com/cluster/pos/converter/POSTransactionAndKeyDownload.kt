package com.cluster.pos.converter

import kotlinx.serialization.json.JsonElement
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path

interface POSTransactionAndKeyDownload {
    @POST("api/process/{mti}")
    suspend fun sendRequest(
        @Path("mti") mti : String,
        @Header("Authorization") authorization : String,
        @Body request: JsonElement
    ) : TransactionDebitResponse?
}