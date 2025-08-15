package com.appzone.morefun

import android.os.Bundle
import android.util.Log
import com.appzone.morefun.utils.StringUitls
import com.cluster.core.ui.CreditClubActivity
import com.cluster.pos.PosConfig
import com.cluster.pos.PosManager
import com.cluster.pos.PosParameter
import com.cluster.pos.card.CardData
import com.cluster.pos.card.CardReader
import com.cluster.pos.card.CardReaderEvent
import com.cluster.pos.card.CardReaderEventListener
import com.morefun.yapi.ServiceResult
import com.morefun.yapi.device.reader.icc.ICCSearchResult
import com.morefun.yapi.device.reader.icc.IccCardType
import com.morefun.yapi.device.reader.icc.IccReaderSlot
import com.morefun.yapi.device.reader.icc.OnSearchIccCardListener
import com.morefun.yapi.device.reader.mag.MagCardInfoEntity
import com.morefun.yapi.device.reader.mag.OnSearchMagCardListener
import com.morefun.yapi.emv.EmvChannelType
import com.morefun.yapi.emv.EmvTermCfgConstrants
import com.morefun.yapi.emv.EmvTransDataConstrants
import com.morefun.yapi.engine.DeviceServiceEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.suspendCoroutine

class MorefunCardReader(
    private val activity: CreditClubActivity,
    private val sessionData: PosManager.SessionData,
    private val defaultPosParameter: PosParameter,
    private val deviceServiceEngine: DeviceServiceEngine
) : CardReader, KoinComponent {
    private val dialogProvider = activity.dialogProvider
    private var cardReaderEvent: CardReaderEvent = CardReaderEvent.CANCELLED
    private var cardEventStatus : CardReaderEvent = CardReaderEvent.Unknown
    // contact IC Card Reader
    private val iccCardReader = deviceServiceEngine.getIccCardReader(IccReaderSlot.ICSlOT1)
    private val magCardReader = deviceServiceEngine.magCardReader

    private var userCancel = false
    private var isSessionOver = false
    private var supportsMagStripe = true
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
        cardReaderEvent = withContext(Dispatchers.IO) { detectCard() }
        dialogProvider.hideProgressBar()
        return cardReaderEvent
    }

    override suspend fun read(amountStr: String): CardData? {
        val cardData: CardData? = suspendCoroutine { continuation ->
            if (!iccCardReader.isCardExists) {
                return@suspendCoroutine dialogProvider.showError("No card detected, please insert card") {
                    onClose {
                        CoroutineScope(Dispatchers.Main).launch {
                            waitForCard()
                        }
                    }
                }
            }
            dialogProvider.showProgressBar("Processing", "IC Card Detected...")
            deviceServiceEngine.emvHandler.initTermConfig(getInitTermConfig())
            val emvListener =    MorefunEmvListener(
                activity = activity,
                deviceServiceEngine = deviceServiceEngine,
                sessionData = sessionData,
                cardReaderEvent = cardReaderEvent,
                continuation = continuation,
                defaultPosParameter = defaultPosParameter
            )
            deviceServiceEngine.emvHandler.emvTrans(getTransBundle(),emvListener)
        }
        return cardData
    }

    override fun endWatch() {
        isSessionOver = true
        deviceServiceEngine.emvHandler.endPBOC()
    }

    override suspend fun onRemoveCard(onEventChange: CardReaderEventListener) {
        if (!userCancel && !isSessionOver) {
            if(!iccCardReader.isCardExists){
                userCancel = true
                deviceClose()
                onEventChange(CardReaderEvent.REMOVED)
            }
        }
    }

    private val magCardListener = object : OnSearchMagCardListener.Stub(){
        override fun onSearchResult(p0: Int, p1: MagCardInfoEntity?) {
            if (p0 == ServiceResult.Success) {

            }
        }

    }

    private val iccCardListener = object : OnSearchIccCardListener.Stub() {

        override fun onSearchResult(p0: Int, p1: Bundle?) {
            when(p0){
                ServiceResult.Success -> {
                    cardEventStatus = CardReaderEvent.CHIP
                }
                ServiceResult.IccCardReader_Base_Error,ServiceResult.IccCardReader_CardInit_Error  -> {
                    cardEventStatus = CardReaderEvent.CHIP_FAILURE
                }
                ServiceResult.IccCardReader_Other_Error -> {
                    cardEventStatus = CardReaderEvent.CANCELLED
                }
                ServiceResult.TimeOut -> {
                    cardEventStatus = CardReaderEvent.Timeout
                }
            }
        }

    }

    private suspend fun detectCard() : CardReaderEvent {
        while (true) {
            if (userCancel) {
                return CardReaderEvent.CANCELLED
            }
            if(iccCardReader.isCardExists){
              val ret = iccCardReader.searchCard(iccCardListener,10, arrayOf(IccCardType.CPUCARD, IccCardType.AT24CXX, IccCardType.AT88SC102))
                return if (ret == 0) {
                    CardReaderEvent.CHIP
                } else {
                    CardReaderEvent.CHIP_FAILURE
                }
            }
        }
    }

    private fun deviceClose(){
        iccCardReader.stopSearch()
    }

    private fun getInitTermConfig() : Bundle {
        val bundle = Bundle()
        bundle.putByteArray(
            EmvTermCfgConstrants.TERMCAP,
            byteArrayOf(0xE0.toByte(), 0x60.toByte(), 0xC8.toByte())
        )
        bundle.putByteArray(
            EmvTermCfgConstrants.ADDTERMCAP,
            byteArrayOf(0xF2.toByte(), 0x00.toByte(), 0xF0.toByte(), 0xA0.toByte(), 0x01.toByte())
        )
        bundle.putByteArray(
            EmvTermCfgConstrants.ADD_TERMCAP_EX,
            byteArrayOf(0xF2.toByte(), 0x00.toByte(), 0xF0.toByte(), 0xA0.toByte(), 0x01.toByte())
        )
        bundle.putByte(EmvTermCfgConstrants.TERMTYPE, 0x22.toByte())
        bundle.putByteArray(EmvTermCfgConstrants.COUNTRYCODE, byteArrayOf(0x05.toByte(), 0x66.toByte()))
        bundle.putByteArray(EmvTermCfgConstrants.CURRENCYCODE, byteArrayOf(0x05.toByte(), 0x66.toByte()))

        bundle.putByteArray(
            EmvTermCfgConstrants.TRANS_PROP_9F66,
            byteArrayOf(0x36, 0x00.toByte(), 0xc0.toByte(), 0x00.toByte())
        )
        return bundle
    }

    private fun getTransBundle() : Bundle {
        val bundle = Bundle()
        val managementData = get<PosParameter>().managementData

        bundle.putBoolean(EmvTransDataConstrants.FORCE_ONLINE_CALL_PIN, true)
        bundle.putBoolean(EmvTransDataConstrants.EMV_TRANS_ENABLE_CONTACTLESS, false)
        bundle.putBoolean(EmvTransDataConstrants.EMV_TRANS_ENABLE_CONTACT, true)
        bundle.putBoolean(EmvTransDataConstrants.CONTACT_SERVICE_SWITCH, false)
        bundle.putBoolean(EmvTransDataConstrants.SELECT_APP_RETURN_AID, false)
        bundle.putBoolean(EmvTransDataConstrants.SELECT_APP_RETURN_PRIORITY, true)
        bundle.putInt(EmvTransDataConstrants.ISQPBOCFORCEONLINE, 1)
        bundle.putInt(EmvTransDataConstrants.CHANNELTYPE, EmvChannelType.FROM_ICC)
        bundle.putInt(EmvTransDataConstrants.CHECK_CARD_TIME_OUT, 30)

        bundle.putByte(EmvTransDataConstrants.B9C, 0x00.toByte())

        bundle.putString(EmvTransDataConstrants.TRANSDATE, SimpleDateFormat("yyMMdd", Locale.getDefault()).format(Date()))
        bundle.putString(EmvTransDataConstrants.TRANSTIME, SimpleDateFormat("hhmmss", Locale.getDefault()).format(Date()))
        bundle.putString(EmvTransDataConstrants.SEQNO, "0001")
        bundle.putString(EmvTransDataConstrants.TRANSAMT, sessionData.amount.toString().padStart(12, '0').takeLast(12))
        bundle.putString(EmvTransDataConstrants.MERID,  managementData.cardAcceptorId)
        bundle.putString(EmvTransDataConstrants.TERMID,   get<PosConfig>().terminalId)

        bundle.putStringArrayList(
            EmvTransDataConstrants.TERMINAL_TLVS,
            StringUitls.createArrayList("DF840B06000000000001", "DF81190118")
        )

        return bundle
    }
}