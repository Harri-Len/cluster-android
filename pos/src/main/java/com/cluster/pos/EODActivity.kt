package com.cluster.pos

import android.app.DatePickerDialog
import android.os.Build
import android.os.Bundle
import android.view.ContextThemeWrapper
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Button
import androidx.compose.material.Card
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Scaffold
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.TopAppBar
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.rememberScaffoldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.capitalize
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.cluster.core.data.prefs.LocalStorage.Companion.CARD_WITHDRAWAL
import com.cluster.core.data.prefs.LocalStorage.Companion.JSON_STORAGE
import com.cluster.core.data.prefs.LocalStorage.Companion.USER_TYPE
import com.cluster.core.util.delegates.retrieveHashMap
import com.cluster.core.util.delegates.toUserTypeName
import com.cluster.core.util.format
import com.cluster.core.util.toCurrencyFormat
import com.cluster.pos.command.eodReceipt
import com.cluster.pos.command.printBatchTransactions
import com.cluster.pos.command.printReceipt
import com.cluster.pos.databinding.PosEodLayoutBinding
import com.cluster.pos.extension.isSuccessful
import com.cluster.pos.extension.transactionAmount4
import com.cluster.pos.helpers.CardTransactionStatusCodeConverter
import com.cluster.pos.helpers.EODReportStatusCodeConverter
import com.cluster.pos.models.FinancialTransaction
import com.cluster.ui.dataBinding
import com.cluster.ui.theme.CreditClubTheme
import com.google.accompanist.insets.ProvideWindowInsets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.replay
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Date
import java.util.Locale

@RequiresApi(Build.VERSION_CODES.O)
class EODActivity: PosActivity(R.layout.pos_eod_layout) {
    private val binding by dataBinding<PosEodLayoutBinding>()
    private var localDate = mutableStateOf(LocalDate.now())
    private var transactions = MutableStateFlow<List<FinancialTransaction>>(emptyList())
    private val sharedPreferences by lazy { getSharedPreferences(JSON_STORAGE, 0) }
    private val selectedDate = mutableStateOf(Calendar.getInstance())
    private var formattedDate = mutableStateOf(formatDate(selectedDate.value.time))
    private val formatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")

    private val datePickerDialog = mutableStateOf<DatePickerDialog?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        binding.composeView.setContent {
            CreditClubTheme {
                LaunchedEffect(formattedDate.value) {
                    CoroutineScope(Dispatchers.IO + SupervisorJob()).launch {
                        val zoneOffset = ZoneOffset.of("+0100")
                        localDate.value = LocalDate.parse(formattedDate.value, formatter)
                        val from: Instant = localDate.value.atStartOfDay().toInstant(zoneOffset)
                        val to: Instant = localDate.value.plusDays(1).atStartOfDay().toInstant(zoneOffset)
                        transactions.emit(posDatabase.financialTransactionDao().findAllInRange(from = from, to = to))
                    }
                }
                val dbTransaction = transactions.collectAsState(initial = emptyList())
                ProvideWindowInsets {
                    Scaffold(
                        scaffoldState = rememberScaffoldState(),
                        topBar = {
                            TopAppBar(
                                title = { Text(stringResource(id = R.string.end_of_day)) },
                                navigationIcon = {
                                    IconButton(
                                        onClick = { onBackPressedDispatcher.onBackPressed() }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.ArrowBack,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                },
                                elevation = 0.dp
                            )
                        },
                        content = { paddingValues ->
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(paddingValues)
                                    .background(Color(0xFFE8EBF0)),
                            ) {
                                DateFilter()
                                if(dbTransaction.value.isEmpty()) {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = stringResource(id = R.string.no_transactions),
                                            fontSize = 22.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                } else  {
                                    EndOfDayItem (
                                        transactions = dbTransaction.value
                                    )
                                }
                            }
                        },
                        bottomBar = {
                            if(dbTransaction.value.isNotEmpty()){
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(13.dp)
                                        .background(Color(0xFFE8EBF0))
                                ) {
                                    Button(
                                        onClick = {
                                            if(dbTransaction.value.size > 20) {
                                                dialogProvider.confirm(
                                                    title = "Confirm",
                                                    subtitle = "There are ${dbTransaction.value.size} transactions. The printing would be done in batches of 20. Do you want to continue ?"
                                                ){
                                                    onSubmit {
                                                        if(it) {
                                                            mainScope.launch {
                                                                printBatchTransactions(sharedPreferences,dbTransaction.value,localDate.value,printer,dialogProvider)
                                                            }
                                                        }
                                                    }
                                                    onClose {
                                                        dialogProvider.cancelDialogProvider()
                                                    }
                                                }
                                            } else {
                                                val receipt = eodReceipt(sharedPreferences = sharedPreferences, localDate = localDate.value, transactions = dbTransaction.value)
                                                mainScope.launch {
                                                    printReceipt(printer, dialogProvider, receipt)
                                                }
                                            }
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(50.dp)
                                            .clip(RoundedCornerShape(20.dp))
                                    ) {
                                        Text(
                                            text = stringResource(id = R.string.print_eod),
                                            fontSize = 16.sp,
                                            fontFamily = FontFamily(
                                                Font(R.font.inter_regular, FontWeight.Normal)
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    )
                }
            }
        }
    }

    @Composable
    private fun DateFilter(){
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(13.dp),
        ) {
            Row(
                modifier = Modifier
                    .background(
                        MaterialTheme.colors.surface.copy(alpha = 0f),
                        shape = RoundedCornerShape(8.dp)
                    )
                    .height(60.dp)
                    .fillMaxWidth()
                    .border(
                        width = 1.dp,
                        color = Color.Black,
                        shape = RoundedCornerShape(8.dp)
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formattedDate.value,
                    fontSize = 18.sp,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 16.dp),
                    textAlign = TextAlign.Start,
                    color = Color.Black
                )

                IconButton(
                    onClick = {
                        showDatePicker()
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.DateRange,
                        contentDescription = stringResource(id = R.string.select_date),
                        tint = Color.Black
                    )
                }
            }
        }
    }

    private fun showDatePicker() {
        val today = Calendar.getInstance()
        val threeMonthsAgo = Calendar.getInstance().apply {
            add(Calendar.MONTH, -3)
        }
        val dialog = DatePickerDialog(
            ContextThemeWrapper(this@EODActivity, R.style.DatePickerDialogTheme),
            { _, year, month, dayOfMonth ->
                selectedDate.value.set(year, month, dayOfMonth)
                formattedDate.value = formatDate(selectedDate.value.time)
            },
            selectedDate.value.get(Calendar.YEAR),
            selectedDate.value.get(Calendar.MONTH),
            selectedDate.value.get(Calendar.DAY_OF_MONTH)
        )
        dialog.datePicker.minDate = threeMonthsAgo.timeInMillis
        dialog.datePicker.maxDate = today.timeInMillis

        datePickerDialog.value = dialog
        dialog.show()
    }

    @Composable
    private fun EndOfDayItem(
        transactions: List<FinancialTransaction>
    ) {
        val retrievedFeatureCodeAndUserType = retrieveHashMap(pref = sharedPreferences, prefKey = USER_TYPE)
        var totalEODAmount = 0.0
        var totalSuccessfulAmount = 0.0
        val totalFailedCount = transactions.count { it.isoMsg.isSuccessful.not() }
        val totalSuccessfulCount = transactions.count { it.isoMsg.isSuccessful }

        for(transaction in transactions) {
            val iso = transaction.isoMsg
            val transactionAmount = iso.transactionAmount4?.toDoubleOrNull()?.div(100.0) ?: 0.0
            totalEODAmount += transactionAmount
            if (iso.isSuccessful) {
                totalSuccessfulAmount += transactionAmount
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(13.dp)
        ) {
            item {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ){
                    Text(
                        text = "End of Day receipt ${formattedDate.value}",
                        fontFamily = FontFamily(
                            Font(R.font.inter_regular, FontWeight.SemiBold)
                        ),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Card(
                    modifier = Modifier
                        .fillMaxSize(),
                    shape = RoundedCornerShape(12.dp),
                    backgroundColor = colorResource(id = R.color.unreadColor)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        RowItem(item = "Total transaction value", itemValue = totalEODAmount.toCurrencyFormat())
                        RowItem(item = "Total transaction count", itemValue = "${transactions.size}")
                        RowItem(item = "Total successful count", itemValue = "$totalSuccessfulCount")
                        RowItem(item = "Total successful value", itemValue = totalSuccessfulAmount.toCurrencyFormat())
                        RowItem(item = "Total failed count", itemValue = "$totalFailedCount")
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
            }

            items(transactions, key = { it.rrn }) { transaction ->
                Card(
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(12.dp),
                    backgroundColor = colorResource(id = R.color.white)
                ) {
                    var transactionType = transaction.type
                    if(transactionType == "PURCHASE") {
                        if(retrievedFeatureCodeAndUserType.containsKey(CARD_WITHDRAWAL)) {
                            val userType = retrievedFeatureCodeAndUserType[CARD_WITHDRAWAL]
                            transactionType = userType.toUserTypeName()
                        }
                    }
                    Column(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        RowItem(item = "Time", itemValue = transaction.createdAt.format("dd/MM/yyyy hh:mm a", "+0100"))
                        RowItem(item = "Type", itemValue = transactionType)
                        RowItem(item = "PAN", itemValue = transaction.pan)
                        RowItem(item = "Amount", itemValue = "${transaction.isoMsg.transactionAmount4?.toDoubleOrNull()?.div(100.0)?.toCurrencyFormat() ?: 0.0}")
                        RowItem(item = "RRN", itemValue = transaction.rrn)
                        RowItem(item = "Status", itemValue = if(transaction.isoMsg.isSuccessful) "APPROVED" else if (transaction.transmissionErrorResponse.isNotEmpty()) EODReportStatusCodeConverter[transaction.transmissionErrorResponse] ?: "PENDING" else "DECLINED")
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }

    private fun formatDate(date: Date): String {
        val calendar = Calendar.getInstance().apply { time = date }
        return String.format(
            "%02d/%02d/%d",
            calendar.get(Calendar.DAY_OF_MONTH),
            calendar.get(Calendar.MONTH) + 1,
            calendar.get(Calendar.YEAR)
        )
    }

    @Composable
    fun RowItem(
        item : String,
        itemValue : String
    ){
        Row(
            modifier = Modifier
                .padding(10.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ){
            Text(
                text=item,
                fontFamily = FontFamily(
                    Font(R.font.inter_regular, FontWeight.Normal)
                ),
                fontSize = 14.sp,
                fontWeight = FontWeight.Normal,
                textAlign = TextAlign.Start,
                modifier = Modifier
                    .padding(start=10.dp, end=10.dp)
            )

            Text(
                text=itemValue,
                fontFamily = FontFamily(
                    Font(R.font.inter_regular, FontWeight.SemiBold)
                ),
                fontSize = 14.sp,
                textAlign = TextAlign.End,
                modifier = Modifier
                    .padding(end=10.dp)
                ,
                color = colorResource(id = R.color.colorPrimary)
            )
        }
    }

}

