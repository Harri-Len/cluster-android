package com.appzone.trident_s680

import android.os.Looper
import android.text.TextUtils
import android.util.Log
import com.appzone.trident_s680.emv.EmvHandler
import com.appzone.trident_s680.emv.EmvHandler.MSG_ID_SHOW_AID_CHOOSE_DIALOG
import com.appzone.trident_s680.emv.EmvHandler.MSG_ID_SHOW_PROMPT_DIALOG
import com.appzone.trident_s680.emv.EmvHandler.MSG_ID_SHOW_TOAST
import com.appzone.trident_s680.util.ByteUtils
import com.appzone.trident_s680.util.LedControl
import com.appzone.trident_s680.util.LockUtils
import com.appzone.trident_s680.util.TLV
import com.appzone.trident_s680.util.TLVUtils
import com.appzone.trident_s680.util.TLVUtils.getTagList
import com.cluster.core.ui.CreditClubActivity
import com.cluster.core.util.debugOnly
import com.cluster.core.util.toCurrencyFormat
import com.cluster.pos.PosManager
import com.cluster.pos.PosParameter
import com.cluster.pos.card.CardData
import com.cluster.pos.card.CardReaderEvent
import com.cluster.pos.card.CardTransactionStatus
import com.cluster.pos.extensions.hexBytes
import com.cluster.pos.extensions.hexString
import com.cluster.pos.utils.asDesEdeKey
import com.cluster.pos.utils.encrypt
import com.trendit.basesdk.POSDeviceManager
import com.trendit.basesdk.device.emv.AIDSelect
import com.trendit.basesdk.device.emv.EMVDevice
import com.trendit.basesdk.device.emv.EMVTransData
import com.trendit.basesdk.device.emv.EMVTransListener
import com.trendit.basesdk.device.emv.EmvConstants
import com.trendit.basesdk.device.emv.OnlineResponse
import com.trendit.basesdk.device.emv.PINResult
import com.trendit.basesdk.device.emv.TornTransData
import com.trendit.basesdk.device.pinpad.OnPinPadEventListener
import com.trendit.basesdk.device.pinpad.PINPadConstants
import com.trendit.basesdk.device.pinpad.PinBlockBuildInfo
import org.koin.core.component.KoinComponent
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import com.cluster.pos.helpers.CardPaymentAIDConverter
import com.cluster.pos.xor
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

class TridentEmvListener(
    private val emvDevice: EMVDevice,
    private val activity: CreditClubActivity,
    private val sessionData: PosManager.SessionData,
    private val continuation: Continuation<CardData?>,
    private val cardReaderEvent : CardReaderEvent,
    private val defaultPosParameter: PosParameter,
    private val transData : EMVTransData
) : EMVTransListener(), KoinComponent {
    private var hasResumed: Boolean = false
    private val pinPadDevice by lazy {
        POSDeviceManager.getInstance().pinPadDevice ?: throw IllegalStateException("Device not initialized")
    }
    private val mHandler = EmvHandler(activity, Looper.getMainLooper())
    private val dialogProvider = activity.dialogProvider
    private var field55: String? = null
    private val cardData = TridentCardData()
    private var isOnlinePinEntered : Boolean = false
    var pinResult = PINResult()
    override fun onRFCardRemove(): Int {
        return EmvConstants.App_Confirm_OK
    }

    override fun onInputPwd(p0: Int, p1: Int, p2: ByteArray?): PINResult {
        LedControl.processing()
        if(p0 < 1 && (p1 != PINResult.PIN_MODE_ONLINE)){
            emvDevice.processEnd()
            if (!hasResumed) {
                hasResumed = true
                continuation.resume(TridentCardData().apply {
                    status = CardTransactionStatus.CardRestricted
                })
            }
            return PINResult()
        }
        pinResult =  inputCardHolderPin( p0, p1, p2)
        return pinResult
    }

    override fun onWaitAppSelect(p0: MutableList<AIDSelect>?): Int {
        dialogProvider.hideProgressBar()
        return chooseAID(p0!!)
    }

    override fun onShowPrompt(p0: Int): Int {
        return showProcessPrompt(p0)
    }

    override fun onCredentialVerify(): Int {
        TODO("Not yet implemented")
    }

    override fun onEmvProcessRefer(p0: Int): Int {
        return  EmvConstants.App_Confirm_OK
    }

    override fun onTornTransRecoverData(p0: TornTransData?): Int {
        return EmvConstants.App_Confirm_OK
    }

    override fun onTransResult(p0: Int) {
        when(p0){
            EmvConstants.EMV_Result_OfflineApprove , EmvConstants.EMV_Result_TransOfflineApprove -> {
                applyCardData()
            }
            EmvConstants.EMV_Result_OfflineDecline, EmvConstants.EMV_Result_TransOfflineDeclineErr, EmvConstants.EMV_Result_IccCommandErr -> {
                cardData.status = CardTransactionStatus.Failure
            }
            EmvConstants.EMV_Result_TransTerminateErr, EmvConstants.EMV_Result_CancelTransErr -> {
                cardData.status = CardTransactionStatus.UserCancel
            }
            EmvConstants.EMV_Result_OnlineWait -> {

                applyCardData()
                if(isOnlinePinEntered) {
                    val onlineResponse = OnlineResponse().apply {
                        rspCode = "00".toByteArray()
                        authCode = "123450".toByteArray()
                    }
                    emvDevice.setOnlineResponse(onlineResponse)
                }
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

    private fun getTLV(tag: Int): TLV? {
        val tlv = emvDevice.getTLV(tag) ?: return null
        return TLVUtils.parseTLV(ByteUtils.byteArray2HexString(tlv))
    }

    private fun showProcessPrompt(promptType: Int): Int {
        var message: String
        var showToast = false
        if (promptType == PROMPT_TYPE_ICC_OFFLINE_PIN_ERR) {
            message = activity.getString(R.string.emv_password_incorrect)
        } else if (promptType == PROMPT_TYPE_ICC_OFFLINE_PIN_SUC) {
            message = activity.getString(R.string.emv_password_correct)
            showToast = true
        } else if (promptType == PROMPT_TYPE_ICC_INPUT_PIN_AGAIN) {
            message = activity.getString(R.string.emv_try_again)
            val tlv = getTLV(0x9717)
            if (tlv?.byteValue != null && tlv.byteValue[0].toInt() == 1) {
                message = "$message (${activity.getString(R.string.emv_last_chance)})"
            }
        } else {
            message = activity.getString(R.string.emv_pls_wait)
            showToast = true
        }
        return if (showToast) {
            mHandler.sendMessage(
                mHandler.obtainMessage(MSG_ID_SHOW_TOAST, message)
            )
            EmvConstants.App_Confirm_OK
        } else {
            mHandler.sendMessage(
                mHandler.obtainMessage(MSG_ID_SHOW_PROMPT_DIALOG, message)
            )
            LockUtils.toWait(0)
            mHandler.result
        }
    }

    private fun getCardPan(cardNO: String): String {
        val zero = "0000000000000000"
        var pan = cardNO.substring(0, cardNO.length - 1)
        pan = if (pan.length >= 12) {
            pan.substring(pan.length - 12)
        } else {
            zero.substring(zero.length - (12 - pan.length)) + pan
        }
        return "0000$pan"
    }

    private fun inputCardHolderPin(pinRetryCount: Int, pinMode: Int, arith: ByteArray? ) : PINResult {
        dialogProvider.hideProgressBar()
        val pinBlockMode: Int
        val panBlock: ByteArray?
        val iccCardInfo = emvDevice.iccCardInfo
        val cardNo = iccCardInfo.cardNO
        when (pinMode) {
            PINResult.PIN_MODE__OFFLINE_PLAIN -> {
                isOnlinePinEntered = false
                pinBlockMode = PINPadConstants.PINBLOCK_MODE_ISO_9564_1
                panBlock = ByteArray(8)
            }
            PINResult.PIN_MODE__OFFLINE_ENCRYPT -> {
                isOnlinePinEntered = false
                pinBlockMode = PINPadConstants.PINBLOCK_MODE_ISO_9564_2
                panBlock = arith
            }
            else -> {
                isOnlinePinEntered = true
                pinBlockMode = PINPadConstants.PINBLOCK_MODE_ISO_9564_0
               val pan = getCardPan(cardNo)
                panBlock = ByteUtils.hexString2ByteArray(pan)
            }
        }

        val amount = sessionData.amount
        val dukptConfig = sessionData.getDukptConfig?.invoke(cardNo, amount / 100.0)
        val posParameter: PosParameter =
            sessionData.getPosParameter?.invoke(cardNo, amount / 100.0)
                ?: defaultPosParameter
        val pinBlockBuildInfo : PinBlockBuildInfo?


        if (dukptConfig != null) {
            emvDevice.processEnd()
            if (!hasResumed) {
                hasResumed = true
                continuation.resume(TridentCardData().apply {
                    status = CardTransactionStatus.CardRestrictedDukpt
                })
            }
            return pinResult
        }else{
            val tpkIndex = 2
            pinBlockBuildInfo = PinBlockBuildInfo(
                PINPadConstants.KEY_ALGORITHM_TYPE_DES_2,
                tpkIndex,
                pinBlockMode,
                cardNo,
                panBlock,
                4,
                4
            )
            val masterKey = posParameter.masterKey
            val masterKeyKcv = masterKey.padEnd(32, '0').hexBytes.asDesEdeKey.encrypt(ByteArray(8))

           val retm = pinPadDevice.writeKey(PINPadConstants.KEY_ALGORITHM_TYPE_DES_2, PINPadConstants.KEY_TYPE_TMK, 0, 1, masterKey.hexBytes, PINPadConstants.CHECK_VALUE_MODE_NULL, null)
            val pinKey = posParameter.pinKey
           val retp =  pinPadDevice.writeKey(PINPadConstants.KEY_ALGORITHM_TYPE_DES_2, PINPadConstants.KEY_TYPE_TPK, 1, 2, pinKey.hexBytes , PINPadConstants.CHECK_VALUE_MODE_NULL, null)
        }

        pinBlockBuildInfo.apply {
            isEnableByPass =  false
            this.pinRetryCount = pinRetryCount
            this.amount= transData.amount
        }

        activity.runOnUiThread {
            pinPadDevice.listenForPinBlock(pinBlockBuildInfo, object : OnPinPadEventListener() {
                override fun onInputResult(retCode: Int, data: ByteArray?) {
                    when (retCode) {
                        PINPadConstants.RESULT_SUCCESS -> {
                            pinResult.resultCode = PINResult.PIN_Input_Success
                            pinResult.pinBlock = data
                            if (pinMode == PINResult.PIN_MODE_ONLINE) {
                            data?.let {
                                val decryptedPinBlock = tripleDesDecrypt(posParameter.pinKey.hexBytes, it)
                                        val newPinblock = posParameter.pinKey.hexBytes.asDesEdeKey.encrypt(decryptedPinBlock).copyOf(8)
                                        cardData.pinBlock = newPinblock.hexString
                                }
                            }
                        }
                        PINPadConstants.RESULT_BY_PASS -> {
                            pinResult.resultCode = PINResult.PIN_Input_Success
                        }
                        PINPadConstants.RESULT_CANCEL -> {
                            pinResult.resultCode = PINResult.PIN_Input_Cancel
                        }
                        PINPadConstants.RESULT_ERR_TIMEOUT -> {
                            pinResult.resultCode = PINResult.PIN_Input_Timeout
                        }
                        else -> {
                            pinResult.resultCode = PINResult.PIN_Input_Failure
                        }
                    }
                    LockUtils.toNotify()
                }
                override fun onSendKey(len: Int, keyCode: Byte) {
                }
            }, 60 * 1000)
        }
        LockUtils.toWait(0)
        return pinResult
    }

    private fun chooseAID(appList: List<AIDSelect>?): Int {
        if (appList.isNullOrEmpty()) {
            return 0
        }
        val aids = arrayOfNulls<String>(appList.size)
        for (i in aids.indices) {
            val value = if (!TextUtils.isEmpty(appList[i].preferName)) {
                appList[i].preferName
            } else if (!TextUtils.isEmpty(appList[i].appLabel)) {
                appList[i].appLabel
            } else {
                ByteUtils.byteArray2HexString(appList[i].aid)
            }
            aids[i] = value
        }
        mHandler.sendMessage(
            mHandler.obtainMessage(
                MSG_ID_SHOW_AID_CHOOSE_DIALOG,
                aids
            )
        )
        LockUtils.toWait(0)
        return mHandler.result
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
        val cardDataInfo = emvDevice.iccCardInfo
        cardData.apply {
            pan = cardDataInfo.cardNO
            track2 = getTLV(0x57)?.value.toString().uppercase()
            var markerIndex = track2.indexOf("D", ignoreCase = true)
            if (markerIndex < 0) {
                markerIndex = track2.indexOf("=")
            }
            src = track2.substring(markerIndex + 5, markerIndex + 8)
            status = CardTransactionStatus.Success
            transactionAmount = getTLV(0x9F02)?.value.toString()
            exp = getTLV(0x5F24)?.value.toString()
            holder = getTLV(0x5F20)?.toHexString()?.hexToAsci()?.replace("/", " ")?.drop(3)?.trim().toString()
            cardSequenceNumber = getTLV(0x5F34)?.value.toString()
            aid = getTLV(0x9F06)?.value.toString().uppercase()
            cardMethod = cardReaderEvent
        }
        val tvr = getTLV(0x95)?.byteValue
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
    }

    private fun tripleDesDecrypt(pinKey: ByteArray, encryptedPinBlock: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("DESede/ECB/NoPadding")
        val secretKeySpec = SecretKeySpec(pinKey, "DESede")
        cipher.init(Cipher.DECRYPT_MODE, secretKeySpec)
        return cipher.doFinal(encryptedPinBlock)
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

        val data = emvDevice.getTLVList(getTagList(tags))
        field55 = ByteUtils.byteArray2HexString(data)
        return field55!!
    }

}