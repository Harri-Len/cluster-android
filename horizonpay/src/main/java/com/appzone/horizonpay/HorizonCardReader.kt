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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.android.ext.android.get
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
    private var nfcSupport = false
    private var isCardInserted = false
    private var userCancel = false
    private var isSessionOver = false

    override suspend fun waitForCard(): CardReaderEvent {
        dialogProvider.showProgressBar(activity.getString(R.string.opening_device), activity.getString(R.string.please_wait_for_card), true) {
            onClose {
                userCancel = true
                deviceClose()
            }
        }
        if(sessionData.amount.div(100L) > 50000L){
            updateCardWaitingProgress(activity.getString(R.string.please_insert_card))
        } else {
            updateCardWaitingProgress(activity.getString(R.string.insert_or_tap_card))
        }
        cardReaderEvent = withContext(Dispatchers.IO){
            if(cardReader.isSupport){
                detectCard()
            } else {
                CardReaderEvent.CANCELLED
            }
        }
        dialogProvider.hideProgressBar()
        return cardReaderEvent
    }

    private fun deviceClose(){
        cardReader.cancelSearchCard()
    }

    override suspend fun read(amountStr: String): CardData? {
        val cardData : CardData? = suspendCoroutine { continuation ->
            dialogProvider.showProgressBar(
                activity.getString(R.string.horizon_processing),
                if(cardReaderEvent == CardReaderEvent.NFC)
                    activity.getString(R.string.contactless_detect_message)
                else
                    activity.getString(R.string.contact_card_detect_message)
            ) {
                onClose {
                    deviceClose()
                    continuation.resume(null)
                }
            }
            val terminalConfig = EmvTermConfig()
            terminalConfig.capability = Constants.TERMINAL_CAPABILITY
            terminalConfig.countryCode = Constants.COUNTRY_CODE
            terminalConfig.transCurrCode = Constants.CURRENCY_CODE
            terminalConfig.extCapability = Constants.EXTERNAL_TERM_CAP
            terminalConfig.termType = 0x22
            terminalConfig.transCurrExp = 2
            emv.termConfig = terminalConfig
            val emvTransactionData = EmvTransData()
            emvTransactionData.amount = sessionData.amount
            emvTransactionData.otherAmount = 0
            emvTransactionData.isForceOnline = true
            emvTransactionData.emvFlowType = EmvConstant.EmvTransFlow.FULL
            setEmvTransactionDataExt()

            val emvListener = HorizonListener(
                activity = activity,
                device = device,
                sessionData = sessionData,
                cardReaderEvent = cardReaderEvent,
                continuation = continuation,
                defaultPosParameter = posParameter
            )
            emv.startEmvProcess(emvTransactionData, emvListener)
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

    private fun updateCardWaitingProgress(text: String = activity.getString(R.string.please_insert_card)) {
        dialogProvider.showProgressBar(text, activity.getString(R.string.waiting_for_card), isCancellable = true) {
            onClose {
                userCancel = true
                deviceClose()
                if (!activity.isFinishing) activity.finish()
            }
        }
    }

    private fun setEmvTransactionDataExt(){
        val config = Bundle()
        config.putInt(EmvConstant.EmvTransDataConstants.KERNEL_MODE, 0x01)
        config.putInt(EmvConstant.EmvTransDataConstants.TRANS_TYPE, TransactionType.Purchase.ordinal)
        config.putStringArrayList(EmvConstant.EmvTerminalConstraints.CONFIG , arrayListOf(Constants.CONSTANT_ONE, Constants.CONSTANT_TWO, Constants.CONSTANT_THREE))
        emv.setTransDataConfigExt(config)
    }

    private suspend fun detectCard(): CardReaderEvent {
        val hybridDetected = false
        while (true) {
            if (userCancel) {
                return CardReaderEvent.CANCELLED
            }
            val ret = checkCard()
            if(ret == CardReaderEvent.MAG_STRIPE){
                updateCardWaitingProgress(activity.getString(R.string.mag_stripe_error))
                detectCard()
            }
            println("OK HTTPCLIENT ---> Is NFC supported in Horizonpay SDK is $nfcSupport")
            if(ret == CardReaderEvent.NFC && nfcSupport){
                if(sessionData.amount.div(100L) > 50000L){
                    updateCardWaitingProgress(activity.getString(R.string.contactless_error))
                    detectCard()
                }
                val powerOn = true
                if(powerOn) return CardReaderEvent.NFC
            }
            else if (ret == CardReaderEvent.NFC && !nfcSupport){
                updateCardWaitingProgress(activity.getString(R.string.nfc_not_supported))
                detectCard()
            }
            else if (ret == CardReaderEvent.CHIP && isCardInserted) {
                val powerOn = true

                if (powerOn) return CardReaderEvent.CHIP

                if (!powerOn && !hybridDetected) {
                    return CardReaderEvent.CHIP_FAILURE
                }

                updateCardWaitingProgress(activity.getString(R.string.icc_failure))
            }
        }
    }

    private suspend fun checkCard() : CardReaderEvent =
        suspendCoroutine {
            cardReader.searchCard(true, true, true, 100, object : AidlCheckCardListener.Stub() {
                override fun onFindMagCard(p0: TrackData?) {
                    it.resume(CardReaderEvent.MAG_STRIPE)
                }

                override fun onSwipeCardFail() {
                    it.resume(CardReaderEvent.HYBRID_FAILURE)
                }

                override fun onFindICCard() {
                    deviceClose()
                    isCardInserted = true
                    it.resume(CardReaderEvent.CHIP)
                }

                override fun onFindRFCard(p0: Int) {
                    deviceClose()
                    nfcSupport = sessionData.isNfcFeatureEnabled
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