package com.appzone.horizonpay

import android.os.Bundle
import com.appzone.horizonpay.utils.Constants
import com.cluster.core.ui.CreditClubActivity
import com.cluster.pos.PosManager
import com.cluster.pos.PosParameter
import com.cluster.pos.card.CardData
import com.cluster.pos.card.CardReader
import com.cluster.pos.card.CardReaderEvent
import com.cluster.pos.card.CardReaderEventListener
import com.cluster.pos.card.TransactionType
import com.horizonpay.smartpossdk.aidl.IAidlDevice
import com.horizonpay.smartpossdk.aidl.emv.AidlCheckCardListener
import com.horizonpay.smartpossdk.aidl.emv.EmvTermConfig
import com.horizonpay.smartpossdk.aidl.emv.EmvTransData
import com.horizonpay.smartpossdk.aidl.magcard.TrackData
import com.horizonpay.smartpossdk.data.EmvConstant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.internal.toHexString
import org.koin.core.component.KoinComponent
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

class HorizonCardReader(
    private val activity: CreditClubActivity,
    private val device : IAidlDevice,
    private val sessionData: PosManager.SessionData,
    private val posParameter: PosParameter
) : CardReader, KoinComponent{
    private var cardReader = device.cardReader
    private var emv = device.emvL2
    private val dialogProvider = activity.dialogProvider
    private var cardReaderEvent: CardReaderEvent = CardReaderEvent.CANCELLED
    private var isSupportICCard = 0
    private var isSupportNFCCard = 0
    private var nfcSupport = false
    private var isCardInserted = false
    var chipFailure = false
    private var userCancel = false
    private var isSessionOver = false

    override suspend fun waitForCard(): CardReaderEvent {
        dialogProvider.showProgressBar("Opening device", "Please wait...", true) {
            onClose {
                userCancel = true
                deviceClose()
            }
        }
        updateCardWaitingProgress("Insert or Tap Card")
        cardReaderEvent = if ( cardReader.isSupport ) {
            withContext(Dispatchers.IO) {
                detectCard()
            }
        } else {
            CardReaderEvent.CHIP_FAILURE
        }
        dialogProvider.hideProgressBar()
        println("CHECKPOINT $cardReaderEvent")
        return cardReaderEvent
    }

    private fun deviceClose(){
        cardReader.cancelSearchCard()
    }

    override suspend fun read(amountStr: String): CardData? {
        val cardData : CardData? = suspendCoroutine { continuation ->
//            dialogProvider.showProgressBar("Processing", if(isCardInserted) "IC Card detected..." else "Please hold card firmly to contactless device..") {
//                onClose {
//                    continuation.resume(null)
//                }
//            }
            deviceClose()
            println("CHECKPOINT : WE GOT HERE")
            setEmvTransactionDataExt()
            val terminalConfig = EmvTermConfig()
            terminalConfig.capability = Constants.TERMINAL_CAPABILITY
            terminalConfig.countryCode = Constants.COUNTRY_CODE
            terminalConfig.transCurrCode = Constants.CURRENCY_CODE
            terminalConfig.extCapability = Constants.EXTERNAL_TERM_CAP
            emv.termConfig = terminalConfig
            val emvTransactionData = EmvTransData()
            emvTransactionData.amount = sessionData.amount
            emvTransactionData.otherAmount = 0
            emvTransactionData.isForceOnline = true
            emvTransactionData.emvFlowType = EmvConstant.EmvTransFlow.FULL

            val emvListener = HorizonListener(
                activity = activity,
                device = device,
                sessionData = sessionData,
                continuation = continuation,
                defaultPosParameter = posParameter
            )
            CoroutineScope(Dispatchers.IO).launch {
                emv.startEmvProcess(emvTransactionData, emvListener)
            }
        }

        return cardData
    }

    override fun endWatch() {
        isSessionOver = true
        emv.stopEmvProcess()
    }

    override suspend fun onRemoveCard(onEventChange: CardReaderEventListener) {
        if(!userCancel && !isSessionOver){
            userCancel = true
            deviceClose()
            onEventChange(CardReaderEvent.REMOVED)
        }
    }

    private fun updateCardWaitingProgress(text: String = "Please insert card") {
        dialogProvider.showProgressBar(text, "Waiting...", isCancellable = true) {
            onClose {
                userCancel = true
                isCardInserted = false
                nfcSupport = false
                deviceClose()
                if (!activity.isFinishing) activity.finish()
            }
        }
    }

    private fun setEmvTransactionDataExt(){
        val config = Bundle()
        config.putInt(EmvConstant.EmvTransDataConstants.KERNEL_MODE, 0x01)
        config.putByte(EmvConstant.EmvTransDataConstants.TRANS_TYPE, (0x00).toByte())
        config.putStringArrayList(EmvConstant.EmvTerminalConstraints.CONFIG , arrayListOf("DF81180170", "DF81190118", "DF811B0130"))
        emv.setTransDataConfigExt(config)
    }

    private suspend fun detectCard(): CardReaderEvent {
        var hybridDetected = false

        while (true) {
            if (userCancel) {
                return CardReaderEvent.CANCELLED
            }
            val ret = checkCard()

            if (ret == CardReaderEvent.MAG_STRIPE) {
                if (!chipFailure) {
                    hybridDetected = true
                    updateCardWaitingProgress("Card is chip card. Please Insert Card")
                }
                else
                    return CardReaderEvent.MAG_STRIPE
            }
            else if (ret == CardReaderEvent.CHIP || ret == CardReaderEvent.NFC) {
                val powerOn = powerOnIcc()

                if (powerOn && isCardInserted){
                    return CardReaderEvent.CHIP
                }

                if(powerOn && nfcSupport) {
                    return CardReaderEvent.NFC
                }

                if (!powerOn && !hybridDetected) {
                    return CardReaderEvent.CHIP_FAILURE
                }

                chipFailure = !powerOn

                updateCardWaitingProgress("ICC Failure. Please Swipe Card")
            }
        }
    }

    private fun powerOnIcc() : Boolean {
        isSupportICCard = cardReader.readICReader()
        isSupportNFCCard = cardReader.readRFReader()
        return isSupportICCard == 0 || isSupportNFCCard == 0
    }

    private suspend fun checkCard() : CardReaderEvent =
        suspendCoroutine {
            cardReader.searchCard(true, true, true, 100, object : AidlCheckCardListener.Stub() {
                override fun onFindMagCard(trackData: TrackData?) {
                    it.resume(CardReaderEvent.MAG_STRIPE)
                }

                override fun onSwipeCardFail() {
                    chipFailure = true
                    it.resume(CardReaderEvent.CHIP_FAILURE)
                }

                override fun onFindICCard() {
                    isCardInserted = true
                    it.resume(CardReaderEvent.CHIP)
                }

                override fun onFindRFCard(p0: Int) {
                    nfcSupport = true
                    it.resume(CardReaderEvent.NFC)
                }

                override fun onTimeout() {
                    it.resume(CardReaderEvent.Timeout)
                }

                override fun onCancelled() {
                    it.resume(CardReaderEvent.CANCELLED)
                }

                override fun onError(p0: Int) {
                    it.resume(CardReaderEvent.Timeout)
                }

            })
        }
}