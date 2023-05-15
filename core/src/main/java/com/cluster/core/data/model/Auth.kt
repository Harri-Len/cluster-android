package com.cluster.core.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AuthResponsePayload(
    @SerialName("Loan")
    val loanEligibility: AgentLoanEligibility? = null,
    @SerialName("Token")
    val authorizationToken : String = "",
    @SerialName("InstitutionName")
    val institutionName: String? = null,
    @SerialName("InstitutionLogo")
    val institutionLogo : String? = null
)
