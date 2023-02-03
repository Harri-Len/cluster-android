package com.cluster.core.data.api

import com.cluster.core.data.model.GetCTFee
import com.cluster.core.data.model.InitiateTransaction
import com.cluster.core.data.model.InitiateTransactionResponse
import com.cluster.core.data.response.ApiResponse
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
        @Query("amount") amount : String
    ) : ApiResponse<GetCTFee>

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
        @Query("Pin") pin: String,
        @Query("PhoneNumber") phoneNumber: String,
        @Query("InstitutionCode") institutionCode: String
    ) : ApiResponse<String>
}