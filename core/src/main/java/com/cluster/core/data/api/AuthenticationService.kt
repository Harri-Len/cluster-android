package com.cluster.core.data.api

import com.cluster.core.data.model.*
import com.cluster.core.data.response.ApiResponse
import retrofit2.http.*

interface AuthenticationService {

    @GET("Agents/{agentCode}/Settings")
    suspend fun getAgentSettings(
        @Path("agentCode") agentCode: String,
        @Header("Authorization") authorization : String,
        @Header("OperationCode") operationCode : String?=null,
        @Header("CorrelationID") correlationID : String? = null
    ) : ApiResponse<List<AgentSettings>>

    @PUT("Auth/Settings/2FA/{status}")
    suspend fun updateAgentSettings(
        @Path("status") status : Boolean,
        @Body featureCode : List<String>,
        @Header("OperationCode") operationCode : String?=null,
        @Header("Authorization") authorization : String,
        @Header("CorrelationID") correlationID : String? = null
    ) : ApiResponse<TwoFASettings>?

    @POST("Auth/Authenticate")
    suspend fun authenticate(
        @Header("Authorization") authorization : String,
        @Header("CorrelationID") correlationID : String? = null,
        @Header("OperationCode") operationCode : String,
        @Body request : AgentSettingsRequests,
    ) : ApiResponse<AuthenticateResponse>?

    @POST("Auth/ValidateLoginPin")
    suspend fun validateLoginPin(
        @Body loginPin : ValidateAgentPin? = null
    ) : ApiResponse<String>

    @POST("Auth/ResetTransactionPin")
    suspend fun resetTransactionPin(
        @Body resetTransactionPin: ResetTransactionPin? = null,
        @Header("Authorization") authorization: String
    ) : ApiResponse<String>

}