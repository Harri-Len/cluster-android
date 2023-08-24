package com.cluster.core.data.api

import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT

interface AuthenticationService {

    @GET("api/Agent/{agentId}/settings")
    suspend fun getAgentSettings(
        @Header("Authorization") authorization : String,
        @Header("CorrelationID") correlationID : String
    )

    @PUT("api/Auth/Settings/2fa")
    suspend fun updateAgentSettings(
        @Header("Authorization") authorization : String,
        @Header("CorrelationID") correlationID : String
    )

    @POST("api/Auth/Authenticate")
    suspend fun authenticate(
        @Header("Authorization") authorization : String,
        @Header("CorrelationID") correlationID : String
    )
}