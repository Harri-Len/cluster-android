package com.cluster.core.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class TransactionRequest(
    @SerialName("Type")
    val type : String,

    @SerialName("Value")
    val value : String
)

@Serializable
data class TransactionResponse(
    @SerialName("Next")
    val next : String,

    @SerialName("Token")
    val token : String
)