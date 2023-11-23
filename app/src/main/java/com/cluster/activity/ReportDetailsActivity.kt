package com.cluster.activity

import android.content.Intent
import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.widget.ImageView
import android.widget.TextView
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import com.cluster.R
import com.cluster.core.data.api.CollectionsService
import com.cluster.core.data.api.retrofitService
import com.cluster.core.data.model.AccountInfo
import com.cluster.core.data.model.CardTransferReportResponse
import com.cluster.core.data.model.PWTTransactionReportResponse
import com.cluster.core.data.model.PayBillRequest
import com.cluster.core.data.model.PayBillResponse
import com.cluster.core.data.model.PosTransactionReport
import com.cluster.core.data.model.TransactionReport
import com.cluster.core.data.request.CardTransferReceipt
import com.cluster.core.data.request.CollectionReportRequest
import com.cluster.core.data.request.CrossBankRequest
import com.cluster.core.data.request.DepositRequest
import com.cluster.core.data.request.FundsTransferRequest
import com.cluster.core.data.request.POSCashoutRequest
import com.cluster.core.data.request.PWTReceiptRequest
import com.cluster.core.data.request.WithdrawalRequest
import com.cluster.core.type.TransactionStatus
import com.cluster.core.type.TransactionType
import com.cluster.core.ui.CreditClubActivity
import com.cluster.core.util.CREDIT_CLUB_DATE_PATTERN
import com.cluster.core.util.safeRunIO
import com.cluster.core.util.toInstant
import com.cluster.pos.printer.PosPrinter
import com.cluster.receipt.billsPaymentReceipt
import com.cluster.receipt.cardTransferReportReceipt
import com.cluster.receipt.collectionReportReceipt
import com.cluster.receipt.crossBankTokenReceipt
import com.cluster.receipt.depositReceipt
import com.cluster.receipt.fundsTransferReceipt
import com.cluster.receipt.payWithTransferReceipt
import com.cluster.receipt.posCashoutReceipt
import com.cluster.receipt.withdrawalReceipt
import com.cluster.receiptDetails.POSCashOutReport
import com.cluster.receiptDetails.accountOpeningReport
import com.cluster.receiptDetails.airtimeAndBillsPayment
import com.cluster.receiptDetails.cardTransferReport
import com.cluster.receiptDetails.cashInReport
import com.cluster.receiptDetails.commBankTransferReport
import com.cluster.receiptDetails.localFundsTransferReport
import com.cluster.receiptDetails.printButton
import com.cluster.receiptDetails.shareButton
import com.cluster.receiptDetails.tokenWithdrawalReport
import com.cluster.receiptDetails.transferReport
import com.cluster.ui.dataBinding
import kotlinx.coroutines.launch
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import org.koin.android.ext.android.inject
import org.koin.core.parameter.parametersOf

class ReportDetailsActivity : CreditClubActivity(R.layout.activity_report_details) {
    private val posPrinter: PosPrinter by inject { parametersOf(this, dialogProvider) }
    private var selectedTransactionStatus : String? = ""
    private var transactionType: String? = ""
    private val preferences by lazy { getSharedPreferences("JSON_STORAGE", 0) }
    private val collectionsService: CollectionsService by retrofitService()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val reportType = findViewById<TextView>(R.id.reportTypeContentTv)
        val refreshButton = findViewById<ImageView>(R.id.refreshButton)
        val home = findViewById<ImageView>(R.id.home)

        refreshButton.setOnClickListener{

        }
       home.setOnClickListener {
            onBackPressed()
        }

        val composeView1 = findViewById<ComposeView>(R.id.composeContainer)

        val intent: Intent = intent
        transactionType= intent.getStringExtra("transactionType")
        reportType.text = transactionType

        val reportItemJson: String? = intent.getStringExtra("report_item")
        selectedTransactionStatus = intent.getStringExtra("transactionStatus")

        composeView1.setContent {
            when(transactionType){
                TransactionType.PayWithTransfer.label -> {
                    val reportItem = reportItemJson?.let {
                        Json.decodeFromString<PWTTransactionReportResponse.PayWithTransferReport>(it)
                    }
                    transferReport(sender = reportItem?.customerName ?: "",
                        amount = reportItem?.amountReceived.toString() ?: "",
                        accNum = reportItem?.virtualAccountNumber ?: "",
                        bank = reportItem?.customerBankName ?: "",
                        date = reportItem?.date?.replace("T", " ") ?: "",
                        tranRef = reportItem?.rrn ?: ""
                    , print = {
                            mainScope.launch {
                                printPayWithTransferReceipt(reportItem!!)
                            }
                        }, share ={
                            val exportIntent = Intent(Intent.ACTION_SEND)
                            exportIntent.type = "text/plain"
                            exportIntent.apply {
                                putExtra(Intent.EXTRA_TITLE, "Pay With Transfer Receipt")
                                putExtra("Sender", reportItem?.customerName ?: "")
                                putExtra("Amount", reportItem?.amountReceived.toString() ?: "")
                                putExtra("Bank", reportItem?.customerBankName ?: "")
                                putExtra("Date", reportItem?.date?.replace("T", " ") ?: "")
                                putExtra("Transaction Reference", reportItem?.rrn ?: "")
                            }
                            startActivity(Intent.createChooser(exportIntent, "Send Receipt"))
                        })
                }
                TransactionType.LocalFundsTransfer.label -> {
                    val reportItem = reportItemJson?.let {
                        Json.decodeFromString<TransactionReport.ReportItem>(it)
                    }
                    localFundsTransferReport(
                        beneficiaryAcctNum = reportItem?.to ?: "",
                        agentAcctNum = reportItem?.from ?: "",
                        amount = reportItem?.amount.toString() ?: "",
                        date = reportItem?.date?.replace("T", " ") ?: "",
                        tranRef = reportItem?.uniqueReference ?: "",
                        print = {
                            mainScope.launch {
                                printReceipt(reportItem!!, TransactionType.LocalFundsTransfer)
                            }
                        },
                        share = {
                            mainScope.launch {
                                val exportIntent = Intent(Intent.ACTION_SEND)
                                exportIntent.type = "text/plain"
                                val receiptContent = """
                                    Funds Transfer Receipt
                            
                                    Beneficiary Account Number: ${reportItem?.to ?: ""}
                                    Agent Account Number: ${reportItem?.from ?: ""}
                                    Amount: ${reportItem?.amount ?: ""}
                                    Date: ${reportItem?.date?.replace("T", " ") ?: ""}
                                    Transaction Reference: ${reportItem?.uniqueReference ?: ""}
                                """.trimIndent()

                                exportIntent.putExtra(Intent.EXTRA_TEXT, receiptContent)
                                startActivity(Intent.createChooser(exportIntent, "Send Receipt"))
                            }
                        }
                    )
                }
                TransactionType.CashIn.label -> {
                    val reportItem = reportItemJson?.let {
                        Json.decodeFromString<TransactionReport.ReportItem>(it)
                    }
                    cashInReport(custName = reportItem?.customerName ?: "",
                        phoneNum = reportItem?.customerPhone ?: "",
                        acctNum = reportItem?.to ?: "", amount = reportItem?.amount.toString() ?: "",
                        date = reportItem?.date?.replace("T", " ") ?: "",
                        tranRef = reportItem?.uniqueReference ?: "",
                        print = {
                            mainScope.launch {
                                printReceipt(reportItem!!, TransactionType.CashIn)
                            }
                        },
                        share = {
                      mainScope.launch {
                            val exportIntent = Intent(Intent.ACTION_SEND)
                            exportIntent.type = "text/plain"

                            val receiptContent = """
                                Cash In Receipt
                        
                                Customer Name: ${reportItem?.customerName ?: ""}
                                Phone Number: ${reportItem?.customerPhone ?: ""}
                                Account Number: ${reportItem?.from ?: ""}
                                Amount: ${reportItem?.amount ?: ""}
                                Date: ${reportItem?.date?.replace("T", " ") ?: ""}
                                Transaction Reference: ${reportItem?.uniqueReference ?: ""}
                            """.trimIndent()

                            exportIntent.putExtra(Intent.EXTRA_TEXT, receiptContent)
                            startActivity(Intent.createChooser(exportIntent, "Send Receipt"))
                        }

                        }
                    )
                }
                TransactionType.CardTransfer.label -> {
                    val reportItem = reportItemJson?.let {
                        Json.decodeFromString<CardTransferReportResponse.CardTransferReport>(it)
                    }
                    cardTransferReport(
                        name = reportItem?.beneficiaryName ?: "",
                        accNum = reportItem?.beneficiaryAccount ?: "",
                        bank = reportItem?.beneficiaryBank ?: "",
                        amountWithdrawn = reportItem?.withdrawalAmount.toString() ?: "",
                        amountSent = reportItem?.transferAmount.toString() ?: "",
                        tranRef = reportItem?.transactionReference ?: "",
                        print = {
                            mainScope.launch {
                                printCardTransferReceipt(reportItem!!)
                            }
                        },
                        share = {
                            mainScope.launch {
                                val exportIntent = Intent(Intent.ACTION_SEND)
                                exportIntent.type = "text/plain"

                                val receiptContent = """
                                    Card Transfer Receipt
                            
                                    Name: ${reportItem?.beneficiaryName ?: ""}
                                    Account Number: ${reportItem?.beneficiaryAccount ?: ""}
                                    Bank: ${reportItem?.beneficiaryBank ?: ""}
                                    Withdrawal Amount: ${reportItem?.withdrawalAmount ?: ""}
                                    Transfer Amount: ${reportItem?.transferAmount ?: ""}
                                    Date: ${reportItem?.date ?: ""}
                                    Transaction Reference: ${reportItem?.transactionReference ?: ""}
                                """.trimIndent()

                                exportIntent.putExtra(Intent.EXTRA_TEXT, receiptContent)
                                startActivity(Intent.createChooser(exportIntent, "Send Receipt"))
                            }

                        }
                    )
                }
                TransactionType.FundsTransferCommercialBank.label -> {
                    val reportItem = reportItemJson?.let {
                        Json.decodeFromString<TransactionReport.ReportItem>(it)
                    }
                    commBankTransferReport(
                        acctNum = reportItem?.to ?: "",
                        amount = reportItem?.amount.toString() ?: "",
                        phoneNum = reportItem?.customerPhone ?: "",
                        date = reportItem?.date?.replace("T", " ") ?: "",
                        tranRef = reportItem?.uniqueReference ?: "",
                        print = {
                            mainScope.launch {
                                printReceipt(reportItem!!, TransactionType.FundsTransferCommercialBank)
                            }
                        }) {
                        mainScope.launch {
                            val exportIntent = Intent(Intent.ACTION_SEND)
                            exportIntent.type = "text/plain"

                            val receiptContent = """
                            Funds Transfer Receipt
                        
                            Account Number: ${reportItem?.to ?: ""}
                            Phone Number: ${reportItem?.customerPhone ?: ""}
                            Amount: ${reportItem?.amount ?: ""}
                            Date: ${reportItem?.date?.replace("T", " ") ?: ""}
                            Transaction Reference: ${reportItem?.uniqueReference ?: ""}
                        """.trimIndent()

                            exportIntent.putExtra(Intent.EXTRA_TEXT, receiptContent)
                            startActivity(Intent.createChooser(exportIntent, "Send Receipt"))
                        }

                    }
                }
                TransactionType.CashOut.label -> {
                    val reportItem = reportItemJson?.let {
                        Json.decodeFromString<TransactionReport.ReportItem>(it)
                    }
                    tokenWithdrawalReport(
                        name = reportItem?.customerName ?: "",
                        phoneNum = reportItem?.customerPhone ?: "",
                        acctNum = reportItem?.from ?: "",
                        amount = reportItem?.amount.toString() ?: "",
                        date = reportItem?.date?.replace("T", " ") ?: "",
                        tranRef = reportItem?.uniqueReference ?: "",
                        print = {
                            mainScope.launch {
                                printReceipt(reportItem!!, TransactionType.CrossBankTokenWithdrawal)
                            }
                        }) {
                        mainScope.launch {
                            val exportIntent = Intent(Intent.ACTION_SEND)
                            exportIntent.type = "text/plain"

                            val receiptContent = """
                                    Token Withdrawal Receipt
                            
                                    Name: ${reportItem?.customerName ?: ""}
                                    Phone Number: ${reportItem?.customerPhone ?: ""}
                                    Account Number: ${reportItem?.from ?: ""}
                                    Amount: ${reportItem?.amount ?: ""}
                                    Date: ${reportItem?.date?.replace("T", " ") ?: ""}
                                    Transaction Reference: ${reportItem?.uniqueReference ?: ""}
                                """.trimIndent()

                            exportIntent.putExtra(Intent.EXTRA_TEXT, receiptContent)
                            startActivity(Intent.createChooser(exportIntent, "Send Receipt"))
                        }

                    }
                }
                TransactionType.POSCashOut.label -> {
                    val reportItem = reportItemJson?.let {
                        Json.decodeFromString<PosTransactionReport.Report>(it)
                    }
                    POSCashOutReport(
                        terminalID = reportItem?.id.toString() ?: "",
                        tranAmount = reportItem?.transactionAmount.toString() ?: "",
                        amtSettled = reportItem?.amountCreditedToAgent.toString() ?: "",
                        dateSettled = reportItem?.settlementDate?.toInstant(CREDIT_CLUB_DATE_PATTERN).toString().replace("T"," ") ?: "",
                        transactionDate = reportItem?.transactionDateTime?.toInstant(CREDIT_CLUB_DATE_PATTERN).toString().replace("T"," ") ?: "",
                        tranRef = reportItem?.retrievalReferenceNumber ?: "",
                        print = {
                            mainScope.launch {
                                printPosCashoutReceipt(reportItem!!, TransactionType.POSCashOut)
                            }
                        }) {
                        val exportIntent = Intent(Intent.ACTION_SEND)
                        exportIntent.type = "text/plain"

                        val receiptContent = """
                            POS Cash Out Receipt
                        
                            Terminal ID: ${reportItem?.id ?: ""}
                            Transaction Amount: ${reportItem?.transactionAmount ?: ""}
                            Amount Settled: ${reportItem?.amountCreditedToAgent ?: ""}
                            Date Settled: ${reportItem?.settlementDate?.replace("T", " ") ?: ""}
                            Transaction Date: ${reportItem?.transactionDateTime?.replace("T", " ") ?: ""}
                            Transaction Reference: ${reportItem?.retrievalReferenceNumber ?: ""}
                        """.trimIndent()

                        exportIntent.putExtra(Intent.EXTRA_TEXT, receiptContent)
                        startActivity(Intent.createChooser(exportIntent, "Send Receipt"))
                    }
                }
                TransactionType.Registration.label -> {
                    val reportItem = reportItemJson?.let {
                        Json.decodeFromString<TransactionReport.ReportItem>(it)
                    }
                    accountOpeningReport(name = reportItem?.customerName ?: "",
                        phoneNum = reportItem?.customerPhone ?: "",
                        date = reportItem?.date?.replace("T", " ") ?: "",
                        tranRef = reportItem?.uniqueReference ?: "",
//                        print = {
//                            mainScope.launch {
//                                printReceipt(reportItem!!, TransactionType.Registration) }
//                            dialogProvider.showError("Registration Receipt ")
//                        }
                    ) {
                        val exportIntent = Intent(Intent.ACTION_SEND)
                        exportIntent.type = "text/plain"

                        val receiptContent = """
                                Registration Receipt
                            
                                Name: ${reportItem?.customerName ?: ""}
                                Phone Number: ${reportItem?.customerPhone ?: ""}
                                Date: ${reportItem?.date?.replace("T", " ") ?: ""}
                                Transaction Reference: ${reportItem?.uniqueReference ?: ""}
                            """.trimIndent()

                        exportIntent.putExtra(Intent.EXTRA_TEXT, receiptContent)
                        startActivity(Intent.createChooser(exportIntent, "Send Receipt"))

                    }
                }
                TransactionType.Recharge.label -> {
                    val reportItem = reportItemJson?.let {
                        Json.decodeFromString<TransactionReport.ReportItem>(it)
                    }
                    airtimeAndBillsPayment(
                        custName = reportItem?.customerName ?: "",
                        phoneNum = reportItem?.customerPhone ?: "",
                        agentAcctNum = reportItem?.to ?: "",
                        product = reportItem?.productName ?: "",
                        amount = reportItem?.amount.toString() ?: "",
                        date = reportItem?.date?.replace("T", " ") ?: "",
                        tranRef = reportItem?.uniqueReference ?: "",
                        print = {
                            mainScope.launch {
                                printReceipt(reportItem!!, TransactionType.BillsPayment)
                            }
                        }) {
                        val exportIntent = Intent(Intent.ACTION_SEND)
                        exportIntent.type = "text/plain"

                        val receiptContent = """
                            Token Withdrawal Receipt
                        
                            Customer Name: ${reportItem?.customerName ?: ""}
                            Phone Number: ${reportItem?.customerPhone ?: ""}
                            Agent Account Number: ${reportItem?.to ?: ""}
                            Product: ${reportItem?.productName ?: ""}
                            Amount: ${reportItem?.amount.toString() ?: ""}
                            Date: ${reportItem?.date?.replace("T", " ") ?: ""}
                            Transaction Reference: ${reportItem?.uniqueReference ?: ""}
                        """.trimIndent()

                        exportIntent.putExtra(Intent.EXTRA_TEXT, receiptContent)
                        startActivity(Intent.createChooser(exportIntent, "Send Receipt"))

                    }
                }
                TransactionType.BillsPayment.label -> {
                    val reportItem = reportItemJson?.let {
                        Json.decodeFromString<TransactionReport.ReportItem>(it)
                    }
                    airtimeAndBillsPayment(
                        custName = reportItem?.customerName ?: "",
                        phoneNum = reportItem?.customerPhone ?: "",
                        agentAcctNum = reportItem?.to ?: "",
                        product = reportItem?.productName ?: "",
                        amount = reportItem?.amount.toString() ?: "",
                        date = reportItem?.date?.replace("T", " ") ?: "",
                        tranRef = reportItem?.uniqueReference ?: "",
                        print = {
                            mainScope.launch {
                                printReceipt(reportItem!!, TransactionType.BillsPayment)
                            }
                        }) {
                        val exportIntent = Intent(Intent.ACTION_SEND)
                        exportIntent.type = "text/plain"

                        val receiptContent = """
                                Bills Payment Receipt
                            
                                Customer Name: ${reportItem?.customerName ?: ""}
                                Phone Number: ${reportItem?.customerPhone ?: ""}
                                Agent Account Number: ${reportItem?.to ?: ""}
                                Product: ${reportItem?.productName ?: ""}
                                Amount: ${reportItem?.amount ?: ""}
                                Date: ${reportItem?.date?.replace("T", " ") ?: ""}
                                Transaction Reference: ${reportItem?.uniqueReference ?: ""}
                            """.trimIndent()

                        exportIntent.putExtra(Intent.EXTRA_TEXT, receiptContent)
                        startActivity(Intent.createChooser(exportIntent, "Send Receipt"))

                    }
                }

            }
        }
    }

    private suspend fun printPayWithTransferReceipt(item: PWTTransactionReportResponse.PayWithTransferReport){
        val pwtReceiptRequest = PWTReceiptRequest(
            virtualAccountNumber = item.virtualAccountNumber,
            agentPhoneNumber = item.agentPhoneNumber,
            agentCode = item.agentCode,
            narration = item.narration,
            customerAccountName = item.customerAccountName,
            customerBankName = item.customerBankName,
            amountReceived = item.amountReceived,
            customerName = item.customerName,
            agentAccount = item.agentAccount,
            agentAccountName = item.agentAccountName,
            date = item.date,
            rrn = item.rrn,
            expectedAmount = item.expectedAmount
        )
        val responseCode =  when(selectedTransactionStatus) {
            "Successful" -> "00"
            "Failed" -> "06"
            "Pending" -> "24"
            "Not Found" -> "XX"
            else -> {
                "06"
            }
        }

        posPrinter.print(
            payWithTransferReceipt(
                context = this,
                request = pwtReceiptRequest,
                isSuccessful = selectedTransactionStatus == TransactionStatus.Successful.label,
                reason = selectedTransactionStatus,
                responseCode = responseCode,
                preferences = preferences
            )
        )
    }
    private suspend fun printCardTransferReceipt(item: CardTransferReportResponse.CardTransferReport){
        val cardTransferReceipt = CardTransferReceipt(
            transferAmount = item.transferAmount,
            withdrawalAmount = item.withdrawalAmount,
            feeAmount = item.feeAmount,
            beneficiaryName = item.beneficiaryName,
            beneficiaryAccount = item.beneficiaryAccount,
            beneficiaryBank = item.beneficiaryBank,
            transactionReference = item.transactionReference,
            stan = item.stan,
            maskedPan = item.maskedPan,
            date = item.date
        )

        val responseCode =  when(selectedTransactionStatus) {
            "Successful" -> "00"
            "Failed" -> "06"
            "Pending" -> "24"
            "Not Found" -> "XX"
            else -> {
                "06"
            }
        }
        posPrinter.print(
            cardTransferReportReceipt(
                context = this,
                request = cardTransferReceipt,
                isSuccessful = selectedTransactionStatus == TransactionStatus.Successful.label,
                reason = selectedTransactionStatus,
                responseCode = responseCode,
                preferences = preferences
            )
        )
    }
    private suspend fun printPosCashoutReceipt(item: PosTransactionReport.Report, type: TransactionType){
        when(type) {
            TransactionType.POSCashOut -> {
                val posCashoutRequest = POSCashoutRequest(
                    agentPhoneNumber = item.agentPhoneNumber,
                    agentCode = localStorage.agent?.agentCode,
                    amount = item.transactionAmount,
                    transactionReference = item.transactionReference,
                    deviceNumber = localStorage.deviceNumber,
                    maskedPan = item.maskedPan,
                    transactionStan = item.transactionStan,
                    cardType = item.cardType,
                    expiryDate = item.expiryDate,
                    retrievalReferenceNumber = item.retrievalReferenceNumber,
                    cardHolderName = item.cardHolderName,
                )
                posPrinter.print(
                    posCashoutReceipt(
                        context = this,
                        request = posCashoutRequest,
                        transactionDate = item.transactionDateTime?.toInstant(CREDIT_CLUB_DATE_PATTERN).toString().replace("T"," "),
                        settlementDate = item.settlementDate?.toInstant(CREDIT_CLUB_DATE_PATTERN).toString().replace("T", " "),
                        isSuccessful = selectedTransactionStatus == TransactionStatus.Successful.label,
                        reason = selectedTransactionStatus,
                        responseCode = item.responseCode,
                        preferences = preferences
                    )
                )
            }
            else -> {}
        }
    }
    private suspend fun printReceipt(item: TransactionReport.ReportItem, type: TransactionType) {
        when (type) {
            TransactionType.CollectionPayment -> {
                dialogProvider.showProgressBar("Loading collection reference")
                val (response, error) = safeRunIO {
                    collectionsService.verifyCollectionPayment(
                        localStorage.institutionCode,
                        item.uniqueReference,
                        null,
                        null
                    )
                }
                dialogProvider.hideProgressBar()

                if (error != null) return dialogProvider.showError(error)
                if (response == null) {
                    return dialogProvider.showError("An error occurred. Please try again later")
                }
                response.date = item.date?.toInstant(CREDIT_CLUB_DATE_PATTERN)
                val collectionReportRequest = CollectionReportRequest(
                    deviceNumber = localStorage.deviceNumber,
                    retrievalReferenceNumber = item.uniqueReference,
                    customerName = item.customerName
                )
                posPrinter
                    .print(
                        collectionReportReceipt(
                            context = this,
                            response = response,
                            request = collectionReportRequest,
                            preferences = preferences
                        )
                    )
            }
            TransactionType.FundsTransferCommercialBank,
            TransactionType.LocalFundsTransfer,
            -> {
                val fundsTransferRequest = FundsTransferRequest(
                    agentPhoneNumber = localStorage.agentPhone,
                    agentCode = localStorage.agent?.agentCode,
                    institutionCode = localStorage.institutionCode,
                    beneficiaryAccountName = item.customerName,
                    beneficiaryAccountNumber = item.to,
                    amountInNaira = item.amount ?: 0.0,
                    externalTransactionReference = item.uniqueReference,
                    retrievalReferenceNumber = item.uniqueReference,
                    deviceNumber = localStorage.deviceNumber,
                )
                val receipt = fundsTransferReceipt(
                    context = this,
                    request = fundsTransferRequest,
                    transactionDate = item.date?.replace("T", " ") ?: "",
                    isSuccessful = selectedTransactionStatus == TransactionStatus.Successful.label,
                    reason = selectedTransactionStatus,
                    preferences = preferences
                )
                posPrinter.print(receipt)
            }
            TransactionType.BillsPayment,
            TransactionType.Recharge,
            -> {
                val payBillRequest = PayBillRequest(
                    agentPhoneNumber = localStorage.agentPhone,
                    agentCode = localStorage.agent?.agentCode,
                    institutionCode = localStorage.institutionCode,
                    customerName = item.customerName,
                    customerPhone = item.customerPhone,
                    customerEmail = null,
                    amount = item.amount.toString(),
                    customerDepositSlipNumber = item.uniqueReference,
                    retrievalReferenceNumber = item.uniqueReference,
                    deviceNumber = localStorage.deviceNumber,
                    geolocation = null,
                    isRecharge = transactionType == TransactionType.Recharge.label,
                    validationCode = null,
                    agentPin = null,
                    merchantBillerIdField = null,
                    billerCategoryName = null,
                    billerCategoryID = null,
                    billItemID = null,
                    customerId = null,
                    accountNumber = null,
                    billerName = null,
                    paymentItemCode = null,
                    paymentItemName = item.productName,
                )
                val response = PayBillResponse(
                    isSuccessful = selectedTransactionStatus == TransactionStatus.Successful.label,
                    responseMessage = selectedTransactionStatus,
                )
                posPrinter.print(
                    billsPaymentReceipt(
                        context = this,
                        transactionDate = item.date?.replace("T", " ") ?: "",
                        request = payBillRequest,
                        response = response,
                        preferences = preferences
                    )
                )
            }
            TransactionType.CashIn -> {
                val depositRequest = DepositRequest(
                    agentPhoneNumber = localStorage.agentPhone,
                    institutionCode = localStorage.institutionCode,
                    customerAccountNumber = item.to!!,
                    amount = item.amount.toString(),
                    uniqueReferenceID = item.uniqueReference,
                    retrievalReferenceNumber = item.uniqueReference,
                    deviceNumber = localStorage.deviceNumber,
                )
                posPrinter.print(
                    depositReceipt(
                        context = this,
                        request = depositRequest,
                        accountInfo = AccountInfo(
                            accountName = item.customerName ?: "",
                            number = item.to ?: "",
                            phoneNumber = item.customerPhone,
                            isSuccessful = true,
                        ),
                        isSuccessful = selectedTransactionStatus == TransactionStatus.Successful.label,
                        reason = selectedTransactionStatus,
                        transactionDate = item.date?.replace("T", " ") ?: "",
                        preferences = preferences
                    )
                )
            }
            TransactionType.CashOut -> {
                val withdrawalRequest = WithdrawalRequest(
                    agentPhoneNumber = localStorage.agentPhone,
                    institutionCode = localStorage.institutionCode,
                    customerAccountNumber = item.to!!,
                    amount = item.amount.toString(),
                    retrievalReferenceNumber = item.uniqueReference,
                    deviceNumber = localStorage.deviceNumber,
                )
                posPrinter.print(
                    withdrawalReceipt(
                        context = this,
                        request = withdrawalRequest,
                        accountInfo = AccountInfo(
                            accountName = item.customerName ?: "",
                            number = item.to ?: "",
                            phoneNumber = item.customerPhone,
                            isSuccessful = true,
                        ),
                        isSuccessful = selectedTransactionStatus == TransactionStatus.Successful.label,
                        reason = selectedTransactionStatus,
                        transactionDate = item.date?.replace("T", " ") ?: "",
                        preferences = preferences
                    )
                )
            }
            TransactionType.CrossBankTokenWithdrawal -> {
                val request = CrossBankRequest(
                    agentPhoneNumber = localStorage.agentPhone,
                    institutionCode = localStorage.institutionCode,
                    customerAccountNumber = item.to ?: "",
                    amount = item.amount.toString(),
                    retrievalReferenceNumber = item.uniqueReference,
                    deviceNumber = localStorage.deviceNumber,
                )
                posPrinter.print(
                    crossBankTokenReceipt(
                        context = this,
                        request = request,
                        transactionDate = item.date?.replace("T"," ") ?: "",
                        isSuccessful = selectedTransactionStatus == TransactionStatus.Successful.label,
                        reason = selectedTransactionStatus,
                        customerName = item.customerName,
                        preferences = preferences
                    )
                )
            }
            else -> {

            }
        }
    }


}