package com.cluster.screen.cardTransfer

import android.content.Intent
import android.content.SharedPreferences
import android.util.Log
import androidx.annotation.DrawableRes
import androidx.appcompat.content.res.AppCompatResources
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.cluster.R
import com.cluster.core.config.InstitutionConfig
import com.cluster.core.data.ClusterObjectBox
import com.cluster.core.data.TRANSACTIONS_CLIENT
import com.cluster.core.data.api.FundsTransferService
import com.cluster.core.data.model.Bank
import com.cluster.core.data.model.PendingTransaction
import com.cluster.core.data.prefs.LocalStorage
import com.cluster.core.data.request.FundsTransferRequest
import com.cluster.core.data.response.NameEnquiryResponse
import com.cluster.core.data.response.RetryPolicy
import com.cluster.core.type.TransactionType
import com.cluster.core.ui.widget.DialogProvider
import com.cluster.core.util.*
import com.cluster.core.util.delegates.defaultJson
import com.cluster.core.util.delegates.getArrayList
import com.cluster.pos.printer.PrintJob
import com.cluster.receipt.fundsTransferReceipt
import com.cluster.screen.ReceiptDetails
import com.cluster.ui.*
import io.objectbox.Box
import io.objectbox.kotlin.boxFor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException
import java.time.Instant
import java.util.*
import kotlin.math.roundToInt

private const val FUNDS_TRANSFER_AUTH_TOKEN = "95C1D8B4-7589-4F70-8F20-473E89FB5F01"

@Composable
fun CardTransfer(
    navController: NavController,
    dialogProvider: DialogProvider,
    preferences: SharedPreferences
) {
    val context = LocalContext.current
    val fundsTransferService: FundsTransferService by rememberRetrofitService()
    val fundsTransferTransactionService: FundsTransferService by rememberRetrofitService(
        TRANSACTIONS_CLIENT
    )
    val localStorage: LocalStorage by rememberBean()
    val institutionConfig: InstitutionConfig by rememberBean()

    val coroutineScope = rememberCoroutineScope()
    var activeJob: Job? by remember { mutableStateOf(null) }

    var loadingMessage by remember { mutableStateOf("") }
    var isSameBank: Boolean? by rememberSaveable { mutableStateOf(null) }
    var bank: Bank? by remember(isSameBank) { mutableStateOf(null) }
    var receiverAccountNumber by remember(bank) { mutableStateOf("") }
    var withdrawalAmountString by remember(bank) { mutableStateOf("") }
    var transferAmountString by remember(bank) { mutableStateOf("") }
    var nameEnquiryResponse: NameEnquiryResponse? by remember(bank, receiverAccountNumber) {
        mutableStateOf(null)
    }
    val isVerified = nameEnquiryResponse != null
    var narration by remember { mutableStateOf("") }
    var agentPin by remember { mutableStateOf("") }
    var receipt: PrintJob? by remember { mutableStateOf(null) }
    val transactionReference = rememberTransactionReference()
    val accountNumberIsValid = remember(receiverAccountNumber) {
        receiverAccountNumber.isNotBlank() && receiverAccountNumber.length == institutionConfig.bankAccountNumberLength
    }

    val amountIsValid = remember(withdrawalAmountString) {
        with(withdrawalAmountString.toDoubleOrNull()) {
            this != null && this > 0.0
        }
    }
    val transferAmountIsValid = remember(transferAmountString){
        with(transferAmountString.toDoubleOrNull()){
            this != null && this > 0.0
        }
    }
    val withdrawalAmount = remember(withdrawalAmountString) { if (amountIsValid) withdrawalAmountString.toDouble() else 0.0 }
    val transferAmount = remember(transferAmountString) {if (transferAmountIsValid) transferAmountString.toDouble() else 0.0}
    val formattedWithdrawalAmount = remember(withdrawalAmount, amountIsValid) {
        if (amountIsValid) withdrawalAmount.toCurrencyFormat() else ""
    }
    val formattedTransferAmount = remember(transferAmount, transferAmountIsValid){
        if(transferAmountIsValid) transferAmount.toCurrencyFormat() else ""
    }
    var errorMessage by remember(receiverAccountNumber, withdrawalAmountString, transferAmountString) {
        mutableStateOf("")
    }
    var showConfirmation by remember(nameEnquiryResponse, isSameBank) { mutableStateOf(false) }
    var showAmountPage by remember{ mutableStateOf(false) }
    var amountPageSwitcher by remember{ mutableStateOf(false) }
    val title = when {
        !isVerified -> stringResource(R.string.enter_account)
        showAmountPage -> stringResource(id = R.string.enter_amount)
        showConfirmation -> stringResource(R.string.confirm)
        else -> stringResource(R.string.card_transfer)
    }

    val validateAccount: suspend CoroutineScope.() -> Unit =
        remember(
            isSameBank,
            bank,
            receiverAccountNumber,
            transactionReference,
        ) {
            validateAccount@{
                errorMessage = ""
                val nameEnquiryRequest = FundsTransferRequest(
                    agentCode = localStorage.agent?.agentCode,
                    agentPhoneNumber = localStorage.agentPhone,
                    institutionCode = localStorage.institutionCode,
                    authToken = FUNDS_TRANSFER_AUTH_TOKEN,
                    isToRelatedCommercialBank = isSameBank == true,
                    externalTransactionReference = transactionReference,
                    geoLocation = localStorage.lastKnownLocation,
                    beneficiaryAccountNumber = receiverAccountNumber,
                    beneficiaryInstitutionCode = bank?.code,
                    retrievalReferenceNumber = transactionReference,
                    deviceNumber = localStorage.deviceNumber,
                )

                loadingMessage = "Validating account information"
                val (response, error) = safeRunIO {
                    fundsTransferService.nameEnquiry(nameEnquiryRequest)
                }
                loadingMessage = ""

                if (error != null) {
                    if (error is SerializationException || error.isKotlinNPE()) {
                        errorMessage = "Invalid account number"
                        return@validateAccount
                    }
                    errorMessage = error.getMessage(context)
                    return@validateAccount
                }

                if (response == null) {
                    errorMessage = "Invalid account number"
                    return@validateAccount
                }

                if (!response.status) {
                    errorMessage = response.responseMessage ?: "Invalid account number"
                    return@validateAccount
                }
                nameEnquiryResponse = response
            }
        }
    val beneficiaryAccountName = nameEnquiryResponse?.beneficiaryAccountName ?: "Unknown Account"

    LaunchedEffect(receiverAccountNumber) {
        if (accountNumberIsValid && loadingMessage.isBlank() && nameEnquiryResponse == null) {
            validateAccount()
        }
    }


    if (isSameBank == null && bank == null) {
        GetBank(
            title = "Select Bank",
            navController = navController,
            popOnSelect = false,
            onResult = { bank = it }
        )
        return
    }


    Column(
        modifier = Modifier
            .background(colorResource(R.color.menuBackground))
            .fillMaxSize(),
    ) {
        CreditClubAppBar(
            title = title,
            onBackPressed = {
                if (isSameBank == null || receipt != null) {
                    navController.popBackStack()
                } else {
                    isSameBank = null
                    bank = null
                    nameEnquiryResponse = null
                    showConfirmation = false
                    receiverAccountNumber = ""
                    narration = ""
                    withdrawalAmountString = ""
                    loadingMessage = ""
                }
            },
        )
        LazyColumn(modifier = Modifier.weight(1f)) {
            if (loadingMessage.isNotBlank()) {
                item(key = "loading") {
                    Loading(
                        message = loadingMessage,
                        onCancel = {
                            activeJob?.cancel()
                            activeJob = null
                            loadingMessage = ""
                        },
                    )
                }
                return@LazyColumn
            }
            if (bank != null && !showConfirmation && !showAmountPage) {
                item(key = "bank") {
                    OutlinedTextField(
                        label = { Text(text = "Bank") },
                        value = bank!!.name ?: bank!!.shortName ?: "",
                        enabled = false,
                        onValueChange = { },
                        modifier = Modifier
                            .padding(top = 16.dp, start = 16.dp, end = 16.dp)
                            .fillMaxWidth(),
                        singleLine = true,
                    )
                }
            }
            if (isSameBank == null && !showConfirmation && !showAmountPage) {
                item(key = "account-number") {
                    OutlinedTextField(
                        label = { Text(text = "Recipient Account Number") },
                        value = receiverAccountNumber,
                        enabled = !isVerified,
                        onValueChange = {
                            val maxLength = institutionConfig.bankAccountNumberLength
                            if (it.length <= maxLength) {
                                receiverAccountNumber = it
                            }
                        },
                        keyboardOptions = KeyboardOptions.Default.copy(keyboardType = KeyboardType.Phone),
                        modifier = Modifier
                            .padding(top = 16.dp, start = 16.dp, end = 16.dp)
                            .fillMaxWidth(),
                        singleLine = true,
                        trailingIcon = {
                            if (accountNumberIsValid && !isVerified) {
                                IconButton(
                                    onClick = {
                                        activeJob = coroutineScope.launch { validateAccount() }
                                    },
                                ) {
                                    Icon(
                                        Icons.Outlined.Search,
                                        contentDescription = null,
                                        tint = MaterialTheme.colors.onSurface.copy(0.52f)
                                    )
                                }
                            }
                        },
                    )
                }
                if (isVerified && !showConfirmation && !showAmountPage) {
                    item(key = "account-name") {
                        OutlinedTextField(
                            label = { Text(text = "Beneficiary Name") },
                            value = beneficiaryAccountName,
                            enabled = false,
                            onValueChange = { },
                            modifier = Modifier
                                .padding(top = 16.dp, start = 16.dp, end = 16.dp)
                                .fillMaxWidth(),
                            singleLine = true,
                        )
                    }
                }
            }
            if (nameEnquiryResponse != null && !showConfirmation && !showAmountPage) {
                item(key = "narration") {
                    OutlinedTextField(
                        value = narration,
                        onValueChange = { narration = it },
                        label = { Text(text = "Narration") },
                        maxLines = 1,
                        singleLine = true,
                        modifier = Modifier
                            .padding(top = 16.dp, start = 16.dp, end = 16.dp)
                            .fillMaxWidth(),
                    )
                }
            }

            if(showAmountPage && !amountPageSwitcher){
                item(key = "withdrawal-amount") {
                    OutlinedTextField(
                        label = { Text(text = "Withdrawal Amount") },
                        value = withdrawalAmountString,
                        keyboardOptions = KeyboardOptions.Default.copy(keyboardType = KeyboardType.Number),
                        onValueChange = { withdrawalAmountString = it },
                        maxLines = 1,
                        modifier = Modifier
                            .padding(top = 16.dp, start = 16.dp, end = 16.dp)
                            .fillMaxWidth(),
                        singleLine = true,
                    )
                }
                item(key = "transfer-amount") {
                    OutlinedTextField(
                        label = { Text(text = "Transfer Amount") },
                        value = transferAmountString,
                        keyboardOptions = KeyboardOptions.Default.copy(keyboardType = KeyboardType.Number),
                        onValueChange = { transferAmountString = it },
                        maxLines = 1,
                        modifier = Modifier
                            .padding(top = 16.dp, start = 16.dp, end = 16.dp)
                            .fillMaxWidth(),
                        singleLine = true,
                    )
                }
            }

            if (showConfirmation) {
                item(key = "confirm-beneficiary") {
                    DataItem(
                        label = "Beneficiary",
                        value = "${beneficiaryAccountName}, $receiverAccountNumber"
                    )
                }
                item(key = "confirm-bank") {
                    DataItem(
                        label = "Beneficiary Bank",
                        value =  bank!!.shortName ?: ""
                    )
                }
                item(key = "confirm-withdrawal-amount") {
                    DataItem(label = "Withdrawal Amount", value = formattedWithdrawalAmount)
                }
                item(key = "confirm-transfer-amount") {
                    DataItem(label = "Transfer Amount", value = formattedTransferAmount)
                }
                item(key = "narration") {
                    DataItem(label = "Narration", value = narration)
                }
            }

            item(key = "error") {
                ErrorMessage(errorMessage)
            }
        }
        if(loadingMessage.isBlank() && accountNumberIsValid){
            AppButton(
                onClick = {
                    activeJob = coroutineScope.launch {
                        if(!showAmountPage)
                            showAmountPage = true
                        else if(!showConfirmation) {
                            showConfirmation = true
                            amountPageSwitcher = true
                        }
                        else {
                            //navController.navigate(R.id.action_to_chargeback)
                        }
                    }
                }
            ) {
                Text(
                    text = when {
                        showConfirmation -> stringResource(id = R.string.confirm)
                        showAmountPage -> stringResource(R.string.continue_)
                        isVerified -> stringResource(R.string.continue_)
                        else -> stringResource(R.string.validate_account)
                    }
                )
            }
        }
    }
}
