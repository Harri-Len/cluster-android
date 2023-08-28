package com.cluster.core.data.api

import com.cluster.core.data.model.*
import com.cluster.core.data.response.DataResponse
import com.cluster.core.data.response.Response
import retrofit2.http.*

interface AuthenticationService {

    @GET("Agents/{agentCode}/Settings")
    suspend fun getAgentSettings(
        @Path("agentCode") agentCode: String,
        @Header("Authorization") authorization : String,
        @Header("OperationCode") operationCode : String?=null,
        @Header("CorrelationID") correlationID : String? = null
    ) : Response<List<AgentSettings>>

    @PUT("Auth/Settings/2FA")
    suspend fun updateAgentSettings(
        @Query("status") status : Boolean,
        @Query("featureCode") featureCode : String,
        @Header("OperationCode") operationCode : String?=null,
        @Header("Authorization") authorization : String,
        @Header("CorrelationID") correlationID : String? = null
    ) : DataResponse<TwoFASettings>

    @POST("Auth/Authenticate")
    suspend fun authenticate(
        @Header("Authorization") authorization : String,
        @Header("CorrelationID") correlationID : String? = null,
        @Header("OperationCode") operationCode : String,
        @Body request : AgentSettingsRequests
    ) : DataResponse<AuthenticateResponse>

}