package com.appzone.morefun

import android.app.AlertDialog
import android.os.Bundle
import android.os.RemoteException
import android.util.Log
import com.appzone.morefun.utils.EmvUtils
import com.appzone.morefun.utils.StringUitls
import com.cluster.core.ui.CreditClubActivity
import com.cluster.core.util.debugOnly
import com.cluster.pos.PosManager
import com.cluster.pos.PosParameter
import com.cluster.pos.card.CardData
import com.cluster.pos.card.CardReaderEvent
import com.cluster.pos.card.CardTransactionStatus
import com.morefun.yapi.ServiceResult
import com.morefun.yapi.device.pinpad.DispTextMode
import com.morefun.yapi.device.pinpad.OnPinPadInputListener
import com.morefun.yapi.device.pinpad.PinAlgorithmMode
import com.morefun.yapi.device.pinpad.PinPadConstrants
import com.morefun.yapi.emv.EmvOnlineResult
import com.morefun.yapi.emv.OnEmvProcessListener
import com.morefun.yapi.engine.DeviceServiceEngine
import org.koin.core.component.KoinComponent
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume

class MorefunEmvListener(
    private val activity: CreditClubActivity,
    private val deviceServiceEngine: DeviceServiceEngine,
    private val sessionData: PosManager.SessionData,
    private val continuation: Continuation<CardData?>,
    private val cardReaderEvent : CardReaderEvent,
    private val defaultPosParameter: PosParameter
) : OnEmvProcessListener.Stub(), KoinComponent {
    private val OFFLINE_PIN_AGAIN = 0x02
    private val OFFLINE_PIN_LAST = 0x01
    private var offlinePinLeftTimes = 3
    private val cardData = MorefunCardData()
    private val dialogProvider = activity.dialogProvider
    private var field55: String? = null
    private var hasResumed: Boolean = false
    override fun onSelApp(p0: MutableList<String>?, p1: Boolean) {
        if (p0 != null) {
            selApp(p0)
        }
    }

    override fun onConfirmCardNo(p0: String?) {
        cardData.pan = p0.orEmpty()
        deviceServiceEngine.emvHandler.onSetConfirmCardNoResponse(true)
    }

    override fun onCardHolderInputPin(isOnlinePin: Boolean, offlinePinType: Int) {
        if(isOnlinePin){
            val cardNo = EmvUtils.readPan(deviceServiceEngine)
            inputOnlinePin(cardNo, object : OnInputPinListener{
                override fun onInputPin(pinBlock: ByteArray) {
                    deviceServiceEngine.emvHandler.onSetCardHolderInputPin(pinBlock)
                }
            })
        } else {
            inputOfflinePin(offlinePinType,  object : OnInputPinListener{
                override fun onInputPin(pinBlock: ByteArray) {
                    deviceServiceEngine.emvHandler.onSetCardHolderInputPin(pinBlock)
                }
            })
        }
    }

    override fun onPinPress(p0: Byte) {

    }

    override fun onCertVerify(p0: String?, p1: String?) {
        deviceServiceEngine.emvHandler.onSetCertVerifyResponse(true)
    }

    override fun onOnlineProc(p0: Bundle?) {
        onlineProc()
    }

    override fun onContactlessOnlinePlaceCardMode(p0: Int) {
        TODO("Not yet implemented")
    }

    override fun onFinish(p0: Int, p1: Bundle?) {
        emvFinish(p0, p1)
    }

    override fun onSetAIDParameter(p0: String?) {
    }

    override fun onSetCAPubkey(p0: String?, p1: Int, p2: Int) {
    }

    override fun onTRiskManage(p0: String?, p1: String?) {
    }

    override fun onSelectLanguage(p0: String?) {
    }

    override fun onSelectAccountType(p0: MutableList<String>?) {
    }

    override fun onIssuerVoiceReference(p0: String?) {
    }

    override fun onDisplayOfflinePin(p0: Int) {
        offlinePinLeftTimes = p0
    }

    override fun inputAmount(p0: Int) {
        deviceServiceEngine.emvHandler.onSetInputAmountResponse(sessionData.amount.toString())
    }

    override fun onGetCardResult(p0: Int, p1: Bundle?) {
        Log.d("cardResult", "")
    }

    override fun onDisplayMessage() {
        Log.d("Display Message", "")
    }

    override fun onUpdateServiceAmount(p0: String?) {
        TODO("Not yet implemented")
    }

    override fun onCheckServiceBlackList(p0: String?, p1: String?) {
        TODO("Not yet implemented")
    }

    override fun onGetServiceDirectory(p0: ByteArray?) {
        deviceServiceEngine.emvHandler.onGetServiceDirectory(0)
    }

    override fun onRupayCallback(p0: Int, p1: Bundle?) {
    }

    private fun inputOnlinePin(pan : String, listener : OnInputPinListener) {
        val panBlock = pan.toByteArray()
        val bundle = Bundle()
        bundle.putBoolean(PinPadConstrants.COMMON_IS_PHYSICAL_KEYBOARD, StringUitls.hasKeyboard(deviceServiceEngine))

        try {
            val minLength = 0
            val maxLength = 4
            deviceServiceEngine.pinPad.apply {
                setTimeOut(30)
                setSupportPinLen(intArrayOf(minLength,maxLength))
                inputOnlinePin(bundle, panBlock,0, PinAlgorithmMode.ISO9564FMT1, object : OnPinPadInputListener.Stub(){
                    override fun onInputResult(ret: Int, pinBlock : ByteArray?, ksn: String?) {
                        if (pinBlock != null) {
                            listener.onInputPin(pinBlock)
                        }
                    }

                    override fun onSendKey(p0: Byte) {
                    }

                })
            }
        }
        catch (e : Exception){
            debugOnly {
                Log.d("onlinePinException", e.message.orEmpty())
            }
        }
    }

    private fun inputOfflinePin(offlinePinType : Int, listener : OnInputPinListener) {

        val bundle = Bundle()
        bundle.putBoolean(PinPadConstrants.COMMON_IS_RANDOM, false)
        bundle.putInt(PinPadConstrants.COMMON_LAYOUT_ID, 4)

        bundle.putBoolean(PinPadConstrants.COMMON_IS_PHYSICAL_KEYBOARD, StringUitls.hasKeyboard(deviceServiceEngine))

        when (offlinePinType) {
            OFFLINE_PIN_AGAIN -> {
                bundle.putString(
                    PinPadConstrants.COMMON_OFFLINE_PIN_CONTENT,
                    "Your PIN is incorrect.$offlinePinLeftTimes Attempts remaining"
                )
            }
            OFFLINE_PIN_LAST -> {
                bundle.putString(PinPadConstrants.COMMON_OFFLINE_PIN_CONTENT, "Last Try")
            }
            else -> {
                deviceServiceEngine.emvHandler.endPBOC()
                if (!hasResumed) {
                    hasResumed = true
                    continuation.resume(MorefunCardData().apply {
                        status = CardTransactionStatus.CardRestricted
                    })
                }
            }
        }
//        bundle.putString(PinPadConstrants.COMMON_LINE1_TEXT_CONTENT, "Total")
//        bundle.putString(PinPadConstrants.COMMON_LINE2_TEXT_CONTENT, "$100.00")
//        bundle.putString(PinPadConstrants.COMMON_LINE3_TEXT_CONTENT, "**** 1001")
//        bundle.putString(PinPadConstrants.COMMON_LINE4_TEXT_CONTENT, "Please enter you card PIN")
        bundle.putString(
            PinPadConstrants.TITLE_HEAD_CONTENT,
            "Enter Offline Pin"
        )

        try {
            val minLength = 0
            val maxLength = 4
            deviceServiceEngine.pinPad.apply {
                setSupportPinLen(intArrayOf(minLength,maxLength))
                setTimeOut(30)
                inputText(bundle, object : OnPinPadInputListener.Stub(){
                    override fun onInputResult(p0: Int, pinBlock: ByteArray?, p2: String?) {
                        if (pinBlock != null) {
                            listener.onInputPin(pinBlock)
                        }
                    }

                    override fun onSendKey(p0: Byte) {
                        TODO("Not yet implemented")
                    }

                }, DispTextMode.PASSWORD)
            }
        }
        catch (e: Exception){
            debugOnly {
                Log.d("offlinePinException", e.message.orEmpty())
            }
        }
    }

    private fun selApp(appList: List<String>) {
        val options = Array(appList.size) { "" }
        for (i in appList.indices) {
            options[i] = appList[i]
        }
        activity.runOnUiThread {
            val alertBuilder = AlertDialog.Builder(activity)
            alertBuilder.setTitle("PLEASE SELECT APP")
            alertBuilder.setItems(
                options
            ) { _, index ->
                try {
                    deviceServiceEngine.emvHandler.onSetSelAppResponse(index)
                } catch (e: RemoteException) {
                }
            }
            val alertDialog1 = alertBuilder.create()
            alertDialog1.show()
        }
    }

    private fun emvFinish(retCode : Int, data : Bundle?){
        when(retCode){
            ServiceResult.Success -> {

            }
            ServiceResult.Emv_Terminate -> {

            }
            ServiceResult.TimeOut -> {
                cardData.status = CardTransactionStatus.Timeout
            }
            ServiceResult.Emv_Declined, ServiceResult.Fail -> {
                cardData.status = CardTransactionStatus.Failure
            }
            ServiceResult.Emv_Cancel -> {
                cardData.status = CardTransactionStatus.UserCancel
            }
            else -> {
                cardData.status = CardTransactionStatus.Failure
            }
        }
        if(!hasResumed){
            hasResumed = true
            continuation.resume(cardData)
        }
    }

//    private fun applyCardData() {
//
//        cardData.mIccString = getField55().uppercase()
//        val cardDataInfo = emvDevice.iccCardInfo
//        cardData.apply {
//            pan = cardDataInfo.cardNO
//            track2 = getTLV(0x57)?.value.toString().uppercase()
//            var markerIndex = track2.indexOf("D", ignoreCase = true)
//            if (markerIndex < 0) {
//                markerIndex = track2.indexOf("=")
//            }
//            src = track2.substring(markerIndex + 5, markerIndex + 8)
//            status = CardTransactionStatus.Success
//            transactionAmount = getTLV(0x9F02)?.value.toString()
//            exp = getTLV(0x5F24)?.value.toString()
//            holder = getTLV(0x5F20)?.toHexString()?.hexToAsci()?.replace("/", " ")?.drop(3)?.trim().toString()
//            cardSequenceNumber = getTLV(0x5F34)?.value.toString()
//            aid = getTLV(0x9F06)?.value.toString().uppercase()
//            cardMethod = cardReaderEvent
//        }
//        val tvr = getTLV(0x95)?.byteValue
//        if (tvr?.isNotEmpty() == true && tvr.last() == 1.toByte()) {
//            cardData.status = CardTransactionStatus.OfflinePinVerifyError
//        }
//    }

    private fun onlineProc(){
        val online = Bundle()
        val onlineRespCode = "00"
        val arpcData: ByteArray = EmvUtils.getExampleARPCData()
        online.putString(EmvOnlineResult.REJCODE, onlineRespCode)
        online.putByteArray(EmvOnlineResult.RECVARPC_DATA, arpcData)
        deviceServiceEngine.emvHandler.onSetOnlineProcResponse(ServiceResult.Success, online)
    }


}