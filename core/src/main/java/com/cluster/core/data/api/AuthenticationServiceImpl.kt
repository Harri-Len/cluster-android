package com.cluster.core.data.api

import java.util.*

class AuthenticationServiceImpl : AuthenticationService {

    private val correlationId: String = UUID.randomUUID().toString()
    override suspend fun getAgentSettings(authorization: String, correlationID: String) {
        TODO("Not yet implemented")
    }

    override suspend fun updateAgentSettings(authorization: String, correlationID: String) {
        TODO("Not yet implemented")
    }

    override suspend fun authenticate(authorization: String, correlationID: String) {
        TODO("Not yet implemented")
    }

}