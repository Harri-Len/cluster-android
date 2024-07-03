package com.cluster.pos.converter

import kotlinx.serialization.json.JsonElement
import retrofit2.http.Body
import retrofit2.http.POST

interface TransactionDebit {
    @POST("debit")
    suspend fun sendTransactionDebit(@Body request: JsonElement) : TransactionDebitResponse?
}