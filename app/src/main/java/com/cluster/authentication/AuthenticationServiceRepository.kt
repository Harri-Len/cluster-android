package com.cluster.authentication

import com.cluster.core.data.api.AuthenticationService
import com.cluster.core.data.model.AgentSettings
import com.cluster.core.data.model.AgentSettingsRequests
import com.cluster.core.data.model.AuthenticateResponse
import com.cluster.core.data.model.TwoFASettings
import com.cluster.core.data.prefs.LocalStorage
import com.cluster.core.data.response.ApiResponse
import com.cluster.core.util.safeRunIO

class AuthenticationServiceRepository(private val authService : AuthenticationService) {

    suspend fun getAgentSettings(agentCode : String, authorization : String, operationCode : String?=null) : Pair<ApiResponse<List<AgentSettings>>?, Exception?> {
        val (result,error) = safeRunIO {
            authService.getAgentSettings(
                agentCode = agentCode,
                authorization = authorization,
                operationCode = operationCode,
//                correlationID = correlationId
            )
        }
        return Pair(result,error)
    }

    suspend fun authenticate(authorization : String, operationCode : String, agentSettings : AgentSettingsRequests, correlationId : String) : Pair<ApiResponse<AuthenticateResponse>?, Exception?> {
        val (result,error) = safeRunIO {
            authService.authenticate(
                authorization = authorization,
                correlationID = correlationId,
                operationCode = operationCode,
                request = agentSettings
            )
        }
        return Pair(result,error)
    }

    suspend fun updateTwoFA(status : Boolean, featureCode : String,authorization : String,operationCode : String, correlationId : String) : Pair<ApiResponse<TwoFASettings>?, Exception?> {
        val (result,error) = safeRunIO {
               authService.updateAgentSettings(
                status,
                featureCode,
                operationCode = operationCode,
                authorization = authorization,
                correlationID = correlationId
            )
        }
        return Pair(result,error)
    }

    fun getAuthFeatureSettings(localStorage: LocalStorage, operationCode : String) : List<String>{
        var settings : List<String> = emptyList()
        if(operationCode == "FT" && localStorage.agentFTSettings?.name == "Authentication") {
            settings = localStorage.agentFTSettings?.value.toString().split(",")
        }
        return settings
    }

}