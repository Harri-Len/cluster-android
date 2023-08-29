package com.cluster.authentication

import com.cluster.core.data.api.AuthenticationService
import com.cluster.core.data.model.AgentSettings
import com.cluster.core.data.model.AgentSettingsRequests
import com.cluster.core.data.model.AuthenticateResponse
import com.cluster.core.data.model.TwoFASettings
import com.cluster.core.data.prefs.LocalStorage
import com.cluster.core.data.response.AuthenticationResponse
import com.cluster.core.data.response.DataResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AuthenticationServiceRepository(private val authService : AuthenticationService) {

    suspend fun getAgentSettings(agentCode : String, authorization : String, operationCode : String?=null) : AuthenticationResponse<List<AgentSettings>> {
        return withContext(Dispatchers.IO) {
            val result =  authService.getAgentSettings(
                agentCode = agentCode,
                authorization = authorization,
                operationCode = operationCode,
//                correlationID = correlationId
            )
            result
        }
    }

    suspend fun authenticate(authorization : String, operationCode : String, agentSettings : AgentSettingsRequests, correlationId : String) : DataResponse<AuthenticateResponse> {
        return withContext(Dispatchers.IO) {
          val result =  authService.authenticate(
                authorization = authorization,
                correlationID = correlationId,
                operationCode = operationCode,
                request = agentSettings
            )
            result
        }
    }

    suspend fun updateTwoFA(status : Boolean, featureCode : String,authorization : String,operationCode : String, correlationId : String) : DataResponse<TwoFASettings> {
        return withContext(Dispatchers.IO) {
            val result= authService.updateAgentSettings(
                status,
                featureCode,
                operationCode = operationCode,
                authorization = authorization,
                correlationID = correlationId
            )
            result
        }
    }

    fun getAuthFeatureSettings(localStorage: LocalStorage, operationCode : String) : List<String>{
        var settings : List<String> = emptyList()
        if(operationCode == "FT" && localStorage.agentFTSettings?.name == "Authentication") {
            settings = localStorage.agentFTSettings?.value.toString().split(",")
        }
        return settings
    }

}