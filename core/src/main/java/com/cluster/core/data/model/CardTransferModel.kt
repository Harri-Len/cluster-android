package com.cluster.core.data.model

import com.cluster.core.type.TransactionType
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class GetCTFee(
    @SerialName("Fee")
    val fee:Double,
    @SerialName("Vat")
    val vat : Double,
    @SerialName("TotalFee")
    val totalFee : Double,
)

@Serializable
data class InitiateTransaction(
    @SerialName("RetrievalReferenceNumber")
    val retrievalReferenceNumber: String?,
    @SerialName("AgentPin")
    val agentPin: String?,
    @SerialName("AgentPhoneNumber")
    val agentPhoneNumber: String?,
    @SerialName("InstitutionCode")
    val institutionCode: String?,
    @SerialName("DeviceNumber")
    val deviceNumber: Int = 0,
    @SerialName("GeoLocation")
    val geoLocation: String?,
    @SerialName("RequestReference")
    val requestReference: String?,
    @SerialName("ApplyFee")
    val applyFee: Boolean,
    @SerialName("FeeAmount")
    val feeAmount : String?,
    @SerialName("FeeBearerAccount")
    val feeBearerAccount: String?,
    @SerialName("FeeSuspenseAccount")
    val feeSuspenseAccount: String?,
    @SerialName("AdditionalInformation")
    val additionalInformation: String?,
    @SerialName("TerminalID")
    val terminalID : String?,
    @SerialName("FundsTransferDetails")
    val fundsTransferDetails: FundsTransferDetails? = null,
    @SerialName("CardWithdrawalDetails")
    val cardWithdrawalDetails: CardWithdrawalDetails?
)

@Serializable
data class FundsTransferDetails(
    @SerialName("BeneficiaryAccountNumber")
    val beneficiaryAccountNumber: String?,
    @SerialName("BeneficiaryAccountName")
    val beneficiaryAccountName: String?,
    @SerialName("NameEnquirySessionID")
    val nameEnquirySessionID: String?,
    @SerialName("BeneficiaryBankCode")
    val beneficiaryBankCode: String?,
    @SerialName("BeneficiaryBankName")
    val beneficiaryBankName: String?,
    @SerialName("Narration")
    val narration: String?,
    @SerialName("IsToRelatedCommercialBank")
    val isToRelatedCommercialBank: Boolean? = null,
    @SerialName("TransferAmount")
    val transferAmount: String?
)

@Serializable
data class CardWithdrawalDetails(
    @SerialName("WithdrawalAmount")
    val withdrawalAmount: String?,
    @SerialName("BankName")
    val bankName: String?,
    @SerialName("PAN")
    val maskedPan: String,
    @SerialName("TransactionType")
    val transactionType: String?,
    @SerialName("STAN")
    val stan: String?,
    @SerialName("CardType")
    val cardType: String?,
    @SerialName("ExpiryDate")
    val expiryDate: String?,
    @SerialName("ResponseCode")
    val responseCode: String?,
    @SerialName("AppName")
    val appName: String?,
    @SerialName("PTSP")
    val ptspName: String?,
    @SerialName("Website")
    val website: String?,
    @SerialName("MerchantDetails")
    val merchantDetails: String?,
    @SerialName("MerchantID")
    val merchantID: String?,
    @SerialName("CardHolder")
    val cardholderName: String?,
    @SerialName("NodeName")
    val nodeName: String?,
    @SerialName("AccountType")
    val accountType: String?,
    @SerialName("RRN")
    val rrn: String?
)

@Serializable
data class InitiateGKTransaction(
    @SerialName("TransferAmount")
    val transferAmount: String?,
    @SerialName("RetrievalReferenceNumber")
    val retrievalReferenceNumber: String?,
    @SerialName("AgentPin")
    val agentPin: String?,
    @SerialName("AgentPhoneNumber")
    val agentPhoneNumber: String?,
    @SerialName("InstitutionCode")
    val institutionCode: String?,
    @SerialName("DeviceNumber")
    val deviceNumber: Int = 0,
    @SerialName("GeoLocation")
    val geoLocation: String?,
    @SerialName("RequestReference")
    val requestReference: String?,
    @SerialName("ApplyFee")
    val applyFee: Boolean,
    @SerialName("FeeAmount")
    val feeAmount : String?,
    @SerialName("FeeBearerAccount")
    val feeBearerAccount: String?,
    @SerialName("FeeSuspenseAccount")
    val feeSuspenseAccount: String?,
    @SerialName("AdditionalInformation")
    val additionalInformation: String?,
    @SerialName("TerminalID")
    val terminalID : String?,
    @SerialName("CardWithdrawalDetails")
    val cardWithdrawalDetails: CardWithdrawalDetails?
)

@Serializable
data class InitiateTransactionResponse(
    @SerialName("Reference")
    val reference: String?
)

@Serializable
data class CardTransferReportRequest(
    @SerialName("TransferAmount")
    val transferAmount: String?,
    @SerialName("BeneficiaryName")
    val beneficiaryName: String?,
    @SerialName("BeneficiaryAccountNumber")
    val beneficiaryAccountNumber: String?,
    @SerialName("Narration")
    val narration: String?
)

@Serializable
data class GoKollectCTReportRequest(
    @SerialName("TransferAmount")
    val transferAmount: String?,
    @SerialName("CustomerName")
    val customerName: String?,
    @SerialName("ServiceType")
    val serviceType: String?,
    @SerialName("Description")
    val description: String?
)

@Serializable
data class ValidateTransactionPinRequest(
    @SerialName("Pin")
    val pin: String?,
    @SerialName("PhoneNumber")
    val phoneNumber: String?,
    @SerialName("InstitutionCode")
    val institutionCode: String?,
    @SerialName("TransactionType")
    val transactionType: Int?
)

@Serializable
data class CardTransferNameInquiry(
    @SerialName("Data")
    val data : CtNameEnquiryResponse? = null,
    @SerialName("Status")
    val status: Int? = 3,
    @SerialName("Message")
    val message: String? = null,
    @SerialName("Code")
    val code: String? = "00",
    @SerialName("IsSuccessful")
    val isSuccessful: Boolean? = false,
)

@Serializable
data class CardTransferNameInquiryRequest(
    @SerialName("ExternalTransactionReference")
    val externalTransactionReference: String? = null,
    @SerialName("BeneficiaryAccountNumber")
    val beneficiaryAccountNumber: String? = null,
    @SerialName("BeneficiaryAccountName")
    val beneficiaryAccountName: String? = null,
    @SerialName("BeneficiaryBVN")
    val beneficiaryBVN: String? = null,
    @SerialName("BeneficiaryInstitutionCode")
    val beneficiaryInstitutionCode: String? = null,
    @SerialName("AgentPhoneNumber")
    val agentPhoneNumber: String? = null,
    @SerialName("AgentPin")
    val agentPin: String? = null,
    @SerialName("InstitutionCode")
    val institutionCode: String? = null,
    @SerialName("AmountInNaira")
    val amountInNaira: Double = 0.0,
    @SerialName("IsToRelatedCommercialBank")
    val isToRelatedCommercialBank: Boolean = true, // for transfer to same institution this is set to true
    @SerialName("RetrievalReferenceNumber")
    val retrievalReferenceNumber: String?,
    @SerialName("DeviceNumber")
    val deviceNumber: Int = 0,
)

@Serializable
class CtNameEnquiryResponse {

    @SerialName("BeneficiaryAccountName")
    var beneficiaryAccountName: String? = null

    @SerialName("NameEnquirySessionID")
    var nameEnquirySessionID: String? = null

    @SerialName("BeneficiaryBVN")
    var beneficiaryBVN: String? = null

    @SerialName("BeneficiaryKYC")
    var beneficiaryKYC: String? = null

    @SerialName("Status")
    var status = false

    @SerialName("ResponseMessage")
    var responseMessage: String? = null

    @SerialName("ResponseCode")
    var responseCode: String? = null
}