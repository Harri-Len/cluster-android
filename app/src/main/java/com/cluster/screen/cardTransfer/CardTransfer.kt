package com.cluster.screen.cardTransfer

import android.content.Intent
import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.cluster.R
import com.cluster.core.config.InstitutionConfig
import com.cluster.core.data.api.CardTransferService
import com.cluster.core.data.api.FundsTransferService
import com.cluster.core.data.model.Bank
import com.cluster.core.data.model.GetCTFee
import com.cluster.core.data.prefs.LocalStorage
import com.cluster.core.data.request.FundsTransferRequest
import com.cluster.core.data.response.NameEnquiryResponse
import com.cluster.core.ui.CreditClubFragment
import com.cluster.core.ui.widget.DialogProvider
import com.cluster.core.util.*
import com.cluster.pos.CardTransferActivity
import com.cluster.pos.printer.PrintJob
import com.cluster.ui.*
import com.cluster.utility.FunctionIds
import com.cluster.utility.FunctionUsageTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException

/**
 * Created by Ifedayo Adekoya <iadekoya@appzonegroup.com> on 21/01/2023.
 * Appzone Ltd
 */

private const val FUNDS_TRANSFER_AUTH_TOKEN = "95C1D8B4-7589-4F70-8F20-473E89FB5F01"

@Composable
fun CardTransfer(
    navController: NavController,
    dialogProvider: DialogProvider
) {
    FunctionUsageTracker(FunctionIds.CARD_TRANSFER)
    val context = LocalContext.current
    val fundsTransferService: FundsTransferService by rememberRetrofitService()
    val localStorage: LocalStorage by rememberBean()
    val institutionConfig: InstitutionConfig by rememberBean()
    val coroutineScope = rememberCoroutineScope()
    var activeJob: Job? by remember { mutableStateOf(null) }
    var loadingMessage by remember { mutableStateOf("") }
    var agentPin by remember{ mutableStateOf("") }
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
    var receipt: PrintJob? by remember { mutableStateOf(null) }
    val transactionReference = rememberTransactionReference()
    val accountNumberIsValid = remember(receiverAccountNumber) {
        receiverAccountNumber.isNotBlank() && receiverAccountNumber.length == institutionConfig.bankAccountNumberLength
    }
    var getCTFee : GetCTFee? by remember { mutableStateOf(null) }
    val isCTFeeCalculated = getCTFee != null
    val cardTransferService : CardTransferService by rememberRetrofitService()
    var withdrawalFee = remember{ mutableStateOf(0.0) }

    val amountIsValid = remember(withdrawalAmountString) {
        with(withdrawalAmountString.toDoubleOrNull()) {
            this != null && this > 0.0
        }
    }
    val transactionAmountIsValid = remember(transferAmountString, withdrawalAmountString){
        with(transferAmountString.toDoubleOrNull()){
            this != null && this > 0.0 && this < (withdrawalAmountString.toDoubleOrNull() ?: 0.0 )
        }
    }
    val transferAmountIsValid = remember(transferAmountString){
        with(transferAmountString.toDoubleOrNull()){
            this != null && this > 0.0
        }
    }
    val transferAmountIsZero = remember(transferAmountString){
        with(transferAmountString.toDoubleOrNull()){
            this != null && this == 0.0
        }
    }
    val withdrawalAmountIsZero = remember(withdrawalAmountString){
        with(withdrawalAmountString.toDoubleOrNull()){
            this != null && this == 0.0
        }
    }
    val withdrawalAmount = remember(withdrawalAmountString) {
        if (amountIsValid) withdrawalAmountString.toDouble() else 0.0
    }
    val transferAmount = remember(transferAmountString) {
        if (transferAmountIsValid) transferAmountString.toDouble() else 0.0
    }
    val formattedWithdrawalAmount = remember(withdrawalAmount, amountIsValid) {
        if (amountIsValid) withdrawalAmount.toCurrencyFormat() else ""
    }
    val formattedTransferAmount = remember(transferAmount, transferAmountIsValid){
        if(transferAmountIsValid) transferAmount.toCurrencyFormat() else ""
    }
    var errorMessage by remember(receiverAccountNumber, withdrawalAmountString, transferAmountString) {
        mutableStateOf("")
    }
    var showConfirmation by remember { mutableStateOf(false) }
    var showAmountPage by remember{ mutableStateOf(false) }
    var amountPageSwitcher by remember{ mutableStateOf(false) }
    var title = when {
        !isVerified -> stringResource(R.string.enter_account)
        showAmountPage -> stringResource(id = R.string.confirm)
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
    
    val validateAgentPin: suspend CoroutineScope.() -> Boolean =
        remember(agentPin){
            validateAgentPin@{
                agentPin = dialogProvider.getAgentPin("Enter Pin") ?: ""
                if(agentPin.isBlank()){
                    dialogProvider.showErrorAndWait("Pin cannot be empty")
                    return@validateAgentPin false
                }
                if(agentPin.length != 4){
                    dialogProvider.showErrorAndWait("Agent pin must be 4 digits")
                    return@validateAgentPin false
                }

                dialogProvider.showProgressBar("Validating Agent Pin")
                val (response, error) = safeRunIO {
                    cardTransferService.validateAgentPin(
                        pin = agentPin,
                        phoneNumber = localStorage.agentPhone!!,
                        institutionCode = localStorage.institutionCode!!
                    )
                }
                dialogProvider.hideProgressBar()
                if(error != null){
                    if (error is SerializationException || error.isKotlinNPE()) {
                        errorMessage = "Unable to get transaction details"
                        return@validateAgentPin false
                    }
                    errorMessage = error.getMessage(context)
                }
                if(response == null){
                    errorMessage = "No response from server"
                    return@validateAgentPin false
                }
                if(response.isUssdSuccess()){
                    debugOnly {
                        debug("Agent Pin validated successfully.")
                    }
                    return@validateAgentPin true
                }
                return@validateAgentPin true
            }
        }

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
                        onValueChange = {
                            withdrawalAmountString = it
                            if(it.length > 2){
                                coroutineScope.launch {
                                    errorMessage = ""
                                    val(response, error) = safeRunIO {
                                        cardTransferService.getCardTransferFee(
                                            institutionCode = localStorage.institutionCode!!,
                                            phoneNumber = localStorage.agentPhone!!,
                                            amount = it
                                        )
                                    }
                                    if(error != null){
                                        if (error is SerializationException || error.isKotlinNPE()) {
                                            errorMessage = "Unable to get transaction details"
                                            return@launch
                                        }
                                        errorMessage = error.getMessage(context)
                                    }
                                    if(response == null){
                                        errorMessage = "No response from server"
                                        return@launch
                                    }
                                    if(!response.isUssdSuccess()){
                                        errorMessage = response.message!!
                                        return@launch
                                    }
                                    getCTFee = response.data
                                }
                            } },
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
                        isError = transferAmountString.isNotBlank() && !transactionAmountIsValid
                    )
                }
                if(transferAmountIsZero || withdrawalAmountIsZero){
                    errorMessage = "Invalid amount entered. Amount cannot be zero"
                }
                if(errorMessage.isBlank() && transferAmountString.isNotBlank() &&
                    transferAmountString != "0" && !transactionAmountIsValid){
                    errorMessage = "Transfer amount cannot be the same or more than withdrawal amount"
                }
                withdrawalFee.value = getCTFee?.totalFee ?: 0.0
                val difference = withdrawalAmount.minus(transferAmount)
                if(errorMessage.isBlank() && difference < withdrawalFee.value){
                    errorMessage = "The difference in the withdrawal and transfer amount must be " +
                            "greater than transaction charge."
                }
                if(isCTFeeCalculated){
                    item("withdrawal-charge"){
                        OutlinedTextField(
                            label = {Text(text = "Transaction Charge")},
                            value = withdrawalFee.value.toString(),
                            onValueChange = {withdrawalFee.value.toString()},
                            keyboardOptions = KeyboardOptions.Default.copy(keyboardType = KeyboardType.Number),
                            enabled = false,
                            maxLines = 1,
                            modifier = Modifier
                                .padding(top = 16.dp, start = 16.dp, end = 16.dp)
                                .fillMaxWidth(),
                            singleLine = true,
                        )
                    }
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
                        value = bank!!.shortName ?: ""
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
        if((loadingMessage.isBlank() && accountNumberIsValid)){
            AppCTButton(
                onClick = {
                    activeJob = coroutineScope.launch {
                        if(!showAmountPage)
                            showAmountPage = true
                        else if(!showConfirmation) {
                            showConfirmation = true
                            amountPageSwitcher = true
                            title = "Confirm"
                        }
                        else {
                            if(!validateAgentPin()) return@launch
                            val intent = Intent(context, CardTransferActivity::class.java)
                            intent.apply {
                                putExtra("transferAmount", transferAmountString)
                                putExtra("withdrawalAmount", withdrawalAmountString)
                                putExtra("beneficiaryAccountName", beneficiaryAccountName)
                                putExtra("beneficiaryAccountNumber", receiverAccountNumber)
                                putExtra("beneficiaryBankName", bank!!.name)
                                putExtra("narration", narration)
                                putExtra("bankCode", bank!!.bankCode)
                                putExtra("transactionCharge", withdrawalFee.value.toString())
                                putExtra("agentPin", agentPin)
                            }
                            context.startActivity(intent)
                            //fragment.openPageById(R.id.card_transfer_button)
                        }
                    }
                },
                isEnabled = when {
                    showAmountPage -> !(transferAmountIsZero || withdrawalAmountIsZero || !transactionAmountIsValid)
                    else -> true
                } as Boolean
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
