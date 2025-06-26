package com.cluster.pos.printer

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.util.Log
import com.cluster.core.data.api.AppConfig
import com.cluster.core.data.model.CardTransferReportRequest
import com.cluster.core.data.model.GoKollectCTReportRequest
import com.cluster.core.data.prefs.LocalStorage.Companion.CARD_WITHDRAWAL
import com.cluster.core.data.prefs.LocalStorage.Companion.USER_TYPE
import com.cluster.core.util.delegates.retrieveBitMap
import com.cluster.core.util.delegates.retrieveHashMap
import com.cluster.core.util.delegates.toUserTypeName
import com.cluster.core.util.format
import com.cluster.core.util.localStorage
import com.cluster.core.util.toCurrencyFormat
import com.cluster.pos.R
import com.cluster.pos.card.isoResponseMessage
import com.cluster.pos.extension.*
import com.cluster.pos.models.FinancialTransaction
import com.cluster.pos.models.PosTransaction
import com.cluster.pos.util.CurrencyFormatter
import org.jpos.iso.ISOMsg
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject


/**
 * Created by Emmanuel Nosakhare <enosakhare@appzonegroup.com> on 6/20/2019.
 * Appzone Ltd
 */
class Receipt(val context: Context, val transaction: FinancialTransaction) :
    PrintJob, KoinComponent {
    private val backendConfig by inject<AppConfig>()
    var isCustomerCopy = true
    var isReprint = false

    var merchantDetails = transaction.isoMsg.cardAcceptorNameLocation43
    var merchantId = transaction.isoMsg.cardAcceptorIdCode42
    var terminalId = transaction.isoMsg.terminalId41
    var cardExp = transaction.isoMsg.cardExpirationDate14?.run {
        "${substring(2, 4)}/${substring(0, 2)}"
    }
    var stan = transaction.isoMsg.stan11
    var rrn = transaction.isoMsg.retrievalReferenceNumber37
    var cardType = transaction.cardType
    var aid = ""
    private val successful by lazy { transaction.isoMsg.responseCode39 == "00" }
    val message = when (transaction.isoMsg.responseCode39) {
        "00" -> {
            "TRANSACTION APPROVED"
        }
        null, "TE", "XX", "68" -> {
            "TRANSACTION PENDING"
        }
        else -> {
            "TRANSACTION DECLINED"
        }
    }
    private val cardHolder = transaction.cardHolder
    val amount by lazy {
        if (transaction.type == "BALANCE INQUIRY") CurrencyFormatter.format(transaction.isoMsg.additionalAmount)
        else CurrencyFormatter.format(transaction.isoMsg.transactionAmount4)
    }
    private val preferences by lazy { context.getSharedPreferences("JSON_STORAGE", 0) }

    override val nodes: List<PrintNode>
        get() {
            val imageNode = if(context.localStorage.institutionLogo != null){
                val institutionLogo : Bitmap = retrieveBitMap("INSTITUTION_LOGO_BITMAP", preferences, true)
                LogoNodeBitmap(institutionLogo)
            } else {
                LogoNode()
            }

            val retrievedFeatureCodeAndUserType = retrieveHashMap(pref = preferences, prefKey = USER_TYPE)
            var transactionType = transaction.type
            if(transactionType == "PURCHASE") {
                if(retrievedFeatureCodeAndUserType.containsKey(CARD_WITHDRAWAL)) {
                    val userType = retrievedFeatureCodeAndUserType[CARD_WITHDRAWAL]
                    transactionType = userType.toUserTypeName()
                }
            }
            val nodes = arrayListOf<PrintNode>(imageNode)

            if (isReprint) nodes.add(
                TextNode("***REPRINT***").apply {
                    align = Alignment.MIDDLE
                })

            nodes.add(
                TextNode(if (isCustomerCopy) "***CUSTOMER COPY***" else "***MERCHANT COPY***")
                    .apply {
                        align = Alignment.MIDDLE
                    })

            nodes.add(
                TextNode(
                    """$merchantDetails
Merchant Id: $merchantId
Agent Name: ${context.localStorage.agent?.agentName}
Agent Code: ${context.localStorage.agent?.agentCode}
TID: $terminalId

${transaction.createdAt.format("dd/MM/yyyy hh:mm a", "+0100")}

$cardType
Card: ${transaction.pan}
STAN: $stan
PAN Seq No: 01
Cardholder: $cardHolder
EXP:$cardExp
Acquirer: ${context.getString(R.string.pos_acquirer)}
PTSP:${context.getString(R.string.ptsp_name)}
Verification Mode: PIN"""
                )
            )

            nodes.add(TextNode(transactionType).apply {
                align = Alignment.MIDDLE
                wordFont = 25
            })

            nodes.add(
                TextNode(
                    """AMOUNT: $amount
RRN: $rrn"""
                )
            )

            nodes.add(
                TextNode(message)
                    .apply {
                        align = Alignment.MIDDLE
                        wordFont = 25
                    })

            if (!successful) nodes.add(
                TextNode(
                    transaction.isoMsg.responseMessage
                ).apply {
                    align = Alignment.MIDDLE
                })

            nodes.add(
                TextNode("-----------------------------").apply {
                    align = Alignment.MIDDLE
                    wordFont = 15
                })

            nodes.add(TextNode(
                "${context.getString(R.string.app_name)} v${backendConfig.versionName}. Powered by ${
                    context.getString(
                        R.string.institution_name
                    )
                }"
            ).apply {
                align = Alignment.MIDDLE
                wordFont = 15
            })

            nodes.add(
                TextNode(
                    context.getString(R.string.institution_website),
                    align = Alignment.MIDDLE,
                    walkPaperAfterPrint = 10,
                    wordFont = 15,
                )
            )

            return nodes
        }
}

fun posReceipt(
    context: Context,
    posTransaction: PosTransaction,
    isCustomerCopy: Boolean = false,
    isReprint: Boolean = false,
    preferences: SharedPreferences
) = printJob {

    if(context.localStorage.institutionLogo != null){
        val institutionLogo : Bitmap = retrieveBitMap("INSTITUTION_LOGO_BITMAP", preferences, true)
        logoUrl(institutionLogo)
    } else {
        logo()
    }

    val retrievedFeatureCodeAndUserType = retrieveHashMap(pref = preferences, prefKey = USER_TYPE)

    var transactionType = posTransaction.transactionType

    if(transactionType == "PURCHASE") {
        if(retrievedFeatureCodeAndUserType.containsKey(CARD_WITHDRAWAL)) {
            val userType = retrievedFeatureCodeAndUserType[CARD_WITHDRAWAL]
            transactionType = userType.toUserTypeName()
        }
    }

    if (isReprint) {
        text(
            text = "***REPRINT***",
            align = Alignment.MIDDLE,
        )
    }
    text(
        text = if (isCustomerCopy) "***CUSTOMER COPY***" else "***MERCHANT COPY***",
        align = Alignment.MIDDLE,
    )
    text(
        text = context.localStorage.institutionName.toString(),
        align = Alignment.MIDDLE,
        fontSize = 35
    )
    text(
        """${posTransaction.merchantDetails}
            |Merchant Id: ${posTransaction.merchantId}
            |Agent Name: ${posTransaction.agentName}
            |Agent Code: ${posTransaction.agentCode}
            |Agent Address: ${context.localStorage.agentCurrentAddress}
            |TID: ${posTransaction.terminalId}
            |
            |${posTransaction.dateTime?.format("dd/MM/yyyy hh:mm a", "+0100")}
            |
            |${posTransaction.cardType}
            |Card: ${posTransaction.pan}
            |STAN: ${posTransaction.stan}
            |PAN Seq No: 01
            |Cardholder: ${posTransaction.cardHolder}
            |EXP:${posTransaction.expiryDate}
            |Acquirer: ${posTransaction.bankName}
            |PTSP:${posTransaction.ptsp}
            |Verification Mode: PIN""".trimMargin(),
        fontSize = 20
    )
    text(
        text = transactionType.orEmpty(),
        align = Alignment.MIDDLE,
        fontSize = 25,
    )
    text(
        text = """AMOUNT: ${posTransaction.amount}
            |RRN: ${posTransaction.retrievalReferenceNumber}""".trimMargin(),
        fontSize = 25,
        isBold = true
    )
    val isSuccessful = posTransaction.responseCode == "00"

    val message = when (posTransaction.responseCode) {
        "00" -> {
            "TRANSACTION APPROVED"
        }
        null, "TE", "XX", "68" -> {
            "TRANSACTION PENDING"
        }
        else -> {
            "TRANSACTION DECLINED"
        }
    }
    text(
        text = message,
        align = Alignment.MIDDLE,
        fontSize = 25,
    )
    if (!isSuccessful) {
        text(
            text = isoResponseMessage(posTransaction.responseCode),
            align = Alignment.MIDDLE,
        )
    }
    text(
        text = "-----------------------------",
        align = Alignment.MIDDLE,
        fontSize = 15,
    )
    text(
        text = "${posTransaction.appName}. Powered by ${posTransaction.bankName}",
        align = Alignment.MIDDLE,
        fontSize = 15,
    )
    text(
        text = posTransaction.website!!,
        align = Alignment.MIDDLE,
        walkPaperAfterPrint = 10,
        fontSize = 15,
    )
}

fun posCTReceipt(
    context: Context,
    posTransaction: PosTransaction,
    isCustomerCopy: Boolean = false,
    isReprint: Boolean = false,
    bankName: String,
    cardTransferReportRequest: CardTransferReportRequest,
    preferences: SharedPreferences
) = printJob {

    if(context.localStorage.institutionLogo != null){
        val institutionLogo : Bitmap = retrieveBitMap("INSTITUTION_LOGO_BITMAP", preferences, true)
        logoUrl(institutionLogo)
    } else {
        logo()
    }

    if (isReprint) {
        text(
            text = "***REPRINT***",
            align = Alignment.MIDDLE,
        )
    }
    text(
        text = if (isCustomerCopy) "***CUSTOMER COPY***" else "***MERCHANT COPY***",
        align = Alignment.MIDDLE,
    )
    text(
        text = context.localStorage.institutionName.toString(),
        align = Alignment.MIDDLE,
        fontSize = 35
    )
    text(
        text = "CARD TRANSFER",
        align = Alignment.MIDDLE,
        fontSize = 30,
    )
    text(
        """${posTransaction.merchantDetails}
            |Merchant Id: ${posTransaction.merchantId}
            |Agent Name: ${posTransaction.agentName}
            |Agent Code: ${posTransaction.agentCode}
            |Agent Address: ${context.localStorage.agentCurrentAddress}
            |TID: ${posTransaction.terminalId}
            |
            |${posTransaction.dateTime?.format("dd/MM/yyyy hh:mm a", "+0100")}
            |
            |${posTransaction.cardType}
            |Card: ${posTransaction.pan}
            |STAN: ${posTransaction.stan}
            |PAN Seq No: 01
            |Cardholder: ${posTransaction.cardHolder}
            |EXP:${posTransaction.expiryDate}
            |Acquirer: ${posTransaction.bankName}
            |PTSP:${posTransaction.ptsp}
            |Verification Mode: PIN
            |
            |Beneficiary Name: ${cardTransferReportRequest.beneficiaryName}
            |Bank: $bankName
            |Beneficiary Account Number: ${cardTransferReportRequest.beneficiaryAccountNumber}
            |Narration: ${cardTransferReportRequest.narration}""".trimMargin(),
        fontSize = 20
    )

    text(
        text = """TRANSFER AMOUNT: ${cardTransferReportRequest.transferAmount?.toDouble()?.toCurrencyFormat()}
            |RRN: ${posTransaction.retrievalReferenceNumber}""".trimMargin(),
        fontSize = 25,
        isBold = true
    )

    text(
        text = """TOTAL AMOUNT: ${posTransaction.amount}""".trimMargin(),
        fontSize = 25,
        isBold = true
    )

    val isSuccessful = posTransaction.responseCode == "00"
    val message = when (posTransaction.responseCode) {
        "00" -> {
            "TRANSACTION APPROVED"
        }
        null, "TE", "XX", "68" -> {
            "TRANSACTION PENDING"
        }
        else -> {
            "TRANSACTION DECLINED"
        }
    }
    text(
        text = message,
        align = Alignment.MIDDLE,
        fontSize = 25,
    )
    if (!isSuccessful) {
        text(
            text = isoResponseMessage(posTransaction.responseCode),
            align = Alignment.MIDDLE,
        )
    }
    text(
        text = "-----------------------------",
        align = Alignment.MIDDLE,
        fontSize = 15,
    )
    text(
        text = "${posTransaction.appName}. Powered by ${posTransaction.bankName}",
        align = Alignment.MIDDLE,
        fontSize = 15,
    )
    text(
        text = posTransaction.website!!,
        align = Alignment.MIDDLE,
        walkPaperAfterPrint = 10,
        fontSize = 15,
    )
}

fun goKollectCTReceipt(
    context: Context,
    posTransaction: PosTransaction,
    isCustomerCopy: Boolean = false,
    isReprint: Boolean = false,
    goKollectCTReportRequest: GoKollectCTReportRequest,
    preferences: SharedPreferences
) = printJob {

    if(context.localStorage.institutionLogo != null){
        val institutionLogo : Bitmap = retrieveBitMap("INSTITUTION_LOGO_BITMAP", preferences, true)
        logoUrl(institutionLogo)
    } else {
        logo()
    }

    if (isReprint) {
        text(
            text = "***REPRINT***",
            align = Alignment.MIDDLE,
        )
    }
    text(
        text = if (isCustomerCopy) "***CUSTOMER COPY***" else "***MERCHANT COPY***",
        align = Alignment.MIDDLE,
    )
    text(
        text = context.localStorage.institutionName.toString(),
        align = Alignment.MIDDLE,
        fontSize = 35
    )
    text(
        text = "GOKOLLECT PAYMENT",
        align = Alignment.MIDDLE,
        fontSize = 30,
    )
    text(
        """${posTransaction.merchantDetails}
            |Merchant Id: ${posTransaction.merchantId}
            |Agent Name: ${posTransaction.agentName}
            |Agent Code: ${posTransaction.agentCode}
            |Agent Address: ${context.localStorage.agentCurrentAddress}
            |TID: ${posTransaction.terminalId}
            |
            |${posTransaction.dateTime?.format("dd/MM/yyyy hh:mm a", "+0100")}
            |
            |${posTransaction.cardType}
            |Card: ${posTransaction.pan}
            |STAN: ${posTransaction.stan}
            |PAN Seq No: 01
            |Cardholder: ${posTransaction.cardHolder}
            |EXP:${posTransaction.expiryDate}
            |Acquirer: ${posTransaction.bankName}
            |PTSP:${posTransaction.ptsp}
            |Verification Mode: PIN
            |
            |Customer Name: ${goKollectCTReportRequest.customerName}
            |Service Type: ${goKollectCTReportRequest.serviceType}
            |Description: ${goKollectCTReportRequest.description}""".trimMargin(),
        fontSize = 20
    )

    text(
        text = """TRANSFER AMOUNT: ${goKollectCTReportRequest.transferAmount?.toDouble()?.toCurrencyFormat()}
            |RRN: ${posTransaction.retrievalReferenceNumber}""".trimMargin(),
        fontSize = 25,
        isBold = true
    )

    text(
        text = """TOTAL AMOUNT: ${posTransaction.amount}""".trimMargin(),
        fontSize = 25,
        isBold = true
    )

    val isSuccessful = posTransaction.responseCode == "00"
    val message = when (posTransaction.responseCode) {
        "00" -> {
            "TRANSACTION APPROVED"
        }
        null, "TE", "XX", "68" -> {
            "TRANSACTION PENDING"
        }
        else -> {
            "TRANSACTION DECLINED"
        }
    }
    text(
        text = message,
        align = Alignment.MIDDLE,
        fontSize = 25,
    )
    if (!isSuccessful) {
        text(
            text = isoResponseMessage(posTransaction.responseCode),
            align = Alignment.MIDDLE,
        )
    }
    text(
        text = "-----------------------------",
        align = Alignment.MIDDLE,
        fontSize = 15,
    )
    text(
        text = "${posTransaction.appName}. Powered by ${posTransaction.bankName}",
        align = Alignment.MIDDLE,
        fontSize = 15,
    )
    text(
        text = posTransaction.website!!,
        align = Alignment.MIDDLE,
        walkPaperAfterPrint = 10,
        fontSize = 15,
    )
}

inline val ISOMsg.additionalAmount: String
    get() = try {
        additionalAmounts54?.substring(8, 20) ?: "0"
    } catch (ex: Exception) {
        "0"
    }