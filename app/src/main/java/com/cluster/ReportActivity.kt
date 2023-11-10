package com.cluster

import android.app.DatePickerDialog
import android.app.Dialog
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.DatePicker
import android.widget.LinearLayout
import android.widget.SearchView
import android.widget.TextView
import android.widget.Toast
import androidx.compose.runtime.mutableStateOf
import androidx.recyclerview.widget.LinearLayoutManager
import com.cluster.activity.ReportDetailsActivity
import com.cluster.adapter.CardTransferAdapter
import com.cluster.adapter.PWTReportAdapter
import com.cluster.adapter.TransactionReportAdapter
import com.cluster.databinding.ActivityReportBinding
import com.cluster.receipt.*
import com.cluster.core.data.api.CollectionsService
import com.cluster.core.data.api.ReportService
import com.cluster.core.data.api.retrofitService
import com.cluster.core.data.model.*
import com.cluster.core.data.request.*
import com.cluster.core.type.TransactionStatus
import com.cluster.core.type.TransactionType
import com.cluster.core.ui.CreditClubActivity
import com.cluster.core.ui.widget.DateInputParams
import com.cluster.core.ui.widget.DialogOptionItem
import com.cluster.core.util.*
import com.cluster.pos.printer.PosPrinter
import com.cluster.adapter.PosReportAdapter
import com.cluster.report.Tag
import com.cluster.ui.ReceiptDialog
import com.cluster.ui.dataBinding
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import org.koin.android.ext.android.inject
import org.koin.core.parameter.parametersOf
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.Period
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Locale

class ReportActivity : CreditClubActivity(R.layout.activity_report) {
    private val binding: ActivityReportBinding by dataBinding()
    private var startIndex = 0
    private val maxSize = 20
    private var totalCount = 0
    private val posPrinter: PosPrinter by inject { parametersOf(this, dialogProvider) }
    private val preferences by lazy { getSharedPreferences("JSON_STORAGE", 0) }
    private val transactionGroup = institutionConfig.transactionTypes
    private var selectedTransactionType = if(transactionGroup.isEmpty()) TransactionType.Nothing else transactionGroup.first()
    private var selectedTransactionStatus = mutableStateOf(TransactionStatus.Successful)
    private lateinit var transactionAdapter : TransactionReportAdapter
    private var posReportAdapter = PosReportAdapter(emptyList()){}
    private var pwtReportAdapter = PWTReportAdapter(emptyList()){}
    private var cardTransferAdapter = CardTransferAdapter(emptyList()){}

    private var endDate = LocalDate.now()
    private var startDate = endDate.minusDays(0)
    private val reportService: ReportService by retrofitService()
    private val collectionsService: CollectionsService by retrofitService()
    private val selectedDate = Calendar.getInstance()
    private var fromDateString =  mutableStateOf(startDate.toString())
    private var toDateString = mutableStateOf(endDate.toString())
    private lateinit var searchView: SearchView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding.content.container.layoutManager = LinearLayoutManager(this)

        val reportTypeOptions = transactionGroup.map { DialogOptionItem(it.label) }
        val transactionStatusOptions = TransactionStatus.values().map { DialogOptionItem(it.label) }

        transactionAdapter = TransactionReportAdapter(emptyList(), selectedTransactionType){
        }


        binding.content.reportTypeLayout.setOnClickListener {
            dialogProvider.showOptions("Report types", reportTypeOptions) {
                onSubmit {
                    startIndex = 0
                    selectedTransactionType = transactionGroup[it]
                    setAdapter()
                    binding.content.reportTypeContentTv.text = selectedTransactionType.label
                    mainScope.launch { fetchReport() }
                }
            }
        }

        binding.content.filter.setOnClickListener {
            val dialog = Dialog(this)
            dialog.setContentView(R.layout.date_range_dialog)
            val contentView = dialog.findViewById<View>(R.id.rootview)
            val layoutParams = contentView.layoutParams as ViewGroup.MarginLayoutParams

            dialog.window?.setBackgroundDrawableResource(R.drawable.rounded_corners)
            dialog.window?.setLayout(
                WindowManager.LayoutParams.MATCH_PARENT,WindowManager.LayoutParams.WRAP_CONTENT)
            layoutParams.setMargins(16, 16, 16, 16)

            contentView.layoutParams =  layoutParams

            dialog.show()

            val fromDate = dialog.findViewById<TextInputEditText?>(R.id.from_date)
            val toDate = dialog.findViewById<TextInputEditText?>(R.id.to_date)
            val filterButton = dialog.findViewById<MaterialButton?>(R.id.applyFilter)
            val transactionStatusLayout : LinearLayout?  = dialog.findViewById(R.id.transactionStatusLayout)

            fromDate.setText(fromDateString.value)
            toDate.setText(toDateString.value)

            fromDate?.setOnClickListener {
                showDatePickerDialog(fromDate)
            }

            toDate?.setOnClickListener {
                showDatePickerDialog(toDate)
            }

            filterButton?.setOnClickListener {
                fromDateString.value = (fromDate.text.takeIf { it!!.isNotEmpty() }?.toString() ?: startDate).toString()
                toDateString.value = (toDate.text.takeIf { it!!.isNotEmpty() }?.toString() ?: endDate).toString()

                mainScope.launch {
                    fetchReport()
                }
                dialog.dismiss()
            }

            transactionStatusLayout?.setOnClickListener {

                dialogProvider.showOptions("Filter by status", transactionStatusOptions) {
                    onSubmit {
                        startIndex = 0
                        selectedTransactionStatus.value = TransactionStatus.values()[it]
                        setAdapter()
                        dialog.findViewById<TextView>(R.id.transactionStatusContentTv).text = selectedTransactionStatus.value.label
                    }
                }
            }

        }
        binding.content.composeView.setContent {
            if(fromDateString.value !== "" && toDateString.value != ""){
                Tag(value = "${fromDateString.value} - ${toDateString.value}") {
                    fromDateString.value = ""
                    toDateString.value = ""
                }
            }
        }

        binding.content.composeView2.setContent {
            if(selectedTransactionStatus.value.label != "Default"){
                Tag(value = selectedTransactionStatus.value.label) {
                   selectedTransactionStatus.value.label = TransactionStatus.Successful.label
                }
            }
        }



        binding.content.refreshButton.setOnClickListener {
            if (fromDateString.value.isEmpty()){
                fromDateString.value = startDate.toString()
                toDateString.value = endDate.toString()
            }
            startIndex = 0
            mainScope.launch { fetchReport() }
        }

        binding.content.home.setOnClickListener {
            onBackPressed()
        }

        setAdapter()
        binding.content.reportTypeContentTv.text = selectedTransactionType.label

       mainScope.launch { fetchReport() }

//        searchView.clearFocus()
//
//        searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener{
//            override fun onQueryTextSubmit(query: String?): Boolean {
//                searchView.clearFocus()
//                return true
//            }
//            override fun onQueryTextChange(newText: String?): Boolean {
////                searchList.clear()
////                val searchText = newText!!.toLowerCase(Locale.getDefault())
////                if (searchText.isNotEmpty()){
////                    dataList.forEach{
////                        if (it.dataTitle.toLowerCase(Locale.getDefault()).contains(searchText)) {
////                            searchList.add(it)
////                        }
////                    }
////                    recyclerView.adapter!!.notifyDataSetChanged()
////                } else {
////                    searchList.clear()
////                    searchList.addAll(dataList)
////                    recyclerView.adapter!!.notifyDataSetChanged()
////                }
//                return false
//            }
//        })
    }

    private fun showDatePickerDialog(input : TextInputEditText) {
        val year = selectedDate.get(Calendar.YEAR)
        val month = selectedDate.get(Calendar.MONTH)
        val day = selectedDate.get(Calendar.DAY_OF_MONTH)

        val datePickerDialog = DatePickerDialog(this, { _: DatePicker, year, month, dayOfMonth ->
            selectedDate.set(year, month, dayOfMonth)
            updateDateInput(input)
        }, year, month, day)

        datePickerDialog.show()
    }

    private fun updateDateInput(input: TextInputEditText) {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.UK)
        input.setText(sdf.format(selectedDate.time))
    }


    private suspend fun fetchReport() {
        val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
        if (Period.between(LocalDate.parse(fromDateString.value, formatter), LocalDate.parse(toDateString.value, formatter)).days > 7) {
            dialogProvider.showError("Date range cannot be more than 7 days")
            return
        }

        when (selectedTransactionType) {
            TransactionType.PayWithTransfer -> {
                val request = PWTTransactionReportRequest(
                    agentPhoneNumber = localStorage.agentPhone,
                    agentCode = localStorage.agent?.agentCode,
                    institutionCode = localStorage.institutionCode,
                    from = fromDateString.value,
                    to = toDateString.value,
                    status = selectedTransactionStatus.value.code,
                    startIndex = "$startIndex",
                    maxSize = "$maxSize"
                )

                dialogProvider.showProgressBar("Getting Pay With Transfer transactions")
                val (response, error) = safeRunIO {
                    reportService.getPWTTransactions(request)
                }
                dialogProvider.hideProgressBar()
                if (error != null) return dialogProvider.showError(error)
                response ?: return dialogProvider.showInternalError()

                binding.content.totalCountContentTv.text = response.totalCount.toString()
                binding.content.totalVolumeContentTv.text = response.totalAmount.toCurrencyFormat()
                pwtReportAdapter.setData(response.payWithTransferReport?.toList())
            }

            TransactionType.CardTransfer -> {
                val request = CTTransactionReportRequest(
                    agentPhoneNumber = localStorage.agentPhone,
                    agentCode = localStorage.agent?.agentCode,
                    institutionCode = localStorage.institutionCode,
                    from = fromDateString.value,
                    to = toDateString.value,
                    status = selectedTransactionStatus.value.code,
                    startIndex = "$startIndex",
                    maxSize = "$maxSize"
                )

                dialogProvider.showProgressBar("Getting Card transfer transactions")
                val (response, error) = safeRunIO {
                    reportService.getCardTransferReport(request)
                }
                dialogProvider.hideProgressBar()
                if(error != null) return dialogProvider.showError(error)
                response ?: dialogProvider.showInternalError()

                binding.content.totalCountContentTv.text = response?.totalCount.toString()
                binding.content.totalVolumeContentTv.text = "--"
                cardTransferAdapter.setData(response?.cardTransferReport?.toList())

            }

            TransactionType.POSCashOut -> {

                val request = POSTransactionReportRequest(
                    agentPhoneNumber = localStorage.agentPhone,
                    institutionCode = localStorage.institutionCode,
                    from = fromDateString.value,
                    to = toDateString.value,
                    status = selectedTransactionStatus.value.code,
                    startIndex = "$startIndex",
                    maxSize = "$maxSize",
                )

                dialogProvider.showProgressBar("Getting POS transactions")
                val (response, error) = safeRunIO {
                    reportService.getPOSTransactions(request)
                }
                dialogProvider.hideProgressBar()

                if (error != null) return dialogProvider.showError(error)
                response ?: return dialogProvider.showInternalError()

                binding.content.totalCountContentTv.text = response.totalCount.toString()
                binding.content.totalVolumeContentTv.text = response.totalAmount.toCurrencyFormat()
                posReportAdapter.setData(response.reports?.toList())
            }
            else -> {
                dialogProvider.showProgressBar("Getting transactions")
                val (response, error) = safeRunIO {
                    reportService.getTransactions(
                        localStorage.agentPhone,
                        localStorage.institutionCode,
                        selectedTransactionType.code,
                        from = fromDateString.value,
                        to = toDateString.value,
                        selectedTransactionStatus.value.code,
                        startIndex,
                        maxSize,
                  )
                }
                dialogProvider.hideProgressBar()

                if (error != null) return dialogProvider.showError(error)
                response ?: return dialogProvider.showInternalError()

                binding.content.totalCountContentTv.text = response.totalCount.toString()
                binding.content.totalVolumeContentTv.text = "--"
                transactionAdapter.setData(response.reports?.toList())
            }
        }

    }

    private fun setAdapter() {
        val intent = Intent(this, ReportDetailsActivity::class.java)
        if(selectedTransactionType == TransactionType.PayWithTransfer){
            pwtReportAdapter = PWTReportAdapter(emptyList()){
                intent.putExtra("transactionType", selectedTransactionType.label)
                intent.putExtra("report_item", Json.encodeToString(PWTTransactionReportResponse.PayWithTransferReport.serializer(), it))
                startActivity(intent)
            }
            binding.content.container.adapter = pwtReportAdapter
            pwtReportAdapter.setOnPrintClickListener { item ->
                mainScope.launch {
                    printPayWithTransferReceipt(item)
                }
            }
        }
        else if (selectedTransactionType == TransactionType.POSCashOut) {
            posReportAdapter = PosReportAdapter(emptyList()){
                intent.putExtra("transactionType", selectedTransactionType.label)
                intent.putExtra("report_item", Json.encodeToString(PosTransactionReport.Report.serializer(), it))
                startActivity(intent)
            }
            binding.content.container.adapter = posReportAdapter
            posReportAdapter.setOnPrintClickListener{item, type ->
                mainScope.launch {
                    printPosCashoutReceipt(item, type)
                }
            }
        }
        else if(selectedTransactionType == TransactionType.CardTransfer){
            cardTransferAdapter = CardTransferAdapter(emptyList()){
                intent.putExtra("transactionType", selectedTransactionType.label)
                intent.putExtra("report_item", Json.encodeToString(CardTransferReportResponse.CardTransferReport.serializer(), it))
                startActivity(intent)
            }
            binding.content.container.adapter = cardTransferAdapter
            cardTransferAdapter.setOnPrintClickListener{ item ->
                mainScope.launch {
                    printCardTransferReceipt(item)
                }
            }
        }
        else {
            transactionAdapter = TransactionReportAdapter(emptyList(), selectedTransactionType){
                intent.putExtra("transactionType", selectedTransactionType.label)
                intent.putExtra("report_item", Json.encodeToString(TransactionReport.ReportItem.serializer(), it))
                 startActivity(intent)
            }
            binding.content.container.adapter = transactionAdapter
            transactionAdapter.setOnPrintClickListener { item, type ->
                mainScope.launch {
                    printReceipt(item, type)
                }
            }
        }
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

        val responseCode =  when(selectedTransactionStatus.value) {
            TransactionStatus.Successful -> "00"
            TransactionStatus.Failed -> "06"
            TransactionStatus.Pending -> "24"
            TransactionStatus.NotFound -> "XX"
            else -> {
                "06"
            }
        }
        posPrinter.print(
            cardTransferReportReceipt(
                context = this,
                request = cardTransferReceipt,
                isSuccessful = selectedTransactionStatus.value == TransactionStatus.Successful,
                reason = selectedTransactionStatus.value.label,
                responseCode = responseCode,
                preferences = preferences
            )
        )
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
        val responseCode =  when(selectedTransactionStatus.value) {
            TransactionStatus.Successful -> "00"
            TransactionStatus.Failed -> "06"
            TransactionStatus.Pending -> "24"
            TransactionStatus.NotFound -> "XX"
            else -> {
                "06"
            }
        }

        posPrinter.print(
            payWithTransferReceipt(
                context = this,
                request = pwtReceiptRequest,
                isSuccessful = selectedTransactionStatus.value == TransactionStatus.Successful,
                reason = selectedTransactionStatus.value.label,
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
                        isSuccessful = selectedTransactionStatus.value == TransactionStatus.Successful,
                        reason = selectedTransactionStatus.value.label,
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
                    isSuccessful = selectedTransactionStatus.value == TransactionStatus.Successful,
                    reason = selectedTransactionStatus.value.label,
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
                    isRecharge = selectedTransactionType == TransactionType.Recharge,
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
                    isSuccessful = selectedTransactionStatus.value == TransactionStatus.Successful,
                    responseMessage = selectedTransactionStatus.value.label,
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
                        isSuccessful = selectedTransactionStatus.value == TransactionStatus.Successful,
                        reason = selectedTransactionStatus.value.label,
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
                        isSuccessful = selectedTransactionStatus.value == TransactionStatus.Successful,
                        reason = selectedTransactionStatus.value.label,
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
                        isSuccessful = selectedTransactionStatus.value == TransactionStatus.Successful,
                        reason = selectedTransactionStatus.value.label,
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