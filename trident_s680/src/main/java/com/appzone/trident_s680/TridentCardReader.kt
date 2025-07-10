package com.appzone.trident_s680

import com.appzone.trident_s680.emv.EmvConfig
import com.appzone.trident_s680.util.LedControl
import com.appzone.trident_s680.util.SearchCardConfig
import com.cluster.core.ui.CreditClubActivity
import com.cluster.pos.PosConfig
import com.cluster.pos.PosManager
import com.cluster.pos.PosParameter
import com.cluster.pos.card.CardData
import com.cluster.pos.card.CardReader
import com.cluster.pos.card.CardReaderEvent
import com.cluster.pos.card.CardReaderEventListener
import com.cluster.pos.extensions.hexBytes
import com.trendit.basesdk.POSDeviceManager
import com.trendit.basesdk.card.CardConstants
import com.trendit.basesdk.device.emv.EMVDevice
import com.trendit.basesdk.device.emv.EMVTermConfig
import com.trendit.basesdk.device.emv.EMVTransData
import com.trendit.basesdk.device.emv.KernelID
import com.trendit.basesdk.device.emv.TransFlow
import com.trendit.basesdk.device.emv.TransType
import com.trendit.basesdk.device.icc.ICCCardSearchResult
import com.trendit.basesdk.device.icc.OnICCCardHandlerListener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

class TridentCardReader(
    private val activity: CreditClubActivity,
    private val sessionData: PosManager.SessionData,
    private val emvDevice: EMVDevice,
    private val defaultPosParameter: PosParameter
) : CardReader, KoinComponent {
    private val dialogProvider = activity.dialogProvider
    private var cardReaderEvent: CardReaderEvent = CardReaderEvent.CANCELLED
    private var cardEventStatus : CardReaderEvent = CardReaderEvent.Unknown
    private val smartCardDevice by lazy {
        POSDeviceManager.getInstance().iccCardDevice ?: throw IllegalStateException("EMV device not initialized")
    }
    private var userCancel = false
    private var isSessionOver = false
    override suspend fun waitForCard(): CardReaderEvent {
        dialogProvider.showProgressBar(
            title = "Please insert card",
            message = "Waiting...",
            isCancellable = true
        ) {
            onClose {
                userCancel = true
                deviceClose()
                if (!activity.isFinishing) activity.finish()
            }
        }
        delay(200)
        cardReaderEvent = suspendCoroutine { continuation ->
            CoroutineScope(Dispatchers.Main).launch {
                detectCard(continuation)
            }
        }
        dialogProvider.hideProgressBar()
        return cardReaderEvent
    }
    override suspend fun read(amountStr: String): CardData? {
        val cardData: CardData? = suspendCoroutine { continuation ->
            if (!smartCardDevice.isCardExist) {
                return@suspendCoroutine dialogProvider.showError("No card detected, please insert card") {
                    onClose {
                        CoroutineScope(Dispatchers.Main).launch {
                            waitForCard()
                        }
                    }
                }
            }
            dialogProvider.showProgressBar("Processing", "IC Card Detected...")
            val terminalConfig = EMVTermConfig()
            val managementData = get<PosParameter>().managementData
            terminalConfig.terminalNo = get<PosConfig>().terminalId
            terminalConfig.merchantNo = managementData.cardAcceptorId
            terminalConfig.terminalCapabilities = EmvConfig.TERMINAL_CAPABILITIES
            terminalConfig.countryCode =    EmvConfig.COUNTRY_CODE
            terminalConfig.transCurrencyCode = EmvConfig.TRANS_CURRENCY_CODE
            terminalConfig.terminalType = EmvConfig.TERMINAL_TYPE
            terminalConfig.transCurrencyExp = EmvConfig.TRANS_CURRENCY_EXP
            terminalConfig.isForceOnline = true
            emvDevice.termConfig = terminalConfig

            val transData = EMVTransData()
            transData.amount = sessionData.amount
            transData.otherAmount = 0
            transData.kernelID = KernelID.ICC_KERNEL_ID_0_EMV
            transData.transType = TransType.TRANS_TYPE_PURCHASE
            transData.flow = TransFlow.SDK_ICC_ALL_FLOW
            transData.transDate = SimpleDateFormat("yyMMdd", Locale.getDefault()).format(Date())
            transData.transTime =  SimpleDateFormat("hhmmss", Locale.getDefault()).format(Date())
            transData.channelType = EMVTransData.Channel_Type_IC
            transData.traceNo =  "000001"
            transData.fixAID = null

            val emvListener = TridentEmvListener(
                emvDevice = emvDevice,
                activity = activity,
                sessionData = sessionData,
                cardReaderEvent = cardReaderEvent,
                continuation = continuation,
                defaultPosParameter = defaultPosParameter,
                transData = transData
            )
            emvDevice.process(transData, emvListener)
        }
        return cardData
    }
    override fun endWatch() {
        isSessionOver = true
        emvDevice.processEnd()
    }
    override suspend fun onRemoveCard(onEventChange: CardReaderEventListener) {
        if (!userCancel && !isSessionOver) {
            if(!smartCardDevice.isCardExist){
                userCancel = true
                deviceClose()
                onEventChange(CardReaderEvent.REMOVED)
            }
        }
    }
    private suspend fun startSearchCard(vararg cards: Int) : CardReaderEvent {
        if (cards.isEmpty()) {
            return CardReaderEvent.CANCELLED
        }
        for (card in cards) {
            when (card) {
                SearchCardConfig.CARD_IC -> {
                    val cardExists = waitForCardExistence(30_000)
                    if (cardExists) {
                        smartCardDevice.listenForCard(smartCardHandlerListener, 4 * 1000)
                        return CardReaderEvent.CHIP
                    } else {
                        cardEventStatus = CardReaderEvent.Timeout
                    }
                }
                SearchCardConfig.CARD_MSR -> {
                    return CardReaderEvent.MAG_STRIPE
                }
                SearchCardConfig.CARD_RF -> {
                    return CardReaderEvent.NFC
                }
            }
        }
        return CardReaderEvent.CANCELLED
    }
    private val smartCardHandlerListener = object : OnICCCardHandlerListener() {
        override fun handleCardReaderResult(resultCode: Int, result: ICCCardSearchResult) {
            when (resultCode) {
                CardConstants.RESULT_SUCCESS -> {
                    cardEventStatus = CardReaderEvent.CHIP
                }
                CardConstants.RESULT_ERROR_MULTI_CARD -> {
                    cardEventStatus = CardReaderEvent.HYBRID
                }
                CardConstants.RESULT_ERR_READFAIL -> {
                    cardEventStatus = CardReaderEvent.CHIP_FAILURE
                }
                CardConstants.RESULT_ERR_GENERAL_ERROR -> {
                    cardEventStatus = CardReaderEvent.CHIP_FAILURE
                }
                CardConstants.RESULT_ERR_TIMEOUT -> {
                    cardEventStatus = CardReaderEvent.Timeout
                }
                CardConstants.RESULT_ERR_CANCEL -> {
                    cardEventStatus = CardReaderEvent.CANCELLED
                }
                else -> {
                    cardEventStatus = CardReaderEvent.Unknown
                }
            }
        }
    }
    private suspend fun detectCard(continuation: Continuation<CardReaderEvent>){
        while (true) {
            if (userCancel) {
                return continuation.resume(CardReaderEvent.CANCELLED)
            }
            val status = startSearchCard(SearchCardConfig.CARD_IC, SearchCardConfig.CARD_RF, SearchCardConfig.CARD_MSR)
            if(cardEventStatus == CardReaderEvent.Unknown){
                continue
            }
            if(status == CardReaderEvent.CHIP){
                return continuation.resume(cardEventStatus)
            }
        }
    }
    private suspend fun waitForCardExistence(timeoutMillis: Long = 20_000): Boolean {
        val startTime = System.currentTimeMillis()
        while (System.currentTimeMillis() - startTime < timeoutMillis) {
            if (smartCardDevice.isCardExist) {
                return true
            }
            delay(200)
        }
        return false
    }

    private fun deviceClose(){
        smartCardDevice.cancel()
        LedControl.close()
    }
}