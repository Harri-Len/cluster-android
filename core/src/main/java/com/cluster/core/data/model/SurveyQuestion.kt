package com.cluster.core.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
class SurveyQuestion(
    @SerialName("ID") var id: Int,
    @SerialName("SurveyId") var surveyId: Int? = null,
    @SerialName("Text") var text: String = "",
    @SerialName("QuestionType") var questionType: String = SurveyQuestionType.Ratings.value
) {

    @SerialName("QuestionOptions")
    var questionOptions: List<Option>? = listOf()

    @Serializable
    class Option(
        @SerialName("ID") var id: Int,
        @SerialName("QuestionID") var questionId: Int? = null,
        @SerialName("Text") var text: String = ""
    )
}

enum class SurveyQuestionType(val value : String) {
    Ratings("Ratings"),
    MultipleChoice("MultiChoice"),
    Boolean( "Boolean"),
    OpenEnded("OpenEnded")
}