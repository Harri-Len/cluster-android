package com.cluster.screen.cardTransfer

import android.content.Intent
import android.content.SharedPreferences
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.MaterialTheme
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.cluster.R
import com.cluster.Routes
import com.cluster.core.config.InstitutionConfig
import com.cluster.core.data.api.CardTransferService
import com.cluster.core.data.model.Bank
import com.cluster.core.data.model.CardTransferNameInquiryRequest
import com.cluster.core.data.model.CtNameEnquiryResponse
import com.cluster.core.data.model.GetCTFee
import com.cluster.core.data.model.ValidateTransactionPinRequest
import com.cluster.core.data.prefs.LocalStorage
import com.cluster.core.ui.widget.DialogProvider
import com.cluster.core.util.debug
import com.cluster.core.util.debugOnly
import com.cluster.core.util.delegates.getArrayList
import com.cluster.core.util.format
import com.cluster.core.util.getMessage
import com.cluster.core.util.isKotlinNPE
import com.cluster.core.util.safeRunIO
import com.cluster.core.util.toCurrencyFormat
import com.cluster.pos.*
import com.cluster.pos.api.PosApiService
import com.cluster.pos.data.PosPreferences
import com.cluster.pos.printer.PrintJob
import com.cluster.screen.SmallMenuButton
import com.cluster.ui.AppCTButton
import com.cluster.ui.CreditClubAppBar
import com.cluster.ui.DataItem
import com.cluster.ui.ErrorMessage
import com.cluster.ui.GetCTBank
import com.cluster.ui.Loading
import com.cluster.ui.rememberBean
import com.cluster.ui.rememberRetrofitService
import com.cluster.ui.rememberTransactionReference
import com.cluster.utility.FunctionIds
import com.cluster.utility.FunctionUsageTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException
import org.koin.androidx.compose.inject
import java.time.Instant

/**
 * Created by Ifedayo Adekoya <iadekoya@appzonegroup.com> on 21/01/2023.
 * Appzone Ltd
 */

enum class CTTransactionType(val code: String) {
    SAME_BANK_CT("41"),
    OTHER_BANK_CT("42");
}


@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CardTransfer(
    navController: NavController,
    dialogProvider: DialogProvider,
    preferences: SharedPreferences
) {
    FunctionUsageTracker(FunctionIds.CARD_TRANSFER)
    val context = LocalContext.current
    val posApiService: PosApiService by rememberRetrofitService()
    val localStorage: LocalStorage by rememberBean()
    val institutionConfig: InstitutionConfig by rememberBean()
    val config: PosConfig by inject()
    val posPreferences: PosPreferences by inject()
    val parameters: PosParameter by inject()
    val coroutineScope = rememberCoroutineScope()
    var transactionType by remember { mutableStateOf("") }
    var activeJob: Job? by remember { mutableStateOf(null) }
    var loadingMessage by remember { mutableStateOf("") }
    var agentPin by remember { mutableStateOf("") }
    var isSameBank: Boolean? by rememberSaveable { mutableStateOf(null) }
    var isApiCallComplete by remember { mutableStateOf(false) }
    var keyDownloaded: Boolean by remember { mutableStateOf(false) }
    var bank: Bank? by remember(isSameBank) { mutableStateOf(null) }
    var receiverAccountNumber by remember(bank) { mutableStateOf("") }
    var transferAmountString by remember(bank) { mutableStateOf("") }
    var nameEnquiryResponse: CtNameEnquiryResponse? by remember { mutableStateOf(null) }
    val isVerified = nameEnquiryResponse != null
    var narration by remember { mutableStateOf("") }
    var receipt: PrintJob? by remember { mutableStateOf(null) }
    val transactionReference = rememberTransactionReference()
    val accountNumberIsValid = remember(receiverAccountNumber) {
        receiverAccountNumber.isNotBlank() && receiverAccountNumber.length == institutionConfig.bankAccountNumberLength
    }
    var getCTFee: GetCTFee? by remember { mutableStateOf(null) }
    val isCTFeeCalculated = getCTFee != null
    val cardTransferService: CardTransferService by rememberRetrofitService()
    var withdrawalFee by remember { mutableStateOf(0.0) }
    val returnedList = getArrayList("institution_features", preferences);

    val transferAmountIsValid = remember(transferAmountString) {
        with(transferAmountString.toDoubleOrNull()) {
            this != null && this > 0.0
        }
    }

    val transferAmtNotBlank = remember(transferAmountString) { transferAmountString.isNotBlank() }

    val transferAmountIsZero = remember(transferAmountString) {
        with(transferAmountString.toDoubleOrNull()) {
            this != null && this == 0.0
        }
    }

    val transferAmount = remember(transferAmountString) {
        if (transferAmountIsValid) transferAmountString.toDouble() else 0.0
    }
    val formattedTransferAmount = remember(transferAmount, transferAmountIsValid) {
        if (transferAmountIsValid) transferAmount.toCurrencyFormat() else ""
    }
    var errorMessage by remember(receiverAccountNumber, transferAmountString) {
        mutableStateOf("")
    }
    var showConfirmation by remember(nameEnquiryResponse, isSameBank) { mutableStateOf(false) }
    var showAmountPage by remember { mutableStateOf(false) }
    var amountPageSwitcher by remember { mutableStateOf(false) }
    var title = when {
        isSameBank == null -> stringResource(R.string.card_transfer)
        !isVerified -> stringResource(R.string.enter_account)
        showAmountPage -> stringResource(id = R.string.confirm)
        else -> stringResource(R.string.card_transfer)
    }

    val posParameterList: List<PosParameter> by lazy {
        val connectionSequence = sequence {
            if (config.remoteConnectionInfo != InvalidRemoteConnectionInfos) {
                yield(config.remoteConnectionInfo)
            }
            posPreferences.binCardRoutes?.run {
                for (binRoutes in this) {
                    for (route in binRoutes.routes) {
                        yield(route)
                    }
                }
            }
        }

        return@lazy connectionSequence
            .distinctBy { "${it.host}:${it.port.toInt()}" }
            .map { it.getParameter(context) }
            .toList()
    }

    val updateBinRoutes: suspend CoroutineScope.() -> Unit = {
        dialogProvider.showProgressBar("Downloading pos settings")
        val (response) = safeRunIO {
            localStorage.authorizationToken?.let {
                posApiService.getCardRoutes(
                    authorization = "Bearer $it"
                )
            }
        }
        dialogProvider.hideProgressBar()
        if (response?.isSuccessful() == true) {
            posPreferences.binCardRoutes = response.data
        }
    }

    suspend fun checkKeysAndParameters() {
        if (posParameterList.isEmpty()) {
            dialogProvider.showError("No routes available")
            return
        }

        val localDate = Instant.now().format("MMdd")
        if (localDate == parameters.updatedAt) return

        dialogProvider.showProgressBar("Downloading Keys")
        for (parameterStore in posParameterList) {
            val (_, error) = safeRunIO {
                parameterStore.downloadKeys()
                parameterStore.downloadParameters()
            }
            if (error != null) {
                dialogProvider.hideProgressBar()
                dialogProvider.showError("Download Failed. ${error.message}")
                parameters.updatedAt = ""
                keyDownloaded = false
                return
            }
        }
        dialogProvider.hideProgressBar()

        parameters.updatedAt = localDate
        keyDownloaded = true
        dialogProvider.showSuccess("Download successful")
    }

    fun checkRequirements() {
        if (config.terminalId.isEmpty()) {
            return dialogProvider.showError("You need a terminal ID to access card functions. Please contact your administrator for assistance") {
                onClose {
                    return@onClose
                }
            }
        }

        if (!posPreferences.hasCardRoutes) {
            return dialogProvider.confirm(
                "We couldn't download some settings",
                "Do you want to retry?"
            ) {
                onSubmit {
                    if (it) {
                        coroutineScope.launch {
                            updateBinRoutes()
                            checkRequirements()
                        }
                    } else navController.popBackStack()
                }
            }
        }

        coroutineScope.launch {
            checkKeysAndParameters()
        }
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
                val nameEnquiryRequest = CardTransferNameInquiryRequest(
                    externalTransactionReference = "${localStorage.deviceNumber}${localStorage.agent?.agentCode}$transactionReference",
                    agentPhoneNumber = localStorage.agentPhone,
                    institutionCode = localStorage.institutionCode,
                    isToRelatedCommercialBank = isSameBank == true,
                    beneficiaryAccountNumber = receiverAccountNumber,
                    beneficiaryInstitutionCode = if (isSameBank == true) localStorage.institutionCode else bank?.bankCode,
                    retrievalReferenceNumber = transactionReference,
                    deviceNumber = localStorage.deviceNumber,
                ).let {
                    if (nameEnquiryResponse == null) it
                    else it.copy(
                        beneficiaryAccountName = nameEnquiryResponse!!.beneficiaryAccountName,
                        beneficiaryBVN = nameEnquiryResponse!!.beneficiaryBVN
                    )
                }

                loadingMessage = "Validating account information"
                val (response, error) = safeRunIO {
                    cardTransferService.ctNameEnquiry(nameEnquiryRequest)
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

                if (!response.data?.status!!) {
                    errorMessage = response.data?.responseMessage ?: "Invalid account number"
                    return@validateAccount
                }

                nameEnquiryResponse = response.data
            }
        }
    val beneficiaryAccountName = nameEnquiryResponse?.beneficiaryAccountName ?: "Unknown Account"

    val validateAgentPin: suspend CoroutineScope.() -> Boolean =
        remember(
            transferAmountString,
            receiverAccountNumber,
            agentPin
        ) {
            validateAgentPin@{
                agentPin = dialogProvider.getAgentPin("Enter Pin") ?: ""
                if (agentPin.isBlank()) {
                    dialogProvider.showErrorAndWait("Pin cannot be empty")
                    return@validateAgentPin false
                }
                if (agentPin.length != 4) {
                    dialogProvider.showErrorAndWait("Agent pin must be 4 digits")
                    return@validateAgentPin false
                }

                val validateTransactionPinRequest = ValidateTransactionPinRequest(
                    pin = agentPin,
                    phoneNumber = localStorage.agentPhone!!,
                    institutionCode = localStorage.institutionCode!!,
                    transactionType = transactionType.toInt()
                )
                dialogProvider.showProgressBar("Validating Agent Pin")
                val (response, error) = safeRunIO {
                    cardTransferService.validateAgentPin(validateTransactionPinRequest)
                }
                dialogProvider.hideProgressBar()
                if (error != null) {
                    if (error is SerializationException || error.isKotlinNPE()) {
                        dialogProvider.showErrorAndWait("Unable to get transaction details")
                        return@validateAgentPin false
                    }
                    dialogProvider.showErrorAndWait(error.getMessage(context))
                    return@validateAgentPin false
                }
                if (response == null) {
                    dialogProvider.showErrorAndWait("No response from server")
                    return@validateAgentPin false
                }
                if (!response.isUssdSuccess()) {
                    dialogProvider.showErrorAndWait(
                        response.message ?: "Agent transaction pin incorrect"
                    )
                    return@validateAgentPin false
                }
                if (response.isUssdSuccess()) {
                    debugOnly {
                        debug("Agent Pin validated successfully.")
                    }
                    return@validateAgentPin true
                }
                return@validateAgentPin true
            }
        }

    LaunchedEffect(!keyDownloaded) {
        checkRequirements()
    }

    LaunchedEffect(receiverAccountNumber) {
        if (accountNumberIsValid && loadingMessage.isBlank() && nameEnquiryResponse == null) {
            validateAccount()
        }
    }

    if (isSameBank == false && bank == null && parameters.managementDataString.isNotBlank()) {
        GetCTBank(
            title = "Select Bank",
            navController = navController,
            popOnSelect = false,
            onResult = { bank = it }
        )
        return
    }

    val isCompleted = remember { mutableStateOf(false) }

    if (isCompleted.value) {
        LaunchedEffect(Unit) {
            navController.navigate(Routes.Home) {
                popUpTo(navController.graph.id) {
                    inclusive = true
                }
            }
        }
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
                    loadingMessage = ""
                    showAmountPage = false
                    amountPageSwitcher = false
                    transferAmountString = ""
                    withdrawalFee = 0.0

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

            if (isSameBank == null && !showConfirmation) {
                item(key = "select-type") {
                        Row(
                        modifier = Modifier
                            .padding(top = 10.dp, start = 16.dp, end = 16.dp)
                            .fillMaxWidth()
                    ) {
                        if (returnedList != null) {
                            if(returnedList.contains(LocalStorage.SAME_BANK_CARD_TRANSFER)) {
                                SmallMenuButton(
                                    text = stringResource(R.string.funds_transfer_same_bank),
                                    icon = R.drawable.funds_transfer_same_bank,
                                    onClick = {
                                        isSameBank = true
                                        transactionType = CTTransactionType.SAME_BANK_CT.code
                                    },
                                    draw = true
                                )

                            }
                            if(returnedList.contains(LocalStorage.OTHER_BANK_CARD_TRANSFER)) {
                                SmallMenuButton(
                                    text = stringResource(R.string.other_bank),
                                    icon = R.drawable.ic_bank_building,
                                    onClick = {
                                        isSameBank = false
                                        transactionType = CTTransactionType.OTHER_BANK_CT.code
                                    },
                                )
                            }
                        }
                        else{
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ){
                                Text(
                                    text = "No Transfer features available",
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = TextAlign.Center,
                                    fontSize = 20.sp
                                )
                            }
                        }
                    }
                }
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


            if (isSameBank != null && !showConfirmation && !showAmountPage) {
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
                    item(key = "narration") {
                        OutlinedTextField(
                            value = narration,
                            onValueChange = { narration = it },
                            label = { Text(text = "Narration") },
                            keyboardOptions = KeyboardOptions.Default.copy(keyboardType = KeyboardType.Text),
                            singleLine = true,
                            modifier = Modifier
                                .padding(top = 16.dp, start = 16.dp, end = 16.dp)
                                .fillMaxWidth(),
                        )
                    }
                }
            }

            if (showAmountPage && !amountPageSwitcher) {
                item(key = "transfer-amount") {
                    OutlinedTextField(
                        label = { Text(text = "Transfer Amount") },
                        value = transferAmountString,
                        keyboardOptions = KeyboardOptions.Default.copy(keyboardType = KeyboardType.Number),
                        onValueChange = {
                            transferAmountString = it
                            if (it.length > 2) {
                                coroutineScope.launch {
                                    isApiCallComplete = false
                                    errorMessage = ""
                                    val (response, error) = safeRunIO {
                                        cardTransferService.getCardTransferFee(
                                            institutionCode = localStorage.institutionCode!!,
                                            phoneNumber = localStorage.agentPhone!!,
                                            amount = it,
                                            transactionType = transactionType
                                        )
                                    }
                                    if (error != null) {
                                        if (error is SerializationException || error.isKotlinNPE()) {
                                            errorMessage = "Unable to get transaction details"
                                            return@launch
                                        }
                                        errorMessage = error.getMessage(context)
                                    }
                                    if (response == null) {
                                        errorMessage = "No response from server"
                                        return@launch
                                    }
                                    if (!response.isUssdSuccess()) {
                                        errorMessage = response.message ?: "Invalid amount"
                                    }
                                    if (!response.isUssdSuccess()) {
                                        errorMessage = response.message!!
                                        return@launch
                                    }
                                    getCTFee = response.data
                                    isApiCallComplete = true
                                }
                            }
                        },
                        maxLines = 1,
                        modifier = Modifier
                            .padding(top = 16.dp, start = 16.dp, end = 16.dp)
                            .fillMaxWidth(),
                        singleLine = true,
                    )
                }
                if (transferAmountIsZero) {
                    errorMessage = "Invalid amount entered. Amount cannot be zero"
                }

                if (transferAmtNotBlank) {
                    if (transferAmountString.contains(".")) {
                        if (transferAmountString.substringAfter(".").length > 2) {
                            errorMessage =
                                "Amount can only be in two decimal places. For example NGN123.45"
                        }
                    }
                }

                withdrawalFee = getCTFee?.totalFee ?: 0.0
                if (isCTFeeCalculated) {
                    item("withdrawal-charge") {
                        OutlinedTextField(
                            label = { Text(text = "Transaction Charge") },
                            value = withdrawalFee.toString(),
                            onValueChange = { withdrawalFee.toString() },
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

            if(transferAmountString.isEmpty() || transferAmountString.length <= 2){
                getCTFee = null
            }

            if (showConfirmation) {
                errorMessage = ""
                item(key = "confirm-beneficiary") {
                    DataItem(
                        label = "Beneficiary",
                        value = "${beneficiaryAccountName}, $receiverAccountNumber"
                    )
                }
                item(key = "confirm-bank") {
                    DataItem(
                        label = "Beneficiary Bank",
                        value = if (isSameBank == true) localStorage.institutionName
                            ?: stringResource(R.string.funds_transfer_same_bank) else bank?.shortName
                            ?: ""
                    )
                }
                item(key = "confirm-transfer-amount") {
                    DataItem(
                        label = "Transfer Amount",
                        value = "NGN$transferAmountString"
                    )
                }
                item(key = "transfer-fee") {
                    DataItem(
                        label = "Transfer fee",
                        value = withdrawalFee.toCurrencyFormat()
                    )
                }
                item(key = "narration") {
                    DataItem(
                        label = "Narration",
                        value = narration
                    )
                }
            }

            item(key = "error") {
                ErrorMessage(errorMessage)
            }
        }

        val isLengthOfValueLessThanTwo = remember(transferAmountString) {
            transferAmountString.contains(".") || transferAmountString.substringAfter(".").length > 2
        }

        if ((loadingMessage.isBlank() && accountNumberIsValid)) {
            AppCTButton(
                onClick = {
                    activeJob = coroutineScope.launch {
                        if (!showAmountPage)
                            showAmountPage = true
                        else if (!showConfirmation) {
                            showConfirmation = true
                            amountPageSwitcher = true
                            title = "Confirm"
                        } else {
                            if (!validateAgentPin()) return@launch
                            val intent = Intent(context, CardTransferActivity::class.java)
                            intent.apply {
                                putExtra("transferAmount", transferAmountString)
                                putExtra("beneficiaryAccountName", beneficiaryAccountName)
                                putExtra("beneficiaryAccountNumber", receiverAccountNumber)
                                putExtra(
                                    "beneficiaryBankName",
                                    if (isSameBank == true) localStorage.institutionName
                                        ?: R.string.funds_transfer_same_bank else bank?.shortName
                                )
                                putExtra("narration", narration)
                                putExtra(
                                    "bankCode",
                                    if (isSameBank == true) localStorage.institutionCode else bank?.bankCode
                                )
                                putExtra("transactionCharge", withdrawalFee.toString())
                                putExtra("agentPin", agentPin)
                            }
                            context.startActivity(intent)
                            isCompleted.value = true
                        }
                    }
                },
                isEnabled = when {
                    showAmountPage -> (!((transferAmountIsZero || !transferAmtNotBlank) || !isLengthOfValueLessThanTwo || errorMessage.isNotBlank()) && isCTFeeCalculated && isApiCallComplete)
                    beneficiaryAccountName == "Unknown Account" -> false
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
