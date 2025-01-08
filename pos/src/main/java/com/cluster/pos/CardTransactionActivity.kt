package com.cluster.pos

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.WindowManager
import androidx.activity.viewModels
import com.cluster.core.data.api.ReportService
import com.cluster.core.data.api.retrofitService
import com.cluster.core.data.model.CardWithdrawalStatusResponse
import com.cluster.core.data.prefs.LocalStorage
import com.cluster.core.data.prefs.LocalStorage.Companion.NFC
import com.cluster.core.data.request.CardWithdrawalStatusRequest
import com.cluster.core.data.response.PosNotificationModelResponse
import com.cluster.core.util.*
import com.cluster.core.util.delegates.getArrayList
import com.cluster.pos.api.PosApiService
import com.cluster.pos.card.*
import com.cluster.pos.converter.TcpToHttpClient
import com.cluster.pos.converter.convertToHttpPayload
import com.cluster.pos.converter.isNibssRouted
import com.cluster.pos.converter.toISOMsg
import com.cluster.pos.data.PosPreferences
import com.cluster.pos.data.create
import com.cluster.pos.extension.*
import com.cluster.pos.helpers.CardPaymentAIDConverter
import com.cluster.pos.helpers.CardTransactionStatusCodeConverter
import com.cluster.pos.helpers.IsoSocketHelper
import com.cluster.pos.helpers.IsoSocketHelperSingleton
import com.cluster.pos.model.RoutingConnectionInfo
import com.cluster.pos.model.getCurrentlySupportedRoute
import com.cluster.pos.models.FinancialTransaction
import com.cluster.pos.models.Institution
import com.cluster.pos.models.MetaData
import com.cluster.pos.models.PosNotificationModel
import com.cluster.pos.models.PosTransaction
import com.cluster.pos.models.Reversal
import com.cluster.pos.models.SinglePosNotification
import com.cluster.pos.models.TerminalInformation
import com.cluster.pos.models.Transaction
import com.cluster.pos.models.TransactionCardData
import com.cluster.pos.models.mapper.singlePosNotificationMapper
import com.cluster.pos.printer.PrinterStatus
import com.cluster.pos.printer.posReceipt
import com.cluster.pos.service.CallHomeService
import com.cluster.pos.util.executeCheckTransactionStatus
import com.cluster.pos.util.executePosNotificationTransaction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import org.jpos.iso.ISOMsg
import org.koin.android.ext.android.get
import org.koin.android.ext.android.inject
import org.koin.core.parameter.parametersOf
import java.net.ConnectException
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.*
import kotlin.concurrent.schedule

enum class RetryFilter(val type : Int, val id : String){
    REVERSAL(0, "REVERSAL"),
    REQUERY(1, "REQUERY"),
}

@SuppressLint("Registered")
abstract class CardTransactionActivity : PosActivity() {
    val posManager: PosManager by inject { parametersOf(this) }
    internal val sessionData: PosManager.SessionData get() = posManager.sessionData
    internal val viewModel: PosTransactionViewModel by viewModels()
    private val preferences by lazy {getSharedPreferences("JSON_STORAGE", 0)}
    private val transactionList by lazy { getArrayList("institution_features", preferences) }
    internal var previousMessage: ISOMsg? = null
    private var newResponse : ISOMsg? = null
    abstract var transactionType: TransactionType
    private lateinit var cardData: CardData
    private val posApiService: PosApiService by retrofitService()
    private val reportService: ReportService by retrofitService()
    private val posPreferences: PosPreferences by inject()
    private val callHomeService: CallHomeService by inject()
    lateinit var posParameter: PosParameter
    private val tcpToHttpClient : TcpToHttpClient by inject()
    private val totalTimeInSeconds = 120

    @SuppressLint("SetTextI18n")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        posParameter = get()

        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }

        registerReceiver(screenStateReceiver, filter)
        viewModel.amount.observe(this) {
            viewModel.amountCurrencyFormat.value = it?.toCurrencyFormat()
            viewModel.amountNumberFormat.value = it?.format()
        }
        viewModel.amountString.observe(this) {
            viewModel.longAmount.value = it?.toLongOrNull()
            viewModel.amount.value = (it?.toDoubleOrNull() ?: 0.0) / 100
        }

        checkParameters()
    }

    abstract fun onPosReady()

    abstract fun onInitiateTransaction(cardData: CardData, stan: String, rrn: String)

    private fun checkParameters() {
        val noKeysPresent = posParameter.pinKey.isEmpty()
                || posParameter.masterKey.isEmpty()
                || posParameter.sessionKey.isEmpty()

        when {
            noKeysPresent -> {
                finishWithError("Please perform key download before proceeding")
                return
            }
            posParameter.managementDataString.isEmpty() -> {
                finishWithError("Please perform parameter download before proceeding")
                return
            }
            else -> {
                sessionData.getDukptConfig = { pan, amount ->
                    posPreferences.binCardRoutes?.getCurrentlySupportedRoute(pan, amount)?.pinEncryption?.pinConfiguration
                }
                sessionData.getPosParameter = ::getPosParameter
                onPosReady()
            }
        }
    }

    private fun finishWithError(message: String) {
        dialogProvider.showError(message) {
            onClose {
                finish()
            }
        }
    }

    fun requestCard() {
        mainScope.launch {
            restartTimer()
            dialogProvider.showProgressBar("Loading card functions")
            sessionData.isNfcFeatureEnabled = isNfcAllowedForBothTriggers()
            posManager.loadEmv()
            delay(1000)
            dialogProvider.hideProgressBar()

            when (val cardEvent = posManager.cardReader.waitForCard()) {
                CardReaderEvent.REMOVED, CardReaderEvent.CANCELLED -> {
                    stopTimer()
                    finish()
                    return@launch
                }

                CardReaderEvent.CHIP_FAILURE -> {
                    stopTimer()
                    renderTransactionFailure("Please Remove Card", "")
                    return@launch
                }

                CardReaderEvent.Timeout -> {
                    stopTimer()
                    renderTransactionFailure("Device timeout due to inactivity", "")
                    return@launch
                }

                else -> {
                    viewModel.cardReaderEvent.value = cardEvent
                    restartTimer()
                    onSelectAccountType()

                    if(Platform.deviceType !in setOf(7,9)) {
                        if (cardEvent == CardReaderEvent.CHIP) {
                            mainScope.launch {
                                posManager.cardReader.onRemoveCard { finish() }
                            }
                        }
                    }
                }
            }
        }
    }

    private var sessionTimer: TimerTask? = null

    internal fun restartTimer() {
        if (sessionTimer != null) {
            sessionTimer?.cancel()
            sessionTimer = null
        }
        sessionTimer = Timer().schedule(60000) {
            runOnUiThread {
                renderTransactionFailure("Timeout due to card holder inactivity")
                stopTimer()
            }
        }
    }

    private fun stopTimer() {
        sessionTimer?.cancel()
        sessionTimer = null
    }

    fun readCard() {
        stopTimer()
        posManager.sessionData.amount = viewModel.longAmount.value!!

        val cardLimit: Double = localStorage.agent?.cardLimit ?: 50000.0
        if (cardLimit < posManager.sessionData.amount / 100) {
            showError("The limit for this transaction is NGN${cardLimit}")
            return
        }

        mainScope.launch {
            if(Platform.deviceType != 7){
                posManager.cardReader.endWatch()
            }
            val cardData = posManager.cardReader.read(viewModel.amountCurrencyFormat.value!!)
            if (cardData == null) {
                renderTransactionFailure("Transaction Cancelled", "")
                return@launch
            }
            this@CardTransactionActivity.cardData = cardData

            when (CardTransactionStatus.find(cardData.ret)) {
                CardTransactionStatus.Success -> {
                    if (cardData.pan.isEmpty()) {
                        dialogProvider.hideProgressBar()
                        renderTransactionFailure("Could not read card")

                        return@launch
                    }

                    val thisMonth = Instant.now().format("yyMM").toInt()

                    val cardExpiryDate = cardData.exp.substring(0,4)
                    val isAllNumeric = cardExpiryDate.all { it.isDigit() }
                    if (isAllNumeric && cardExpiryDate.toInt() < thisMonth) {
                        dialogProvider.hideProgressBar()
                        renderTransactionFailure("Invalid Card")
                        return@launch
                    } else if(!isAllNumeric) {
                        dialogProvider.hideProgressBar()
                        renderTransactionFailure("Invalid Expiry Format")
                        return@launch
                    }

                    if (Platform.deviceType !in setOf(7, 9)) {
                        if (cardData.pinBlock.isBlank()) {
                            dialogProvider.hideProgressBar()
                            renderTransactionFailure("Could not validate PIN")
                            return@launch
                        }
                    }

                    val route = getSupportedRoute(cardData.pan, viewModel.amount.value!!)
                    if (route == InvalidRemoteConnectionInfos) {
                        dialogProvider.hideProgressBar()
                        renderTransactionFailure("No supported route for this card/amount combination")
                        return@launch
                    }

                    onReadCard(cardData)
                }
                CardTransactionStatus.UserCancel -> renderTransactionFailure("Transaction Cancelled")
                CardTransactionStatus.Failure -> renderTransactionFailure("Failed to read card")
                CardTransactionStatus.Timeout -> renderTransactionFailure("Timeout while reading card")
                CardTransactionStatus.OfflinePinVerifyError -> renderTransactionFailure("Wrong PIN. Card Restricted")
                CardTransactionStatus.CardRestricted -> renderTransactionFailure("Card Restricted")
                CardTransactionStatus.CardExpired -> renderTransactionFailure("Card Expired")
                CardTransactionStatus.CardRemoved -> renderTransactionFailure("Card has been removed")
                CardTransactionStatus.CardRestrictedDukpt -> renderTransactionFailure("Online pin cards are restricted for this processor")
                CardTransactionStatus.NoPin -> renderTransactionFailure("No PIN entered")
                else -> renderTransactionFailure(EmvErrorMessage[cardData.ret])
            }
        }
    }

    private fun getPosParameter(pan: String, amount: Double): PosParameter {
        return getSupportedRoute(pan, amount).getParameter(this)
    }

    private fun getSupportedRoute(pan: String, amount: Double): RemoteConnectionInfo {
        val currentRoute = posPreferences.binCardRoutes?.getCurrentlySupportedRoute(pan, amount)
        return currentRoute ?: config.remoteConnectionInfo
    }

    fun initiateTransaction(request: ISOMsg) = mainScope.launch {
        dialogProvider.showCountdownProgressBar(totalTimeInSeconds=totalTimeInSeconds)
        val supportedRoute = posPreferences.binCardRoutes?.getCurrentlySupportedRoute(request.pan!!, viewModel.amount.value!!)
        val remoteConnectionInfo = supportedRoute ?: config.remoteConnectionInfo
        posParameter = remoteConnectionInfo.getParameter(this@CardTransactionActivity)
        request.apply {
            acquiringInstIdCode32 = localStorage.institutionCode
        }

        val initiateNotificationRequest = PosNotificationModel(
            agentCode = localStorage.agent?.agentCode,
            metadata = MetaData(
                appName = "${getString(R.string.app_name)} ${appConfig.versionName}",
                nodeName = remoteConnectionInfo.nodeName,
                ptsp = getString(R.string.ptsp_name)
            ),
            terminalInfo = TerminalInformation(
                terminalId = localStorage.agent?.terminalID,
                terminalMode = localStorage.agent?.posMode
            ),
            institution = Institution(
                code = request.acquiringInstIdCode32,
                bankName = localStorage.institutionName,
                website = getString(R.string.institution_website)
            ),
            transaction = Transaction(
                transactionType = transactionType.toString(),
                responseCode = null,
                stan = request.stan11,
                retrievalReferenceNumber = request.retrievalReferenceNumber37,
                reference = "${request.processingCode3}-${request.retrievalReferenceNumber37}",
                amount = request.transactionAmount4?.toDoubleOrNull()?.div(100),
                currency = "NGN",
                dateTimeOfTransaction = Instant.now().format(CREDIT_CLUB_REQUEST_DATE_PATTERN),
                merchantDetails = posParameter.managementData.cardAcceptorLocation,
                merchantID = posParameter.managementData.cardAcceptorId
            ),
            cardData = TransactionCardData(
                scheme = CardPaymentAIDConverter[cardData.aid] ?: "Unknown Card",
                expiryDate = cardData.exp,
                cardHolderName = cardData.holder,
                maskedPan = cardData.pan.mask(6,4)
            )
        )

        val(response, error) = executePosNotificationTransaction(
            fetcher = { posApiService.initiateCardWithdrawalNotification(
                request = initiateNotificationRequest,
                authToken = "Bearer ${localStorage.authorizationToken}"
            ) },
            reFetcher = { posApiService.initiateCardWithdrawalNotification(
                request = initiateNotificationRequest,
                authToken = "Bearer ${localStorage.authorizationToken}"
            ) },
            isSettlementTime = false,
            dialogProvider = dialogProvider,
        )

        if (error != null) {
            return@launch dialogProvider.showError(error, finishOnClose)
        }

        if(response == null){
            return@launch dialogProvider.showError("No response from server", finishOnClose)
        }

        if(!response.isSuccessful!!){
            dialogProvider.showError(response.message, finishOnClose)
            return@launch
        }

        onInitiateTransaction(cardData = cardData, stan = request.stan11.toString(), rrn = request.retrievalReferenceNumber37.toString())
    }

    fun makeRequest(request: ISOMsg) = mainScope.launch {
        stopTimer()

        val supportedRoute = posPreferences.binCardRoutes?.getCurrentlySupportedRoute(request.pan!!, viewModel.amount.value!!)
        val remoteConnectionInfo = supportedRoute ?: config.remoteConnectionInfo
        posParameter = remoteConnectionInfo.getParameter(this@CardTransactionActivity)

        request.apply {
            applyManagementData(posParameter.managementData)
            acquiringInstIdCode32 = localStorage.institutionCode
            terminalId41 = config.terminalId
        }

        val cardType = CardPaymentAIDConverter[cardData.aid] ?: "Unknown Card"

        val isoSocketHelper = IsoSocketHelper(
            config = config,
            parameters = posParameter,
            remoteConnectionInfo = remoteConnectionInfo,
        )
        val amount = request.transactionAmount4?.toDoubleOrNull()?.div(100)
        val posTransaction = PosTransaction.create(
            isoMsg = request,
            institutionCode = localStorage.institutionCode!!,
            agent = localStorage.agent!!,
            appName = "${getString(R.string.app_name)} ${appConfig.versionName}",
            ptsp = getString(R.string.ptsp_name),
            website = getString(R.string.institution_website),
            bankName = getString(R.string.pos_acquirer),
            cardHolder = cardData.holder,
            cardType = cardType,
            nodeName = remoteConnectionInfo.nodeName,
            responseCode = "XX",
            amountString = amount?.toCurrencyFormat() ?: "NGN0.00",
        )
//        if (cardData.pinBlock.isEmpty()) {
//            dialogProvider.showProgressBar("Pin Ok")
//            delay(1000)
//        }

        callHomeService.stopCallHomeTimer()

        // Log transaction before making request
        withContext(Dispatchers.IO) {
            val posTransactionId = posDatabase.posTransactionDao().save(posTransaction)
            posTransaction.apply { id = posTransactionId.toInt() }
        }
        var response : ISOMsg? = request
        var generalError : Exception? = null
        var nodeName : String? = null
        val requeryConfig = remoteConnectionInfo.retryConfigurations

        if(isNibssRouted(remoteConnectionInfo) || request.mti == "0100") {
            val (isoResponse, nibssError) = withContext(Dispatchers.IO) {
                return@withContext isoSocketHelper.send(request)
            }
            response = isoResponse
            if (nibssError != null) {
                generalError = nibssError
            }
        } else {
            val jsonRequest = convertToHttpPayload(request)
            val (httpResponse, httpError) = safeRunIO {
                tcpToHttpClient
                    .service
                    .sendRequest(
                        mti = request.mti,
                        request = jsonRequest,
                        route = "${remoteConnectionInfo.host}:${remoteConnectionInfo.port}"
                    )
            }
            if (httpResponse != null && httpResponse.isSuccessful) {
                nodeName = httpResponse.data?.nodeName
                response = httpResponse.toISOMsg(request)
            }
            if(httpResponse != null && !httpResponse.isSuccessful){
                dialogProvider.showError(httpError?.message)
            }
            if(httpResponse == null){
                response = null
            }
            if (httpError != null) {
                generalError = httpError
            }
        }

        if((response == null || response.hasFailed) && request.mti == "0200") {
            val (requeryResponse) = withContext(Dispatchers.IO) {
                handleRequeryRequest(
                    isoSocketHelper = isoSocketHelper,
                    retryConfiguration = requeryConfig,
                    responseCode = response?.responseCode39 ?: "NULL",
                    request = request,
                    remoteConnectionInfo = remoteConnectionInfo
                )
            }
            newResponse = requeryResponse
        }

        response = when(RequeryTypeSingleton.getRequeryType()){
            RetryFilter.REQUERY.type -> { newResponse }
            RetryFilter.REVERSAL.type -> { response }
            else -> { response }
        }

        try {
            callHomeService.startCallHomeTimer()

            if (generalError != null) {
                firebaseCrashlytics.recordException(generalError)
            }

            val transaction = withContext(Dispatchers.IO + SupervisorJob()) {
                val newTransaction = if (response == null) {
                    FinancialTransaction(request, cardType).apply {
                        responseCode39 = "XX"
                    }
                } else {
                    FinancialTransaction(response, cardType = cardType)
                }

                newTransaction.apply {
                    createdAt = Instant.now()
                    cardHolder = cardData.holder
                    aid = cardData.aid
                    nodeName = nodeName ?: remoteConnectionInfo.nodeName
                    if (remoteConnectionInfo is RoutingConnectionInfo) {
                        connectionInfo = remoteConnectionInfo
                    }
                }
            }

            if (response == null || response.responseCode39 == "68" || response.responseCode39 == "TE" || response.responseCode39 == "XX") {
                mainScope.launch {
                    val transactionStatusResponse = getRealTransactionStatus(isoMsg = request, transaction = transaction)
                    if (transactionStatusResponse != null) {
                        val responseCode = transactionStatusResponse.code
                        val status = CardTransactionStatusCodeConverter[responseCode] ?: isoResponseMessage(responseCode)
                        posTransaction.responseCode = responseCode
                        transaction.responseCode39 = responseCode
                        if (transactionStatusResponse.isSuccessful) {

                            if(responseCode == "00"){
                                dialogProvider.showSuccess("TRANSACTION APPROVED"){
                                    onClose {
                                        mainScope.launch {
                                            withContext(Dispatchers.IO + SupervisorJob()) {
                                                posDatabase.runInTransaction {
                                                    posDatabase.financialTransactionDao()
                                                        .save(transaction)
                                                }
                                            }
                                            CoroutineScope(Dispatchers.IO + SupervisorJob()).launch {
                                                if (responseCode == "00") {
                                                    transaction.isoMsg.responseCode39 = responseCode
                                                    handleSettlement(remoteConnectionInfo, transaction)
                                                }
                                            }
                                            showTransactionStatusPage(
                                                this@CardTransactionActivity,
                                                posTransaction,
                                                preferences,
                                                null,
                                                status
                                            )
                                            if (Platform.hasPrinter) {
                                                val printerStatus =
                                                    withContext(Dispatchers.Default) { printer.check() }
                                                if (printerStatus != PrinterStatus.READY) {
                                                    dialogProvider.showErrorAndWait(printerStatus.message)
                                                    return@launch
                                                } else {
                                                    val receipt = posReceipt(
                                                        this@CardTransactionActivity,
                                                        posTransaction = posTransaction,
                                                        isCustomerCopy = true,
                                                        preferences = preferences
                                                    )
                                                    printer.printAsync(receipt)
                                                }
                                            }
                                        }
                                    }
                                }
                            }else{
                                dialogProvider.showError(if (responseCode == "06")  "TRANSACTION FAILED \n$status" else "TRANSACTION PENDING \n$status"){
                                    onClose {
                                        mainScope.launch {
                                            withContext(Dispatchers.IO + SupervisorJob()) {
                                                posDatabase.runInTransaction {
                                                    posDatabase.financialTransactionDao()
                                                        .save(transaction)
                                                }
                                            }
                                            CoroutineScope(Dispatchers.IO + SupervisorJob()).launch {
                                                if (responseCode == "00") {
                                                    transaction.isoMsg.responseCode39 = responseCode
                                                    handleSettlement(remoteConnectionInfo, transaction)
                                                }
                                            }
                                            showTransactionStatusPage(
                                                this@CardTransactionActivity,
                                                posTransaction,
                                                preferences,
                                                null,
                                                status
                                            )
                                            if (Platform.hasPrinter) {
                                                val printerStatus =
                                                    withContext(Dispatchers.Default) { printer.check() }
                                                if (printerStatus != PrinterStatus.READY) {
                                                    dialogProvider.showErrorAndWait(printerStatus.message)
                                                    return@launch
                                                } else {
                                                    val receipt = posReceipt(
                                                        this@CardTransactionActivity,
                                                        posTransaction = posTransaction,
                                                        isCustomerCopy = true,
                                                        preferences = preferences
                                                    )
                                                    printer.printAsync(receipt)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            transaction.transmissionErrorResponse = "XX"
                            showErrorAndSaveTransaction(transaction, "Transaction pending, please check your transaction report for the status.")
                        }
                    }
                }
                return@launch
            }

            // Abort if response rrn does not match request
            if (request.retrievalReferenceNumber37 != response.retrievalReferenceNumber37) {
                response.responseCode39 = "X6"
                posTransaction.responseCode = "X6"
            }

            response.set(4, request.transactionAmount4)

            withContext(Dispatchers.IO) {
                posDatabase.runInTransaction {
                    posDatabase.financialTransactionDao().save(transaction)
                    posTransaction.responseCode = response.responseCode39
                    posDatabase.posTransactionDao().save(posTransaction)
                }
            }

            if (response.isSuccessful) {
                if (transactionType == TransactionType.Balance) {
                    val additionalAmount = response.additionalAmounts54?.substring(8,20)
                    val amountDouble = additionalAmount?.toDoubleOrNull()?.div(100)
                    posTransaction.amount = amountDouble?.toCurrencyFormat() ?: "NGN0.00"
                }
            }

            withContext(Dispatchers.IO) {
                handleSettlement(
                    remoteConnectionInfo = remoteConnectionInfo,
                    transaction = transaction
                )
            }

            showTransactionStatusPage(this@CardTransactionActivity, posTransaction, preferences, response)

            if (Platform.hasPrinter) {
                val printerStatus = withContext(Dispatchers.Default) { printer.check() }
                if (printerStatus != PrinterStatus.READY) {
                    dialogProvider.showErrorAndWait(printerStatus.message)
                    return@launch
                } else {
                    val receipt = posReceipt(
                        this@CardTransactionActivity,
                        posTransaction = posTransaction,
                        isCustomerCopy = true,
                        preferences = preferences
                    )
                    printer.printAsync(receipt)
                }
            }
        } catch (ex: Exception) {
            showTransactionStatusPage(this@CardTransactionActivity, posTransaction, preferences, response)
            firebaseCrashlytics.recordException(ex)
            debugOnly { Log.e("CardTrans", ex.message, ex) }
            if (request.mti == "0200") {
                handleRequeryRequest(requeryConfig, request, "NULL", isoSocketHelper, remoteConnectionInfo = remoteConnectionInfo)
            }
        } finally {
//            dialogProvider.hideCountdownProgressBar()
            dialogProvider.hideProgressBar()
        }
    }

    private fun showErrorAndSaveTransaction(transaction: FinancialTransaction, message: String) {
        dialogProvider.showError(message) {
            onClose {
                CoroutineScope(Dispatchers.IO + SupervisorJob()).launch {
                    withContext(Dispatchers.IO) {
                        posDatabase.runInTransaction {
                            posDatabase.financialTransactionDao().save(transaction)
                        }
                    }
                }
                finish()
            }
        }
    }

    private suspend fun getRealTransactionStatus(isoMsg: ISOMsg, transaction: FinancialTransaction): CardWithdrawalStatusResponse? {
        try {
            val cardWithdrawalStatusRequest = CardWithdrawalStatusRequest(
                rrn = isoMsg.retrievalReferenceNumber37,
                terminalid = localStorage.agent?.terminalID,
                date = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")).toString(),
                amount = isoMsg.transactionAmount4?.toDouble()?.div(100.0)
            )
            val(response) = executeCheckTransactionStatus(
                fetcher = {
                    reportService.getCardWithdrawalStatus(
                        authorization = "Bearer ${localStorage.authorizationToken}",
                        request = cardWithdrawalStatusRequest
                    )
                },
                reFetcher = { reportService.getCardWithdrawalStatus(
                    authorization = "Bearer ${localStorage.authorizationToken}",
                    request = cardWithdrawalStatusRequest
                ) },
                dialogProvider = dialogProvider,
            )
//            dialogProvider.hideCountdownProgressBar()
//            dialogProvider.hideProgressBar()
            if(response == null) {
                transaction.transmissionErrorResponse = "XX"
                dialogProvider.showError("Could not process request.\nPlease check your transaction report for the real status of this transaction.") {
                    onClose {
                        CoroutineScope(Dispatchers.IO + SupervisorJob()).launch {
                            withContext(Dispatchers.IO) {
                                posDatabase.runInTransaction {
                                    posDatabase.financialTransactionDao().save(transaction)
                                }
                            }
                        }
                        finish()
                    }
                }
            }
            return response
        } catch(e: Exception){
            e.printStackTrace()
            firebaseCrashlytics.recordException(e)
            return null
        }
    }

    private suspend fun handleRequeryRequest(
        retryConfiguration: List<RetryConfiguration?>,
        request: ISOMsg,
        responseCode: String?,
        isoSocketHelper: IsoSocketHelper,
        remoteConnectionInfo: RemoteConnectionInfo
    ): SafeRunResult<ISOMsg> {
        var result = SafeRunResult<ISOMsg>(null)
        var isRetry: Boolean
        var isReversal: Boolean
        var timeout = 0
        for (requeryConfig in retryConfiguration){
            if(requeryConfig?.type == RetryFilter.REVERSAL.type){
                isReversal = splitTrigger(requeryConfig.trigger, responseCode.orEmpty())
                if(isReversal){
                    RequeryTypeSingleton.setRequeryType(RetryFilter.REVERSAL.type)
                    val newResult = attemptReversal(isoSocketHelper, request, requeryConfig.messageTypeIndicator, remoteConnectionInfo = remoteConnectionInfo)
                    result = newResult
                }
            }

            if(requeryConfig?.type == RetryFilter.REQUERY.type){
                for(attempt in 1 .. (requeryConfig.attempts + 1)){
                    isRetry = splitTrigger(requeryConfig.trigger, responseCode.orEmpty())
                    if(isRetry){
                        RequeryTypeSingleton.setRequeryType(RetryFilter.REQUERY.type)
                        val mti = requeryConfig.messageTypeIndicator.padStart(4, '0')
                        request.mti = if (attempt > 2 && result.error !is ConnectException) mti.plus(1) else mti
                        timeout = requeryConfig.timeout
                    }
                    request.apply {
                        terminalId41 = config.terminalId
                    }
                    var requeryResult: SafeRunResult<ISOMsg>
                    var httpISOMsgResponse : ISOMsg? = request

                    if(isNibssRouted(remoteConnectionInfo)){
                        requeryResult =  isoSocketHelper.send(request, isRetry, timeout)
                    } else {
                        val jsonRequest = convertToHttpPayload(request)
                        val (httpResponse, httpError) = safeRunIO {
                            tcpToHttpClient
                                .service
                                .sendRequest(
                                    mti = request.mti,
                                    request = jsonRequest,
                                    route = "${remoteConnectionInfo.host}:${remoteConnectionInfo.port}"
                                )
                        }
                        if (httpResponse != null && httpResponse.isSuccessful) {
                            httpISOMsgResponse = httpResponse.toISOMsg(request)
                        }
                        requeryResult = SafeRunResult(httpISOMsgResponse)

                    }

                    // Criteria for adopting new result
                    if (
                        result.data == null
                        || result.data!!.responseCode39 != "00" // previous response code failed
                        || request.retrievalReferenceNumber37 != result.data!!.retrievalReferenceNumber37 // previous response rrn mismatch
                    ) {
                        result = requeryResult
                    }

                    // Continue on error
                    val responseMsg = result.data ?: continue

                    // Continue on rrn mismatch
                    if (request.retrievalReferenceNumber37 != responseMsg.retrievalReferenceNumber37) {
                        continue
                    }

                    // Continue on "Issuer or switch" response
                    if (responseMsg.responseCode39 == "91") {
                        continue
                    }

                    // Exit loop on success
                    if (result.error == null) {
                        break
                    }
                }
            }
        }

        return result
    }

    private fun splitTrigger(trigger : String, responseCode : String) : Boolean {
        return trigger.split(",").any { it.equals(responseCode, ignoreCase = true) }
    }

    private suspend fun handleSettlement(
        remoteConnectionInfo: RemoteConnectionInfo,
        transaction: FinancialTransaction,
    ) {
        when (transactionType) {
            TransactionType.Purchase,
            TransactionType.CashAdvance,
            TransactionType.CashBack,
            TransactionType.PreAuth,
            TransactionType.SalesComplete,
            -> {
                val posNotification = PosNotificationModel.create(transaction, localStorage)
                posNotification.metadata?.appName = "${getString(R.string.app_name)} ${appConfig.versionName}"
                posNotification.metadata?.ptsp = getString(R.string.ptsp_name)
                posNotification.institution?.bankName = localStorage.institutionName
                posNotification.institution?.website = getString(R.string.institution_website)
                posNotification.transaction?.merchantDetails = posParameter.managementData.cardAcceptorLocation
                posNotification.transaction?.merchantID = posParameter.managementData.cardAcceptorId
                posNotification.cardData?.expiryDate = cardData.exp
                val authorizationTokenOnLogin = localStorage.authorizationToken

                if (remoteConnectionInfo is RoutingConnectionInfo) {
                    posNotification.connectionInfo = remoteConnectionInfo
                }

                val singlePosNotification = posNotification.singlePosNotificationMapper()
                firebaseAnalytics.logEvent("Pos_Transaction_Notification_Request", Bundle().apply {
                    putString("pos_notification_request", Json.encodeToString(SinglePosNotification.serializer(), singlePosNotification))
                })
                withContext(Dispatchers.IO){
                    val singlePosNotificationId = posDatabase.singlePosNotificationDao().save(singlePosNotification)
                    singlePosNotification.apply { id = singlePosNotificationId.toInt() }
                }

                val(response) = executePosNotificationTransaction(
                    fetcher = { posApiService.initiateCardWithdrawalNotification(
                        request = posNotification,
                        authToken = "Bearer $authorizationTokenOnLogin"
                    ) },
                    reFetcher = { posApiService.initiateCardWithdrawalNotification(
                        request = posNotification,
                        authToken = "Bearer $authorizationTokenOnLogin"
                    ) },
                    isSettlementTime = true,
                    dialogProvider = dialogProvider,
                )

                response ?: return

                if(response.isSuccessful == true){
                    withContext(Dispatchers.IO) {
                        posDatabase.singlePosNotificationDao().delete(singlePosNotification.id)
                    }
                    firebaseAnalytics.logEvent("Pos_Transaction_Notification_Response", Bundle().apply {
                        putString("pos_notification_response", Json.encodeToString(PosNotificationModelResponse.serializer(), response))
                    })
                }
            } else -> {}
        }
    }

    private suspend fun attemptReversal(isoSocketHelper: IsoSocketHelper, request: ISOMsg, mti : String, remoteConnectionInfo: RemoteConnectionInfo) : SafeRunResult<ISOMsg> {
        var result = SafeRunResult<ISOMsg>(null)
        var success  = false

        if (transactionType != TransactionType.Purchase) {
            return result
        }

        withContext(Dispatchers.IO) {
            delay(1000)

            val reversal = request.generateReversal(cardData).apply {
                processingCode3 = processingCode("00")
                messageReasonCode56 = "4021"
                acquiringInstIdCode32 = localStorage.institutionCode
                terminalId41 = config.terminalId
                applyManagementData(isoSocketHelper.parameters.managementData)
            }

            if(isNibssRouted(remoteConnectionInfo)){
                success = isoSocketHelper.attempt(
                    request = reversal,
                    maxAttempts = 4,
                ) {

                    delay(1000)

                    reversal.mti = mti.padStart(4, '0')
                }

                result = SafeRunResult(IsoSocketHelperSingleton.getResponse())
            }
            else{
                var httpISOMsgResponse : ISOMsg? = reversal
                for(attempt in 1 .. 4){
                    val jsonRequest = convertToHttpPayload(reversal)
                    val (httpResponse, err) = safeRunIO {
                        tcpToHttpClient.service.sendRequest(mti = reversal.mti,
                            request = jsonRequest, route = "${remoteConnectionInfo.host}:${remoteConnectionInfo.port}")
                    }

                    delay(1000)

                    reversal.mti = mti.padStart(4, '0')

                    httpResponse ?: continue
                    if(httpResponse.isSuccessful){
                        httpISOMsgResponse = httpResponse.toISOMsg(reversal)
                        success = true
                        break
                    }
                }

                result = SafeRunResult(httpISOMsgResponse)
            }

            if (!success) {
                val reversalRecord = Reversal(
                    isoMsg = reversal,
                    cardType = cardTransactionType(request).type,
                ).apply {
                    nodeName = isoSocketHelper.remoteConnectionInfo.nodeName
                    if (isoSocketHelper.remoteConnectionInfo is RoutingConnectionInfo) {
                        connectionInfo = isoSocketHelper.remoteConnectionInfo
                    }
                }
                posDatabase.reversalDao().save(reversalRecord)
            }
        }

        return result
    }

//    fun processingCode(code: String) = "$code${viewModel.accountType.value?.code ?: "00"}00"

    fun processingCode(code : String) = "$code${"00"}${"00"}"

    fun goBack(view: View?) {
        onBackPressed()
    }

    private fun isNfcAllowedForBothTriggers(): Boolean{
        val isNfcAllowedForFeatureFlagging = transactionList?.contains(NFC)?: false
        val isNfcAllowedFromHomeScreenToggle = localStorage.isNfcEnabledOrDisabled

        when {
            isNfcAllowedForFeatureFlagging && isNfcAllowedFromHomeScreenToggle  -> return true
            !isNfcAllowedForFeatureFlagging && isNfcAllowedFromHomeScreenToggle -> return false
            isNfcAllowedForFeatureFlagging && !isNfcAllowedFromHomeScreenToggle -> return false
        }
        return false
    }

    protected fun showAmountPage() =
        showAmountPage("Enter Amount (Naira)") { amount ->
            viewModel.amountString.value = amount.toString()
            sessionData.amount = amount
            sessionData.transactionType = transactionType
            confirmAmounts(sessionData) {
                requestCard()
            }
        }

    abstract fun onSelectAccountType()
    abstract fun onReadCard(cardData: CardData)

    internal fun onTransactionDidFinish() {
        posManager.cardReader.endWatch()
        dialogProvider.hideProgressBar()
//        dialogProvider.hideCountdownProgressBar()
        val cardReaderEvent = viewModel.cardReaderEvent.value
        if (cardReaderEvent == CardReaderEvent.CHIP || cardReaderEvent == CardReaderEvent.CHIP_FAILURE) {
            mainScope.launch {
                posManager.cardReader.onRemoveCard {
                    if (it == CardReaderEvent.REMOVED || it == CardReaderEvent.CANCELLED) {
                        finish()
                    }
                }
            }
        }
    }

    private val screenStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_SCREEN_OFF) {
                posManager.cardReader.endWatch()
                finish()
            }
        }
    }

    override fun onDestroy() {
        safeRun {
            stopTimer()
            unregisterReceiver(screenStateReceiver)
            posManager.cardReader.endWatch()
            posManager.cleanUpEmv()
            viewModel.clearAmount()
            dialogProvider.cancelDialogProvider()
            dialogProvider.cancelCountdownDialogProvider()
        }
        super.onDestroy()
    }
}

class RequeryTypeSingleton{
    companion object {
        private var requeryType : Int? = null

        fun setRequeryType(requery: Int?){
            requeryType = requery
        }

        fun getRequeryType() : Int?{
            return requeryType
        }
    }
}
