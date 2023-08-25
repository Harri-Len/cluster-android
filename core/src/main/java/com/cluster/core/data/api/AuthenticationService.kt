package com.cluster.core.data.api

import com.cluster.core.data.model.AgentSettings
import com.cluster.core.data.model.AgentSettingsRequests
import com.cluster.core.data.model.AuthenticateResponse
import com.cluster.core.data.model.TwoFASettings
import com.cluster.core.data.response.ApiResponse
import retrofit2.http.*

interface AuthenticationService {

    @GET("api/Agent/{agentCode}/settings")
    suspend fun getAgentSettings(
        @Path("agentCode") agentCode: String,
        @Header("Authorization") authorization : String,
        @Header("OperationCode") operationCode : String?=null,
        @Header("CorrelationID") correlationID : String? = null
    ) : ApiResponse<List<AgentSettings>>

    @PUT("api/Auth/Settings/2fa")
    suspend fun updateAgentSettings(
        @Query("status") status : Boolean,
        @Query("featureCode") featureCode : String,
        @Header("OperationCode") operationCode : String?=null,
        @Header("Authorization") authorization : String,
        @Header("CorrelationID") correlationID : String? = null
    ) : ApiResponse<TwoFASettings>

    @POST("api/Auth/Authenticate")
    suspend fun authenticate(
        @Header("Authorization") authorization : String,
        @Header("CorrelationID") correlationID : String? = null,
        @Header("OperationCode") operationCode : String,
        @Body request : AgentSettingsRequests
    ) : ApiResponse<AuthenticateResponse>

//    @GET("api/Agents/GetByCode")
//    suspend fun getByCode(
//        @Query("code") code : String
//    ) : ApiResponse<>
}