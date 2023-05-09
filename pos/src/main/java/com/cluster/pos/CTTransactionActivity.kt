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
import com.cluster.core.data.api.CardTransferService
import com.cluster.core.data.api.retrofitService
import com.cluster.core.data.model.*
import com.cluster.core.data.prefs.newTransactionReference
import com.cluster.core.util.*
import com.cluster.pos.card.*
import com.cluster.pos.data.PosPreferences
import com.cluster.pos.data.create
import com.cluster.pos.extension.*
import com.cluster.pos.helpers.IsoSocketHelper
import com.cluster.pos.model.ConnectionInfo
import com.cluster.pos.model.getSupportedRoute
import com.cluster.pos.models.CardTransferUpdateStatus
import com.cluster.pos.models.FinancialTransaction
import com.cluster.pos.models.PosTransaction
import com.cluster.pos.models.Reversal
import com.cluster.pos.printer.PrinterStatus
import com.cluster.pos.printer.posCTReceipt
import com.cluster.pos.service.CallHomeService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import org.jpos.iso.ISOMsg
import org.koin.android.ext.android.get
import org.koin.android.ext.android.inject
import org.koin.core.parameter.parametersOf
import java.net.ConnectException
import java.time.Instant
import java.util.*
import kotlin.concurrent.schedule

@SuppressLint("Registered")
abstract class CTTransactionActivity : PosActivity() {
    private val posManager : PosManager by inject { parametersOf(this) }
    internal val sessionData : PosManager.SessionData get() = posManager.sessionData
    internal val viewModel : CardTransferViewModel by viewModels()
    abstract var transactionType: TransactionType
    private lateinit var cardData: CardData
    private var multiplyConstant : Double = 0.00
    private val cardTransferService: CardTransferService by retrofitService()
    private val posPreferences: PosPreferences by inject()
    private val callHomeService: CallHomeService by inject()
    lateinit var posParameter: PosParameter
    private val retrievalReferenceNumber by lazy {
        localStorage.newTransactionReference()
    }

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

        val withdrawalAmount = intent.getStringExtra("transferAmount")
        val transactionFee = intent.getStringExtra("transactionCharge")
        Log.d("CardTransferBug", "The withdrawal amount from the JP compose screen is: $withdrawalAmount")
        Log.d("CardTransferBug", "The transfer fee from the JP compose screen is: $transactionFee")

        val totalAmount = withdrawalAmount?.toDoubleOrNull()?.plus(transactionFee?.toDoubleOrNull()!!)
        Log.d("CardTransferBug", "The addition of both fees is: $totalAmount")
        Log.d("CardTransferBug", "The addition of both fees is converted to string: ${totalAmount.toString()}")
        Log.d("CardTransferBug", "The addition of both fees multiplied by 100: ${totalAmount?.times(100.00)}")

        val checkTotalAmountForDecimal = totalAmount.toString().contains(".")
        Log.d("CardTransferBug", "check total amount for decimal: $checkTotalAmountForDecimal")
        if(checkTotalAmountForDecimal){
            val valueAfterTheDecimalPoint = totalAmount.toString().substringAfter(".")
            Log.d("CardTransferBug", "Value after the decimal point: $valueAfterTheDecimalPoint")
            if(valueAfterTheDecimalPoint.isNotEmpty() && valueAfterTheDecimalPoint.toInt() > 0){
                multiplyConstant = 100.0
                viewModel.multiplicationConstant.value = multiplyConstant
            }
            val lengthOfValueAfterDecimalPoint = valueAfterTheDecimalPoint.length
            Log.d("CardTransferBug", "length of the value after the decimal point: $lengthOfValueAfterDecimalPoint")
            if(lengthOfValueAfterDecimalPoint == 1 || lengthOfValueAfterDecimalPoint == 2){
                multiplyConstant = 100.00
                viewModel.multiplicationConstant.value = multiplyConstant
            }
        }

        viewModel.transferLongAmount.value = totalAmount?.times(multiplyConstant)?.toLong()
        viewModel.transferAmount.value = totalAmount ?: 0.0

        Log.d("CardTransferBug", "The constant used to multiply this guy is $multiplyConstant")
        Log.d("CardTransferBug", "The view model transfer long amount is ${viewModel.transferLongAmount.value}")
        Log.d("CardTransferBug", "The view model transfer amount is ${viewModel.transferAmount.value}")

        viewModel.transferAmount.observe(this){
            viewModel.transferAmountCurrencyFormat.value = it.toCurrencyFormat()
            viewModel.transferAmountNumberFormat.value = it.format()
        }

        checkParameters()
    }

    fun processingCode(code: String) = "$code${viewModel.accountType.value?.code ?: "00"}00"

    fun goBack(view: View?) {
        onBackPressed()
    }

    abstract fun onPosReady()
    abstract fun onSelectAccountType()
    abstract fun onReadCard(cardData: CardData)
    abstract fun onInitiateTransaction(cardData: CardData)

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
                    posPreferences.binRoutes?.getSupportedRoute(pan, amount)?.dukptConfig
                }
                sessionData.getPosParameter = ::getPosParameter
                onPosReady()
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
                        sessionData.transactionType = transactionType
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
        posManager.sessionData.amount = viewModel.transferLongAmount.value!!
        Log.d("CardTransferBug", "The amount passed to the device sdk is ${posManager.sessionData.amount}")

        val cardLimit: Double = localStorage.agent?.cardLimit ?: 50000.0
        if (cardLimit < posManager.sessionData.amount / viewModel.multiplicationConstant.value!!) {
            showError("The limit for this transaction is NGN${cardLimit}")
            return
        }

        mainScope.launch {
            posManager.cardReader.endWatch()
            val cardData = posManager.cardReader.read(viewModel.transferAmountCurrencyFormat.value!!)
            if (cardData == null) {
                renderTransactionFailure("Transaction Cancelled", "")
                return@launch
            }
            this@CTTransactionActivity.cardData = cardData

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

                    val route = getSupportedRoute(cardData.pan, viewModel.transferAmount.value!!)
                    if (route == InvalidRemoteConnectionInfo) {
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
                CardTransactionStatus.NoPin -> renderTransactionFailure("No PIN entered")
                else -> renderTransactionFailure(EmvErrorMessage[cardData.ret])
            }
        }
    }

    fun initiateTransaction(request: ISOMsg) = mainScope.launch {
        val transferAmount = intent.getStringExtra("transferAmount")
        val beneficiaryAccountNumber = intent.getStringExtra("beneficiaryAccountNumber")
        val beneficiaryAccountName = intent.getStringExtra("beneficiaryAccountName")
        val beneficiaryBankName = intent.getStringExtra("beneficiaryBankName")
        val narration = intent.getStringExtra("narration")
        val transactionCharge = intent.getStringExtra("transactionCharge")
        val bankCode = intent.getStringExtra("bankCode")
        val agentPin = intent.getStringExtra("agentPin")

        val supportedRoute =
            posPreferences.binRoutes?.getSupportedRoute(request.pan!!, viewModel.transferAmount.value!!)
        val remoteConnectionInfo = supportedRoute ?: config.remoteConnectionInfo
        posParameter = remoteConnectionInfo.getParameter(this@CTTransactionActivity)

        val serializer = Additional.serializer()
        val agent = localStorage.agent
        var additional = Additional()
        additional.agentCode = agent?.agentCode
        additional.terminalId = agent?.terminalID

        val cardType = when (cardData.aid) {
            "A0000000032020" -> "VISA"
            "A0000000031010", "A0000000032010" -> "VISA Debit"
            "A0000004540010" -> "Etranzact Genesis Card"
            "A0000004540011" -> "Etranzact Genesis Card"
            "A0000000042203" -> "MasterCard US"
            "A0000000041010" -> "MasterCard"
            "A0000000044010" -> "MasterCard"
            "A0000000041030" -> "MasterCard"
            "A0000000046000" -> "MasterCard Specific"
            "A0000000043060" -> "MasterCard Specific"
            "A0000000042010" -> "MasterCard Specific"
            "A0000000043010" -> "MasterCard Specific"
            "A0000000045010" -> "MasterCard Specific"
            "A0000003710001" -> "InterSwitch Verve Card"
            else -> "Unknown Card"
        }

        val pan = request.pan
        val first6 = pan?.substring(0,6)
        val last4 = pan?.takeLast(4)
        val finalPanString = "$first6*********$last4"
        val transferAmounts = request.transactionAmount4?.toDouble()?.div(viewModel.multiplicationConstant.value!!)
        Log.d("CardTransferBug", "The amount retrieved from the SDK: $transferAmounts")
        Log.d("CardTransferBug", "The amount retrieved from the SDK request: ${request.transactionAmount4}")

        val request = InitiateTransaction(
            retrievalReferenceNumber = retrievalReferenceNumber,
            agentPin = agentPin,
            agentPhoneNumber = localStorage.agentPhone,
            institutionCode = localStorage.institutionCode,
            deviceNumber = localStorage.deviceNumber,
            geoLocation = localStorage.lastKnownLocation,
            requestReference = retrievalReferenceNumber,
            applyFee = true,
            feeAmount = transactionCharge,
            feeBearerAccount = "Agent",
            feeSuspenseAccount = localStorage.agentPhone,
            additionalInformation = Json.encodeToString(serializer, additional),
            terminalID = agent?.terminalID,
            fundsTransferDetails = FundsTransferDetails(
                beneficiaryAccountNumber = beneficiaryAccountNumber,
                beneficiaryAccountName = beneficiaryAccountName,
                nameEnquirySessionID = null,
                beneficiaryBankCode = bankCode,
                beneficiaryBankName = beneficiaryBankName,
                narration = narration,
                isToRelatedCommercialBank = true,
                transferAmount = transferAmount
            ),
            cardWithdrawalDetails = CardWithdrawalDetails(
                withdrawalAmount = transferAmounts.toString(),
                bankName = getString(R.string.pos_acquirer),
                maskedPan = finalPanString,
                transactionType = transactionType.toString(),
                stan = request.stan11,
                cardType = cardType,
                expiryDate = request.cardExpirationDate14,
                responseCode = "XX",
                appName = "${getString(R.string.app_name)} ${appConfig.versionName}",
                ptspName = getString(R.string.ptsp_name),
                website = getString(R.string.institution_website),
                merchantDetails = posParameter.managementData.cardAcceptorLocation,
                cardholderName = cardData.holder,
                merchantID = posParameter.managementData.cardAcceptorId,
                nodeName = remoteConnectionInfo.nodeName,
                accountType = viewModel.accountType.value.toString(),
                rrn = request.retrievalReferenceNumber37
            )
        )

        dialogProvider.showProgressBar("Initiating Transaction")
        val(response, error) = safeRunIO {
            cardTransferService.initiateTransaction(request)
        }
        dialogProvider.hideProgressBar()
        if(error != null){
            if(error is SerializationException || error.isKotlinNPE()) {
                dialogProvider.showError("Unable to initiate transaction")
            }
            dialogProvider.showError(error.getMessage(context = this@CTTransactionActivity))
            return@launch
        }
        if(response == null){
            dialogProvider.showError("No response from server")
            return@launch
        }
        if(!response.isUssdSuccess()){
            dialogProvider.showError(response.message)
            return@launch
        }
        viewModel.reference.value = response.data?.reference
        onInitiateTransaction(cardData)
    }

    fun makeRequest(request: ISOMsg) = mainScope.launch {
        stopTimer()
        val supportedRoute =
            posPreferences.binRoutes?.getSupportedRoute(request.pan!!, viewModel.transferAmount.value!!)
        val remoteConnectionInfo = supportedRoute ?: config.remoteConnectionInfo
        posParameter = remoteConnectionInfo.getParameter(this@CTTransactionActivity)

        request.apply {
            applyManagementData(posParameter.managementData)
            acquiringInstIdCode32 = localStorage.institutionCode
            terminalId41 = config.terminalId
        }

        val cardType = when (cardData.aid) {
            "A0000000032020" -> "VISA"
            "A0000000031010", "A0000000032010" -> "VISA Debit"
            "A0000004540010" -> "Etranzact Genesis Card"
            "A0000004540011" -> "Etranzact Genesis Card"
            "A0000000042203" -> "MasterCard US"
            "A0000000041010" -> "MasterCard"
            "A0000000044010" -> "MasterCard"
            "A0000000041030" -> "MasterCard"
            "A0000000046000" -> "MasterCard Specific"
            "A0000000043060" -> "MasterCard Specific"
            "A0000000042010" -> "MasterCard Specific"
            "A0000000043010" -> "MasterCard Specific"
            "A0000000045010" -> "MasterCard Specific"
            "A0000003710001" -> "InterSwitch Verve Card"
            else -> "Unknown Card"
        }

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

        //Save transaction in the DB before sending request online
        withContext(Dispatchers.IO){
            val posTransactionId = posDatabase.posTransactionDao().save(posTransaction)
            posTransaction.apply { id = posTransactionId.toInt() }
        }

        val requeryConfig = remoteConnectionInfo.requeryConfig
        val (response, error) = withContext(Dispatchers.IO) {
            if (request.mti != "0200" || requeryConfig == null || requeryConfig.maxRetries < 1) {
                return@withContext isoSocketHelper.send(request)
            }

            handleRetryableRequest(
                requeryConfig = requeryConfig,
                request = request,
                isoSocketHelper = isoSocketHelper
            )
        }

        val transferAmount = intent.getStringExtra("transferAmount")
        val beneficiaryAccountNumber = intent.getStringExtra("beneficiaryAccountNumber")
        val beneficiaryAccountName = intent.getStringExtra("beneficiaryAccountName")
        val transferNarration = intent.getStringExtra("narration")

        val newBeneficiaryAcctNumber = "" +
                "${beneficiaryAccountNumber?.substring(0,5)}" +
                "******${beneficiaryAccountNumber?.takeLast(3)}"
        val cardTransferRequest = CardTransferReportRequest(
            transferAmount = transferAmount,
            beneficiaryName = beneficiaryAccountName,
            beneficiaryAccountNumber = newBeneficiaryAcctNumber,
            narration = transferNarration
        )

        try{
            callHomeService.startCallHomeTimer()

            if(error != null){
                firebaseCrashlytics.recordException(error)
            }

            if (response == null) {
                withContext(Dispatchers.IO){
                    updateTransactionStatus(
                        reference = viewModel.reference.value!!,
                        responseCode = "null"
                    )
                }
                showTransactionStatusPage(this@CTTransactionActivity, posTransaction, cardTransferRequest)

                // Routes currently only support either Requery or Reversal but not both
                if (requeryConfig == null) {
                    attemptReversal(isoSocketHelper, request)
                }
                val receipt = posCTReceipt(
                    this@CTTransactionActivity,
                    posTransaction = posTransaction,
                    isCustomerCopy = true,
                    cardTransferReportRequest = cardTransferRequest
                )
                printer.printAsync(receipt)

                return@launch
            }

            if (request.retrievalReferenceNumber37 != response.retrievalReferenceNumber37) {
                response.responseCode39 = "X6"
                posTransaction.responseCode = "X6"

                withContext(Dispatchers.IO){
                    updateTransactionStatus(
                        reference = viewModel.reference.value!!,
                        responseCode = response.responseCode39!!
                    )
                }
            }

            if(response.responseCode39 == "91"){
                withContext(Dispatchers.IO){
                    updateTransactionStatus(
                        reference = viewModel.reference.value!!,
                        responseCode = "91"
                    )
                }
            }

            response.set(4, request.transactionAmount4)

            val transaction = FinancialTransaction(response, cardType = cardType).apply {
                createdAt = Instant.now()
                cardHolder = cardData.holder
                aid = cardData.aid
                nodeName = remoteConnectionInfo.nodeName
                if (remoteConnectionInfo is ConnectionInfo) {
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
                withContext(Dispatchers.IO){
                    updateTransactionStatus(
                        reference = viewModel.reference.value!!,
                        responseCode = response.responseCode39!!
                    )
                }
                if (transactionType == TransactionType.Balance) {
                    val additionalAmount = response.additionalAmounts54?.substring(8,20)
                    val amountDouble = additionalAmount?.toDoubleOrNull()?.div(100)
                    posTransaction.amount = amountDouble?.toCurrencyFormat() ?: "NGN0.00"
                }
            }
            showTransactionStatusPage(this@CTTransactionActivity, posTransaction, cardTransferRequest)
            val receipt = posCTReceipt(
                this@CTTransactionActivity,
                posTransaction = posTransaction,
                isCustomerCopy = true,
                cardTransferReportRequest = cardTransferRequest
            )
            printer.printAsync(receipt)
        } catch (ex: Exception){
            showTransactionStatusPage(this@CTTransactionActivity, posTransaction, cardTransferRequest)
            firebaseCrashlytics.recordException(ex)
            debugOnly { Log.e("CardTrans", ex.message, ex) }
            if (request.mti == "0200") {
                attemptReversal(isoSocketHelper, request)
            }
        } finally {
            dialogProvider.hideProgressBar()
        }
    }

    private suspend fun updateTransactionStatus(
        reference : String,
        responseCode: String
    ){
        val (response, error) = safeRunIO {
            cardTransferService.updateStatus(
                geoLocation = localStorage.lastKnownLocation,
                reference = reference,
                institutionCode = localStorage.institutionCode!!,
                responseCode = responseCode
            )
        }

        if(!response!!.isUssdSuccess() || error != null){
            val updateStatusDbRequest = CardTransferUpdateStatus()
            updateStatusDbRequest.institutionCode = localStorage.institutionCode!!
            updateStatusDbRequest.reference = reference
            updateStatusDbRequest.responseCode = responseCode

            posDatabase.runInTransaction {
                posDatabase.cardTransferUpdateStatusDao().save(updateStatusDbRequest)
            }
        }

        if(response.isUssdSuccess()){
            debugOnly {
                debug("Transaction updated successfully")
            }
        }
    }

    private suspend fun handleRetryableRequest(
        requeryConfig: RequeryConfig,
        request: ISOMsg,
        isoSocketHelper: IsoSocketHelper,
    ): SafeRunResult<ISOMsg> {
        var result = SafeRunResult<ISOMsg>(null)

        for (attempt in 1..(requeryConfig.maxRetries + 1)) {
            val isRetry = attempt > 1
            if (isRetry) {
                delay(20000)
                request.mti =
                    if (attempt > 2 && result.error !is ConnectException) "0221" else "0220"
                runOnUiThread { dialogProvider.showProgressBar("Retrying...$attempt") }
            }

            val newResult = isoSocketHelper.send(request, isRetry)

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

        return result
    }

    private suspend fun attemptReversal(isoSocketHelper: IsoSocketHelper, request: ISOMsg) {
        if (request.mti != "0200") {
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

                reversal.mti = "0421"
            }

            if (!success) {
                val reversalRecord = Reversal(
                    isoMsg = reversal,
                    cardType = cardTransactionType(request).type,
                ).apply {
                    nodeName = isoSocketHelper.remoteConnectionInfo.nodeName
                    if (isoSocketHelper.remoteConnectionInfo is ConnectionInfo) {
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

    private fun getPosParameter(pan: String, amount: Double): PosParameter {
        return getSupportedRoute(pan, amount).getParameter(this)
    }

    private fun getSupportedRoute(pan: String, amount: Double): RemoteConnectionInfo {
        val supportedRoute = posPreferences.binRoutes?.getSupportedRoute(pan, amount)
        return supportedRoute ?: config.remoteConnectionInfo
    }

    private fun finishWithError(message: String) {
        dialogProvider.showError(message) {
            onClose {
                finish()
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