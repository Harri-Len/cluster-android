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
import com.cluster.core.data.api.retrofitService
import com.cluster.core.util.*
import com.cluster.pos.api.PosApiService
import com.cluster.pos.card.*
import com.cluster.pos.data.PosPreferences
import com.cluster.pos.data.create
import com.cluster.pos.extension.*
import com.cluster.pos.helpers.CardPaymentAIDConverter
import com.cluster.pos.helpers.IsoSocketHelper
import com.cluster.pos.model.RetryConfigs
import com.cluster.pos.model.RoutingConnectionInfo
import com.cluster.pos.model.getCurrentlySupportedRoute
import com.cluster.pos.models.FinancialTransaction
import com.cluster.pos.models.PosNotification
import com.cluster.pos.models.PosTransaction
import com.cluster.pos.models.Reversal
import com.cluster.pos.printer.PrinterStatus
import com.cluster.pos.printer.posReceipt
import com.cluster.pos.service.CallHomeService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jpos.iso.ISOMsg
import org.koin.android.ext.android.get
import org.koin.android.ext.android.inject
import org.koin.core.parameter.parametersOf
import java.net.ConnectException
import java.time.Instant
import java.util.*
import kotlin.concurrent.schedule

@SuppressLint("Registered")
abstract class CardTransactionActivity : PosActivity() {
    private val posManager: PosManager by inject { parametersOf(this) }
    internal val sessionData: PosManager.SessionData get() = posManager.sessionData
    internal val viewModel: PosTransactionViewModel by viewModels()
    private val preferences by lazy {getSharedPreferences("JSON_STORAGE", 0)}
    internal var previousMessage: ISOMsg? = null
    abstract var transactionType: TransactionType
    private lateinit var cardData: CardData
    private val posApiService: PosApiService by retrofitService()
    private val posPreferences: PosPreferences by inject()
    private val callHomeService: CallHomeService by inject()
    lateinit var posParameter: PosParameter

    @SuppressLint("SetTextI18n")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        posParameter = get()

        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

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
                Log.d("SocketConnection", "The route for dukpt is ${sessionData.getDukptConfig}")
                sessionData.getPosParameter = ::getPosParameter
                Log.d("SocketConnection", "The route for pos parameter is ${sessionData.getPosParameter}")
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
            dialogProvider.showProgressBar("Loading card functions")
            posManager.loadEmv()
            delay(1000)
            dialogProvider.hideProgressBar()

            if (Platform.hasPrinter) {
                val printerStatus = withContext(Dispatchers.Default) { printer.check() }
                if (printerStatus != PrinterStatus.READY) {
                    dialogProvider.showErrorAndWait(printerStatus.message)
                    finish()
                    return@launch
                }
            }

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

                    showSelectAccountScreen { accountType ->
                        viewModel.accountType.value = accountType
                        onSelectAccountType()
                    }

                    if(Platform.deviceType != 7) {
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

    override fun onDestroy() {
        safeRun {
            stopTimer()
            unregisterReceiver(screenStateReceiver)
            posManager.cardReader.endWatch()
            posManager.cleanUpEmv()
        }
        super.onDestroy()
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
            posManager.cardReader.endWatch()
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

                    if (cardData.exp.substring(0, 4).toInt() < thisMonth) {
                        dialogProvider.hideProgressBar()
                        renderTransactionFailure("Invalid Card")

                        return@launch
                    }

                    if(Platform.deviceType != 7) {
                        if (cardData.pinBlock.isBlank()) {
                            dialogProvider.hideProgressBar()
                            renderTransactionFailure("Could not validate PIN")
                            return@launch
                        }
                    }
                    val route = getSupportedRoute(cardData.pan, viewModel.amount.value!!)
                    Log.d("SupportedRoute", "The supported route based on card pan and amount is $route")
                    if (route == InvalidRemoteConnectionInfos) {
                        dialogProvider.hideProgressBar()
                        renderTransactionFailure("No supported route for this card/amount combination")
                        return@launch
                    }

                    Log.d("SocketConnection", "The config ${route.pinEncryption?.pinConfiguration}")
                    Log.d("SocketConnection", "The ip ${route.host}")
                    Log.d("SocketConnection", "The node name ${route.nodeName}")
                    Log.d("SocketConnection", "The ssl enabled ${route.sslEnabled}")
                    Log.d("SocketConnection", "The port ${route.port}")

                    onReadCard(cardData)
                }
                CardTransactionStatus.UserCancel -> renderTransactionFailure("Transaction Cancelled")
                CardTransactionStatus.Failure -> renderTransactionFailure("Failed to read card")
                CardTransactionStatus.Timeout -> renderTransactionFailure("Timeout while reading card")
                CardTransactionStatus.OfflinePinVerifyError -> renderTransactionFailure("Wrong PIN. Card Restricted")
                CardTransactionStatus.CardRestricted -> renderTransactionFailure("Card Restricted")
                CardTransactionStatus.CardExpired -> renderTransactionFailure("Card Expired")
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

    fun makeRequest(request: ISOMsg) = mainScope.launch {
        stopTimer()

        val supportedRoute = posPreferences.binCardRoutes?.getCurrentlySupportedRoute(request.pan!!, viewModel.amount.value!!)
        Log.d("SocketConnection", "The remote connection from the config class ${config.remoteConnectionInfo}")
        Log.d("SocketConnection", "The supported route to make request is $supportedRoute")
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
        if (cardData.pinBlock.isEmpty()) {
            dialogProvider.showProgressBar("Pin Ok")
            delay(1000)
        }

        dialogProvider.showProgressBar("Receiving...")
        callHomeService.stopCallHomeTimer()
        // Log transaction before making request
        withContext(Dispatchers.IO) {
            val posTransactionId = posDatabase.posTransactionDao().save(posTransaction)
            posTransaction.apply { id = posTransactionId.toInt() }
        }

        val requeryConfig = remoteConnectionInfo.retryConfigurations
        val (response, error) = withContext(Dispatchers.IO) {
            Log.d("SocketConnection", "The transaction request mti is ${request.mti}")
            if (request.mti != "0200" || requeryConfig.isEmpty()) {
                Log.d("SocketConnection", "Checking to see if it entered here")
                return@withContext isoSocketHelper.send(request)
            }

            handleRetryRequest(
                isoSocketHelper = isoSocketHelper,
                retryConfiguration = requeryConfig,
                request = request,
            )
        }

        try {
            callHomeService.startCallHomeTimer()

            if (error != null) {
                firebaseCrashlytics.recordException(error)
            }

            if (response == null) {
                showTransactionStatusPage(this@CardTransactionActivity, posTransaction, preferences)

                // Routes currently only support either Requery or Reversal but not both
                if (requeryConfig == null) {
                    //attemptReversal(isoSocketHelper, request)
                }

                val receipt = posReceipt(
                    this@CardTransactionActivity,
                    posTransaction = posTransaction,
                    isCustomerCopy = true,
                    preferences = preferences
                )
                printer.printAsync(receipt)

                return@launch
            }

            // Abort if response rrn does not match request
            if (request.retrievalReferenceNumber37 != response.retrievalReferenceNumber37) {
                response.responseCode39 = "X6"
                posTransaction.responseCode = "X6"
            }

            response.set(4, request.transactionAmount4)

            val transaction = FinancialTransaction(response, cardType = cardType).apply {
                createdAt = Instant.now()
                cardHolder = cardData.holder
                aid = cardData.aid
                nodeName = remoteConnectionInfo.nodeName
                if (remoteConnectionInfo is RoutingConnectionInfo) {
                    connectionInfo = remoteConnectionInfo
                }
            }

            withContext(Dispatchers.IO) {
                posDatabase.runInTransaction {
                    posDatabase.financialTransactionDao().save(transaction)
                    posTransaction.responseCode = response.responseCode39
                    posDatabase.posTransactionDao().save(posTransaction)
                }
            }

            if (response.isSuccessful) {
                handleSettlement(
                    remoteConnectionInfo = remoteConnectionInfo,
                    transaction = transaction,
                )
                if (transactionType == TransactionType.Balance) {
                    val additionalAmount = response.additionalAmounts54?.substring(8,20)
                    val amountDouble = additionalAmount?.toDoubleOrNull()?.div(100)
                    posTransaction.amount = amountDouble?.toCurrencyFormat() ?: "NGN0.00"
                }
            }

            showTransactionStatusPage(this@CardTransactionActivity, posTransaction, preferences)
            val receipt = posReceipt(
                this@CardTransactionActivity,
                posTransaction = posTransaction,
                isCustomerCopy = true,
                preferences = preferences
            )
            printer.printAsync(receipt)
        } catch (ex: Exception) {
            showTransactionStatusPage(this@CardTransactionActivity, posTransaction, preferences)
            firebaseCrashlytics.recordException(ex)
            debugOnly { Log.e("CardTrans", ex.message, ex) }
            if (request.mti == "0200") {
                //attemptReversal(isoSocketHelper, request)
            }
        } finally {
            dialogProvider.hideProgressBar()
        }
    }

    private suspend fun handleRetryRequest(
        retryConfiguration: List<RetryConfiguration?>,
        request: ISOMsg,
        isoSocketHelper: IsoSocketHelper,
    ): SafeRunResult<ISOMsg> {
        Log.d("SocketConnection", "this is where the request is sent from")
        var result = SafeRunResult<ISOMsg>(null)
        var newResult: SafeRunResult<ISOMsg>
        var isRetry = false
        var isReversal = false
        var timeout = 0
        for (retryConfigs in retryConfiguration){
            for (attempts in 1 .. (retryConfigs!!.attempts + 1)){
                when(retryConfigs.type){
                    RetryConfigs.REVERSAL.type -> {
                        if(retryConfigs.trigger.contains(",")){
                            val splitTrigger = retryConfigs.trigger.split(",")
                            for(trigger in splitTrigger){
                                if (trigger.contains(result.data?.responseCode39.orEmpty())){
                                    isReversal = true
                                    request.mti = "0${retryConfigs.messageTypeIndicator}"
                                }
                            }
                        } else {
                            if(retryConfigs.trigger == result.data?.responseCode39) {
                                isReversal = true
                                request.mti = "0${retryConfigs.messageTypeIndicator}"
                            }
                        }
                        if(isReversal) {
                            delay(5000)
                            attemptReversal(
                                isoSocketHelper = isoSocketHelper,
                                request = request,
                                mti = request.mti
                            )
                        }
                    }
                    RetryConfigs.REQUERY.type -> {
                        if(retryConfigs.trigger.contains(",")){
                            val splitTrigger = retryConfigs.trigger.split(",")
                            for(trigger in splitTrigger){
                                if (trigger.contains(result.data?.responseCode39.orEmpty())){
                                    isRetry = true
                                    request.mti = "0${retryConfigs.messageTypeIndicator}"
                                }
                            }
                        } else {
                            if(retryConfigs.trigger == result.data?.responseCode39) {
                                isRetry = true
                                request.mti = "0${retryConfigs.messageTypeIndicator}"
                            }
                        }
                        timeout = retryConfigs.timeout
                        if(isRetry){
                            delay(20000)
                            runOnUiThread { dialogProvider.showProgressBar("Retrying...$attempts") }
                        }
                    }
                }
                newResult = isoSocketHelper.send(request, isRetry, timeout)

                // Criteria for adopting new result
                if (
                    result.data == null
                    || result.data!!.responseCode39 != "00" // previous response code failed
                    || request.retrievalReferenceNumber37 != result.data!!.retrievalReferenceNumber37 // previous response rrn mismatch
                ) {
                    result = newResult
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

        return result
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
                val posNotification = PosNotification.create(transaction)
                posNotification.terminalId = config.terminalId
                posNotification.nodeName = remoteConnectionInfo.nodeName
                if (remoteConnectionInfo is RoutingConnectionInfo) {
                    posNotification.connectionInfo = remoteConnectionInfo
                }
                withContext(Dispatchers.IO) {
                    posDatabase.posNotificationDao().save(posNotification)
                }
                posApiService.logPosNotification(
                    posDatabase,
                    appConfig,
                    posConfig,
                    posNotification
                )
            }
            else -> {

            }
        }
    }

    private suspend fun attemptReversal(isoSocketHelper: IsoSocketHelper, request: ISOMsg, mti : String) {
        if (transactionType != TransactionType.Purchase) {
            return
        }

        runOnUiThread {
            dialogProvider.showProgressBar("Transmission Error \nReversing...")
        }

        withContext(Dispatchers.IO) {
            delay(1000)

            val reversal = request.generateReversal(cardData).apply {
                processingCode3 = processingCode("00")
                messageReasonCode56 = "4021"
                applyManagementData(isoSocketHelper.parameters.managementData)
            }

            val success = isoSocketHelper.attempt(
                request = reversal,
                maxAttempts = 4,
            ) {
                runOnUiThread {
                    dialogProvider.showProgressBar("Reversing...$it")
                }

                delay(1000)

                reversal.mti = mti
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

        runOnUiThread {
            dialogProvider.hideProgressBar()
        }
    }

    fun processingCode(code: String) = "$code${viewModel.accountType.value?.code ?: "00"}00"

    fun goBack(view: View?) {
        onBackPressed()
    }

    protected fun showAmountPage() =
        showAmountPage("Enter Amount (Naira)") { amount ->
            viewModel.amountString.value = amount.toString()
            sessionData.amount = amount
            sessionData.transactionType = transactionType
            confirmAmounts(sessionData) {
                readCard()
            }
        }

    abstract fun onSelectAccountType()
    abstract fun onReadCard(cardData: CardData)

    internal fun onTransactionDidFinish() {
        posManager.cardReader.endWatch()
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
}
