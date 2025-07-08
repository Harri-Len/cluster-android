package com.cluster

import android.app.DatePickerDialog
import android.app.Dialog
import android.content.Intent
import android.os.Bundle
import android.view.ContextThemeWrapper
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.DatePicker
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.widget.SearchView
import androidx.compose.runtime.mutableStateOf
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.cluster.activity.ReportDetailsActivity
import com.cluster.adapter.CardTransferAdapter
import com.cluster.adapter.GoKollectPaymentAdapter
import com.cluster.adapter.PWTReportAdapter
import com.cluster.adapter.PosReportAdapter
import com.cluster.adapter.TransactionReportAdapter
import com.cluster.core.data.api.ReportService
import com.cluster.core.data.api.retrofitService
import com.cluster.core.data.model.CardTransferReportResponse
import com.cluster.core.data.model.GoKollectReportResponse
import com.cluster.core.data.model.PWTTransactionReportResponse
import com.cluster.core.data.model.PosTransactionReport
import com.cluster.core.data.model.TransactionReport
import com.cluster.core.data.request.CTTransactionReportRequest
import com.cluster.core.data.request.GoKollectReportRequest
import com.cluster.core.data.request.POSTransactionReportRequest
import com.cluster.core.data.request.PWTTransactionReportRequest
import com.cluster.core.type.TransactionStatus
import com.cluster.core.type.TransactionType
import com.cluster.core.ui.CreditClubActivity
import com.cluster.core.ui.widget.DialogOptionItem
import com.cluster.core.util.safeRunIO
import com.cluster.core.util.showInternalError
import com.cluster.core.util.toCurrencyFormat
import com.cluster.databinding.ActivityReportBinding
import com.cluster.report.Tag
import com.cluster.report.TagStatus
import com.cluster.ui.dataBinding
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.Period
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Locale

class ReportActivity : CreditClubActivity(R.layout.activity_report) {
    private val binding: ActivityReportBinding by dataBinding()
    private var startIndex = 0
    private val maxSize = 20
    private val transactionGroup = transactionTypeConfig.getTransactionType()
    private var selectedTransactionType = if(transactionGroup.isEmpty()) TransactionType.Nothing else transactionGroup.first()
    private var selectedTransactionStatus = mutableStateOf(TransactionStatus.Successful)
    private var transactionAdapter = TransactionReportAdapter(mutableListOf(), selectedTransactionType, localStorage){}
    private var posReportAdapter = PosReportAdapter(mutableListOf()){}
    private var goKollectPaymentAdapter = GoKollectPaymentAdapter(this@ReportActivity, mutableListOf()){}
    private var pwtReportAdapter = PWTReportAdapter(mutableListOf()){}
    private var cardTransferAdapter = CardTransferAdapter(this@ReportActivity, mutableListOf()){}

    private val reportService: ReportService by retrofitService()
    private var startDate = LocalDate.now().minusDays(7)
    private var endDate = LocalDate.now()

    private val fromDateString = mutableStateOf(startDate.toString())
    private val toDateString = mutableStateOf(endDate.toString())

    private val selectedDate = Calendar.getInstance()
    private var searchText = mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setAdapter()
        settingUpAScrollListenerForRecyclerView()
        binding.content.container.layoutManager = LinearLayoutManager(this)

        val reportTypeOptions = transactionGroup.map { DialogOptionItem(it.label) }
        val transactionStatusOptions = TransactionStatus.values().map { DialogOptionItem(it.label) }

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
                showFromDatePickerDialog(fromDate, toDate)
            }

            toDate?.setOnClickListener {
                showToDatePickerDialog(toDate)
            }

            filterButton?.setOnClickListener {
                fromDateString.value = (fromDate.text.takeIf { it!!.isNotEmpty() }?.toString() ?: startDate).toString()
                toDateString.value = (toDate.text.takeIf { it!!.isNotEmpty() }?.toString() ?: endDate).toString()

                mainScope.launch {
                    fetchReport()
                }
                dialog.dismiss()
            }
            dialog.findViewById<TextView>(R.id.transactionStatusContentTv).text = selectedTransactionStatus.value.label

            transactionStatusLayout?.setOnClickListener {
                dialogProvider.showOptions("Filter by status", transactionStatusOptions) {
                    onSubmit {
                        startIndex = 0
                        selectedTransactionStatus.value = TransactionStatus.values()[it]
                        setAdapter()
                        dialog.findViewById<TextView>(R.id.transactionStatusContentTv).text = selectedTransactionStatus.value.label
                        binding.content.composeView2.visibility = View.VISIBLE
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
                TagStatus(value = selectedTransactionStatus.value.label) {
                    binding.content.composeView2.visibility = View.GONE
                }
            }
        }

        binding.content.refreshButton.setOnClickListener {
            if (fromDateString.value.isEmpty()){
                fromDateString.value = startDate.toString()
                toDateString.value = endDate.toString()
            }
            binding.content.composeView2.visibility = View.VISIBLE
            startIndex = 0
            mainScope.launch { fetchReport() }
        }

        binding.content.home.setOnClickListener {
            onBackPressed()
        }

        binding.content.reportTypeContentTv.text = selectedTransactionType.label

       mainScope.launch { fetchReport() }

        val searchView = findViewById<SearchView>(R.id.search)
        searchView.clearFocus()

        searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener{
            override fun onQueryTextSubmit(query: String?): Boolean {
                mainScope.launch {
                    startIndex = 0
                    fetchReport()
                }
                searchView.clearFocus()
                return true
            }
            override fun onQueryTextChange(newText: String?): Boolean {
                searchText.value = newText?.lowercase(Locale.getDefault()).toString()
                if(searchText.value.isEmpty()){
                    mainScope.launch {
                        startIndex = 0
                        fetchReport()
                        searchView.clearFocus()
                    }
                }
                return false
            }
        })
    }

    private fun showFromDatePickerDialog(fromDate : TextInputEditText, toDate: TextInputEditText?) {
        val year = selectedDate.get(Calendar.YEAR)
        val month = selectedDate.get(Calendar.MONTH)
        val day = selectedDate.get(Calendar.DAY_OF_MONTH)

        val datePickerDialog = DatePickerDialog(
            ContextThemeWrapper(this, R.style.DatePickerDialogTheme),
            { _: DatePicker, year, month, dayOfMonth ->
                selectedDate.set(year, month, dayOfMonth)
                updateDateInput(fromDate)

                toDate?.isEnabled = true
                val fromDateLocal = LocalDate.of(year, month + 1, dayOfMonth)
                startDate = fromDateLocal

            }, year, month, day
        )
        datePickerDialog.datePicker.maxDate = System.currentTimeMillis()
        datePickerDialog.show()
    }

    private fun showToDatePickerDialog(toDate: TextInputEditText) {
        val year = selectedDate.get(Calendar.YEAR)
        val month = selectedDate.get(Calendar.MONTH)
        val day = selectedDate.get(Calendar.DAY_OF_MONTH)

        val datePickerDialog = DatePickerDialog(
            ContextThemeWrapper(this, R.style.DatePickerDialogTheme),
            { _: DatePicker, year, month, dayOfMonth ->
                selectedDate.set(year, month, dayOfMonth)
                updateDateInput(toDate)
            }, year, month, day
        )

        val minDateMillis = startDate.minusDays(0).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val maxDateMillis = minOf(
            startDate.plusDays(7).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli(),
            System.currentTimeMillis()
        )

        datePickerDialog.datePicker.minDate = minDateMillis
        datePickerDialog.datePicker.maxDate = maxDateMillis
        datePickerDialog.show()
    }

    private fun updateDateInput(input: TextInputEditText) {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.UK)
        input.setText(sdf.format(selectedDate.time))
    }

    private fun loadMoreItemsFromApi(){
        startIndex += maxSize
        mainScope.launch { fetchReport(isLoadingMore = true) }
    }

    private fun settingUpAScrollListenerForRecyclerView(){
        binding.content.container.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                super.onScrollStateChanged(recyclerView, newState)
                if(!recyclerView.canScrollVertically(RecyclerView.FOCUS_DOWN) && newState == RecyclerView.SCROLL_STATE_IDLE) {
                    loadMoreItemsFromApi()
                }
            }
        })
    }

    private fun showToastMessage(){
        Toast.makeText(this@ReportActivity, R.string.no_available_data, Toast.LENGTH_LONG).show()
    }

    private suspend fun fetchReport(isLoadingMore: Boolean = false) {
        val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
        if (Period.between(LocalDate.parse(fromDateString.value, formatter), LocalDate.parse(toDateString.value, formatter)).days > 7) {
            dialogProvider.showError("Date range cannot be more than 7 days")
            return
        }

        when (selectedTransactionType) {
            TransactionType.PayWithTransfer -> {
                if(isLoadingMore) binding.content.loadingProgressBar.visibility = View.VISIBLE else  dialogProvider.showProgressBar("Getting Pay With Transfer transactions")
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
                val (response, error) = safeRunIO {
                    reportService.getPWTTransactions(request)
                }
                if(isLoadingMore) binding.content.loadingProgressBar.visibility = View.GONE else dialogProvider.hideProgressBar()
                if (error != null) return dialogProvider.showError(error)
                response ?: return dialogProvider.showInternalError()

                binding.content.totalCountContentTv.text = response.totalCount.toString()
                binding.content.totalVolumeContentTv.text = response.totalAmount.toCurrencyFormat()

                if (searchText.value.isNotEmpty()){
                    var data = response.payWithTransferReport?.toList()

                    data = data?.filter {
                        it.rrn?.contains(searchText.value, ignoreCase = true) == true ||
                                it.customerName?.contains(searchText.value, ignoreCase = true) == true
                    }
                    if(data?.isEmpty() == true && isLoadingMore.not()) {
                        showToastMessage()
                        pwtReportAdapter.setData(null)
                    }
                    binding.content.totalCountContentTv.text = data?.size.toString()
                    if(isLoadingMore) pwtReportAdapter.addData(data) else pwtReportAdapter.setData(data)
                }
                else {
                    response.payWithTransferReport?.toList()?.let {
                        if(it.isEmpty().and(isLoadingMore.not())) {
                            showToastMessage()
                            pwtReportAdapter.setData(it)
                        }
                        else {
                            if(isLoadingMore) pwtReportAdapter.addData(it) else pwtReportAdapter.setData(it)
                        }
                    }
                }
            }

            TransactionType.CardTransfer -> {
                if(isLoadingMore) binding.content.loadingProgressBar.visibility = View.VISIBLE else dialogProvider.showProgressBar("Getting Card transfer transactions")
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
                val (response, error) = safeRunIO {
                    reportService.getCardTransferReport(request)
                }
                if(isLoadingMore) binding.content.loadingProgressBar.visibility = View.GONE else dialogProvider.hideProgressBar()
                if(error != null) return dialogProvider.showError(error)
                response ?: dialogProvider.showInternalError()

                binding.content.totalCountContentTv.text = response?.totalCount.toString()
                binding.content.totalVolumeContentTv.text = response?.totalAmount?.toCurrencyFormat()

                if (searchText.value.isNotEmpty()){
                    var data = response?.cardTransferReport?.toList()
                    data = data?.filter {
                        it.transactionReference?.contains(searchText.value, ignoreCase = true) == true ||
                                it.beneficiaryName?.contains(searchText.value, ignoreCase = true) == true
                    }
                    binding.content.totalCountContentTv.text = data?.size.toString()
                    if(data?.isEmpty() == true && isLoadingMore.not()) {
                        showToastMessage()
                        cardTransferAdapter.setData(null)
                    }
                    if(isLoadingMore) cardTransferAdapter.addData(data) else cardTransferAdapter.setData(data)
                }
                else {
                    response?.cardTransferReport?.toList()?.let {
                        if(it.isEmpty().and(isLoadingMore.not())) {
                            showToastMessage()
                            cardTransferAdapter.setData(it)
                        } else {
                            if(isLoadingMore) cardTransferAdapter.addData(it) else cardTransferAdapter.setData(it)
                        }
                    }
                }
            }

            TransactionType.POSCashOut -> {
                if(isLoadingMore) binding.content.loadingProgressBar.visibility = View.VISIBLE else dialogProvider.showProgressBar("Getting POS transactions")
                val request = POSTransactionReportRequest(
                    agentPhoneNumber = localStorage.agentPhone,
                    institutionCode = localStorage.institutionCode,
                    from = fromDateString.value,
                    to = toDateString.value,
                    status = selectedTransactionStatus.value.code,
                    startIndex = "$startIndex",
                    maxSize = "$maxSize",
                )
                val (response, error) = safeRunIO {
                    reportService.getPOSTransactions(request)
                }
                if(isLoadingMore) binding.content.loadingProgressBar.visibility = View.GONE else dialogProvider.hideProgressBar()

                if (error != null) return dialogProvider.showError(error)
                response ?: return dialogProvider.showInternalError()

                binding.content.totalCountContentTv.text = response.totalCount.toString()
                binding.content.totalVolumeContentTv.text = response.totalAmount.toCurrencyFormat()

                if (searchText.value.isNotEmpty()){
                    var data = response.reports?.toList()
                    data = data?.filter {
                        it.retrievalReferenceNumber?.contains(searchText.value, ignoreCase = true) == true ||
                                it.cardHolderName?.contains(searchText.value, ignoreCase = true) == true
                    }
                    binding.content.totalCountContentTv.text = data?.size.toString()
                    if(data?.isEmpty() == true && isLoadingMore.not()) {
                        showToastMessage()
                        posReportAdapter.setData(null)
                    }
                    if (isLoadingMore) posReportAdapter.addData(data) else posReportAdapter.setData(data)
                }
                else {
                    response.reports?.toList()?.let {
                        if(it.isEmpty().and(isLoadingMore.not())) {
                            showToastMessage()
                            posReportAdapter.setData(it)
                        }
                        else {
                            if(isLoadingMore) posReportAdapter.addData(it) else posReportAdapter.setData(it)
                        }
                    }
                }
            }

            TransactionType.GoKollectPayment -> {
                if(isLoadingMore) binding.content.loadingProgressBar.visibility = View.VISIBLE else dialogProvider.showProgressBar("Getting GoKollect transactions")
                val request = GoKollectReportRequest(
                    AgentPhoneNumber = localStorage.agentPhone,
                    From = fromDateString.value,
                    To = toDateString.value,
                    TransactionStatus = selectedTransactionStatus.value.code,
                    StartIndex = startIndex,
                    MaxSize = maxSize,
                )
                val (response, error) = safeRunIO {
                    reportService.getGoKollectTransactions(request)
                }
                if(isLoadingMore) binding.content.loadingProgressBar.visibility = View.GONE else dialogProvider.hideProgressBar()

                if (error != null) return dialogProvider.showError(error)
                response ?: return dialogProvider.showInternalError()

                binding.content.totalCountContentTv.text = response.data?.totalCount.toString()
                binding.content.totalVolumeContentTv.text = response.data?.totalVolume?.toCurrencyFormat()

                if (searchText.value.isNotEmpty()){
                    var data = response.data?.results?.toList()
                    data = data?.filter {
                        it.retrievalReferenceNumber?.contains(searchText.value, ignoreCase = true) == true || it.customerName?.contains(searchText.value, ignoreCase = true) == true
                    }
                    binding.content.totalCountContentTv.text = data?.size.toString()
                    if(data?.isEmpty() == true && isLoadingMore.not()) {
                        showToastMessage()
                        goKollectPaymentAdapter.setData(null)
                    }
                    if (isLoadingMore) goKollectPaymentAdapter.addData(data) else goKollectPaymentAdapter.setData(data)
                }
                else {
                    response.data?.results?.toList()?.let {
                        if(it.isEmpty().and(isLoadingMore.not())) {
                            showToastMessage()
                            goKollectPaymentAdapter.setData(it)
                        }
                        else {
                            if(isLoadingMore) goKollectPaymentAdapter.addData(it) else goKollectPaymentAdapter.setData(it)
                        }
                    }
                }
            }

            else -> {
                if(isLoadingMore) binding.content.loadingProgressBar.visibility = View.VISIBLE else dialogProvider.showProgressBar("Getting transactions")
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
                if(isLoadingMore) binding.content.loadingProgressBar.visibility = View.GONE else dialogProvider.hideProgressBar()

                if (error != null) return dialogProvider.showError(error)
                response ?: return dialogProvider.showInternalError()

                binding.content.totalCountContentTv.text = response.totalCount.toString()
                binding.content.totalVolumeContentTv.text = response.totalAmount.toCurrencyFormat()


                if (searchText.value.isNotEmpty()){
                    var data = response.reports?.toList()
                    data = data?.filter { it.uniqueReference.contains(searchText.value, ignoreCase = true) || it.customerName?.contains(searchText.value, ignoreCase = true) == true }
                    binding.content.totalCountContentTv.text = data?.size.toString()
                    if(data?.isEmpty() == true && isLoadingMore.not()) {
                        showToastMessage()
                        transactionAdapter.setData(null)
                    }
                    if(isLoadingMore) transactionAdapter.addData(data) else transactionAdapter.setData(data)
                }
                else {
                    response.reports?.toList()?.let {
                        if(it.isEmpty().and(isLoadingMore.not())){
                            showToastMessage()
                            transactionAdapter.setData(it)
                        }
                        else {
                            if(isLoadingMore) transactionAdapter.addData(it) else transactionAdapter.setData(it)
                        }
                    }
                }
            }
        }
    }

    private fun setAdapter() {
        val intent = Intent(this, ReportDetailsActivity::class.java)
        when (selectedTransactionType) {
            TransactionType.PayWithTransfer -> {
                pwtReportAdapter = PWTReportAdapter(mutableListOf()){
                    intent.putExtra("transactionType", selectedTransactionType.label)
                    intent.putExtra("transactionStatus", selectedTransactionStatus.value.label)
                    intent.putExtra("report_item", Json.encodeToString(PWTTransactionReportResponse.PayWithTransferReport.serializer(), it))
                    startActivity(intent)
                }
                binding.content.container.adapter = pwtReportAdapter
            }
            TransactionType.POSCashOut -> {
                posReportAdapter = PosReportAdapter(mutableListOf()){
                    intent.putExtra("transactionType", selectedTransactionType.label)
                    intent.putExtra("transactionStatus", selectedTransactionStatus.value.label)
                    intent.putExtra("report_item", Json.encodeToString(PosTransactionReport.Report.serializer(), it))
                    startActivity(intent)
                }
                binding.content.container.adapter = posReportAdapter
            }
            TransactionType.CardTransfer -> {
                cardTransferAdapter = CardTransferAdapter(this@ReportActivity, mutableListOf()){
                    intent.putExtra("transactionType", selectedTransactionType.label)
                    intent.putExtra("transactionStatus", selectedTransactionStatus.value.label)
                    intent.putExtra("report_item", Json.encodeToString(CardTransferReportResponse.CardTransferReport.serializer(), it))
                    startActivity(intent)
                }
                binding.content.container.adapter = cardTransferAdapter
            }
            TransactionType.GoKollectPayment -> {
                goKollectPaymentAdapter = GoKollectPaymentAdapter(this@ReportActivity, mutableListOf()){
                    intent.putExtra("transactionType", selectedTransactionType.label)
                    intent.putExtra("transactionStatus", selectedTransactionStatus.value.label)
                    intent.putExtra("report_item", Json.encodeToString(GoKollectReportResponse.Result.serializer(), it))
                    startActivity(intent)
                }
                binding.content.container.adapter = goKollectPaymentAdapter
            }
            else -> {
                transactionAdapter = TransactionReportAdapter(mutableListOf(), selectedTransactionType, localStorage){
                    intent.putExtra("transactionType", selectedTransactionType.label)
                    intent.putExtra("transactionStatus", selectedTransactionStatus.value.label)
                    intent.putExtra("report_item", Json.encodeToString(TransactionReport.ReportItem.serializer(), it))
                    startActivity(intent)
                }
                binding.content.container.adapter = transactionAdapter
            }
        }
    }
}