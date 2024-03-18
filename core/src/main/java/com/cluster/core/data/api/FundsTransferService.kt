package com.cluster.core.data.api

import com.cluster.core.data.model.AgentFee
import com.cluster.core.data.model.Bank
import com.cluster.core.data.model.GetCTFee
import com.cluster.core.data.request.FundsTransferRequest
import com.cluster.core.data.request.GetFTFee
import com.cluster.core.data.response.*
import com.cluster.core.type.TransactionType
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query


/**
 * Created by Emmanuel Nosakhare <enosakhare@appzonegroup.com> on 8/16/2019.
 * Appzone Ltd
 */
interface FundsTransferService {
    @POST("FundsTransfer/NameEnquiry")
    suspend fun nameEnquiry(@Body request: FundsTransferRequest): NameEnquiryResponse?

    @POST("FundsTransfer/IntraBankTransfer")
    suspend fun intraTransfer(
        @Body request: FundsTransferRequest,
        @Header("Authorization") authorization : String
    ): BackendResponse?

    @POST("FundsTransfer/InterBankTransfer")
    suspend fun interTransfer(
        @Body request: FundsTransferRequest,
        @Header("Authorization") authorization : String
    ): BackendResponse?

    @POST("FundsTransfer/Requery")
    suspend fun requery(
        @Body request: FundsTransferRequest,
        @Header("Authorization") authorization : String
    ): BackendResponse?

    @GET("FundsTransfer/GetBanks")
    suspend fun getBanks(@Query("institutionCode") institutionCode: String?): List<Bank>?

    @POST("FundsTransfer/GetTransferFee")
    suspend fun getTransferFee(@Body request: FundsTransferRequest): BackendResponseWithPayload<AgentFee>?

    @GET("FundsTransfer/GetFee")
    suspend fun getFundsTransferFee(
        @Query("institutionCode") institutionCode : String,
        @Query("phoneNumber") phoneNumber : String,
        @Query("amount") amount : String,
        @Query("transactionType") transactionType : Enum<TransactionType>
    ) : ApiResponse<GetFTFee>

    @GET("CreditClubStatic/GetTransactionLimit")
    suspend fun getTransactionLimit(
        @Query("institutionCode") institutionCode : String,
        @Query("agentPhoneNumber") phoneNumber : String,
        @Query("transactionType") transactionType : Enum<TransactionType>
    ) : ApiResponse<GetTransactionLimitResponse?>
}