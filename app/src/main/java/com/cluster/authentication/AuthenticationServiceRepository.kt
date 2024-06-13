package com.cluster.authentication

import com.cluster.core.data.api.AuthenticationService
import com.cluster.core.data.model.AgentSettings
import com.cluster.core.data.model.AgentSettingsRequests
import com.cluster.core.data.model.AuthenticateResponse
import com.cluster.core.data.model.ResetTransactionPin
import com.cluster.core.data.model.TwoFASettings
import com.cluster.core.data.model.ValidateAgentPin
import com.cluster.core.data.response.ApiResponse
import com.cluster.core.util.safeRunIO

class AuthenticationServiceRepository(private val authService : AuthenticationService) {

    suspend fun getAgentSettings(agentCode : String, authorization : String, operationCode : String? = null) : Pair<ApiResponse<List<AgentSettings>>?, Exception?> {
        val (result,error) = safeRunIO {
            authService.getAgentSettings(
                agentCode = agentCode,
                authorization = authorization,
                operationCode = operationCode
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

    suspend fun updateTwoFA(status : Boolean, featureCode : List<String>,authorization : String,operationCode : String, correlationId : String) : Pair<ApiResponse<TwoFASettings>?, Exception?> {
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

    suspend fun validateLoginPin(loginPin : ValidateAgentPin) : Pair<ApiResponse<String>?, Exception?> {
        val (result, error) = safeRunIO {
            authService.validateLoginPin(loginPin)
        }

        return Pair(result, error)
    }

    suspend fun resetAgentTransactionPin(resetTransactionPinRequest : ResetTransactionPin, authorization: String) : Pair<ApiResponse<String>?, Exception?> {
        val (result, error) = safeRunIO {
            authService.resetTransactionPin(resetTransactionPinRequest, authorization)
        }

        return Pair(result, error)
    }

}