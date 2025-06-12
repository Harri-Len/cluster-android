package com.cluster.core.data.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable


@Serializable
data class SurveyResponseData<T>(
    @SerialName("Title")
    val title: String? = "",
    @SerialName("Description")
    val description: String? = "",
    @SerialName("UserType")
    val userType: String? = "",
    @SerialName("SurveyStatus")
    val surveyStatus: String? = "",
    @SerialName("Questions")
    val questions: T? = null,
    @SerialName("Id")
    val id: Int? = 1,
)
