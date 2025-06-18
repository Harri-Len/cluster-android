package com.cluster.core.data.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable


@Serializable
data class SurveyResponseData<T>(
    @SerialName("allowCancellation")
    val allowCancellation : Boolean? = true,
    @SerialName("title")
    val title: String? = "",
    @SerialName("description")
    val description: String? = "",
    @SerialName("userType")
    val userType: String? = "",
    @SerialName("surveyStatus")
    val surveyStatus: String? = "",
    @SerialName("questions")
    val questions: T? = null,
    @SerialName("id")
    val id: Int? = null,
)
