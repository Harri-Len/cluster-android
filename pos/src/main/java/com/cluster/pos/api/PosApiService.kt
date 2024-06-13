package com.cluster.pos.api

import com.cluster.pos.models.IsoRequestLog
import com.cluster.pos.models.PosNotification
import com.cluster.pos.models.PosTransaction
import com.cluster.core.data.response.ApiResponse
import com.cluster.core.data.response.PosNotificationModelResponse
import com.cluster.core.data.response.PosNotificationResponse
import com.cluster.core.data.response.RequestStatus
import com.cluster.pos.model.BinRouteClass
import com.cluster.pos.model.BinRoutesConfig
import com.cluster.pos.models.PosNotificationModel
import retrofit2.http.*

interface PosApiService {
    @GET("api/Routing")
    suspend fun getCardRoutes(
        @Header("Authorization") authorization : String
    ) : BinRouteClass<List<BinRoutesConfig>>

    @POST("CreditClubStatic/TransactionLog")
    suspend fun transactionLog(
        @Body request: PosTransaction,
        @Header("Authorization") authToken: String,
        @Header("TerminalID") terminalID: String?
    ): ApiResponse<String>?

    @POST("CreditClubStatic/POSCashOutNotification")
    suspend fun posCashOutNotification(
        @Body request: PosNotification,
        @Header("Authorization") authToken: String,
        @Header("TerminalID") terminalID: String
    ): PosNotificationResponse?

    @POST("CardWithdrawal/Notify")
    suspend fun initiateCardWithdrawalNotification(
        @Body request: PosNotificationModel,
        @Header("Authorization") authToken: String,
    ): PosNotificationModelResponse

    @POST("CreditClubStatic/LogToGrafanaForPOSTransactions")
    suspend fun logToGrafanaForPOSTransactions(
        @Body request: IsoRequestLog,
        @Header("Authorization") authToken: String,
        @Header("TerminalID") terminalID: String
    ): RequestStatus?
}