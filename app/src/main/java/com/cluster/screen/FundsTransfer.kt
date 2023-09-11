package com.cluster.screen

import android.content.SharedPreferences
import androidx.annotation.DrawableRes
import androidx.appcompat.content.res.AppCompatResources
import androidx.compose.foundation.*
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.cluster.R
import com.cluster.authentication.AuthenticationServiceRepository
import com.cluster.authentication.getOTP
import com.cluster.core.config.InstitutionConfig
import com.cluster.core.data.ClusterObjectBox
import com.cluster.core.data.TRANSACTIONS_CLIENT
import com.cluster.core.data.api.AuthService
import com.cluster.core.data.api.AuthenticationService
import com.cluster.core.data.api.FundsTransferService
import com.cluster.core.data.api.StaticService
import com.cluster.core.data.model.AgentSettingsRequests
import com.cluster.core.data.model.Bank
import com.cluster.core.data.model.PendingTransaction
import com.cluster.core.data.prefs.LocalStorage
import com.cluster.core.data.request.BalanceEnquiryRequest
import com.cluster.core.data.request.FundsTransferRequest
import com.cluster.core.data.request.GetFTFee
import com.cluster.core.data.response.GetTransactionLimitResponse
import com.cluster.core.data.response.NameEnquiryResponse
import com.cluster.core.data.response.RetryPolicy
import com.cluster.core.type.TransactionType
import com.cluster.core.ui.widget.DialogProvider
import com.cluster.core.util.*
import com.cluster.core.util.delegates.defaultJson
import com.cluster.core.util.delegates.getArrayList
import com.cluster.pos.printer.PrintJob
import com.cluster.receipt.fundsTransferReceipt
import com.cluster.ui.*
import io.objectbox.Box
import io.objectbox.kotlin.boxFor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException
import java.time.Instant
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import java.util.*
import kotlin.math.roundToInt

private const val FUNDS_TRANSFER_AUTH_TOKEN = "95C1D8B4-7589-4F70-8F20-473E89FB5F01"

@Composable
fun FundsTransfer(
    navController: NavController,
    dialogProvider: DialogProvider,
    preferences: SharedPreferences
) {
    val context = LocalContext.current
    val fundsTransferService: FundsTransferService by rememberRetrofitService()
    val staticService : StaticService by rememberRetrofitService()
    val authService: AuthService by rememberRetrofitService()
    val fundsTransferTransactionService: FundsTransferService by rememberRetrofitService(
        TRANSACTIONS_CLIENT
    )
    val authenticationService : AuthenticationService by rememberRetrofitService()
    var otpString by remember{mutableStateOf("")}
    var otpToken by remember{mutableStateOf("")}
    var fundsTransferToken by remember{mutableStateOf("")}
    val correlationId by remember{mutableStateOf(UUID.randomUUID().toString())}
    var isOtpDialogOpen by remember {mutableStateOf(false)}
    val authRepo = AuthenticationServiceRepository(authenticationService)

    val scrollState = rememberScrollState()
    val localStorage: LocalStorage by rememberBean()
    val institutionConfig: InstitutionConfig by rememberBean()

    val coroutineScope = rememberCoroutineScope()
    var activeJob: Job? by remember { mutableStateOf(null) }

    var loadingMessage by remember { mutableStateOf("") }
    var isSameBank: Boolean? by rememberSaveable { mutableStateOf(null) }
    var bank: Bank? by remember(isSameBank) { mutableStateOf(null) }
    var receiverAccountNumber by remember(bank) { mutableStateOf("") }
    var amountString by remember(bank) { mutableStateOf("") }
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

    //calculate the transfer fee
    var getFTFee : GetFTFee? by remember { mutableStateOf(null) }
    var isFTFeeCalculated = getFTFee != null
    var transferFee by remember{ mutableStateOf(0.0) }

    //Get transaction limit variables
    var getTransactionLimitResponse : GetTransactionLimitResponse? by remember{ mutableStateOf(null) }
    var isLimitRetrieved = getTransactionLimitResponse != null
    var transactionLimit by remember{ mutableStateOf(0.0) }
    var cumulativeLimit by remember{ mutableStateOf(0.0) }
    var currentTransactionValue by remember{ mutableStateOf(0.0) }
    var remainingDailyLimit by remember{ mutableStateOf(0.0) }

    //Check the features for Funds transfer in the shared preference
    val returnedList = getArrayList("institution_features", preferences);

    // variables for requery
    var transactionPending by remember { mutableStateOf(false)}
    var transferAttemptCount by remember { mutableStateOf(0) }
    var retryPolicy: RetryPolicy? by remember { mutableStateOf(null) }
    var pendingTransactionId: Long? by remember { mutableStateOf(null) }

    val amountIsValid = remember(amountString) {
        with(amountString.toDoubleOrNull()) {
            this != null && this > 0.0
        }
    }
    val amount = remember(amountString) { if (amountIsValid) amountString.toDouble() else 0.0 }
    var availableBalance by remember{ mutableStateOf(0.0) }
    val enableButton = remember(amountString, availableBalance, amountIsValid){
        with(amountString.toDoubleOrNull()){
            this != null && this > 0.0 && this <= availableBalance
        }
    }
    val transactionLimitCheck = remember(amountString, transactionLimit, amountIsValid){
        with(amountString.toDoubleOrNull()){
            this != null && this > 0.0 && this <= transactionLimit
        }
    }
    val cumulativeCheck = remember(cumulativeLimit, currentTransactionValue){
        with(currentTransactionValue){
            this < cumulativeLimit
        }
    }
    val formattedAmount = remember(amount, amountIsValid) {
        if (amountIsValid) amount.toCurrencyFormat() else ""
    }
    var errorMessage by remember(receiverAccountNumber, amountString) {
        mutableStateOf("")
    }
    var showConfirmation by remember(nameEnquiryResponse, isSameBank) { mutableStateOf(false) }
    val title = when {
        isSameBank == null -> stringResource(R.string.funds_transfer)
        !isVerified -> stringResource(R.string.enter_account)
        showConfirmation -> stringResource(R.string.confirm)
        else -> stringResource(R.string.funds_transfer)
    }

    val clusterObjectBox: ClusterObjectBox by rememberBean()
    val pendingTransactionsBox: Box<PendingTransaction> = remember {
        clusterObjectBox.boxStore.boxFor()
    }

    val getTransactionLimit: suspend CoroutineScope.() -> Unit =
        remember{
            getTransactionLimit@{
                errorMessage = ""
                val (response, error) = safeRunIO {
                    fundsTransferService.getTransactionLimit(
                        institutionCode = localStorage.institutionCode!!,
                        phoneNumber = localStorage.agentPhone!!,
                        transactionType = if(isSameBank == true)
                            TransactionType.LocalFundsTransfer
                        else
                            TransactionType.FundsTransferCommercialBank
                    )
                }
                if(error != null) return@getTransactionLimit
                if(response == null) return@getTransactionLimit
                if(!response.isUssdSuccess()) return@getTransactionLimit

                getTransactionLimitResponse = response.data
            }
        }
    if(isLimitRetrieved){
        transactionLimit = getTransactionLimitResponse?.transactionLimit ?: 0.0
        cumulativeLimit = getTransactionLimitResponse?.cumulativeLimit ?: 0.0
        currentTransactionValue = getTransactionLimitResponse?.currentTransactionValue ?: 0.0
        remainingDailyLimit = cumulativeLimit - currentTransactionValue
    }

    val refreshBalanceToken: suspend CoroutineScope.() -> Unit =
        remember{
            refreshBalanceToken@{
                errorMessage = ""
                val (response, error) = safeRunIO {
                    authService.refreshToken(
                        phoneNumber = localStorage.agentPhone!!,
                        institutionCode = localStorage.institutionCode!!
                    )
                }
                if(error != null) return@refreshBalanceToken
                if(response == null) return@refreshBalanceToken
                if(!response.isSuccessful) return@refreshBalanceToken

                localStorage.authorizationToken = response.data
            }
        }

    val agentBalanceEnquiry: suspend CoroutineScope.() -> Unit =
        remember {
            agentBalanceEnquiry@{
                errorMessage = ""
                val balanceEnquiryRequest = BalanceEnquiryRequest(
                    agentPhoneNumber = localStorage.agentPhone,
                    institutionCode = localStorage.institutionCode,
                    agentPin = "",
                    deviceNumber = localStorage.deviceNumber
                )
                loadingMessage = ""
                val (response, error) = safeRunIO {
                    staticService.agentBalanceWithToken(
                        authToken = localStorage.authorizationToken ?: "",
                        request = balanceEnquiryRequest
                    )
                }

                if(error != null) return@agentBalanceEnquiry
                if (response == null) return@agentBalanceEnquiry
                if (!response.isSussessful) {
                    return@agentBalanceEnquiry
                }

                availableBalance = response.availableBalance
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

    val transferFunds: suspend CoroutineScope.() -> Unit =
        remember(
            isSameBank,
            bank,
            receiverAccountNumber,
            transactionReference,
            amountString,
            showConfirmation,
            nameEnquiryResponse,
        ) {
            makeTransfer@{
                val isFirstAttempt = transferAttemptCount == 0
                errorMessage = ""

                val agent = localStorage.agent
                    val fundsTransferRequest = FundsTransferRequest(
                        agentCode = agent!!.agentCode,
                        agentPhoneNumber = localStorage.agentPhone,
                        institutionCode = localStorage.institutionCode,
                        agentPin = agentPin,
                        authToken = fundsTransferToken,
                        beneficiaryAccountNumber = receiverAccountNumber,
                        amountInNaira = amount,
                        isToRelatedCommercialBank = isSameBank ?: false,
                        externalTransactionReference = transactionReference,
                        geoLocation = localStorage.lastKnownLocation,
                        narration = narration.trim { it <= ' ' },
                        beneficiaryInstitutionCode = bank?.code,
                        retrievalReferenceNumber = transactionReference,
                        deviceNumber = localStorage.deviceNumber,
                    ).let {
                        if (nameEnquiryResponse == null) it
                        else it.copy(
                            beneficiaryAccountName = nameEnquiryResponse!!.beneficiaryAccountName,
                            beneficiaryBVN = nameEnquiryResponse!!.beneficiaryBVN,
                            beneficiaryKYC = nameEnquiryResponse!!.beneficiaryKYC,
                            nameEnquirySessionID = nameEnquiryResponse!!.nameEnquirySessionID,
                        )
                    }

                loadingMessage = if (transferAttemptCount > 0) {
                    "Verifying Transaction Status\n Retrying(count = $transferAttemptCount)"
                } else {
                    "Transfer in progress"
                }
                val (response, error) = safeRunIO {
                    if (isFirstAttempt && !isSameBank!!) {
                        fundsTransferTransactionService.interTransfer(fundsTransferRequest)
                    } else if(isFirstAttempt && isSameBank!!) {
                        fundsTransferTransactionService.intraTransfer(fundsTransferRequest)
                    } else{
                        fundsTransferService.requery(fundsTransferRequest)
                    }
                }

                // Store pending and unconfirmed transaction for requery
                if ((response == null || response.isPending()) && pendingTransactionId == null) {
                    val pendingTransaction = PendingTransaction(
                        transactionType = if (isSameBank == true) TransactionType.LocalFundsTransfer else TransactionType.FundsTransferCommercialBank,
                        requestJson = defaultJson.encodeToString(
                            FundsTransferRequest.serializer(),
                            fundsTransferRequest,
                        ),
                        accountName = beneficiaryAccountName,
                        accountNumber = receiverAccountNumber,
                        amount = amount,
                        reference = transactionReference,
                        createdAt = Instant.now(),
                        lastCheckedAt = null,
                        transactionPending = transactionPending
                    )
                    pendingTransactionId = pendingTransactionsBox.put(pendingTransaction)
                }

                if (error != null) {
                    if (error.isTimeout() || error.isInternalServerError()) {
                        retryPolicy = RetryPolicy.AutoRetry
                        transferAttemptCount++
                        return@makeTransfer
                    }
                    errorMessage =
                        error.getMessage(context) + ". Please click the CONFIRM button to try again"
                    loadingMessage = ""

                    return@makeTransfer
                }

                when {
                    response!!.isPendingOnBank() -> {
                        retryPolicy = RetryPolicy.RetryLater
                    }
                    response.isPendingOnMiddleware() -> {
                        retryPolicy = RetryPolicy.AutoRetry
                    }
                    response.isFailure() -> {
                        if (pendingTransactionId != null) {
                            // delete pending transaction once confirmed failed
                            pendingTransactionsBox.remove(pendingTransactionId!!)
                        }

                        retryPolicy = null
                        errorMessage = response.responseMessage ?: ""
                    }
                    response.isSuccess() && pendingTransactionId != null -> {
                        if (pendingTransactionId != null) {
                            // delete pending transaction once confirmed successful
                            pendingTransactionsBox.remove(pendingTransactionId!!)
                        }

                        retryPolicy = null
                    }
                }

                receipt = fundsTransferReceipt(
                    context = context,
                    request = fundsTransferRequest,
                    transactionDate = Instant.now().toString("dd-MM-yyyy hh:mm"),
                    isSuccessful = response!!.isSuccessful,
                    reason = response.responseMessage,
                    responseCode = response.responseCode,
                    preferences = preferences
                )
                transferAttemptCount++
                if (!response.isPendingOnMiddleware()) {
                    loadingMessage = ""
                }
                else{
                    dialogProvider.showErrorAndWait("")
                }
           }
        }
    var operationCode by remember{mutableStateOf("")}
    operationCode = if (isSameBank == true){
        "LFT"
    }
    else{
        "IFT"
    }

    val authLFTSettings = authRepo.getAuthLFTFeatureSettings(localStorage, "lFT")
    val authIFTSettings = authRepo.getAuthIFTFeatureSettings(localStorage, "IFT")

    val validatePin: suspend CoroutineScope.() -> Unit = validatePin@{

        if (authLFTSettings.isEmpty())  return@validatePin dialogProvider.showError("Go to your profile to update your FT settings")
        if (authIFTSettings.isEmpty())  return@validatePin dialogProvider.showError("Go to your profile to update your FT settings")

        if (authRepo.getAuthLFTFeatureSettings(localStorage, "lFT")[0] == "TransactionPin") {
            if (agentPin.isBlank()) {
                val pin = dialogProvider.getPin("Agent PIN") ?: return@validatePin
                if (pin.isEmpty()) return@validatePin dialogProvider.showError("Please enter your PIN")
                if (pin.length != 4) return@validatePin dialogProvider.showError("PIN must be four digits")

                agentPin = pin
            }
            dialogProvider.showProgressBar("Validating Agent Pin")
            val (response,error) = authRepo.authenticate(
                authorization = "Bearer ${localStorage.authorizationToken}",
                operationCode = operationCode,
                agentSettings = AgentSettingsRequests(type = "TransactionPin", value = agentPin),
                correlationId = correlationId
            )

            dialogProvider.hideProgressBar()

            if (error != null){
                dialogProvider.showError(error.getMessage(context))
                return@validatePin
            }

            if(response == null){
                dialogProvider.showErrorAndWait("Could not send request")
                return@validatePin
            }

            if (response.isUssdSuccess()) {
                if (response.data?.next == "OTP" && authRepo.getAuthLFTFeatureSettings(localStorage, "LFT")[1] == "OTP") {
                    otpToken = response.data?.token.toString()
                    isOtpDialogOpen = true
                }
                if (response.data?.next == null) {
                    transferFunds()
                }
            }
            if (!response.isUssdSuccess()) {
                dialogProvider.showErrorAndWait(
                    response.message ?: "Agent transaction pin incorrect"
                )
                return@validatePin
            }
        }
    }

    val confirmOTP  : suspend CoroutineScope.() -> Unit = confirmOTP@{
        if (authRepo.getAuthLFTFeatureSettings(localStorage, "LFT")[1] == "OTP") {
            dialogProvider.showProgressBar("Validating OTP")
            val (response, error) = authRepo.authenticate(
                authorization = "Bearer $otpToken",
                operationCode = operationCode,
                correlationId = correlationId,
                agentSettings = AgentSettingsRequests(type = "OTP", value = otpString)
            )
            dialogProvider.hideProgressBar()
            if (error != null){
                dialogProvider.showError(error.getMessage(context))
                return@confirmOTP
            }
            if(response == null){
                dialogProvider.showErrorAndWait("An error occurred while sending request")
                return@confirmOTP
            }

            if (response.isUssdSuccess()) {
                fundsTransferToken = response.data?.token.toString()
                transferFunds()
            }
            if (!response.isUssdSuccess()) {
                dialogProvider.showErrorAndWait(
                    response.message ?: "OTP incorrect, please wait for 30secs and retry"
                )
                return@confirmOTP
            }
        }
    }
    val resendOTP  : suspend CoroutineScope.() -> Unit = resendOTP@{
        isOtpDialogOpen = false
        dialogProvider.showProgressBar("Resending..")
        val (response,error) = authRepo.authenticate(
            authorization = "Bearer ${localStorage.authorizationToken}",
            operationCode = operationCode,
            agentSettings = AgentSettingsRequests(type = "TransactionPin", value = agentPin),
            correlationId = correlationId
        )

        dialogProvider.hideProgressBar()

        if (error != null){
            dialogProvider.showError(error.getMessage(context))
            return@resendOTP
        }
        if(response == null){
            dialogProvider.showErrorAndWait("Could not send request")
            return@resendOTP
        }
        if (response.isUssdSuccess()) {
            if (response.data?.next == "OTP") {
                otpToken = response.data?.token.toString()
                isOtpDialogOpen = true
            }
            return@resendOTP
        }
    }

    LaunchedEffect(receiverAccountNumber) {
        if (accountNumberIsValid && loadingMessage.isBlank() && nameEnquiryResponse == null) {
            validateAccount()
        }
    }

    // Schedule automatic requery for pending transactions
    LaunchedEffect(transferAttemptCount) {
        if (transferAttemptCount > 0 && retryPolicy == RetryPolicy.AutoRetry && isVerified) {
            activeJob = coroutineScope.launch {
                transferFunds()
            }
        }
    }

    //Get the agent balance on entry
    LaunchedEffect(key1 = 1){
        coroutineScope.launch {
            if(isLastLoginMoreThan24hours(LocalDateTime.parse(localStorage.lastLogin))){
                refreshBalanceToken()
            }
            agentBalanceEnquiry()
        }
    }

    if (retryPolicy == RetryPolicy.ManualRetry || retryPolicy == RetryPolicy.RetryLater) {
        transactionPending = true
        retryPolicy = null
        return
    }

    if (retryPolicy == null) {
        if (receipt != null && loadingMessage.isBlank()) {
            ReceiptDetails(
                navController = navController,
                printJob = receipt!!,
                transactionPending = transactionPending
            )
            return
        }

        if (isSameBank == false && bank == null) {
            GetBank(
                title = "Select Bank",
                navController = navController,
                popOnSelect = false,
                onResult = { bank = it }
            )
            return
        }
    }

    Column(
        modifier = Modifier
            .background(colorResource(R.color.menuBackground))
            .fillMaxSize()
            .verticalScroll(scrollState),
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
                    amountString = ""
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
            if (isSameBank == null && !showConfirmation) {
                item(key = "select-type") {
                    Row(
                        modifier = Modifier
                            .padding(top = 10.dp, start = 16.dp, end = 16.dp)
                            .fillMaxWidth(),
                    ) {
                        if (returnedList != null) {
                            if(returnedList.contains("LFT")) {
                                SmallMenuButton(
                                    text = stringResource(R.string.funds_transfer_same_bank),
                                    icon = R.drawable.funds_transfer_same_bank,
                                    onClick = { isSameBank = true
                                        coroutineScope.launch {
                                            getTransactionLimit()
                                        }},
                                    draw = true
                                )

                            }
                            if(returnedList.contains("IFT")) {
                                SmallMenuButton(
                                    text = stringResource(R.string.other_bank),
                                    icon = R.drawable.ic_bank_building,
                                    onClick = { isSameBank = false
                                        coroutineScope.launch {
                                            getTransactionLimit()
                                        }},
                                )
                            }
                        } else{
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
            if (bank != null && !showConfirmation) {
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
            if (isSameBank != null && !showConfirmation) {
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
                if (isVerified && !showConfirmation) {
                    item(key = "account-name") {
                        Text(
                            beneficiaryAccountName,
                            modifier = Modifier
                                .padding(top = 4.dp, start = 16.dp, end = 16.dp)
                                .fillMaxWidth(),
                            fontSize = 18.sp,
                        )
                    }
                }
            }
            if (nameEnquiryResponse != null && !showConfirmation) {
                item(key = "amount") {
                    OutlinedTextField(
                        label = { Text(text = "Amount") },
                        value = amountString,
                        keyboardOptions = KeyboardOptions.Default.copy(keyboardType = KeyboardType.Number),
                        enabled = cumulativeCheck,
                        onValueChange = { amountString = it
                            if(it.length > 2){
                                coroutineScope.launch {
                                    errorMessage = ""
                                    val(response, error) = safeRunIO {
                                        fundsTransferService.getFundsTransferFee(
                                            institutionCode = localStorage.institutionCode!!,
                                            phoneNumber = localStorage.agentPhone!!,
                                            amount = it,
                                            transactionType = if(isSameBank == true) TransactionType.LocalFundsTransfer else TransactionType.FundsTransferCommercialBank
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
                                    getFTFee = response.data
                                }
                            } },
                        maxLines = 1,
                        modifier = Modifier
                            .padding(top = 16.dp, start = 16.dp, end = 16.dp)
                            .fillMaxWidth(),
                        singleLine = true,
                    )
                }
                transferFee = getFTFee?.totalFee ?: 0.0
//                item(key="availableBalance"){
//                    Row(
//                        modifier = Modifier
//                            .padding(top = 12.dp, start = 18.dp)
//                    ) {
//                        if(!isFTFeeCalculated) {
//                            Text(
//                                text = "Available Balance:",
//                                style = MaterialTheme.typography.body1,
//                                modifier = Modifier,
//                                fontSize = 18.sp
//                            )
//                            Text(
//                                availableBalance.toCurrencyFormat(),
//                                style = MaterialTheme.typography.body1,
//                                modifier = Modifier.padding(horizontal = 5.dp),
//                                fontSize = 18.sp
//                            )
//                        } else {
//                            Text(
//                                text = "Transaction Fee:",
//                                style = MaterialTheme.typography.body1,
//                                modifier = Modifier,
//                                fontSize = 18.sp
//                            )
//                            Text(
//                                transferFee.toCurrencyFormat(),
//                                style = MaterialTheme.typography.body1,
//                                modifier = Modifier.padding(horizontal = 5.dp),
//                                fontSize = 18.sp
//                            )
//                        }
//                    }
//                Row(
//                    modifier = Modifier
//                        .padding(top = 5.dp, start = 18.dp)
//                ) {
//                    Text(
//                        text = "Remaining daily limit:",
//                        style = MaterialTheme.typography.body1,
//                        modifier = Modifier,
//                        fontSize = 18.sp
//                    )
//                    Text(
//                        remainingDailyLimit.toCurrencyFormat(),
//                        style = MaterialTheme.typography.body1,
//                        modifier = Modifier.padding(horizontal = 5.dp),
//                        fontSize = 18.sp
//                    )
//                }
//                }
                item(key = "narration") {
                    OutlinedTextField(
                        value = narration,
                        onValueChange = { narration = it },
                        label = { Text(text = "Narration") },
                        enabled = cumulativeCheck,
                        maxLines = 1,
                        singleLine = true,
                        modifier = Modifier
                            .padding(top = 16.dp, start = 16.dp, end = 16.dp)
                            .fillMaxWidth(),
                    )
                }

                if(amountString.isEmpty() || amountString.length <= 2){
                    getFTFee = null
                }

                if(amountIsValid) {
                    if(!transactionLimitCheck){
                        errorMessage = "You have a transaction limit of ${transactionLimit.toCurrencyFormat()} per transaction."
                    }
                    if(amountString.toDouble() > remainingDailyLimit){
                        errorMessage = "Transaction amount cannot be more than your remaining daily limit of ${remainingDailyLimit.toCurrencyFormat()} "
                    }
                    if (!enableButton) {
                        errorMessage =
                            "The transfer amount cannot be more than the available balance of ${availableBalance.toCurrencyFormat()}"
                    }
                }

                if(!cumulativeCheck){
                    errorMessage = "Maximum cumulative balance exceeded on this account."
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
                        value = if (isSameBank == true) localStorage.institutionName ?: stringResource(R.string.funds_transfer_same_bank) else bank!!.shortName
                            ?: ""
                    )
                }
                item(key = "confirm-amount") {
                    DataItem(label = "Amount", value = formattedAmount)
                }
//                item(key = "confirm-fee") {
//                    DataItem(label = "Transfer Fee", value = transferFee.toCurrencyFormat())
//                }
                item(key = "narration") {
                    DataItem(label = "Narration", value = narration)
                }
            }

            item(key = "error") {
                ErrorMessage(errorMessage)
            }
        }
        if (loadingMessage.isBlank() && accountNumberIsValid && amountIsValid && receipt == null) {
            AppCTButton(
                onClick = {
                    activeJob = coroutineScope.launch {
                        when {
                            !showConfirmation -> showConfirmation = true
                            isVerified -> validatePin()
                            else -> validateAccount()
                        }
                    }
                },
                isEnabled = enableButton && isFTFeeCalculated && transactionLimitCheck && cumulativeCheck && (amountString.toDouble() <= remainingDailyLimit)
            ) {
                Text(
                    text = when {
                        showConfirmation -> stringResource(R.string.confirm)
                        isVerified -> stringResource(R.string.make_transfer)
                        else -> stringResource(R.string.validate_account)
                    }
                )
            }
            if(isOtpDialogOpen){
                getOTP(
                    onDismiss = { isOtpDialogOpen = false },
                    confirmToken = {isOtpDialogOpen = false
                        coroutineScope.launch{ confirmOTP()
                        otpString = ""}},
                    resendToken = {isOtpDialogOpen = false
                        coroutineScope.launch{resendOTP()}},
                    value = otpString,
                    location = "phone number",
                    onValueChange = {
                        otpString = it
                    }
                )
            }
        }
    }
}

fun isLastLoginMoreThan24hours(storedDate: LocalDateTime) : Boolean{
    val currentTime = LocalDateTime.now()
    return ChronoUnit.HOURS.between(storedDate, currentTime) > 23
}

@Composable
private fun RowScope.SmallMenuButton(
    text: String,
    @DrawableRes icon: Int,
    onClick: () -> Unit,
    draw: Boolean = false,
    tint: Color = colorResource(R.color.colorAccent),
) {
    val context = LocalContext.current
    val drawable = remember(icon) { AppCompatResources.getDrawable(context, icon) }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .heightIn(100.dp, 150.dp)
            .weight(1f)
            .padding(8.dp),
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp)
                .weight(1f),
            elevation = 2.dp,
            shape = RoundedCornerShape(20.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.clickable(onClick = onClick),
            ) {
                if (draw) {
                    Box(
                        modifier = Modifier
                            .padding(30.dp)
                            .requiredSize(45.dp)
                            .drawBehind {
                                drawIntoCanvas { canvas ->
                                    drawable?.let {
                                        it.setBounds(
                                            0,
                                            0,
                                            size.width.roundToInt(),
                                            size.height.roundToInt()
                                        )
                                        it.draw(canvas.nativeCanvas)
                                    }
                                }
                            }
                    )
                } else {
                    Image(
                        painterResource(id = icon),
                        contentDescription = null,
                        alignment = Alignment.Center,
                        modifier = Modifier
                            .padding(30.dp)
                            .size(35.dp),
                        colorFilter = if (tint.alpha == 0f) null else ColorFilter.tint(tint),
                    )
                }
            }
        }

        Text(
            text = text.uppercase(Locale.ROOT),
            style = MaterialTheme.typography.button,
            color = colorResource(R.color.menuButtonTextColor),
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
