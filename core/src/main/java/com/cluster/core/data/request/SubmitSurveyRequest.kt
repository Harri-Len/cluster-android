package com.cluster.core.data.request

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class SurveySubmissionRequest(
    @SerialName("Respondent")
    val respondent: String? = "",
    @SerialName("RespondentId")
    val respondentId: String,
    @SerialName("InstitutionCode")
    val institutionCode: String,
    @SerialName("QuestionResponses")
    val questionResponses: List<QuestionResponse>?= null
)

@Serializable
data class QuestionResponse(
    @SerialName("Response")
    var response: String? = "",
    @SerialName("QuestionId")
    var questionId: Int? = 1
)
