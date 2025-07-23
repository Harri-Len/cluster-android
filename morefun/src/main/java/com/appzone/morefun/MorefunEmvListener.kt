package com.appzone.morefun

import android.os.Bundle
import android.util.Log
import com.cluster.core.ui.CreditClubActivity
import com.morefun.yapi.emv.OnEmvProcessListener
import org.koin.core.component.KoinComponent

class MorefunEmvListener(
    activity: CreditClubActivity
) : OnEmvProcessListener.Stub(), KoinComponent {
    override fun onSelApp(p0: MutableList<String>?, p1: Boolean) {
        TODO("Not yet implemented")
    }

    override fun onConfirmCardNo(p0: String?) {
        TODO("Not yet implemented")
    }

    override fun onCardHolderInputPin(p0: Boolean, p1: Int) {
        TODO("Not yet implemented")
    }

    override fun onPinPress(p0: Byte) {
        TODO("Not yet implemented")
    }

    override fun onCertVerify(p0: String?, p1: String?) {
        TODO("Not yet implemented")
    }

    override fun onOnlineProc(p0: Bundle?) {
        TODO("Not yet implemented")
    }

    override fun onContactlessOnlinePlaceCardMode(p0: Int) {
        TODO("Not yet implemented")
    }

    override fun onFinish(p0: Int, p1: Bundle?) {
        TODO("Not yet implemented")
    }

    override fun onSetAIDParameter(p0: String?) {
        TODO("Not yet implemented")
    }

    override fun onSetCAPubkey(p0: String?, p1: Int, p2: Int) {
        TODO("Not yet implemented")
    }

    override fun onTRiskManage(p0: String?, p1: String?) {
        TODO("Not yet implemented")
    }

    override fun onSelectLanguage(p0: String?) {
        TODO("Not yet implemented")
    }

    override fun onSelectAccountType(p0: MutableList<String>?) {
        TODO("Not yet implemented")
    }

    override fun onIssuerVoiceReference(p0: String?) {
        TODO("Not yet implemented")
    }

    override fun onDisplayOfflinePin(p0: Int) {
        TODO("Not yet implemented")
    }

    override fun inputAmount(p0: Int) {
        Log.d("cardResult", "")
    }

    override fun onGetCardResult(p0: Int, p1: Bundle?) {
        Log.d("cardResult", "")
    }

    override fun onDisplayMessage() {
        TODO("Not yet implemented")
    }

    override fun onUpdateServiceAmount(p0: String?) {
        TODO("Not yet implemented")
    }

    override fun onCheckServiceBlackList(p0: String?, p1: String?) {
        TODO("Not yet implemented")
    }

    override fun onGetServiceDirectory(p0: ByteArray?) {
        TODO("Not yet implemented")
    }

    override fun onRupayCallback(p0: Int, p1: Bundle?) {
        TODO("Not yet implemented")
    }

}