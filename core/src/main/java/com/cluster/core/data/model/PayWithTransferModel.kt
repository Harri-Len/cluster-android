package com.cluster.core.data.model

import com.cluster.core.data.response.BackendResponse
import com.cluster.core.data.response.BackendResponseContract
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.*

@Serializable
data class GetFee(
    @SerialName("Fee")
    val fee:Double,
    @SerialName("Vat")
    val vat : Double,
    @SerialName("TotalFee")
    val totalFee : Double,
)

@Serializable
data class InitiatePayment(
    @SerialName("TrackingReference")
    val trackingReference: String?,
    @SerialName("VirtualAccountNumber")
    val virtualAccountNumber: String?,
    @SerialName("BankName")
    val bankName: String?
)

@Serializable
data class ConfirmStatusResponse(
    @SerialName("AmountExpected")
    val amountExpected : Double? = 0.0,
    @SerialName("AmountPaid")
    val amountPaid : Double? = 0.0,
    @SerialName("Narration")
    val narration : String?,
    @SerialName("CustomerName")
    val customerName: String?,
    @SerialName("CustomerAccountNumber")
    val customerAccountNumber : String?,
    @SerialName("SenderBank")
    val senderBank : String?
)

@Serializable
data class InitiatePaymentRequest(
    @SerialName("AgentPhoneNumber")
    val agentPhoneNumber: String?,
    @SerialName("InstitutionCode")
    val institutionCode: String?,
    @SerialName("AgentPin")
    val agentPin: String?,
    @SerialName("CustomerName")
    val customerName: String?,
    @SerialName("RetrievalReferenceNumber")
    val retrievalReferenceNumber: String?,
    @SerialName("Geolocation")
    val geolocation: String?,
    @SerialName("DeviceNumber")
    val deviceNumber: Int?,
    @SerialName("Amount")
    val amount: Int?,
    @SerialName("AdditonalInformation")
    val additionalInformation: String?,
)

@Serializable
data class Additional (
    @SerialName("TerminalID")
    var terminalId: String? = null,
    @SerialName("AgentCode")
    var agentCode: String? = null
)

@Serializable
data class GetAccountResponse(
    @SerialName("Account")
    val agentAccount : String? = "",
    @SerialName("Bank")
    val agentBank : String? = ""
)

@Serializable
data class GenerateAccountRequest(
    @SerialName("AgentPin")
    val agentPin : String? = "",
    @SerialName("AccountName")
    val accountName : String? = ""
)

@Serializable
data class UpdateAccountRequest(
    @SerialName("AccountName")
    val accountName : String? = "",
    @SerialName("AccountNumber")
    val accountNumber : String? = ""
)

@Serializable
data class GenerateAccountResponse(
    @SerialName("AccountName")
    val accountName: String? = null,
    @SerialName("AccountNumber")
    val accountNumber : String? = null
)