package com.appzone.morefun

import android.os.Bundle
import android.os.IBinder
import com.cluster.core.ui.CreditClubActivity
import com.cluster.pos.PosManager
import com.cluster.pos.PosParameter
import com.cluster.pos.card.CardData
import com.cluster.pos.card.CardReader
import com.cluster.pos.card.CardReaderEvent
import com.cluster.pos.card.CardReaderEventListener
import com.morefun.yapi.device.reader.icc.IccCardType
import com.morefun.yapi.device.reader.icc.IccReaderSlot
import com.morefun.yapi.device.reader.icc.OnSearchIccCardListener
import com.morefun.yapi.engine.DeviceServiceEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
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
                detectCard()
            }
        }
        dialogProvider.hideProgressBar()
        return cardReaderEvent
    }

    override suspend fun read(amountStr: String): CardData? {
        TODO("Not yet implemented")
    }

    override fun endWatch() {
        TODO("Not yet implemented")
    }

    override suspend fun onRemoveCard(onEventChange: CardReaderEventListener) {
        TODO("Not yet implemented")
    }

    private val iccCardListener = object : OnSearchIccCardListener.Stub() {
        override fun asBinder(): IBinder {
            TODO("Not yet implemented")
        }

        override fun onSearchResult(p0: Int, p1: Bundle?) {
            TODO("Not yet implemented")
        }

    }

    private suspend fun detectCard() : CardReaderEvent {
        while (true) {
            if (userCancel) {
                return CardReaderEvent.CANCELLED
            }
            if(iccCardReader.isCardExists){
                iccCardReader.searchCard(iccCardListener,10, arrayOf(IccCardType.CPUCARD, IccCardType.AT24CXX, IccCardType.AT88SC102))
            }

        }
    }

    private suspend fun waitForCardExistence(timeoutMillis: Long = 20_000): Boolean {
        val startTime = System.currentTimeMillis()
        while (System.currentTimeMillis() - startTime < timeoutMillis) {
            if (iccCardReader.isCardExists) {
                return true
            }
            delay(200)
        }
        return false
    }

    private fun deviceClose(){
        iccCardReader.stopSearch()
    }
}