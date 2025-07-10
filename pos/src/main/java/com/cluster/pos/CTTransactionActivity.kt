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
import com.cluster.core.data.GOKOLLECT_CLIENT
import com.cluster.core.data.api.CardTransferService
import com.cluster.core.data.api.retrofitService
import com.cluster.core.data.model.*
import com.cluster.core.data.prefs.newTransactionReference
import com.cluster.core.data.response.ApiResponse
import com.cluster.core.util.*
import com.cluster.pos.card.*
import com.cluster.pos.converter.TcpToHttpClient
import com.cluster.pos.converter.convertToHttpPayload
import com.cluster.pos.converter.isNibssRouted
import com.cluster.pos.converter.toISOMsg
import com.cluster.pos.data.PosPreferences
import com.cluster.pos.data.create
import com.cluster.pos.extension.*
import com.cluster.pos.helpers.CardPaymentAIDConverter
import com.cluster.pos.helpers.IsoSocketHelper
import com.cluster.pos.helpers.IsoSocketHelperSingleton
import com.cluster.pos.model.RoutingConnectionInfo
import com.cluster.pos.model.getCurrentlySupportedRoute
import com.cluster.pos.models.CardTransferUpdateStatus
import com.cluster.pos.models.PosTransaction
import com.cluster.pos.models.Reversal
import com.cluster.pos.printer.PrinterStatus
import com.cluster.pos.printer.goKollectCTReceipt
import com.cluster.pos.printer.posCTReceipt
import com.cluster.pos.service.CallHomeService
import com.google.firebase.perf.FirebasePerformance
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
import java.math.BigDecimal
import java.math.RoundingMode
import java.net.ConnectException
import java.time.Instant
import java.util.*
import kotlin.concurrent.schedule
import kotlin.math.roundToInt

@SuppressLint("Registered")
abstract class CTTransactionActivity : PosActivity() {
    private val posManager : PosManager by inject { parametersOf(this) }
    private val sessionData : PosManager.SessionData get() = posManager.sessionData
    private val preferences by lazy{getSharedPreferences("JSON_STORAGE", 0)}
    internal val viewModel : CardTransferViewModel by viewModels()
    private var newResponse : ISOMsg? = null
    abstract var transactionType: TransactionType
    private lateinit var cardData: CardData
    private var multiplyConstant : Double = 100.00
    private var totalCalculatedAmount : Double? = 0.00
    private val cardTransferService: CardTransferService by retrofitService()
    private val goKollectCTService : CardTransferService by retrofitService()
    private val posPreferences: PosPreferences by inject()
    private val callHomeService: CallHomeService by inject()
    lateinit var posParameter: PosParameter
    private val tcpToHttpClient : TcpToHttpClient by inject()
    private val retrievalReferenceNumber by lazy {
        localStorage.newTransactionReference()
    }
    private var cardDataType : String = ""
    private var isGoKollectPayment : Boolean = false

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

        val withdrawalAmount = intent.getStringExtra("transferAmount")
        val transactionFee = intent.getStringExtra("transactionCharge")
        val newWithdrawalAmount = withdrawalAmount?.toDouble()?.roundTo2dp()
        val newTransactionFee = transactionFee?.toDouble()?.roundTo2dp()

        totalCalculatedAmount = newWithdrawalAmount?.plus(newTransactionFee!!)
        val totalAmount = totalCalculatedAmount!!.roundTo2dp()

        viewModel.transferLongAmount.value = roundUpToTwoDecimalPlaces(totalAmount.times(multiplyConstant)).toLong()
        viewModel.transferAmount.value = totalAmount
        viewModel.multiplicationConstant.value = multiplyConstant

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

    fun requestCard() {
        mainScope.launch {
            dialogProvider.showProgressBar("Loading card functions")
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

                    showSelectAccountScreen { accountType ->
                        viewModel.accountType.value = accountType
                        sessionData.transactionType = transactionType
                        onSelectAccountType()
                    }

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

    private fun roundUpToTwoDecimalPlaces(value: Double): Double {
        val decimalValue = BigDecimal(value)
        val roundedValue = decimalValue.setScale(2, RoundingMode.UP)
        return roundedValue.toDouble()
    }

    private fun Double.roundTo2dp() =
        (this * 100.0).roundToInt()/100.0

    override fun onDestroy() {
        safeRun {
            stopTimer()
            unregisterReceiver(screenStateReceiver)
            posManager.cardReader.endWatch()
            posManager.cleanUpEmv()
            dialogProvider.cancelDialogProvider()
        }
        super.onDestroy()
    }

    fun readCard() {
        stopTimer()
        posManager.sessionData.amount = viewModel.transferLongAmount.value!!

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

                    if(Platform.deviceType !in setOf(7,9, 10)) {
                        if (cardData.pinBlock.isBlank()) {
                            dialogProvider.hideProgressBar()
                            renderTransactionFailure("Could not validate PIN")
                            return@launch
                        }
                    }

                    val route = getSupportedRoute(cardData.pan, viewModel.transferAmount.value!!)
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
        val transactionCharge = intent.getStringExtra("transactionCharge")?.toDouble()?.roundTo2dp().toString()
        val bankCode = intent.getStringExtra("bankCode")
        val agentPin = intent.getStringExtra("agentPin")
        val rrn = intent.getStringExtra("rrn")
        var isgoKollect = intent.getBooleanExtra("isGoKollectPayment", false)
        isGoKollectPayment = isgoKollect

        val supportedRoute =
            posPreferences.binCardRoutes?.getCurrentlySupportedRoute(request.pan!!, viewModel.transferAmount.value!!)
        val remoteConnectionInfo = supportedRoute ?: config.remoteConnectionInfo
        posParameter = remoteConnectionInfo.getParameter(this@CTTransactionActivity)

        val serializer = Additional.serializer()
        val agent = localStorage.agent
        val additional = Additional()
        additional.agentCode = agent?.agentCode
        additional.terminalId = agent?.terminalID

        this@CTTransactionActivity.cardDataType  = CardPaymentAIDConverter[cardData.aid] ?: "Unknown Card"

        val pan = request.pan
        val first6 = pan?.substring(0,6)
        val last4 = pan?.takeLast(4)
        val finalPanString = "$first6*********$last4"
        val transferAmounts = request.transactionAmount4?.toDouble()?.div(viewModel.multiplicationConstant.value!!)

        val cardWithdrawalDetails = CardWithdrawalDetails (
            withdrawalAmount = transferAmounts.toString(),
            bankName = getString(R.string.pos_acquirer),
            maskedPan = finalPanString,
            transactionType = transactionType.toString(),
            stan = request.stan11,
            cardType = cardDataType,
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

        val initiateRequest = InitiateTransaction(
            retrievalReferenceNumber = retrievalReferenceNumber,
            agentPin = agentPin,
            agentPhoneNumber = localStorage.agentPhone,
            institutionCode = localStorage.institutionCode,
            deviceNumber = localStorage.deviceNumber,
            geoLocation = localStorage.lastKnownLocation,
            requestReference =  retrievalReferenceNumber,
            applyFee = true,
            feeAmount = transactionCharge,
            feeBearerAccount = "Agent",
            feeSuspenseAccount = localStorage.agentPhone,
            additionalInformation = Json.encodeToString(serializer, additional),
            terminalID = agent?.terminalID,
            fundsTransferDetails = FundsTransferDetails (
                beneficiaryAccountNumber = beneficiaryAccountNumber,
                beneficiaryAccountName = beneficiaryAccountName,
                nameEnquirySessionID = null,
                beneficiaryBankCode = bankCode,
                beneficiaryBankName = beneficiaryBankName,
                narration = narration,
                isToRelatedCommercialBank = true,
                transferAmount = transferAmount
            ),
            cardWithdrawalDetails = cardWithdrawalDetails
        )

        val initiateGKRequest = InitiateGKTransaction(
            transferAmount = transferAmount,
            retrievalReferenceNumber = rrn,
            agentPin = agentPin,
            agentPhoneNumber = localStorage.agentPhone,
            institutionCode = localStorage.institutionCode,
            deviceNumber = localStorage.deviceNumber,
            geoLocation = localStorage.lastKnownLocation,
            requestReference = rrn,
            applyFee = true,
            feeAmount = transactionCharge,
            feeBearerAccount = "Agent",
            feeSuspenseAccount = localStorage.agentPhone,
            additionalInformation = Json.encodeToString(serializer, additional),
            terminalID = agent?.terminalID,
            cardWithdrawalDetails = cardWithdrawalDetails
        )

        dialogProvider.showProgressBar("Initiating Transaction")
        var response : ApiResponse<InitiateTransactionResponse>? = null
        var error : Exception? = null

        if(isGoKollectPayment){
            val (gkResponse, gkerror) = safeRunIO {
                goKollectCTService.initiateGoKollectTransaction(initiateGKRequest)
            }
            response = gkResponse
            error = gkerror
        }
        else{
            val(cTResponse, cTError) = safeRunIO {
                cardTransferService.initiateTransaction(initiateRequest)
            }
            response = cTResponse
            error = cTError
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
        onInitiateTransaction(cardData, request.stan11.toString(), request.retrievalReferenceNumber37.toString())
    }

    fun makeRequest(request: ISOMsg) = mainScope.launch {
        stopTimer()
        val supportedRoute =
            posPreferences.binCardRoutes?.getCurrentlySupportedRoute(request.pan!!, viewModel.transferAmount.value!!)
        val remoteConnectionInfo = supportedRoute ?: config.remoteConnectionInfo
        posParameter = remoteConnectionInfo.getParameter(this@CTTransactionActivity)

        request.apply {
            applyManagementData(posParameter.managementData)
            acquiringInstIdCode32 = localStorage.institutionCode
            terminalId41 = config.terminalId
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
            cardType = cardDataType,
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

        val requeryConfig = remoteConnectionInfo.retryConfigurations
        var response : ISOMsg? = request
        var error : Exception? = null

        if(isNibssRouted(remoteConnectionInfo)) {
            val (isResponse, err) = withContext(Dispatchers.IO) {
                return@withContext isoSocketHelper.send(request)
            }
            response = isResponse

            if (err != null) {
                error = err
            }

        }

        if(!isNibssRouted(remoteConnectionInfo)){
            val jsonRequest = convertToHttpPayload(request)
            val (httpResponse, err) = safeRunIO {
                tcpToHttpClient.service.sendRequest(mti = request.mti,
                    request = jsonRequest, route = "${remoteConnectionInfo.host}:${remoteConnectionInfo.port}")
            }
            if (httpResponse != null && httpResponse.isSuccessful) {
                    response = httpResponse.toISOMsg(request)
            }
            if(httpResponse != null && !httpResponse.isSuccessful){
                dialogProvider.showError("Error sending request")
            }

            if(httpResponse == null){
                response = null
            }
            if (err != null) {
                error = err
            }
        }

        if((response == null || response.hasFailed ) && request.mti == "0200") {
            val (requeryResponse, errors) = withContext(Dispatchers.IO) {
                handleRequeryRequest(
                    isoSocketHelper = isoSocketHelper,
                    retryConfiguration = requeryConfig,
                    responseCode = response?.responseCode39,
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

        val transferAmount = intent.getStringExtra("transferAmount").let { it ?: "" }
        val beneficiaryAccountNumber = intent.getStringExtra("beneficiaryAccountNumber").let { it ?: "" }
        val beneficiaryAccountName = intent.getStringExtra("beneficiaryAccountName").let { it ?: "" }
        val beneficiaryBankName = intent.getStringExtra("beneficiaryBankName").let { it ?: "" }
        val transferNarration = intent.getStringExtra("narration").let { it ?: "" }
        val customerName = intent.getStringExtra("customerName").let{it ?: ""}
        val serviceType = intent.getStringExtra("serviceType").let{it ?: ""}
        val description = intent.getStringExtra("description").let{it ?: ""}

        val newBeneficiaryAcctNumber = if(!isGoKollectPayment) maskBeneficiaryAccount(beneficiaryAccountNumber) else ""
        val cardTransferRequest =
            CardTransferReportRequest(
                transferAmount = transferAmount,
                beneficiaryName = beneficiaryAccountName,
                beneficiaryAccountNumber = newBeneficiaryAcctNumber,
                narration = transferNarration
            )

        val goKollectCTReportRequest = GoKollectCTReportRequest(
            transferAmount = transferAmount,
            customerName = customerName,
            serviceType = serviceType,
            description = description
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
                showTransactionStatusPage(this@CTTransactionActivity, posTransaction, cardTransferRequest, goKollectCTReportRequest, beneficiaryBankName, preferences, null)

                if (Platform.hasPrinter) {
                    val printerStatus = withContext(Dispatchers.Default) { printer.check() }
                    if (printerStatus != PrinterStatus.READY) {
                        dialogProvider.showErrorAndWait(printerStatus.message)
                        return@launch
                    } else {
                        val receipt = posCTReceipt(
                            this@CTTransactionActivity,
                            posTransaction = posTransaction,
                            isCustomerCopy = true,
                            bankName = beneficiaryBankName,
                            cardTransferReportRequest = cardTransferRequest,
                            preferences = preferences
                        )
                        val receiptgk = goKollectCTReceipt(
                            this@CTTransactionActivity,
                            posTransaction = posTransaction,
                            isCustomerCopy = true,
                            goKollectCTReportRequest = goKollectCTReportRequest,
                            preferences = preferences
                        )

                        printer.printAsync(if (isGoKollectPayment) receiptgk else receipt)
                    }
                }
                return@launch
            }

            if (request.retrievalReferenceNumber37 != response.retrievalReferenceNumber37) {
                response.responseCode39 = "X6"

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

            if(!response.isSuccessful){
                withContext(Dispatchers.IO){
                    updateTransactionStatus(
                        reference = viewModel.reference.value.orEmpty(),
                        responseCode = response.responseCode39.orEmpty()
                    )
                }
            }

            response.set(4, request.transactionAmount4)

            if (response.isSuccessful) {
                withContext(Dispatchers.IO){
                    updateTransactionStatus(
                        reference = viewModel.reference.value.orEmpty(),
                        responseCode = response.responseCode39.orEmpty()
                    )
                }
            }
            posTransaction.responseCode = response.responseCode39

            showTransactionStatusPage(this@CTTransactionActivity, posTransaction, cardTransferRequest, goKollectCTReportRequest, beneficiaryBankName, preferences, response)

            if (Platform.hasPrinter) {
                val printerStatus = withContext(Dispatchers.Default) { printer.check() }
                if (printerStatus != PrinterStatus.READY) {
                    dialogProvider.showErrorAndWait(printerStatus.message)
                    return@launch
                } else {
                    val receipt = posCTReceipt(
                        this@CTTransactionActivity,
                        posTransaction = posTransaction,
                        isCustomerCopy = true,
                        bankName = beneficiaryBankName,
                        cardTransferReportRequest = cardTransferRequest,
                        preferences = preferences
                    )

                    val receiptgk = goKollectCTReceipt(
                        this@CTTransactionActivity,
                        posTransaction = posTransaction,
                        isCustomerCopy = true,
                        goKollectCTReportRequest = goKollectCTReportRequest,
                        preferences = preferences
                    )

                    printer.printAsync(if (isGoKollectPayment) receiptgk else receipt)
                }
            }
        } catch (ex: Exception){
            showTransactionStatusPage(this@CTTransactionActivity, posTransaction, cardTransferRequest, goKollectCTReportRequest, beneficiaryBankName, preferences, null)
            firebaseCrashlytics.recordException(ex)
            debugOnly { Log.e("CardTransfer", ex.message, ex) }
            if (request.mti == "0200") {
                handleRequeryRequest(requeryConfig, request, null, isoSocketHelper, remoteConnectionInfo = remoteConnectionInfo)
            }
        } finally {
            dialogProvider.hideProgressBar()
        }
    }

    private suspend fun updateTransactionStatus(
        reference : String,
        responseCode: String
    ){
        var response : ApiResponse<String>? = null
        var error : Exception? = null

        if(isGoKollectPayment){
            val (gkResponse, gkError) = safeRunIO {
                goKollectCTService.completeGoKollectCT(
                    geoLocation = localStorage.lastKnownLocation,
                    reference = reference,
                    institutionCode = localStorage.institutionCode!!,
                    responseCode = responseCode
                )
            }
            response = gkResponse
            error = gkError
        }
        else{
            val (cTResponse, cTError) = safeRunIO {
                cardTransferService.updateStatus(
                    geoLocation = localStorage.lastKnownLocation,
                    reference = reference,
                    institutionCode = localStorage.institutionCode!!,
                    responseCode = responseCode
                )
            }
            response = cTResponse
            error = cTError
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
                    isRetry = splitTrigger(requeryConfig.trigger, responseCode.orEmpty()) && attempt > 1 == true
                    if(isRetry){
                        RequeryTypeSingleton.setRequeryType(RetryFilter.REQUERY.type)
                        val mti = requeryConfig.messageTypeIndicator.padStart(4, '0')
                        request.mti = if (attempt > 2 && result.error !is ConnectException) mti.plus(1) else mti
                        timeout = requeryConfig.timeout
                        runOnUiThread { dialogProvider.showProgressBar("Retrying...$attempt") }
                    }

                    var requeryResult: SafeRunResult<ISOMsg>
                    var httpISOMsgResponse : ISOMsg? = request

                    if(isNibssRouted(remoteConnectionInfo)){
                        requeryResult =  isoSocketHelper.send(request, isRetry, timeout)
                    }
                    else{
                        val jsonRequest = convertToHttpPayload(request)
                        val (httpResponse, err) = safeRunIO {
                            tcpToHttpClient.service.sendRequest(mti = request.mti,
                                request = jsonRequest, route = "${remoteConnectionInfo.host}:${remoteConnectionInfo.port}")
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
        if (responseCode == null) {
            return trigger.split(",").any { it.equals("NULL", ignoreCase = true) }
        }

        // If responseCode is not null, return true if any part of trigger matches it ignoring case
        return trigger.split(",").any { it.equals(responseCode, ignoreCase = true) }
    }

    private suspend fun attemptReversal(isoSocketHelper: IsoSocketHelper, request: ISOMsg, mti : String, remoteConnectionInfo: RemoteConnectionInfo) : SafeRunResult<ISOMsg> {
        var result = SafeRunResult<ISOMsg>(null)
        var success  = false

        if (transactionType != TransactionType.Purchase) {
            return result
        }

        runOnUiThread {
            dialogProvider.showProgressBar("Reversing...")
        }

        withContext(Dispatchers.IO) {
            delay(1000)

            val reversal = request.generateReversal(cardData).apply {
                processingCode3 = processingCode("00")
                messageReasonCode56 = "4021"
                acquiringInstIdCode32 = localStorage.institutionCode
                applyManagementData(isoSocketHelper.parameters.managementData)
            }

            if(isNibssRouted(remoteConnectionInfo)){
                success = isoSocketHelper.attempt(
                    request = reversal,
                    maxAttempts = 4,
                ) {
                    runOnUiThread {
                        dialogProvider.showProgressBar("Reversing...$it")
                    }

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
                    runOnUiThread { dialogProvider.showProgressBar("Reversing...$attempt") }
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

        runOnUiThread {
            dialogProvider.hideProgressBar()
        }

        return result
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
        val currentRoute = posPreferences.binCardRoutes?.getCurrentlySupportedRoute(pan, amount)
        return currentRoute ?: config.remoteConnectionInfo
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

    private fun maskBeneficiaryAccount(beneficiaryAccountNumber: String?): String {
        return "${beneficiaryAccountNumber?.substring(0, 5)}******${beneficiaryAccountNumber?.takeLast(3)}"
    }
}