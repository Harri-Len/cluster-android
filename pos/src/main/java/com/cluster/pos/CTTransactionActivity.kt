package com.cluster.pos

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
import com.cluster.core.util.format
import com.cluster.core.util.safeRun
import com.cluster.core.util.toCurrencyFormat
import com.cluster.pos.api.PosApiService
import com.cluster.pos.card.*
import com.cluster.pos.data.PosPreferences
import com.cluster.pos.model.getSupportedRoute
import com.cluster.pos.printer.PrinterStatus
import com.cluster.pos.service.CallHomeService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jpos.iso.ISOMsg
import org.koin.android.ext.android.get
import org.koin.android.ext.android.inject
import org.koin.core.parameter.parametersOf
import java.time.Instant
import java.util.*
import kotlin.concurrent.schedule

abstract class CTTransactionActivity : PosActivity() {
    private val posManager : PosManager by inject { parametersOf(this) }
    internal val sessionData : PosManager.SessionData get() = posManager.sessionData
    internal val viewModel : CardTransferViewModel by viewModels()
    internal var previousMessage: ISOMsg? = null
    abstract var transactionType: TransactionType
    private lateinit var cardData: CardData
    private val posApiService: PosApiService by retrofitService()
    private val posPreferences: PosPreferences by inject()
    private val callHomeService: CallHomeService by inject()
    lateinit var posParameter: PosParameter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        posParameter = get()

        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }

        val transferAmount = intent.getStringExtra("transferAmount")
        val withdrawalAmount = intent.getStringExtra("withdrawalAmount")
        val beneficiaryAccountNumber = intent.getStringExtra("beneficiaryAccountNumber")
        val beneficiaryAccountName = intent.getStringExtra("beneficiaryAccountName")
        val beneficiaryBankName = intent.getStringExtra("beneficiaryBankName")
        val narration = intent.getStringExtra("narration")
        val transactionCharge = intent.getStringExtra("transactionCharge")
        val agentPin = intent.getStringExtra("agentPin")

        registerReceiver(screenStateReceiver, filter)

        withdrawalAmount.apply{
            viewModel.withdrawalLongAmount.value = withdrawalAmount?.toLongOrNull()
            viewModel.withdrawalAmount.value = (withdrawalAmount?.toDoubleOrNull() ?: 0.0)
        }

        viewModel.withdrawalAmount.observe(this){
            viewModel.withdrawalAmountCurrencyFormat.value = it.toCurrencyFormat()
            viewModel.withdrawalAmountNumberFormat.value = it.format()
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

                    if (cardEvent == CardReaderEvent.CHIP) {
                        mainScope.launch {
                            posManager.cardReader.onRemoveCard { finish() }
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
        posManager.sessionData.amount = viewModel.withdrawalLongAmount.value!! * 100

        val cardLimit: Double = localStorage.agent?.cardLimit ?: 50000.0
        if (cardLimit < posManager.sessionData.amount / 100) {
            showError("The limit for this transaction is NGN${cardLimit}")
            return
        }

        mainScope.launch {
            posManager.cardReader.endWatch()
            val cardData = posManager.cardReader.read(viewModel.withdrawalAmountCurrencyFormat.value!!)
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

                    if (cardData.pinBlock.isBlank()) {
                        dialogProvider.hideProgressBar()
                        renderTransactionFailure("Could not validate PIN")
                        return@launch
                    }

                    val route = getSupportedRoute(cardData.pan, viewModel.withdrawalAmount.value!!)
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