package com.cluster.core.data.request

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class GokollectRequest(
    @SerialName("PaymentMode")
    val paymentMode : String = "",

    @SerialName("TransferAmount")
    val transferAmount : Double  = 0.0,

    @SerialName("WithdrawalAmount")
    val withdrawalAmount : Double  = 0.0,

    @SerialName("TransferStatus")
    val transferStatus : String = "",

    @SerialName("SettlementStatus")
    val settlementStatus : String =  "",

    @SerialName("CustomerName")
    val customerName : String = "",

    @SerialName("CustomerPhoneNumber")
    val customerPhoneNumber : String = "",

    @SerialName("AgentPhoneNumber")
    val agentPhoneNumber : String = "",

    @SerialName("GokollectReference")
    val gokollectReference : String = "",

    @SerialName("RetrievalReferenceNumber")
    val retrievalReferenceNumber : String = "",

    @SerialName("TransactionStatus")
    val transactionStatus : String = "",

    @SerialName("ServiceType")
    val serviceType : String = ""
)
