package com.cluster.activity

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.ImageView
import android.widget.TextView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.core.content.FileProvider
import com.cluster.R
import com.cluster.core.data.api.CollectionsService
import com.cluster.core.data.api.ReportService
import com.cluster.core.data.api.retrofitService
import com.cluster.core.data.model.AccountInfo
import com.cluster.core.data.model.CardTransferReportResponse
import com.cluster.core.data.model.GoKollectReportResponse
import com.cluster.core.data.model.PWTTransactionReportResponse
import com.cluster.core.data.model.PayBillRequest
import com.cluster.core.data.model.PayBillResponse
import com.cluster.core.data.model.PosTransactionReport
import com.cluster.core.data.model.TransactionReport
import com.cluster.core.data.request.CardTransferReceipt
import com.cluster.core.data.request.CardWithdrawalStatusRequest
import com.cluster.core.data.request.CollectionReportRequest
import com.cluster.core.data.request.CrossBankRequest
import com.cluster.core.data.request.DepositRequest
import com.cluster.core.data.request.FundsTransferRequest
import com.cluster.core.data.request.GokollectRequest
import com.cluster.core.data.request.POSCashoutRequest
import com.cluster.core.data.request.PWTReceiptRequest
import com.cluster.core.data.request.WithdrawalRequest
import com.cluster.core.type.PWTTransactionStatus
import com.cluster.core.type.TransactionStatus
import com.cluster.core.type.TransactionType
import com.cluster.core.ui.CreditClubActivity
import com.cluster.core.util.CREDIT_CLUB_DATE_PATTERN
import com.cluster.core.util.delegates.retrieveBitMap
import com.cluster.core.util.localStorage
import com.cluster.core.util.mask
import com.cluster.core.util.safeRunIO
import com.cluster.core.util.toCurrencyFormat
import com.cluster.core.util.toInstant
import com.cluster.pos.helpers.CardTransactionStatusCodeConverter
import com.cluster.pos.printer.PosPrinter
import com.cluster.receipt.billsPaymentReceipt
import com.cluster.receipt.cardTransferReportReceipt
import com.cluster.receipt.collectionReportReceipt
import com.cluster.receipt.crossBankTokenReceipt
import com.cluster.receipt.depositReceipt
import com.cluster.receipt.fundsTransferReceipt
import com.cluster.receipt.gokollectReportReceipt
import com.cluster.receipt.payWithTransferReceipt
import com.cluster.receipt.posCashoutReceipt
import com.cluster.receipt.withdrawalReceipt
import com.cluster.receiptDetails.POSCashOutReport
import com.cluster.receiptDetails.PayWithTransferReport
import com.cluster.receiptDetails.accountOpeningReport
import com.cluster.receiptDetails.airtimeAndBillsPayment
import com.cluster.receiptDetails.cardTransferReport
import com.cluster.receiptDetails.cashInReport
import com.cluster.receiptDetails.commBankTransferReport
import com.cluster.receiptDetails.createReceipt
import com.cluster.receiptDetails.goKollectReport
import com.cluster.receiptDetails.localFundsTransferReport
import com.cluster.receiptDetails.receiptFooter
import com.cluster.receiptDetails.receiptTranStatus
import com.cluster.receiptDetails.tokenWithdrawalReport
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
    private val reportService : ReportService by retrofitService()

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
                    PayWithTransferReport(
                        sender = reportItem?.customerName ?: "",
                        amount = reportItem?.expectedAmount?.toCurrencyFormat() ?: "",
                        accNum = reportItem?.virtualAccountNumber.mask(4, 2)  ?: "",
                        bank = reportItem?.customerBankName ?: "",
                        date = reportItem?.date?.replace("T", " ") ?: "",
                        amountSettled = reportItem?.amountReceived?.toCurrencyFormat() ?: "",
                        settlementStatus = PWTTransactionStatus.find(reportItem?.status ?: 1).label,
                        tranRef = reportItem?.rrn.orEmpty(),
                        pwtFee = reportItem?.pwtFee.orEmpty(),
                        virtualAccountName = reportItem?.virtualAccountName.orEmpty(),
                        print = {
                            mainScope.launch {
                                if (reportItem != null) {
                                    printPayWithTransferReceipt(reportItem)
                                }
                            }
                        },
                        share = {
                            mainScope.launch {
                                val receiptContent = """
                                 Agent Code: ${localStorage.agent?.agentCode}
                                 Agent Phone: ${localStorage.agentPhone}
                                 Agent Name: ${localStorage.agent?.agentName}
                                 Agent Address: ${localStorage.agentCurrentAddress}
                                 ---------------------------------------
                                 Amount Expected: ${reportItem?.expectedAmount?.toCurrencyFormat().orEmpty()}
                                 Amount Received: ${reportItem?.amountReceived?.toCurrencyFormat().orEmpty()}
                                 
                                 Date: ${reportItem?.date?.replace("T", " ").orEmpty()}
                                 Agent Account : ${reportItem?.virtualAccountNumber?.mask(4, 2) }
                                 Account Name : ${reportItem?.virtualAccountName}
                                 Customer Bank Name: ${reportItem?.customerBankName.orEmpty()}
                                 Customer Name: ${reportItem?.customerName.orEmpty()} 
                                 Transaction Reference: ${reportItem?.rrn.orEmpty()}
                                 Transaction Fee : ${reportItem?.pwtFee.orEmpty()}
                                 Narration : ${reportItem?.narration.orEmpty()}
                            """.trimIndent()

                                shareReceipt(receiptContent, "Pay With Transfer Receipt")
                            }
                        }
                    )
                }
                TransactionType.LocalFundsTransfer.label -> {
                    val reportItem = reportItemJson?.let {
                        Json.decodeFromString<TransactionReport.ReportItem>(it)
                    }
                    localFundsTransferReport(
                        beneficiaryAcctNum = reportItem?.to?.mask(4, 2).orEmpty(),
                        beneficiaryBankName = localStorage.institutionName.toString(),
                        agentAcctNum = reportItem?.from?.mask(4, 2).orEmpty(),
                        amount = reportItem?.amount?.toCurrencyFormat().orEmpty(),
                        date = reportItem?.date?.replace("T", " ").orEmpty(),
                        tranRef = reportItem?.uniqueReference.orEmpty(),
                        print = {
                            mainScope.launch {
                                if (reportItem != null) {
                                    printReceipt(reportItem, TransactionType.LocalFundsTransfer)
                                }
                            }
                        },
                        share = {
                            mainScope.launch {
                                val receiptContent = """
                                  Agent Code: ${localStorage.agent?.agentCode}
                                  Agent Phone: ${localStorage.agentPhone}
                                  Agent Address: ${localStorage.agentCurrentAddress}
                                  --------------------------------
                                  Amount: ${reportItem?.amount?.toCurrencyFormat().orEmpty()}
                                  Beneficiary : ${reportItem?.customerName} ${reportItem?.to.mask(4,2)}
                                  Beneficiary Bank : ${reportItem?.beneficiaryBank}
                                  Transaction Date: ${reportItem?.date?.replace("T", " ").orEmpty()}
                                  RRN: ${localStorage.deviceNumber}${reportItem?.uniqueReference.orEmpty()}
                                """.trimIndent()

                                shareReceipt(receiptContent, "Funds Transfer Receipt")
                            }

                        }
                    )
                }
                TransactionType.CashIn.label -> {
                    val reportItem = reportItemJson?.let {
                        Json.decodeFromString<TransactionReport.ReportItem>(it)
                    }
                    cashInReport(custName = reportItem?.customerName.orEmpty(),
                        phoneNum = reportItem?.customerPhone ?: "",
                        acctNum = reportItem?.to?.mask(4, 2).orEmpty() , amount = reportItem?.amount?.toCurrencyFormat() ?: "",
                        date = reportItem?.date?.replace("T", " ") ?: "",
                        tranRef = reportItem?.uniqueReference ?: "",
                        print = {
                            mainScope.launch {
                                if (reportItem != null) {
                                    printReceipt(reportItem, TransactionType.CashIn)
                                }
                            }
                        },
                        share = {
                      mainScope.launch {
                              val receiptContent = """
                                Agent Code: ${localStorage.agent?.agentCode}
                                Agent Phone: ${localStorage.agentPhone}
                                Agent Address: ${localStorage.agentCurrentAddress}
                                --------------------------------
                                Amount: ${reportItem?.amount?.toCurrencyFormat().orEmpty()}
                                Customer Account: ${reportItem?.to?.mask(4,2).orEmpty()}
                                Customer Name: ${reportItem?.customerName ?: ""}
                                
                                Transaction Date: ${reportItem?.date?.replace("T", " ").orEmpty()}
                                RRN: ${localStorage.deviceNumber}${reportItem?.uniqueReference.orEmpty()}
                            """.trimIndent()

                          shareReceipt(receiptContent, "Deposit Receipt")
                          }

                        }
                    )
                }
                TransactionType.CardTransfer.label -> {
                    val reportItem = reportItemJson?.let {
                        Json.decodeFromString<CardTransferReportResponse.CardTransferReport>(it)
                    }
                    cardTransferReport(
                        name = reportItem?.beneficiaryName.orEmpty(),
                        accNum = reportItem?.beneficiaryAccount?.mask(4, 2).orEmpty(),
                        bank = reportItem?.beneficiaryBank ?: "",
                        amountWithdrawn = reportItem?.withdrawalAmount?.toCurrencyFormat().orEmpty(),
                        amountSent = reportItem?.transferAmount?.toCurrencyFormat().orEmpty(),
                        transferStatus = reportItem?.transferStatus.orEmpty(),
                        tranRef = reportItem?.transactionReference.orEmpty(),
                        print = {
                            mainScope.launch {
                                if (reportItem != null) {
                                    printCardTransferReceipt(reportItem)
                                }
                            }
                        },
                        share = {
                            mainScope.launch {

                                val receiptContent = """
                                   Agent Code: ${localStorage.agent?.agentCode}
                                   Agent Phone: ${localStorage.agentPhone}
                                   Agent Address: ${localStorage.agentCurrentAddress}
                                   --------------------------------
                                   Transfer Amount: ${reportItem?.transferAmount?.toCurrencyFormat() ?: ""}
                                   Withdrawal Amount: ${reportItem?.withdrawalAmount?.toCurrencyFormat() ?: ""}
                                   Beneficiary Name: ${reportItem?.beneficiaryName.orEmpty()}
                                   Beneficiary Account Number: ${reportItem?.beneficiaryAccount?.mask(4, 2).orEmpty()}
                                   Beneficiary Bank: ${reportItem?.beneficiaryBank.orEmpty()}
                                   Masked Pan : ${reportItem?.maskedPan.orEmpty()}
                                   Transaction Date: ${reportItem?.date ?: ""}
                                   STAN : ${reportItem?.stan.orEmpty()}
                                   Transfer Status : ${reportItem?.transferStatus.orEmpty()}
                                   Transaction Reference: ${reportItem?.transactionReference.orEmpty()}
                                """.trimIndent()

                                shareReceipt(receiptContent, " Card Transfer Receipt")
                            }

                        }
                    )
                }
                TransactionType.GoKollectPayment.label -> {
                    val reportItem = reportItemJson?.let {
                        Json.decodeFromString<GoKollectReportResponse.Result>(it)
                    }
                    goKollectReport(
                        custName = reportItem?.customerName.orEmpty(),
                        paymentMode = reportItem?.paymentMode.orEmpty(),
                        serviceType = reportItem?.serviceType.orEmpty(),
                        amountWithdrawn = reportItem?.withdrawalAmount?.toCurrencyFormat().orEmpty(),
                        amountSent = reportItem?.transferAmount?.toCurrencyFormat().orEmpty(),
                        transferStatus = reportItem?.transferStatus.orEmpty(),
                        gokollectReference = reportItem?.gokollectReference.orEmpty(),
                        rrn = reportItem?.retrievalReferenceNumber.orEmpty(),
                        print = {
                            mainScope.launch {
                                if (reportItem != null) {
                                    printGoKollectReceipt(reportItem)
                                }
                            }
                        }) {
                        val receiptContent = """
                                   Agent Code: ${localStorage.agent?.agentCode}
                                   Agent Phone: ${localStorage.agentPhone}
                                   Agent Address: ${localStorage.agentCurrentAddress}
                                   --------------------------------
                                   Transfer Amount: ${reportItem?.transferAmount?.toCurrencyFormat() ?: ""}
                                   Withdrawal Amount: ${reportItem?.withdrawalAmount?.toCurrencyFormat() ?: ""}
                                   Customer Name: ${reportItem?.customerName.orEmpty()}
                                   Payment Mode: ${reportItem?.paymentMode.orEmpty()}
                                   Service Type: ${reportItem?.serviceType.orEmpty()}
                                   Gokollect Reference : ${reportItem?.gokollectReference.orEmpty()}
                                   Transfer Status : ${reportItem?.transferStatus.orEmpty()}
                                   Transaction Reference: ${reportItem?.retrievalReferenceNumber.orEmpty()}
                                """.trimIndent()

                        shareReceipt(receiptContent, " GoKollect Receipt")
                    }
                }
                TransactionType.FundsTransferCommercialBank.label -> {
                    val reportItem = reportItemJson?.let {
                        Json.decodeFromString<TransactionReport.ReportItem>(it)
                    }
                    commBankTransferReport(
                        acctNum = reportItem?.to?.mask(4, 2).orEmpty(),
                        amount = reportItem?.amount?.toCurrencyFormat().orEmpty(),
                        date = reportItem?.date?.replace("T", " ").orEmpty(),
                        tranRef = reportItem?.uniqueReference.orEmpty(),
                        beneficiaryBankName = reportItem?.beneficiaryBank.orEmpty(),
                        print = {
                            mainScope.launch {
                                if (reportItem != null) {
                                    printReceipt(reportItem, TransactionType.FundsTransferCommercialBank)
                                }
                            }
                        }) {
                        mainScope.launch {

                            val receiptContent = """
                           Agent Code: ${localStorage.agent?.agentCode}
                           Agent Phone: ${localStorage.agentPhone}
                           Agent Address: ${localStorage.agentCurrentAddress}
                           --------------------------------
                           Amount: ${reportItem?.amount?.toCurrencyFormat() ?: ""}
                           Beneficiary : ${reportItem?.customerName} ${reportItem?.to.mask(4,2)}
                           Beneficiary Bank : ${reportItem?.beneficiaryBank}
                           Transaction Date: ${reportItem?.date?.replace("T", " ") ?: ""}
                           RRN: ${localStorage.deviceNumber}${reportItem?.uniqueReference ?: ""}
                        """.trimIndent()

                          shareReceipt(receiptContent, "Funds Transfer Receipt")
                        }

                    }
                }
                TransactionType.CashOut.label -> {
                    val reportItem = reportItemJson?.let {
                        Json.decodeFromString<TransactionReport.ReportItem>(it)
                    }
                    tokenWithdrawalReport(
                        name = reportItem?.customerName.orEmpty(),
                        phoneNum = reportItem?.customerPhone.orEmpty(),
                        acctNum = reportItem?.to.mask(4, 2).orEmpty(),
                        amount = reportItem?.amount?.toCurrencyFormat().orEmpty(),
                        date = reportItem?.date?.replace("T", " ").orEmpty(),
                        tranRef = reportItem?.uniqueReference.orEmpty(),
                        print = {
                            mainScope.launch {
                                if (reportItem != null) {
                                    printReceipt(reportItem, TransactionType.CrossBankTokenWithdrawal)
                                }
                            }
                        }) {
                        mainScope.launch {

                            val receiptContent = """
                                 Agent Code: ${localStorage.agent?.agentCode}
                                 Agent Phone: ${localStorage.agentPhone}
                                 Agent Address: ${localStorage.agentCurrentAddress}
                                 --------------------------------
                                 Amount: ${reportItem?.amount?.toCurrencyFormat() ?: ""}
                                 Customer Account Number: ${reportItem?.to.mask(4, 2) ?: ""}
                                 Customer Name : ${reportItem?.customerName}
                                 
                                 RRN: ${localStorage.deviceNumber}${reportItem?.uniqueReference ?: ""}
                                 Date: ${reportItem?.date?.replace("T", " ") ?: ""}
                                """.trimIndent()

                            shareReceipt(receiptContent, "Token Withdrawal Receipt")
                        }
                    }
                }
                TransactionType.POSCashOut.label -> {
                    val coroutineScope = rememberCoroutineScope()
                    val reportItem = reportItemJson?.let {
                        Json.decodeFromString<PosTransactionReport.Report>(it)
                    }
                    var lastStatusUpdate by remember{ mutableStateOf(reportItem?.dateUpdated?.replace("T"," ")) }
                    var transactionStatus by remember{ mutableStateOf(reportItem?.status.toString()) }
                    var responseCode by remember{ mutableStateOf(reportItem?.responseCode) }
                    var transactionRef by remember{mutableStateOf(reportItem?.transactionReference)}

                    POSCashOutReport(
                        terminalID = reportItem?.terminalId?.take(8).orEmpty(),
                        tranAmount = reportItem?.transactionAmount?.toCurrencyFormat().orEmpty(),
                        amtSettled = reportItem?.amountCreditedToAgent?.toCurrencyFormat().orEmpty(),
                        dateSettled = reportItem?.settlementDate?.replace("T"," ").orEmpty(),
                        transactionDate = reportItem?.transactionDateTime?.replace("T"," ").orEmpty(),
                        tranRef = reportItem?.retrievalReferenceNumber.orEmpty(),
                        lastStatusUpdate = lastStatusUpdate?.replace("T"," ")?.take(19).orEmpty(),
                        transactionStatus = transactionStatus,
                        settlementStatus = reportItem?.settlementStatus.toString(),
                        print = {
                            mainScope.launch {
                                if (reportItem != null) {
                                    printPosCashoutReceipt(reportItem, TransactionType.POSCashOut, transactionStatus, responseCode, transactionRef)
                                }
                            }
                        },
                        share  = {
                        mainScope.launch {
                            val receiptContent = """
                           Agent Code: ${localStorage.agent?.agentCode}
                           Agent Phone: ${localStorage.agentPhone}
                           Agent Address: ${localStorage.agentCurrentAddress}
                           --------------------------------
                           Amount : ${reportItem?.transactionAmount?.toCurrencyFormat() ?: ""}
                           Transaction Reference: ${reportItem?.transactionReference}}
                           Date Settled: ${reportItem?.settlementDate?.replace("T", " ") ?: ""}
                           Transaction Date: ${reportItem?.transactionDateTime?.replace("T", " ") ?: ""}
                           Masked Pan : ${reportItem?.maskedPan ?: ""}
                           Transaction Stan : ${reportItem?.transactionStan}
                           Card Type : ${reportItem?.cardType ?: ""}
                           Expiry Date : ${reportItem?.expiryDate ?: ""}
                           CardHolder Name : ${reportItem?.cardHolderName ?: ""}
                           RRN : ${reportItem?.retrievalReferenceNumber ?: ""}
                        """.trimIndent()

                        shareReceipt(receiptContent, "POS Cash Out Receipt")
                        }
                    },
                        checkCardWithdrawalStatus = {

                            coroutineScope.launch {
                                dialogProvider.showProgressBar("Checking status..")
                                val request = CardWithdrawalStatusRequest(rrn = reportItem?.retrievalReferenceNumber
                                ,date = reportItem?.transactionDateTime?.replace("T", " "), terminalid = reportItem?.terminalId,
                                    amount = reportItem?.transactionAmount)
                                val (response, error) = safeRunIO {
                                    reportService.getCardWithdrawalStatus(authorization = "Bearer ${localStorage.authorizationToken}" , request)
                                }
                                dialogProvider.hideProgressBar()

                                if (response != null) {
                                    responseCode =  response.code
                                    val status =  CardTransactionStatusCodeConverter[responseCode] ?: "Failed"
                                    transactionStatus = status
                                    if(response.isSuccessful){
                                        lastStatusUpdate = response.data?.dateUpdated
                                        transactionRef = "${reportItem?.terminalId}-${reportItem?.retrievalReferenceNumber}-${reportItem?.transactionAmount?.toInt().toString()}-${reportItem?.transactionDateTime?.replace("T", " ")?.replace("-", "")}"
                                        dialogProvider.showSuccess(response.message)
                                    }
                                    else {
                                        dialogProvider.showError(response.message)
                                    }
                                }
                                if (response == null){
                                    dialogProvider.showError(error?.message ?: "Could not process request")
                                }
                            }
                        })
                }
                TransactionType.Registration.label -> {
                    val reportItem = reportItemJson?.let {
                        Json.decodeFromString<TransactionReport.ReportItem>(it)
                    }
                    accountOpeningReport(name = reportItem?.customerName ?: "",
                        phoneNum = reportItem?.customerPhone ?: "",
                        date = reportItem?.date?.replace("T", " ") ?: "",
                        tranRef = reportItem?.uniqueReference ?: "",
                    )
                }
                TransactionType.Recharge.label -> {
                    val reportItem = reportItemJson?.let {
                        Json.decodeFromString<TransactionReport.ReportItem>(it)
                    }
                    airtimeAndBillsPayment(
                        custName = reportItem?.customerName ?: "",
                        phoneNum = reportItem?.customerPhone ?: "",
                        agentAcctNum = reportItem?.to.mask(4, 2)  ?: "",
                        product = reportItem?.productName ?: "",
                        amount = reportItem?.amount?.toCurrencyFormat() ?: "",
                        date = reportItem?.date?.replace("T", " ") ?: "",
                        tranRef = reportItem?.uniqueReference ?: "",
                        print = {
                            mainScope.launch {
                                if (reportItem != null) {
                                    printReceipt(reportItem, TransactionType.BillsPayment)
                                }
                            }
                        }) {
                        mainScope.launch {
                            val receiptContent = """ 
                          Agent Code: ${localStorage.agent?.agentCode}
                          Agent Phone: ${localStorage.agentPhone}
                          Agent Address: ${localStorage.agentCurrentAddress}
                          --------------------------------
                          Amount: ${reportItem?.amount?.toCurrencyFormat() ?: ""}
                          Payment Item: ${reportItem?.productName ?: ""}
                          Payment Item Code: ${reportItem?.productCode ?: ""}
                          Date: ${reportItem?.date?.replace("T", " ") ?: ""}
                          Customer Account: ${reportItem?.from.mask(4,2) ?: ""}
                          Customer Name: ${reportItem?.customerName ?: ""}
                          RRN: ${localStorage.deviceNumber}${reportItem?.uniqueReference ?: ""}
                        """.trimIndent()

                            shareReceipt(receiptContent, "Recharge Receipt")
                        }

                    }
                }
                TransactionType.BillsPayment.label -> {
                    val reportItem = reportItemJson?.let {
                        Json.decodeFromString<TransactionReport.ReportItem>(it)
                    }
                    airtimeAndBillsPayment(
                        custName = reportItem?.customerName.orEmpty(),
                        phoneNum = reportItem?.customerPhone.orEmpty(),
                        agentAcctNum = reportItem?.to?.mask(4, 2).orEmpty(),
                        product = reportItem?.productName.orEmpty(),
                        amount = reportItem?.amount?.toCurrencyFormat().orEmpty(),
                        date = reportItem?.date?.replace("T", " ").orEmpty(),
                        tranRef = reportItem?.uniqueReference.orEmpty(),
                        print = {
                            mainScope.launch {
                                if (reportItem != null) {
                                    printReceipt(reportItem, TransactionType.BillsPayment)
                                }
                            }
                        }) {

                        mainScope.launch {
                            val receiptContent = """
                              Agent Code: ${localStorage.agent?.agentCode}
                              Agent Phone: ${localStorage.agentPhone}
                              Agent Address: ${localStorage.agentCurrentAddress}
                              --------------------------------
                              Amount: ${reportItem?.amount?.toCurrencyFormat() ?: ""}
                              Payment Item: ${reportItem?.productName ?: ""}
                              Payment Item Code: ${reportItem?.productCode ?: ""}
                              Date: ${reportItem?.date?.replace("T", " ") ?: ""}
                              Customer Account: ${reportItem?.from?.mask(4,2) ?: ""}
                              Customer Name: ${reportItem?.customerName ?: ""}
                              RRN: ${localStorage.deviceNumber}${reportItem?.uniqueReference ?: ""}
                            """.trimIndent()

                            shareReceipt(receiptContent, "Bills Payment Receipt")
                        }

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
            transferStatus = item.transferStatus,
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

    private suspend fun printGoKollectReceipt(item: GoKollectReportResponse.Result){

        val goKollectRequest = GokollectRequest(
            paymentMode = item.paymentMode.orEmpty(),
            transferAmount = item.transferAmount,
            withdrawalAmount = item.withdrawalAmount,
            transferStatus = item.transferStatus.orEmpty(),
            retrievalReferenceNumber = item.retrievalReferenceNumber.orEmpty(),
            transactionStatus = item.transactionStatus,
            serviceType = item.serviceType,
            customerName = item.customerName.orEmpty()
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
            gokollectReportReceipt(
                context = this,
                request = goKollectRequest,
                isSuccessful = selectedTransactionStatus == TransactionStatus.Successful.label,
                reason = selectedTransactionStatus,
                responseCode = responseCode,
                preferences = preferences
            )
        )
    }
    private suspend fun printPosCashoutReceipt(item: PosTransactionReport.Report, type: TransactionType, currentTransactionStatus : String?, responseCode : String?, transactionReference : String?){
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
                        transactionDate = item.transactionDateTime?.replace("T"," ") ?: "",
                        transactionReference =  transactionReference.toString(),
                        settlementDate = item.settlementDate?.replace("T"," ") ?: "",
                        isSuccessful = (currentTransactionStatus
                            ?: selectedTransactionStatus) == TransactionStatus.Successful.label,
                        reason = currentTransactionStatus ?: selectedTransactionStatus,
                        responseCode = responseCode ?: item.responseCode,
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
                    beneficiaryBankName = item.beneficiaryBank,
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

    private fun shareReceipt(
        receiptContent : String,
        title : String
    ){

        val institutionLogo: Bitmap = if(localStorage.institutionLogo != null) {
            retrieveBitMap("INSTITUTION_LOGO_BITMAP", preferences, true)
        } else {
            BitmapFactory.decodeResource(resources, R.drawable.cc_printer_logo)
        }
        val file = createReceipt(title, receiptContent, localStorage.institutionName.toString(), institutionLogo,
            receiptTranStatus(
                reason = "Transaction $selectedTransactionStatus",
            ), footer = receiptFooter(this) )

        val exportIntent: Intent = Intent().apply {
            action = Intent.ACTION_SEND
            type = "application/pdf"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                val uri = FileProvider.getUriForFile(
                    applicationContext,
                    appConfig.fileProviderAuthority,
                    file,
                )
                putExtra(Intent.EXTRA_STREAM, uri)
            } else {
                putExtra(Intent.EXTRA_STREAM, Uri.fromFile(file))
            }
        }
        startActivity(
            Intent.createChooser(
                exportIntent,
                resources.getText(R.string.share_receipt_to)
            )
        )
    }

}