package com.cluster.core.data.api

import com.cluster.core.data.model.SurveyQuestion
import com.cluster.core.data.request.SurveySubmissionRequest
import com.cluster.core.data.response.SurveyResponseData
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface SurveyService {

    @GET("api/Survey/RetrieveSurveyForInstitutionUser/{userId}")
    suspend fun getSurveyQuestions(
        @Path("userId") userId : String,
        @Query("InstitutionCode") institutionCode: String?,
    ): SurveyResponseData<List<SurveyQuestion>>

    @POST("api/Survey/CancelSurvey/{surveyId}/{userId}")
    suspend fun cancelSurvey(
        @Path("surveyId") surveyId : Int,
        @Path("userId") userId : String,
        @Query("InstitutionCode") institutionCode: String?
    ) : Boolean

    @POST("api/Response/SaveSurveyResponse/{surveyId}")
    suspend fun submitSurvey(
        @Path("surveyId") surveyId: Int,
        @Body request: SurveySubmissionRequest
    )

}