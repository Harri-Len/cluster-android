package com.cluster.core.data.api

import com.cluster.core.data.model.*
import com.cluster.core.data.response.BackendResponse
import com.cluster.core.data.response.BackendResponseWithPayload
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

interface AgentLoansService {
    @POST("AgentLoans/Process")
    suspend fun process(@Body request: AgentLoanRequest?): BackendResponse?

    @POST("AgentLoans/Search")
    suspend fun search(@Body request: AgentLoanSearchRequest): ReportResult<AgentLoanRecord>?

    @GET("AgentLoans/GetActiveOverdraft")
    suspend fun getActiveOverdraft(
        @Query ("institutionCode") institutionCode : String,
        @Query("phoneNumber") phoneNumber: String
    ) : BackendResponseWithPayload<AgentLoanActiveOverdraftResponse>?
}