package com.cluster.core.data.api

import com.cluster.core.data.model.AgentFee
import com.cluster.core.data.model.Bank
import com.cluster.core.data.model.GetCTFee
import com.cluster.core.data.request.FundsTransferRequest
import com.cluster.core.data.request.GetFTFee
import com.cluster.core.data.response.ApiResponse
import com.cluster.core.data.response.BackendResponse
import com.cluster.core.data.response.BackendResponseWithPayload
import com.cluster.core.data.response.NameEnquiryResponse
import com.cluster.core.type.TransactionType
import retrofit2.http.Body
import retrofit2.http.GET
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
    suspend fun intraTransfer(@Body request: FundsTransferRequest): BackendResponse?

    @POST("FundsTransfer/InterBankTransfer")
    suspend fun interTransfer(@Body request: FundsTransferRequest): BackendResponse?

    @POST("FundsTransfer/Requery")
    suspend fun requery(@Body request: FundsTransferRequest): BackendResponse?

    @GET("FundsTransfer/GetBanks")
    suspend fun getBanks(@Query("institutionCode") institutionCode: String?): List<Bank>?

    @POST("FundsTransfer/GetTransferFee")
    suspend fun getTransferFee(@Body request: FundsTransferRequest): BackendResponseWithPayload<AgentFee>?

    @GET("api/CardTransfer/GetFee")
    suspend fun getFundsTransferFee(
        @Query("institutionCode") institutionCode : String,
        @Query("phoneNumber") phoneNumber : String,
        @Query("amount") amount : String,
        @Query("transactionType") transactionType : Enum<TransactionType>
    ) : ApiResponse<GetFTFee>
}