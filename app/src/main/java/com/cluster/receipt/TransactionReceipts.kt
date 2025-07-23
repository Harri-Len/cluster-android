@file:JvmMultifileClass
@file:JvmName("TransactionReceipts")

package com.cluster.receipt

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import com.cluster.BuildConfig
import com.cluster.R
import com.cluster.core.data.model.*
import com.cluster.core.data.prefs.LocalStorage.Companion.CARD_WITHDRAWAL
import com.cluster.core.data.prefs.LocalStorage.Companion.USER_TYPE
import com.cluster.core.data.request.*
import com.cluster.core.data.response.ApiResponse
import com.cluster.core.data.response.CollectionPaymentResponse
import com.cluster.core.util.*
import com.cluster.core.util.delegates.defaultJson
import com.cluster.core.util.delegates.retrieveBitMap
import com.cluster.core.util.delegates.retrieveHashMap
import com.cluster.core.util.delegates.toUserTypeName
import com.cluster.pos.printer.*
import com.cluster.pos.receipt.crossBankTransactionStatus
import com.cluster.pos.receipt.transactionStatus
import com.cluster.pos.receipt.withdrawalTransactionStatus
import java.time.Instant

fun depositReceipt(
    context: Context,
    request: DepositRequest,
    accountInfo: AccountInfo,
    transactionDate: String,
    isSuccessful: Boolean = false,
    reason: String? = null,
    responseCode: String? = null,
    preferences: SharedPreferences
) = printJob {

    if(context.localStorage.institutionLogo != null){
        val institutionLogo : Bitmap = retrieveBitMap("INSTITUTION_LOGO_BITMAP", preferences, true)
        logoUrl(institutionLogo)
    } else {
        logo()
    }

    text(
        text = context.localStorage.institutionName.toString(),
        align = Alignment.MIDDLE,
        fontSize = 35,
    )
    text(
        text = "Deposit",
        align = Alignment.MIDDLE,
        fontSize = 35,
    )
    text(
        """
        |Agent Code: ${context.localStorage.agent?.agentCode}
        |Agent Phone: ${request.agentPhoneNumber}
        |Agent Address: ${context.localStorage.agentCurrentAddress}
        |--------------------------
        |Amount ${request.amount.toDouble().toCurrencyFormat()}
        |
        |Customer Account: ${accountInfo.number.mask(4, 2)}
        |Customer Name: ${accountInfo.accountName}
        |
        |Transaction Date: $transactionDate
        |RRN: ${request.deviceNumber}${request.retrievalReferenceNumber}""".trimMargin()
    )
    transactionStatus(
        context = context,
        isSuccessful = isSuccessful,
        responseCode = responseCode ?: if (isSuccessful) "00" else "06",
        reason = reason,
    )
    footer(context)
}

fun withdrawalReceipt(
    context: Context,
    request: WithdrawalRequest,
    accountInfo: AccountInfo,
    transactionDate: String,
    isSuccessful: Boolean = false,
    reason: String? = null,
    preferences: SharedPreferences
) = printJob {

    if(context.localStorage.institutionLogo != null){
        val institutionLogo : Bitmap = retrieveBitMap("INSTITUTION_LOGO_BITMAP", preferences, true)
        logoUrl(institutionLogo)
    } else {
        logo()
    }

    text(
        text = context.localStorage.institutionName.toString(),
        align = Alignment.MIDDLE,
        fontSize = 35,
    )
    text(
        "Withdrawal",
        align = Alignment.MIDDLE,
        fontSize = 35,
    )
    text(
        """
        |Agent Code: ${context.localStorage.agent?.agentCode}
        |Agent Phone: ${request.agentPhoneNumber}
        |Agent Address: ${context.localStorage.agentCurrentAddress}
        |--------------------------
        |Amount : NGN${request.amount}
        |
        |Customer Account: ${accountInfo.number.mask(4, 2)}
        |Customer Name: ${accountInfo.accountName}
        |
        |Transaction Date: $transactionDate
        |RRN: ${request.deviceNumber}${request.retrievalReferenceNumber}""".trimMargin()
    )
    withdrawalTransactionStatus(
        context = context,
        isSuccessful = isSuccessful,
        reason = reason,
    )
    footer(context)
}

fun crossBankTokenReceipt(
    context: Context,
    request: CrossBankRequest,
    transactionDate: String,
    isSuccessful: Boolean = false,
    reason: String? = null,
    customerName: String?,
    preferences: SharedPreferences
) = printJob {

    if(context.localStorage.institutionLogo != null){
        val institutionLogo : Bitmap = retrieveBitMap("INSTITUTION_LOGO_BITMAP", preferences, true)
        logoUrl(institutionLogo)
    } else {
        logo()
    }

    text(
        text = context.localStorage.institutionName.toString(),
        align = Alignment.MIDDLE,
        fontSize = 35,
    )
    text(
        "Token Withdrawal",
        align = Alignment.MIDDLE,
        fontSize = 35,
    )
    text(
        """
        |Agent Code: ${context.localStorage.agent?.agentCode}
        |Agent Phone: ${request.agentPhoneNumber}
        |Agent Address: ${context.localStorage.agentCurrentAddress}
        |--------------------------
        |Amount : NGN${request.amount}
        |
        |Customer Account: ${request.customerAccountNumber.mask(4, 2)}
        |Customer Name: $customerName
        |
        |Transaction Date: $transactionDate
        |RRN: ${request.deviceNumber}${request.retrievalReferenceNumber}""".trimMargin()
    )
    crossBankTransactionStatus(
        context = context,
        isSuccessful = isSuccessful,
        reason = reason,
    )
    footer(context)
}

fun tokenWithdrawalReceipt(
    context: Context,
    request: SubmitTokenRequest,
    response: SubmitTokenResponse? = null,
    transactionDate: String,
    customerName: String?,
    bankName : String?,
    preferences: SharedPreferences
) = printJob {

    if(context.localStorage.institutionLogo != null){
        val institutionLogo : Bitmap = retrieveBitMap("INSTITUTION_LOGO_BITMAP", preferences, true)
        logoUrl(institutionLogo)
    } else {
        logo()
    }

    text(
        text = context.localStorage.institutionName.toString(),
        align = Alignment.MIDDLE,
        fontSize = 35,
    )
    text(
        text = "Token Withdrawal",
        align = Alignment.MIDDLE,
        fontSize = 35
    )
    text(
        """
        |Agent Code: ${context.localStorage.agent?.agentCode}
        |Agent Phone: ${context.localStorage.agentPhone}
        |Agent Address: ${context.localStorage.agentCurrentAddress}
        |--------------------------
        |Amount: NGN${request.amount}
        |
        |Bank: $bankName
        |Account Number: ${request.customerAccountNumber.mask(4,2)}
        |Customer Name: $customerName
        |RRN: ${request.deviceNumber}${request.retrievalReferenceNumber}
        |Transaction Date: $transactionDate
        """.trimMargin()
    )
    transactionStatus(
        context = context,
        isSuccessful = response?.isSuccessful == true,
        responseCode = response?.respCode ?: "06",
        reason = response?.message,
    )
    footer(context)
}

fun payWithTransferReceipt(
    context: Context,
    confirmStatusResponse: ApiResponse<ConfirmStatusResponse>,
    initiatePayment: InitiatePayment,
    preferences: SharedPreferences
) = printJob {

    if(context.localStorage.institutionLogo != null){
        val institutionLogo : Bitmap = retrieveBitMap("INSTITUTION_LOGO_BITMAP", preferences, true)
        logoUrl(institutionLogo)
    } else {
        logo()
    }

    text(
        text = context.localStorage.institutionName.toString(),
        align = Alignment.MIDDLE,
        fontSize = 35,
    )
    text(
        text = "Pay With Transfer",
        align = Alignment.MIDDLE,
        fontSize = 35
    )
    text(
        """
        |Agent Code: ${context.localStorage.agent?.agentCode}
        |Agent Phone: ${context.localStorage.agentPhone}
        |Agent Name: ${context.localStorage.agent?.agentName}
        |Agent Address: ${context.localStorage.agentCurrentAddress}
        |--------------------------
        |Amount Expected: NGN${confirmStatusResponse.data?.amountExpected}
        |Amount Received: NGN${confirmStatusResponse.data?.amountPaid}
        |
        |Date: ${Instant.now().toString("dd-MM-yyyy hh:mm")}
        |Agent Account: ${initiatePayment.virtualAccountNumber}
        |Customer Bank Name: ${confirmStatusResponse.data?.senderBank}
        |Customer Name: ${confirmStatusResponse.data?.customerName}
        |Reference: ${initiatePayment.trackingReference}
        |Narration: ${confirmStatusResponse.data?.narration}
        """.trimMargin()
    )
    transactionStatus(
        context = context,
        isSuccessful = confirmStatusResponse.isUssdSuccess(),
        responseCode = confirmStatusResponse.code,
        reason = confirmStatusResponse.message,
    )
    footer(context)
}

fun collectionPaymentReceipt(
    context: Context,
    request: CollectionPaymentRequest,
    transactionDate: String,
    response: CollectionPaymentResponse?,
    preferences: SharedPreferences
) = printJob {

    if(context.localStorage.institutionLogo != null){
        val institutionLogo : Bitmap = retrieveBitMap("INSTITUTION_LOGO_BITMAP", preferences,true)
        logoUrl(institutionLogo)
    } else {
        logo()
    }

    text(
        text = context.localStorage.institutionName.toString(),
        align = Alignment.MIDDLE,
        fontSize = 35,
    )
    text(
        text = "Collections",
        align = Alignment.MIDDLE,
        fontSize = 35,
    )
    text(
        """
        |Agent Code: ${context.localStorage.agent?.agentCode}
        |Agent Phone: ${context.localStorage.agentPhone}
        |Agent Address: ${context.localStorage.agentCurrentAddress}
        |--------------------------
        |Amount NGN${request.amount}
        |
        |Payment Item Name: ${request.billerItemName}
        |Payment Item Code: ${request.billerItemCode}
        |Biller Name: ${request.billerName}
        |Biller Code: ${request.billerCode}
        |Category: ${response?.collectionCategoryName}
        |Customer Phone number: ${request.customerPhoneNumber}
        |Customer Name: ${request.customerName}
        |RRN: ${request.deviceNumber}${request.retrievalReferenceNumber}
        |Reference: ${response?.collectionReference}
        |Transaction Date: $transactionDate
        """.trimMargin()
    )
    transactionStatus(
        context = context,
        isSuccessful = response?.isSuccessful == true,
        responseCode = response?.responseCode ?: "06",
        reason = response?.responseMessage,
    )
    footer(context)
}

fun collectionReportReceipt(
    context: Context,
    response: CollectionPaymentResponse?,
    request: CollectionReportRequest,
    preferences: SharedPreferences
) = printJob {

    if(context.localStorage.institutionLogo != null){
        val institutionLogo : Bitmap = retrieveBitMap("INSTITUTION_LOGO_BITMAP", preferences, true)
        logoUrl(institutionLogo)
    } else {
        logo()
    }

    text(
        text = context.localStorage.institutionName.toString(),
        align = Alignment.MIDDLE,
        fontSize = 35,
    )
    text(
        text = "Collections",
        align = Alignment.MIDDLE,
        fontSize = 35,
    )
    text(
        """
        |Agent Code: ${context.localStorage.agent?.agentCode}
        |Agent Phone: ${context.localStorage.agentPhone}
        |Agent Address: ${context.localStorage.agentCurrentAddress}
        |--------------------------
        |Amount NGN${response?.amount}
        |
        |Category: ${response?.collectionCategoryName}
        |Payment Item Name: ${response?.collectionPaymentItemName}
        |Customer Name: ${request.customerName}
        |RRN: ${request.deviceNumber}${request.retrievalReferenceNumber}
        |Reference: ${response?.collectionReference}
        |Transaction Date: ${response?.date?.toString("dd-MM-yyyy hh:mm:ss")?.replace("T"," ")}
        """.trimMargin()
    )
    transactionStatus(
        context = context,
        isSuccessful = response?.isSuccessful == true,
        responseCode = response?.responseCode ?: "06",
        reason = response?.responseMessage,
    )
    footer(context)
}

fun billsPaymentReceipt(
    context: Context,
    transactionDate: String,
    request: PayBillRequest,
    response: PayBillResponse? = null,
    preferences: SharedPreferences
) = printJob {

    if(context.localStorage.institutionLogo != null){
        val institutionLogo : Bitmap = retrieveBitMap("INSTITUTION_LOGO_BITMAP", preferences, true)
        logoUrl(institutionLogo)
    } else {
        logo()
    }

    text(
        text = context.localStorage.institutionName.toString(),
        align = Alignment.MIDDLE,
        fontSize = 35,
    )
    text(
        text = if (request.isRecharge) "Airtime Recharge" else "Bills Payment",
        align = Alignment.MIDDLE,
        fontSize = 35,
    )
    if(response?.additionalInformation.isNullOrBlank()) {
        text(
            """
        |Agent Code: ${context.localStorage.agent?.agentCode}
        |Agent Phone: ${request.agentPhoneNumber}
        |Agent Address: ${context.localStorage.agentCurrentAddress}
        |--------------------------
        |Amount NGN${request.amount}
        |Payment Item: ${request.paymentItemName}
        |Payment Item Code: ${request.paymentItemCode}
        |Biller Name: ${request.billerName}
        |Biller Category: ${request.billerCategoryName}
        |Transaction Date: $transactionDate
        |Customer Account: ${request.customerId?.mask(4, 2)}
        |Customer Name: ${request.customerName}
        |RRN: ${request.deviceNumber}${request.retrievalReferenceNumber}
        |Transaction ID: ${request.customerDepositSlipNumber}
        """.trimMargin()
        )
    }

    else {
        val additionalInfo = defaultJson.decodeFromString(
            deserializer = PayBillResponse.AdditionalInformation.serializer(),
            string = response!!.additionalInformation!!,
        )
        text(
            """
        |Agent Code: ${context.localStorage.agent?.agentCode}
        |Agent Phone: ${request.agentPhoneNumber}
        |Agent Address: ${context.localStorage.agentCurrentAddress}
        |--------------------------
        |Amount NGN${request.amount}
        |Payment Item: ${request.paymentItemName}
        |Payment Item Code: ${request.paymentItemCode}
        |Biller Name: ${request.billerName}
        |Biller Category: ${request.billerCategoryName}
        |Transaction Date: $transactionDate
        |Customer Account: ${request.customerId?.mask(4, 2)}
        |Customer Name: ${request.customerName}
        |RRN: ${request.deviceNumber}${request.retrievalReferenceNumber}
        |Transaction ID: ${request.customerDepositSlipNumber}
        |Customer Address: ${additionalInfo.customerAddress}
        |Customer Token: ${additionalInfo.customerToken}
        """.trimMargin()
        )
    }

    transactionStatus(
        context = context,
        isSuccessful = response?.isSuccessful == true,
        responseCode = response?.responseCode ?: if (response!!.isSuccessful) "00" else "06",
        reason = response?.responseMessage,
    )
    footer(context)
}

fun posCashoutReceipt(
    context: Context,
    request: POSCashoutRequest,
    transactionDate: String,
    transactionReference : String,
    settlementDate: String?,
    isSuccessful: Boolean = false,
    reason: String? = null,
    responseCode: String? = null,
    preferences: SharedPreferences
) = printJob {

    if(context.localStorage.institutionLogo != null){
        val institutionLogo : Bitmap = retrieveBitMap("INSTITUTION_LOGO_BITMAP", preferences, true)
        logoUrl(institutionLogo)
    } else {
        logo()
    }

    val retrievedFeatureCodeAndUserType = retrieveHashMap(pref = preferences, prefKey = USER_TYPE)

    var transactionType = ""

    if(retrievedFeatureCodeAndUserType.containsKey(CARD_WITHDRAWAL)) {
        val userType = retrievedFeatureCodeAndUserType[CARD_WITHDRAWAL]
        transactionType = userType.toUserTypeName()
    }

    text(
        text = context.localStorage.institutionName.toString(),
        align = Alignment.MIDDLE,
        fontSize = 35,
    )
    text(
        text = transactionType,
        align = Alignment.MIDDLE,
        fontSize = 35,
    )
    text(
        """
        |Agent Code: ${context.localStorage.agent?.agentCode}
        |Agent Phone: ${request.agentPhoneNumber}
        |Agent Address: ${context.localStorage.agentCurrentAddress}
        |--------------------------
        |Amount: NGN${request.amount}
        |Transaction Ref: $transactionReference
        |Settlement Date: $settlementDate
        |Transaction Date: $transactionDate
        |Masked Pan : ${request.maskedPan}
        |Transaction Stan: ${request.transactionStan}
        |CardType : ${request.cardType}
        |Expiry Date: ${request.expiryDate}
        |CardHolder Name: ${request.cardHolderName}
        |RRN: ${request.retrievalReferenceNumber}
        """.trimMargin()
    )
    transactionStatus(
        context = context,
        isSuccessful = isSuccessful,
        responseCode = responseCode ?: "06",
        reason = reason,
    )
    footer(context)
}

fun cardTransferReportReceipt(
    context: Context,
    request: CardTransferReceipt,
    isSuccessful: Boolean = false,
    reason: String? = null,
    responseCode: String?,
    preferences: SharedPreferences
) = printJob{

    if(context.localStorage.institutionLogo != null) {
        val institutionLogo : Bitmap = retrieveBitMap("INSTITUTION_LOGO_BITMAP", preferences, true)
        logoUrl(institutionLogo)
    } else{
        logo()
    }

    text(
        text = context.localStorage.institutionName.toString(),
        align = Alignment.MIDDLE,
        fontSize = 35,
    )
    text(
        text = "CARD TRANSFER",
        align = Alignment.MIDDLE,
        fontSize = 35,
    )
    text(
        """
        |Agent Code: ${context.localStorage.agent?.agentCode}
        |Agent Phone: ${context.localStorage.agentPhone}
        |Agent Address: ${context.localStorage.agentCurrentAddress}
        |--------------------------
        |Transfer Amount: ${request.transferAmount.toCurrencyFormat()}
        |Withdrawal Amount: ${request.withdrawalAmount.toCurrencyFormat()}
        |Beneficiary Name: ${request.beneficiaryName?.uppercase()}
        |Beneficiary Account Number: ${request.beneficiaryAccount}
        |Beneficiary bank : ${request.beneficiaryBank}
        |Masked Pan : ${request.maskedPan}
        |Transaction Date: ${request.date?.format("dd-MM-yyyy hh:mm:ss:SSS")}
        |STAN: ${request.stan}
        |Transfer Status : ${request.transferStatus}
        |Reference: ${request.transactionReference}
        """.trimMargin()
    )
    transactionStatus(
        context = context,
        isSuccessful = isSuccessful,
        responseCode = responseCode!!,
        reason = reason,
    )
    footer(context)

}

fun gokollectReportReceipt(
    context: Context,
    request: GokollectRequest,
    isSuccessful: Boolean = false,
    reason: String? = null,
    responseCode: String?,
    preferences: SharedPreferences
) = printJob{

    if(context.localStorage.institutionLogo != null) {
        val institutionLogo : Bitmap = retrieveBitMap("INSTITUTION_LOGO_BITMAP", preferences, true)
        logoUrl(institutionLogo)
    } else{
        logo()
    }

    text(
        text = context.localStorage.institutionName.toString(),
        align = Alignment.MIDDLE,
        fontSize = 35,
    )
    text(
        text = "GOKOLLECT PAYMENT",
        align = Alignment.MIDDLE,
        fontSize = 35,
    )
    text(
        """
        |Agent Code: ${context.localStorage.agent?.agentCode}
        |Agent Phone: ${context.localStorage.agentPhone}
        |Agent Address: ${context.localStorage.agentCurrentAddress}
        |--------------------------
        |Transfer Amount: ${request.transferAmount.toCurrencyFormat()}
        |Withdrawal Amount: ${request.withdrawalAmount.toCurrencyFormat()}
        |Beneficiary Name: ${request.customerName.uppercase()}
        |Payment Mode: ${request.paymentMode}
        |Service Type: ${request.serviceType}
        |Transfer Status : ${request.transferStatus}
        |Reference: ${request.retrievalReferenceNumber}
        """.trimMargin()
    )
    transactionStatus(
        context = context,
        isSuccessful = isSuccessful,
        responseCode = responseCode!!,
        reason = reason,
    )
    footer(context)

}

fun payWithTransferReceipt(
    context: Context,
    request: PWTReceiptRequest,
    isSuccessful: Boolean = false,
    reason: String? = null,
    responseCode: String?,
    preferences: SharedPreferences
) = printJob{

    if(context.localStorage.institutionLogo != null){
        val institutionLogo : Bitmap = retrieveBitMap("INSTITUTION_LOGO_BITMAP", preferences, true)
        logoUrl(institutionLogo)
    } else {
        logo()
    }

    text(
        text = context.localStorage.institutionName.toString(),
        align = Alignment.MIDDLE,
        fontSize = 35,
    )
    text(
        text = "PAY WITH TRANSFER",
        align = Alignment.MIDDLE,
        fontSize = 35,
    )
    text(
        """
        |Agent Code: ${context.localStorage.agent?.agentCode}
        |Agent Phone: ${request.agentPhoneNumber}
        |Agent Name: ${request.agentAccountName}
        |Agent Address: ${context.localStorage.agentCurrentAddress}
        |--------------------------------
        |Received Amount: NGN${request.amountReceived}
        |Customer Name: ${request.customerName}
        |Customer Bank: ${request.customerBankName}
        |Virtual Account : ${request.virtualAccountNumber?.mask(4, 2).orEmpty()}
        |Transaction Date: ${request.date?.replace("T", " ")}
        |Narration: ${request.narration}
        |RRN: ${request.rrn}
        """.trimMargin()
    )
    transactionStatus(
        context = context,
        isSuccessful = isSuccessful,
        responseCode = responseCode!!,
        reason = reason,
    )
    footer(context)
}

fun fundsTransferReceipt(
    context: Context,
    request: FundsTransferRequest,
    transactionDate: String,
    isSuccessful: Boolean = false,
    reason: String? = null,
    responseCode: String? = null,
    preferences : SharedPreferences
) = printJob {
    val beneficiary =
        "${request.beneficiaryAccountName} ${request.beneficiaryAccountNumber.mask(4, 2)}"

    if(context.localStorage.institutionLogo != null){
        val institutionLogo : Bitmap = retrieveBitMap("INSTITUTION_LOGO_BITMAP", preferences, true)
        logoUrl(institutionLogo)
    } else {
        logo()
    }

    text(
        text = context.localStorage.institutionName.toString(),
        align = Alignment.MIDDLE,
        fontSize = 35,
    )
    text(
        text = "Funds Transfer",
        align = Alignment.MIDDLE,
        fontSize = 35,
    )
    text(
        """
        |Agent Code: ${context.localStorage.agent?.agentCode}
        |Agent Phone: ${request.agentPhoneNumber}
        |Agent Address: ${context.localStorage.agentCurrentAddress}
        |-----------------------------------------
        |Amount NGN${request.amountInNaira}
        |Beneficiary: $beneficiary
        |Beneficiary Bank : ${request.beneficiaryBankName}
        |Transaction Date: $transactionDate
        |Narration: ${request.narration}
        |RRN: ${request.deviceNumber}${request.retrievalReferenceNumber}""".trimMargin()
    )
    transactionStatus(
        context = context,
        isSuccessful = isSuccessful,
        responseCode = responseCode ?: if (isSuccessful) "00" else "06",
        reason = reason,
    )
    footer(context)
}

fun newAccountReceipt(
    context: Context,
    bvn: String? = null,
    accountNumber: String? = "",
    uniqueReferenceID: String? = null,
    accountName: String? = null,
    isSuccessful: Boolean = false,
    reason: String? = null,
    responseCode: String? = null,
    preferences: SharedPreferences
) = printJob {
    val isWalletAccount = bvn.isNullOrEmpty()
    val title = if (isWalletAccount) "New Wallet" else "New Account"
    val agent = context.localStorage.agent

    if(context.localStorage.institutionLogo != null){
        val institutionLogo : Bitmap = retrieveBitMap("INSTITUTION_LOGO_BITMAP", preferences, true)
        logoUrl(institutionLogo)
    } else {
        logo()
    }
    text(
        text = context.localStorage.institutionName.toString(),
        align = Alignment.MIDDLE,
        fontSize = 35,
    )
    text(
        title,
        align = Alignment.MIDDLE,
        fontSize = 35,
    )
    text(
        """
        |Agent Code: ${agent?.agentCode}
        |Agent Phone: ${agent?.phoneNumber}
        |Agent Address: ${context.localStorage.agentCurrentAddress}
        |--------------------------
        |Account Name: $accountName
        |Account Number: ${accountNumber.mask(4, 2)}
        |Account Type: ${if (isWalletAccount) "Wallet Account" else "Savings Account"}
        |
        |Creation Date: ${Instant.now().toString("dd-MM-yyyy hh:mm")}
        |RRN: $uniqueReferenceID""".trimMargin()
    )
    transactionStatus(
        context = context,
        isSuccessful = isSuccessful,
        responseCode = responseCode ?: if (isSuccessful) "00" else "06",
        reason = reason,
    )
    footer(context)
}

fun PrintJobScope.footer(context: Context) {
    text(
        text = "-----------------------------", align = Alignment.MIDDLE,
        fontSize = 15,
    )
    text(
        text = "${context.getString(R.string.app_name)} " +
                "v${BuildConfig.VERSION_NAME}. " +
                "Powered by ${context.getString(R.string.institution_name)}",
        align = Alignment.MIDDLE,
        fontSize = 15,
    )
    text(
        text = context.getString(R.string.institution_website),
        align = Alignment.MIDDLE,
        walkPaperAfterPrint = 10,
        fontSize = 15,
    )
}