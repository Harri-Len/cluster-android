package com.cluster.core.data.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AuthenticationResponse<T>(
    @SerialName("IsSuccessful")
    val isSuccessful: Boolean?,

    @SerialName("Message")
    val message: String? = null,

    @SerialName("Data")
    val data: T? = null,

    @SerialName("Code")
    val code: String?=null,

    @SerialName("Status")
    val status : Int? = null
)

@Serializable
data class DataResponse<T>(
    @SerialName("IsSuccessful")
    val isSuccessful: Boolean?,

    @SerialName("ResponseMessage")
    val message: String? = null,

    @SerialName("Data")
    val data: T? = null,

    @SerialName("ResponseCode")
    val code: String,

)