package com.cluster.core.data.model

import com.cluster.core.serializer.TimeInstantSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.Instant


/**
 * Created by Emmanuel Nosakhare <enosakhare@appzonegroup.com> on 10/09/2019.
 * Appzone Ltd
 */

@Serializable
class PosTransactionReport {

    @SerialName("Reports")
    var reports: List<Report>? = null

    @SerialName("totalCount")
    var totalCount = 0

    @SerialName("TotalAmount")
    var totalAmount = 0.0

    @Serializable
    class Report {
        @SerialName("AgentAccountNumber")
        var agentAccountNumber : String? = null

        @SerialName("AgentPhoneNumber")
        var agentPhoneNumber : String? = null

        @SerialName("TransactionAmount")
        var transactionAmount: Double = 0.0

        @SerialName("CustomerAccountNumber")
        var customerAccountNumber: String? = null

        @SerialName("CustomerPhoneNumber")
        var customerPhoneNumber: String? = null

        @SerialName("DateLogged")
        var dateLogged : String? = null

        @SerialName("ID")
        var id = 0

        @SerialName("SettlementDate")
        var settlementDate: String? = null

        @SerialName("SettlementStatus")
        var settlementStatus : String?  = ""

        @SerialName("Status")
        var status : String? = ""

        @SerialName("TransactionReference")
        var transactionReference : String? = null

        @SerialName("AmountCreditedToAgent")
        var amountCreditedToAgent: Double = 0.0

        @SerialName("IsASystemChange")
        var isASystemChange = false

        @SerialName("PAN")
        var maskedPan: String? = ""

        @SerialName("STAN")
        var transactionStan: String? = ""

        @SerialName("CardType")
        var cardType: String? = ""

        @SerialName("ExpiryDate")
        var expiryDate: String? = ""

        @SerialName("RetrievalReferenceNumber")
        var retrievalReferenceNumber: String? = ""

        @SerialName("CardHolder")
        var cardHolderName: String? = null

        @SerialName("ResponseCode")
        var responseCode: String? = null

        @SerialName("DateTime")
        var transactionDateTime: String? = ""

        @SerialName("StampDutyCharge")
        val stampDutyCharge: Double = 0.0

        @SerialName("DateUpdated")
        val dateUpdated : String? = null

        @SerialName("TerminalID")
        val terminalId : String? = null
    }
}

@Serializable
class PWTTransactionReportResponse{
    @SerialName("Reports")
    var payWithTransferReport : List<PayWithTransferReport>? = null

    @SerialName("totalCount")
    var totalCount = 0

    @SerialName("TotalAmount")
    var totalAmount = 0.0

    @Serializable
    class PayWithTransferReport{
        @SerialName("VirtualAccount")
        var virtualAccountNumber: String? = ""
        @SerialName("VirtualAccountName")
        var virtualAccountName: String? = ""
        @SerialName("Fee")
        var pwtFee : String = "0.0"
        @SerialName("AgentPhoneNumber")
        var agentPhoneNumber: String? = ""
        @SerialName("AgentCode")
        var agentCode : String? = ""
        @SerialName("Narration")
        var narration : String? = ""
        @SerialName("CustomerAccountName")
        var customerAccountName : String = ""
        @SerialName("CustomerBankName")
        val customerBankName: String? = ""
        @SerialName("CustomerAccountNumber")
        var customerAccountNumber : String = ""
        @SerialName("Status")
        var status : Int? = 1
        @SerialName("AmountReceived")
        var amountReceived: Double = 0.00
        @SerialName("CustomerName")
        var customerName: String? = ""
        @SerialName("AgentAccountName")
        var agentAccountName: String = ""
        @SerialName("Date")
        var date: String? = ""
        @SerialName("RRN")
        var rrn: String? = ""
        @SerialName("ExpectedAmount")
        var expectedAmount: Double = 0.00
        @SerialName("AgentAccount")
        var agentAccount : String = ""
    }
}

@Serializable
class CardTransferReportResponse{
    @SerialName("Reports")
    var cardTransferReport : List<CardTransferReport>? = null

    @SerialName("totalCount")
    var totalCount = 0

    @SerialName("TotalAmount")
    var totalAmount = 0.0

    @Serializable
    class CardTransferReport{
        @SerialName("TransferAmount")
        var transferAmount: Double = 0.0

        @SerialName("WithdrawalAmount")
        var withdrawalAmount: Double = 0.0

        @SerialName("Fee")
        var feeAmount : Double? = 0.0

        @SerialName("BeneficiaryName")
        var beneficiaryName : String? = null

        @SerialName("BeneficiaryAccount")
        var beneficiaryAccount : String? = null

        @SerialName("BeneficiaryBank")
        var beneficiaryBank : String? = null

        @SerialName("TransactionReference")
        var transactionReference: String? = null

        @SerialName("STAN")
        var stan : String? = null

        @SerialName("TransferStatus")
        var transferStatus : String? = null

        @SerialName("MaskedPAN")
        var maskedPan : String? = null

        @SerialName("Date")
        @Serializable(with = TimeInstantSerializer::class)
        var date: Instant? = null

        @SerialName("ID")
        var id : Long? = 0L
    }
}

@Serializable
class GoKollectReportResponse {
    @SerialName("Data")
    var data: GokollectReport? = null

    @SerialName("Message")
    val message : String = ""

    @SerialName("IsSuccessful")
    val isSuccessful : Boolean = false

    @SerialName("Code")
    val code : String = ""
    @Serializable
    class GokollectReport {
        @SerialName("TotalCount")
        val totalCount = 0

        @SerialName("TotalVolume")
        val totalVolume = 0.0

        @SerialName("Results")
        val results : List<Result>?  = null
    }

    @Serializable
    class Result{
        @SerialName("PaymentMode")
        val paymentMode : String? = null

        @SerialName("TransferAmount")
        val transferAmount  = 0.0

        @SerialName("WithdrawalAmount")
        val withdrawalAmount  = 0.0

        @SerialName("TransferStatus")
        val transferStatus: String? = null

        @SerialName("SettlementStatus")
        val settlementStatus : String? =  null

        @SerialName("CustomerName")
        val customerName : String? = null

        @SerialName("CustomerPhoneNumber")
        val customerPhoneNumber : String? = null

        @SerialName("AgentPhoneNumber")
        val agentPhoneNumber = ""

        @SerialName("GokollectReference")
        val gokollectReference = ""

        @SerialName("RetrievalReferenceNumber")
        val retrievalReferenceNumber : String? = null

        @SerialName("TransactionStatus")
        val transactionStatus : String = ""

        @SerialName("ServiceType")
        val serviceType : String = ""
    }

}

@Serializable
data class CardWithdrawalStatusResponse(
    @SerialName("Data")
    val data : DateUpdatedData? = null,

    @SerialName("Message")
    val message : String,

    @SerialName("IsSuccessful")
    val isSuccessful : Boolean,

    @SerialName("Code")
    val code : String,

    @SerialName("Status")
    val status : Int
)

@Serializable
data class DateUpdatedData(
    @SerialName("DateUpdated")
    val dateUpdated : String
)