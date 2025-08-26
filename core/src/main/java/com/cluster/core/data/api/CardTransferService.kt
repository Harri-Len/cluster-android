package com.cluster.core.data.api

import com.cluster.core.data.model.*
import com.cluster.core.data.request.FundsTransferRequest
import com.cluster.core.data.response.ApiResponse
import com.cluster.core.data.response.NameEnquiryResponse
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface CardTransferService {

    @GET("api/CardTransfer/GetFee")
    suspend fun getCardTransferFee(
        @Query("institutionCode") institutionCode : String,
        @Query("phoneNumber") phoneNumber : String,
        @Query("amount") amount : String,
        @Query("transactionType") transactionType : String
    ) : ApiResponse<GetCTFee>

    @POST("api/CardTransfer/NameEnquiry")
    suspend fun ctNameEnquiry(@Body request: CardTransferNameInquiryRequest): CardTransferNameInquiry

    @POST("api/CardTransfer/Initiate")
    suspend fun initiateTransaction(
        @Body initiateTransaction: InitiateTransaction
    ) : ApiResponse<InitiateTransactionResponse>

    @POST("api/CardTransfer/{reference}/Transfer")
    suspend fun updateStatus(
        @Header("GeoLocation") geoLocation: String,
        @Path("reference") reference: String,
        @Query("institutionCode") institutionCode : String,
        @Query("responseCode") responseCode: String
    ) : ApiResponse<String>

    @POST("Auth/ValidateTransactionPin")
    suspend fun validateAgentPin(
        @Body validateTransactionPinRequest: ValidateTransactionPinRequest
    ) : ApiResponse<String>

    @GET("api/CardTransfer/GetBanks")
    suspend fun getBanks(@Query("institutionCode") institutionCode: String?):   Response?

    @GET("api/GoKollect/CardTransfer/GetTransactionFee")
    suspend fun getGoKollectCTFee(
        @Query("reference") reference: String,
        @Query("institutionCode") institutionCode : String,
        @Query("agentPhoneNumber") agentPhoneNumber : String,
        @Query("amount") amount : String
    ) : ApiResponse<GetCTFee>

    @POST("api/GoKollect/CardTransfer/Initiate")
    suspend fun initiateGoKollectTransaction(
        @Body initiateTransaction: InitiateGKTransaction
    ) : ApiResponse<InitiateTransactionResponse>

    @POST("api/GoKollect/CardTransfer/{reference}/Transfer")
    suspend fun completeGoKollectCT(
        @Header("geoLocation") geoLocation : String,
        @Path("reference") reference : String,
        @Query("institutionCode") institutionCode : String,
        @Query("responseCode") responseCode : String
    ) : ApiResponse<String>
}