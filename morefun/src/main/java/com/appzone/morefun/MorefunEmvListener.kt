package com.appzone.morefun

import android.app.AlertDialog
import android.os.Bundle
import android.os.RemoteException
import android.util.Log
import android.widget.Toast
import androidx.core.content.edit
import com.appzone.morefun.utils.EmvUtils
import com.appzone.morefun.utils.StringUitls
import com.cluster.core.data.prefs.getEncryptedSharedPreferences
import com.cluster.core.ui.CreditClubActivity
import com.cluster.core.util.debugOnly
import com.cluster.pos.PosManager
import com.cluster.pos.PosParameter
import com.cluster.pos.card.CardData
import com.cluster.pos.card.CardReaderEvent
import com.cluster.pos.card.CardTransactionStatus
import com.cluster.pos.extensions.hexBytes
import com.cluster.pos.extensions.hexString
import com.cluster.pos.utils.asDesEdeKey
import com.cluster.pos.utils.encrypt
import com.morefun.yapi.ServiceResult
import com.morefun.yapi.device.pinpad.DispTextMode
import com.morefun.yapi.device.pinpad.DukptLoadObj
import com.morefun.yapi.device.pinpad.OnPinPadInputListener
import com.morefun.yapi.device.pinpad.PinAlgorithmMode
import com.morefun.yapi.device.pinpad.PinPadConstrants
import com.morefun.yapi.device.pinpad.WorkKeyType
import com.morefun.yapi.emv.EmvDataSource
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
    private val OFFLINE_PIN_NORMAL = 0x03
    private val DUKPT_KEY_INDEX = 0
    private val MASTER_KEY_INDEX = 0
    private val PIN_KEY_INDEX = 0
    private var offlinePinLeftTimes = 3
    private val cardData = MorefunCardData()
    private val dialogProvider = activity.dialogProvider
    private var field55: String? = null
    private var hasResumed: Boolean = false
    private val prefs = activity.getEncryptedSharedPreferences("com.morefun.manager")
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
        dialogProvider.hideProgressBar()
        if(!isOnlinePin && offlinePinLeftTimes < 1) {
            deviceServiceEngine.emvHandler.endPBOC()
            if (!hasResumed) {
                hasResumed = true
                continuation.resume(MorefunCardData().apply {
                    status = CardTransactionStatus.CardRestricted
                })
            }
            return
        }
        if(isOnlinePin){
            val cardNo = cardData.pan
            inputOnlinePin(cardNo, object : OnInputPinListener{
                override fun onInputPin(pinBlock: ByteArray?) {
                    deviceServiceEngine.emvHandler.onSetCardHolderInputPin(pinBlock)
                }
            })
        } else {
            inputOfflinePin(offlinePinType,  object : OnInputPinListener{
                override fun onInputPin(pinBlock: ByteArray?) {
                        cardData.pinBlock = ""
                        cardData.ksnData = ""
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
        val pinpad = deviceServiceEngine.pinPad
        val panBlock = pan.toByteArray()
        val bundle = Bundle()
        bundle.putBoolean(PinPadConstrants.COMMON_SUPPORT_KEYVOICE, true)
        bundle.putBoolean(PinPadConstrants.COMMON_IS_PHYSICAL_KEYBOARD, StringUitls.hasKeyboard(deviceServiceEngine))

        val amount = sessionData.amount
        val dukptConfig = sessionData.getDukptConfig?.invoke(cardData.pan, amount / 100.0)
        val posParameter: PosParameter =
            sessionData.getPosParameter?.invoke(cardData.pan, amount / 100.0)
                ?: defaultPosParameter
        if (dukptConfig != null) {
            val ipekBytes = dukptConfig.ipek.hexBytes
            val ksnBytes = dukptConfig.ksn.hexBytes

            val cipherKey = dukptConfig.ipek.padEnd(32, '0').hexBytes.asDesEdeKey
            val oldKcv = prefs.getString("kcv", null)
            val newKcv = cipherKey.encrypt(ByteArray(8)).hexString

            val loginBundle = Bundle()
            val businessId = "09100000"
            deviceServiceEngine.login(loginBundle, businessId)
            if(oldKcv != newKcv){
                val dukptLoadObj = DukptLoadObj(
                    ipekBytes.hexString,
                    ksnBytes.hexString,
                    DukptLoadObj.DukptKeyTypeEnum.DUKPT_BDK_PLAINTEXT,
                    DukptLoadObj.DukptKeyIndexEnum.values()[DUKPT_KEY_INDEX]
                )
                val result =  pinpad.dukptLoad(dukptLoadObj)
                if (result == 0) prefs.edit { putString("kcv", newKcv) }
            }
            pinpad.increaseKSN(DUKPT_KEY_INDEX, true)

        } else{
            val loginBundle = Bundle()
            val businessId = "00000000"
            deviceServiceEngine.login(loginBundle, businessId)

            val masterKey = posParameter.masterKey
            val masterKeyKcv = masterKey.padEnd(32, '0').hexBytes.asDesEdeKey.encrypt(ByteArray(8))
            val pinKey = posParameter.pinKey

            pinpad.apply {
               val ret1 =  loadCipherMKey(MASTER_KEY_INDEX, masterKey.hexBytes, masterKeyKcv, MASTER_KEY_INDEX)
                Log.d("MK--", ret1.toString())
                val ret2 = loadWKey(PIN_KEY_INDEX, WorkKeyType.PINKEY, pinKey.hexBytes,  pinKey.hexBytes.size)
                Log.d("SK--", ret2.toString())
            }
        }

        try {
            val minLength = 0
            val maxLength = 4

            pinpad.apply {
                setTimeOut(60)
                setSupportPinLen(intArrayOf(minLength,maxLength))
                inputOnlinePin(bundle, panBlock,1, PinAlgorithmMode.ISO9564FMT1, object : OnPinPadInputListener.Stub(){
                    override fun onInputResult(ret: Int, pinBlock : ByteArray?, ksn: String?) {
                        if(ret == ServiceResult.TimeOut){
                            Toast.makeText(activity, "Timeout", Toast.LENGTH_SHORT).show()
                        }
                        if (pinBlock != null) {

                            Log.d("pinBlock--", pinBlock.hexString)
                            listener.onInputPin(pinBlock)
                        }
                    }

                    override fun onSendKey(p0: Byte) {
                        if (p0 == ServiceResult.PinPad_Input_Cancel.toByte()) {
                            listener.onInputPin(null)
                        }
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
        bundle.putBoolean(PinPadConstrants.COMMON_SUPPORT_KEYVOICE, true)
        bundle.putBoolean(PinPadConstrants.COMMON_IS_PHYSICAL_KEYBOARD, StringUitls.hasKeyboard(deviceServiceEngine))

        when (offlinePinType) {
            OFFLINE_PIN_AGAIN -> {
                bundle.putString(
                    PinPadConstrants.TITLE_HEAD_CONTENT,
                    "Your PIN is incorrect.$offlinePinLeftTimes Attempts remaining"
                )
            }
            OFFLINE_PIN_LAST -> {
                bundle.putString(  PinPadConstrants.TITLE_HEAD_CONTENT, "Last Try")
            }
            OFFLINE_PIN_NORMAL -> {
                bundle.putString(  PinPadConstrants.TITLE_HEAD_CONTENT, "Enter your offline pin")
            }
            else -> {
                bundle.putString(  PinPadConstrants.TITLE_HEAD_CONTENT, "Enter your offline pin")
            }
        }

        try {
            activity.runOnUiThread {
                val minLength = 0
                val maxLength = 4
                deviceServiceEngine.pinPad.apply {
                    setSupportPinLen(intArrayOf(minLength,maxLength))
                    setTimeOut(60)
                    inputText(bundle, object : OnPinPadInputListener.Stub(){
                        override fun onInputResult(p0: Int, pinBlock: ByteArray?, p2: String?) {
                            if (pinBlock != null) {
                                listener.onInputPin(pinBlock)
                            }
                        }

                        override fun onSendKey(p0: Byte) {
                            if (p0 == ServiceResult.PinPad_Input_Cancel.toByte()) {
                                listener.onInputPin(null)
                            }
                        }

                    }, DispTextMode.PASSWORD)
                }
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
            ServiceResult.Success, ServiceResult.Emv_Declined -> {
                applyCardData()
            }
            ServiceResult.Emv_Terminate -> {
                cardData.status = CardTransactionStatus.Failure
            }
            ServiceResult.TimeOut -> {
                cardData.status = CardTransactionStatus.Timeout
            }
             ServiceResult.Fail -> {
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

    fun getValue(tag : String,isHex : Boolean = true) : String{
        return EmvUtils.getPbocData(tag, isHex, deviceServiceEngine)
    }

    fun String.hexToAsci(): String {
        val output = StringBuilder()
        // Process two hex characters at a time
        for (i in indices step 2) {
            val str = this.substring(i, i + 2)
            val charCode = str.toInt(16)
            output.append(charCode.toChar())
        }
        return output.toString()
    }

    private fun applyCardData() {
        cardData.mIccString = getField55().uppercase()
        cardData.apply {
            track2 = getValue(EmvDataSource.GET_TRACK2_TAG_6B)
            var markerIndex = track2.indexOf("D", ignoreCase = true)
            if (markerIndex < 0) {
                markerIndex = track2.indexOf("=")
            }
            src = track2.substring(markerIndex + 5, markerIndex + 8)
            status = CardTransactionStatus.Success
            transactionAmount = getValue("9F02")
            exp = getValue("5F24")
            holder = getValue("5F20").hexToAsci().replace("/", " ")
            cardSequenceNumber = getValue("5F34")
            aid = getValue("4F")
            cardMethod = cardReaderEvent
        }
        val tvr = getValue("95").hexBytes
        if (tvr?.isNotEmpty() == true && tvr.last() == 1.toByte()) {
            cardData.status = CardTransactionStatus.OfflinePinVerifyError
        }
        Log.d("track 2", cardData.track2)
        Log.d("pan", cardData.pan)
        Log.d("amount", cardData.transactionAmount)
        Log.d("exp", cardData.exp)
        Log.d("src", cardData.src)
        Log.d("holder", cardData.holder)
        Log.d("csn", cardData.cardSequenceNumber)
        Log.d("aid", cardData.aid)
        Log.d("iccString", cardData.iccString)
        Log.d("card Method", cardData.cardMethod.toString())
        Log.d("status", cardData.status.toString())
        Log.d("pinBlock", cardData.pinBlock)
        Log.d("amount__", getValue("9F02"))

    }

    private fun onlineProc(){
        val online = Bundle()
        val onlineRespCode = "00"
        val arpcData = EmvUtils.getExampleARPCData()
        online.putString(EmvOnlineResult.REJCODE, onlineRespCode)
        online.putByteArray(EmvOnlineResult.RECVARPC_DATA, arpcData)
        deviceServiceEngine.emvHandler.onSetOnlineProcResponse(ServiceResult.Success, online)
    }

    private fun getField55(): String {
        if (field55 != null) return field55!!

        val tags = arrayOf(
            "82",
            "84",
            "95",
            "9F26",
            "9F27",
            "9F10",
            "9F37",
            "9F36",
            "9A",
            "9C",
            "9F02",
            "9F03",
            "5F2A",
            "9F1A",
            "9F03",
            "9F33",
            "9F34",
            "9F35",
            "9F09",
            "9F41"
        )

        field55 = EmvUtils.getTLVDatas(tags, deviceServiceEngine)
        return field55!!
    }


}