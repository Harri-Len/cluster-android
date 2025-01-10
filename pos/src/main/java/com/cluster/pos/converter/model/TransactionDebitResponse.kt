package com.cluster.pos.converter.model


import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class TransactionDebitResponse(
    @SerialName("code")
    val code : String? = "",
    @SerialName("message")
    val message : String? = "",
    @SerialName("isSuccessful")
    val isSuccessful : Boolean = false,
    @SerialName("data")
    val data : ResponseData? = null
)

@Serializable
data class ResponseData(
    @SerialName("nodeName")
    val nodeName : String? = null,
    @SerialName("securityInfo")
    val securityInfo : String? = null,
    @SerialName("merchantDetails")
    val merchantDetails : String? = null,
    @SerialName("hashValue")
    val hashValue : String? = null
)
