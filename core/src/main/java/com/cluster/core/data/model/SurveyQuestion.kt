package com.cluster.core.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
class SurveyQuestion(
    @SerialName("id") var id: Int,
    @SerialName("surveyId") var surveyId: Int,
    @SerialName("text") var text: String? = "",
    @SerialName("questionType") var questionType: String = SurveyQuestionType.Ratings.value
) {

    @SerialName("questionOptions")
    var questionOptions: List<Option>? = null

    @Serializable
    class Option(
        @SerialName("id") var id: Int? = 0,
        @SerialName("questionId") var questionId: Int? = 0,
        @SerialName("text") var text: String = ""
    )
}

enum class SurveyQuestionType(val value : String) {
    Ratings("Rating5"),
    MultipleChoice("MultiChoice"),
    Boolean( "Boolean"),
    OpenEnded("OpenEnded")
}