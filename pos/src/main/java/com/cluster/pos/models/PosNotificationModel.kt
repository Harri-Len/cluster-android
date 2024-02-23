package com.cluster.pos.models

import com.cluster.core.data.prefs.LocalStorage
import com.cluster.core.util.CREDIT_CLUB_REQUEST_DATE_PATTERN
import com.cluster.core.util.format
import com.cluster.pos.extension.acquiringInstIdCode32
import com.cluster.pos.extension.responseCode39
import com.cluster.pos.extension.retrievalReferenceNumber37
import com.cluster.pos.extension.stan11
import com.cluster.pos.extension.transactionAmount4
import com.cluster.pos.model.RoutingConnectionInfo
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PosNotificationModel(
    @SerialName("AgentCode")
    val agentCode : String? = null,

    @SerialName("MetaData")
    var metadata: MetaData? = null,

    @SerialName("Terminal")
    val terminalInfo : TerminalInformation? = null,

    @SerialName("Institution")
    var institution: Institution? = null,

    @SerialName("Transaction")
    val transaction : Transaction? = null,

    @SerialName("Card")
    val cardData: TransactionCardData? = null,

    @kotlinx.serialization.Transient
    var connectionInfo: RoutingConnectionInfo? = null,
){

    companion object {
        fun create(trn: FinancialTransaction, localStorage : LocalStorage): PosNotificationModel {
            val transactionReference = trn.isoMsg.retrievalReferenceNumber37
            return PosNotificationModel(
                agentCode = localStorage.agent?.agentCode,
                metadata = MetaData(
                    nodeName = trn.nodeName
                ),
                terminalInfo = TerminalInformation(
                    terminalId = localStorage.agent?.terminalID,
                    terminalMode = localStorage.agent?.posMode
                ),
                institution = Institution(
                    code = trn.isoMsg.acquiringInstIdCode32
                ),
                transaction = Transaction(
                    transactionType = trn.type,
                    responseCode = trn.isoMsg.responseCode39,
                    stan = trn.isoMsg.stan11,
                    retrievalReferenceNumber = trn.isoMsg.retrievalReferenceNumber37,
                    reference = "${trn.type}-$transactionReference",
                    amount = trn.isoMsg.transactionAmount4?.toDouble()?.div(100),
                    currency = "NGN",
                    dateTimeOfTransaction = trn.createdAt.format(CREDIT_CLUB_REQUEST_DATE_PATTERN)
                ),
                cardData = TransactionCardData(
                    scheme = trn.cardType,
                    cardHolderName = trn.cardHolder,
                    maskedPan = trn.pan
                )
            )
        }
    }
}

@Serializable
data class MetaData(
    @SerialName("AppName")
    var appName : String? = null,

    @SerialName("NodeName")
    var nodeName : String? = null,

    @SerialName("PTSP")
    var ptsp : String? = null
)

@Serializable
data class TerminalInformation(
    @SerialName("TerminalID")
    var terminalId : String? = null,

    @SerialName("TerminalMode")
    var terminalMode : String? = null
)

@Serializable
data class Institution(
    @SerialName("Code")
    var code : String? = null,

    @SerialName("BankName")
    var bankName : String? = null,

    @SerialName("Website")
    var website : String? = null
)

@Serializable
data class Transaction(
    @SerialName("Type")
    val transactionType: String? = null,

    @SerialName("ResponseCode")
    val responseCode: String? = null,

    @SerialName("STAN")
    val stan: String? = null,

    @SerialName("RetrievalReferenceNumber")
    val retrievalReferenceNumber: String? = null,

    @SerialName("Reference")
    val reference: String? = null,

    @SerialName("Amount")
    val amount: Double? = null,

    @SerialName("Currency")
    val currency: String? = null,

    @SerialName("DateTimeOfTransaction")
    val dateTimeOfTransaction: String? = null,

    @SerialName("MerchantDetails")
    var merchantDetails: String? = null,

    @SerialName("MerchantID")
    var merchantID: String? = null,
)

@Serializable
data class TransactionCardData(
    @SerialName("Scheme")
    var scheme : String? = null,

    @SerialName("ExpiryDate")
    var expiryDate: String? = null,

    @SerialName("Holder")
    var cardHolderName: String?,

    @SerialName("MaskedPAN")
    var maskedPan: String?,
)