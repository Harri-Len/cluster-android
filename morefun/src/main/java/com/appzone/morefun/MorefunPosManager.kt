package com.appzone.morefun

import android.content.Context
import android.os.Build
import android.util.Log
import com.appzone.morefun.utils.EmvUtils
import com.appzone.morefun.utils.HexUtil
import com.appzone.morefun.utils.toAidHexString
import com.appzone.morefun.utils.toCapkHexString
import com.cluster.core.ui.CreditClubActivity
import com.cluster.core.ui.widget.DialogProvider
import com.cluster.core.util.debugOnly
import com.cluster.pos.PosManager
import com.cluster.pos.PosManagerCompanion
import com.cluster.pos.PosParameter
import com.cluster.pos.card.CardReader
import com.cluster.pos.extensions.aid15
import com.cluster.pos.extensions.appVersion18
import com.cluster.pos.extensions.ddol20
import com.cluster.pos.extensions.defaultTacValue29
import com.cluster.pos.extensions.exponent38
import com.cluster.pos.extensions.hash39
import com.cluster.pos.extensions.hashAlgorithm36
import com.cluster.pos.extensions.hexByte
import com.cluster.pos.extensions.hexBytes
import com.cluster.pos.extensions.keyAlgorithm40
import com.cluster.pos.extensions.keyIndex32
import com.cluster.pos.extensions.maxTargetDomestic25
import com.cluster.pos.extensions.modulus37
import com.cluster.pos.extensions.offlineThresholdDomestic24
import com.cluster.pos.extensions.rid35
import com.cluster.pos.extensions.tacDenial30
import com.cluster.pos.extensions.tacOnline31
import com.cluster.pos.extensions.targetPercentageDomestic27
import com.cluster.pos.extensions.tflDomestic22
import com.cluster.pos.printer.PosPrinter
import com.morefun.yapi.emv.EmvAidPara
import com.morefun.yapi.emv.EmvCapk
import com.morefun.yapi.engine.DeviceServiceEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import org.koin.core.module.Module
import org.koin.dsl.module
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine


class MorefunPosManager( private val activity: CreditClubActivity) : PosManager, KoinComponent {
    private var deviceServiceEngine = MorefunServiceProvider.deviceServiceEngine
    private val posParameter: PosParameter by inject()
    override val sessionData = PosManager.SessionData()
    override val cardReader: CardReader by lazy {
        MorefunCardReader(
            activity = activity,
            sessionData = sessionData,
            defaultPosParameter = posParameter,
            deviceServiceEngine = deviceServiceEngine!!
        )
    }

    override suspend fun loadEmv() {
        withContext(Dispatchers.Main){
            suspendCoroutine { continuation ->
                loadAid()
                loadCapk()
                continuation.resume(Unit)
            }
        }
    }


    private fun loadCapk(){
        deviceServiceEngine?.emvHandler?.clearCAPKParam()
        val jsonArray = posParameter.capkList ?: return
        val arrayLength = jsonArray.length()
        for(i in 0 until arrayLength){
            val jsonObject = jsonArray.getJSONObject(i)
            val capk = EmvCapk()
            capk.rid = jsonObject.rid35.hexBytes
            capk.cA_PKIndex = jsonObject.keyIndex32.hexByte
            capk.capkModulus =  jsonObject.modulus37.replace("\n", "").hexBytes
            capk.cA_HashAlgoIndicator = jsonObject.hashAlgorithm36.hexByte
            capk.cA_PKAlgoIndicator = jsonObject.keyAlgorithm40.hexByte
            capk.capkExpDate = byteArrayOf(37, 18, 49)
            capk.checksumHash = jsonObject.hash39.hexBytes
            capk.capkExponent = jsonObject.exponent38.hexBytes
            val ret1 = deviceServiceEngine?.emvHandler?.addCAPKParam(HexUtil.hexStringToByte(capk.toCapkHexString()))
            Log.d("ret1--", ret1.toString())
        }
    }

    private fun loadAid(){
        deviceServiceEngine?.emvHandler?.clearAIDParam()
        val jsonArray = posParameter.emvAidList ?: return
        val arrayLength = jsonArray.length()
        for (i in 0 until arrayLength){
            val jsonObject = jsonArray.getJSONObject(i)
            val emvAidPara = EmvAidPara()
            emvAidPara.aid = jsonObject.aid15.hexBytes
            emvAidPara.termAppVer = jsonObject.appVersion18.hexBytes
            emvAidPara.taC_Online = jsonObject.tacOnline31.hexBytes
            emvAidPara.taC_Denial = jsonObject.tacDenial30.hexBytes
            emvAidPara.taC_Default = jsonObject.defaultTacValue29.hexBytes
            emvAidPara.maxTargetPercentageInt = jsonObject.maxTargetDomestic25.hexByte
            emvAidPara.targetPercentageInt = jsonObject.targetPercentageDomestic27.hexByte
            emvAidPara.ddol = jsonObject.ddol20.prependLength.hexBytes
            emvAidPara.riskManagement9F1D = byteArrayOf(0x6C, 0xFF.toByte(), 0x00, 0x00, 0x00, 0x00, 0x00, 0x00)
            emvAidPara.tfL_Domestic = jsonObject.tflDomestic22.hexBytes
            emvAidPara.thresholdValueDomestic = jsonObject.offlineThresholdDomestic24.hexBytes
            emvAidPara.rfOfflineLimit = jsonObject.tflDomestic22.hexBytes
            emvAidPara.rfTransLimit = jsonObject.tflDomestic22.hexBytes
            emvAidPara.rfcvmLimit = "000000000000".hexBytes
           val ret0 =  deviceServiceEngine?.emvHandler?.addAidParam(HexUtil.hexStringToByte(emvAidPara.toAidHexString()))
            Log.d("ret0--", ret0.toString())
        }
    }


    private inline val String.prependLength get() = "${length / 2}${this}"
    override fun cleanUpEmv() {
        deviceServiceEngine?.emvHandler?.endPBOC()
    }

    companion object : PosManagerCompanion {
        override val id: String
            get() = "MorefunPOS"
        override val deviceType: Int
            get() = 11
        override val module: Module = module {
            factory<PosManager> { (activity: CreditClubActivity) ->
                MorefunPosManager(activity)
            }
            factory<PosPrinter> { (context: Context, dialogProvider: DialogProvider) ->
                MorefunPrinter(context, dialogProvider)
            }
        }

        override fun isCompatible(context: Context): Boolean {
            val manufacturerName = Build.MANUFACTURER
            return true
        }

        override fun setup(context: Context) {

        }
    }
}